package com.flx_apps.digitaldetox.reels

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.features.PauseButtonFeature
import com.flx_apps.digitaldetox.rules.GroupBudgets
import com.flx_apps.digitaldetox.rules.RuleGroups
import timber.log.Timber
import java.util.concurrent.Executors

/**
 * Reels in Reclaim: recognising a reel screen (Curbox's detectors, [ReelScriptRunner]), counting
 * reels ([ReelsCountTracker]) and the time spent on them, and closing reels a group holds back.
 *
 * A group with "Limit reels" on holds back the reels of an app it covers: every one with
 * [ReelsSettings.blockAll], else past [ReelsSettings.dailyLimit] reels a day across its apps
 * ([com.flx_apps.digitaldetox.rules.RuleGroup.limitsReels]). With [ReelsSettings.lockOnlyReels], a
 * group's lock does the same: the app itself stays open and only its reels close
 * ([com.flx_apps.digitaldetox.rules.Rules.lockDecision] leaves such apps to this engine).
 *
 * Detection reads the app's view tree, which is too slow for the service's thread, so it runs on
 * one background thread, always on the newest event: older ones still waiting are dropped. It only
 * runs for apps with reels while one of these needs it ([ReelsSettings.detecting]), and the service
 * asks for window content events only while such an app is in front ([wantsContentEvents]).
 */
class ReelsEngine {
    private var service: AccessibilityService? = null
    private val runner = ReelScriptRunner()
    private val counter = ReelsCountTracker { pkg -> onReelCounted(pkg) }
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var overlay: ReelsCounterOverlay? = null

    private val pendingLock = Any()
    private var pending: AccessibilityEvent? = null
    private var workerBusy = false

    private var settleEvent: AccessibilityEvent? = null
    private val settleRecheck = Runnable {
        val event = settleEvent ?: return@Runnable
        settleEvent = null
        submit(event)
    }

    // time on reel screens
    private var activePackage: String? = null
    private var activeSince = 0L
    private val heartbeat = object : Runnable {
        override fun run() {
            flushTime(keepActive = isInteractive())
            main.postDelayed(this, HEARTBEAT_MS)
        }
    }

    // closing reels
    private var lastBlockAt = 0L
    private var homeFeedEnteredAt: Long? = null
    private var homeFeedFirstReel: String? = null

    fun setup(service: AccessibilityService) {
        this.service = service
        ReelsStore.init(service)
        runner.setup(service)
        overlay = ReelsCounterOverlay(service)
        main.removeCallbacks(heartbeat)
        main.postDelayed(heartbeat, HEARTBEAT_MS)
    }

    fun shutdown() {
        main.removeCallbacks(heartbeat)
        main.removeCallbacks(settleRecheck)
        flushTime(keepActive = false)
        overlay?.hide()
        overlay = null
        ReelsStore.flush()
        service = null
    }

    private fun active(): Boolean = ReelsSettings.detecting

    /** Whether window content events are worth asking for while [packageName] is in front. */
    fun wantsContentEvents(packageName: String?): Boolean =
        packageName != null && active() && ReelsSettings.isReelApp(packageName)

    /** Called by the service for every event, on its thread. */
    fun onEvent(event: AccessibilityEvent) {
        if (service == null || !active()) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == service?.packageName) return
        if (!ReelsSettings.isReelApp(pkg)) {
            // another app in front: no reel screen any more
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && activePackage != null) {
                leaveReelScreen()
            }
            return
        }
        if (counter.onPagerEvent(event)) scheduleSettleRecheck(event)
        submit(AccessibilityEvent.obtain(event))
    }

    private fun scheduleSettleRecheck(event: AccessibilityEvent) {
        main.removeCallbacks(settleRecheck)
        @Suppress("DEPRECATION") settleEvent?.recycle()
        settleEvent = AccessibilityEvent.obtain(event)
        main.postDelayed(settleRecheck, ReelsCountTracker.PAGER_SETTLE_RECHECK_MS)
    }

    /** Keeps only the newest event waiting; the worker always takes that one. */
    private fun submit(event: AccessibilityEvent) {
        synchronized(pendingLock) {
            @Suppress("DEPRECATION") pending?.recycle()
            pending = event
            if (workerBusy) return
            workerBusy = true
        }
        worker.execute { drain() }
    }

    private fun drain() {
        while (true) {
            val event = synchronized(pendingLock) {
                val e = pending
                pending = null
                if (e == null) workerBusy = false
                e
            } ?: return
            try {
                process(event)
            } catch (t: Throwable) {
                Timber.w(t, "Reels: failed on an event")
            } finally {
                @Suppress("DEPRECATION") event.recycle()
            }
        }
    }

    private fun process(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        val detection = runner.detect(event)
        val comparator = detection?.comparator
        if (ReelsSettings.counting.value) {
            counter.onDetection(pkg, event.eventType, comparator, detection?.position)
        }
        main.post {
            if (comparator != null) enterReelScreen(pkg) else if (activePackage == pkg) leaveReelScreen()
            if (detection != null) maybeClose(pkg, detection)
        }
    }

    // ---- time and counter overlay (main thread)

    private fun enterReelScreen(pkg: String) {
        if (activePackage != pkg) {
            flushTime(keepActive = false)
            activePackage = pkg
            activeSince = SystemClock.elapsedRealtime()
        }
        showCounter()
    }

    private fun showCounter() {
        val config = ReelsSettings.counter.value
        val count = ReelsStore.countToday()
        if (ReelsSettings.counting.value && ReelsSettings.showCounter.value && config.shouldShowAtCount(count)) {
            overlay?.show(count, config)
        } else {
            overlay?.hide()
        }
    }

    private fun leaveReelScreen() {
        flushTime(keepActive = false)
        overlay?.hide()
        homeFeedEnteredAt = null
        homeFeedFirstReel = null
    }

    private fun flushTime(keepActive: Boolean) {
        val pkg = activePackage ?: return
        val now = SystemClock.elapsedRealtime()
        val delta = (now - activeSince).coerceIn(0L, MAX_FLUSH_MS)
        activeSince = now
        if (delta >= MIN_RECORDED_MS && ReelsSettings.counting.value) ReelsStore.addTime(pkg, delta)
        if (!keepActive) activePackage = null
    }

    private fun isInteractive(): Boolean =
        service?.getSystemService(PowerManager::class.java)?.isInteractive ?: false

    private fun onReelCounted(pkg: String) {
        ReelsStore.increment(pkg)
        main.post {
            if (activePackage == pkg) showCounter()
        }
    }

    // ---- closing reels a group holds back (main thread)

    private fun maybeClose(pkg: String, detection: ReelDetection) {
        val service = service ?: return
        if (PauseButtonFeature.isPausing()) return
        if (detection.isInstagramReelOpenedFromDmInbox && ReelsSettings.allowDmReels.value) return
        if (isWaitingForHomeFeedScroll(pkg, detection)) return
        val reason = closingReason(service, pkg) ?: return
        val now = SystemClock.uptimeMillis()
        if (now - lastBlockAt < BLOCK_DEBOUNCE_MS) return
        lastBlockAt = now
        Timber.i("Reels: closing a reel in %s (%s)", pkg, reason)
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        Toast.makeText(
            service,
            service.getString(
                when (reason) {
                    Reason.BLOCK -> R.string.reels_closed_block
                    Reason.LIMIT -> R.string.reels_closed_limit
                    Reason.LOCK -> R.string.reels_closed_lock
                }
            ),
            Toast.LENGTH_SHORT
        ).show()
    }

    private enum class Reason { BLOCK, LIMIT, LOCK }

    /** Why the reels of [pkg] are held back right now, or null when they are not. */
    private fun closingReason(service: AccessibilityService, pkg: String): Reason? {
        val groups = runCatching { RuleGroups.active() }.getOrDefault(emptyList()).filter { it.appliesTo(pkg) }
        if (groups.isEmpty()) return null
        val limiting = groups.filter { it.limitsReels }
        if (limiting.isNotEmpty()) {
            if (ReelsSettings.blockAll.value) return Reason.BLOCK
            val limit = ReelsSettings.dailyLimit.value
            val limitHit = ReelsSettings.counting.value && limiting.any { group ->
                ReelsStore.countToday(ReelsSettings.reelAppsOf(service, group)) >= limit
            }
            if (limitHit) return Reason.LIMIT
        }
        if (ReelsSettings.lockOnlyReels.value) {
            val locked = groups.any { group ->
                group.canHoldBackApps && group.locks &&
                        (!group.hasBudget || GroupBudgets.isExhausted(group))
            }
            if (locked) return Reason.LOCK
        }
        return null
    }

    /**
     * Instagram's newer Home screen opens on reels in its For you tab. Opening the app is not
     * watching reels, so the tab is closed only once the user scrolls to another reel.
     */
    private fun isWaitingForHomeFeedScroll(pkg: String, detection: ReelDetection): Boolean {
        if (!detection.isInstagramHomeFeed) {
            homeFeedEnteredAt = null
            homeFeedFirstReel = null
            return false
        }
        val enteredAt = homeFeedEnteredAt ?: SystemClock.uptimeMillis().also { homeFeedEnteredAt = it }
        val lastScroll = counter.lastPagerScrollAt(pkg)
        if (lastScroll != null && lastScroll >= enteredAt) return false
        // Android 8 does not report which way the pager scrolled, so a different reel shows the scroll.
        val comparator = detection.comparator
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P && comparator.isNotBlank()) {
            val firstReel = homeFeedFirstReel ?: comparator.also { homeFeedFirstReel = it }
            if (comparator.lineSequence().first() != firstReel.lineSequence().first()) return false
        }
        return true
    }

    private companion object {
        const val HEARTBEAT_MS = 5_000L
        const val MAX_FLUSH_MS = 10_000L
        const val MIN_RECORDED_MS = 250L
        const val BLOCK_DEBOUNCE_MS = 3_000L
    }
}

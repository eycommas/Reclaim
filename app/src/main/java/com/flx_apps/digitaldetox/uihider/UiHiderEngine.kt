// Ported from Curbox (https://github.com/curbox-app/curbox-android), GPL-3.0-or-later.
// Copyright the Curbox contributors. Modified for Reclaim.
package com.flx_apps.digitaldetox.uihider

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.flx_apps.digitaldetox.rules.RuleGroup
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.uihider.script.Budget
import com.flx_apps.digitaldetox.uihider.script.Interpreter
import com.flx_apps.digitaldetox.uihider.script.Parser
import com.flx_apps.digitaldetox.uihider.script.ScriptError
import com.flx_apps.digitaldetox.uihider.script.Stmt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Curbox's UI hider, run by Reclaim's accessibility service. Each script is bound to an app and
 * runs only while that app is in front: it reads the app's view tree and covers parts of the
 * screen, or presses back or home.
 *
 * A rule runs for an app only while a group that covers the app and has "hide parts of apps"
 * switched on counts ([RuleGroup.hidesParts]), and only if the rule itself is on in the UI hider's
 * settings.
 *
 * Events only wake a worker of its own, which reads the screen as it is by then. Android reports
 * scrolls and new content up to 100 ms late, so the worker also keeps looking by itself while things
 * move, and less and less often once they stop, see [watchScreen].
 *
 * Changes from Curbox, all for battery: the service asks for window content events only while an app
 * with an enabled script is in front ([wantsContentEvents]), content that changes without anything
 * moving (a video, a clock) is looked at only every [CONTENT_REST_MS], and a screen that has gone
 * still gets fewer looks ([FIRST_LOOK_MS]). Every run is sandboxed by a [Budget] and a try/catch, so
 * a broken script cannot take the service down.
 */
class UiHiderEngine {
    companion object {
        /**
         * The app in front answers scripts on its main thread, so after each run it gets as long as
         * the run took to do its own work, within these limits.
         */
        private const val MIN_REST_MS = 16L
        private const val MAX_REST_MS = 80L

        /** The rest between two looks at content that changes while nothing moves. */
        private const val CONTENT_REST_MS = 250L

        /** The waits before looking again at a screen that stopped changing go from the first to the last. */
        private const val FIRST_LOOK_MS = 100L
        private const val LAST_LOOK_MS = 1_000L

        /** Enough to read a whole feed on a slow phone. */
        private const val RUN_BUDGET_MS = 150L
    }

    @Volatile private var service: AccessibilityService? = null
    @Volatile private var overlay: UiHiderOverlayManager? = null
    @Volatile private var store: ScriptStore? = null
    private var scope: CoroutineScope? = null

    @Volatile private var scriptsByPackage: Map<String, List<CompiledScript>> = emptyMap()
    @Volatile private var lastCommands: List<DrawCommand> = emptyList()
    @Volatile private var lastPackage = ""

    /** Only for [onEvent], which always runs on the service's thread. */
    private var lastEventPackage = ""

    /** One waiting signal is enough, since a run reads the screen as it is by then. */
    private val wakeUp = Channel<Unit>(Channel.CONFLATED)
    private val newestEvent = AtomicReference<EventContext?>()
    private val keepLooking = AtomicBoolean()

    private class CompiledScript(val id: String, val program: List<Stmt>)

    private data class EventContext(
        val type: String, val packageName: String, val text: String?, val className: String?
    ) {
        val isWindowChange get() = type == "window_state"
    }

    private fun hasScripts(packageName: String): Boolean = !scriptsByPackage[packageName].isNullOrEmpty()

    /** Whether window content events are worth asking for while [packageName] is in front. */
    fun wantsContentEvents(packageName: String?): Boolean =
        packageName != null && scriptsFor(packageName).isNotEmpty()

    /** The rules for [packageName] that a group covering it, and counting right now, has on. */
    private fun scriptsFor(packageName: String): List<CompiledScript> {
        val scripts = scriptsByPackage[packageName]
        // Reclaim itself is never covered, so its settings always stay within reach
        if (scripts.isNullOrEmpty() || packageName == service?.packageName) return emptyList()
        val on = runCatching {
            RuleGroups.active().filter { it.hidesParts && it.appliesTo(packageName) }
                .flatMapTo(HashSet()) { it.uiHiderRules }
        }.getOrDefault(emptySet<String>())
        return scripts.filter { it.id in on }
    }

    /**
     * The groups that count have changed while [packageName] stays in front: a pause, a schedule,
     * an edit. What is covered on the screen is brought in line, no event says so.
     */
    fun onGroupsRejudged(packageName: String) {
        if (service == null) return
        if (!hasScripts(packageName) && lastCommands.isEmpty()) return
        newestEvent.set(EventContext("window_state", packageName, text = null, className = null))
        lookAgain()
    }

    fun setup(service: AccessibilityService) {
        this.service = service
        overlay?.close()
        overlay = UiHiderOverlayManager(service)
        lastCommands = emptyList()
        if (store == null) store = ScriptStore(File(service.filesDir, "uihider_store.json"))
        scope?.cancel()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default).also { s ->
            s.launch {
                // the rules themselves, and which of them any group has on
                combine(UiHiderSettings.config, RuleGroups.changes) { config, _ ->
                    config to RuleGroups.all.flatMapTo(HashSet()) { it.uiHiderRules }
                }.distinctUntilChanged().collect { (config, used) -> recompile(config, used) }
            }
            s.launch { watchScreen() }
        }
    }

    fun shutdown() {
        scope?.cancel()
        scope = null
        overlay?.close()
        overlay = null
        store?.close()
        store = null
        service = null
    }

    private fun recompile(config: UiHiderConfig, usedIds: Set<String>) {
        val map = HashMap<String, MutableList<CompiledScript>>()
        // the groups are the switch now ([RuleGroup.uiHiderRules]); config.isActive is not used
        run {
            for (script in DEFAULT_UIHIDER_SCRIPTS + config.scripts) {
                if (script.id !in usedIds || script.packageName.isBlank() || script.source.isBlank()) continue
                try {
                    map.getOrPut(script.packageName) { ArrayList() }
                        .add(CompiledScript(script.id.ifEmpty { script.packageName }, Parser.parse(script.source)))
                } catch (e: Throwable) {
                    Timber.w("UiHider: compile error in '%s': %s", script.label, e.message)
                }
            }
        }
        scriptsByPackage = map
        if (lastPackage !in map) clearAfterRun()
        if (map.isNotEmpty()) lookAgain()
    }

    /**
     * Called by the service for every event it receives, before anything else looks at it. Cheap: the
     * reading is the worker's, and so is asking the groups which rules count.
     */
    fun onEvent(event: AccessibilityEvent) {
        if (service == null) return
        val pkg = event.packageName?.toString() ?: return
        // another app's event only matters while covers may have to go
        if (!hasScripts(pkg) && !hasScripts(lastPackage)) return

        val newest = EventContext(
            type = eventTypeName(event.eventType),
            packageName = pkg,
            text = event.text.joinToString(" ").takeIf { it.isNotEmpty() },
            className = event.className?.toString()
        )
        // a window change is told only once, so the events right behind it must not replace it
        newestEvent.updateAndGet { waiting ->
            if (waiting?.isWindowChange == true && !newest.isWindowChange) waiting else newest
        }
        // videos and clocks change their content all the time without moving anything a script covers
        val isOnlyContent = event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        if (!isOnlyContent || pkg != lastEventPackage) keepLooking.set(true)
        lastEventPackage = pkg
        wakeUp.trySend(Unit)
    }

    private fun lookAgain() {
        keepLooking.set(true)
        wakeUp.trySend(Unit)
    }

    /**
     * Runs the scripts as soon as something happens. After that it keeps looking without an event:
     * right away while covers change, then after longer and longer waits until the screen is still.
     */
    private suspend fun watchScreen() {
        var event: EventContext? = null
        var nextLookMs: Long? = null
        var lastRunEndedAt = 0L
        while (true) {
            val waitMs = nextLookMs
            val isWoken = if (waitMs == null) {
                wakeUp.receive()
                true
            } else {
                withTimeoutOrNull(waitMs) { wakeUp.receive() } != null
            }
            if (isWoken) restWhileNothingMoves(until = lastRunEndedAt + CONTENT_REST_MS)
            // this look also answers a signal that came in while the worker was resting
            wakeUp.tryReceive()

            val newest = newestEvent.getAndSet(null)
            // a new screen is often still loading, so scripts hear about it again on later looks
            event = newest ?: event?.takeIf { it.isWindowChange && nextLookMs != null }

            val startedAt = SystemClock.uptimeMillis()
            val hasChanged = try {
                runScripts(event, isFollowUp = newest == null)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                Timber.e(t, "UiHider: error running scripts")
                false
            }
            lastRunEndedAt = SystemClock.uptimeMillis()
            delay((lastRunEndedAt - startedAt).coerceIn(MIN_REST_MS, MAX_REST_MS))

            nextLookMs = when {
                keepLooking.getAndSet(false) || hasChanged -> 0L
                newest != null -> nextLookMs
                else -> nextLookMs?.let { maxOf(it * 2, FIRST_LOOK_MS) }?.takeIf { it <= LAST_LOOK_MS }
            }
        }
    }

    /** Waits until [until], in uptime, or until an event says that something may have moved. */
    private suspend fun restWhileNothingMoves(until: Long) {
        while (!keepLooking.get()) {
            val leftMs = until - SystemClock.uptimeMillis()
            if (leftMs <= 0) return
            withTimeoutOrNull(leftMs) { wakeUp.receive() }
        }
    }

    /**
     * Runs the scripts of the app in front, which may not be the one that sent [latestEvent]: the app
     * the user just left can send its last events after the new one has opened and gone still.
     * Returns whether the covers changed.
     */
    @Synchronized
    private fun runScripts(latestEvent: EventContext?, isFollowUp: Boolean): Boolean {
        val service = service ?: return false
        val overlay = overlay ?: return false
        val store = store ?: return false
        // no group has a rule on for the app right now: nothing to read the screen for
        val isIdle = lastPackage.isNotEmpty() && scriptsFor(lastPackage).isEmpty() &&
                (latestEvent == null || scriptsFor(latestEvent.packageName).isEmpty())
        if (isIdle) return clearOverlays()
        // Android only forgets the nodes it handed out before when an event tells it to
        if (isFollowUp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) service.clearCache()
        val root = activeRoot(service)
        if (root == null) {
            // between two apps: once another app shows up, the covers have nothing left to cover
            val hasLeft = latestEvent != null && scriptsFor(latestEvent.packageName).isEmpty()
            return hasLeft && clearOverlays()
        }
        try {
            val pkg = root.packageName?.toString() ?: return false
            val hasOpened = lastPackage != pkg
            lastPackage = pkg
            // Keyboards, notifications and Reclaim's own overlays send events too, but the app under
            // them is still the one in front, so its covers stay.
            val scripts = scriptsFor(pkg)
            if (scripts.isEmpty()) return clearOverlays()
            if (hasOpened) overlay.prepare()
            val event = latestEvent?.takeIf { it.packageName == pkg }
                ?: EventContext("content", pkg, text = null, className = null)

            val commands = ArrayList<DrawCommand>()
            // read on every run, since turning the phone swaps the two
            val metrics = service.resources.displayMetrics
            val globals = mapOf(
                "app" to event.packageName,
                "screen" to mapOf(
                    "width" to metrics.widthPixels.toDouble(), "height" to metrics.heightPixels.toDouble()
                ),
                "event" to mapOf(
                    "type" to event.type, "package" to event.packageName,
                    "text" to event.text, "class" to event.className
                )
            )
            for (compiled in scripts) {
                val budget = Budget(timeBudgetMs = RUN_BUDGET_MS)
                val runtime = UiHiderRuntime(service, root, budget, globals, compiled.id, store)
                try {
                    Interpreter(runtime, budget).run(compiled.program)
                    for (cmd in runtime.drawCommands) {
                        commands.add(cmd.copy(key = "${compiled.id}::${cmd.key}"))
                    }
                } catch (e: ScriptError) {
                    Timber.w("UiHider: runtime error in '%s': %s", compiled.id, e.message)
                } finally {
                    if (runtime.output.isNotEmpty()) {
                        Timber.i("UiHider [%s] %s", compiled.id, runtime.output.toString().trimEnd())
                    }
                    runtime.finish()
                }
            }
            if (commands == lastCommands) return false
            overlay.apply(commands)
            lastCommands = commands
            return true
        } finally {
            @Suppress("DEPRECATION") root.recycle()
        }
    }

    private fun activeRoot(service: AccessibilityService): AccessibilityNodeInfo? =
        runCatching { service.rootInActiveWindow }
            .onFailure { Timber.w(it, "UiHider: could not read the active window") }.getOrNull()

    /**
     * Waits for a run that is under way, which could otherwise draw its covers again right after
     * they were cleared. Never call this on the main thread.
     */
    @Synchronized
    private fun clearAfterRun() {
        clearOverlays()
    }

    /** Removes all covers, so that the next run starts afresh. Returns whether there were any. */
    private fun clearOverlays(): Boolean {
        if (lastCommands.isEmpty()) return false
        overlay?.clearAll()
        lastCommands = emptyList()
        return true
    }

    private fun eventTypeName(type: Int): String = when (type) {
        AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "window_state"
        AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "content"
        AccessibilityEvent.TYPE_VIEW_SCROLLED -> "scrolled"
        AccessibilityEvent.TYPE_VIEW_CLICKED -> "clicked"
        AccessibilityEvent.TYPE_VIEW_SELECTED -> "selected"
        else -> "other"
    }
}

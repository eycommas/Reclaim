// Ported from Curbox (https://github.com/curbox-app/curbox-android), GPL-3.0-or-later.
// Copyright the Curbox contributors. Modified for Reclaim: counts go to [ReelsStore] instead of a
// database, and the on-screen counter is Reclaim's own.
package com.flx_apps.digitaldetox.reels

import android.os.Build
import android.os.SystemClock
import android.util.LruCache
import android.view.accessibility.AccessibilityEvent
import com.flx_apps.digitaldetox.reels.ReelAppConfig.Companion.reelData
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

/**
 * Decides when a reel screen shows a new reel, and counts it. Each app's detector reports a text
 * that identifies the reel on screen (its "comparator"); a different reel, by position in the pager
 * where the app reports one or by a clear change in that text, counts once. Reels seen again, ads
 * and the friends' stories the detectors leave out do not count.
 */
class ReelsCountTracker(private val onReelCounted: (String) -> Unit) {

    companion object {
        /** Delay after the last pager scroll before the service asks for one more settled read. */
        const val PAGER_SETTLE_RECHECK_MS = 250L

        private const val UNKNOWN_INDEX = -1
        // Scroll events repeat every 100 ms while the pager moves, so this gap means it has stopped.
        private const val PAGER_SETTLE_MS = 150L
        private const val PAGED_REEL_HISTORY = 50
        private const val MAX_SKIPPED_REELS = 10
    }

    private val lastDynamicText = mutableMapOf<String, String>()
    private val seenReelsCache = mutableMapOf<String, LruCache<String, Boolean>>()

    private class PagerPosition(val index: Int, val scrolledAt: Long)
    private class PagedReel(
        val sessionStartedAt: Long,
        val index: Int,
        val author: String,
        var text: String
    )
    private class PagedSession(val startedAt: Long) {
        var current: PagedReel? = null
        val seenIndices = HashSet<Int>()
    }

    // Written from the service's thread and read by the detection thread.
    private val pagerPositions = ConcurrentHashMap<String, PagerPosition>()
    private val pagedSessions = mutableMapOf<String, PagedSession>()
    private val recentPagedReels = mutableMapOf<String, ArrayDeque<PagedReel>>()

    /**
     * Records the reel pager position. Cheap enough to run inline on the service's thread.
     * Returns true for reel pager scrolls, which need a settled read once the pager stops.
     */
    fun onPagerEvent(event: AccessibilityEvent): Boolean {
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val pkg = event.packageName?.toString() ?: return false
        val pagerClassName = reelData[pkg]?.pagerClassName ?: return false
        // Horizontal pagers, such as the main tab pager, share the class but never scroll vertically.
        if (event.className?.toString() != pagerClassName || event.scrollDeltaY == 0) return false
        if (event.fromIndex < 0) return false
        pagerPositions[pkg] = PagerPosition(event.fromIndex, SystemClock.uptimeMillis())
        return true
    }

    /** When the reel pager in [packageName] last scrolled, in uptime. Null before any scroll. */
    fun lastPagerScrollAt(packageName: String): Long? = pagerPositions[packageName]?.scrolledAt

    /** The detection for [pkg] after [eventType]; a null comparator means no reel screen. */
    @Synchronized
    fun onDetection(pkg: String, eventType: Int, dynamicComparator: String?, position: Int?) {
        val data = reelData[pkg] ?: return
        if (dynamicComparator == null) {
            lastDynamicText.remove(pkg)
            pagedSessions.remove(pkg)
            return
        }
        if ((eventType and data.eventType) == 0) return
        when {
            data.positionMarker != null -> {
                if (position != null) checkForScriptPositionProgression(pkg, position, dynamicComparator)
            }
            data.pagerClassName != null || data.countsFirstReel ->
                checkForPagedReelProgression(pkg, dynamicComparator)
            else -> checkForReelProgression(
                pkg, dynamicComparator, data.deduplicateComparators, data.initialComparator
            )
        }
    }

    private fun checkForReelProgression(
        pkg: String,
        currentText: String,
        deduplicateComparators: Boolean,
        initialComparator: String?
    ) {
        if (currentText.trim().isBlank()) {
            if (!initialComparator.isNullOrBlank() && lastDynamicText[pkg].isNullOrEmpty()) {
                lastDynamicText[pkg] = initialComparator
            }
            return
        }

        val previousText = lastDynamicText[pkg] ?: ""
        if (currentText != previousText) {
            val isSubstantialChange = isSubstantialTextChange(currentText, previousText)

            if (previousText.isNotEmpty() && isSubstantialChange) {
                if (!deduplicateComparators) {
                    onReelCounted(pkg)
                } else {
                    val appCache = seenReelsCache.getOrPut(pkg) { LruCache(50) }
                    if (appCache.get(currentText) == null) {
                        onReelCounted(pkg)
                        appCache.put(currentText, true)
                    }
                }
            }
            
            if (isSubstantialChange || currentText.length > previousText.length) {
                lastDynamicText[pkg] = currentText
            }
        }
    }

    /**
     * Counts reels in apps whose pager reports positions. A new pager position is always a new
     * reel. Without a position from this viewer session, a clear change in the reel text decides.
     * The first reel of a session counts too, unless it was just seen, such as after a tab switch.
     */
    private fun checkForPagedReelProgression(pkg: String, currentText: String) {
        val now = SystemClock.uptimeMillis()
        val session = pagedSessions.getOrPut(pkg) { PagedSession(startedAt = now) }
        val position = pagerPositions[pkg]
        // While the pager moves, its position lags behind and reads can mix two pages.
        if (position != null && now - position.scrolledAt < PAGER_SETTLE_MS) return
        val index = position?.takeIf { it.scrolledAt >= session.startedAt }?.index ?: UNKNOWN_INDEX
        recordPagedReel(pkg, session, index, currentText)
    }

    /** Detectors such as YouTube read the position from the page itself, so no event index is needed. */
    private fun checkForScriptPositionProgression(pkg: String, index: Int, currentText: String) {
        val now = SystemClock.uptimeMillis()
        val session = pagedSessions.getOrPut(pkg) { PagedSession(startedAt = now) }
        // The row is enough to count, so a page whose text has not loaded yet is still a reel.
        recordPagedReel(
            pkg,
            session,
            index,
            currentText.ifBlank { "position:$index" },
            restartOnLargeBackJump = true
        )
    }

    private fun recordPagedReel(
        pkg: String,
        session: PagedSession,
        index: Int,
        currentText: String,
        restartOnLargeBackJump: Boolean = false
    ) {
        if (currentText.isBlank()) return
        val author = currentText.substringBefore('\n').trim()
        if (author.isEmpty()) return

        val reel = PagedReel(session.startedAt, index, author, currentText)
        val previous = session.current
        // A large jump back means the feed restarted its positions, not that every reel was swiped.
        if (restartOnLargeBackJump && previous != null &&
            previous.index != UNKNOWN_INDEX && index != UNKNOWN_INDEX &&
            index < previous.index && previous.index - index > MAX_SKIPPED_REELS
        ) {
            val restarted = PagedSession(startedAt = SystemClock.uptimeMillis())
            pagedSessions[pkg] = restarted
            recordPagedReel(pkg, restarted, index, currentText)
            return
        }
        if (previous != null && !isDifferentReel(previous, reel)) {
            previous.text = currentText
            return
        }

        session.current = reel
        // A quick swipe may have counted this page already while passing it.
        val countedWhilePassing = index != UNKNOWN_INDEX && index in session.seenIndices
        if (previous != null && previous.index != UNKNOWN_INDEX && index != UNKNOWN_INDEX) {
            countPassedReels(pkg, session, previous.index, index)
        }
        if (index != UNKNOWN_INDEX) session.seenIndices.add(index)

        val recent = recentPagedReels.getOrPut(pkg) { ArrayDeque() }
        val seenRecently = recent.any { !isDifferentReel(it, reel) }
        if (!seenRecently) {
            recent.addLast(reel)
            if (recent.size > PAGED_REEL_HISTORY) recent.removeFirst()
        }
        if (seenRecently || countedWhilePassing) {
            trace("seen again at $index: $author")
            return
        }
        trace("new reel at $index after ${previous?.index}: $author")
        onReelCounted(pkg)
    }

    /** A quick swipe can pass a reel before it settles, but the pager still showed it. */
    private fun countPassedReels(pkg: String, session: PagedSession, from: Int, to: Int) {
        val passed = if (to > from) from + 1 until to else to + 1 until from
        for (passedIndex in passed.take(MAX_SKIPPED_REELS)) {
            if (session.seenIndices.add(passedIndex)) {
                trace("passed reel at $passedIndex between $from and $to")
                onReelCounted(pkg)
            }
        }
    }

    /** Debug builds explain each counting decision, for tools/reel-counter-test. */
    private fun trace(message: String) {
        Timber.v("Reels: %s", message)
    }

    private fun isDifferentReel(first: PagedReel, second: PagedReel): Boolean {
        // Positions restart in every pager, so they only compare within one session.
        if (first.sessionStartedAt == second.sessionStartedAt &&
            first.index != UNKNOWN_INDEX && second.index != UNKNOWN_INDEX
        ) {
            return first.index != second.index || first.author != second.author
        }
        return first.author != second.author || isSubstantialTextChange(first.text, second.text)
    }

    private fun isSubstantialTextChange(currentText: String, previousText: String): Boolean {
        if (currentText.isEmpty() || previousText.isEmpty()) return true

        fun countWords(text: String, wordCounts: HashMap<String, Int>) {
            val len = text.length
            var start = -1
            for (i in 0 until len) {
                if (text[i].isWhitespace()) {
                    if (start != -1) {
                        val word = text.substring(start, i)
                        wordCounts[word] = wordCounts.getOrDefault(word, 0) + 1
                        start = -1
                    }
                } else {
                    if (start == -1) start = i
                }
            }
            if (start != -1) {
                val word = text.substring(start, len)
                wordCounts[word] = wordCounts.getOrDefault(word, 0) + 1
            }
        }

        val currentWords = HashMap<String, Int>()
        val previousWords = HashMap<String, Int>()
        
        countWords(currentText, currentWords)
        countWords(previousText, previousWords)

        if (currentWords.isEmpty() || previousWords.isEmpty()) return true

        var intersectionSize = 0
        var totalSmaller = 0
        
        val smallerMap = if (currentWords.size < previousWords.size) currentWords else previousWords
        val largerMap = if (currentWords.size < previousWords.size) previousWords else currentWords

        for ((word, count) in smallerMap) {
            totalSmaller += count
            val largerCount = largerMap[word] ?: 0
            intersectionSize += minOf(count, largerCount)
        }

        if (totalSmaller == 0) return true

        val overlapRatio = intersectionSize.toFloat() / totalSmaller
        return overlapRatio < 0.90f
    }
}

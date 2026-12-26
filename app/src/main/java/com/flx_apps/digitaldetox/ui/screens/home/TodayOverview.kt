package com.flx_apps.digitaldetox.ui.screens.home

import android.content.Context
import com.flx_apps.digitaldetox.reels.ReelsSettings
import com.flx_apps.digitaldetox.reels.ReelsStore
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.system_integration.TodaySummary
import com.flx_apps.digitaldetox.system_integration.UsageStatsProvider
import com.flx_apps.digitaldetox.ui.screens.rule_groups.GroupTexts
import com.flx_apps.digitaldetox.ui.screens.usage_stats.UsageExclusions
import com.flx_apps.digitaldetox.util.UsageAccessUtil
import com.flx_apps.digitaldetox.util.appLabel
import com.flx_apps.digitaldetox.util.startOfDayMillis
import java.time.LocalDate
import timber.log.Timber

/** Today in the few numbers the first page shows. The totals are those of the statistics page. */
class TodayOverview(
    val screenTimeMs: Long,
    /** Where the time went, the largest part first; what is left of it is everything else. */
    val parts: List<Part>,
    /** Today against yesterday at the same time of day; null where yesterday has no record. */
    val vsYesterdayMs: Long?,
    /** Null where the phone does not tell. */
    val unlocks: Int?,
    /** Time of the apps left out on the statistics page. */
    val leftOutMs: Long,
) {
    data class Part(val label: String, val timeMs: Long)

    companion object {
        private const val PARTS = 3

        /** Blocking: reads the usage records and the app names. Null where they can't be read. */
        fun read(context: Context): TodayOverview? = runCatching {
            val summary = TodaySummary.read(context, detailed = false)
            of(context, summary, yesterdayByNow(context)?.let { summary.screenTimeMs - it })
        }.onFailure { Timber.w(it, "Could not read today's screen time") }.getOrNull()

        /** Looks up the app names: a package manager call per app. */
        fun of(context: Context, summary: TodaySummary, vsYesterdayMs: Long? = null) = TodayOverview(
            screenTimeMs = summary.screenTimeMs,
            parts = partsOf(context, summary),
            vsYesterdayMs = vsYesterdayMs,
            unlocks = summary.unlocks,
            leftOutMs = summary.leftOutMs,
        )

        /**
         * The user's own groups first, as that is how they think of their apps; an app in several
         * counts for the first. Without a group in use today, the most used apps stand in.
         */
        private fun partsOf(context: Context, summary: TodaySummary): List<Part> {
            val remaining = summary.screenTimeByPackage.toMutableMap()
            // a group of named apps says more about an app than one of everything but a few
            val groups = RuleGroups.enabled().sortedBy { !it.canHoldBackApps }.mapNotNull { group ->
                val apps = remaining.keys.filter { group.appliesTo(it) }
                val timeMs = apps.sumOf { remaining.remove(it) ?: 0L }
                if (timeMs < 60_000L) null else Part(GroupTexts.name(context, group), timeMs)
            }
            val parts = groups.ifEmpty {
                summary.topApps.map { Part(context.appLabel(it.packageName), it.screenTimeMs) }
            }
            return parts.sortedByDescending { it.timeMs }.take(PARTS)
        }

        /** Yesterday's screen time up to this time of day, counted by today's rules. */
        fun yesterdayByNow(context: Context): Long? {
            if (!UsageAccessUtil.hasUsageAccess(context)) return null
            val today = LocalDate.now()
            val sinceMidnight = System.currentTimeMillis() - today.startOfDayMillis()
            val start = today.minusDays(1).startOfDayMillis()
            val exclusions = UsageExclusions(context)
            return UsageStatsProvider.foregroundTimeByPackage(start, start + sinceMidnight)
                .filterKeys { !exclusions.excludes(it) }.values.sum().takeIf { it > 0L }
        }
    }
}

/** Today's reels for the tile on the first page. */
class ReelsToday(val count: Int, /** The strictest daily limit of any group. */ val limit: Int?) {
    companion object {
        /** Null while reels are neither counted nor were any counted today. */
        fun read(context: Context): ReelsToday? {
            ReelsStore.init(context)
            val count = ReelsStore.countToday()
            if (!ReelsSettings.counting.value && count == 0) return null
            val limit = RuleGroups.enabled().filter { it.limitsReels && !it.reelsBlockAll }.minOfOrNull { it.reelLimit }
            return ReelsToday(count, limit)
        }
    }
}

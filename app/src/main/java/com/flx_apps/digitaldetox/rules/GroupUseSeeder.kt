package com.flx_apps.digitaldetox.rules

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.flx_apps.digitaldetox.DetoxDroidApplication
import com.flx_apps.digitaldetox.features.DisableAppsFeature
import com.flx_apps.digitaldetox.features.UsageStatsTracker
import com.flx_apps.digitaldetox.system_integration.ScreenTimeSurfaces
import com.flx_apps.digitaldetox.system_integration.UsageStatsProvider
import com.flx_apps.digitaldetox.util.RulesClock
import com.flx_apps.digitaldetox.util.UsageAccessUtil
import com.flx_apps.digitaldetox.websites.BrowserAddressBars
import com.flx_apps.digitaldetox.websites.Websites
import timber.log.Timber
import java.time.LocalDateTime
import java.util.concurrent.Executors

/**
 * Gives a group's budget the use its apps already had today. [GroupBudgets] measures from the
 * moment a group covers an app, so a group made in the evening would read "0 min" for an app that
 * was open all day. What the phone recorded since the group's window opened fills that in, once
 * for every change of what the group covers, see [GroupBudgets.needsSeeding].
 */
object GroupUseSeeder {
    /** Reading the usage records blocks, so it never happens on the caller's thread. */
    private val executor by lazy { Executors.newSingleThreadExecutor() }

    fun seedWhereNeeded() {
        val waiting = RuleGroups.all.filter { GroupBudgets.needsSeeding(it) }
        if (waiting.isEmpty()) return
        executor.execute {
            val raised = waiting.count { group ->
                runCatching { seed(group) }
                    .onFailure { Timber.w(it, "Could not read today's use for %s", group.id) }
                    .getOrDefault(false)
            }
            if (raised > 0) Handler(Looper.getMainLooper()).post(::onRaised)
        }
    }

    private fun seed(group: RuleGroup): Boolean {
        val nowMs = RulesClock.nowMs()
        val start = BudgetWindow.startOf(
            group.scheduleRules, group.budgetPeriod, RulesClock.localAt(nowMs)
        )
        val elapsedMs = (nowMs - RulesClock.epochMsOf(start)).coerceAtLeast(0L)
        val recordedMs = recordedUse(DetoxDroidApplication.appContext, group, start, elapsedMs)
        return GroupBudgets.seed(group, recordedMs.coerceAtMost(elapsedMs), start) == true
    }

    /**
     * How long the group's apps and websites were in front over the last [elapsedMs]: from the
     * phone's event log, or without access to that from what Reclaim measured itself, which only
     * knows whole days. The same goes for websites, where the user has them counted.
     */
    private fun recordedUse(
        context: Context, group: RuleGroup, start: LocalDateTime, elapsedMs: Long
    ): Long {
        val sinceMidnight = start == start.toLocalDate().atStartOfDay()
        val byApp = when {
            // the log is stamped with the phone's clock, which the rules' clock may differ from
            UsageAccessUtil.hasUsageAccess(context) -> System.currentTimeMillis().let {
                UsageStatsProvider.foregroundTimeByPackage(it - elapsedMs, it)
            }

            sinceMidnight -> UsageStatsTracker.foregroundTimeRecorder.snapshot()
                .mapValues { it.value.foregroundMs }

            else -> emptyMap()
        }
        val notCounted = launchers(context) + context.packageName
        val apps = byApp.filterKeys { it !in notCounted && group.appliesTo(it) }
        // a website's time is part of its browser's, so it only counts where the browser does not
        val coversBrowser = apps.keys.any { BrowserAddressBars.idsFor(context, it) != null }
        val sitesMs = if (sinceMidnight && !coversBrowser) {
            UsageStatsTracker.websiteTimeRecorder.snapshot()
                .filterKeys { Websites.covers(group, it) }.values.sumOf { it.foregroundMs }
        } else 0L
        return apps.values.sum() + sitesMs
    }

    private fun launchers(context: Context): Set<String> = context.packageManager
        .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
        .mapTo(mutableSetOf()) { it.activityInfo.packageName }

    /** A higher count can have crossed a threshold: the app in front and the locks follow. */
    private fun onRaised() {
        val context = DetoxDroidApplication.appContext
        RuleGroups.onNumbersChanged()
        Rules.reevaluateForeground()
        runCatching { DisableAppsFeature.onLocksChanged(context) }
            .onFailure { Timber.w(it, "Could not apply a budget that is used up already") }
        runCatching { ScreenTimeSurfaces.invalidate(context) }
    }
}

package com.flx_apps.digitaldetox.system_integration

import android.provider.Settings
import com.flx_apps.digitaldetox.DetoxDroidApplication
import com.flx_apps.digitaldetox.rules.RuleGroup
import com.flx_apps.digitaldetox.util.startOfDayMillis
import java.time.LocalDate

/** Work branch only: an ordinary day for the pictures. */
object DemoDay {
    val isOn: Boolean
        get() = runCatching {
            Settings.Global.getInt(DetoxDroidApplication.appContext.contentResolver, "reclaim_demo", 0) == 1
        }.getOrDefault(false)

    private const val YT = "com.google.android.youtube"
    private const val CHROME = "com.android.chrome"
    private const val SMS = "com.google.android.apps.messaging"
    private const val MAPS = "com.google.android.apps.maps"
    private const val MAIL = "com.google.android.gm"
    private const val MUSIC = "com.google.android.apps.youtube.music"

    // package, minute of the day, minutes
    private val today = listOf(
        Triple(SMS, 435, 6), Triple(MAIL, 448, 7), Triple(MAPS, 480, 14), Triple(CHROME, 552, 8), Triple(SMS, 610, 5),
        Triple(YT, 742, 15), Triple(CHROME, 760, 12), Triple(MAIL, 840, 4), Triple(SMS, 905, 7), Triple(CHROME, 1000, 9),
        Triple(MUSIC, 1045, 6), Triple(YT, 1064, 11), Triple(SMS, 1100, 6), Triple(CHROME, 1135, 4)
    )

    fun events(startMs: Long, endMs: Long, includePackage: (String) -> Boolean): UsageStatsProvider.EventCounts {
        val day = LocalDate.now()
        val base = day.startOfDayMillis()
        val isToday = endMs > base
        val from = if (isToday) base else day.minusDays(1).startOfDayMillis()
        val stretch = if (isToday) 1.0 else 1.24
        val sessions = today.filter { includePackage(it.first) }.map { (pkg, at, minutes) ->
            val start = from + at * 60_000L
            val time = (minutes * stretch * 60_000L).toLong()
            UsageStatsProvider.SessionInfo(pkg, start, start + time, time)
        }.filter { it.startTimeMs in startMs until endMs }
        val opens = intArrayOf(0, 0, 0, 0, 0, 0, 0, 5, 4, 3, 5, 1, 7, 2, 3, 6, 4, 8, 5, 2, 0, 0, 0, 0)
        val unlocks = intArrayOf(0, 0, 0, 0, 0, 0, 0, 3, 2, 2, 3, 1, 4, 1, 2, 3, 2, 4, 3, 1, 0, 0, 0, 0)
        return UsageStatsProvider.EventCounts(
            sessions.groupingBy { it.packageName }.eachCount(), opens, unlocks.sum(), unlocks, sessions
        )
    }

    fun usedMs(group: RuleGroup): Long? {
        if (!isOn || !group.hasBudget) return null
        val minutes = when (group.budgetMs / 60_000L) {
            60L -> 26
            else -> if (group.waits) 30 else 12
        }
        return minutes * 60_000L
    }
}

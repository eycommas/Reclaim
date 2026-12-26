package com.flx_apps.digitaldetox.ui.screens.usage_stats

import com.flx_apps.digitaldetox.R
import java.time.LocalDate

/**
 * Time frame options for usage stats. [days] is the nominal length of the period; [THIS_MONTH] and
 * [CUSTOM] have none of their own, see [startsOn].
 */
enum class TimeFrame(val days: Int, val labelRes: Int) {
    TODAY(days = 1, labelRes = R.string.usageStats_timeframe_today),
    LAST_7_DAYS(days = 7, labelRes = R.string.usageStats_timeframe_last7Days),
    LAST_14_DAYS(days = 14, labelRes = R.string.usageStats_timeframe_last14Days),
    LAST_30_DAYS(days = 30, labelRes = R.string.usageStats_timeframe_last30Days),
    THIS_MONTH(days = 0, labelRes = R.string.usageStats_timeframe_thisMonth),
    LAST_90_DAYS(days = 90, labelRes = R.string.usageStats_timeframe_last90Days),
    CUSTOM(days = 0, labelRes = R.string.usageStats_timeframe_custom);

    /** The first day of a period that ends [today]. Not for [CUSTOM], which brings its own. */
    fun startsOn(today: LocalDate): LocalDate =
        if (this == THIS_MONTH) today.withDayOfMonth(1) else today.minusDays(days - 1L)
}

/**
 * Historical ranges are a premium perk; only [TimeFrame.TODAY] is free. Tapping a locked frame opens
 * the premium sheet instead of switching (see [PeriodSheet]).
 */
val TimeFrame.isPremium: Boolean get() = this != TimeFrame.TODAY

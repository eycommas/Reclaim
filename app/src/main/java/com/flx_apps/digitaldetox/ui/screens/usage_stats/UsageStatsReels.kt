package com.flx_apps.digitaldetox.ui.screens.usage_stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.flx_apps.digitaldetox.reels.ReelsSettings
import com.flx_apps.digitaldetox.reels.ReelsStore
import java.time.LocalDate

/** The days the screen shows, from [this] state's time frame. */
internal fun UsageStatsUiState.reelDays(): Pair<LocalDate, LocalDate> {
    val today = LocalDate.now()
    return when (timeFrame) {
        TimeFrame.TODAY -> today to today
        TimeFrame.CUSTOM -> customStart to customEnd
        else -> timeFrame.startsOn(today) to today
    }
}

/** Reels counted in the period of [state], per app; read once per period and refresh. */
@Composable
fun rememberReelsInPeriod(state: UsageStatsUiState): Map<String, ReelsStore.Entry> {
    val context = LocalContext.current
    ReelsStore.init(context)
    val (start, end) = state.reelDays()
    return remember(start, end, state.isRefreshing) { ReelsStore.range(start, end) }
}

/** Whether the page shows reels at all: while reels are counted, or the period has counts. */
@Composable
fun hasReelsPage(perApp: Map<String, ReelsStore.Entry>): Boolean {
    val counting by ReelsSettings.counting.collectAsState()
    return counting || perApp.values.any { it.count > 0 }
}

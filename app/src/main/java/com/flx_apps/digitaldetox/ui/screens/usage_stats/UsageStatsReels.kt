package com.flx_apps.digitaldetox.ui.screens.usage_stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.reels.ReelsSettings
import com.flx_apps.digitaldetox.reels.ReelsStore
import com.flx_apps.digitaldetox.util.formatDurationMsShort
import java.time.LocalDate

/** The days the screen shows, from [this] state's time frame. */
private fun UsageStatsUiState.reelDays(): Pair<LocalDate, LocalDate> {
    val today = LocalDate.now()
    return when (timeFrame) {
        TimeFrame.TODAY -> today to today
        TimeFrame.CUSTOM -> customStart to customEnd
        else -> today.minusDays(timeFrame.days - 1L) to today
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

/** Whether the carousel has a reels page: while reels are counted, or the period has counts. */
@Composable
fun hasReelsPage(perApp: Map<String, ReelsStore.Entry>): Boolean {
    val counting by ReelsSettings.counting.collectAsState()
    return counting || perApp.values.any { it.count > 0 }
}

/** The reels page of the carousel: how many, how long, the daily average and the top apps. */
@Composable
fun ReelsCardContent(state: UsageStatsUiState, perApp: Map<String, ReelsStore.Entry>) {
    val context = LocalContext.current
    val total = perApp.values.sumOf { it.count }
    val time = perApp.values.sumOf { it.timeMs }
    val subtitleStyle = MaterialTheme.typography.labelMedium.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = total.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(8.dp))
            Text(pluralStringResource(R.plurals.reels_stats_watched, total), style = subtitleStyle)
        }
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                stringResource(R.string.reels_stats_timeLine, formatDurationMsShort(context, time)),
                style = subtitleStyle
            )
            if (state.effectiveDays > 1 && total > 0) {
                Text(
                    stringResource(
                        R.string.reels_stats_avgLine,
                        total / state.effectiveDays.coerceAtLeast(1)
                    ),
                    style = subtitleStyle
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        ReelsChart(state)
        Spacer(Modifier.height(4.dp))
        if (perApp.isEmpty()) {
            Text(
                stringResource(R.string.reels_stats_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        perApp.entries.sortedByDescending { it.value.count }.take(2).forEach { (pkg, entry) ->
            val label = remember(pkg) {
                runCatching {
                    val pm = context.packageManager
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    pluralStringResource(
                        R.plurals.reels_stats_appLine, entry.count, entry.count,
                        formatDurationMsShort(context, entry.timeMs)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Reels as bars: by hour for a single day (hours are kept from 3.9.1 on, so earlier days show
 * none), by day for longer periods.
 */
@Composable
private fun ReelsChart(state: UsageStatsUiState) {
    val context = LocalContext.current
    val (start, end) = state.reelDays()
    val modifier = Modifier
        .fillMaxWidth()
        .height(100.dp)
        .padding(horizontal = 8.dp)
    if (start == end) {
        val hours = remember(start, state.isRefreshing) { ReelsStore.hoursOf(start) }
        HourBucketsChart(
            buckets = hours,
            modifier = modifier,
            tooltipTextFor = { hour, count -> context.getString(R.string.chart_tooltip_reels, hour, count) }
        )
    } else {
        val byDay = remember(start, end, state.isRefreshing) { ReelsStore.countsByDay(start, end) }
        val formatter = remember { java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.getDefault()) }
        CountByDayChart(
            counts = byDay,
            modifier = modifier,
            tooltipTextFor = { date, count ->
                context.getString(R.string.chart_tooltip_reelsDay, date.format(formatter), count)
            }
        )
    }
}

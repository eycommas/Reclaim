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
        Spacer(Modifier.height(12.dp))
        if (perApp.isEmpty()) {
            Text(
                stringResource(R.string.reels_stats_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        perApp.entries.sortedByDescending { it.value.count }.take(4).forEach { (pkg, entry) ->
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
                    .padding(horizontal = 8.dp, vertical = 4.dp)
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

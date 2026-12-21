package com.flx_apps.digitaldetox.ui.screens.usage_stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.reels.ReelsSettings
import com.flx_apps.digitaldetox.reels.ReelsStore
import com.flx_apps.digitaldetox.util.formatDurationMsShort
import java.time.LocalDate

/** The days the screen shows, from [state]'s time frame. */
private fun UsageStatsUiState.reelDays(): Pair<LocalDate, LocalDate> {
    val today = LocalDate.now()
    return when (timeFrame) {
        TimeFrame.TODAY -> today to today
        TimeFrame.CUSTOM -> customStart to customEnd
        else -> today.minusDays(timeFrame.days - 1L) to today
    }
}

/**
 * Reels in the period: how many, how long, and in which app. Shown while reels are counted, or
 * when the period has counts from before counting was switched off.
 */
@Composable
fun ReelsStatsCard(state: UsageStatsUiState) {
    val context = LocalContext.current
    val counting by ReelsSettings.counting.collectAsState()
    ReelsStore.init(context)
    val (start, end) = state.reelDays()
    val perApp = remember(start, end, state.isRefreshing) { ReelsStore.range(start, end) }
    val total = perApp.values.sumOf { it.count }
    val time = perApp.values.sumOf { it.timeMs }
    if (!counting && total == 0) return

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.reels_stats_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column {
                    Text(
                        total.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        pluralStringResource(R.plurals.reels_stats_watched, total),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column {
                    Text(
                        formatDurationMsShort(context, time),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        stringResource(R.string.reels_stats_time),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.effectiveDays > 1 && total > 0) {
                    Column {
                        Text(
                            (total / state.effectiveDays.coerceAtLeast(1)).toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            stringResource(R.string.usageStats_dailyAverage_short),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (perApp.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.reels_stats_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            perApp.entries.sortedByDescending { it.value.count }.forEach { (pkg, entry) ->
                val label = remember(pkg) {
                    runCatching {
                        val pm = context.packageManager
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        pluralStringResource(R.plurals.reels_stats_appLine, entry.count, entry.count,
                            formatDurationMsShort(context, entry.timeMs)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

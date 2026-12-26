package com.flx_apps.digitaldetox.ui.screens.usage_stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.widgets.PillButton
import com.flx_apps.digitaldetox.ui.widgets.ReclaimSheet
import com.flx_apps.digitaldetox.ui.widgets.SegmentSwitch
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Longer time frames only become selectable once enough history has accumulated. */
const val MIN_DAYS_FOR_30D_FRAME = 23
const val MIN_DAYS_FOR_90D_FRAME = 60
const val MIN_DAYS_FOR_HISTORY_HINT = 30

/**
 * Today, or a longer period: the second half names the one that was picked last and shows it, and
 * the arrow in it opens [PeriodSheet] with the others.
 */
@Composable
fun TimeFrameSelector(
    state: UsageStatsUiState,
    isPremiumUnlocked: Boolean,
    onTimeFrameSelected: (TimeFrame) -> Unit,
    onLockedFrameClicked: (TimeFrame) -> Unit,
    onCustomClicked: () -> Unit,
) {
    var lastPeriod by rememberSaveable { mutableStateOf(TimeFrame.LAST_7_DAYS) }
    if (state.timeFrame != TimeFrame.TODAY) lastPeriod = state.timeFrame
    var choosing by rememberSaveable { mutableStateOf(false) }
    val period = periodName(state, lastPeriod)
    SegmentSwitch(
        options = listOf(true, false),
        selected = state.timeFrame == TimeFrame.TODAY,
        label = { today -> if (today) stringResource(id = R.string.usageStats_timeframe_today) else period },
        onSelected = { today -> onTimeFrameSelected(if (today) TimeFrame.TODAY else lastPeriod) },
        modifier = Modifier.fillMaxWidth(),
        trailing = { today ->
            if (!today) Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 44.dp, height = 34.dp)
                    .clip(CircleShape)
                    .background(LocalContentColor.current.copy(alpha = 0.12f))
                    .clickable(role = Role.Button) { choosing = true }
            ) {
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = stringResource(id = R.string.usageStats_period_title),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    )
    if (choosing) {
        PeriodSheet(
            state = state,
            selected = state.timeFrame.takeIf { it != TimeFrame.TODAY },
            isPremiumUnlocked = isPremiumUnlocked,
            onSelected = { frame ->
                choosing = false
                when {
                    frame.isPremium && !isPremiumUnlocked -> onLockedFrameClicked(frame)
                    frame == TimeFrame.CUSTOM -> onCustomClicked()
                    else -> onTimeFrameSelected(frame)
                }
            },
            onDismiss = { choosing = false }
        )
    }
}

/** "7 days", or the days themselves for a range the user picked. */
@Composable
private fun periodName(state: UsageStatsUiState, frame: TimeFrame): String {
    if (frame != TimeFrame.CUSTOM) return stringResource(id = frame.labelRes)
    val day = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    return "${state.customStart.format(day)} – ${state.customEnd.format(day)}"
}

@Composable
private fun PeriodSheet(
    state: UsageStatsUiState,
    selected: TimeFrame?,
    isPremiumUnlocked: Boolean,
    onSelected: (TimeFrame) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val frames = TimeFrame.entries - TimeFrame.TODAY
    // a month of mostly empty days would read as a month of hardly any screen time
    val available = { frame: TimeFrame ->
        when (frame) {
            TimeFrame.LAST_30_DAYS -> state.availableHistoryDays >= MIN_DAYS_FOR_30D_FRAME
            TimeFrame.LAST_90_DAYS -> state.availableHistoryDays >= MIN_DAYS_FOR_90D_FRAME
            else -> true
        }
    }
    ReclaimSheet(title = stringResource(id = R.string.usageStats_period_title), onDismiss = onDismiss) {
        frames.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { frame ->
                    val on = frame == selected
                    val locked = frame.isPremium && !isPremiumUnlocked
                    PillButton(
                        text = stringResource(id = frame.labelRes),
                        onClick = { onSelected(frame) },
                        enabled = available(frame),
                        color = if (on) scheme.primary else scheme.surfaceContainerHigh,
                        contentColor = if (on) scheme.onPrimary else scheme.onSurface,
                        minHeight = 58.dp, horizontalPadding = 6.dp, modifier = Modifier.weight(1f),
                        leading = if (locked) {
                            {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = stringResource(R.string.premium_chip_lockedLabel),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null
                    )
                }
                repeat(3 - row.size) { Box(modifier = Modifier.weight(1f)) }
            }
        }
        if (frames.any { !available(it) }) {
            Text(
                text = stringResource(id = R.string.usageStats_period_needsHistory),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
    }
}

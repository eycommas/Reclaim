package com.flx_apps.digitaldetox.ui.screens.usage_stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.theme.isAppInDarkTheme
import com.flx_apps.digitaldetox.util.toHrMinString
import kotlin.time.Duration.Companion.milliseconds

/** What Reclaim's steps came to in the period: time in gray, breaks, blocked opens. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetoxImpactContent(detoxImpact: DetoxImpactData) {
    val context = LocalContext.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        detoxImpact.grayscaleTimeMs?.let {
            DetoxMetricChip(
                value = it.milliseconds.toHrMinString(context),
                label = stringResource(R.string.usageStats_grayscaleTime),
                color = colorResource(id = R.color.purple)
            )
        }
        detoxImpact.colorScreenTimeRemainingMs?.let {
            // rounded up to the minute, as the widget shows what is left
            val leftMinutes = (it + 59_999L) / 60_000L
            DetoxMetricChip(
                value = (leftMinutes * 60_000L).milliseconds.toHrMinString(context),
                label = stringResource(R.string.usageStats_colorRemaining),
                color = colorResource(id = R.color.green)
            )
        }
        detoxImpact.doomScrollBreakCount?.let {
            DetoxMetricChip(
                value = it.toString(),
                label = stringResource(R.string.usageStats_scrollBreaks),
                color = colorResource(id = R.color.orange)
            )
        }
        detoxImpact.appsBlockedCount?.let {
            DetoxMetricChip(
                value = it.toString(),
                label = stringResource(R.string.usageStats_blocks),
                color = colorResource(id = R.color.pink)
            )
        }
    }
}

@Composable
fun DetoxMetricChip(label: String, value: String, color: Color) {
    val bgAlpha = if (isAppInDarkTheme()) 0.25f else 0.15f
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = color.copy(alpha = bgAlpha)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                color = color
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = color.copy(alpha = 0.85f)
            )
        }
    }
}

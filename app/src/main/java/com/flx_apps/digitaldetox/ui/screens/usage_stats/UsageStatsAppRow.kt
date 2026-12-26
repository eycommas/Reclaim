package com.flx_apps.digitaldetox.ui.screens.usage_stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.screens.rule_groups.colorRes
import com.flx_apps.digitaldetox.ui.theme.brandTone
import com.flx_apps.digitaldetox.ui.theme.reclaim
import com.flx_apps.digitaldetox.ui.widgets.AppIcon
import com.flx_apps.digitaldetox.util.formatDistance
import com.flx_apps.digitaldetox.util.toHrMinString
import kotlin.time.Duration.Companion.milliseconds

/** What a row's number and bar are about, which is what the list is sorted by. */
enum class RowValue {
    TIME, OPENS, SCROLLING;

    /** The number the bars compare. */
    fun of(app: AppUsageStat): Float = when (this) {
        TIME -> app.totalTimeMs.toFloat()
        OPENS -> app.launchCount.toFloat()
        SCROLLING -> app.scrollIntensityScore
    }
}

/**
 * An app or website with its number and a bar next to the one that has the most.
 * @param share its part of the longest bar, from 0 to 1
 */
@Composable
fun AppUsageRow(
    app: AppUsageStat,
    onClick: () -> Unit,
    share: Float,
    value: RowValue = RowValue.TIME,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UsageItemIcon(item = app, size = 40.dp)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = app.label, style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                Text(
                    text = when (value) {
                        RowValue.TIME -> app.totalTimeMs.milliseconds.toHrMinString(context)
                        RowValue.OPENS -> if (app.isWebsite) {
                            pluralStringResource(R.plurals.usageStats_visits, app.launchCount, app.launchCount)
                        } else {
                            stringResource(R.string.usageStats_launches, app.launchCount)
                        }

                        RowValue.SCROLLING -> stringResource(
                            R.string.usageStats_scrollIntensity_detail, app.scrollEventCount, app.scrollsPerMinute
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium, maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.reclaim.onTile)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(share.coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            val scrolled = value == RowValue.SCROLLING && app.scrollDistanceMeters >= 1.0
            if (app.groups.isNotEmpty() || scrolled) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    app.groups.forEach { GroupChip(it) }
                    if (scrolled) Text(
                        text = formatDistance(context, app.scrollDistanceMeters),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * An app's icon, or for a website a globe of the same size, since a site has no icon DetoxDroid
 * could show without fetching one.
 */
@Composable
fun UsageItemIcon(item: AppUsageStat, size: Dp) {
    if (!item.isWebsite) {
        AppIcon(packageName = item.packageName, size = size, contentDescription = item.label)
        return
    }
    Box(
        modifier = Modifier
            .size(size)
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Language,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(size * 0.58f)
        )
    }
}

/** A group that covers the app, in the color of its strongest step. */
@Composable
fun GroupChip(badge: GroupBadge) {
    val tone = brandTone(badge.step.colorRes)
    Surface(shape = RoundedCornerShape(8.dp), color = tone.container) {
        Text(
            text = badge.name,
            style = MaterialTheme.typography.labelSmall,
            color = tone.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

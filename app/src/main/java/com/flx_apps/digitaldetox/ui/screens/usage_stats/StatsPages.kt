package com.flx_apps.digitaldetox.ui.screens.usage_stats

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.reels.ReelsStore
import com.flx_apps.digitaldetox.ui.theme.cappedSp
import com.flx_apps.digitaldetox.ui.theme.numberStyle
import com.flx_apps.digitaldetox.ui.theme.numberText
import com.flx_apps.digitaldetox.ui.widgets.NumberPickerDialog
import com.flx_apps.digitaldetox.util.appLabel
import com.flx_apps.digitaldetox.util.formatDistance
import com.flx_apps.digitaldetox.util.formatDurationMsShort
import com.flx_apps.digitaldetox.util.scrollComparisonText
import com.flx_apps.digitaldetox.util.toHrMinString
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

// The cards behind the first one on the statistics page. Each says one thing in a large number and
// shows where it comes from in the same flat bars; none has a color of its own.

private fun hourName(hour: Int) = "%02d:00–%02d:00".format(hour, (hour + 1) % 24)

private val HourAxis = listOf("00", "06", "12", "18", "24")

/** A number per slot, with the largest named in the note and a tap showing any other. */
@Composable
private fun SlotsPage(
    title: String,
    bars: List<Bar>,
    number: String,
    note: String?,
    text: (Long) -> String,
    axis: List<String>,
    axisPerBar: Boolean,
) {
    var picked by remember(bars.map { it.value }) { mutableStateOf<Int?>(null) }
    val bar = picked?.let { bars.getOrNull(it) }
    StatsPageCard(
        title = bar?.name ?: title,
        number = bar?.let { text(it.value) } ?: number,
        note = note.takeIf { bar == null }
    ) {
        Bars(
            values = bars.map { it.value },
            strong = bars.indices.maxByOrNull { bars[it].value } ?: -1,
            picked = picked, description = title,
            onPick = { picked = if (picked == it) null else it },
            modifier = Modifier.weight(1f)
        )
        BarAxis(names = axis, perBar = axisPerBar)
    }
}

@Composable
private fun HoursPage(title: String, buckets: IntArray, total: Int) = SlotsPage(
    title = title,
    bars = buckets.mapIndexed { hour, count -> Bar(count.toLong(), hourName(hour)) },
    number = total.toString(),
    note = buckets.indices.maxByOrNull { buckets[it] }?.let {
        stringResource(id = R.string.stats_mostAround, hourName(it))
    },
    text = { it.toString() },
    axis = HourAxis, axisPerBar = false
)

@Composable
internal fun OpensByHourPage(state: UsageStatsUiState) =
    HoursPage(stringResource(id = R.string.usageStats_timeOfDay), state.hourBuckets, state.hourBuckets.sum())

@Composable
internal fun UnlocksByHourPage(state: UsageStatsUiState) =
    HoursPage(stringResource(id = R.string.stats_unlocksByHour), state.unlockHourBuckets, state.unlockCount)

@Composable
internal fun WeekdaysPage(state: UsageStatsUiState) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val days = DayOfWeek.values()
    val averages = state.weekdayAverages
    val most = averages.indices.maxByOrNull { averages[it] } ?: 0
    SlotsPage(
        title = stringResource(id = R.string.usageStats_weekdayAverages),
        bars = averages.mapIndexed { index, ms -> Bar(ms.toLong(), days[index].getDisplayName(TextStyle.FULL, locale)) },
        number = averages[most].toLong().milliseconds.toHrMinString(context),
        note = stringResource(id = R.string.stats_mostOn, days[most].getDisplayName(TextStyle.FULL, locale)),
        text = { it.milliseconds.toHrMinString(context) },
        axis = days.map { it.getDisplayName(TextStyle.SHORT, locale) }, axisPerBar = true
    )
}

/** A name, a value and how much of the largest it is. */
private class Share(val name: String, val value: String, val share: Float)

@Composable
private fun ShareRow(row: Share, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Column(modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = row.name, style = MaterialTheme.typography.labelMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            Text(text = row.value, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
        Box(
            modifier = Modifier
                .padding(top = 3.dp)
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.28f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(row.share.coerceIn(0.02f, 1f))
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/** The rest of a card, with its rows spread evenly over it. */
@Composable
private fun ColumnScope.Spread(content: @Composable ColumnScope.() -> Unit) = Column(
    verticalArrangement = Arrangement.SpaceEvenly,
    modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(top = 8.dp),
    content = content
)

/** How many of [rows] fit a card: one less once the user's text is a good deal larger. */
@Composable
private fun fitting(rows: Int) = if (LocalDensity.current.fontScale > 1.25f) rows - 1 else rows

/** The categories, two next to each other, so all of the usual ones find room. */
@Composable
internal fun CategoriesPage(state: UsageStatsUiState) {
    val total = state.categoryDistribution.values.sum().coerceAtLeast(1L)
    val entries = state.categoryDistribution.entries.sortedByDescending { it.value }
    val top = entries.firstOrNull() ?: return
    val percent = { ms: Long -> percentText(ms.toFloat() / total) }
    StatsPageCard(
        title = stringResource(id = R.string.usageStats_appCategories),
        number = percent(top.value), note = top.key
    ) {
        Spread {
            entries.take(fitting(4) * 2).chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    pair.forEach { (name, ms) ->
                        ShareRow(Share(name, percent(ms), ms.toFloat() / top.value), Modifier.weight(1f))
                    }
                    if (pair.size == 1) Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun percentText(share: Float): String = NumberFormat.getPercentInstance(Locale.getDefault()).format(share)

@Composable
internal fun ReelsByAppPage(state: UsageStatsUiState, perApp: Map<String, ReelsStore.Entry>) {
    val context = LocalContext.current
    val total = perApp.values.sumOf { it.count }
    val apps = perApp.entries.filter { it.value.count > 0 }.sortedByDescending { it.value.count }
    val time = stringResource(
        id = R.string.reels_stats_timeLine, formatDurationMsShort(context, perApp.values.sumOf { it.timeMs })
    )
    val average = if (state.effectiveDays > 1) {
        "\n" + stringResource(id = R.string.reels_stats_avgLine, total / state.effectiveDays)
    } else ""
    StatsPageCard(
        title = stringResource(id = R.string.reels_stats_title), number = total.toString(), note = time + average
    ) {
        Spread {
            apps.take(fitting(4)).forEach { (packageName, entry) ->
                val name = remember(packageName) { context.appLabel(packageName) }
                val value = pluralStringResource(
                    id = R.plurals.reels_stats_appLine, entry.count, entry.count,
                    formatDurationMsShort(context, entry.timeMs)
                )
                ShareRow(Share(name, value, entry.count.toFloat() / apps.first().value.count))
            }
        }
    }
}

/** A field on a card, a shade off it. */
@Composable
private fun RowScope.Field(number: String, label: String) = Column(
    verticalArrangement = Arrangement.Center,
    modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
        .clip(FieldShape)
        .background(LocalContentColor.current.copy(alpha = 0.14f))
        .padding(horizontal = 16.dp, vertical = 8.dp)
) {
    Text(text = numberText(number), style = numberStyle(cappedSp(27f)), maxLines = 1)
    Text(
        text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1,
        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp)
    )
}

private val FieldShape = RoundedCornerShape(20.dp)

/** What Reclaim's steps came to in the period: time in gray, breaks, blocked opens. */
@Composable
internal fun ImpactPage(impact: DetoxImpactData) {
    val context = LocalContext.current
    val fields = listOfNotNull(
        impact.grayscaleTimeMs?.let { it.milliseconds.toHrMinString(context) to R.string.usageStats_grayscaleTime },
        impact.colorScreenTimeRemainingMs?.let {
            // rounded up to the minute, as the widget shows what is left
            val leftMinutes = (it + 59_999L) / 60_000L
            (leftMinutes * 60_000L).milliseconds.toHrMinString(context) to R.string.usageStats_colorRemaining
        },
        impact.doomScrollBreakCount?.let { it.toString() to R.string.usageStats_scrollBreaks },
        impact.appsBlockedCount?.let { it.toString() to R.string.usageStats_blocks },
    )
    StatsPageCard(title = stringResource(id = R.string.usageStats_detoxImpact)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .padding(top = 12.dp)
        ) {
            fields.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    pair.forEach { (number, label) -> Field(number, stringResource(id = label)) }
                }
            }
        }
    }
}

/**
 * The period's numbers as something tangible: the distance scrolled next to a landmark, and what
 * the time is worth at the user's own hourly rate, once they name one.
 */
@Composable
internal fun PerspectivePage(state: UsageStatsUiState, onHourlyRateChanged: (Int) -> Unit) {
    val context = LocalContext.current
    var picksRate by remember { mutableStateOf(false) }
    if (picksRate) {
        val offLabel = stringResource(R.string.usageStats_timeValue_off)
        NumberPickerDialog(
            titleText = stringResource(R.string.usageStats_timeValue_setup),
            initialValue = state.hourlyRate,
            range = 0..500 step 5,
            label = { rate -> if (rate == 0) offLabel else ratePerHour(context, rate) },
            onValueSelected = onHourlyRateChanged,
            onDismissRequest = { picksRate = false }
        )
    }
    val meters = state.scrollDistanceMeters
    val scrolled = meters >= MIN_ODOMETER_METERS
    StatsPageCard(
        title = stringResource(id = R.string.usageStats_perspective),
        number = if (scrolled) formatDistance(context, meters) else null,
        note = if (scrolled) stringResource(id = R.string.usageStats_odometer_label) else null
    ) {
        if (scrolled) scrollComparisonText(context, meters)?.let {
            Text(
                text = it, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(top = 14.dp)
                .weight(1f)
                .fillMaxWidth()
                .clip(FieldShape)
                .background(LocalContentColor.current.copy(alpha = 0.14f))
                .clickable(role = Role.Button) { picksRate = true }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            val worth = state.hourlyRate > 0
            Column(modifier = Modifier.weight(1f)) {
                if (worth) Text(
                    text = formatMoney(state.totalScreenTime / MS_PER_HOUR * state.hourlyRate),
                    style = numberStyle(cappedSp(30f)), maxLines = 1
                ) else Text(
                    text = stringResource(id = R.string.usageStats_timeValue_setup),
                    style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (worth) {
                        stringResource(id = R.string.usageStats_timeValue_label, ratePerHour(context, state.hourlyRate))
                    } else stringResource(id = R.string.usageStats_timeValue_hint),
                    style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            Icon(
                Icons.Default.Edit, contentDescription = stringResource(id = R.string.usageStats_timeValue_setup),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** The apps scrolled through hardest, by [AppUsageStat.scrollIntensityScore]. */
@Composable
internal fun ScrollingPage(state: UsageStatsUiState) {
    val apps = remember(state.topApps) {
        state.topApps.filter { it.scrollIntensityScore > 0f }.sortedByDescending { it.scrollIntensityScore }
    }
    val most = apps.firstOrNull()?.scrollIntensityScore ?: return
    StatsPageCard(title = stringResource(id = R.string.usageStats_scrollIntensity)) {
        Spread {
            apps.take(fitting(5)).forEach { app ->
                val detail = stringResource(
                    id = R.string.usageStats_scrollIntensity_detail, app.scrollEventCount, app.scrollsPerMinute
                )
                ShareRow(Share(app.label, detail, app.scrollIntensityScore / most))
            }
        }
    }
}

/** Whether the perspective page has anything to show for this state. */
internal fun hasPerspectiveContent(state: UsageStatsUiState): Boolean =
    state.scrollDistanceMeters >= MIN_ODOMETER_METERS || state.totalScreenTime > 0

private const val MIN_ODOMETER_METERS = 1.0
private const val MS_PER_HOUR = 3_600_000.0

private fun ratePerHour(context: Context, rate: Int): String =
    context.getString(R.string.usageStats_ratePerHour, formatMoney(rate.toDouble()))

private fun formatMoney(amount: Double): String =
    NumberFormat.getCurrencyInstance(Locale.getDefault()).apply { maximumFractionDigits = 0 }.format(amount)

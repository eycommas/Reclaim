package com.flx_apps.digitaldetox.ui.screens.usage_stats

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.reels.ReelsStore
import com.flx_apps.digitaldetox.ui.screens.home.vsYesterdayText
import com.flx_apps.digitaldetox.ui.theme.cappedSp
import com.flx_apps.digitaldetox.ui.theme.numberStyle
import com.flx_apps.digitaldetox.ui.theme.numberText
import com.flx_apps.digitaldetox.ui.theme.reclaim
import com.flx_apps.digitaldetox.ui.widgets.PageGap
import com.flx_apps.digitaldetox.ui.widgets.Tile
import com.flx_apps.digitaldetox.util.toHrMinString
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

/** What the large card of the statistics page counts. */
enum class StatsMetric(@StringRes val label: Int, @StringRes val shortLabel: Int) {
    SCREEN_TIME(R.string.usageStats_screenTime, R.string.metric_screen),
    UNLOCKS(R.string.usageStats_screenUnlocks, R.string.metric_unlocks),
    REELS(R.string.reels_title, R.string.metric_reels),
}

/** Longer periods than this get a bar per week: a bar per day would be a hairline. */
private const val MAX_DAY_BARS = 45

/** One bar: an hour of today, a day, or the average day of a week. */
internal class Bar(val value: Long, val name: String, /** The day a tap on it leads to. */ val day: LocalDate? = null)

private class Headline(
    val bars: List<Bar>,
    /** The bar that stands out while none is picked: now, today, or the latest. */
    val current: Int,
    /** What the large number says: a day's total, or the average day of a period. */
    val number: Long,
    val axis: List<String>,
    /** Whether each bar has its name below it, rather than a few names spread over the width. */
    val axisPerBar: Boolean,
)

private fun valueText(context: Context, metric: StatsMetric, value: Long): String =
    if (metric == StatsMetric.SCREEN_TIME) value.milliseconds.toHrMinString(context) else value.toString()

/** [valueText] for a third of the width: "2:41" rather than hours and minutes spelled out. */
private fun tileText(context: Context, metric: StatsMetric, value: Long): String {
    val minutes = value / 60_000L
    return if (metric == StatsMetric.SCREEN_TIME && minutes >= 60) "%d:%02d".format(minutes / 60, minutes % 60)
    else valueText(context, metric, value)
}

private fun headlineOf(state: UsageStatsUiState, metric: StatsMetric, todayLabel: String): Headline {
    val (start, end) = state.reelDays()
    val today = LocalDate.now()
    val locale = Locale.getDefault()
    if (start == end && state.timeFrame == TimeFrame.TODAY) {
        val hours = when (metric) {
            StatsMetric.SCREEN_TIME -> state.screenTimeByHour.takeIf { it.size == 24 }?.toList() ?: List(24) { 0L }
            StatsMetric.UNLOCKS -> state.unlockHourBuckets.map { it.toLong() }
            StatsMetric.REELS -> ReelsStore.hoursOf(today).map { it.toLong() }
        }
        return Headline(
            bars = hours.mapIndexed { hour, value -> Bar(value, "%02d:00–%02d:00".format(hour, (hour + 1) % 24)) },
            current = LocalTime.now().hour,
            number = when (metric) {
                StatsMetric.SCREEN_TIME -> state.totalScreenTime
                StatsMetric.UNLOCKS -> state.unlockCount.toLong()
                StatsMetric.REELS -> ReelsStore.countToday().toLong()
            },
            axis = listOf("00", "06", "12", "18", "24"),
            axisPerBar = false
        )
    }
    val days = generateSequence(start) { it.plusDays(1) }.takeWhile { it <= end }.toList()
    val perDay: Map<LocalDate, Long> = when (metric) {
        StatsMetric.SCREEN_TIME -> state.byDay.associate { it.date to it.totalTimeMs }
        StatsMetric.UNLOCKS -> state.unlocksByDay.mapValues { it.value.toLong() }
        StatsMetric.REELS -> ReelsStore.countsByDay(start, end).associate { (date, count) -> date to count.toLong() }
    }
    val dayName = DateTimeFormatter.ofPattern("d MMM", locale)
    // the unlocks and the screen time go by the page's own totals, which know more than the days
    val sum = when (metric) {
        StatsMetric.SCREEN_TIME -> state.totalScreenTime
        StatsMetric.UNLOCKS -> maxOf(state.unlocksByDay.values.sum(), if (state.selectedDay == null) state.unlockCount else 0).toLong()
        StatsMetric.REELS -> perDay.values.sum()
    }
    val bars = if (days.size > MAX_DAY_BARS) {
        // counted back from the last day, so the newest bar is a full week
        days.reversed().chunked(7).filter { it.size == 7 }.reversed().map { week ->
            Bar(week.sumOf { perDay[it] ?: 0L } / week.size, "${week.last().format(dayName)} – ${week.first().format(dayName)}")
        }
    } else {
        days.map { Bar(perDay[it] ?: 0L, "${it.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)}, ${it.format(dayName)}", it) }
    }
    val perBar = days.size <= 7
    return Headline(
        bars = bars,
        current = bars.lastIndex,
        // the days before Reclaim kept a record say nothing about an average day
        number = sum / state.byDay.count { it.totalTimeMs > 0L }.coerceAtLeast(1),
        axis = if (perBar) {
            days.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) }
        } else {
            listOf(
                days.first().format(dayName), days[days.size / 2].format(dayName),
                if (end == today) todayLabel else days.last().format(dayName)
            )
        },
        axisPerBar = perBar
    )
}

/**
 * The number the page is about, large, over a bar per hour, day or week. A tap on a bar puts that
 * one in the large number's place; on a day it narrows the rest of the page to it as well.
 */
@Composable
fun StatsHeadline(
    state: UsageStatsUiState,
    metric: StatsMetric,
    onDaySelected: (LocalDate?) -> Unit,
) {
    val context = LocalContext.current
    ReelsStore.init(context)
    val todayLabel = stringResource(id = R.string.usageStats_axis_today)
    val headline = remember(state, metric, todayLabel) { headlineOf(state, metric, todayLabel) }
    var pickedBar by remember(metric, state.timeFrame, state.customStart, state.customEnd) {
        mutableStateOf<Int?>(null)
    }
    // days are picked by the page, which filters its lists by them; hours and weeks only here
    val picked = if (state.selectedDay != null) {
        headline.bars.indexOfFirst { it.day == state.selectedDay }.takeIf { it >= 0 }
    } else pickedBar
    val bar = picked?.let { headline.bars.getOrNull(it) }
    val isToday = state.timeFrame == TimeFrame.TODAY
    StatsPageCard(
        title = when {
            bar != null -> bar.name
            isToday -> stringResource(id = metric.label)
            else -> stringResource(id = R.string.usageStats_perDay, stringResource(id = metric.label))
        },
        number = valueText(context, metric, bar?.value ?: headline.number),
        note = if (bar == null) comparison(context, state, metric) else null
    ) {
        Bars(
            values = headline.bars.map { it.value }, strong = headline.current, picked = picked,
            description = stringResource(id = metric.label),
            onPick = { index ->
                val day = headline.bars[index].day
                if (day != null) onDaySelected(if (state.selectedDay == day) null else day)
                else pickedBar = if (pickedBar == index) null else index
            },
            modifier = Modifier.weight(1f)
        )
        BarAxis(names = headline.axis, perBar = headline.axisPerBar)
    }
}

/** The card all numbers of the statistics page share: a line on what it is, and the number large. */
@Composable
internal fun StatsPageCard(
    title: String,
    number: String? = null,
    note: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Tile(
        color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 16.dp),
        modifier = Modifier.height(statsCardHeight())
    ) {
        Text(
            text = title, style = MaterialTheme.typography.bodyMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (number != null) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = numberText(number), style = numberStyle(cappedSp(44f)), maxLines = 1)
                Text(
                    text = note.orEmpty(), style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 6.dp)
                )
            }
        }
        content()
    }
}

/** One height for all of them, so nothing below moves while they are swiped through. */
@Composable
private fun statsCardHeight(): Dp = with(LocalDensity.current) {
    val texts = 21.sp.toDp() + 18.sp.toDp() + maxOf(cappedSp(42f).toDp(), 42.sp.toDp() + 6.dp)
    texts + 18.dp + 16.dp + 14.dp + 116.dp + 8.dp
}

/** What the bars stand for: a name below each, or a few spread over the width. */
@Composable
internal fun BarAxis(names: List<String>, perBar: Boolean) = Row(
    horizontalArrangement = if (perBar) Arrangement.Start else Arrangement.SpaceBetween,
    modifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp)
) {
    names.forEach { name ->
        Text(
            text = name, style = MaterialTheme.typography.labelMedium, maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = if (perBar) Modifier.weight(1f) else Modifier
        )
    }
}

/** Against yesterday by this time, or against the period before, per day. */
private fun comparison(context: Context, state: UsageStatsUiState, metric: StatsMetric): String? {
    val today = state.timeFrame == TimeFrame.TODAY
    val days = state.effectiveDays.coerceAtLeast(1)
    return when (metric) {
        StatsMetric.SCREEN_TIME -> state.totalDelta?.let { delta ->
            if (today) return vsYesterdayText(context, delta)
            val minutes = abs(delta / days) / 60_000L
            if (minutes < 1L) return context.getString(R.string.vsPrevious_same)
            context.getString(
                if (delta < 0L) R.string.vsPrevious_less else R.string.vsPrevious_more,
                (minutes * 60_000L).milliseconds.toHrMinString(context)
            )
        }

        StatsMetric.UNLOCKS -> state.unlockDelta?.let { delta ->
            val count = abs(delta) / (if (today) 1 else days)
            context.getString(
                when {
                    count == 0 -> if (today) R.string.vsYesterday_same else R.string.vsPrevious_same
                    delta < 0 -> if (today) R.string.vsYesterday_less else R.string.vsPrevious_less
                    else -> if (today) R.string.vsYesterday_more else R.string.vsPrevious_more
                }, count.toString()
            )
        }

        StatsMetric.REELS -> null
    }
}

/** Flat bars; the [picked] one stands out, or [strong] while none is. */
@Composable
internal fun Bars(
    values: List<Long>, strong: Int, picked: Int?, description: String, onPick: (Int) -> Unit, modifier: Modifier
) {
    val color = MaterialTheme.colorScheme.onPrimary
    val count = values.size
    if (count == 0) return
    val max = values.max().coerceAtLeast(1L)
    val grown = remember { Animatable(0f) }
    // on new values only: a refresh that finds the same numbers leaves the bars standing
    LaunchedEffect(values) {
        grown.snapTo(0f)
        grown.animateTo(1f, tween(durationMillis = 500, easing = FastOutSlowInEasing))
    }
    val bright = picked ?: strong
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .semantics { contentDescription = description }
            .pointerInput(values, onPick) {
                detectTapGestures { tap ->
                    onPick((tap.x / size.width * count).toInt().coerceIn(0, count - 1))
                }
            }
    ) {
        val gap = (if (count <= 7) 10.dp else if (count <= 14) 6.dp else 3.dp).toPx()
        val width = (size.width - gap * (count - 1)) / count
        val radius = CornerRadius(minOf(width / 2f, 12.dp.toPx()))
        val stub = 4.dp.toPx()
        values.forEachIndexed { index, value ->
            val height = if (value <= 0L) stub
            else (size.height * value / max * grown.value).coerceAtLeast(stub * 1.5f)
            drawRoundRect(
                color = color,
                topLeft = Offset(index * (width + gap), size.height - height),
                size = Size(width, height),
                cornerRadius = radius,
                alpha = if (index == picked) 1f else if (value <= 0L) 0.28f else if (index == bright) 1f else 0.6f
            )
        }
    }
}

/**
 * The three numbers of the period, each of which turns the cards above to its own.
 * @param selected the one that is up there; null while the card shows something else
 */
@Composable
fun MetricTiles(
    state: UsageStatsUiState,
    selected: StatsMetric?,
    metrics: List<StatsMetric>,
    onSelected: (StatsMetric) -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(PageGap),
        modifier = Modifier.height(IntrinsicSize.Min)
    ) {
        metrics.forEach { metric ->
            val on = metric == selected
            val headline = remember(state, metric) { headlineOf(state, metric, "") }
            Tile(
                color = if (on) scheme.inverseSurface else MaterialTheme.reclaim.tile,
                contentColor = if (on) scheme.inverseOnSurface else scheme.onSurface,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                onClick = { onSelected(metric) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Text(
                    text = numberText(tileText(context, metric, headline.number)),
                    style = numberStyle(cappedSp(24f)).copy(lineHeight = 28.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(id = metric.shortLabel),
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

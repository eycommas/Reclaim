package com.flx_apps.digitaldetox.ui.screens.usage_stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.widgets.Tile
import com.flx_apps.digitaldetox.ui.widgets.TileShape

/**
 * Fixed height of the whole carousel card content (header + chart). Keeping it constant across
 * pages — instead of sizing each chart individually — ensures all cards line up regardless of
 * whether their header has a subtitle.
 */
val CAROUSEL_CARD_HEIGHT = 280.dp
val CARD_SHAPE = TileShape
val CARD_INNER_PADDING = 16.dp

/**
 * Test tag on the trends [HorizontalPager]. Lets the store-screenshot generator swipe the carousel
 * to a specific page (e.g. "In Perspective") by targeting the pager itself rather than the root.
 */
const val TrendsCarouselTestTag = "trendsCarousel"

private enum class TrendsPage(val titleRes: Int) {
    DETOX_IMPACT(R.string.usageStats_detoxImpact),
    PERSPECTIVE(R.string.usageStats_perspective),
    TIME_OF_DAY(R.string.usageStats_timeOfDay),
    WEEKDAY(R.string.usageStats_weekdayAverages),
    UNLOCKS(R.string.usageStats_screenUnlocks),
    REELS(R.string.reels_stats_title),
    CATEGORIES(R.string.usageStats_appCategories),
    SCROLL_INTENSITY(R.string.usageStats_scrollIntensity)
}

@Composable
fun TrendsCarousel(
    state: UsageStatsUiState,
    onHourlyRateChanged: (Int) -> Unit
) {
    // a week has each weekday once, which its bars on the card above show already
    val showWeekday = state.effectiveDays > 7
    val reelsInPeriod = rememberReelsInPeriod(state)
    val showReels = hasReelsPage(reelsInPeriod)
    val pages = buildList {
        if (state.detoxImpact != null) add(TrendsPage.DETOX_IMPACT)
        if (hasPerspectiveContent(state)) add(TrendsPage.PERSPECTIVE)
        if (state.hourBuckets.sum() > 0) add(TrendsPage.TIME_OF_DAY)
        if (showWeekday) add(TrendsPage.WEEKDAY)
        if (state.unlockCount > 0) add(TrendsPage.UNLOCKS)
        if (showReels) add(TrendsPage.REELS)
        if (state.categoryDistribution.isNotEmpty()) add(TrendsPage.CATEGORIES)
        if (state.topApps.any { it.scrollIntensityScore > 0f }) add(TrendsPage.SCROLL_INTENSITY)
    }

    if (pages.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { pages.size })

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TrendsCarouselTestTag),
            pageSpacing = 8.dp,
        ) { pageIndex ->
            val page = pages[pageIndex]
            StatsCard(modifier = Modifier.height(CAROUSEL_CARD_HEIGHT)) {
                when (page) {
                    TrendsPage.PERSPECTIVE -> Column {
                        Text(
                            stringResource(R.string.usageStats_perspective),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            stringResource(R.string.usageStats_perspective_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    TrendsPage.SCROLL_INTENSITY -> Column {
                        Text(
                            stringResource(R.string.usageStats_scrollIntensity),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            stringResource(R.string.usageStats_scrollIntensity_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    else -> Text(
                        stringResource(page.titleRes),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    when (page) {
                        TrendsPage.DETOX_IMPACT -> state.detoxImpact?.let { DetoxImpactContent(it) }

                        TrendsPage.PERSPECTIVE -> PerspectiveCardContent(
                            totalScreenTimeMs = state.totalScreenTime,
                            scrollDistanceMeters = state.scrollDistanceMeters,
                            hourlyRate = state.hourlyRate,
                            onHourlyRateChanged = onHourlyRateChanged
                        )

                        TrendsPage.TIME_OF_DAY -> TimeOfDayBarChart(state.hourBuckets)

                        TrendsPage.WEEKDAY -> WeekdayAveragesChart(state.weekdayAverages)

                        TrendsPage.UNLOCKS -> ScreenUnlocksChart(
                            unlockCount = state.unlockCount,
                            unlockDelta = state.unlockDelta,
                            unlockHourBuckets = state.unlockHourBuckets
                        )

                        TrendsPage.REELS -> ReelsCardContent(state, reelsInPeriod)

                        TrendsPage.CATEGORIES -> CategoryDonutChart(state.categoryDistribution)

                        TrendsPage.SCROLL_INTENSITY -> ScrollIntensityChart(state.topApps)
                    }
                }
            }
        }
        if (pages.size > 1) {
            PageDots(
                currentPage = pagerState.currentPage,
                pageCount = pages.size,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Set inside a tile, where a [StatsCard] is only its content: a card on a card has no edge. */
val LocalInsideTile = staticCompositionLocalOf { false }

@Composable
fun StatsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    if (LocalInsideTile.current) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
        return
    }
    Tile(contentPadding = PaddingValues(CARD_INNER_PADDING)) {
        // the padding is the tile's, so a height passed via [modifier] is the content's own
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}

@Composable
private fun PageDots(currentPage: Int, pageCount: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { i ->
            val selected = currentPage == i
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(if (selected) 6.dp else 5.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

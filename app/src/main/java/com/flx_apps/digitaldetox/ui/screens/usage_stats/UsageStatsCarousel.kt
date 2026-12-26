package com.flx_apps.digitaldetox.ui.screens.usage_stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.reels.ReelsStore
import com.flx_apps.digitaldetox.ui.widgets.PageGap
import com.flx_apps.digitaldetox.ui.widgets.Tile
import java.time.LocalDate

/**
 * Test tag on the cards' [HorizontalPager]. Lets the store-screenshot generator swipe to a
 * specific card by targeting the pager itself rather than the root.
 */
const val TrendsCarouselTestTag = "trendsCarousel"

/** The cards at the top of the statistics page, in the order they are swiped through. */
internal enum class StatsPage {
    /** The metric picked below the cards, by hour, day or week. */
    HEADLINE,
    OPENS_BY_HOUR,
    WEEKDAYS,
    CATEGORIES,
    UNLOCKS_BY_HOUR,
    REELS_BY_APP,
    IMPACT,
    PERSPECTIVE,
    SCROLLING,
}

/** The cards that have something to say about the period of [state]. */
internal fun statsPages(state: UsageStatsUiState, reelsInPeriod: Map<String, ReelsStore.Entry>) = buildList {
    add(StatsPage.HEADLINE)
    if (state.hourBuckets.sum() > 0) add(StatsPage.OPENS_BY_HOUR)
    // a week has each weekday once, which the bars on the first card show already
    if (state.effectiveDays > 7 && state.weekdayAverages.any { it > 0f }) add(StatsPage.WEEKDAYS)
    if (state.categoryDistribution.isNotEmpty()) add(StatsPage.CATEGORIES)
    // today's hours are on the first card
    if (state.timeFrame != TimeFrame.TODAY && state.unlockHourBuckets.sum() > 0) add(StatsPage.UNLOCKS_BY_HOUR)
    if (reelsInPeriod.values.any { it.count > 0 }) add(StatsPage.REELS_BY_APP)
    if (state.detoxImpact != null) add(StatsPage.IMPACT)
    if (hasPerspectiveContent(state)) add(StatsPage.PERSPECTIVE)
    if (state.topApps.any { it.scrollIntensityScore > 0f }) add(StatsPage.SCROLLING)
}

@Composable
internal fun StatsPager(
    pages: List<StatsPage>,
    pagerState: PagerState,
    state: UsageStatsUiState,
    metric: StatsMetric,
    reelsInPeriod: Map<String, ReelsStore.Entry>,
    onDaySelected: (LocalDate?) -> Unit,
    onHourlyRateChanged: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(PageGap)) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = PageGap,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TrendsCarouselTestTag)
        ) { index ->
            // the period can lose a card while the pager still draws it
            when (pages.getOrNull(index)) {
                StatsPage.HEADLINE -> StatsHeadline(state, metric, onDaySelected)
                StatsPage.OPENS_BY_HOUR -> OpensByHourPage(state)
                StatsPage.WEEKDAYS -> WeekdaysPage(state)
                StatsPage.CATEGORIES -> CategoriesPage(state)
                StatsPage.UNLOCKS_BY_HOUR -> UnlocksByHourPage(state)
                StatsPage.REELS_BY_APP -> ReelsByAppPage(state, reelsInPeriod)
                StatsPage.IMPACT -> state.detoxImpact?.let { ImpactPage(it) }
                StatsPage.PERSPECTIVE -> PerspectivePage(state, onHourlyRateChanged)
                StatsPage.SCROLLING -> ScrollingPage(state)
                null -> Unit
            }
        }
        if (pages.size > 1) PageDots(currentPage = pagerState.currentPage, pageCount = pages.size)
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
    Tile(contentPadding = PaddingValues(16.dp)) {
        // the padding is the tile's, so a height passed via [modifier] is the content's own
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}

@Composable
private fun PageDots(currentPage: Int, pageCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { i ->
            val selected = currentPage == i
            Box(
                modifier = Modifier
                    .size(width = if (selected) 18.dp else 6.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

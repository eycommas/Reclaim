package com.flx_apps.digitaldetox.ui.screens.usage_stats

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.premium.PremiumManager
import com.flx_apps.digitaldetox.premium.PremiumSheetController
import com.flx_apps.digitaldetox.review.AppReviewController
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavViewModel
import com.flx_apps.digitaldetox.ui.theme.reclaim
import com.flx_apps.digitaldetox.ui.widgets.PageGap
import com.flx_apps.digitaldetox.ui.widgets.PageHeader
import com.flx_apps.digitaldetox.ui.widgets.PageMargin
import com.flx_apps.digitaldetox.ui.widgets.SegmentSwitch
import com.flx_apps.digitaldetox.ui.widgets.Tile
import com.flx_apps.digitaldetox.ui.widgets.apps.AppListTab
import com.flx_apps.digitaldetox.util.NavigationUtil
import com.flx_apps.digitaldetox.util.RestrictedSettingsUtil
import com.flx_apps.digitaldetox.util.UsageAccessUtil
import dev.olshevski.navigation.reimagined.hilt.hiltViewModel
import kotlinx.coroutines.launch

/** How many apps or websites the most-used list shows before "Show more". */
internal const val TOP_ITEMS_PREVIEW_COUNT = 10

private enum class TopAppsSort(val labelRes: Int, val value: RowValue) {
    SCREEN_TIME(R.string.usageStats_sort_screenTime, RowValue.TIME),
    OPENS(R.string.usageStats_sort_opens, RowValue.OPENS),
    SCROLL_INTENSITY(R.string.usageStats_sort_scrollIntensity, RowValue.SCROLLING)
}

/** The statistics page: cards to swipe through, one number large on each, and the apps behind them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsTab(
    navViewModel: NavViewModel = NavViewModel.navViewModel(),
    viewModel: UsageStatsViewModel = hiltViewModel()
) {
    val state = viewModel.uiState.collectAsState().value
    val isPremiumUnlocked by PremiumManager.isPremiumUnlocked.collectAsState()
    val selectedApp = remember { mutableStateOf<AppUsageStat?>(null) }
    val showCustomPicker = remember { mutableStateOf(false) }
    val exclusionsShown = remember { mutableStateOf(false) }
    var appToOpen by remember { mutableStateOf<String?>(null) }
    var listTab by rememberSaveable { mutableStateOf(AppListTab.APPS) }
    var sortMode by remember { mutableStateOf(TopAppsSort.SCREEN_TIME) }
    var sortExpanded by remember { mutableStateOf(false) }
    val sortedApps = remember(state.topApps, sortMode) {
        when (sortMode) {
            TopAppsSort.SCREEN_TIME -> state.topApps.sortedByDescending { it.totalTimeMs }
            TopAppsSort.OPENS -> state.topApps.sortedByDescending { it.launchCount }
            TopAppsSort.SCROLL_INTENSITY -> state.topApps.sortedByDescending { it.scrollIntensityScore }
        }
    }
    // websites have no scrolling of their own to sort by, so that order keeps them by time
    val sortedWebsites = remember(state.topWebsites, sortMode) {
        if (sortMode == TopAppsSort.OPENS) state.topWebsites.sortedByDescending { it.launchCount }
        else state.topWebsites.sortedByDescending { it.totalTimeMs }
    }

    LaunchedEffect(Unit) { viewModel.refresh(force = true) }
    // what a link to this page asks it to open with
    LaunchedEffect(navViewModel.pendingStats) {
        val asked = navViewModel.takePendingStats() ?: return@LaunchedEffect
        if (asked.showExclusions) exclusionsShown.value = true
        asked.openApp?.let {
            appToOpen = it
            viewModel.setTimeFrame(TimeFrame.TODAY)
        }
    }
    // a link from the widget names an app, whose details open once the numbers have it
    LaunchedEffect(state.topApps, appToOpen) {
        val packageName = appToOpen ?: return@LaunchedEffect
        state.topApps.find { it.packageName == packageName }?.let {
            selectedApp.value = it
            appToOpen = null
        }
    }

    // Looking at a week+ of usage stats is the moment the app's value is most visible — a good,
    // frequency-capped time to ask for a store review (no-op in the FOSS build).
    val activity = LocalActivity.current
    LaunchedEffect(state.availableHistoryDays) {
        if (state.availableHistoryDays >= 7 && activity != null) {
            AppReviewController.maybeAskForReview(activity)
        }
    }

    val context = LocalContext.current

    if (showCustomPicker.value) {
        UsageStatsDateRangePicker(
            onDismiss = { showCustomPicker.value = false },
            onConfirm = { start, end ->
                viewModel.setCustomRange(start, end)
                showCustomPicker.value = false
            },
            earliestAvailableDate = state.earliestHistoryDate
        )
    }

    val reelsInPeriod = rememberReelsInPeriod(state)
    val metrics = buildList {
        add(StatsMetric.SCREEN_TIME)
        // the event the unlocks are counted from exists from Android 9 on
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !state.isSelfMeasured) add(StatsMetric.UNLOCKS)
        if (hasReelsPage(reelsInPeriod)) add(StatsMetric.REELS)
    }
    val pages = statsPages(state, metrics, reelsInPeriod)
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val pageOf = { metric: StatsMetric -> pages.indexOfFirst { it.metric == metric }.coerceAtLeast(0) }
    LaunchedEffect(navViewModel.askedMetric) {
        val asked = navViewModel.askedMetric ?: return@LaunchedEffect
        pagerState.scrollToPage(pageOf(asked))
        navViewModel.askedMetric = null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh(force = true) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = PageMargin, end = PageMargin, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(PageGap)
            ) {
                item {
                    PageHeader(stringResource(id = R.string.tab_stats)) {
                        IconButton(onClick = { exclusionsShown.value = true }) {
                            Icon(
                                Icons.Default.VisibilityOff,
                                contentDescription = stringResource(R.string.usageStats_exclusions_title)
                            )
                        }
                    }
                }
                item {
                    TimeFrameSelector(
                        state = state,
                        isPremiumUnlocked = isPremiumUnlocked,
                        onTimeFrameSelected = { viewModel.setTimeFrame(it) },
                        onLockedFrameClicked = {
                            PremiumSheetController.showForLockedFeature(R.string.premium_feature_usageHistory)
                        },
                        onCustomClicked = { showCustomPicker.value = true }
                    )
                }
                item {
                    StatsPager(
                        pages = pages, pagerState = pagerState, state = state,
                        reelsInPeriod = reelsInPeriod,
                        onDaySelected = { viewModel.selectDay(it) },
                        onHourlyRateChanged = { viewModel.setHourlyRate(it) }
                    )
                }
                if (metrics.size > 1) item {
                    MetricTiles(
                        state = state, selected = pages.getOrNull(pagerState.currentPage)?.metric, metrics = metrics,
                        onSelected = { scope.launch { pagerState.animateScrollToPage(pageOf(it)) } }
                    )
                }

                if (state.isSelfMeasured) {
                    item {
                        StatsCard {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.usageStats_selfMeasured),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { NavigationUtil.openUsageAccessSettings(context) },
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Text(stringResource(R.string.action_grantPermission))
                                }
                            }
                        }
                    }
                }

                item {
                    Tile(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SegmentSwitch(
                                options = AppListTab.entries,
                                selected = listTab,
                                label = { stringResource(id = it.label) },
                                onSelected = { listTab = it },
                                track = MaterialTheme.reclaim.onTile,
                                modifier = Modifier.weight(1f)
                            )
                            Box {
                                IconButton(onClick = { sortExpanded = true }) {
                                    Icon(
                                        Icons.Default.FilterList,
                                        contentDescription = stringResource(R.string.usageStats_sort)
                                    )
                                }
                                DropdownMenu(
                                    expanded = sortExpanded,
                                    onDismissRequest = { sortExpanded = false }
                                ) {
                                    val forWebsites = listTab == AppListTab.WEBSITES
                                    val modes = TopAppsSort.entries.filterNot {
                                        forWebsites && it == TopAppsSort.SCROLL_INTENSITY
                                    }
                                    for (mode in modes) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    stringResource(
                                                        if (forWebsites && mode == TopAppsSort.OPENS) {
                                                            R.string.usageStats_sort_visits
                                                        } else mode.labelRes
                                                    )
                                                )
                                            },
                                            trailingIcon = if (mode == sortMode) {
                                                { Icon(Icons.Default.Check, contentDescription = null) }
                                            } else null,
                                            onClick = {
                                                sortMode = mode
                                                sortExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        CompositionLocalProvider(LocalInsideTile provides true) {
                            if (listTab == AppListTab.WEBSITES) {
                                WebsiteUsageCard(
                                    state = state,
                                    websites = sortedWebsites,
                                    value = if (sortMode == TopAppsSort.OPENS) RowValue.OPENS else RowValue.TIME,
                                    onOpen = { selectedApp.value = it },
                                    onCountWebsites = { viewModel.setCountWebsites(it) }
                                )
                            } else {
                                TopApps(sortedApps, sortMode.value) { selectedApp.value = it }
                            }
                        }
                    }
                }

                if (listTab == AppListTab.APPS && state.topApps.isEmpty()) {
                    item {
                        // An empty period is not a missing permission: a user who has granted usage
                        // access and simply has no data yet should not be sent to a settings page
                        // that already says yes.
                        val hasUsageAccess =
                            remember { UsageAccessUtil.hasUsageAccess(context) }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                stringResource(
                                    if (hasUsageAccess) R.string.usageStats_noData
                                    else R.string.usageStats_usageAccessRequired
                                ), style = MaterialTheme.typography.bodyLarge
                            )
                            if (!hasUsageAccess) {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(onClick = { NavigationUtil.openUsageAccessSettings(context) }) {
                                    Text(stringResource(R.string.action_grantPermission))
                                }
                                if (RestrictedSettingsUtil.mayBlockSpecialAccess(context)) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        stringResource(R.string.usageStats_usageAccess_restrictedSettingsHint),
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center
                                    )
                                    OutlinedButton(onClick = { NavigationUtil.openAppInfoSettings(context) }) {
                                        Text(stringResource(R.string.action_openAppInfo))
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.availableHistoryDays < MIN_DAYS_FOR_HISTORY_HINT) {
                    item {
                        StatsCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.usageStats_improvesOverTime),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        selectedApp.value?.let { app ->
            LaunchedEffect(app.packageName) { viewModel.loadAppTrend(app.packageName) }
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { selectedApp.value = null },
                sheetState = sheetState
            ) {
                AppDetailContent(
                    app = app,
                    trendData = viewModel.appTrend.collectAsState().value,
                    onFeatureChanged = { viewModel.refresh() }
                )
            }
        }

        if (exclusionsShown.value) {
            val exclusionsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { exclusionsShown.value = false },
                sheetState = exclusionsSheetState
            ) {
                UsageStatsExclusionsSheet(
                    state = state,
                    onAppExcluded = { packageName, excluded ->
                        viewModel.setAppExcluded(packageName, excluded)
                    },
                    onCategoryExcluded = { categoryId, excluded ->
                        viewModel.setCategoryExcluded(categoryId, excluded)
                    }
                )
            }
        }

        // Keep the selected app or website in sync when the lists are rebuilt after a feature
        // change.
        LaunchedEffect(state.topApps, state.topWebsites) {
            selectedApp.value?.let { old ->
                val items = if (old.isWebsite) state.topWebsites else state.topApps
                selectedApp.value = items.find { it.packageName == old.packageName }
            }
        }
    }
}

/** The most used apps, the first few until asked for the rest. */
@Composable
private fun TopApps(apps: List<AppUsageStat>, value: RowValue, onOpen: (AppUsageStat) -> Unit) {
    if (apps.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val most = apps.maxOf { value.of(it) }.coerceAtLeast(1f)
    Column {
        (if (expanded) apps else apps.take(TOP_ITEMS_PREVIEW_COUNT)).forEach { app ->
            AppUsageRow(app = app, onClick = { onOpen(app) }, share = value.of(app) / most, value = value)
        }
        if (apps.size > TOP_ITEMS_PREVIEW_COUNT) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (expanded) R.string.usageStats_showLess else R.string.usageStats_showMore))
            }
        }
    }
}

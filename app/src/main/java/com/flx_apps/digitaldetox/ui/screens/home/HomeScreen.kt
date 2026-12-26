package com.flx_apps.digitaldetox.ui.screens.home

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.features.CommitmentPasswordFeature
import com.flx_apps.digitaldetox.features.EmergencyBrakeFeature
import com.flx_apps.digitaldetox.features.PauseButtonFeature
import com.flx_apps.digitaldetox.reels.ReelsSettings
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.system_integration.DetoxDroidState
import com.flx_apps.digitaldetox.system_integration.ScreenTimeSurfaces
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavViewModel
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavigationRoutes
import com.flx_apps.digitaldetox.ui.screens.rule_groups.EmptyGroupsCard
import com.flx_apps.digitaldetox.ui.screens.rule_groups.GroupFace
import com.flx_apps.digitaldetox.ui.screens.rule_groups.GroupHeroCard
import com.flx_apps.digitaldetox.ui.screens.rule_groups.GroupSmallCard
import com.flx_apps.digitaldetox.ui.screens.schedule.rememberCurrentMinute
import com.flx_apps.digitaldetox.ui.screens.usage_stats.StatsMetric
import com.flx_apps.digitaldetox.ui.theme.cappedSp
import com.flx_apps.digitaldetox.ui.theme.isAppInDarkTheme
import com.flx_apps.digitaldetox.ui.theme.numberStyle
import com.flx_apps.digitaldetox.ui.theme.numberText
import com.flx_apps.digitaldetox.ui.theme.reclaim
import com.flx_apps.digitaldetox.ui.widgets.AccessibilityDisclosureSupport
import com.flx_apps.digitaldetox.ui.widgets.PageBlockShape
import com.flx_apps.digitaldetox.ui.widgets.PageGap
import com.flx_apps.digitaldetox.ui.widgets.PageHeader
import com.flx_apps.digitaldetox.ui.widgets.PageMargin
import com.flx_apps.digitaldetox.ui.widgets.PillButton
import com.flx_apps.digitaldetox.ui.widgets.ReclaimSheet
import com.flx_apps.digitaldetox.ui.widgets.StatusBarIconsOn
import com.flx_apps.digitaldetox.ui.widgets.StatusBarStrip
import com.flx_apps.digitaldetox.ui.widgets.Tile
import com.flx_apps.digitaldetox.ui.widgets.Wordmark
import com.flx_apps.digitaldetox.ui.widgets.isBlockAtTop
import com.flx_apps.digitaldetox.ui.widgets.rememberAccessibilityConsent
import com.flx_apps.digitaldetox.util.NavigationUtil
import com.flx_apps.digitaldetox.util.RestrictedSettingsUtil
import com.flx_apps.digitaldetox.util.UsageAccessUtil
import com.flx_apps.digitaldetox.util.formatDurationMsCompact
import com.flx_apps.digitaldetox.util.observeAsState
import com.flx_apps.digitaldetox.util.toHrMinString
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How many groups follow the large card; the rest are on the groups page. */
private const val SMALL_GROUPS = 2

/**
 * The first page: today in numbers, the groups that run out first, and the two buttons for a hard
 * moment, in the order the user gave them (see [HomeLayout]). Whether Reclaim runs, and the switch
 * for it, sits at the top.
 */
@Composable
fun TodayTab(
    homeViewModel: HomeViewModel = viewModel(),
    navViewModel: NavViewModel = NavViewModel.navViewModel(),
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) {
        HomeEditor(onDone = { editing = false })
        return
    }
    val haptics = LocalHapticFeedback.current
    val state by homeViewModel.detoxDroidState.collectAsState()
    val layout by HomeLayoutSettings.layout.collectAsState()
    val groupsChanged by RuleGroups.changes.collectAsState()
    val now = rememberCurrentMinute()
    val groups = remember(groupsChanged, now) { GroupFace.mostPressing(RuleGroups.all, now) }
    // without the large card the small ones start with the group it would have shown
    val nextGroups = (if (HomeSection.FIRST_GROUP in layout.hidden) groups else groups.drop(1)).take(SMALL_GROUPS)
    val numbers = rememberTodayNumbers()
    val open = { id: String -> navViewModel.openRoute(NavigationRoutes.RuleGroup(id)) }
    val stopped = state == DetoxDroidState.Inactive
    val rows = layout.rows(HomeZone.GROUPS) { section ->
        when (section) {
            HomeSection.NEXT_GROUPS -> nextGroups.isNotEmpty()
            // neither does anything while Reclaim is stopped
            HomeSection.PAUSE, HomeSection.BRAKE -> !stopped
            else -> true
        }
    }
    // with none of its numbers wanted the block is only the page's head, and looks like one
    val hasNumbers = layout.of(HomeZone.NUMBERS).any { it !in layout.hidden }
    val pageColors = BlockColors(MaterialTheme.reclaim.page, MaterialTheme.colorScheme.onSurface)
    val block = if (hasNumbers) todayBlockColors() else pageColors
    val listState = rememberLazyListState()
    val behindStatusBar = if (listState.isBlockAtTop()) block.color else pageColors.color
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            // the last line keeps clear of the floating button, which is wider while it has a word
            contentPadding = PaddingValues(bottom = if (state == DetoxDroidState.Active) 24.dp else 88.dp),
            verticalArrangement = Arrangement.spacedBy(PageGap),
            modifier = Modifier
                .fillMaxSize()
                .onHoldAnywhere {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    editing = true
                }
        ) {
            item(key = "block") { TodayBlock(block, layout, numbers, state, homeViewModel, navViewModel) }
            item(key = "notices") {
                // each of these is nothing at all unless there is something to say, which is why they
                // share an item: one of their own would leave a gap behind
                Column(verticalArrangement = Arrangement.spacedBy(PageGap)) {
                    ForceStoppedCard()
                    FinishSetupCard()
                    BatteryOptimizationCard()
                }
            }
            items(rows, key = { row -> row.first().name }) { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(PageGap),
                    modifier = Modifier
                        .padding(horizontal = PageMargin)
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    row.forEach { section ->
                        val modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                        when (section) {
                            HomeSection.FIRST_GROUP -> Box(modifier = Modifier.weight(1f)) {
                                val first = groups.firstOrNull()
                                if (first == null) {
                                    EmptyGroupsCard(
                                        onNewGroup = { navViewModel.openRoute(NavigationRoutes.NewRuleGroup) }
                                    )
                                } else key(first.id) { GroupHeroCard(first, { open(first.id) }) }
                            }

                            HomeSection.NEXT_GROUPS -> nextGroups.forEach { group ->
                                key(group.id) { GroupSmallCard(group, { open(group.id) }, modifier) }
                            }

                            HomeSection.PAUSE -> PauseButton(state, navViewModel, modifier)
                            HomeSection.BRAKE -> BrakeButton(navViewModel, modifier)

                            // the numbers are on the block
                            else -> Unit
                        }
                    }
                }
            }
            // holding a card opens the same; this is for whoever does not find that, or cannot do it
            item(key = "edit") {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { editing = true }) {
                        Text(
                            text = stringResource(id = R.string.home_edit),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        RunFab(
            state, homeViewModel,
            Modifier
                .align(Alignment.BottomEnd)
                .padding(PageMargin)
        )
        StatusBarStrip(behindStatusBar)
        StatusBarIconsOn(behindStatusBar)
    }
}

/** A block of color at the head of a page, and what is written on it. */
internal class BlockColors(val color: Color, val content: Color)

/** The day's numbers stand on the theme's color; a dark page gets a dark shade of it instead. */
@Composable
internal fun todayBlockColors(): BlockColors {
    val scheme = MaterialTheme.colorScheme
    return if (isAppInDarkTheme()) BlockColors(MaterialTheme.reclaim.tint(scheme.primary, 0.32f), scheme.onSurface)
    else BlockColors(scheme.primary, scheme.onPrimary)
}

/**
 * The head of the page, one block of color from edge to edge: the name, the switch, and today's
 * numbers. It keeps the day apart from the groups below, which are cards on the page.
 */
@Composable
private fun TodayBlock(
    colors: BlockColors, layout: HomeLayout, numbers: TodayNumbers,
    state: DetoxDroidState, homeViewModel: HomeViewModel, navViewModel: NavViewModel,
) = CompositionLocalProvider(LocalContentColor provides colors.content) {
    val today = numbers.today
    val rows = layout.rows(HomeZone.NUMBERS) { section ->
        when (section) {
            HomeSection.UNLOCKS -> today?.unlocks != null
            HomeSection.REELS -> today != null && numbers.reels != null
            // nothing read yet: better nothing than a hint that may turn out wrong a moment later
            else -> today != null
        }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(PageGap),
        modifier = Modifier
            .fillMaxWidth()
            .clip(PageBlockShape)
            .background(colors.color)
            .padding(horizontal = PageMargin)
            .padding(bottom = if (rows.isEmpty()) 0.dp else PageMargin)
    ) {
        PageHeader(title = { Wordmark(size = 38f, color = colors.content) }) { RunSwitch(state, homeViewModel) }
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(PageGap),
                modifier = Modifier.height(IntrinsicSize.Min)
            ) {
                row.forEach { section ->
                    when (section) {
                        HomeSection.SCREEN_TIME -> today?.let {
                            Box(modifier = Modifier.weight(1f)) {
                                if (it.screenTimeMs > 0L) {
                                    ScreenTime(it) { navViewModel.openStats(StatsMetric.SCREEN_TIME) }
                                } else {
                                    ScreenTimeHint(it, numbers.reads, navViewModel)
                                }
                            }
                        }

                        HomeSection.UNLOCKS -> today?.unlocks?.let {
                            NumberField(it.toString(), null, stringResource(id = R.string.metric_unlocks)) {
                                navViewModel.openStats(StatsMetric.UNLOCKS)
                            }
                        }

                        HomeSection.REELS -> numbers.reels?.let {
                            NumberField(
                                it.count.toString(), it.limit?.toString(), stringResource(id = R.string.metric_reels)
                            ) { navViewModel.openStats(StatsMetric.REELS) }
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}

/**
 * Says whether Reclaim runs, and switches it on or off with one tap. A stop that the password or
 * a brake holds back says so in a snackbar, see [HomeViewModel.toggleDetoxDroidIsRunning].
 */
@Composable
private fun RunSwitch(state: DetoxDroidState, homeViewModel: HomeViewModel) {
    // observed so the text follows a brake being pulled, extended or running out
    val brakeToken by EmergencyBrakeFeature.stateToken.collectAsState()
    val brakeEndsAt = remember(brakeToken, state) {
        if (state == DetoxDroidState.Active && EmergencyBrakeFeature.isBraking()) {
            EmergencyBrakeFeature.endsAtText()
        } else null
    }
    val passwordToken by CommitmentPasswordFeature.stateToken.collectAsState()
    val passwordLocked = remember(passwordToken) {
        CommitmentPasswordFeature.isActivated && !CommitmentPasswordFeature.isSessionUnlocked()
    }
    val toggle = rememberRunToggle(state, homeViewModel)
    PillButton(
        text = when {
            brakeEndsAt != null -> stringResource(id = R.string.home_state_braking, brakeEndsAt)
            state == DetoxDroidState.Active -> stringResource(id = R.string.home_state_active)
            // the actual end of the running pause, not "now + duration"
            state == DetoxDroidState.Paused ->
                stringResource(id = R.string.home_state_paused, PauseButtonFeature.endsAtText())

            else -> stringResource(id = R.string.home_state_inactive)
        },
        onClick = toggle,
        horizontalPadding = 16.dp,
        modifier = Modifier.widthIn(max = 230.dp)
    ) {
        if (passwordLocked && state == DetoxDroidState.Active) {
            Icon(
                painter = painterResource(id = R.drawable.ic_lock),
                contentDescription = stringResource(R.string.feature_commitmentPassword_lockedBadge),
                modifier = Modifier.size(16.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(
                        colorResource(
                            id = when {
                                brakeEndsAt != null -> R.color.blue
                                state == DetoxDroidState.Active -> R.color.green
                                state == DetoxDroidState.Paused -> R.color.yellow
                                else -> R.color.gray
                            }
                        ), CircleShape
                    )
            )
        }
    }
}

/** Starts or stops Reclaim; the first start asks for the accessibility consent. */
@Composable
private fun rememberRunToggle(state: DetoxDroidState, homeViewModel: HomeViewModel): () -> Unit {
    val consent = rememberAccessibilityConsent()
    return {
        if (state == DetoxDroidState.Inactive) {
            val justAgreed = !AccessibilityDisclosureSupport.isAccepted
            consent.ask { homeViewModel.toggleDetoxDroidIsRunning(justAgreed) }
        } else {
            homeViewModel.toggleDetoxDroidIsRunning()
        }
    }
}

/** @param reads goes up with every return to the screen, when all of it is read again */
private class TodayNumbers(val today: TodayOverview?, val reels: ReelsToday?, val reads: Int)

/** The screen time with where it went, the unlocks and the reels; null until they are read. */
@Composable
private fun rememberTodayNumbers(): TodayNumbers {
    // read again whenever the user returns to the screen, and only then: a lifecycle event on
    // the way out (pausing, stopping) is no reason to read the records
    val lifecycleState = LocalLifecycleOwner.current.lifecycle.observeAsState().value
    var resumes by remember { mutableIntStateOf(0) }
    LaunchedEffect(lifecycleState) { if (lifecycleState == Lifecycle.Event.ON_RESUME) resumes++ }
    val groupsChanged by RuleGroups.changes.collectAsState()

    val context = LocalContext.current
    // starts from what the widget and the notification read last, so nothing jumps once the
    // numbers are in, then reads afresh off the main thread
    val cached = remember { ScreenTimeSurfaces.today?.let { TodayOverview.of(context, it) } }
    val today by produceState(cached, resumes) {
        value = withContext(Dispatchers.IO) { TodayOverview.read(context) } ?: value
    }
    val counting by ReelsSettings.counting.collectAsState()
    val reels = remember(resumes, counting, groupsChanged) { ReelsToday.read(context) }
    return TodayNumbers(today, reels, resumes)
}

/** A number on the block, on a field a shade off it. */
@Composable
private fun RowScope.NumberField(number: String, of: String?, label: String, onClick: () -> Unit) = Column(
    modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
        .clip(RoundedCornerShape(24.dp))
        .background(LocalContentColor.current.copy(alpha = 0.14f))
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 12.dp)
) {
    val small = MaterialTheme.typography.bodyLarge.toSpanStyle()
    Text(
        text = buildAnnotatedString {
            append(number)
            of?.let { withStyle(small) { append(" / $it") } }
        },
        style = numberStyle(cappedSp(30f))
    )
    Text(text = label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
}

/** Today's total, against yesterday at this time, over a bar of the apps it went to. */
@Composable
private fun ScreenTime(today: TodayOverview, onClick: () -> Unit) {
    val context = LocalContext.current
    val onCard = LocalContentColor.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 8.dp)
    ) {
        Text(
            text = numberText(today.screenTimeMs.milliseconds.toHrMinString(context)),
            style = numberStyle(cappedSp(60f)), maxLines = 1, softWrap = false
        )
        today.vsYesterdayMs?.let {
            Text(
                text = vsYesterdayText(context, it), style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        val other = (today.screenTimeMs - today.parts.sumOf { it.timeMs }).coerceAtLeast(0L)
        val parts = today.parts.map { it.label to it.timeMs } +
                listOf(stringResource(id = R.string.appCategories_other) to other).filter { other >= 60_000L }
        val strengths = listOf(1f, 0.72f, 0.5f)
        val total = parts.sumOf { it.second }.coerceAtLeast(1L)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            parts.forEachIndexed { index, (label, timeMs) ->
                val rest = index >= today.parts.size
                // a sliver still has to carry its name, so none gets less than its share of a fifth
                Column(modifier = Modifier.weight((timeMs.toFloat() / total).coerceAtLeast(0.16f))) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(CircleShape)
                            .background(onCard.copy(alpha = if (rest) 0.28f else strengths[index]))
                    )
                    Text(
                        text = label, style = MaterialTheme.typography.labelMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

/** "26 min less than yesterday", at the same time of day. */
internal fun vsYesterdayText(context: android.content.Context, differenceMs: Long): String {
    val minutes = abs(differenceMs) / 60_000L
    if (minutes < 1L) return context.getString(R.string.vsYesterday_same)
    return context.getString(
        if (differenceMs < 0L) R.string.vsYesterday_less else R.string.vsYesterday_more,
        (minutes * 60_000L).milliseconds.toHrMinString(context)
    )
}

/**
 * Stops Reclaim, or gets it going again, from wherever the page is scrolled to. While it runs this
 * is only a sign in the corner; once it does not, the button says what it is for.
 */
@Composable
private fun RunFab(state: DetoxDroidState, homeViewModel: HomeViewModel, modifier: Modifier) {
    val context = LocalContext.current
    val toggle = rememberRunToggle(state, homeViewModel)
    val runs = state == DetoxDroidState.Active
    val action = stringResource(id = if (runs) R.string.home_stop else R.string.home_start)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(role = Role.Button, onClickLabel = action) {
                // a pause is ended, not the service switched
                if (state == DetoxDroidState.Paused) PauseButtonFeature.togglePause(context) else toggle()
            }
            .animateContentSize()
            .height(60.dp)
            .padding(horizontal = if (runs) 17.dp else 22.dp)
    ) {
        val content = MaterialTheme.colorScheme.onPrimary
        Icon(
            if (runs) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = if (runs) action else null, tint = content, modifier = Modifier.size(26.dp)
        )
        if (!runs) Text(
            text = stringResource(id = R.string.app_notification_action_resume),
            style = MaterialTheme.typography.titleMedium, color = content
        )
    }
}

@Composable
private fun PauseButton(state: DetoxDroidState, navViewModel: NavViewModel, modifier: Modifier) {
    val context = LocalContext.current
    PillButton(
        text = stringResource(
            id = if (state == DetoxDroidState.Paused) R.string.app_notification_action_resume
            else R.string.app_notification_action_pause
        ),
        onClick = {
            // a pause that is switched off has its switch on its own page
            if (PauseButtonFeature.isActivated) PauseButtonFeature.togglePause(context)
            else navViewModel.openRoute(NavigationRoutes.ManageFeature(PauseButtonFeature.id))
        },
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        minHeight = 56.dp, modifier = modifier
    )
}

@Composable
private fun BrakeButton(navViewModel: NavViewModel, modifier: Modifier) {
    val brakeToken by EmergencyBrakeFeature.stateToken.collectAsState()
    val braking = remember(brakeToken) { EmergencyBrakeFeature.isBraking() }
    var pullingBrake by rememberSaveable { mutableStateOf(false) }
    PillButton(
        text = stringResource(id = if (braking) R.string.home_brake_on else R.string.feature_brake),
        onClick = {
            if (EmergencyBrakeFeature.isActivated && !braking) pullingBrake = true
            else navViewModel.openRoute(NavigationRoutes.ManageFeature(EmergencyBrakeFeature.id))
        },
        color = if (braking) MaterialTheme.reclaim.lock else MaterialTheme.reclaim.tile,
        contentColor = if (braking) MaterialTheme.reclaim.onLock else MaterialTheme.colorScheme.onSurface,
        minHeight = 56.dp, modifier = modifier
    )
    if (pullingBrake) {
        BrakeSheet(
            onSettings = {
                pullingBrake = false
                navViewModel.openRoute(NavigationRoutes.ManageFeature(EmergencyBrakeFeature.id))
            },
            onDismiss = { pullingBrake = false }
        )
    }
}

/** For how long: a tap pulls the brake. */
@Composable
private fun BrakeSheet(onSettings: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ReclaimSheet(
        title = stringResource(id = R.string.feature_brake),
        description = stringResource(id = R.string.home_brake_description),
        onDismiss = onDismiss
    ) {
        val lastMinutes = TimeUnit.MILLISECONDS.toMinutes(EmergencyBrakeFeature.lastDuration).toInt()
        val choices = (EmergencyBrakeFeature.DurationsInMinutes + lastMinutes).distinct().sorted()
        choices.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { minutes ->
                    val ms = TimeUnit.MINUTES.toMillis(minutes.toLong())
                    PillButton(
                        text = formatDurationMsCompact(context, ms),
                        onClick = {
                            EmergencyBrakeFeature.pull(context.applicationContext, ms)
                            onDismiss()
                        },
                        color = MaterialTheme.reclaim.lock, contentColor = MaterialTheme.reclaim.onLock,
                        minHeight = 60.dp, horizontalPadding = 8.dp, modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - row.size) { Box(modifier = Modifier.weight(1f)) }
            }
        }
        PillButton(
            text = stringResource(id = R.string.home_brake_settings), onClick = onSettings,
            color = Color.Transparent, minHeight = 52.dp, modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * What the main screen has to say in passing. Depending on the current [HomeScreenSnackbarState], it shows a
 * different message and performs a different action when the action button is clicked.
 */
@Composable
fun HomeSnackbars(
    snackbarHostState: SnackbarHostState,
    homeViewModel: HomeViewModel = viewModel(),
) {
    val context = LocalContext.current
    val snackbarState = homeViewModel.snackbarState.collectAsState().value
    if (snackbarState == HomeScreenSnackbarState.ShowStartAcccessibilityServiceManually) {
        LaunchedEffect(key1 = snackbarState, block = {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.action_requestPermissions),
                actionLabel = context.getString(R.string.action_go),
            )
            // always reset, so the snackbar can be shown again on the next failed attempt
            homeViewModel.setSnackbarState(HomeScreenSnackbarState.Hidden)
            if (result == SnackbarResult.ActionPerformed) {
                NavigationUtil.openAccessibilitySettings(context)
            }
        })
    } else if (snackbarState == HomeScreenSnackbarState.CommitmentPasswordLocked) {
        LaunchedEffect(key1 = snackbarState, block = {
            snackbarHostState.showSnackbar(
                message = context.getString(R.string.feature_commitmentPassword_stop_locked),
            )
            homeViewModel.setSnackbarState(HomeScreenSnackbarState.Hidden)
        })
    } else if (snackbarState == HomeScreenSnackbarState.BrakeRunning) {
        LaunchedEffect(key1 = snackbarState, block = {
            snackbarHostState.showSnackbar(
                message = context.getString(
                    R.string.feature_brake_stop_locked, EmergencyBrakeFeature.endsAtText()
                ),
            )
            homeViewModel.setSnackbarState(HomeScreenSnackbarState.Hidden)
        })
    }
}

/**
 * Stands in for the screen time while there is none: one quiet line on why, and the one thing
 * that can be done about it, where there is one.
 */
@Composable
private fun ScreenTimeHint(today: TodayOverview, refreshKey: Any?, navViewModel: NavViewModel) {
    val context = LocalContext.current
    // No data is not the same thing as no permission. Offering "Grant Permission" to somebody who
    // granted it long ago sends them to a settings page that already says yes, and leaves them
    // with nothing to try.
    val hasUsageAccess = remember(refreshKey) { UsageAccessUtil.hasUsageAccess(context) }
    Tile(contentPadding = PaddingValues(20.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(
                imageVector = Icons.Outlined.QueryStats,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .size(32.dp)
            )
            when {
                // Everything used today is left out. The usage screen is where that is undone,
                // so the way there must not go with the numbers.
                today.leftOutMs > 0L -> {
                    HintText(R.string.home_screenTime_allLeftOut)
                    HintAction(R.string.home_screenTime_allLeftOut_action) {
                        navViewModel.openRoute(NavigationRoutes.UsageStats(showExclusions = true))
                    }
                }

                hasUsageAccess -> HintText(R.string.home_screenTime_unavailable)

                else -> {
                    HintText(R.string.usageStats_usageAccessRequired)
                    HintAction(R.string.action_grantPermission) {
                        NavigationUtil.openUsageAccessSettings(context)
                    }
                    if (RestrictedSettingsUtil.mayBlockSpecialAccess(context)) {
                        HintText(
                            R.string.usageStats_usageAccess_restrictedSettingsHint,
                            MaterialTheme.typography.bodySmall
                        )
                        HintAction(R.string.action_openAppInfo) {
                            NavigationUtil.openAppInfoSettings(context)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HintText(
    @StringRes textRes: Int,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    Text(
        text = stringResource(id = textRes),
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

/** The one thing to do about it, centered under the line like the line itself. */
@Composable
private fun HintAction(@StringRes labelRes: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(text = stringResource(id = labelRes))
    }
}


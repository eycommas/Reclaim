package com.flx_apps.digitaldetox.ui.screens.rule_groups

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.feature_types.FeatureScheduleRule
import com.flx_apps.digitaldetox.feature_types.NeedsPermissionsFeature
import com.flx_apps.digitaldetox.features.CommitmentPasswordFeature
import com.flx_apps.digitaldetox.features.EmergencyBrakeFeature
import com.flx_apps.digitaldetox.features.FeaturesProvider
import com.flx_apps.digitaldetox.rules.BudgetPeriod
import com.flx_apps.digitaldetox.rules.BudgetWindow
import com.flx_apps.digitaldetox.rules.GroupId
import com.flx_apps.digitaldetox.rules.RuleGroup
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.rules.Rules
import com.flx_apps.digitaldetox.rules.Step
import com.flx_apps.digitaldetox.ui.screens.feature.commitment_password.PasswordLockGate
import com.flx_apps.digitaldetox.ui.screens.feature.commitment_password.SettingsLockBannerIfNeeded
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavViewModel
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavigationRoutes
import com.flx_apps.digitaldetox.ui.screens.schedule.activeMinutes
import com.flx_apps.digitaldetox.ui.screens.schedule.hourLabel
import com.flx_apps.digitaldetox.ui.screens.schedule.orderedWeekDays
import com.flx_apps.digitaldetox.ui.screens.schedule.rememberCurrentMinute
import com.flx_apps.digitaldetox.ui.theme.brandTone
import com.flx_apps.digitaldetox.ui.theme.reclaim
import com.flx_apps.digitaldetox.ui.widgets.PageGap
import com.flx_apps.digitaldetox.ui.widgets.PageMargin
import com.flx_apps.digitaldetox.ui.widgets.StatusBarStrip
import com.flx_apps.digitaldetox.ui.widgets.TileShape
import com.flx_apps.digitaldetox.util.appLabel
import com.flx_apps.digitaldetox.util.observeAsState
import com.flx_apps.digitaldetox.websites.Websites
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

/** How many time windows the schedule card lists before it counts the rest. */
private const val SCHEDULE_LINES = 4

/**
 * A group's page: what is left, as high as it is, over the whole width; below it what the group
 * covers and what happens as the time runs down, a row per step. A row opens the sheet with that
 * step's switch, its value and its finer settings; "Edit" opens the rule as one sentence.
 */
@Composable
fun RuleGroupScreen(
    groupId: GroupId,
    viewModel: RuleGroupViewModel = RuleGroupViewModel.withGroupId(groupId),
    navViewModel: NavViewModel = NavViewModel.navViewModel(),
) {
    val context = LocalContext.current
    val version by viewModel.version.collectAsState()
    val groupsChanged by RuleGroups.changes.collectAsState()
    val group = remember(version, groupsChanged) { viewModel.group }
    // the group is one instance whose fields change in place, so nothing below would be told of
    // an edit by itself: every part is keyed on this and redrawn after each
    val revision = version.toLong() * 1_000_003L + groupsChanged
    // re-read when the screen comes back, from the system settings the note sends the user to
    val lifecycleState = LocalLifecycleOwner.current.lifecycle.observeAsState().value
    val missingPermissions = remember(revision, lifecycleState) {
        Rules.stepsMissingPermission(context, group ?: return@remember emptySet())
    }
    if (group == null) {
        // deleted, from here or from a restored settings file
        LaunchedEffect(Unit) { navViewModel.onBackPress() }
        return
    }
    val lockToken by CommitmentPasswordFeature.stateToken.collectAsState()
    val brakeToken by EmergencyBrakeFeature.stateToken.collectAsState()
    val locked = remember(lockToken, brakeToken) { FeaturesProvider.areSettingsLocked(groupId) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    // the header reaches under the status bar, the rows below it must not
    val headerGone by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    // the row whose sheet is open
    var openPart by rememberSaveable { mutableStateOf<GroupPart?>(null) }
    // the step whose value is being picked, from its sheet or from a value in the sentence
    var picking by rememberSaveable { mutableStateOf<Step?>(null) }
    // a locked group's values stay as they are, wherever they are tapped
    val pick = { step: Step -> if (!locked) picking = step }
    val openBudget = { navViewModel.openRoute(NavigationRoutes.GroupBudget(groupId)) }

    val toggle = { step: Step, on: Boolean ->
        val missing = viewModel.setStep(step, on)
        if (missing != null) {
            // out of the way of what the snackbar says
            openPart = null
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = context.getString(missing.activationBlockedMessage(context)),
                    actionLabel = if (missing.activationBlockedHasAction(context)) {
                        context.getString(R.string.action_go)
                    } else null,
                    duration = SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) {
                    missing.requestPermissions(context, navViewModel)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PasswordLockGate(featureId = groupId, showBanner = false) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(PageGap),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "header") {
                    GroupHeader(
                        group = group, revision = revision, locked = locked,
                        onBack = { navViewModel.onBackPress() },
                        onToggle = { viewModel.setEnabled(!group.isEnabled) },
                        onRename = { renaming = true },
                        onDelete = { deleting = true },
                        onClick = openBudget
                    )
                }
                item { SettingsLockBannerIfNeeded(featureId = groupId) }
                if (missingPermissions.isNotEmpty() && group.isEnabled) {
                    item {
                        key(revision) {
                            PermissionNotes(
                                steps = missingPermissions, navViewModel = navViewModel, groupId = groupId
                            )
                        }
                    }
                }
                if (group.idleSteps.isNotEmpty()) {
                    item {
                        key(revision) {
                            IdleStepsNote(group = group, onSetBudget = openBudget, onPickGray = { pick(Step.GRAY) })
                        }
                    }
                }
                item { key(revision) { ScopeRow(group = group, onEdit = { editing = true }) } }
                item { key(revision) { OverlapNote(group = group) } }
                item { key(revision) { PartRows(group = group, onOpen = { openPart = it }) } }
                item {
                    key(revision) {
                        ScheduleCard(
                            group = group,
                            onClick = { navViewModel.openRoute(NavigationRoutes.FeatureSchedule(groupId)) }
                        )
                    }
                }
                if (group.hasBudget && group.budgetPeriod == BudgetPeriod.DAY &&
                    BudgetWindow.runsPastMidnight(group.scheduleRules)
                ) item {
                    Text(
                        text = stringResource(id = R.string.ruleGroups_budget_perDay_pastMidnight_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )
                }
            }
        }
        if (headerGone) StatusBarStrip()
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }

    openPart?.let { part ->
        PartSheet(
            group = group, part = part, locked = locked, revision = revision,
            onToggle = { on ->
                val step = part.step
                when {
                    step != null -> toggle(step, on)
                    part == GroupPart.REELS -> group.limitsReels = on
                    else -> group.hidesParts = on
                }
                // the steps are told by the view model, the other two by hand
                if (step == null) RuleGroups.onChanged()
            },
            onPick = pick,
            onOpenSettings = {
                openPart = null
                navViewModel.openRoute(
                    when (part) {
                        GroupPart.REELS -> NavigationRoutes.Reels(groupId)
                        GroupPart.HIDE_PARTS -> NavigationRoutes.UiHider(groupId)
                        else -> NavigationRoutes.ManageFeature(part.step!!.feature.id, groupId)
                    }
                )
            },
            onDismiss = { openPart = null }
        )
    }
    if (editing) {
        EditSheet(
            group = group, revision = revision,
            onPart = { part ->
                editing = false
                when (part) {
                    SentencePart.SCOPE -> navViewModel.openRoute(NavigationRoutes.AppExceptions(groupId))
                    SentencePart.BUDGET -> openBudget()
                    SentencePart.SCHEDULE -> navViewModel.openRoute(NavigationRoutes.FeatureSchedule(groupId))
                    // the steps are what the sheet uncovers
                    SentencePart.STEPS -> {}
                    SentencePart.WAIT -> pick(Step.WAIT)
                    SentencePart.GRAY -> pick(Step.GRAY)
                    SentencePart.SCROLL -> pick(Step.SCROLL_BREAK)
                }
            },
            onRename = if (locked) null else {
                { editing = false; renaming = true }
            },
            onDismiss = { editing = false }
        )
    }
    StepValuePicker(
        group = group, picking = picking, onPickingChange = { picking = it },
        onWait = viewModel::setWaitMs,
        onGrayAfter = viewModel::setGrayAfterMs,
        onScrollBreakAfter = viewModel::setScrollBreakAfterMs
    )
    if (renaming) {
        RenameDialog(
            name = group.name,
            onRename = { viewModel.rename(it); renaming = false },
            onDismiss = { renaming = false }
        )
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(id = R.string.ruleGroups_delete_title, GroupTexts.name(context, group))) },
            text = { Text(stringResource(id = R.string.ruleGroups_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    viewModel.delete()
                }) { Text(stringResource(id = R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = false }) {
                    Text(stringResource(id = R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun RenameDialog(name: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var value by rememberSaveable { mutableStateOf(name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(id = R.string.ruleGroups_rename)) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                label = { Text(stringResource(id = R.string.ruleGroups_name)) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(value) }, enabled = value.isNotBlank()) {
                Text(stringResource(id = R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(id = R.string.action_cancel)) }
        }
    )
}

/**
 * One note per missing permission, naming the steps that wait for it, with the way to grant it.
 * Per permission rather than per step: the wait, the lock and the scroll breaks all want the same
 * one, and three cards saying so would push the rule off the screen.
 */
@Composable
fun PermissionNotes(steps: Set<Step>, navViewModel: NavViewModel, groupId: GroupId? = null) {
    val context = LocalContext.current
    val byPermission = remember(steps) {
        steps.groupBy { (it.feature as NeedsPermissionsFeature).activationBlockedMessage(context) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        byPermission.forEach { (messageRes, waiting) ->
            val feature = waiting.first().feature as NeedsPermissionsFeature
            val hasAction = feature.activationBlockedHasAction(context)
            val names = GroupTexts.joinNatural(
                waiting.map { GroupTexts.quoted(context, stringResource(id = it.titleRes)) }
            )
            PermissionNote(
                title = pluralStringResource(
                    id = R.plurals.ruleGroups_permission_steps, count = waiting.size, names
                ),
                message = stringResource(id = messageRes),
                actionLabel = stringResource(
                    id = if (hasAction) R.string.action_grantPermission else R.string.ruleGroups_step_tune
                ),
                onAction = {
                    if (hasAction) {
                        feature.requestPermissions(context, navViewModel)
                    } else {
                        navViewModel.openRoute(
                            NavigationRoutes.ManageFeature(waiting.first().feature.id, groupId)
                        )
                    }
                }
            )
        }
    }
}

/**
 * Says when a step is on that the lock never lets run, and offers the one change that would:
 * a budget for the lock to wait for, or an earlier start for the gray.
 */
@Composable
private fun IdleStepsNote(group: RuleGroup, onSetBudget: () -> Unit, onPickGray: () -> Unit) {
    val context = LocalContext.current
    val idle = group.idleSteps
    if (group.hasBudget) {
        Note(
            icon = Icons.Outlined.Info,
            title = stringResource(id = R.string.ruleGroups_idle_grayAtLock_title),
            message = stringResource(id = R.string.ruleGroups_idle_grayAtLock_message),
            actionLabel = stringResource(id = R.string.ruleGroups_idle_grayAtLock_action),
            onAction = onPickGray,
            quiet = true
        )
    } else {
        val names = GroupTexts.joinNatural(
            idle.map { GroupTexts.quoted(context, stringResource(id = it.titleRes)) }
        )
        Note(
            icon = Icons.Outlined.Info,
            title = stringResource(id = R.string.ruleGroups_idle_noBudget_title),
            message = pluralStringResource(id = R.plurals.ruleGroups_idle_noBudget_message, count = idle.size, names),
            actionLabel = stringResource(id = R.string.ruleGroups_idle_setBudget),
            onAction = onSetBudget,
            quiet = true
        )
    }
}

@Composable
private fun PermissionNote(title: String, message: String, actionLabel: String, onAction: () -> Unit) =
    Note(Icons.Outlined.WarningAmber, title, message, actionLabel, onAction)

/**
 * A line with a small sign and the one action it asks for. A [quiet] one is a remark on the
 * rule, not a warning, and wears a calmer color than the one about a missing permission.
 */
@Composable
private fun Note(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    quiet: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (quiet) colors.secondaryContainer else colors.tertiaryContainer,
        contentColor = if (quiet) colors.onSecondaryContainer else colors.onTertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        // the button sits under the text: beside it, the text of a narrow card got a few words a
        // line, and a long title wrapped four times next to a long label
        Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(text = message, style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(onClick = onAction, modifier = Modifier.align(Alignment.End)) {
                Text(text = actionLabel)
            }
        }
    }
}


/**
 * Names the other groups that cover apps of this one. Every group that covers an app applies to
 * it, so an overlap is not a mistake, but it is worth seeing.
 */
@Composable
private fun OverlapNote(group: RuleGroup) {
    val context = LocalContext.current
    val overlaps = remember(group, RuleGroups.changes.collectAsState().value) {
        if (!group.canHoldBackApps) return@remember emptyList()
        val apps = Websites.appsOf(group.appExceptions)
        RuleGroups.enabled().filter { it.id != group.id }.mapNotNull { other ->
            val shared = apps.filter { other.appliesTo(it) }.map { context.appLabel(it) }.sorted()
            if (shared.isEmpty()) null else other to shared
        }
    }
    if (overlaps.isEmpty()) return
    Column(modifier = Modifier.padding(horizontal = 28.dp)) {
        overlaps.forEach { (other, apps) ->
            val named = if (apps.size <= 3) {
                GroupTexts.joinNatural(apps)
            } else {
                // "A, B and 3 more": the two names with a comma, so no "and" meets another
                pluralStringResource(
                    id = R.plurals.ruleGroups_scope_andMore, count = apps.size - 2,
                    apps.take(2).joinToString(", "), apps.size - 2
                )
            }
            Text(
                text = stringResource(
                    id = R.string.ruleGroups_overlap, GroupTexts.name(context, other), named
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


/**
 * One step: its icon in its color while it is on, its name, what it does or is set to, and the
 * switch. A row with a value to change opens its picker on tap. Also the setup's row.
 */
@Composable
internal fun StepRow(
    step: Step,
    on: Boolean,
    enabled: Boolean,
    subtitle: String,
    hasValue: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val title = stringResource(id = step.titleRes)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled && hasValue, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        val tone = brandTone(step.colorRes)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (on) tone.container else colors.surfaceContainerHighest)
        ) {
            Icon(
                imageVector = step.icon,
                contentDescription = null,
                tint = if (on) tone.content else colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            // a value that can be changed is underlined like the parts of the sentence above
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (hasValue && enabled) colors.primary else colors.onSurfaceVariant,
                textDecoration = if (hasValue && enabled) TextDecoration.Underline else null
            )
        }
        Switch(
            checked = on,
            onCheckedChange = onToggle,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = title }
        )
    }
}


/** When the group counts: today's hours, the days of the week, and the schedule in words. */
@Composable
private fun ScheduleCard(group: RuleGroup, onClick: () -> Unit) {
    val context = LocalContext.current
    val now = rememberCurrentMinute()
    val locale = Locale.getDefault()
    val rules = group.scheduleRules
    val colors = MaterialTheme.colorScheme
    val todayRanges = remember(rules, now.dayOfWeek) { activeMinutesOrAll(rules, now.dayOfWeek) }
    GroupCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.ruleGroups_when_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = GroupTexts.scheduleShort(context, rules),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant
            )
        }
        if (rules.size > 1) {
            // windows on different days do not fit one bar and one row of dots: list them
            val lines = remember(rules) {
                rules.sortedWith(compareBy({ it.daysOfWeek.minOfOrNull { day -> day.value } ?: 0 }, { it.start }))
                    .map { GroupTexts.scheduleShort(context, listOf(it)) }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                lines.take(SCHEDULE_LINES).forEach { line ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                    }
                }
                val more = lines.size - SCHEDULE_LINES
                if (more > 0) {
                    Text(
                        text = pluralStringResource(id = R.plurals.ruleGroups_schedule_moreWindows, count = more, more),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(start = 26.dp)
                    )
                }
            }
            return@GroupCard
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
                .height(24.dp)
        ) {
            (0 until 24).forEach { hour ->
                val active = todayRanges.any { it.first < (hour + 1) * 60 && it.last >= hour * 60 }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (active) colors.primary else colors.surfaceContainerHighest)
                )
            }
        }
        Row(modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)) {
            listOf(0, 12, 24).forEachIndexed { index, hour ->
                Text(
                    text = hourLabel(hour % 24, locale).let { if (hour == 24) "24" else it },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = when (index) {
                        0 -> androidx.compose.ui.text.style.TextAlign.Start
                        1 -> androidx.compose.ui.text.style.TextAlign.Center
                        else -> androidx.compose.ui.text.style.TextAlign.End
                    }
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 12.dp)
        ) {
            orderedWeekDays(locale).forEach { day ->
                val active = rules.isEmpty() || activeMinutes(rules, day).isNotEmpty()
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (active) colors.primary else colors.surfaceContainerHighest)
                ) {
                    Text(
                        text = day.getDisplayName(TextStyle.NARROW, locale),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) colors.onPrimary else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** The minutes of [day] the group is on: all of them without rules. */
private fun activeMinutesOrAll(rules: Collection<FeatureScheduleRule>, day: DayOfWeek): List<IntRange> =
    if (rules.isEmpty()) listOf(0..24 * 60 - 1) else activeMinutes(rules, day)

/** The card the group screen is built from. */
@Composable
internal fun GroupCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Surface(
        shape = TileShape,
        color = MaterialTheme.reclaim.tile,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PageMargin)
            .clip(TileShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

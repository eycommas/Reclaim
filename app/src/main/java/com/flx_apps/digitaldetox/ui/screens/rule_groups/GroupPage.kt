package com.flx_apps.digitaldetox.ui.screens.rule_groups

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.reels.ReelsSettings
import com.flx_apps.digitaldetox.reels.ReelsStore
import com.flx_apps.digitaldetox.rules.GroupBudgets
import com.flx_apps.digitaldetox.rules.RuleGroup
import com.flx_apps.digitaldetox.rules.Step
import com.flx_apps.digitaldetox.ui.theme.WordTracking
import com.flx_apps.digitaldetox.ui.theme.cappedSp
import com.flx_apps.digitaldetox.ui.theme.numberStyle
import com.flx_apps.digitaldetox.ui.theme.numberText
import com.flx_apps.digitaldetox.ui.theme.reclaim
import com.flx_apps.digitaldetox.ui.widgets.NumberPickerDialog
import com.flx_apps.digitaldetox.ui.widgets.PageMargin
import com.flx_apps.digitaldetox.ui.widgets.PillButton
import com.flx_apps.digitaldetox.ui.widgets.ReclaimSheet
import com.flx_apps.digitaldetox.ui.widgets.StatusBarIconsOn
import com.flx_apps.digitaldetox.websites.Websites
import java.util.Locale
import kotlin.math.abs

/** The waits on offer, in seconds. */
private val WaitChoicesSeconds = listOf(5, 10, 15, 20, 30, 45, 60)

/** Everything a group can do to its apps, a row each, in the order the page lists them. */
enum class GroupPart(@StringRes val titleRes: Int, @StringRes val descriptionRes: Int, val step: Step? = null) {
    GRAY(R.string.ruleGroups_step_gray, R.string.ruleGroups_step_gray_off, Step.GRAY),
    SCROLL_BREAK(R.string.ruleGroups_step_scrollBreak, R.string.ruleGroups_step_scrollBreak_off, Step.SCROLL_BREAK),
    REELS(R.string.reels_step, R.string.reels_step_off),
    LOCK(R.string.ruleGroups_step_lock, R.string.ruleGroups_step_lock_off, Step.LOCK),
    WAIT(R.string.ruleGroups_step_wait, R.string.ruleGroups_step_wait_off, Step.WAIT),
    HIDE_PARTS(R.string.uiHider_step, R.string.uiHider_step_off),
}

/** Whether the part can reach the group's apps: a lock or a wait needs named ones. */
private fun GroupPart.isAvailable(group: RuleGroup): Boolean =
    this != GroupPart.LOCK && this != GroupPart.WAIT || group.canHoldBackApps || group.reachesWebsites

private fun GroupPart.isOn(group: RuleGroup): Boolean = isAvailable(group) && when (this) {
    GroupPart.REELS -> group.limitsReels
    GroupPart.HIDE_PARTS -> group.hidesParts
    else -> group.hasStep(step!!)
}

/** What the row says at its end while the part is on: when it takes hold, or how much it lets by. */
private fun GroupPart.value(context: Context, group: RuleGroup): String = when (this) {
    GroupPart.GRAY -> if (!group.hasBudget || group.graysFromStart) {
        context.getString(R.string.part_fromStart)
    } else {
        context.getString(R.string.part_after, GroupTexts.minutes(context, group.grayAfterMs))
    }

    GroupPart.SCROLL_BREAK ->
        context.getString(R.string.part_afterScrolling, GroupTexts.minutes(context, group.scrollBreakAfterMs))

    GroupPart.REELS -> when {
        group.reelsBlockAll -> context.getString(R.string.part_reelsNone)
        ReelsSettings.counting.value ->
            "${ReelsStore.countToday(ReelsSettings.reelAppsCoveredBy(group))} / ${group.reelLimit}"

        else -> group.reelLimit.toString()
    }

    GroupPart.LOCK ->
        context.getString(if (group.hasBudget) R.string.part_whenUsedUp else R.string.part_always)

    GroupPart.WAIT -> GroupTexts.seconds(context, group.waitBeforeOpeningMs)
    GroupPart.HIDE_PARTS -> context.getString(R.string.state_on)
}

/**
 * The top of the page: the group's name, its switch and its menu, what is left in the largest
 * text of the app, and the color as high as that is. A dashed line marks where gray begins. A tap
 * on it opens the budget.
 */
@Composable
fun GroupHeader(
    group: RuleGroup,
    revision: Any,
    locked: Boolean,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val face = rememberGroupFace(group, revision)
    val reclaim = MaterialTheme.reclaim
    val scheme = MaterialTheme.colorScheme
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val height = 348.dp + statusBar
    // the stretch at the end of the budget that is gray, where the color does not say it already
    val grayShare = if (group.hasBudget && group.grays && face.look == GroupFace.Look.COLOR &&
        group.grayAfterMs < group.budgetMs
    ) 1f - group.grayAfterMs.toFloat() / group.budgetMs else 0f
    // higher up the line would run through the number, which the text at the bottom explains too
    val showsLine = grayShare > 0.14f && grayShare < 0.42f
    val colors = face.colors()
    StatusBarIconsOn(if (face.left >= 1f) colors.full else colors.empty)
    FilledSurface(
        face = face,
        shape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp),
        onClick = onClick,
        onClickLabel = stringResource(id = R.string.ruleGroups_budget_title),
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val lineColor = LocalContentColor.current
        if (showsLine) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        val y = size.height * (1f - grayShare)
                        val margin = 24.dp.toPx()
                        drawLine(
                            color = lineColor, start = Offset(margin, y), end = Offset(size.width - margin, y),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                        )
                    }
            )
            Text(
                text = stringResource(
                    id = R.string.group_grayLine, GroupTexts.duration(context, group.budgetMs - group.grayAfterMs)
                ),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = cappedSp(14f), lineHeight = cappedSp(18f)
                ),
                fontWeight = FontWeight.Bold,
                // on the side of the line that has the room: the number is above, the note below
                modifier = if (grayShare > 0.27f) Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 24.dp, top = height * (1f - grayShare) + 5.dp)
                else Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = height * grayShare + 5.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = statusBar + 10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .background(reclaim.tile, CircleShape)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(id = R.string.action_back),
                    tint = scheme.onSurface, modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = face.name, style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .semantics { heading() }
            )
            val state = stringResource(id = if (group.isEnabled) R.string.state_on else R.string.state_off)
            PillButton(
                text = state, onClick = onToggle, enabled = !locked,
                color = if (group.isEnabled) scheme.inverseSurface else reclaim.tile,
                contentColor = if (group.isEnabled) scheme.inverseOnSurface else scheme.onSurface,
                modifier = Modifier.semantics {
                    contentDescription = face.name
                    stateDescription = state
                    role = Role.Switch
                }
            )
            GroupMenu(locked = locked, onRename = onRename, onDelete = onDelete)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 16.dp, top = statusBar + 84.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = numberText(face.big),
                    style = numberStyle(
                        cappedSp(
                            when {
                                face.big.length <= 2 -> 128f
                                face.big.length <= 4 -> 108f
                                face.big.length <= 8 -> 68f
                                else -> 46f
                            }
                        )
                    ),
                    maxLines = 1
                )
                face.unitLong?.let {
                    Text(
                        text = it,
                        style = numberStyle(cappedSp(27f)).copy(lineHeight = cappedSp(30f), letterSpacing = WordTracking),
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                }
            }
        }
        Text(
            text = headerNote(context, group, face), style = MaterialTheme.typography.titleSmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 24.dp, end = 24.dp, bottom = 20.dp)
        )
    }
}

/** "7 min until gray, 22 min until locked", or why nothing runs down. */
private fun headerNote(context: Context, group: RuleGroup, face: GroupFace): String {
    if (!group.hasBudget || face.look == GroupFace.Look.OFF || face.unit == null) return face.note.orEmpty()
    val (gray, end) = stepsAhead(context, group, GroupBudgets.usedMs(group), face)
    return listOfNotNull(gray, end).joinToString(", ")
}

@Composable
private fun GroupMenu(locked: Boolean, onRename: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(id = R.string.ruleGroups_menu))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(id = R.string.ruleGroups_rename)) },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                enabled = !locked,
                onClick = { open = false; onRename() }
            )
            DropdownMenuItem(
                text = { Text(stringResource(id = R.string.ruleGroups_delete)) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                enabled = !locked,
                onClick = { open = false; onDelete() }
            )
        }
    }
}

/** What the group covers, how much it allows and when, and the way to change any of it. */
@Composable
fun ScopeRow(group: RuleGroup, onEdit: () -> Unit) {
    val context = LocalContext.current
    val scope = remember(group) {
        GroupTexts.scope(context, group)?.first ?: context.getString(R.string.ruleGroups_scope_nothingYet)
    }
    val terms = remember(group) {
        val locale = Locale.getDefault()
        val budget = GroupTexts.budget(context, group) ?: context.getString(R.string.ruleGroups_noBudget_value)
        listOf(
            budget.replaceFirstChar { it.titlecase(locale) },
            GroupTexts.scheduleShort(context, group.scheduleRules).replaceFirstChar { it.lowercase(locale) }
        ).joinToString(", ")
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = PageMargin + 8.dp, top = 10.dp, bottom = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = scope, style = MaterialTheme.typography.titleMedium,
                maxLines = 3, overflow = TextOverflow.Ellipsis
            )
            Text(
                text = terms, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        PillButton(text = stringResource(id = R.string.group_edit), onClick = onEdit, minHeight = 48.dp)
    }
}

/** A row per [GroupPart]: in color with its value while it is on, plain while it is off. */
@Composable
fun PartRows(group: RuleGroup, onOpen: (GroupPart) -> Unit) {
    val context = LocalContext.current
    val hasReels = remember(group.id, group.appExceptions) { ReelsSettings.hasReelApps(context, group) }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = PageMargin)
    ) {
        GroupPart.entries.filter { it != GroupPart.REELS || hasReels }.forEach { part ->
            PartRow(
                part = part,
                on = part.isOn(group),
                available = part.isAvailable(group),
                value = if (part.isOn(group)) part.value(context, group) else stringResource(id = R.string.state_off),
                onClick = { onOpen(part) }
            )
        }
    }
}

@Composable
private fun PartRow(part: GroupPart, on: Boolean, available: Boolean, value: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val reclaim = MaterialTheme.reclaim
    val color = when {
        !on -> reclaim.tile
        part == GroupPart.LOCK -> reclaim.lock
        // the rows get stronger the way the steps get stricter
        part == GroupPart.GRAY -> reclaim.tint(scheme.primary, 0.2f)
        part == GroupPart.SCROLL_BREAK -> reclaim.tint(scheme.tertiary, 0.2f)
        part == GroupPart.REELS -> reclaim.tint(scheme.tertiary, 0.38f)
        part == GroupPart.WAIT -> reclaim.tint(scheme.primary, 0.32f)
        else -> reclaim.tint(scheme.tertiary, 0.28f)
    }
    val content = when {
        !on -> scheme.onSurfaceVariant
        part == GroupPart.LOCK -> reclaim.onLock
        else -> scheme.onSurface
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (available) 1f else 0.5f)
            .clip(RoundedCornerShape(28.dp))
            .background(color)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Text(
            text = stringResource(id = part.titleRes), style = MaterialTheme.typography.titleMedium,
            color = content, modifier = Modifier.weight(1f)
        )
        Text(
            text = value, style = MaterialTheme.typography.bodyMedium, color = content,
            textAlign = TextAlign.End
        )
    }
}

/** One part: what it does, its switch, its value, and the way to its finer settings. */
@Composable
fun PartSheet(
    group: RuleGroup,
    part: GroupPart,
    locked: Boolean,
    revision: Any,
    onToggle: (Boolean) -> Unit,
    onPick: (Step) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val available = part.isAvailable(group)
    // read again on every edit: the group is one instance that changes in place
    val on = remember(revision, part) { part.isOn(group) }
    val counting by ReelsSettings.counting.collectAsState()
    ReclaimSheet(
        title = stringResource(id = part.titleRes),
        description = stringResource(
            id = if (available) part.descriptionRes else R.string.ruleGroups_step_onlySelectedApps
        ),
        onDismiss = onDismiss
    ) {
        val title = stringResource(id = part.titleRes)
        SheetRow(
            title = stringResource(id = if (on) R.string.state_on else R.string.state_off),
            subtitle = if (on) partSentence(context, group, part, counting) else null,
            onClick = if (available && !locked) {
                { onToggle(!on) }
            } else null
        ) {
            Switch(
                checked = on, onCheckedChange = onToggle, enabled = available && !locked,
                modifier = Modifier.semantics { contentDescription = title }
            )
        }
        // the lock has no value of its own, and gray only has one inside a budget
        val valueStep = part.step?.takeIf {
            on && (it == Step.WAIT || it == Step.SCROLL_BREAK || it == Step.GRAY && group.hasBudget)
        }
        if (valueStep != null) {
            SheetRow(
                title = stringResource(id = R.string.part_value),
                onClick = if (locked) null else {
                    { onPick(valueStep) }
                }
            ) {
                Text(
                    text = part.value(context, group), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        SheetRow(
            title = stringResource(id = R.string.ruleGroups_step_tune),
            subtitle = stringResource(id = part.settingsRes),
            onClick = onOpenSettings
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

/** What the part's own settings are about, in one line. */
private val GroupPart.settingsRes: Int
    @StringRes get() = when (this) {
        GroupPart.GRAY -> R.string.ruleGroups_steps_featureSettings_gray
        GroupPart.SCROLL_BREAK -> R.string.ruleGroups_steps_featureSettings_scroll
        GroupPart.LOCK, GroupPart.WAIT -> R.string.ruleGroups_steps_featureSettings_lock
        GroupPart.REELS -> R.string.reels_featureSettings_subtitle
        GroupPart.HIDE_PARTS -> R.string.uiHider_featureSettings_subtitle
    }

/** What the part does in this group, in words. */
@Composable
private fun partSentence(context: Context, group: RuleGroup, part: GroupPart, counting: Boolean): String = when (part) {
    GroupPart.WAIT ->
        stringResource(id = R.string.ruleGroups_step_wait_on, GroupTexts.seconds(context, group.waitBeforeOpeningMs))

    GroupPart.GRAY -> if (!group.hasBudget || group.graysFromStart) {
        stringResource(id = R.string.ruleGroups_step_gray_always)
    } else {
        stringResource(id = R.string.ruleGroups_step_gray_on, GroupTexts.minutes(context, group.grayAfterMs))
    }

    GroupPart.SCROLL_BREAK ->
        stringResource(id = R.string.ruleGroups_step_scrollBreak_on, GroupTexts.minutes(context, group.scrollBreakAfterMs))

    GroupPart.LOCK -> if (group.hasBudget) {
        GroupTexts.lockOn(context, group.budgetMs, group.budgetPeriod, group.scheduleRules.isNotEmpty())
    } else {
        stringResource(id = R.string.ruleGroups_step_lock_always)
    }

    GroupPart.REELS -> when {
        group.reelsBlockAll -> stringResource(id = R.string.reels_step_blockAll)
        !counting -> stringResource(id = R.string.reels_limit_needsCounting)
        else -> pluralStringResource(R.plurals.reels_step_on, group.reelLimit, group.reelLimit)
    }

    GroupPart.HIDE_PARTS -> stringResource(id = R.string.uiHider_step_on)
}

/** A line in a sheet with what it leads to or sets at its end. */
@Composable
private fun SheetRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    end: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.reclaim.onTile)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 60.dp)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let {
                Text(
                    text = it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        end()
    }
}

/**
 * The rule as one sentence whose changeable parts are links, the group's apps as icons above it,
 * and below it the same parts as rows.
 */
@Composable
fun EditSheet(
    group: RuleGroup,
    revision: Any,
    onPart: (SentencePart) -> Unit,
    onRename: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val linkStyle = SpanStyle(
        color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline
    )
    val sentence = remember(revision, linkStyle) { GroupSentence.build(context, group, linkStyle, onPart) }
    val apps = remember(revision) { Websites.appsOf(group.appExceptions).sorted() }
    val websites = remember(revision) { Websites.websitesOf(group.appExceptions).sorted() }
    ReclaimSheet(title = GroupTexts.name(context, group), onDismiss = onDismiss) {
        if (apps.isNotEmpty() || websites.isNotEmpty()) {
            ScopeIcons(apps = apps, websites = websites, allApps = !group.canHoldBackApps)
        }
        Text(
            text = sentence.main,
            style = MaterialTheme.typography.titleLarge.copy(lineHeight = 30.sp),
            fontWeight = FontWeight.Medium
        )
        sentence.steps?.let {
            // what happens as the budget runs down, or that there is none: the values in it are
            // links, the words around them are not
            Text(
                text = it, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        val arrow: @Composable () -> Unit = {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
        SheetRow(
            title = stringResource(id = R.string.group_edit_apps),
            subtitle = remember(revision) {
                GroupTexts.scope(context, group)?.first ?: context.getString(R.string.ruleGroups_scope_nothingYet)
            },
            onClick = { onPart(SentencePart.SCOPE) }, end = arrow
        )
        SheetRow(
            title = stringResource(id = R.string.ruleGroups_budget_title),
            subtitle = remember(revision) {
                (GroupTexts.budget(context, group) ?: context.getString(R.string.ruleGroups_noBudget_value))
                    .replaceFirstChar { it.titlecase(Locale.getDefault()) }
            },
            onClick = { onPart(SentencePart.BUDGET) }, end = arrow
        )
        SheetRow(
            title = stringResource(id = R.string.ruleGroups_when_title),
            subtitle = remember(revision) { GroupTexts.scheduleShort(context, group.scheduleRules) },
            onClick = { onPart(SentencePart.SCHEDULE) }, end = arrow
        )
        if (onRename != null) {
            SheetRow(
                title = stringResource(id = R.string.ruleGroups_name),
                subtitle = GroupTexts.name(context, group), onClick = onRename, end = arrow
            )
        }
    }
}

/** The dialog for the value of the step in [picking], if any. */
@Composable
fun StepValuePicker(
    group: RuleGroup,
    picking: Step?,
    onPickingChange: (Step?) -> Unit,
    onWait: (Long) -> Unit,
    onGrayAfter: (Long) -> Unit,
    onScrollBreakAfter: (Long) -> Unit,
) {
    val context = LocalContext.current
    when (picking) {
        Step.WAIT -> NumberPickerDialog(
            titleText = stringResource(id = Step.WAIT.titleRes),
            initialValue = (group.waitBeforeOpeningMs / 1000L).toInt(),
            range = WaitChoicesSeconds,
            label = { context.getString(R.string.duration_seconds_short, it) },
            onValueSelected = { onWait(it * 1000L) },
            onDismissRequest = { onPickingChange(null) }
        )

        Step.GRAY -> {
            val budgetMinutes = (group.budgetMs / 60_000L).toInt()
            // on a grid of five minutes, plus the budget itself where that is off the grid
            val choices = ((0..budgetMinutes step 5) + budgetMinutes).distinct()
            val current = (group.grayAfterMs / 60_000L).toInt()
            NumberPickerDialog(
                titleText = stringResource(id = R.string.ruleGroups_step_gray_from),
                // a threshold off the grid (a migrated budget can be any minute) starts out on
                // the nearest choice
                initialValue = choices.minBy { abs(it - current) },
                range = choices,
                label = {
                    if (it == 0) context.getString(R.string.ruleGroups_step_gray_fromStart)
                    else context.getString(R.string.ruleGroups_step_gray_fromMinutes, it)
                },
                onValueSelected = { onGrayAfter(it * 60_000L) },
                onDismissRequest = { onPickingChange(null) }
            )
        }

        Step.SCROLL_BREAK -> NumberPickerDialog(
            titleText = stringResource(id = R.string.feature_doomScrolling_timeUntilWarning),
            initialValue = (group.scrollBreakAfterMs / 60_000L).toInt().coerceAtLeast(1),
            range = 1..60,
            label = { context.getString(R.string.duration_minutes, it) },
            onValueSelected = { onScrollBreakAfter(it * 60_000L) },
            onDismissRequest = { onPickingChange(null) }
        )

        else -> {}
    }
}

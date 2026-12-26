package com.flx_apps.digitaldetox.ui.screens.rule_groups

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.rules.GroupBudgets
import com.flx_apps.digitaldetox.rules.RuleGroup
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavViewModel
import com.flx_apps.digitaldetox.ui.screens.nav_host.NavigationRoutes
import com.flx_apps.digitaldetox.ui.screens.schedule.rememberCurrentMinute
import com.flx_apps.digitaldetox.ui.theme.reclaim
import com.flx_apps.digitaldetox.ui.widgets.PageGap
import com.flx_apps.digitaldetox.ui.widgets.PageHeader
import com.flx_apps.digitaldetox.ui.widgets.PageMargin
import com.flx_apps.digitaldetox.ui.widgets.PillButton
import com.flx_apps.digitaldetox.ui.widgets.Tile

/** Every group with how far it is from turning gray and from its lock. */
@Composable
fun GroupsTab(navViewModel: NavViewModel = NavViewModel.navViewModel()) {
    val groupsChanged by RuleGroups.changes.collectAsState()
    val groups = remember(groupsChanged) { RuleGroups.all.toList() }
    val newGroup = { navViewModel.openRoute(NavigationRoutes.NewRuleGroup) }
    LazyColumn(
        contentPadding = PaddingValues(start = PageMargin, end = PageMargin, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(PageGap),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            PageHeader(stringResource(id = R.string.tab_groups)) {
                PillButton(
                    text = stringResource(id = R.string.ruleGroups_new),
                    onClick = newGroup,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
        if (groups.isEmpty()) item { EmptyGroupsCard(onNewGroup = newGroup) }
        items(groups, key = { it.id }) { group ->
            GroupBarTile(
                group = group,
                revision = groupsChanged,
                onClick = { navViewModel.openRoute(NavigationRoutes.RuleGroup(group.id)) }
            )
        }
    }
}

/** What a group is for, while there is none. */
@Composable
fun EmptyGroupsCard(onNewGroup: () -> Unit) {
    Tile(contentPadding = PaddingValues(22.dp)) {
        Text(
            text = stringResource(id = R.string.ruleGroups_empty_title),
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = stringResource(id = R.string.ruleGroups_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)
        )
        Button(onClick = onNewGroup) { Text(text = stringResource(id = R.string.ruleGroups_new)) }
    }
}

@Composable
private fun GroupBarTile(group: RuleGroup, revision: Long, onClick: () -> Unit) {
    val context = LocalContext.current
    val now = rememberCurrentMinute()
    val face = rememberGroupFace(group, revision)
    val usedMs = remember(group, now, revision) { if (group.hasBudget) GroupBudgets.usedMs(group) else 0L }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val counts = group.hasBudget && face.look != GroupFace.Look.OFF
    Tile(onClick = onClick, modifier = Modifier.alpha(if (group.isEnabled) 1f else 0.6f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = face.name, style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
            Text(
                text = when {
                    counts -> stringResource(
                        id = R.string.ruleGroups_card_usedOf,
                        GroupTexts.duration(context, usedMs.coerceAtMost(group.budgetMs)),
                        GroupTexts.duration(context, group.budgetMs)
                    )

                    face.unit != null -> "${face.big} ${face.unit}"
                    else -> face.big
                },
                style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 1
            )
        }
        if (!counts) {
            // nothing runs down here: say what the group covers and what it is doing instead
            val scope = remember(group, revision) {
                GroupTexts.scope(context, group)?.first ?: context.getString(R.string.ruleGroups_scope_nothingYet)
            }
            Text(
                text = scope, style = MaterialTheme.typography.bodyMedium, color = muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
            face.note?.let {
                Text(
                    text = it, style = MaterialTheme.typography.titleSmall,
                    color = if (face.look == GroupFace.Look.LOCKED) MaterialTheme.reclaim.lockText
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            return@Tile
        }
        GroupBar(group = group, usedMs = usedMs, face = face, modifier = Modifier.padding(top = 10.dp))
        GroupBarCaptions(group = group, usedMs = usedMs, face = face, modifier = Modifier.padding(top = 8.dp))
    }
}

/**
 * The group's budget from left to right: what is used, faint; the time left in color; the time
 * left in gray; and the lock at the end, where the group has one.
 */
@Composable
private fun GroupBar(group: RuleGroup, usedMs: Long, face: GroupFace, modifier: Modifier = Modifier) {
    val reclaim = MaterialTheme.reclaim
    val locks = group.locks && group.canHoldBackApps
    val locked = face.look == GroupFace.Look.LOCKED
    val used = (usedMs.toFloat() / group.budgetMs).coerceIn(0f, 1f)
    val grayAt = if (group.grays) (group.grayAfterMs.toFloat() / group.budgetMs).coerceIn(0f, 1f) else 1f
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
                .clip(CircleShape)
                .background(if (locked) reclaim.lock else reclaim.used)
        ) {
            if (!locked) {
                BarPart(used, Color.Transparent)
                BarPart((grayAt - used).coerceAtLeast(0f), MaterialTheme.colorScheme.primary)
                BarPart(1f - maxOf(grayAt, used), reclaim.gray)
            }
        }
        if (locks) {
            CompositionLocalProvider(
                LocalContentColor provides if (locked) reclaim.onLock else MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(30.dp)
                        .background(if (locked) reclaim.lock else reclaim.onTile, CircleShape)
                ) { LockSign(17.dp) }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BarPart(share: Float, color: Color) {
    if (share <= 0f) return
    Box(
        modifier = Modifier
            .weight(share)
            .fillMaxHeight()
            .background(color)
    )
}

@Composable
private fun GroupBarCaptions(group: RuleGroup, usedMs: Long, face: GroupFace, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val left = stepsAhead(context, group, usedMs, face)
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = left.first.orEmpty(), style = MaterialTheme.typography.titleSmall,
            color = if (face.look == GroupFace.Look.LOCKED) MaterialTheme.reclaim.lockText
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = left.second.orEmpty(), style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

/** "7 min until gray" and "22 min until locked", or what has come already. */
internal fun stepsAhead(
    context: android.content.Context, group: RuleGroup, usedMs: Long, face: GroupFace
): Pair<String?, String?> {
    fun ahead(id: Int, ms: Long) =
        context.getString(id, GroupTexts.duration(context, (ms + 59_999L) / 60_000L * 60_000L))

    val leftMs = group.budgetMs - usedMs
    if (leftMs <= 0L || face.look == GroupFace.Look.LOCKED || face.unit == null) return face.big to face.note
    val locks = group.locks && group.canHoldBackApps
    val graysInside = group.grays && group.grayAfterMs < group.budgetMs
    val gray = when {
        !graysInside -> null
        usedMs >= group.grayAfterMs -> context.getString(R.string.face_note_grayNow)
        else -> ahead(R.string.ahead_gray, group.grayAfterMs - usedMs)
    }
    val end = ahead(
        when {
            locks -> R.string.ahead_lock
            group.grays && !graysInside -> R.string.ahead_gray
            else -> R.string.ahead_end
        }, leftMs
    )
    return gray to end
}

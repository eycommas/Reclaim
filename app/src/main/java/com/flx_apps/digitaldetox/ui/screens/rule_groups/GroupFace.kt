package com.flx_apps.digitaldetox.ui.screens.rule_groups

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.features.EmergencyBrakeFeature
import com.flx_apps.digitaldetox.features.PauseButtonFeature
import com.flx_apps.digitaldetox.reels.ReelsSettings
import com.flx_apps.digitaldetox.reels.ReelsStore
import com.flx_apps.digitaldetox.rules.BrakeMode
import com.flx_apps.digitaldetox.rules.BudgetPeriod
import com.flx_apps.digitaldetox.rules.GroupBudgets
import com.flx_apps.digitaldetox.rules.RuleGroup
import com.flx_apps.digitaldetox.rules.RuleGroups
import com.flx_apps.digitaldetox.ui.screens.schedule.ScheduleStatus
import com.flx_apps.digitaldetox.ui.screens.schedule.momentText
import com.flx_apps.digitaldetox.ui.screens.schedule.rememberCurrentMinute
import com.flx_apps.digitaldetox.ui.screens.schedule.scheduleStatus
import com.flx_apps.digitaldetox.ui.theme.WordTracking
import com.flx_apps.digitaldetox.ui.theme.cappedSp
import com.flx_apps.digitaldetox.ui.theme.numberStyle
import com.flx_apps.digitaldetox.ui.theme.numberText
import com.flx_apps.digitaldetox.ui.theme.reclaim
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val MINUTE_MS = 60_000L

private fun minutesUp(ms: Long): Int = ((ms + MINUTE_MS - 1) / MINUTE_MS).toInt()

/**
 * A group as its card shows it: the one thing worth reading from across the room, large, a line
 * on what comes next, and how much is left as the height of the color on the card.
 */
class GroupFace(
    val name: String,
    /** The large text: a number, or a word for a state that has none. */
    val big: String,
    /** What [big] counts, after it; null for a word. */
    val unit: String?,
    /** [unit] on two lines, for the group's own page. */
    val unitLong: String?,
    /** What happens next, or why the group is quiet. */
    val note: String?,
    /** What is left of the budget, from 0 to 1; 1 for a group that has none and is at work. */
    val left: Float,
    val look: Look,
    /** Groups take turns between the theme's two colors. */
    val second: Boolean,
) {
    enum class Look {
        /** Counting, in the group's color. */
        COLOR,

        /** Its apps are gray, and so is the card. */
        GRAY,

        /** Its apps are out of reach. */
        LOCKED,

        /** Switched off, or outside its schedule. */
        OFF,
    }

    companion object {
        fun of(context: Context, group: RuleGroup, now: LocalDateTime): GroupFace {
            ReelsStore.init(context)
            val usedMs = if (group.hasBudget) GroupBudgets.usedMs(group) else 0L
            val leftMs = if (group.hasBudget) (group.budgetMs - usedMs).coerceAtLeast(0L) else 0L
            val left = if (group.hasBudget) leftMs.toFloat() / group.budgetMs else 1f

            fun face(
                big: String, look: Look, note: String? = null, unit: String? = null,
                unitLong: String? = unit, fraction: Float = left,
            ) = GroupFace(
                name = GroupTexts.name(context, group), big = big, unit = unit, unitLong = unitLong,
                note = note, left = if (look == Look.LOCKED || look == Look.OFF) 0f else fraction,
                look = look, second = RuleGroups.all.indexOfFirst { it.id == group.id } % 2 == 1
            )

            /** What is left of the budget as the large number. */
            fun timeLeft(look: Look, note: String?): GroupFace {
                val minutes = minutesUp(leftMs)
                return if (minutes < 60) face(
                    minutes.toString(), look, note,
                    unit = context.getString(R.string.face_minutesLeft),
                    unitLong = context.getString(R.string.face_minutesLeft_long)
                ) else face(
                    if (minutes % 60 == 0) "${minutes / 60}" else "%d:%02d".format(minutes / 60, minutes % 60),
                    look, note,
                    unit = context.getString(R.string.face_hoursLeft),
                    // "1 hours left" would be wrong where the plural differs
                    unitLong = context.getString(
                        if (minutes == 60) R.string.face_hoursLeft else R.string.face_hoursLeft_long
                    )
                )
            }

            val word = { id: Int -> context.getString(id) }
            val locks = group.locks && group.canHoldBackApps

            if (!group.isEnabled) {
                return face(word(R.string.state_off), Look.OFF, word(R.string.face_note_switchedOff))
            }
            // a brake holds whatever the schedule and the budget say
            if (EmergencyBrakeFeature.isBraking() && group.brakeMode != BrakeMode.AS_USUAL) {
                val until = context.getString(R.string.home_state_braking, EmergencyBrakeFeature.endsAtText())
                return if (group.brakeMode == BrakeMode.LOCK) {
                    face(word(R.string.ruleGroups_status_locked), Look.LOCKED, until)
                } else {
                    face(word(R.string.ruleGroups_status_gray), Look.GRAY, until)
                }
            }
            if (group.isPaused) {
                val until = context.getString(R.string.home_state_paused, PauseButtonFeature.endsAtText())
                return if (leftMs > 0L) timeLeft(Look.OFF, until)
                else face(word(R.string.face_paused), Look.OFF, until)
            }
            if (!group.isActiveAt(now)) {
                val until = (scheduleStatus(group.scheduleRules, now) as? ScheduleStatus.InactiveUntil)?.until
                return face(
                    word(R.string.state_off), Look.OFF, until?.let {
                        context.getString(
                            R.string.ruleGroups_status_offUntil, momentText(it, now, Locale.getDefault())
                        )
                    }
                )
            }
            if (group.hasBudget && leftMs > 0L) {
                val grayReached = GroupBudgets.isGrayReached(group)
                val grayAhead = group.grays && !grayReached && group.grayAfterMs < group.budgetMs
                return timeLeft(
                    if (grayReached) Look.GRAY else Look.COLOR,
                    when {
                        grayAhead -> context.getString(
                            R.string.face_note_grayIn,
                            GroupTexts.duration(context, minutesUp(group.grayAfterMs - usedMs) * MINUTE_MS)
                        )

                        grayReached -> word(R.string.face_note_grayNow)
                        locks -> word(R.string.face_note_locksAtEnd)
                        group.grays -> word(R.string.face_note_graysAtEnd)
                        else -> null
                    }
                )
            }
            if (locks) return face(word(R.string.ruleGroups_status_locked), Look.LOCKED, lockedUntil(context, group, now))
            if (group.grays) {
                return face(
                    word(R.string.ruleGroups_status_gray), Look.GRAY, lockedUntil(context, group, now),
                    fraction = 1f
                )
            }
            if (group.hasBudget) {
                return face(word(R.string.ruleGroups_status_usedUp), Look.OFF, lockedUntil(context, group, now))
            }
            return when {
                group.waits -> face(
                    (group.waitBeforeOpeningMs / 1000L).toString(), Look.COLOR,
                    unit = word(R.string.face_waitSeconds)
                )

                group.breaksScrolling -> face(
                    minutesUp(group.scrollBreakAfterMs).toString(), Look.COLOR,
                    unit = word(R.string.face_scrollMinutes)
                )

                group.limitsReels && !group.reelsBlockAll -> face(
                    "${ReelsStore.countToday(ReelsSettings.reelAppsCoveredBy(group))} / ${group.reelLimit}",
                    Look.COLOR, unit = word(R.string.metric_reels)
                )

                group.limitsReels -> face(
                    word(R.string.state_on), Look.COLOR, word(R.string.reels_step_blockAll)
                )

                group.hidesParts -> face(word(R.string.state_on), Look.COLOR, word(R.string.uiHider_step))
                else -> face(word(R.string.state_on), Look.COLOR, word(R.string.ruleGroups_status_noSteps))
            }
        }

        /**
         * Until when what has run out stays that way: the next full hour, tomorrow, or the next
         * time the group's schedule opens.
         */
        internal fun lockedUntil(context: Context, group: RuleGroup, now: LocalDateTime): String {
            if (!group.hasBudget) {
                val until = (scheduleStatus(group.scheduleRules, now) as? ScheduleStatus.ActiveUntil)?.until
                return if (until == null) context.getString(R.string.ruleGroups_step_lock_always)
                else context.getString(R.string.face_note_until, momentText(until, now, Locale.getDefault()))
            }
            return when {
                group.budgetPeriod == BudgetPeriod.HOUR -> context.getString(
                    R.string.face_note_until,
                    GroupTexts.time(now.truncatedTo(ChronoUnit.HOURS).plusHours(1).toLocalTime())
                )

                group.scheduleRules.isNotEmpty() -> context.getString(R.string.face_note_nextWindow)
                else -> context.getString(R.string.face_note_tomorrow)
            }
        }

        /**
         * Which groups the first page shows: the ones that count and run out first, then those
         * that have run out, then the ones without a budget, and quiet ones last.
         */
        fun mostPressing(groups: List<RuleGroup>, now: LocalDateTime): List<RuleGroup> =
            groups.sortedBy { group ->
                when {
                    !group.isEnabled -> Long.MAX_VALUE
                    !group.isActiveAt(now) -> Long.MAX_VALUE - 1
                    !group.hasBudget -> Long.MAX_VALUE - 2
                    else -> (GroupBudgets.leftMs(group) ?: 0L).let { if (it > 0L) it else Long.MAX_VALUE - 3 }
                }
            }
    }
}

/** The face of [group] as of now; it follows the clock, a brake and edits. */
@Composable
fun rememberGroupFace(group: RuleGroup, revision: Any? = null): GroupFace {
    val context = LocalContext.current
    val now = rememberCurrentMinute()
    val brakeToken by EmergencyBrakeFeature.stateToken.collectAsState()
    val groupsChanged by RuleGroups.changes.collectAsState()
    return remember(group, now, brakeToken, groupsChanged, revision) { GroupFace.of(context, group, now) }
}

/** The two strengths of a card's color and what is written on them. */
class FaceColors(val empty: Color, val full: Color, val content: Color)

@Composable
fun GroupFace.colors(): FaceColors {
    val scheme = MaterialTheme.colorScheme
    val reclaim = MaterialTheme.reclaim
    val tone = when {
        look == GroupFace.Look.GRAY -> reclaim.gray
        second -> scheme.tertiary
        else -> scheme.primary
    }
    return when (look) {
        GroupFace.Look.LOCKED -> FaceColors(reclaim.lock, reclaim.lock, reclaim.onLock)
        GroupFace.Look.OFF -> FaceColors(scheme.surfaceContainerHighest, scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
        else -> FaceColors(reclaim.tint(tone, 0.17f), reclaim.tint(tone, 0.44f), scheme.onSurface)
    }
}

private val DrainEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** [target] as a height that drains from full when the card first shows, and moves on changes. */
@Composable
private fun animatedLevel(target: Float): State<Float> {
    var shown by rememberSaveable { mutableStateOf(false) }
    val level = remember { Animatable(if (shown) target else 1f) }
    LaunchedEffect(target) {
        shown = true
        level.animateTo(target, tween(durationMillis = 900, easing = DrainEasing))
    }
    return level.asState()
}

/** A surface in the colors of [face], filled from below as high as what is left. */
@Composable
fun FilledSurface(
    face: GroupFace,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = face.colors()
    val level by animatedLevel(face.left)
    CompositionLocalProvider(LocalContentColor provides colors.content) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(colors.empty)
                .drawBehind {
                    val height = size.height * level
                    drawRect(colors.full, Offset(0f, size.height - height), Size(size.width, height))
                }
                .then(
                    if (onClick == null) Modifier
                    else Modifier.clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                ),
            content = content
        )
    }
}

/** The large text of [face] with its unit behind it on the same line. */
@Composable
private fun BigText(face: GroupFace, size: Float, unitSize: Float, modifier: Modifier = Modifier) {
    // a word is longer than any number and says less, so it is set smaller
    val fitted = if (face.unit != null && face.big.length <= 4) size else if (face.big.length <= 8) size * 0.72f else size * 0.52f
    val unitStyle = SpanStyle(fontSize = cappedSp(unitSize), letterSpacing = WordTracking)
    Text(
        text = buildAnnotatedString {
            append(numberText(face.big))
            face.unit?.let { withStyle(unitStyle) { append(" $it") } }
        },
        style = numberStyle(cappedSp(fitted)),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/** The large card of the group that needs a look first. */
@Composable
fun GroupHeroCard(group: RuleGroup, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val face = rememberGroupFace(group)
    val scope = remember(group.appExceptions, group.appExceptionListType, group.websiteListType) {
        GroupTexts.scope(context, group)?.first ?: context.getString(R.string.ruleGroups_scope_nothingYet)
    }
    FilledSurface(face, RoundedCornerShape(32.dp), modifier.fillMaxWidth(), onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 232.dp)
                .padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 20.dp)
        ) {
            Row {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = face.name, style = MaterialTheme.typography.titleLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = scope, style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (face.look == GroupFace.Look.LOCKED) LockSign(36.dp)
            }
            BigText(face, size = 84f, unitSize = 34f, modifier = Modifier.padding(top = 4.dp))
            // the line at the bottom keeps to the bottom, however little stands above it
            Spacer(modifier = Modifier.height(28.dp))
        }
        face.note?.let {
            Text(
                text = it, style = MaterialTheme.typography.bodyMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            )
        }
    }
}

/** One of the smaller cards under the large one. */
@Composable
fun GroupSmallCard(group: RuleGroup, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val face = rememberGroupFace(group)
    FilledSurface(face, RoundedCornerShape(30.dp), modifier, onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .heightIn(min = 150.dp)
                .padding(start = 18.dp, end = 16.dp, top = 15.dp, bottom = 16.dp)
        ) {
            Row {
                Text(
                    text = face.name, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                if (face.look == GroupFace.Look.LOCKED) LockSign(26.dp)
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = numberText(face.big),
                style = numberStyle(cappedSp(if (face.big.length <= 4) 42f else if (face.big.length <= 8) 34f else 24f)),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )
            (face.unit ?: face.note)?.let {
                Text(
                    text = it, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
internal fun LockSign(size: Dp, modifier: Modifier = Modifier) = Icon(
    imageVector = Icons.Outlined.Lock, contentDescription = null, modifier = modifier.size(size)
)

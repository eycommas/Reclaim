package com.flx_apps.digitaldetox.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.theme.reclaim
import com.flx_apps.digitaldetox.ui.widgets.PageBlockShape
import com.flx_apps.digitaldetox.ui.widgets.PageHeader
import com.flx_apps.digitaldetox.ui.widgets.PageMargin
import com.flx_apps.digitaldetox.ui.widgets.PillButton
import com.flx_apps.digitaldetox.ui.widgets.StatusBarIconsOn
import com.flx_apps.digitaldetox.ui.widgets.StatusBarStrip
import com.flx_apps.digitaldetox.ui.widgets.TileShape
import kotlin.math.roundToInt

private val RowHeight = 62.dp
private val RowStep = RowHeight + 8.dp

/** Longer than a system long press, so a slow tap on a card still opens the card. */
private const val EDIT_PRESS_MS = 550L

/**
 * Calls [onHold] when any point of the page is held, whatever lies there. It listens before the
 * cards do and leaves everything to them until the time is up; then the rest of the gesture is
 * eaten, so letting go does not open the card under the finger.
 */
internal fun Modifier.onHoldAnywhere(onHold: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val letGo = withTimeoutOrNull(EDIT_PRESS_MS) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val moved = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                if (change.changedToUpIgnoreConsumed() || moved || event.changes.size > 1) break
            }
            true
        }
        if (letGo != null) return@awaitEachGesture
        onHold()
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
    }
}

/**
 * The first page as two lists of its parts, on the same block of color and below it as on the
 * page itself: dragged into order, and shown or hidden with the eye. Every change is kept at
 * once, there is nothing to save.
 */
@Composable
internal fun HomeEditor(onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    val layout by HomeLayoutSettings.layout.collectAsState()
    val block = todayBlockColors()
    val scroll = rememberScrollState()
    val statusBar = WindowInsets.statusBars.getTop(LocalDensity.current)
    var blockHeight by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val blockAtTop by remember { derivedStateOf { scroll.value < blockHeight - statusBar } }
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(bottom = 20.dp)
        ) {
            CompositionLocalProvider(LocalContentColor provides block.content) {
                Column(
                    modifier = Modifier
                        .onSizeChanged { blockHeight = it.height }
                        .clip(PageBlockShape)
                        .background(block.color)
                        .padding(start = PageMargin, end = PageMargin, bottom = 12.dp)
                ) {
                    PageHeader(stringResource(id = R.string.home_edit_title)) {
                        PillButton(text = stringResource(id = R.string.action_done), onClick = onDone)
                    }
                    Text(
                        text = stringResource(id = R.string.home_edit_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    ZoneHeading(HomeZone.NUMBERS)
                    ZoneList(layout, HomeZone.NUMBERS)
                }
            }
            Column(modifier = Modifier.padding(horizontal = PageMargin)) {
                ZoneHeading(HomeZone.GROUPS)
                ZoneList(layout, HomeZone.GROUPS)
                if (layout != HomeLayout.Default) {
                    TextButton(
                        onClick = { HomeLayoutSettings.set(HomeLayout.Default) },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) { Text(text = stringResource(id = R.string.home_edit_reset)) }
                }
            }
        }
        val behindStatusBar = if (blockAtTop) block.color else MaterialTheme.reclaim.page
        StatusBarStrip(behindStatusBar)
        StatusBarIconsOn(behindStatusBar)
    }
}

@Composable
private fun ZoneHeading(zone: HomeZone) = Text(
    text = stringResource(id = zone.label), style = MaterialTheme.typography.titleSmall,
    modifier = Modifier
        .padding(start = 6.dp, end = 6.dp, top = 18.dp, bottom = 8.dp)
        .semantics { heading() }
)

@Composable
private fun ZoneList(layout: HomeLayout, zone: HomeZone) {
    val sections = remember(zone) { HomeSection.entries.filter { it.zone == zone } }
    val order = layout.of(zone)
    val haptics = LocalHapticFeedback.current
    val step = with(LocalDensity.current) { RowStep.toPx() }
    var held by remember { mutableStateOf<HomeSection?>(null) }
    var heldY by remember { mutableFloatStateOf(0f) }

    // these read the layout afresh: a gesture outlives the composition that started it
    fun indexOf(section: HomeSection) = HomeLayoutSettings.layout.value.of(zone).indexOf(section)

    fun move(section: HomeSection, to: Int) {
        if (to !in sections.indices || indexOf(section) == to) return
        HomeLayoutSettings.set(HomeLayoutSettings.layout.value.moved(section, to))
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun hold(section: HomeSection) {
        heldY = indexOf(section) * step
        held = section
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun drag(section: HomeSection, by: Float) {
        // a hold on the handle starts both gestures, and the one that gives way lets go of the row
        held = section
        heldY = (heldY + by).coerceIn(0f, (sections.size - 1) * step)
        move(section, (heldY / step).roundToInt())
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowStep * sections.size)
    ) {
        sections.forEach { section ->
            key(section) {
                val index = order.indexOf(section)
                val isHeld = held == section
                val y by animateFloatAsState(
                    targetValue = if (isHeld) heldY else index * step,
                    animationSpec = if (isHeld) snap() else spring(stiffness = 500f),
                    label = "row"
                )
                SectionRow(
                    section = section,
                    isHidden = section in layout.hidden,
                    isHeld = isHeld,
                    onVisibility = {
                        val hidden = layout.hidden
                        HomeLayoutSettings.set(
                            layout.copy(hidden = if (section in hidden) hidden - section else hidden + section)
                        )
                    },
                    onHold = { hold(section) },
                    onDrag = { drag(section, it) },
                    onRelease = { held = null },
                    onMoveBy = { move(section, indexOf(section) + it) },
                    modifier = Modifier
                        .zIndex(if (isHeld) 1f else 0f)
                        .offset { IntOffset(0, y.roundToInt()) }
                )
            }
        }
    }
}

@Composable
private fun SectionRow(
    section: HomeSection,
    isHidden: Boolean,
    isHeld: Boolean,
    onVisibility: () -> Unit,
    onHold: () -> Unit,
    onDrag: (Float) -> Unit,
    onRelease: () -> Unit,
    onMoveBy: (Int) -> Unit,
    modifier: Modifier,
) {
    val up = stringResource(id = R.string.home_edit_up)
    val down = stringResource(id = R.string.home_edit_down)
    val scheme = MaterialTheme.colorScheme
    val scale by animateFloatAsState(if (isHeld) 1.03f else 1f, label = "held")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(RowHeight)
            .scale(scale)
            .clip(TileShape)
            .background(if (isHeld) scheme.primaryContainer else MaterialTheme.reclaim.tile)
            // anywhere on the row after a long press, and at once on the handle below
            .pointerInput(section) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onHold() }, onDragEnd = onRelease, onDragCancel = onRelease
                ) { change, amount ->
                    change.consume()
                    onDrag(amount.y)
                }
            }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(up) { onMoveBy(-1); true },
                    CustomAccessibilityAction(down) { onMoveBy(1); true }
                )
            }
            .padding(start = 8.dp, end = 8.dp)
    ) {
        Icon(
            Icons.Default.DragHandle, contentDescription = null, tint = scheme.onSurfaceVariant,
            modifier = Modifier
                .pointerInput(section) {
                    detectVerticalDragGestures(
                        onDragStart = { onHold() }, onDragEnd = onRelease, onDragCancel = onRelease
                    ) { change, amount ->
                        change.consume()
                        onDrag(amount)
                    }
                }
                .padding(12.dp)
                .size(24.dp)
        )
        Text(
            text = stringResource(id = section.label), style = MaterialTheme.typography.titleMedium,
            color = if (isHeld) scheme.onPrimaryContainer else scheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
                .alpha(if (isHidden) 0.45f else 1f)
        )
        IconButton(onClick = onVisibility) {
            Icon(
                if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = stringResource(id = if (isHidden) R.string.home_edit_show else R.string.home_edit_hide),
                tint = if (isHidden) scheme.onSurfaceVariant.copy(alpha = 0.6f) else scheme.primary
            )
        }
    }
}

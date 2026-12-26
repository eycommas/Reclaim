package com.flx_apps.digitaldetox.ui.widgets

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.flx_apps.digitaldetox.ui.theme.reclaim

/** How far the tiles of a page keep from its edges, and from each other. */
val PageMargin = 16.dp
val PageGap = 10.dp

val TileShape = RoundedCornerShape(28.dp)

/** The head of a tab: its name, large, and at the end the one thing that belongs next to it. */
@Composable
fun PageHeader(title: String, modifier: Modifier = Modifier, end: @Composable RowScope.() -> Unit = {}) =
    PageHeader(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        modifier = modifier, end = end
    )

/** [PageHeader] with something other than text for a title. */
@Composable
fun PageHeader(
    title: @Composable () -> Unit, modifier: Modifier = Modifier, end: @Composable RowScope.() -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 6.dp, top = 12.dp, bottom = 6.dp)
            .heightIn(min = 48.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        ) { title() }
        end()
    }
}

/** The page's color behind the status bar, so what scrolls under it does not run into the clock. */
@Composable
fun StatusBarStrip() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(MaterialTheme.reclaim.page)
    )
}

/**
 * Status bar icons that can be read on [color] for as long as this is shown. The theme picks them
 * for its page, which leaves dark icons on a card that is dark in the light theme.
 */
@Composable
fun StatusBarIconsOn(color: Color) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    val dark = color.luminance() < 0.2f
    DisposableEffect(window, view, dark) {
        val controller = WindowCompat.getInsetsController(window, view)
        val before = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = !dark
        onDispose { controller.isAppearanceLightStatusBars = before }
    }
}

/** A plain rounded surface on the page. */
@Composable
fun Tile(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.reclaim.tile,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(TileShape)
                .background(color)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(contentPadding),
            content = content
        )
    }
}

/** A fully rounded button with bold text, filled with [color]. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.reclaim.tile,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    minHeight: Dp = 44.dp,
    horizontalPadding: Dp = 18.dp,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            modifier = modifier
                .alpha(if (enabled) 1f else 0.45f)
                .clip(CircleShape)
                .background(color)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = minHeight)
                .padding(horizontal = horizontalPadding, vertical = 6.dp)
        ) {
            leading?.invoke()
            Text(
                text = text,
                style = if (minHeight > 50.dp) MaterialTheme.typography.titleMedium
                else MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * A choice of one out of a few next to each other, the picked one filled.
 * @param trailing what follows an option's text, such as the arrow of one that opens a sheet
 */
@Composable
fun <T> SegmentSwitch(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    track: Color = MaterialTheme.reclaim.tile,
    trailing: (@Composable (T) -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(track)
            .padding(4.dp)
            .selectableGroup()
    ) {
        options.forEach { option ->
            val on = option == selected
            val content = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            CompositionLocalProvider(LocalContentColor provides content) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .selectable(selected = on, role = Role.RadioButton) { onSelected(option) }
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    trailing?.invoke(option)
                }
            }
        }
    }
}

/** A sheet from below with a large title. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReclaimSheet(
    title: String,
    onDismiss: () -> Unit,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.reclaim.tile,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(PageGap),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() }
            )
            description?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            content()
        }
    }
}

/** The smaller heading over a tile further down a page. */
@Composable
fun TileHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(start = 10.dp, top = 12.dp)
            .semantics { heading() }
    )
}

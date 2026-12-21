// The counter's look options follow Curbox (https://github.com/curbox-app/curbox-android),
// GPL-3.0-or-later: size, colors, opacities, checkpoints and a dragged position.
package com.flx_apps.digitaldetox.ui.screens.reels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.reels.ReelCounterOverlayConfig
import com.flx_apps.digitaldetox.reels.ReelsSettings
import kotlin.math.roundToInt

private val SWATCHES = listOf(
    0xFFFFFF, 0x000000, 0x9E9E9E, 0xF44336, 0xFF9800, 0xFFEB3B,
    0x4CAF50, 0x00BCD4, 0x2196F3, 0x9C27B0, 0xE91E63,
)

private fun rgb(color: Int, alpha: Float = 1f) = Color(
    red = (color shr 16) and 0xFF,
    green = (color shr 8) and 0xFF,
    blue = color and 0xFF,
    alpha = (alpha * 255).roundToInt().coerceIn(0, 255)
)

/** The counter as the overlay draws it, for the preview and the position screen. */
@Composable
private fun CounterPreview(config: ReelCounterOverlayConfig, modifier: Modifier = Modifier, text: String = "42") {
    val textAlpha = config.textOpacity.coerceIn(0, 100) / 100f
    val hasBackground = config.bgOpacity > 0
    Box(
        modifier = modifier.then(
            if (hasBackground) Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(rgb(config.bgColor, config.bgOpacity.coerceIn(0, 100) / 100f))
                .padding(horizontal = 24.dp, vertical = 6.dp)
            else Modifier
        )
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontSize = config.textSize.sp,
                fontWeight = FontWeight.Bold,
                color = rgb(config.textColor, textAlpha),
                shadow = if (hasBackground) null else Shadow(
                    color = Color.Black.copy(alpha = 0.63f * textAlpha),
                    offset = Offset(0f, 2f),
                    blurRadius = 8f
                )
            )
        )
    }
}

/**
 * The counter's look, as rows of the counter's settings group: position, size, colors and
 * opacities, checkpoints, and a reset. Sliders save when let go, not on every step.
 */
@Composable
fun CounterLookRows(config: ReelCounterOverlayConfig) {
    var placing by remember { mutableStateOf(false) }

    ListItem(
        headlineContent = { Text(stringResource(R.string.reels_counter_position)) },
        supportingContent = { Text(stringResource(R.string.reels_counter_position_subtitle)) },
        trailingContent = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 72.dp, height = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF2B2B2B))
            ) {
                CounterPreview(config.copy(textSize = 22f))
            }
        },
        modifier = Modifier.clickable { placing = true }
    )

    SliderRow(
        label = { stringResource(R.string.reels_counter_textSize, it) },
        value = config.textSize,
        range = 24f..120f,
        onDone = { ReelsSettings.setCounter(ReelsSettings.counter.value.copy(textSize = it.roundToInt().toFloat())) }
    )
    ColorRow(
        title = stringResource(R.string.reels_counter_textColor),
        selected = config.textColor,
        onPick = { ReelsSettings.setCounter(ReelsSettings.counter.value.copy(textColor = it)) }
    )
    SliderRow(
        label = { stringResource(R.string.reels_counter_textOpacity, it) },
        value = config.textOpacity.toFloat(),
        range = 0f..100f,
        onDone = { ReelsSettings.setCounter(ReelsSettings.counter.value.copy(textOpacity = it.roundToInt())) }
    )
    ColorRow(
        title = stringResource(R.string.reels_counter_bgColor),
        selected = config.bgColor,
        onPick = { ReelsSettings.setCounter(ReelsSettings.counter.value.copy(bgColor = it)) }
    )
    SliderRow(
        label = { stringResource(R.string.reels_counter_bgOpacity, it) },
        value = config.bgOpacity.toFloat(),
        range = 0f..100f,
        onDone = { ReelsSettings.setCounter(ReelsSettings.counter.value.copy(bgOpacity = it.roundToInt())) }
    )
    ListItem(
        headlineContent = { Text(stringResource(R.string.reels_counter_checkpoints)) },
        supportingContent = { Text(stringResource(R.string.reels_counter_checkpoints_subtitle)) },
        trailingContent = {
            Switch(
                checked = config.checkpointsEnabled,
                onCheckedChange = { ReelsSettings.setCounter(ReelsSettings.counter.value.copy(checkpointsEnabled = it)) }
            )
        },
        modifier = Modifier.clickable {
            ReelsSettings.setCounter(ReelsSettings.counter.value.copy(checkpointsEnabled = !config.checkpointsEnabled))
        }
    )
    if (config.checkpointsEnabled) {
        SliderRow(
            label = { stringResource(R.string.reels_counter_interval, it) },
            value = config.checkpointInterval.coerceIn(2, 100).toFloat(),
            range = 2f..100f,
            onDone = { ReelsSettings.setCounter(ReelsSettings.counter.value.copy(checkpointInterval = it.roundToInt())) }
        )
    }
    ListItem(
        headlineContent = {
            Text(stringResource(R.string.reels_counter_reset), color = MaterialTheme.colorScheme.primary)
        },
        modifier = Modifier.clickable { ReelsSettings.setCounter(ReelCounterOverlayConfig()) }
    )

    if (placing) {
        PositionDialog(config = config, onDismiss = { placing = false })
    }
}

@Composable
private fun SliderRow(
    label: @Composable (Int) -> String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onDone: (Float) -> Unit,
) {
    var current by remember(value) { mutableFloatStateOf(value.coerceIn(range)) }
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(label(current.roundToInt()), style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = current,
            onValueChange = { current = it },
            onValueChangeFinished = { onDone(current) },
            valueRange = range
        )
    }
}

@Composable
private fun ColorRow(title: String, selected: Int, onPick: (Int) -> Unit) {
    var custom by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 8.dp)
        ) {
            val inPalette = selected in SWATCHES
            SWATCHES.forEach { c ->
                Swatch(color = rgb(c), selected = c == selected, onClick = { onPick(c) })
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (inPalette) colors.surfaceContainerHighest else rgb(selected))
                    .border(
                        width = if (inPalette) 1.dp else 3.dp,
                        color = if (inPalette) colors.outlineVariant else colors.primary,
                        shape = CircleShape
                    )
                    .clickable { custom = true }
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = stringResource(R.string.reels_counter_customColor),
                    tint = if (inPalette) colors.onSurfaceVariant else contrastOn(selected),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
    if (custom) {
        HexColorDialog(title = title, initial = selected, onPick = onPick, onDismiss = { custom = false })
    }
}

private fun contrastOn(color: Int): Color {
    val r = (color shr 16) and 0xFF
    val g = (color shr 8) and 0xFF
    val b = color and 0xFF
    return if (0.299 * r + 0.587 * g + 0.114 * b > 150) Color.Black else Color.White
}

@Composable
private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) colors.primary else colors.outlineVariant,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    ) {
        if (selected) {
            val argb = ((color.red * 255).roundToInt() shl 16) or
                    ((color.green * 255).roundToInt() shl 8) or (color.blue * 255).roundToInt()
            Icon(Icons.Default.Check, contentDescription = null, tint = contrastOn(argb), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HexColorDialog(title: String, initial: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("%06X".format(initial and 0xFFFFFF)) }
    val parsed = text.takeIf { it.length == 6 }?.toIntOrNull(16)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { new ->
                        text = new.removePrefix("#").uppercase()
                            .filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
                    },
                    prefix = { Text("#") },
                    label = { Text(stringResource(R.string.reels_counter_hexHint)) },
                    singleLine = true,
                    isError = parsed == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(parsed?.let { rgb(it) } ?: Color.Transparent)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                )
            }
        },
        confirmButton = {
            TextButton(enabled = parsed != null, onClick = {
                parsed?.let(onPick)
                onDismiss()
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

/**
 * Curbox's position overlay, as a full-screen dialog: the counter over a dimmed screen, dragged
 * where it should sit; its centre is saved as a share of the screen's width and height.
 */
@Composable
private fun PositionDialog(config: ReelCounterOverlayConfig, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.82f))
        ) {
            val width = constraints.maxWidth.toFloat()
            val height = constraints.maxHeight.toFloat()
            var center by remember { mutableStateOf(Offset(width * config.positionX, height * config.positionY)) }
            var size by remember { mutableStateOf(IntSize.Zero) }

            Text(
                stringResource(R.string.reels_counter_position_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
            )

            CounterPreview(
                config = config,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (center.x - size.width / 2f).roundToInt(),
                            (center.y - size.height / 2f).roundToInt()
                        )
                    }
                    .onSizeChanged { size = it }
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            center = Offset(
                                (center.x + drag.x).coerceIn(size.width / 2f, width - size.width / 2f),
                                (center.y + drag.y).coerceIn(size.height / 2f, height - size.height / 2f)
                            )
                        }
                    }
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(24.dp)
            ) {
                OutlinedButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = Color.White)
                }
                Button(onClick = {
                    ReelsSettings.setCounter(
                        ReelsSettings.counter.value.copy(
                            positionX = (center.x / width).coerceIn(0f, 1f),
                            positionY = (center.y / height).coerceIn(0f, 1f)
                        )
                    )
                    onDismiss()
                }) { Text(stringResource(R.string.action_save)) }
            }
        }
    }
}

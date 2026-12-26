package com.flx_apps.digitaldetox.ui.screens.usage_stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.util.formatDurationMsCompact
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Draws [textLayout] in a rounded tooltip bubble whose bottom edge sits just above [anchorTopY],
 * horizontally centered on [anchorX] but clamped to the canvas bounds.
 */
private fun DrawScope.drawTooltip(
    textLayout: TextLayoutResult, anchorX: Float, anchorTopY: Float, backgroundColor: Color
) {
    val bgPadding = 4.dp.toPx()
    val x = (anchorX - textLayout.size.width / 2f)
        .coerceIn(bgPadding, (size.width - textLayout.size.width - bgPadding).coerceAtLeast(bgPadding))
    val y = anchorTopY - textLayout.size.height - 4.dp.toPx()
    drawRoundRect(
        color = backgroundColor,
        topLeft = Offset(x - bgPadding, y - bgPadding),
        size = Size(
            textLayout.size.width + bgPadding * 2, textLayout.size.height + bgPadding * 2
        ),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    )
    drawText(textLayout, topLeft = Offset(x, y))
}

@Composable
fun AppTrendSparkline(
    dailyUsage: List<Pair<LocalDate, Long>>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    if (dailyUsage.size < 2) return

    val lineColor = MaterialTheme.colorScheme.primary
    val fillColor = lineColor.copy(alpha = 0.15f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val tooltipBgColor = MaterialTheme.colorScheme.inverseSurface
    val tooltipTextColor = MaterialTheme.colorScheme.inverseOnSurface

    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        textAlign = TextAlign.Center,
        color = labelColor
    )
    val tooltipStyle = MaterialTheme.typography.labelSmall.copy(color = tooltipTextColor)

    var selectedIndex by remember { mutableIntStateOf(-1) }

    Canvas(
        modifier = modifier
            .height(70.dp)
            .fillMaxWidth()
            .pointerInput(dailyUsage) {
                detectTapGestures { tapOffset ->
                    val padding = 4.dp.toPx()
                    val stepX = (size.width - padding * 2) / (dailyUsage.size - 1)
                    val index = ((tapOffset.x - padding) / stepX + 0.5f).toInt()
                    selectedIndex = if (index == selectedIndex || index !in dailyUsage.indices) {
                        -1
                    } else {
                        index
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val padding = 4.dp.toPx()
        val labelHeight = 14.dp.toPx()
        val stepX = (w - padding * 2) / (dailyUsage.size - 1)
        val maxMs = dailyUsage.maxOf { it.second }.coerceAtLeast(1)

        val points = dailyUsage.mapIndexed { i, (_, ms) ->
            Offset(
                x = padding + i * stepX,
                y = (h - padding) - (ms.toFloat() / maxMs) * (h - padding * 2 - labelHeight)
            )
        }

        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val controlX = (prev.x + curr.x) / 2f
                cubicTo(controlX, prev.y, controlX, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(path)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }
        drawPath(fillPath, fillColor, style = Fill)
        drawPath(
            path,
            lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        for ((i, pt) in points.withIndex()) {
            val isSelected = i == selectedIndex
            drawCircle(
                color = if (isSelected) tertiaryColor else lineColor,
                radius = if (isSelected) 4.dp.toPx() else 2.5.dp.toPx(),
                center = pt
            )
            val dayLabel =
                dailyUsage[i].first.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
            val textLayout = textMeasurer.measure(dayLabel, style = labelStyle)
            drawText(textLayout, topLeft = Offset(pt.x - textLayout.size.width / 2f, 0f))

            if (isSelected) {
                val tooltipLayout = textMeasurer.measure(
                    formatDurationMsCompact(context, dailyUsage[i].second), style = tooltipStyle
                )
                drawTooltip(tooltipLayout, pt.x, pt.y, tooltipBgColor)
            }
        }
    }
}



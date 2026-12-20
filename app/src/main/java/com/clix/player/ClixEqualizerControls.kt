package com.clix.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun FrequencyResponseGraph(
    values: List<Int>,
    min: Int,
    max: Int,
    onEdit: (Int, Int) -> Unit,
    interactive: Boolean = true,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    onSelect: (Int) -> Unit = {},
    onEditFinished: () -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val disabledColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
    val curveColor = if (enabled) accent else disabledColor
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.38f else 0.22f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enabled) 0.55f else 0.3f)

    val currentOnEdit by rememberUpdatedState(onEdit)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnEditFinished by rememberUpdatedState(onEditFinished)
    val pointerModifier = if (interactive && enabled) Modifier.pointerInput(values.size, min, max, enabled) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (values.isEmpty()) return@awaitEachGesture

            val top = 10.dp.toPx()
            val bottom = size.height - 13.dp.toPx()
            val left = 12.dp.toPx()
            val right = size.width - 12.dp.toPx()
            val spacing = if (values.size <= 1) right - left else (right - left) / (values.size - 1).toFloat()
            // Choose a band from its horizontal position, not a small 2D hit circle.
            // This keeps dots at the very top/bottom reachable and avoids the zero line
            // interfering with hit testing.
            val horizontalHitRadius = maxOf(18.dp.toPx(), spacing * 0.55f)
            val nearest = values.indices.minByOrNull { index ->
                val pointX = if (values.size == 1) (left + right) / 2f
                    else left + (right - left) * index / (values.size - 1).toFloat()
                abs(pointX - down.position.x)
            } ?: -1
            val nearestX = if (nearest < 0) 0f else if (values.size == 1) (left + right) / 2f
                else left + (right - left) * nearest / (values.size - 1).toFloat()
            val lockedBand = nearest.takeIf { it in values.indices && abs(nearestX - down.position.x) <= horizontalHitRadius }

            if (lockedBand == null) {
                var pressed = true
                while (pressed) {
                    val event = awaitPointerEvent()
                    pressed = event.changes.any { it.pressed }
                }
                return@awaitEachGesture
            }

            currentOnSelect(lockedBand)
            fun editAt(y: Float) {
                val ratio = (1f - (y.coerceIn(top, bottom) - top) / (bottom - top).coerceAtLeast(1f)).coerceIn(0f, 1f)
                currentOnEdit(lockedBand, (min + ratio * (max - min)).roundToInt())
            }

            // A tap selects/sets the band's level. Keeping the pointer down continues
            // the same gesture as a drag, so the user can grab and move any dot directly.
            try {
                editAt(down.position.y)
                down.consume()
                var pressed = true
                while (pressed) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    editAt(change.position.y)
                    change.consume()
                    pressed = change.pressed
                }
            } finally {
                currentOnEditFinished()
            }
        }
    } else Modifier

    Canvas(Modifier.fillMaxWidth().height(194.dp).then(pointerModifier)) {
        val top = 10.dp.toPx()
        val bottom = size.height - 13.dp.toPx()
        val left = 12.dp.toPx()
        val right = size.width - 12.dp.toPx()
        for (line in 0..4) {
            val y = top + (bottom - top) * line / 4f
            drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = 1.dp.toPx())
        }
        if (values.isEmpty()) return@Canvas

        val points = values.mapIndexed { index, value ->
            val x = if (values.size == 1) (left + right) / 2f else left + (right - left) * index / (values.size - 1).toFloat()
            val ratio = ((value - min).toFloat() / (max - min).coerceAtLeast(1)).coerceIn(0f, 1f)
            Offset(x, bottom - ratio * (bottom - top))
        }

        // Cubic Catmull-Rom-style interpolation keeps the line smooth while the
        // clamped handles prevent it from overshooting the actual EQ band values.
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (index in 0 until points.lastIndex) {
                val previous = points[(index - 1).coerceAtLeast(0)]
                val current = points[index]
                val next = points[index + 1]
                val after = points[(index + 2).coerceAtMost(points.lastIndex)]
                val firstControl = Offset(
                    current.x + (next.x - previous.x) / 6f,
                    (current.y + (next.y - previous.y) / 6f).coerceIn(minOf(current.y, next.y), maxOf(current.y, next.y))
                )
                val secondControl = Offset(
                    next.x - (after.x - current.x) / 6f,
                    (next.y - (after.y - current.y) / 6f).coerceIn(minOf(current.y, next.y), maxOf(current.y, next.y))
                )
                cubicTo(firstControl.x, firstControl.y, secondControl.x, secondControl.y, next.x, next.y)
            }
        }
        val zeroRatio = ((0 - min).toFloat() / (max - min).coerceAtLeast(1)).coerceIn(0f, 1f)
        val zeroY = bottom - zeroRatio * (bottom - top)
        drawLine(lineColor, Offset(left, zeroY), Offset(right, zeroY), strokeWidth = 1.2.dp.toPx())
        drawPath(path, curveColor, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))
        points.forEachIndexed { index, point ->
            val selected = index == selectedIndex
            drawCircle(curveColor.copy(alpha = if (selected && enabled) 0.22f else 0.12f), radius = if (selected) 12.dp.toPx() else 8.dp.toPx(), center = point)
            drawCircle(curveColor, radius = if (selected) 6.5.dp.toPx() else 5.dp.toPx(), center = point)
            drawCircle(surfaceColor, radius = if (selected) 3.dp.toPx() else 2.2.dp.toPx(), center = point)
        }
    }
}

@Composable
internal fun VerticalBandSlider(
    frequency: Int,
    value: Int,
    min: Int,
    max: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onValueChange: (Int) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "${if (value >= 0) "+" else ""}${"%.1f".format(value / 100f)}",
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
        Box(
            modifier = Modifier.fillMaxWidth().height(210.dp),
            contentAlignment = Alignment.Center
        ) {
            // Reuse the same Material3 Slider used elsewhere in Clix Player, rotated
            // into a vertical orientation instead of drawing a second custom control.
            Slider(
                value = value.toFloat(),
                onValueChange = { onValueChange(it.roundToInt()) },
                onValueChangeFinished = onValueChangeFinished,
                valueRange = min.toFloat()..max.toFloat(),
                enabled = enabled,
                modifier = Modifier.requiredWidth(210.dp).requiredHeight(48.dp).graphicsLayer { rotationZ = -90f }
            )
        }
        Text(
            text = formatBandFrequency(frequency).replace(" Hz", "").replace(" kHz", "k"),
            color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            fontSize = 10.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}


@Composable
internal fun EffectDialCard(
    label: String,
    value: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    levelAdjustable: Boolean = true,
    controlsEnabled: Boolean = true,
    onEnabled: (Boolean) -> Unit,
    onLevel: (Int) -> Unit,
    onLevelFinished: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawArc(
                        color = outline,
                        startAngle = 135f, sweepAngle = 270f, useCenter = false,
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = if (enabled && controlsEnabled) accent else muted,
                        startAngle = 135f,
                        sweepAngle = 270f * (if (levelAdjustable) value / 100f else if (enabled) 1f else 0f),
                        useCenter = false,
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val adjustmentEnabled = controlsEnabled && enabled
                    Text(
                        if (levelAdjustable) "$value%" else if (enabled) "On" else "Off",
                        color = if (adjustmentEnabled) MaterialTheme.colorScheme.onSurface else muted,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (levelAdjustable) "Strength" else "Fixed",
                        color = if (adjustmentEnabled) MaterialTheme.colorScheme.onSurfaceVariant else muted,
                        fontSize = 8.sp
                    )
                }
            }
            Text(
                label,
                color = if (controlsEnabled) MaterialTheme.colorScheme.onSurface else muted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (levelAdjustable) {
                Slider(
                    value = value.toFloat(),
                    onValueChange = { onLevel(it.roundToInt()) },
                    onValueChangeFinished = onLevelFinished,
                    valueRange = 0f..100f,
                    enabled = controlsEnabled && enabled
                )
            } else {
                Text(
                    "Fixed strength on this device",
                    color = if (controlsEnabled) MaterialTheme.colorScheme.onSurfaceVariant else muted,
                    fontSize = 8.sp,
                    maxLines = 2
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onEnabled,
                enabled = controlsEnabled,
                modifier = Modifier.size(width = 42.dp, height = 26.dp)
            )
        }
    }
}

@Composable
internal fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

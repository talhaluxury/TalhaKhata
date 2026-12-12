package com.talhaluxury.talhakhata.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.ui.theme.Spacing

data class Slice(val label: String, val value: Long, val color: Color)

/** One group of bars per label, one bar per series. */
data class BarGroup(val label: String, val values: List<Long>)

@Composable
private fun rememberGrow(key: Any): Float {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(key) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(700))
    }
    return progress.value
}

@Composable
fun Legend(slices: List<Slice>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        slices.forEach { slice ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Surface(Modifier.size(10.dp), shape = CircleShape, color = slice.color) {}
                Text(slice.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(Money.format(slice.value), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/** Shares of one total (for example expenses by category). */
@Composable
fun DonutChart(slices: List<Slice>, centerLabel: String, centerValue: String, modifier: Modifier = Modifier) {
    val grow = rememberGrow(slices)
    val total = slices.sumOf { it.value }
    val track = MaterialTheme.colorScheme.surfaceVariant
    val description = slices.joinToString { "${it.label} ${Money.format(it.value)}" }
    Box(modifier.size(180.dp).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(180.dp)) {
            val stroke = 22.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2, stroke / 2)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (total > 0) {
                var start = -90f
                slices.forEach { slice ->
                    val sweep = 360f * slice.value / total * grow
                    drawArc(slice.color, start, sweep, false, topLeft, arcSize, style = Stroke(stroke))
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerValue, style = MaterialTheme.typography.titleMedium)
            Text(centerLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun BarChart(groups: List<BarGroup>, colors: List<Color>, description: String, modifier: Modifier = Modifier) {
    val grow = rememberGrow(groups)
    val max = groups.maxOfOrNull { group -> group.values.maxOrNull() ?: 0L } ?: 0L
    val baseline = MaterialTheme.colorScheme.outlineVariant
    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            drawLine(baseline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            if (groups.isEmpty() || max <= 0) return@Canvas
            val groupWidth = size.width / groups.size
            val barWidth = (groupWidth * 0.8f / colors.size).coerceAtMost(14.dp.toPx())
            val radius = CornerRadius(barWidth / 3, barWidth / 3)
            groups.forEachIndexed { g, group ->
                val startX = g * groupWidth + (groupWidth - barWidth * group.values.size) / 2
                group.values.forEachIndexed { i, value ->
                    val barHeight = size.height * (value.toFloat() / max) * grow
                    drawRoundRect(
                        color = colors[i],
                        topLeft = Offset(startX + i * barWidth, size.height - barHeight),
                        size = Size(barWidth * 0.85f, barHeight),
                        cornerRadius = radius,
                    )
                }
            }
        }
        // With many groups (a month) only some labels are shown, so they do not collide.
        val step = if (groups.size > 8) 7 else 1
        Row(Modifier.fillMaxWidth()) {
            groups.chunked(step).forEach { chunk ->
                Text(
                    chunk.first().label,
                    Modifier.weight(chunk.size.toFloat()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

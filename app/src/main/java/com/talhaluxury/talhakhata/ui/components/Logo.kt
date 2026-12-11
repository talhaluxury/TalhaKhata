package com.talhaluxury.talhakhata.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.talhaluxury.talhakhata.ui.theme.EmeraldBright

/** Talha Khata mark: an open ledger with rising bars. [progress] (0..1) grows the bars. */
@Composable
fun KhataLogo(modifier: Modifier = Modifier, progress: Float = 1f, bookColor: Color = Color.White) {
    Canvas(modifier) {
        val u = size.minDimension / 100f

        fun page(top: Float, thickness: Float) = Path().apply {
            moveTo(6 * u, top * u)
            quadraticTo(32 * u, (top - 4) * u, 50 * u, (top + 17) * u)
            quadraticTo(68 * u, (top - 4) * u, 94 * u, top * u)
            lineTo(94 * u, (top + thickness) * u)
            quadraticTo(68 * u, (top + thickness - 4) * u, 50 * u, (top + thickness + 17) * u)
            quadraticTo(32 * u, (top + thickness - 4) * u, 6 * u, (top + thickness) * u)
            close()
        }

        drawPath(page(58f, 10f), bookColor)
        drawPath(page(72f, 4f), bookColor.copy(alpha = 0.5f))

        val heights = listOf(20f, 32f, 44f)
        heights.forEachIndexed { index, full ->
            // Each bar starts a little after the previous one.
            val local = ((progress - index * 0.2f) / 0.6f).coerceIn(0f, 1f)
            val height = full * local
            drawRoundRect(
                color = EmeraldBright,
                topLeft = Offset((27 + index * 18) * u, (58 - height) * u),
                size = Size(10 * u, height * u),
                cornerRadius = CornerRadius(2 * u, 2 * u),
            )
        }
    }
}

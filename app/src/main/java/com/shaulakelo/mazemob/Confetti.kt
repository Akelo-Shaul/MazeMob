package com.shaulakelo.mazemob

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin
import kotlin.random.Random

private data class Confetto(
    val xFrac: Float,
    val color: Color,
    val sizePx: Float,
    val fall: Float,   // fall-speed multiplier
    val sway: Float,   // horizontal sway amplitude
    val spin: Float,   // rotation direction/speed
    val phase: Float
)

/**
 * A one-shot confetti burst that rains coloured squares down the screen and
 * fades out — the celebratory payoff on a win.  Purely decorative: it draws but
 * consumes no touch events, so it can safely overlay the game while the win
 * dialog handles interaction.
 */
@Composable
fun ConfettiOverlay(modifier: Modifier = Modifier) {
    val colors = listOf(
        Color(0xFF2196F3), Color(0xFF4CAF50), Color(0xFFFFC107),
        Color(0xFFFF9800), Color(0xFFF44336), Color(0xFF9C27B0)
    )
    val confetti = remember {
        List(56) {
            Confetto(
                xFrac = Random.nextFloat(),
                color = colors[Random.nextInt(colors.size)],
                sizePx = 10f + Random.nextFloat() * 12f,
                fall = 0.6f + Random.nextFloat() * 0.8f,
                sway = 8f + Random.nextFloat() * 20f,
                spin = (if (Random.nextBoolean()) 1f else -1f) * (1f + Random.nextFloat() * 3f),
                phase = Random.nextFloat() * 6.283f
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 1800, easing = LinearEasing))
    }

    Canvas(modifier) {
        val p = progress.value
        confetti.forEach { c ->
            val t = (p * c.fall).coerceIn(0f, 1f)
            val y = -30f + (size.height + 60f) * t
            val x = size.width * c.xFrac + sin(p * 6.283f * (c.sway / 10f) + c.phase) * c.sway
            val alpha = (1f - t).coerceIn(0f, 1f)
            rotate(degrees = c.spin * p * 360f, pivot = Offset(x, y)) {
                drawRect(
                    color = c.color.copy(alpha = alpha),
                    topLeft = Offset(x - c.sizePx / 2f, y - c.sizePx / 2f),
                    size = Size(c.sizePx, c.sizePx * 0.6f)
                )
            }
        }
    }
}

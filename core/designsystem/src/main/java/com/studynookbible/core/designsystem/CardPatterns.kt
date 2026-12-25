package com.studynookbible.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Fine line art behind a card's content. Each screen keeps to one, so the screen reads as a set.
 * [BottomWaves] runs along the card's foot, for a card whose right side is taken.
 */
enum class CardPattern { Waves, BottomWaves, Ribbon, Rosette, Dots }

/**
 * Draws [pattern] behind the content, kept to the right so text on the left stays clear.
 * Put it on the card's inner layout, before its padding. Plain cards keep the default faint [color];
 * a screen's main card may pass a stronger one and [animate] it (a slow drift, one card per screen).
 */
@Composable
fun Modifier.cardPattern(
    pattern: CardPattern,
    color: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
    animate: Boolean = false,
): Modifier {
    val phase = if (animate) {
        val drift by rememberInfiniteTransition(label = "pattern")
            .animateFloat(0f, 1f, infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "phase")
        drift
    } else 0f
    return drawBehind {
        when (pattern) {
            CardPattern.Waves -> drawWaves(color, phase)
            CardPattern.BottomWaves -> drawBottomWaves(color, phase)
            CardPattern.Ribbon -> drawRibbon(color, phase)
            CardPattern.Rosette -> drawRosette(color, phase)
            CardPattern.Dots -> drawDots(color, phase)
        }
    }
}

/** This colour at [x] times its own alpha, so a faint colour stays faint. */
private fun Color.a(x: Float) = copy(alpha = (alpha * x).coerceIn(0f, 1f))

/** A tall card keeps a small motif at its top right rather than a stretched one. */
private fun DrawScope.motifHeight() = minOf(size.height, 190.dp.toPx())

/** Thin lines flowing together like silk, fading out to the left. */
private fun DrawScope.drawWaves(color: Color, phase: Float, lines: Int = 18) {
    val w = size.width
    val h = motifHeight()
    val startX = w * 0.25f
    val brush = Brush.horizontalGradient(0f to color.a(0f), 0.35f to color.a(0.35f), 1f to color.a(0.55f), startX = startX, endX = w)
    val stroke = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round)
    val shift = phase * 2f * PI.toFloat()
    for (i in 0 until lines) {
        val k = i / (lines - 1f)
        val base = h * (0.42f + 0.5f * k)
        val amp = h * (0.16f + 0.10f * k)
        val path = Path()
        for (s in 0..28) {
            val t = s / 28f
            val x = startX + (w - startX) * t
            val y = base - amp * sin(t * PI.toFloat() * 1.4f + shift + k * 0.9f) - h * 0.28f * t * (1f - k * 0.4f)
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, brush, style = stroke)
    }
}

/** Silk lines across the whole width in the bottom part of the card, rising softly to the right. */
private fun DrawScope.drawBottomWaves(color: Color, phase: Float, lines: Int = 16) {
    val w = size.width
    val band = minOf(size.height * 0.5f, 110.dp.toPx())
    val top = size.height - band
    val brush = Brush.horizontalGradient(0f to color.a(0.15f), 0.5f to color.a(0.4f), 1f to color.a(0.6f), startX = 0f, endX = w)
    val stroke = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round)
    val shift = phase * 2f * PI.toFloat()
    for (i in 0 until lines) {
        val k = i / (lines - 1f)
        val path = Path()
        for (s in 0..36) {
            val t = s / 36f
            val y = top + band * (0.3f + 0.75f * k) - band * 0.22f * sin(t * PI.toFloat() * 1.6f + shift + k * 0.8f) - band * 0.25f * t * (1f - k)
            if (s == 0) path.moveTo(0f, y) else path.lineTo(w * t, y)
        }
        drawPath(path, brush, style = stroke)
    }
}

/** A twisted ribbon: a lens of lines pinches to a point, then fans out to the right. */
private fun DrawScope.drawRibbon(color: Color, phase: Float, lines: Int = 40) {
    val w = size.width
    val h = motifHeight()
    val wave = sin(phase * 2f * PI.toFloat())
    val x0 = w * 0.42f
    val xn = w * (0.72f + 0.04f * wave)
    val cy = h * 0.52f
    val left = h * 0.15f
    val right = h * (0.62f + 0.12f * wave)
    val stroke = Stroke(width = 0.6.dp.toPx(), cap = StrokeCap.Round)
    val brush = Brush.horizontalGradient(0f to color.a(0f), 0.3f to color.a(0.2f), 0.55f to color.a(0.6f), 1f to color.a(0.5f), startX = x0, endX = w)
    for (i in 0 until lines) {
        val edge = sin((i / (lines - 1f) * 2f - 1f) * PI.toFloat() / 2f)
        val path = Path()
        for (st in 0..48) {
            val x = x0 + (w - x0) * st / 48
            val y = if (x <= xn) {
                val u = (x - x0) / (xn - x0)
                cy + edge * left * sin(u * PI.toFloat()) * (0.35f + 0.65f * u)
            } else {
                val u = (x - xn) / (w - xn)
                cy - edge * right * sin(u * PI.toFloat() / 2f) - h * 0.06f * u
            }
            if (st == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, brush, style = stroke)
    }
}

/** A spirograph flower whose right side runs off the card's edge. */
private fun DrawScope.drawRosette(color: Color, phase: Float, petals: Int = 22) {
    val h = motifHeight()
    val big = h * 0.72f
    // At least 72 dp in from the edge, so a short card's trailing arrow stays clear of the busy centre.
    val c = Offset(size.width - maxOf(big * 0.55f, 72.dp.toPx()), h * 0.5f)
    val stroke = Stroke(width = 0.6.dp.toPx())
    val turn = phase * 60f
    val step = 360f / petals
    for (i in 0 until petals) {
        rotate(turn + i * step + step / 2f, pivot = c) {
            val len = big * 1.05f
            val wid = len * 0.42f
            drawOval(color.a(0.14f), Offset(c.x, c.y - wid / 2f), Size(len, wid), style = stroke)
        }
        rotate(turn + i * step, pivot = c) {
            val wid = big * 0.3f
            drawOval(color.a(0.34f), Offset(c.x, c.y - wid / 2f), Size(big, wid), style = stroke)
        }
    }
}

/** Rows of dots on a sheet that lies flat on the left and rolls up into a hump on the right. */
private fun DrawScope.drawDots(color: Color, phase: Float, rows: Int = 15) {
    val w = size.width
    val h = motifHeight()
    val x0 = w * 0.28f
    val shift = phase * 2f * PI.toFloat()
    val dp = 1.dp.toPx()
    for (r in 0 until rows) {
        val d = r / (rows - 1f)
        var x = x0
        while (x <= w + dp) {
            val t = (x - x0) / (w - x0)
            val hump = sin(t * 0.95f * PI.toFloat() * 0.62f).let { it * it } + 0.12f * sin(t * PI.toFloat() * 3f + shift + d)
            val y = h * (0.42f + 0.5f * d * (0.55f + 0.45f * t)) - h * 0.42f * hump * (1f - 0.45f * d)
            val radius = (0.35f + 1.7f * t * (0.45f + 0.55f * (1f - d * 0.5f))) * dp
            drawCircle(color.a((0.1f + 0.8f * t) * (1f - 0.45f * d)), radius, Offset(x, y))
            x += (2.6f + 4.2f * t * (0.6f + 0.4f * d)) * dp
        }
    }
}

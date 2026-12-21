package com.example.ui.screens.student

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Bright silky purple-lavender wave backdrop for the Speaking Practice & AI Coach screen.
 */
@Composable
internal fun SpeakingCoachBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF8B3DFF),
                    0.20f to Color(0xFFB56CFF),
                    0.48f to Color(0xFFDAAEFF),
                    0.76f to Color(0xFFBA70FF),
                    1.0f to Color(0xFF7D2BE6)
                )
            )
        )

        // Sweeping luminous silk wave mid-screen
        val ribbon = Path().apply {
            moveTo(0f, h * 0.24f)
            cubicTo(w * 0.30f, h * 0.14f, w * 0.70f, h * 0.34f, w, h * 0.20f)
            lineTo(w, h * 0.56f)
            cubicTo(w * 0.68f, h * 0.68f, w * 0.32f, h * 0.48f, 0f, h * 0.60f)
            close()
        }
        drawPath(
            ribbon,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color(0xFFF3E2FF).copy(alpha = 0.18f),
                    Color(0xFFFFB8F2).copy(alpha = 0.22f)
                )
            )
        )

        // Soft glowing bottom right pink-violet flare
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFF7BE5).copy(alpha = 0.42f), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.90f),
                radius = w * 0.48f
            ),
            radius = w * 0.48f,
            center = Offset(w * 0.88f, h * 0.90f)
        )

        drawPhoneticsStar(Offset(w * 0.63f, h * 0.46f), 6.dp.toPx(), Color.White.copy(alpha = 0.80f))
        drawPhoneticsStar(Offset(w * 0.78f, h * 0.22f), 5.dp.toPx(), Color(0xFFE0F2FE).copy(alpha = 0.85f))
    }
}

private fun DrawScope.drawPhoneticsStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.34f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner * 0.45f, center.y - inner * 0.45f, center.x + radius, center.y)
        quadraticTo(center.x + inner * 0.45f, center.y + inner * 0.45f, center.x, center.y + radius)
        quadraticTo(center.x - inner * 0.45f, center.y + inner * 0.45f, center.x - radius, center.y)
        quadraticTo(center.x - inner * 0.45f, center.y - inner * 0.45f, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = color)
}

/**
 * Glossy 3D retro studio microphone with glowing cyan/lavender soundwaves.
 */
@Composable
internal fun StudioMic3DIllustration(
    modifier: Modifier = Modifier,
    withSoundArcs: Boolean = true
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.54f

        // Ambient glow behind mic
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF7DD3FC).copy(alpha = 0.42f), Color.Transparent),
                center = Offset(cx, h * 0.38f),
                radius = w * 0.42f
            ),
            radius = w * 0.42f,
            center = Offset(cx, h * 0.38f)
        )

        if (withSoundArcs) {
            listOf(0.28f, 0.38f).forEachIndexed { idx, frac ->
                val pad = w * frac
                drawArc(
                    color = Color(0xFF7DD3FC).copy(alpha = if (idx == 0) 0.78f else 0.46f),
                    startAngle = 148f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = Offset(cx - pad, h * 0.14f),
                    size = Size(pad * 2f, h * 0.44f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color(0xFFE879F9).copy(alpha = if (idx == 0) 0.70f else 0.42f),
                    startAngle = -32f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = Offset(cx - pad, h * 0.14f),
                    size = Size(pad * 2f, h * 0.44f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Base disc
        drawOval(
            brush = Brush.verticalGradient(listOf(Color(0xFF93C5FD), Color(0xFF4338CA))),
            topLeft = Offset(cx - w * 0.22f, h * 0.80f),
            size = Size(w * 0.44f, h * 0.12f)
        )
        // Stem
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFF60A5FA), Color(0xFFC4B5FD), Color(0xFF4F46E5))),
            topLeft = Offset(cx - w * 0.045f, h * 0.66f),
            size = Size(w * 0.09f, h * 0.16f)
        )
        // U-mount yoke
        drawArc(
            brush = Brush.horizontalGradient(listOf(Color(0xFF7DD3FC), Color(0xFFC084FC), Color(0xFF6366F1))),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.23f, h * 0.30f),
            size = Size(w * 0.46f, h * 0.38f),
            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
        )
        // Capsule body
        val capLeft = cx - w * 0.16f
        val capTop = h * 0.12f
        val capW = w * 0.32f
        val capH = h * 0.47f
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFFE0F2FE), Color(0xFF60A5FA), Color(0xFF7C3AED), Color(0xFF3730A3)),
                start = Offset(capLeft, capTop),
                end = Offset(capLeft + capW, capTop + capH)
            ),
            topLeft = Offset(capLeft, capTop),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(capW * 0.5f, capW * 0.5f)
        )
        // Grille bars
        listOf(0.22f, 0.28f, 0.34f, 0.40f).forEach { yf ->
            drawLine(
                color = Color(0xFF1E1B4B).copy(alpha = 0.52f),
                start = Offset(capLeft + 3.dp.toPx(), h * yf),
                end = Offset(capLeft + capW - 3.dp.toPx(), h * yf),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        // Subtle specular dot
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = 2.5.dp.toPx(),
            center = Offset(capLeft + capW * 0.28f, capTop + capH * 0.18f)
        )
    }
}

/**
 * Glossy 3D blue-and-pink headphones illustration for practice drill cards.
 */
@Composable
internal fun Headphones3DIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Headband outer arc
        drawArc(
            brush = Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFE879F9))),
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(w * 0.14f, h * 0.12f),
            size = Size(w * 0.72f, h * 0.70f),
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
        )
        // Headband glossy highlight
        drawArc(
            color = Color.White.copy(alpha = 0.55f),
            startAngle = 212f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = Offset(w * 0.18f, h * 0.15f),
            size = Size(w * 0.64f, h * 0.62f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Left ear cup
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF38BDF8), Color(0xFF2563EB))),
            topLeft = Offset(w * 0.08f, h * 0.44f),
            size = Size(w * 0.24f, h * 0.42f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFF472B6), Color(0xFFC026D3))),
            topLeft = Offset(w * 0.26f, h * 0.47f),
            size = Size(w * 0.10f, h * 0.36f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        )

        // Right ear cup
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF818CF8), Color(0xFF4F46E5))),
            topLeft = Offset(w * 0.68f, h * 0.44f),
            size = Size(w * 0.24f, h * 0.42f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFF472B6), Color(0xFF9333EA))),
            topLeft = Offset(w * 0.64f, h * 0.47f),
            size = Size(w * 0.10f, h * 0.36f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        )
    }
}

/**
 * Compact vertical waveform bars shown beside drill illustrations.
 */
@Composable
internal fun DrillWaveformMiniBars(
    colorTop: Color,
    colorBottom: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val ratios = listOf(0.35f, 0.72f, 1.0f, 0.62f, 0.85f, 0.42f)
        val count = ratios.size
        val barW = w / (count * 1.8f)
        val step = w / count
        ratios.forEachIndexed { idx, r ->
            val bh = h * r
            val x = idx * step + (step - barW) / 2f
            val y = (h - bh) / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(colorTop, colorBottom)),
                topLeft = Offset(x, y),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

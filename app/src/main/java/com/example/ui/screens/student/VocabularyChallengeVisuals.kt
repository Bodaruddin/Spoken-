package com.example.ui.screens.student

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.example.data.model.VocabularyActivityType

/**
 * Bright silky purple-orchid-lavender wave backdrop for the Vocabulary Challenge hub.
 */
@Composable
internal fun VocabularyChallengeBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF6B22E2),
                    0.16f to Color(0xFF9143F7),
                    0.42f to Color(0xFFC185FF),
                    0.76f to Color(0xFFD5A9FF),
                    1.0f to Color(0xFF9D4BF5)
                )
            )
        )

        // Upper deep royal violet curve behind header
        val topWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.13f)
            cubicTo(w * 0.68f, h * 0.08f, w * 0.34f, h * 0.18f, 0f, h * 0.12f)
            close()
        }
        drawPath(
            path = topWave,
            brush = Brush.horizontalGradient(
                listOf(Color(0xFF5316C4).copy(alpha = 0.72f), Color(0xFF8C3BF0).copy(alpha = 0.45f))
            )
        )

        // Translucent silk ribbon across mid-screen
        val midWave = Path().apply {
            moveTo(0f, h * 0.30f)
            cubicTo(w * 0.30f, h * 0.20f, w * 0.68f, h * 0.38f, w, h * 0.24f)
            lineTo(w, h * 0.56f)
            cubicTo(w * 0.66f, h * 0.66f, w * 0.32f, h * 0.48f, 0f, h * 0.60f)
            close()
        }
        drawPath(
            path = midWave,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color(0xFFF3E2FF).copy(alpha = 0.18f),
                    Color(0xFFE0B8FF).copy(alpha = 0.26f)
                )
            )
        )
    }
}

/**
 * Bottom curving purple wave accent with stacked books, graduation cap, and golden sparkles.
 */
@Composable
internal fun VocabularyFooterAccent(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.height(82.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val upperRibbon = Path().apply {
                moveTo(0f, h * 0.56f)
                cubicTo(w * 0.30f, h * 0.20f, w * 0.70f, h * 0.68f, w, h * 0.26f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = upperRibbon,
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF9F4BF9).copy(alpha = 0.55f), Color(0xFFD680FF).copy(alpha = 0.48f))
                )
            )

            val deepWave = Path().apply {
                moveTo(0f, h * 0.66f)
                cubicTo(w * 0.34f, h * 0.38f, w * 0.68f, h * 0.62f, w, h * 0.40f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = deepWave,
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF6B21E8), Color(0xFF3E0F99)),
                    startY = h * 0.38f,
                    endY = h
                )
            )

            // Golden sparkle stars on bottom-right
            drawVocabSparkleStar(Offset(w * 0.85f, h * 0.62f), 5.5.dp.toPx(), Color(0xFFFFD84D))
            drawVocabSparkleStar(Offset(w * 0.91f, h * 0.44f), 9.dp.toPx(), Color(0xFFFFE57F))
        }

        VocabBooksCapMini(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, bottom = 0.dp)
                .size(width = 76.dp, height = 74.dp)
        )
    }
}

private fun DrawScope.drawVocabSparkleStar(center: Offset, radius: Float, color: Color) {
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

@Composable
private fun VocabBooksCapMini(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Blue bottom book
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFF2563EB), Color(0xFF1D4ED8))),
            topLeft = Offset(w * 0.06f, h * 0.74f),
            size = Size(w * 0.86f, h * 0.22f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        )
        drawRoundRect(Color(0xFFF8FAFC), Offset(w * 0.14f, h * 0.79f), Size(w * 0.72f, h * 0.12f), CornerRadius(3.dp.toPx(), 3.dp.toPx()))

        // Orange-amber middle book
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFFFF9800), Color(0xFFE65100))),
            topLeft = Offset(w * 0.10f, h * 0.54f),
            size = Size(w * 0.80f, h * 0.20f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        )
        drawRoundRect(Color(0xFFFFF8E1), Offset(w * 0.18f, h * 0.59f), Size(w * 0.66f, h * 0.10f), CornerRadius(3.dp.toPx(), 3.dp.toPx()))

        // Graduation cap
        val capBase = Path().apply {
            moveTo(w * 0.28f, h * 0.34f)
            lineTo(w * 0.72f, h * 0.34f)
            lineTo(w * 0.70f, h * 0.54f)
            quadraticTo(w * 0.50f, h * 0.62f, w * 0.30f, h * 0.54f)
            close()
        }
        drawPath(capBase, brush = Brush.verticalGradient(listOf(Color(0xFF4C1D95), Color(0xFF2E1065))))

        val board = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.96f, h * 0.28f)
            lineTo(w * 0.50f, h * 0.44f)
            lineTo(w * 0.04f, h * 0.28f)
            close()
        }
        drawPath(
            board,
            brush = Brush.linearGradient(listOf(Color(0xFF6D28D9), Color(0xFF4C1D95), Color(0xFF1E1B4B)))
        )
        drawPath(board, Color(0xFFC4B5FD).copy(alpha = 0.65f), style = Stroke(1.2.dp.toPx(), join = StrokeJoin.Round))

        val tasselLine = Path().apply {
            moveTo(w * 0.50f, h * 0.26f)
            lineTo(w * 0.14f, h * 0.36f)
            lineTo(w * 0.14f, h * 0.56f)
        }
        drawPath(tasselLine, Color(0xFFFFCA28), style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Color(0xFFFFD54F), radius = 3.dp.toPx(), center = Offset(w * 0.50f, h * 0.26f))
    }
}

/**
 * Glossy tilted 3D Open Book used in the hero banner and Meaning Matching mode card.
 */
@Composable
internal fun VocabOpenBook3D(
    modifier: Modifier = Modifier,
    withSparkles: Boolean = false,
    ribbonColor: Color = Color(0xFFFFB703)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        if (withSparkles) {
            drawLine(Color(0xFFFFB300), Offset(w * 0.08f, h * 0.24f), Offset(w * 0.16f, h * 0.32f), 3.dp.toPx(), StrokeCap.Round)
            drawLine(Color(0xFFFFCA28), Offset(w * 0.18f, h * 0.10f), Offset(w * 0.22f, h * 0.23f), 3.dp.toPx(), StrokeCap.Round)
            drawLine(Color(0xFFFFE066), Offset(w * 0.30f, h * 0.12f), Offset(w * 0.30f, h * 0.22f), 2.5.dp.toPx(), StrokeCap.Round)
        }

        rotate(-14f, pivot = Offset(w * 0.50f, h * 0.56f)) {
            // Cover shadow
            drawRoundRect(
                color = Color(0xFF3E1099).copy(alpha = 0.24f),
                topLeft = Offset(w * 0.09f, h * 0.33f),
                size = Size(w * 0.82f, h * 0.56f),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )
            // Royal purple cover
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF8C3CFF), Color(0xFF4F14C8))),
                topLeft = Offset(w * 0.08f, h * 0.28f),
                size = Size(w * 0.84f, h * 0.56f),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )
            // Left white curved page
            val leftPage = Path().apply {
                moveTo(w * 0.49f, h * 0.31f)
                cubicTo(w * 0.38f, h * 0.21f, w * 0.23f, h * 0.20f, w * 0.14f, h * 0.25f)
                lineTo(w * 0.14f, h * 0.72f)
                cubicTo(w * 0.23f, h * 0.67f, w * 0.38f, h * 0.68f, w * 0.49f, h * 0.77f)
                close()
            }
            drawPath(leftPage, brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFEBE0FF))))
            // Right white curved page
            val rightPage = Path().apply {
                moveTo(w * 0.51f, h * 0.31f)
                cubicTo(w * 0.62f, h * 0.21f, w * 0.77f, h * 0.20f, w * 0.86f, h * 0.25f)
                lineTo(w * 0.86f, h * 0.72f)
                cubicTo(w * 0.77f, h * 0.67f, w * 0.62f, h * 0.68f, w * 0.51f, h * 0.77f)
                close()
            }
            drawPath(rightPage, brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFEBE0FF))))

            // Spine line
            drawLine(Color(0xFF6A29E8), Offset(w * 0.50f, h * 0.32f), Offset(w * 0.50f, h * 0.78f), 2.dp.toPx())

            // Text lines on pages
            listOf(0.39f, 0.49f, 0.59f).forEach { yf ->
                drawLine(Color(0xFFBBA0F5), Offset(w * 0.21f, h * yf), Offset(w * 0.41f, h * (yf + 0.02f)), 2.2.dp.toPx(), StrokeCap.Round)
                drawLine(Color(0xFFBBA0F5), Offset(w * 0.59f, h * (yf + 0.02f)), Offset(w * 0.79f, h * yf), 2.2.dp.toPx(), StrokeCap.Round)
            }

            // Bookmark ribbon tail
            val ribbon = Path().apply {
                moveTo(w * 0.49f, h * 0.74f)
                lineTo(w * 0.57f, h * 0.74f)
                lineTo(w * 0.57f, h * 0.94f)
                lineTo(w * 0.53f, h * 0.89f)
                lineTo(w * 0.49f, h * 0.94f)
                close()
            }
            drawPath(ribbon, color = ribbonColor)
        }
    }
}

/**
 * Glossy 3D mode icon for each Vocabulary Challenge activity type.
 */
@Composable
internal fun VocabularyMode3DIcon(
    type: VocabularyActivityType,
    modifier: Modifier = Modifier
) {
    when (type) {
        VocabularyActivityType.PICTURE_MATCHING -> PictureFrame3DIcon(modifier)
        VocabularyActivityType.MEANING_MATCHING -> VocabOpenBook3D(modifier = modifier, withSparkles = false, ribbonColor = Color(0xFFFF4D6D))
        VocabularyActivityType.SYNONYMS -> SwapArrows3DIcon(modifier)
        VocabularyActivityType.OPPOSITE_WORDS -> OppositeArrows3DIcon(modifier)
        VocabularyActivityType.ANTONYMS -> AntonymsBadge3DIcon(modifier)
        VocabularyActivityType.WORD_SCRAMBLE -> WordScrambleCubes3DIcon(modifier)
    }
}

@Composable
private fun PictureFrame3DIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        rotate(-8f, pivot = Offset(w * 0.5f, h * 0.5f)) {
            // Soft shadow
            drawRoundRect(
                color = Color(0xFF4C1D95).copy(alpha = 0.25f),
                topLeft = Offset(w * 0.12f, h * 0.16f),
                size = Size(w * 0.78f, h * 0.72f),
                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
            )
            // Glossy purple outer frame
            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color(0xFFE879F9), Color(0xFF9333EA), Color(0xFF5B21B6))),
                topLeft = Offset(w * 0.08f, h * 0.12f),
                size = Size(w * 0.80f, h * 0.72f),
                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
            )
            // Inner white mat
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.18f, h * 0.22f),
                size = Size(w * 0.60f, h * 0.52f),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )
            // Sky background
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF38BDF8), Color(0xFFBAE6FD))),
                topLeft = Offset(w * 0.22f, h * 0.26f),
                size = Size(w * 0.52f, h * 0.44f),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            // Sun
            drawCircle(Color(0xFFFFD54F), radius = w * 0.075f, center = Offset(w * 0.34f, h * 0.37f))
            // Cloud
            drawCircle(Color.White.copy(alpha = 0.92f), radius = w * 0.055f, center = Offset(w * 0.58f, h * 0.38f))
            drawCircle(Color.White.copy(alpha = 0.92f), radius = w * 0.045f, center = Offset(w * 0.64f, h * 0.40f))
            // Hills
            val hillLeft = Path().apply {
                moveTo(w * 0.22f, h * 0.70f)
                lineTo(w * 0.42f, h * 0.46f)
                lineTo(w * 0.62f, h * 0.70f)
                close()
            }
            val hillRight = Path().apply {
                moveTo(w * 0.44f, h * 0.70f)
                lineTo(w * 0.60f, h * 0.50f)
                lineTo(w * 0.74f, h * 0.70f)
                close()
            }
            drawPath(hillLeft, brush = Brush.verticalGradient(listOf(Color(0xFF4ADE80), Color(0xFF15803D))))
            drawPath(hillRight, brush = Brush.verticalGradient(listOf(Color(0xFF60A5FA), Color(0xFF1D4ED8))))
        }
    }
}

@Composable
private fun SwapArrows3DIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Top orange-gold curved arrow pointing right
        drawArc(
            brush = Brush.horizontalGradient(listOf(Color(0xFFFFCA28), Color(0xFFFF7043))),
            startAngle = 205f,
            sweepAngle = 128f,
            useCenter = false,
            topLeft = Offset(w * 0.14f, h * 0.18f),
            size = Size(w * 0.70f, h * 0.62f),
            style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
        )
        val topHead = Path().apply {
            moveTo(w * 0.66f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.36f)
            lineTo(w * 0.59f, h * 0.40f)
            close()
        }
        drawPath(topHead, brush = Brush.linearGradient(listOf(Color(0xFFFFD54F), Color(0xFFFF6D00))))

        // Bottom sky-blue curved arrow pointing left
        drawArc(
            brush = Brush.horizontalGradient(listOf(Color(0xFF2563EB), Color(0xFF38BDF8))),
            startAngle = 25f,
            sweepAngle = 128f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, h * 0.22f),
            size = Size(w * 0.70f, h * 0.62f),
            style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
        )
        val botHead = Path().apply {
            moveTo(w * 0.34f, h * 0.84f)
            lineTo(w * 0.14f, h * 0.64f)
            lineTo(w * 0.41f, h * 0.60f)
            close()
        }
        drawPath(botHead, brush = Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8))))
    }
}

@Composable
private fun OppositeArrows3DIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Top amber arrow pointing right
        val topArrow = Path().apply {
            moveTo(w * 0.14f, h * 0.28f)
            lineTo(w * 0.62f, h * 0.28f)
            lineTo(w * 0.62f, h * 0.16f)
            lineTo(w * 0.88f, h * 0.35f)
            lineTo(w * 0.62f, h * 0.52f)
            lineTo(w * 0.62f, h * 0.42f)
            lineTo(w * 0.14f, h * 0.42f)
            close()
        }
        drawPath(topArrow, brush = Brush.horizontalGradient(listOf(Color(0xFFFFCA28), Color(0xFFEA580C))))

        // Bottom violet arrow pointing left
        val botArrow = Path().apply {
            moveTo(w * 0.86f, h * 0.58f)
            lineTo(w * 0.38f, h * 0.58f)
            lineTo(w * 0.38f, h * 0.48f)
            lineTo(w * 0.12f, h * 0.65f)
            lineTo(w * 0.38f, h * 0.84f)
            lineTo(w * 0.38f, h * 0.72f)
            lineTo(w * 0.86f, h * 0.72f)
            close()
        }
        drawPath(botArrow, brush = Brush.horizontalGradient(listOf(Color(0xFFA855F7), Color(0xFF5B21B6))))
    }
}

@Composable
private fun AntonymsBadge3DIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Back rose pill
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFFFB7185), Color(0xFFE11D48))),
            topLeft = Offset(w * 0.10f, h * 0.16f),
            size = Size(w * 0.48f, h * 0.48f),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
        )
        // Front emerald-teal contrast pill
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFF34D399), Color(0xFF059669))),
            topLeft = Offset(w * 0.42f, h * 0.36f),
            size = Size(w * 0.48f, h * 0.48f),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
        )
        // Not-equal slash on rose tile
        drawLine(Color.White, Offset(w * 0.24f, h * 0.32f), Offset(w * 0.44f, h * 0.48f), 3.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White, Offset(w * 0.44f, h * 0.32f), Offset(w * 0.24f, h * 0.48f), 3.dp.toPx(), StrokeCap.Round)
        // Check mark on green tile
        val chk = Path().apply {
            moveTo(w * 0.55f, h * 0.60f)
            lineTo(w * 0.63f, h * 0.68f)
            lineTo(w * 0.78f, h * 0.52f)
        }
        drawPath(chk, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun WordScrambleCubes3DIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = w * 0.25f
            isFakeBoldText = true
            isAntiAlias = true
        }
        // Cube A (top-left tilted)
        rotate(-12f, pivot = Offset(w * 0.30f, h * 0.34f)) {
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFFFA726), Color(0xFFEA580C))),
                topLeft = Offset(w * 0.10f, h * 0.14f),
                size = Size(w * 0.38f, h * 0.38f),
                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
            )
            drawContext.canvas.nativeCanvas.drawText("A", w * 0.29f, h * 0.41f, paint)
        }
        // Cube B (top-right tilted)
        rotate(10f, pivot = Offset(w * 0.70f, h * 0.36f)) {
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFF472B6), Color(0xFFDB2777))),
                topLeft = Offset(w * 0.52f, h * 0.16f),
                size = Size(w * 0.38f, h * 0.38f),
                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
            )
            drawContext.canvas.nativeCanvas.drawText("B", w * 0.71f, h * 0.43f, paint)
        }
        // Cube C (bottom-center)
        rotate(-4f, pivot = Offset(w * 0.50f, h * 0.69f)) {
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF60A5FA), Color(0xFF2563EB))),
                topLeft = Offset(w * 0.31f, h * 0.50f),
                size = Size(w * 0.38f, h * 0.38f),
                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
            )
            drawContext.canvas.nativeCanvas.drawText("C", w * 0.50f, h * 0.77f, paint)
        }
    }
}

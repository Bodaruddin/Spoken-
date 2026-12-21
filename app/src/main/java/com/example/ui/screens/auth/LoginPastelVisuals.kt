package com.example.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object LoginPastelColors {
    val InkDark = Color(0xFF280B6B)
    val InkTitle = Color(0xFF2E0B73)
    val InkMuted = Color(0xFF473377)
    val InkPlaceholder = Color(0xFF6A5894)
    val AccentPurple = Color(0xFF6D28D9)
    val AccentViolet = Color(0xFF8B3BFF)
    val AccentPink = Color(0xFFE06BFF)
    val GoldStar = Color(0xFFFFCF33)
    val GoldStarDeep = Color(0xFFF59E0B)

    val CardBorder = Color.White
    val CardShadow = Color(0xFF6D28D9).copy(alpha = 0.16f)
    val CardBgBrush = Brush.verticalGradient(
        listOf(
            Color(0xFFFFFFFF).copy(alpha = 0.96f),
            Color(0xFFFAF4FF).copy(alpha = 0.94f),
            Color(0xFFF3E8FF).copy(alpha = 0.95f)
        )
    )

    val FieldBg = Color(0xFFEEE6FF)
    val FieldBorder = Color(0xFFCBB2FF)
    val FieldBorderFocused = Color(0xFF7C3AED)

    val ActiveTabBrush = Brush.verticalGradient(
        listOf(Color(0xFF9F4BFF), Color(0xFF7A28F2), Color(0xFF5D16D4))
    )

    val PrimaryCtaBrush = Brush.horizontalGradient(
        listOf(Color(0xFF8B3BFF), Color(0xFF6344F5), Color(0xFF21B0FF))
    )

    val IconBadgeBrush = Brush.radialGradient(
        listOf(Color(0xFFB46CFF), Color(0xFF7E2CF2), Color(0xFF5B16D1))
    )

    val ErrorBg = Color(0xFFFFECEF)
    val ErrorBorder = Color(0xFFEF4444)
    val ErrorInk = Color(0xFF991B1B)
}

@Composable
fun LoginPastelBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Base silky bright pastel lavender-pink vertical canvas
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFF7E5FF),
                    0.18f to Color(0xFFFBF3FF),
                    0.42f to Color(0xFFFFF8FF),
                    0.72f to Color(0xFFF7EBFF),
                    0.90f to Color(0xFFF1D7FF),
                    1.00f to Color(0xFFE7BAFF)
                )
            )
        )

        // Top-right flowing lilac-orchid diagonal ribbons
        val topRibbon1 = Path().apply {
            moveTo(w * 0.48f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.25f)
            cubicTo(w * 0.80f, h * 0.20f, w * 0.62f, h * 0.12f, w * 0.48f, 0f)
            close()
        }
        drawPath(
            path = topRibbon1,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFDDA8FF).copy(alpha = 0.55f), Color(0xFFCAA0FF).copy(alpha = 0.28f)),
                start = Offset(w, 0f),
                end = Offset(w * 0.45f, h * 0.26f)
            )
        )

        val topRibbon2 = Path().apply {
            moveTo(w * 0.68f, h * 0.23f)
            cubicTo(w * 0.80f, h * 0.16f, w * 0.90f, h * 0.12f, w, h * 0.11f)
            lineTo(w, h * 0.18f)
            cubicTo(w * 0.88f, h * 0.20f, w * 0.78f, h * 0.24f, w * 0.68f, h * 0.23f)
            close()
        }
        drawPath(
            path = topRibbon2,
            color = Color(0xFFC084FC).copy(alpha = 0.24f)
        )

        // Top-left soft sweeping pastel pink-violet ribbon
        val leftRibbon = Path().apply {
            moveTo(0f, h * 0.04f)
            cubicTo(w * 0.18f, h * 0.01f, w * 0.28f, h * 0.06f, w * 0.35f, h * 0.09f)
            cubicTo(w * 0.22f, h * 0.12f, w * 0.10f, h * 0.17f, 0f, h * 0.24f)
            close()
        }
        drawPath(
            path = leftRibbon,
            brush = Brush.linearGradient(
                listOf(Color(0xFFF3B8FF).copy(alpha = 0.42f), Color(0xFFDFC4FF).copy(alpha = 0.14f))
            )
        )

        // Mid-left soft swoosh just above segmented tabs
        val midLeftWave = Path().apply {
            moveTo(0f, h * 0.22f)
            cubicTo(w * 0.14f, h * 0.17f, w * 0.26f, h * 0.21f, w * 0.34f, h * 0.25f)
            lineTo(0f, h * 0.29f)
            close()
        }
        drawPath(
            path = midLeftWave,
            brush = Brush.horizontalGradient(
                listOf(Color(0xFFD8A4FF).copy(alpha = 0.45f), Color.Transparent)
            )
        )

        // Center radiant white-orchid glow behind the owl mascot
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    Color(0xFFFCEBFF).copy(alpha = 0.55f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.15f),
                radius = w * 0.52f
            ),
            radius = w * 0.52f,
            center = Offset(w * 0.5f, h * 0.15f)
        )

        // Lower ambient pink-lavender wave softly backing the bottom card
        val lowerWash = Path().apply {
            moveTo(0f, h * 0.80f)
            cubicTo(w * 0.30f, h * 0.88f, w * 0.72f, h * 0.79f, w, h * 0.86f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = lowerWash,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFE9B3FF).copy(alpha = 0.32f), Color(0xFFD88CFF).copy(alpha = 0.45f))
            )
        )
    }
}

@Composable
fun LoginFrostedCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = LoginPastelColors.CardShadow,
                spotColor = LoginPastelColors.CardShadow
            )
            .clip(shape)
            .background(LoginPastelColors.CardBgBrush)
            .border(1.8.dp, LoginPastelColors.CardBorder, shape)
            .border(0.8.dp, Color(0xFFDCC7FF).copy(alpha = 0.65f), shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun LoginHeroMascotSection(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mascot showcase with concentric rings, "Hello!" bubble, floating book, and glossy star
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
            contentAlignment = Alignment.Center
        ) {
            // Outer concentric lavender-white glowing halo rings
            Box(
                modifier = Modifier
                    .size(148.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                Color.White.copy(alpha = 0.68f),
                                Color(0xFFEBD3FF).copy(alpha = 0.30f),
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(126.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = CircleShape,
                            ambientColor = Color(0xFF8B3BFF).copy(alpha = 0.28f),
                            spotColor = Color(0xFF8B3BFF).copy(alpha = 0.28f)
                        )
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(3.5.dp, Color.White, CircleShape)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.owl_brand_mascot_1797765877696),
                        contentDescription = "Speakly Mascot",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            // Speech bubble "Hello!" on the upper-left
            SpeechBubbleHello(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = (-92).dp, y = 14.dp)
                    .rotate(-9f)
            )

            // Cute open book illustration on the lower-left
            FloatingOpenBookIcon(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(x = (-104).dp, y = (-12).dp)
                    .rotate(-12f)
            )

            // Tiny golden star bottom-left
            GlossyStarShape(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(x = (-142).dp, y = (-26).dp)
                    .size(13.dp)
                    .rotate(-15f)
            )

            // Large glossy 3D golden star on the right
            GlossyStarShape(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = 96.dp, y = (-12).dp)
                    .size(34.dp)
                    .rotate(14f)
            )

            // Tiny sparkle dots on the upper-right
            SparkleFourPoint(
                color = Color(0xFFFFE57F),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = 114.dp, y = 16.dp)
                    .size(10.dp)
            )
            SparkleFourPoint(
                color = Color(0xFFD8B4FE),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(x = 90.dp, y = (-18).dp)
                    .size(9.dp)
            )
        }

        // Brand title "Speakly" with floating golden 4-point sparkle
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "Speakly",
                fontFamily = DisplayFontFamily,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = LoginPastelColors.InkTitle,
                letterSpacing = (-0.8).sp
            )
            SparkleFourPoint(
                color = LoginPastelColors.GoldStar,
                strokeColor = LoginPastelColors.GoldStarDeep,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 24.dp, y = (-4).dp)
                    .size(22.dp)
                    .rotate(10f)
            )
        }

        Spacer(Modifier.height(2.dp))

        // Tagline row flanked by thin purple lines
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color(0xFF7C3AED).copy(alpha = 0.7f))
                        )
                    )
            )
            Text(
                text = "  Speak • Learn • Grow  ",
                fontFamily = DisplayFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = LoginPastelColors.InkTitle
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF7C3AED).copy(alpha = 0.7f), Color.Transparent)
                        )
                    )
            )
        }
    }
}

@Composable
private fun SpeechBubbleHello(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFFF3E8FF),
            border = BorderStroke(1.8.dp, Color.White),
            shadowElevation = 6.dp
        ) {
            Box(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White, Color(0xFFE9D5FF))
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Hello!",
                    fontFamily = DisplayFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = LoginPastelColors.InkTitle
                )
            }
        }
        // Little bubble pointer tail pointing right toward owl
        Canvas(
            modifier = Modifier
                .offset(x = (-10).dp, y = (-2).dp)
                .size(width = 14.dp, height = 9.dp)
        ) {
            val tail = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width * 0.85f, size.height)
                close()
            }
            drawPath(tail, color = Color(0xFFE9D5FF))
            drawLine(
                color = Color.White,
                start = Offset(0f, 0f),
                end = Offset(size.width * 0.85f, size.height),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun FloatingOpenBookIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 48.dp, height = 38.dp)) {
        val w = size.width
        val h = size.height

        // Book cover shadow
        val cover = Path().apply {
            moveTo(w * 0.04f, h * 0.42f)
            lineTo(w * 0.48f, h * 0.24f)
            lineTo(w * 0.96f, h * 0.50f)
            lineTo(w * 0.52f, h * 0.90f)
            close()
        }
        drawPath(cover, color = Color(0xFF4338CA))

        // Left page
        val leftPage = Path().apply {
            moveTo(w * 0.08f, h * 0.36f)
            quadraticTo(w * 0.28f, h * 0.22f, w * 0.48f, h * 0.26f)
            lineTo(w * 0.52f, h * 0.82f)
            quadraticTo(w * 0.30f, h * 0.72f, w * 0.14f, h * 0.58f)
            close()
        }
        drawPath(leftPage, color = Color(0xFFFDFBFF))

        // Right page
        val rightPage = Path().apply {
            moveTo(w * 0.48f, h * 0.26f)
            quadraticTo(w * 0.70f, h * 0.26f, w * 0.90f, h * 0.44f)
            lineTo(w * 0.54f, h * 0.82f)
            close()
        }
        drawPath(rightPage, color = Color(0xFFEDE9FE))

        // Center spine crease
        drawLine(
            color = Color(0xFFC4B5FD),
            start = Offset(w * 0.48f, h * 0.26f),
            end = Offset(w * 0.53f, h * 0.82f),
            strokeWidth = 1.6.dp.toPx()
        )

        // Subtle text lines on pages
        for (i in 1..3) {
            val t = i * 0.18f
            drawLine(
                color = Color(0xFFCBD5E1),
                start = Offset(w * (0.18f + t * 0.12f), h * (0.40f + t * 0.55f)),
                end = Offset(w * (0.42f + t * 0.05f), h * (0.33f + t * 0.58f)),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFCBD5E1),
                start = Offset(w * (0.55f + t * 0.05f), h * (0.35f + t * 0.50f)),
                end = Offset(w * (0.78f - t * 0.14f), h * (0.44f + t * 0.48f)),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun GlossyStarShape(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.48f
        val innerR = outerR * 0.48f
        val path = Path()
        for (i in 0 until 10) {
            val angle = (i * 36.0 - 90.0) * PI / 180.0
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        // Drop shadow glow
        drawPath(
            path = path,
            color = Color(0xFFF59E0B).copy(alpha = 0.35f),
            style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFFF394), Color(0xFFFFCC29), Color(0xFFF59E0B))
            )
        )
        drawPath(
            path = path,
            color = Color(0xFFFFFBEB).copy(alpha = 0.85f),
            style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun SparkleFourPoint(
    color: Color,
    strokeColor: Color? = null,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val path = Path().apply {
            moveTo(cx, 0f)
            quadraticTo(cx, cy, w, cy)
            quadraticTo(cx, cy, cx, h)
            quadraticTo(cx, cy, 0f, cy)
            quadraticTo(cx, cy, cx, 0f)
            close()
        }
        drawPath(path = path, color = color)
        if (strokeColor != null) {
            drawPath(
                path = path,
                color = strokeColor.copy(alpha = 0.45f),
                style = Stroke(width = 0.9.dp.toPx(), join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun LoginFooterWaveBanner(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft back translucent wave
            val backWave = Path().apply {
                moveTo(0f, h * 0.24f)
                cubicTo(w * 0.28f, -h * 0.02f, w * 0.72f, h * 0.42f, w, h * 0.16f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = backWave,
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFFFF7AE5).copy(alpha = 0.48f),
                        Color(0xFFC084FC).copy(alpha = 0.50f),
                        Color(0xFF93C5FD).copy(alpha = 0.35f)
                    )
                )
            )

            // Main glossy vivid magenta-purple-violet front wave
            val frontWave = Path().apply {
                moveTo(0f, h * 0.38f)
                cubicTo(w * 0.24f, h * 0.02f, w * 0.68f, h * 0.40f, w, h * 0.10f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = frontWave,
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFFE048F6),
                        Color(0xFF9A3BFF),
                        Color(0xFF7029F4),
                        Color(0xFFB338FF)
                    )
                )
            )

            // Glossy white sheen along top rim of wave
            val rim = Path().apply {
                moveTo(0f, h * 0.38f)
                cubicTo(w * 0.24f, h * 0.02f, w * 0.68f, h * 0.40f, w, h * 0.10f)
            }
            drawPath(
                path = rim,
                color = Color.White.copy(alpha = 0.55f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Tagline centered in front wave (respects navigation bar insets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = LoginPastelColors.GoldStar,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(1.2.dp)
                    .background(Color.White.copy(alpha = 0.72f))
            )
            Text(
                text = "  Dream Big, Learn More!  ",
                fontFamily = BodyFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontStyle = FontStyle.Italic,
                color = Color.White,
                letterSpacing = 0.2.sp
            )
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(1.2.dp)
                    .background(Color.White.copy(alpha = 0.72f))
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = LoginPastelColors.GoldStar,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

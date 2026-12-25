package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.MaintenanceModeConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val DeepRoyalTop = Color(0xFF0B0152)
private val DeepRoyalMid = Color(0xFF19056B)
private val DeepRoyalBottom = Color(0xFF0D014E)
private val NeonVioletBorder = Color(0xFFAE5CFF)
private val NeonGlowPurple = Color(0xFF7B2FFF)
private val GoldenYellow = Color(0xFFFFD82E)
private val GoldenAmber = Color(0xFFFFAA00)
private val SoftLavenderText = Color(0xFFD2C4FF)
private val DefaultMaintMsg = "Our app is currently under maintenance to bring you a better experience."

@Composable
fun MaintenanceModeScreen(
    config: MaintenanceModeConfig,
    isChecking: Boolean = false,
    isPreview: Boolean = false,
    onRefreshClick: () -> Unit = {},
    onLogoutClick: (() -> Unit)? = null,
    onClosePreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (isPreview && onClosePreview != null) {
        BackHandler { onClosePreview() }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "maintenance_anim")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )
    val clockMinuteAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "clock_min"
    )
    val hourglassTilt by infiniteTransition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hourglass_tilt"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepRoyalTop, DeepRoyalMid, DeepRoyalBottom)
                )
            )
            .testTag("maintenance_mode_screen")
    ) {
        // Decorative royal purple background orbs & glowing bottom waves
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft right-side translucent arc
            drawCircle(
                color = Color(0xFF4C1D95).copy(alpha = 0.24f),
                radius = w * 0.42f,
                center = Offset(w * 1.12f, h * 0.62f)
            )
            // Soft left-side bottom glow orb
            drawCircle(
                color = Color(0xFF5B21B6).copy(alpha = 0.22f),
                radius = w * 0.36f,
                center = Offset(-w * 0.08f, h * 0.84f)
            )

            // Back bottom wave
            val wave1 = Path().apply {
                moveTo(0f, h * 0.90f)
                cubicTo(w * 0.26f, h * 0.85f, w * 0.48f, h * 0.97f, w * 0.72f, h * 0.91f)
                cubicTo(w * 0.86f, h * 0.87f, w * 0.95f, h * 0.86f, w, h * 0.88f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = wave1,
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF5E17EB), Color(0xFF9333EA), Color(0xFF6D28D9))
                )
            )

            // Front bright neon wave
            val wave2 = Path().apply {
                moveTo(0f, h * 0.94f)
                cubicTo(w * 0.22f, h * 0.99f, w * 0.46f, h * 0.89f, w * 0.76f, h * 0.95f)
                cubicTo(w * 0.88f, h * 0.97f, w * 0.96f, h * 0.92f, w, h * 0.91f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = wave2,
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF7C3AED), Color(0xFFA855F7), Color(0xFF7E22CE))
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Hero Illustration matching provided screenshot with seamless bottom blend
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.maintenance_hero_art),
                    contentDescription = "Under Maintenance illustration",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
                // Soft vertical fade so the artwork merges invisibly into the royal indigo background
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xFF150463))
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(6.dp))

                // Glowing Purple "Maintenance Mode" Pill Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 20.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = NeonGlowPurple.copy(alpha = glowAlpha),
                            spotColor = NeonVioletBorder.copy(alpha = glowAlpha)
                        )
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF5A1EC7),
                                    Color(0xFF330A8A),
                                    Color(0xFF4712B3)
                                )
                            )
                        )
                        .border(
                            width = 2.2.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFCA8BFF).copy(alpha = glowAlpha),
                                    Color(0xFF8C3DFF),
                                    Color(0xFFD5A1FF).copy(alpha = glowAlpha)
                                )
                            ),
                            shape = RoundedCornerShape(28.dp)
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        WarningWrenchTriangle(modifier = Modifier.size(56.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                                    append("Maintenance ")
                                }
                                withStyle(SpanStyle(color = GoldenYellow, fontWeight = FontWeight.ExtraBold)) {
                                    append("Mode")
                                }
                            },
                            fontSize = 26.sp,
                            letterSpacing = 0.2.sp,
                            maxLines = 1
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Main Subtitle Copy matching screenshot italic highlight
                val rawMessage = config.message.trim().ifBlank { DefaultMaintMsg }
                val messageText = if (rawMessage.equals(DefaultMaintMsg, ignoreCase = true)) {
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic)) {
                            append("Our app is currently under maintenance\nto bring you a ")
                        }
                        withStyle(SpanStyle(color = GoldenYellow, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic)) {
                            append("better experience")
                        }
                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic)) {
                            append(".")
                        }
                    }
                } else {
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic)) {
                            append(rawMessage)
                        }
                    }
                }

                Text(
                    text = messageText,
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = config.subMessage.trim().ifBlank { "Please check back later." },
                    color = SoftLavenderText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(20.dp))

                // Glowing Purple "Estimated Time" Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(26.dp),
                            ambientColor = NeonGlowPurple.copy(alpha = 0.7f),
                            spotColor = NeonVioletBorder.copy(alpha = 0.7f)
                        )
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF4210A8),
                                    Color(0xFF280673),
                                    Color(0xFF3A0D99)
                                )
                            )
                        )
                        .border(
                            width = 1.8.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF9F56FF),
                                    Color(0xFFD29EFF).copy(alpha = glowAlpha),
                                    Color(0xFF8A38FF)
                                )
                            ),
                            shape = RoundedCornerShape(26.dp)
                        )
                        .padding(horizontal = 22.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        AnimatedGoldenClock(
                            minuteAngle = clockMinuteAngle,
                            modifier = Modifier.size(62.dp)
                        )

                        Spacer(Modifier.width(18.dp))

                        Box(
                            modifier = Modifier
                                .width(1.6.dp)
                                .height(54.dp)
                                .background(SoftLavenderText.copy(alpha = 0.55f))
                        )

                        Spacer(Modifier.width(18.dp))

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Estimated Time",
                                color = SoftLavenderText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = config.estimatedTime.trim().ifBlank { "Soon" },
                                    color = GoldenYellow,
                                    fontSize = if (config.estimatedTime.length > 9) 24.sp else 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center
                                )
                                HourglassIconGraphic(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .rotate(hourglassTilt)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Horizontal Line with Centered Golden Star
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color(0xFF9F6EFF))
                                )
                            )
                    )
                    GoldenStarGraphic(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .size(26.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF9F6EFF), Color.Transparent)
                                )
                            )
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Footer script message + curved golden underline + heart icon
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Thank you for your patience!",
                            color = Color.White,
                            fontFamily = FontFamily.Cursive,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Bold,
                            fontSize = 27.sp
                        )
                        Canvas(
                            modifier = Modifier
                                .width(220.dp)
                                .height(10.dp)
                                .offset(y = (-2).dp)
                        ) {
                            val swoosh = Path().apply {
                                moveTo(0f, size.height * 0.85f)
                                quadraticTo(
                                    size.width * 0.45f,
                                    -size.height * 0.25f,
                                    size.width,
                                    size.height * 0.45f
                                )
                            }
                            drawPath(
                                path = swoosh,
                                brush = Brush.horizontalGradient(
                                    listOf(GoldenAmber, GoldenYellow, GoldenAmber.copy(alpha = 0.7f))
                                ),
                                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    GoldenHeartOutlineGraphic(modifier = Modifier.size(30.dp))
                }

                Spacer(Modifier.height(18.dp))

                // Subtle action row (Check Again with low-egress cooldown / Sign Out)
                if (!isPreview) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(1.2.dp, SoftLavenderText.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !isChecking) { onRefreshClick() }
                                .testTag("maintenance_check_again_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isChecking) {
                                    CircularProgressIndicator(
                                        color = GoldenYellow,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Check maintenance status",
                                        tint = GoldenYellow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = if (isChecking) "Checking..." else "Check Again",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (onLogoutClick != null) {
                            TextButton(
                                onClick = onLogoutClick,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("maintenance_sign_out_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Logout,
                                    contentDescription = "Sign out",
                                    tint = SoftLavenderText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "Sign Out",
                                    color = SoftLavenderText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))
            }
        }

        // Top-right Close button when Teacher / Admin is previewing
        if (isPreview && onClosePreview != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF280673).copy(alpha = 0.88f),
                border = BorderStroke(1.5.dp, GoldenYellow.copy(alpha = 0.8f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 14.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable { onClosePreview() }
                    .testTag("maintenance_close_preview_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close preview",
                        tint = GoldenYellow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Close Preview",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun WarningWrenchTriangle(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val tri = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.94f, h * 0.88f)
            lineTo(w * 0.06f, h * 0.88f)
            close()
        }
        drawPath(
            path = tri,
            brush = Brush.verticalGradient(listOf(Color(0xFFFFEE58), Color(0xFFFFB300))),
            style = Stroke(width = w * 0.12f, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
        drawPath(
            path = tri,
            brush = Brush.verticalGradient(listOf(Color(0xFFFFEA4D), Color(0xFFFFB703)))
        )
        drawPath(
            path = tri,
            color = Color(0xFF422006).copy(alpha = 0.25f),
            style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
        )
        // Diagonal black wrench inside triangle
        rotate(degrees = 45f, pivot = Offset(w * 0.50f, h * 0.60f)) {
            drawRoundRect(
                color = Color(0xFF1A140B),
                topLeft = Offset(w * 0.45f, h * 0.42f),
                size = Size(w * 0.10f, h * 0.36f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            // Top wrench jaw
            drawCircle(
                color = Color(0xFF1A140B),
                radius = w * 0.115f,
                center = Offset(w * 0.50f, h * 0.41f)
            )
            drawCircle(
                color = Color(0xFFFFD82E),
                radius = w * 0.055f,
                center = Offset(w * 0.50f, h * 0.35f)
            )
            // Bottom wrench collar
            drawCircle(
                color = Color(0xFF1A140B),
                radius = w * 0.075f,
                center = Offset(w * 0.50f, h * 0.77f)
            )
            drawCircle(
                color = Color(0xFFFFB703),
                radius = w * 0.030f,
                center = Offset(w * 0.50f, h * 0.77f)
            )
        }
    }
}

@Composable
private fun AnimatedGoldenClock(
    minuteAngle: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f
        // Outer golden rim
        drawCircle(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFEC5C), Color(0xFFF59E0B))),
            radius = r,
            center = c
        )
        // Dark amber inner rim line
        drawCircle(
            color = Color(0xFF92400E).copy(alpha = 0.25f),
            radius = r * 0.84f,
            center = c
        )
        // White/lavender clock face
        drawCircle(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEDE9FE))),
            radius = r * 0.80f,
            center = c
        )
        // 4 hour ticks
        for (deg in listOf(0, 90, 180, 270)) {
            val rad = Math.toRadians(deg.toDouble())
            val start = Offset(
                c.x + (r * 0.58f * cos(rad)).toFloat(),
                c.y + (r * 0.58f * sin(rad)).toFloat()
            )
            val end = Offset(
                c.x + (r * 0.70f * cos(rad)).toFloat(),
                c.y + (r * 0.70f * sin(rad)).toFloat()
            )
            drawLine(
                color = Color(0xFF6D28D9),
                start = start,
                end = end,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        // Hour hand
        rotate(degrees = 120f + (minuteAngle / 12f), pivot = c) {
            drawLine(
                color = Color(0xFF1E1B4B),
                start = c,
                end = Offset(c.x, c.y - r * 0.42f),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        // Minute hand
        rotate(degrees = minuteAngle, pivot = c) {
            drawLine(
                color = Color(0xFF312E81),
                start = c,
                end = Offset(c.x, c.y - r * 0.58f),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        drawCircle(color = Color(0xFF1E1B4B), radius = 3.2.dp.toPx(), center = c)
    }
}

@Composable
private fun HourglassIconGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cyan = Color(0xFF38BDF8)
        val deepBlue = Color(0xFF0284C7)
        val sand = Color(0xFFFACC15)

        // Glass body top & bottom cones
        val topGlass = Path().apply {
            moveTo(w * 0.22f, h * 0.14f)
            lineTo(w * 0.78f, h * 0.14f)
            lineTo(w * 0.53f, h * 0.48f)
            lineTo(w * 0.47f, h * 0.48f)
            close()
        }
        val botGlass = Path().apply {
            moveTo(w * 0.47f, h * 0.52f)
            lineTo(w * 0.53f, h * 0.52f)
            lineTo(w * 0.78f, h * 0.86f)
            lineTo(w * 0.22f, h * 0.86f)
            close()
        }
        drawPath(topGlass, color = Color(0xFFE0F2FE).copy(alpha = 0.85f))
        drawPath(botGlass, color = Color(0xFFE0F2FE).copy(alpha = 0.85f))

        // Sand inside
        val topSand = Path().apply {
            moveTo(w * 0.34f, h * 0.30f)
            lineTo(w * 0.66f, h * 0.30f)
            lineTo(w * 0.52f, h * 0.46f)
            lineTo(w * 0.48f, h * 0.46f)
            close()
        }
        val botSand = Path().apply {
            moveTo(w * 0.50f, h * 0.66f)
            lineTo(w * 0.72f, h * 0.84f)
            lineTo(w * 0.28f, h * 0.84f)
            close()
        }
        drawPath(topSand, color = sand)
        drawPath(botSand, color = sand)
        drawLine(
            color = sand,
            start = Offset(w * 0.50f, h * 0.48f),
            end = Offset(w * 0.50f, h * 0.70f),
            strokeWidth = 1.6.dp.toPx()
        )

        // Caps
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(cyan, deepBlue)),
            topLeft = Offset(w * 0.14f, h * 0.06f),
            size = Size(w * 0.72f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(cyan, deepBlue)),
            topLeft = Offset(w * 0.14f, h * 0.84f),
            size = Size(w * 0.72f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
    }
}

@Composable
private fun GoldenStarGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.48f
        val innerR = outerR * 0.44f
        val path = Path()
        for (i in 0 until 10) {
            val angle = -PI / 2.0 + i * PI / 5.0
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(
            path = path,
            brush = Brush.verticalGradient(listOf(Color(0xFFFFF176), GoldenYellow, GoldenAmber))
        )
    }
}

@Composable
private fun GoldenHeartOutlineGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val heart = Path().apply {
            moveTo(w * 0.50f, h * 0.84f)
            cubicTo(w * 0.14f, h * 0.56f, w * 0.06f, h * 0.24f, w * 0.30f, h * 0.16f)
            cubicTo(w * 0.42f, h * 0.12f, w * 0.50f, h * 0.26f, w * 0.50f, h * 0.32f)
            cubicTo(w * 0.50f, h * 0.26f, w * 0.58f, h * 0.12f, w * 0.72f, h * 0.16f)
            cubicTo(w * 0.94f, h * 0.24f, w * 0.86f, h * 0.56f, w * 0.50f, h * 0.84f)
            close()
        }
        drawPath(
            path = heart,
            brush = Brush.verticalGradient(listOf(GoldenYellow, GoldenAmber)),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

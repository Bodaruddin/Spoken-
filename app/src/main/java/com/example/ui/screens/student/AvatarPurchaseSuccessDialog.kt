package com.example.ui.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.MainViewModel
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class PopupConfettiParticle(
    val angleRad: Float,
    val radiusStart: Float,
    val radiusSpan: Float,
    val sizeDp: Float,
    val color: Color,
    val isCircle: Boolean
)

@Composable
fun AvatarPurchaseSuccessDialog(
    event: MainViewModel.AvatarPurchaseEvent,
    onDismiss: () -> Unit
) {
    val option = remember(event.avatarId) {
        findStudentAvatarOption(event.avatarId) ?: StudentAvatarCatalog.first()
    }
    BackHandler(onBack = onDismiss)

    var visible by remember(event.timestampMillis) { mutableStateOf(false) }
    LaunchedEffect(event.timestampMillis) { visible = true }

    val infiniteTransition = rememberInfiniteTransition(label = "avatar_unlock_premium_fx")
    val raySpin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ray_spin"
    )
    val twinkle by infiniteTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle_scale"
    )
    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )
    val burstPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "burst_phase"
    )

    val confetti = remember {
        val colors = listOf(
            Color(0xFFFFE566),
            Color(0xFFFF4EDB),
            Color(0xFF36E5FF),
            Color(0xFFA78BFA),
            Color.White
        )
        List(22) { i ->
            PopupConfettiParticle(
                angleRad = i * (2f * PI.toFloat() / 22f),
                radiusStart = 68f + (i % 3) * 14f,
                radiusSpan = 75f + (i % 4) * 16f,
                sizeDp = 4.5f + (i % 3) * 2f,
                color = colors[i % colors.size],
                isCircle = i % 2 == 0
            )
        }
    }

    val tierLabel = if (event.isFreeClaim) "FREE CLAIM" else "${option.tier.label} AVATAR"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCF0B0422))
                .clickable(enabled = false) {}
                .testTag("avatar_purchase_success_dialog"),
            contentAlignment = Alignment.Center
        ) {
            // Subtle celebratory confetti burst behind the card
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.44f)
                confetti.forEachIndexed { idx, p ->
                    val phase = (burstPhase + (idx % 5) * 0.16f) % 1f
                    val dist = (p.radiusStart + phase * p.radiusSpan).dp.toPx()
                    val x = center.x + cos(p.angleRad.toDouble()).toFloat() * dist
                    val y = center.y + sin(p.angleRad.toDouble()).toFloat() * dist
                    val alpha = (1f - phase).coerceIn(0f, 1f) * 0.72f
                    val s = p.sizeDp.dp.toPx()
                    if (p.isCircle) {
                        drawCircle(p.color.copy(alpha = alpha), radius = s * 0.5f, center = Offset(x, y))
                    } else {
                        rotate(degrees = (raySpin * 3f + idx * 23f) % 360f, pivot = Offset(x, y)) {
                            drawRoundRect(
                                color = p.color.copy(alpha = alpha),
                                topLeft = Offset(x - s * 0.5f, y - s * 0.3f),
                                size = Size(s, s * 0.6f),
                                cornerRadius = CornerRadius(s * 0.2f, s * 0.2f)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(300)) + scaleIn(
                    initialScale = 0.70f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow)
                ) + slideInVertically(initialOffsetY = { it / 5 })
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 24.dp)
                        .widthIn(max = 410.dp)
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopCenter
                ) {
                    // Main ornate card frame (shifted down 18.dp so top tier pill straddles border cleanly)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp)
                            .shadow(
                                elevation = 24.dp,
                                shape = RoundedCornerShape(30.dp),
                                ambientColor = Color(0xFFD946EF).copy(alpha = 0.65f),
                                spotColor = Color(0xFF7C3AED).copy(alpha = 0.75f)
                            )
                            .clip(RoundedCornerShape(30.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF3E0CA8),
                                        Color(0xFF28087A),
                                        Color(0xFF1A0559),
                                        Color(0xFF100342)
                                    )
                                )
                            )
                            .border(
                                width = 2.6.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFFE07CFF),
                                        Color(0xFFFF45F2),
                                        Color(0xFF9333EA),
                                        Color(0xFF2CE3FF),
                                        Color(0xFFFF4DF4)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(900f, 1600f)
                                ),
                                shape = RoundedCornerShape(30.dp)
                            )
                    ) {
                        // Inner thin crisp highlight border + decorative top-left glossy wave
                        Canvas(modifier = Modifier.matchParentSize()) {
                            // Soft top-left lavender wave arc
                            val wavePath = Path().apply {
                                moveTo(0f, 0f)
                                lineTo(size.width * 0.42f, 0f)
                                cubicTo(
                                    size.width * 0.34f, size.height * 0.08f,
                                    size.width * 0.16f, size.height * 0.12f,
                                    0f, size.height * 0.14f
                                )
                                close()
                            }
                            drawPath(
                                path = wavePath,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF9A4DFF).copy(alpha = 0.42f),
                                        Color(0xFF6D28D9).copy(alpha = 0.12f)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(size.width * 0.35f, size.height * 0.14f)
                                )
                            )

                            // Ambient inner purple-cyan edge glow
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFFF4DF0).copy(alpha = 0.18f), Color.Transparent),
                                    center = Offset(size.width * 0.92f, size.height * 0.38f),
                                    radius = size.width * 0.48f
                                ),
                                radius = size.width * 0.48f,
                                center = Offset(size.width * 0.92f, size.height * 0.38f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.15f), Color.Transparent),
                                    center = Offset(size.width * 0.10f, size.height * 0.72f),
                                    radius = size.width * 0.45f
                                ),
                                radius = size.width * 0.45f,
                                center = Offset(size.width * 0.10f, size.height * 0.72f)
                            )

                            // Delicate inner highlight line matching double-border aesthetic
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.24f),
                                topLeft = Offset(7f, 7f),
                                size = Size(size.width - 14f, size.height - 14f),
                                cornerRadius = CornerRadius(27.dp.toPx(), 27.dp.toPx()),
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                        }

                        // Sweeping Golden Silk Ribbons + Sunburst Rays behind hero medallion
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp)
                                .height(250.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val medCenter = Offset(size.width * 0.5f, 118.dp.toPx())

                                // Soft golden-white radiant burst behind avatar
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFFFEC99).copy(alpha = 0.55f * auraPulse.coerceAtMost(1.05f)),
                                            Color(0xFFF5B700).copy(alpha = 0.22f),
                                            Color.Transparent
                                        ),
                                        center = medCenter,
                                        radius = 135.dp.toPx()
                                    ),
                                    radius = 135.dp.toPx(),
                                    center = medCenter
                                )

                                // Slowly rotating sunburst rays
                                val rayCount = 16
                                rotate(degrees = raySpin, pivot = medCenter) {
                                    for (i in 0 until rayCount) {
                                        val angleDeg = i * (360f / rayCount)
                                        val rad1 = Math.toRadians((angleDeg - 5.2).toDouble())
                                        val rad2 = Math.toRadians((angleDeg + 5.2).toDouble())
                                        val innerR = 54.dp.toPx()
                                        val outerR = (if (i % 2 == 0) 136 else 108).dp.toPx()
                                        val rayPath = Path().apply {
                                            moveTo(
                                                medCenter.x + (cos(rad1) * innerR).toFloat(),
                                                medCenter.y + (sin(rad1) * innerR).toFloat()
                                            )
                                            lineTo(
                                                medCenter.x + (cos(rad1) * outerR).toFloat(),
                                                medCenter.y + (sin(rad1) * outerR).toFloat()
                                            )
                                            lineTo(
                                                medCenter.x + (cos(rad2) * outerR).toFloat(),
                                                medCenter.y + (sin(rad2) * outerR).toFloat()
                                            )
                                            lineTo(
                                                medCenter.x + (cos(rad2) * innerR).toFloat(),
                                                medCenter.y + (sin(rad2) * innerR).toFloat()
                                            )
                                            close()
                                        }
                                        drawPath(
                                            path = rayPath,
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    Color(0xFFFFF5B8).copy(alpha = 0.34f),
                                                    Color(0xFFFFD036).copy(alpha = 0.08f),
                                                    Color.Transparent
                                                ),
                                                center = medCenter,
                                                radius = outerR
                                            )
                                        )
                                    }
                                }

                                // Flowing Left Golden Silk Ribbon
                                val leftRibbon = Path().apply {
                                    moveTo(0f, 84.dp.toPx())
                                    cubicTo(
                                        size.width * 0.09f, 94.dp.toPx(),
                                        size.width * 0.14f, 128.dp.toPx(),
                                        size.width * 0.27f, 148.dp.toPx()
                                    )
                                    lineTo(size.width * 0.25f, 170.dp.toPx())
                                    cubicTo(
                                        size.width * 0.12f, 152.dp.toPx(),
                                        size.width * 0.07f, 122.dp.toPx(),
                                        0f, 114.dp.toPx()
                                    )
                                    close()
                                }
                                drawPath(
                                    path = leftRibbon,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFF9C6000),
                                            Color(0xFFFFDE6B),
                                            Color(0xFFD99500),
                                            Color(0xFFFFE98A)
                                        ),
                                        start = Offset(0f, 90.dp.toPx()),
                                        end = Offset(size.width * 0.27f, 160.dp.toPx())
                                    )
                                )
                                drawPath(
                                    path = leftRibbon,
                                    color = Color(0xFFFFF3B0).copy(alpha = 0.55f),
                                    style = Stroke(width = 1.dp.toPx())
                                )

                                // Flowing Right Golden Silk Ribbon
                                val rightRibbon = Path().apply {
                                    moveTo(size.width, 82.dp.toPx())
                                    cubicTo(
                                        size.width * 0.90f, 96.dp.toPx(),
                                        size.width * 0.85f, 130.dp.toPx(),
                                        size.width * 0.72f, 148.dp.toPx()
                                    )
                                    lineTo(size.width * 0.74f, 170.dp.toPx())
                                    cubicTo(
                                        size.width * 0.88f, 152.dp.toPx(),
                                        size.width * 0.92f, 120.dp.toPx(),
                                        size.width, 112.dp.toPx()
                                    )
                                    close()
                                }
                                drawPath(
                                    path = rightRibbon,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFFFFE98A),
                                            Color(0xFFD99500),
                                            Color(0xFFFFDE6B),
                                            Color(0xFF9C6000)
                                        ),
                                        start = Offset(size.width * 0.72f, 160.dp.toPx()),
                                        end = Offset(size.width, 90.dp.toPx())
                                    )
                                )
                                drawPath(
                                    path = rightRibbon,
                                    color = Color(0xFFFFF3B0).copy(alpha = 0.55f),
                                    style = Stroke(width = 1.dp.toPx())
                                )

                                // Twinkling 4-point Golden Sparkles around the medallion
                                drawFourPointStar(
                                    center = Offset(size.width * 0.19f, 52.dp.toPx()),
                                    radius = 10.dp.toPx() * twinkle,
                                    color = Color(0xFFFFE048)
                                )
                                drawFourPointStar(
                                    center = Offset(size.width * 0.25f, 80.dp.toPx()),
                                    radius = 5.5.dp.toPx() * (2f - twinkle).coerceIn(0.7f, 1.3f),
                                    color = Color(0xFFFFF199)
                                )
                                drawFourPointStar(
                                    center = Offset(size.width * 0.80f, 68.dp.toPx()),
                                    radius = 11.dp.toPx() * (2f - twinkle).coerceIn(0.75f, 1.25f),
                                    color = Color(0xFFFFE048)
                                )
                                drawFourPointStar(
                                    center = Offset(size.width * 0.11f, 152.dp.toPx()),
                                    radius = 6.dp.toPx() * twinkle,
                                    color = Color(0xFFFFDC5E)
                                )
                                drawFourPointStar(
                                    center = Offset(size.width * 0.86f, 158.dp.toPx()),
                                    radius = 5.5.dp.toPx() * (2f - twinkle).coerceIn(0.7f, 1.2f),
                                    color = Color(0xFFFFDC5E)
                                )
                            }
                        }

                        // Circular Glossy Close Button (top-right inside card)
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 12.dp)
                                .size(48.dp)
                                .testTag("avatar_purchase_close_btn")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF5D1DD6), Color(0xFF280B75))
                                        )
                                    )
                                    .border(1.8.dp, Color(0xFFD896FF), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Main Vertical Card Content
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 18.dp, top = 30.dp, bottom = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // === HERO MEDALLION: Crown + Laurel Wreath + Gold Frame + Avatar + Ribbon Banner ===
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(252.dp),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                // Golden Laurel Wreath Branches + Curved Base Gold Ribbon
                                Canvas(
                                    modifier = Modifier
                                        .size(width = 250.dp, height = 190.dp)
                                        .align(Alignment.TopCenter)
                                        .offset(y = 32.dp)
                                ) {
                                    drawLaurelSide(isLeft = true)
                                    drawLaurelSide(isLeft = false)
                                }

                                // Double-beveled Metallic Gold Ring + Avatar Portrait
                                Box(
                                    modifier = Modifier
                                        .padding(top = 42.dp)
                                        .size(144.dp)
                                        .shadow(
                                            elevation = 16.dp,
                                            shape = CircleShape,
                                            ambientColor = Color(0xFFFFD036).copy(alpha = 0.65f),
                                            spotColor = Color(0xFFFFB700).copy(alpha = 0.70f)
                                        )
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    Color(0xFFFFF7B8),
                                                    Color(0xFFFFCE29),
                                                    Color(0xFFAF6A00),
                                                    Color(0xFFFFE570),
                                                    Color(0xFFB87400)
                                                )
                                            )
                                        )
                                        .padding(5.5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .border(1.5.dp, Color(0xFFFFF8D0), CircleShape)
                                            .padding(1.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = option.drawableRes),
                                            contentDescription = option.label,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                        )
                                    }
                                }

                                // Golden Royal Crown perched on top of the circular gold frame
                                GoldenCrownArtwork(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .size(width = 86.dp, height = 56.dp)
                                        .offset(y = 2.dp)
                                )

                                // Folded Gold Scroll Accent right behind purple banner
                                Canvas(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .offset(y = (-54).dp)
                                        .size(width = 186.dp, height = 34.dp)
                                ) {
                                    val band = Path().apply {
                                        moveTo(0f, 8.dp.toPx())
                                        quadraticTo(size.width * 0.5f, 36.dp.toPx(), size.width, 8.dp.toPx())
                                        lineTo(size.width - 10.dp.toPx(), 26.dp.toPx())
                                        quadraticTo(size.width * 0.5f, 44.dp.toPx(), 10.dp.toPx(), 26.dp.toPx())
                                        close()
                                    }
                                    drawPath(
                                        path = band,
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xFFB97600),
                                                Color(0xFFFFDE61),
                                                Color(0xFFFFF09C),
                                                Color(0xFFFFDE61),
                                                Color(0xFFB97600)
                                            )
                                        )
                                    )
                                }

                                // 3D Glossy Purple Swallowtail Ribbon Banner ("Avatar Unlocked!")
                                PurpleUnlockedRibbonBanner(
                                    isFreeClaim = event.isFreeClaim,
                                    twinkle = twinkle,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp)
                                        .height(68.dp)
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            // Subtitle message
                            Text(
                                text = "Congratulations! Your new avatar is now\nequipped on your profile and leaderboard.",
                                fontFamily = BodyFontFamily,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.94f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )

                            Spacer(Modifier.height(10.dp))

                            // Ornamental Golden Star Divider
                            GoldenStarDivider(modifier = Modifier.fillMaxWidth(0.76f))

                            Spacer(Modifier.height(14.dp))

                            // Side-by-side 3D Glossy COST & BALANCE Cards
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlossyStatPillCard(
                                    label = "COST",
                                    value = if (event.isFreeClaim) "FREE" else "-${formatAvatarPointsFull(event.pricePaid)}",
                                    valueColor = if (event.isFreeClaim) Color(0xFF4ADE80) else Color(0xFFFFD832),
                                    icon = {
                                        GoldCoinsStackIcon(modifier = Modifier.size(44.dp))
                                    },
                                    modifier = Modifier.weight(1f)
                                )

                                GlossyStatPillCard(
                                    label = "BALANCE",
                                    value = "${formatAvatarPointsFull(event.remainingPoints)} pts",
                                    valueColor = Color(0xFF33D8FF),
                                    icon = {
                                        PurpleDiamondGemIcon(modifier = Modifier.size(42.dp))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(Modifier.height(20.dp))

                            // Ultra-Glossy Candy Pill Primary Button ("Awesome!")
                            Button(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .shadow(
                                        elevation = 16.dp,
                                        shape = RoundedCornerShape(50),
                                        ambientColor = Color(0xFFFFC82E).copy(alpha = 0.55f),
                                        spotColor = Color(0xFFFF36DC).copy(alpha = 0.60f)
                                    )
                                    .testTag("avatar_purchase_awesome_btn")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color(0xFFFFDE38),
                                                    Color(0xFFFFBA24),
                                                    Color(0xFFF952C6),
                                                    Color(0xFFB52BFF)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 2.dp,
                                            brush = Brush.verticalGradient(
                                                listOf(Color(0xFFFFF8CA), Color(0xFFFFD85A), Color(0xFFE07CFF))
                                            ),
                                            shape = RoundedCornerShape(50)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Top glossy candy highlight band
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 4.dp)
                                            .height(18.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = 0.45f),
                                                        Color.White.copy(alpha = 0.05f)
                                                    )
                                                )
                                            )
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        SparkleIconBadge(
                                            sizeDp = 18f,
                                            color = Color.White,
                                            modifier = Modifier.scale(twinkle.coerceIn(0.9f, 1.15f))
                                        )
                                        Text(
                                            text = "Awesome!",
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF1E103D)
                                        )
                                        SparkleIconBadge(
                                            sizeDp = 18f,
                                            color = Color(0xFFFFF090),
                                            modifier = Modifier.scale((2f - twinkle).coerceIn(0.9f, 1.15f))
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // === Overlapping Top Center Tier Badge Pill ("CLASSIC AVATAR") ===
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .shadow(
                                elevation = 12.dp,
                                shape = RoundedCornerShape(50),
                                ambientColor = Color(0xFFC084FC).copy(alpha = 0.65f),
                                spotColor = Color(0xFF9333EA).copy(alpha = 0.70f)
                            )
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF6B24F0), Color(0xFF330A8F))
                                )
                            )
                            .border(
                                width = 1.8.dp,
                                brush = Brush.horizontalGradient(
                                    listOf(Color(0xFFD8B4FE), Color(0xFFFFFFFF), Color(0xFFD8B4FE))
                                ),
                                shape = RoundedCornerShape(50)
                            )
                            .padding(horizontal = 20.dp, vertical = 9.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            SparkleIconBadge(
                                sizeDp = 15f,
                                color = Color(0xFFFFDE3B)
                            )
                            Text(
                                text = tierLabel,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PurpleUnlockedRibbonBanner(
    isFreeClaim: Boolean,
    twinkle: Float,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Left swallowtail wing (darker folded purple behind main banner)
            val leftTail = Path().apply {
                moveTo(0f, h * 0.30f)
                lineTo(w * 0.14f, h * 0.28f)
                lineTo(w * 0.12f, h * 0.88f)
                lineTo(w * 0.02f, h * 0.90f)
                lineTo(w * 0.065f, h * 0.60f)
                close()
            }
            drawPath(
                path = leftTail,
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF4F16B8), Color(0xFF280672))
                )
            )
            drawPath(
                path = leftTail,
                color = Color(0xFFB366FF).copy(alpha = 0.70f),
                style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round)
            )

            // Right swallowtail wing
            val rightTail = Path().apply {
                moveTo(w, h * 0.30f)
                lineTo(w * 0.86f, h * 0.28f)
                lineTo(w * 0.88f, h * 0.88f)
                lineTo(w * 0.98f, h * 0.90f)
                lineTo(w * 0.935f, h * 0.60f)
                close()
            }
            drawPath(
                path = rightTail,
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF4F16B8), Color(0xFF280672))
                )
            )
            drawPath(
                path = rightTail,
                color = Color(0xFFB366FF).copy(alpha = 0.70f),
                style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round)
            )

            // Main slightly arched 3D glossy purple ribbon
            val banner = Path().apply {
                moveTo(w * 0.08f, h * 0.16f)
                quadraticTo(w * 0.5f, h * 0.04f, w * 0.92f, h * 0.16f)
                lineTo(w * 0.90f, h * 0.78f)
                quadraticTo(w * 0.5f, h * 0.68f, w * 0.10f, h * 0.78f)
                close()
            }
            // Drop shadow under ribbon
            drawPath(
                path = Path().apply {
                    moveTo(w * 0.09f, h * 0.24f)
                    quadraticTo(w * 0.5f, h * 0.12f, w * 0.91f, h * 0.24f)
                    lineTo(w * 0.89f, h * 0.88f)
                    quadraticTo(w * 0.5f, h * 0.78f, w * 0.11f, h * 0.88f)
                    close()
                },
                color = Color(0xFF0A0124).copy(alpha = 0.55f)
            )
            drawPath(
                path = banner,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF9F4BFF),
                        Color(0xFF6B21E8),
                        Color(0xFF4610AC),
                        Color(0xFF330787)
                    )
                )
            )
            // Glossy upper highlight band
            val sheen = Path().apply {
                moveTo(w * 0.10f, h * 0.19f)
                quadraticTo(w * 0.5f, h * 0.08f, w * 0.90f, h * 0.19f)
                lineTo(w * 0.89f, h * 0.42f)
                quadraticTo(w * 0.5f, h * 0.34f, w * 0.11f, h * 0.42f)
                close()
            }
            drawPath(
                path = sheen,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)
                )
            )
            // Glowing neon lavender rim outline
            drawPath(
                path = banner,
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFFC084FC), Color(0xFFF3D1FF), Color(0xFFC084FC))
                ),
                style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
            )
        }

        // Flanking sparkles + "Avatar Unlocked!" (White + Golden gradient)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp, start = 24.dp, end = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            SparkleIconBadge(
                sizeDp = 16f,
                color = Color(0xFFFFE248),
                modifier = Modifier.scale(twinkle.coerceIn(0.88f, 1.15f))
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    ) {
                        append("Avatar ")
                    }
                    withStyle(
                        SpanStyle(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFFFFF8B8), Color(0xFFFFD629), Color(0xFFE59A00))
                            ),
                            fontWeight = FontWeight.ExtraBold
                        )
                    ) {
                        append(if (isFreeClaim) "Claimed!" else "Unlocked!")
                    }
                },
                style = TextStyle(
                    fontFamily = DisplayFontFamily,
                    fontSize = 23.sp,
                    letterSpacing = 0.2.sp
                ),
                maxLines = 1
            )
            Spacer(Modifier.width(7.dp))
            SparkleIconBadge(
                sizeDp = 16f,
                color = Color(0xFFFFE248),
                modifier = Modifier.scale((2f - twinkle).coerceIn(0.88f, 1.15f))
            )
        }
    }
}

@Composable
private fun GoldenCrownArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Crown body path (3 royal peaks + curved side horns)
        val crown = Path().apply {
            moveTo(w * 0.16f, h * 0.80f)
            lineTo(w * 0.07f, h * 0.34f)
            lineTo(w * 0.31f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.69f, h * 0.50f)
            lineTo(w * 0.93f, h * 0.34f)
            lineTo(w * 0.84f, h * 0.80f)
            quadraticTo(w * 0.50f, h * 0.92f, w * 0.16f, h * 0.80f)
            close()
        }
        drawPath(
            path = crown,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFF8B8),
                    Color(0xFFFFD42A),
                    Color(0xFFE09600),
                    Color(0xFF9C5900)
                )
            )
        )
        drawPath(
            path = crown,
            color = Color(0xFFFFF3A6),
            style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
        )

        // Crown bottom rim band
        val band = Path().apply {
            moveTo(w * 0.15f, h * 0.72f)
            quadraticTo(w * 0.50f, h * 0.82f, w * 0.85f, h * 0.72f)
            lineTo(w * 0.83f, h * 0.84f)
            quadraticTo(w * 0.50f, h * 0.95f, w * 0.17f, h * 0.84f)
            close()
        }
        drawPath(
            path = band,
            brush = Brush.horizontalGradient(
                listOf(Color(0xFFB36D00), Color(0xFFFFE77A), Color(0xFFC47A00))
            )
        )

        // Crown tip pearls / golden orbs
        val tips = listOf(
            Offset(w * 0.07f, h * 0.32f) to 4.5.dp.toPx(),
            Offset(w * 0.50f, h * 0.12f) to 5.5.dp.toPx(),
            Offset(w * 0.93f, h * 0.32f) to 4.5.dp.toPx()
        )
        tips.forEach { (pt, r) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFFDE0), Color(0xFFFFCA28), Color(0xFFB06A00)),
                    center = Offset(pt.x - r * 0.3f, pt.y - r * 0.3f),
                    radius = r * 1.4f
                ),
                radius = r,
                center = pt
            )
        }

        // Center purple diamond gemstone
        val cx = w * 0.50f
        val cy = h * 0.60f
        val gem = Path().apply {
            moveTo(cx, cy - 8.dp.toPx())
            lineTo(cx + 6.5.dp.toPx(), cy)
            lineTo(cx, cy + 8.dp.toPx())
            lineTo(cx - 6.5.dp.toPx(), cy)
            close()
        }
        drawPath(
            path = gem,
            brush = Brush.linearGradient(
                listOf(Color(0xFFE0B3FF), Color(0xFF9333EA), Color(0xFF4C1D95))
            )
        )
        drawPath(
            path = gem,
            color = Color(0xFFFFF5B8),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

private fun DrawScope.drawLaurelSide(isLeft: Boolean) {
    val w = size.width
    val h = size.height
    val sign = if (isLeft) 1f else -1f
    val cx = w * 0.5f

    // Curved stem hugging lower arc of circular avatar
    val stem = Path().apply {
        moveTo(cx - sign * 56.dp.toPx(), h * 0.80f)
        cubicTo(
            cx - sign * 96.dp.toPx(), h * 0.66f,
            cx - sign * 102.dp.toPx(), h * 0.42f,
            cx - sign * 90.dp.toPx(), h * 0.24f
        )
    }
    drawPath(
        path = stem,
        brush = Brush.linearGradient(listOf(Color(0xFF9E6200), Color(0xFFFFDF5C))),
        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
    )

    // Symmetric glossy gold leaves along the branch
    val leafPoints = listOf(
        Triple(82f, 0.30f, -52f),
        Triple(88f, 0.44f, -38f),
        Triple(88f, 0.58f, -24f),
        Triple(78f, 0.70f, -10f)
    )
    leafPoints.forEach { (distDp, yFrac, angleBase) ->
        val pivot = Offset(cx - sign * distDp.dp.toPx(), h * yFrac)
        val rot = if (isLeft) angleBase else -angleBase
        // Outer leaf
        rotate(degrees = rot - sign * 24f, pivot = pivot) {
            val leaf = Path().apply {
                moveTo(pivot.x, pivot.y)
                quadraticTo(pivot.x - sign * 10.dp.toPx(), pivot.y - 11.dp.toPx(), pivot.x - sign * 2.dp.toPx(), pivot.y - 24.dp.toPx())
                quadraticTo(pivot.x + sign * 8.dp.toPx(), pivot.y - 11.dp.toPx(), pivot.x, pivot.y)
                close()
            }
            drawPath(
                path = leaf,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFF3A1), Color(0xFFF5B700), Color(0xFFA96500)),
                    start = Offset(pivot.x, pivot.y - 24.dp.toPx()),
                    end = pivot
                )
            )
        }
        // Inner smaller leaf
        rotate(degrees = rot + sign * 22f, pivot = pivot) {
            val leaf = Path().apply {
                moveTo(pivot.x, pivot.y)
                quadraticTo(pivot.x - sign * 8.dp.toPx(), pivot.y - 9.dp.toPx(), pivot.x - sign * 1.dp.toPx(), pivot.y - 19.dp.toPx())
                quadraticTo(pivot.x + sign * 6.dp.toPx(), pivot.y - 9.dp.toPx(), pivot.x, pivot.y)
                close()
            }
            drawPath(
                path = leaf,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFF094), Color(0xFFDF9D00), Color(0xFF9C5D00)),
                    start = Offset(pivot.x, pivot.y - 19.dp.toPx()),
                    end = pivot
                )
            )
        }
    }
}

@Composable
private fun GoldenStarDivider(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.5.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0xFFFFD84D).copy(alpha = 0.85f))
                    )
                )
        )
        Canvas(modifier = Modifier.size(22.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension / 2f
            val innerR = outerR * 0.44f
            val path = Path()
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) outerR else innerR
                val a = Math.toRadians((i * 36 - 90).toDouble())
                val x = cx + (cos(a) * r).toFloat()
                val y = cy + (sin(a) * r).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFFFF8BA), Color(0xFFFFC926), Color(0xFFB56E00))
                )
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.5.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFFFD84D).copy(alpha = 0.85f), Color.Transparent)
                    )
                )
        )
    }
}

@Composable
private fun GlossyStatPillCard(
    label: String,
    value: String,
    valueColor: Color,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.4.dp,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFC4A0FF), Color(0xFF6B32D6), Color(0xFF4C1D95))
            )
        ),
        shadowElevation = 6.dp,
        modifier = modifier.height(74.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF4F22A8).copy(alpha = 0.92f),
                            Color(0xFF2B0E72).copy(alpha = 0.96f),
                            Color(0xFF19074D)
                        )
                    )
                )
        ) {
            // Subtle top glass specular highlight
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 40.dp, bottomEnd = 40.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                icon()
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = label,
                        fontFamily = BodyFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = Color(0xFFE9D5FF),
                        maxLines = 1
                    )
                    Text(
                        text = value,
                        fontFamily = DisplayFontFamily,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = valueColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun GoldCoinsStackIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        fun drawCoin(cx: Float, cy: Float, rx: Float, ry: Float, thick: Float) {
            // Side edge
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF9C5E00), Color(0xFFFFD02C), Color(0xFFC47A00))
                ),
                topLeft = Offset(cx - rx, cy),
                size = Size(rx * 2f, thick),
                cornerRadius = CornerRadius(rx * 0.25f, ry)
            )
            // Bottom rounded edge
            drawOval(
                color = Color(0xFFB56E00),
                topLeft = Offset(cx - rx, cy + thick - ry),
                size = Size(rx * 2f, ry * 2f)
            )
            // Top glossy face
            drawOval(
                brush = Brush.linearGradient(
                    listOf(Color(0xFFFFF8B5), Color(0xFFFFCB1F), Color(0xFFDF9200)),
                    start = Offset(cx - rx, cy - ry),
                    end = Offset(cx + rx, cy + ry)
                ),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2f, ry * 2f)
            )
            // Inner embossed rim
            drawOval(
                color = Color(0xFFCA8100).copy(alpha = 0.65f),
                topLeft = Offset(cx - rx * 0.72f, cy - ry * 0.68f),
                size = Size(rx * 1.44f, ry * 1.36f),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Back stack (3 coins)
        drawCoin(w * 0.40f, h * 0.62f, w * 0.24f, h * 0.085f, h * 0.11f)
        drawCoin(w * 0.40f, h * 0.47f, w * 0.24f, h * 0.085f, h * 0.11f)
        drawCoin(w * 0.40f, h * 0.31f, w * 0.24f, h * 0.085f, h * 0.11f)
        // Front shorter stack (2 coins)
        drawCoin(w * 0.64f, h * 0.70f, w * 0.22f, h * 0.08f, h * 0.10f)
        drawCoin(w * 0.64f, h * 0.56f, w * 0.22f, h * 0.08f, h * 0.10f)
    }
}

@Composable
private fun PurpleDiamondGemIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val topL = Offset(w * 0.26f, h * 0.16f)
        val topR = Offset(w * 0.74f, h * 0.16f)
        val midL = Offset(w * 0.08f, h * 0.42f)
        val midR = Offset(w * 0.92f, h * 0.42f)
        val midCL = Offset(w * 0.34f, h * 0.42f)
        val midCR = Offset(w * 0.66f, h * 0.42f)
        val tip = Offset(w * 0.50f, h * 0.88f)

        // Subtle purple glow behind gem
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFC084FC).copy(alpha = 0.42f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.55f
            ),
            radius = w * 0.55f,
            center = Offset(w * 0.5f, h * 0.5f)
        )

        fun facet(pts: List<Offset>, color: Color) {
            val path = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                pts.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            drawPath(path, color)
        }

        // Top crown facets
        facet(listOf(topL, topR, midCR, midCL), Color(0xFFE0B3FF))
        facet(listOf(topL, midCL, midL), Color(0xFFC084FC))
        facet(listOf(topR, midR, midCR), Color(0xFF9333EA))

        // Lower pavilion facets
        facet(listOf(midL, midCL, tip), Color(0xFF6D28D9))
        facet(listOf(midCL, midCR, tip), Color(0xFFA855F7))
        facet(listOf(midCR, midR, tip), Color(0xFF581C87))

        // Crisp rim highlight
        val outline = Path().apply {
            moveTo(topL.x, topL.y)
            lineTo(topR.x, topR.y)
            lineTo(midR.x, midR.y)
            lineTo(tip.x, tip.y)
            lineTo(midL.x, midL.y)
            close()
        }
        drawPath(outline, Color(0xFFF3E8FF).copy(alpha = 0.72f), style = Stroke(width = 1.dp.toPx()))
    }
}

@Composable
private fun SparkleIconBadge(
    sizeDp: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(sizeDp.dp)) {
        drawFourPointStar(
            center = Offset(size.width / 2f, size.height / 2f),
            radius = size.minDimension / 2f,
            color = color
        )
    }
}

private fun DrawScope.drawFourPointStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner * 0.6f, center.y - inner * 0.6f, center.x + radius, center.y)
        quadraticTo(center.x + inner * 0.6f, center.y + inner * 0.6f, center.x, center.y + radius)
        quadraticTo(center.x - inner * 0.6f, center.y + inner * 0.6f, center.x - radius, center.y)
        quadraticTo(center.x - inner * 0.6f, center.y - inner * 0.6f, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}

package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ClassTransitionRecap
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.PastelTokens
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class RecapParticle(
    val xFraction: Float,
    val yOffset: Float,
    val speed: Float,
    val sizeDp: Float,
    val driftAmplitude: Float,
    val rotationSeed: Float,
    val isCircle: Boolean,
    val color: Color
)

private data class RecapSkillRow(
    val label: String,
    val value: Int,
    val startColor: Color,
    val endColor: Color
)

@Composable
fun ClassTransitionRecapOverlay(
    recap: ClassTransitionRecap,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    var showHeader by remember(recap.timestampMillis) { mutableStateOf(false) }
    var showJourney by remember(recap.timestampMillis) { mutableStateOf(false) }
    var showStats by remember(recap.timestampMillis) { mutableStateOf(false) }
    var showSkills by remember(recap.timestampMillis) { mutableStateOf(false) }
    var showCta by remember(recap.timestampMillis) { mutableStateOf(false) }
    var startCounters by remember(recap.timestampMillis) { mutableStateOf(false) }

    LaunchedEffect(recap.timestampMillis) {
        showHeader = true
        delay(140)
        showJourney = true
        delay(180)
        showStats = true
        startCounters = true
        delay(220)
        showSkills = true
        delay(200)
        showCta = true
    }

    val infiniteTransition = rememberInfiniteTransition(label = "class_recap_ambient")
    val ambientPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_phase"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badge_pulse"
    )
    val arrowNudge by infiniteTransition.animateFloat(
        initialValue = -2f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrow_nudge"
    )

    val particles = remember {
        val palette = listOf(
            Color(0xFFFFD166),
            Color(0xFFFDE047),
            Color(0xFF7DD3FC),
            Color(0xFFF472B6),
            Color(0xFF86EFAC),
            Color(0xFFC4B5FD),
            Color.White
        )
        List(30) { idx ->
            RecapParticle(
                xFraction = ((idx * 37) % 94 + 3) / 100f,
                yOffset = ((idx * 53) % 100) / 100f,
                speed = 0.65f + (idx % 5) * 0.2f,
                sizeDp = 5f + (idx % 4) * 2.5f,
                driftAmplitude = 10f + (idx % 4) * 7f,
                rotationSeed = (idx * 29f) % 360f,
                isCircle = idx % 3 == 0,
                color = palette[idx % palette.size].copy(alpha = if (idx % 2 == 0) 0.72f else 0.48f)
            )
        }
    }

    val animXp by animateIntAsState(
        targetValue = if (startCounters) recap.xpPoints.coerceAtLeast(0) else 0,
        animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
        label = "recap_xp"
    )
    val animCoins by animateIntAsState(
        targetValue = if (startCounters) recap.coins.coerceAtLeast(0) else 0,
        animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
        label = "recap_coins"
    )
    val animStreak by animateIntAsState(
        targetValue = if (startCounters) recap.streakDays.coerceAtLeast(0) else 0,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "recap_streak"
    )
    val animExams by animateIntAsState(
        targetValue = if (startCounters) recap.examsCompleted.coerceAtLeast(0) else 0,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "recap_exams"
    )
    val animAvgExam by animateIntAsState(
        targetValue = if (startCounters) recap.averageExamPercent.coerceIn(0, 100) else 0,
        animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
        label = "recap_avg_exam"
    )

    val skills = remember(recap) {
        listOf(
            RecapSkillRow("Speaking", recap.speakingScore.coerceIn(0, 100), Color(0xFF8B5CF6), Color(0xFF6366F1)),
            RecapSkillRow("Pronunciation", recap.pronunciationScore.coerceIn(0, 100), Color(0xFF38BDF8), Color(0xFF0EA5E9)),
            RecapSkillRow("Fluency", recap.fluencyScore.coerceIn(0, 100), Color(0xFF34D399), Color(0xFF10B981)),
            RecapSkillRow("Grammar", recap.grammarScore.coerceIn(0, 100), Color(0xFFFBBF24), Color(0xFFF59E0B)),
            RecapSkillRow("Vocabulary", recap.vocabularyScore.coerceIn(0, 100), Color(0xFFF472B6), Color(0xFFEC4899))
        )
    }
    val hasAnyPreviousProgress = remember(recap) {
        recap.xpPoints > 0 ||
            recap.coins > 0 ||
            recap.streakDays > 0 ||
            recap.examsCompleted > 0 ||
            recap.speakingScore > 0 ||
            recap.pronunciationScore > 0 ||
            recap.fluencyScore > 0 ||
            recap.grammarScore > 0 ||
            recap.vocabularyScore > 0
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1E134A),
                        Color(0xFF3A1E85),
                        Color(0xFF5D2EC4),
                        Color(0xFF281861)
                    )
                )
            )
            .testTag("class_transition_recap_overlay")
    ) {
        // Ambient radial glows + drifting confetti/sparkle particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFA78BFA).copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.14f),
                    radius = size.width * 0.72f
                ),
                radius = size.width * 0.72f,
                center = Offset(size.width * 0.5f, size.height * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.78f),
                    radius = size.width * 0.55f
                ),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.12f, size.height * 0.78f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF472B6).copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(size.width * 0.90f, size.height * 0.65f),
                    radius = size.width * 0.50f
                ),
                radius = size.width * 0.50f,
                center = Offset(size.width * 0.90f, size.height * 0.65f)
            )

            particles.forEach { p ->
                val progress = (p.yOffset + ambientPhase * p.speed) % 1f
                val y = progress * (size.height + 40.dp.toPx()) - 20.dp.toPx()
                val drift = sin((progress * 2f * PI + p.rotationSeed).toDouble()).toFloat() * p.driftAmplitude.dp.toPx()
                val x = (p.xFraction * size.width) + drift
                val pxSize = p.sizeDp.dp.toPx()
                if (p.isCircle) {
                    drawCircle(
                        color = p.color,
                        radius = pxSize * 0.5f,
                        center = Offset(x, y)
                    )
                } else {
                    rotate(degrees = (ambientPhase * 360f * p.speed + p.rotationSeed) % 360f, pivot = Offset(x, y)) {
                        drawRoundRect(
                            color = p.color,
                            topLeft = Offset(x - pxSize * 0.55f, y - pxSize * 0.30f),
                            size = Size(pxSize * 1.1f, pxSize * 0.60f),
                            cornerRadius = CornerRadius(pxSize * 0.2f, pxSize * 0.2f)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top dismiss bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFFDE047),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "CLASS RECAP",
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .testTag("class_recap_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close class recap",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Hero Medallion + Title
                AnimatedVisibility(
                    visible = showHeader,
                    enter = fadeIn(tween(420)) + scaleIn(
                        initialScale = 0.72f,
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(106.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFFFDE047).copy(alpha = 0.42f),
                                                Color(0xFFA78BFA).copy(alpha = 0.12f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .size(82.dp)
                                    .shadow(
                                        elevation = 16.dp,
                                        shape = CircleShape,
                                        ambientColor = Color(0xFFFBBF24).copy(alpha = 0.55f),
                                        spotColor = Color(0xFFFBBF24).copy(alpha = 0.55f)
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xFFFDE047), Color(0xFFF59E0B), Color(0xFFFB7185))
                                        )
                                    )
                                    .border(3.dp, Color.White.copy(alpha = 0.90f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.School,
                                    contentDescription = "New class milestone",
                                    tint = Color.White,
                                    modifier = Modifier.size(42.dp)
                                )
                            }
                        }

                        Text(
                            text = if (hasAnyPreviousProgress) {
                                "Your ${recap.previousClass} Journey!"
                            } else {
                                "Welcome to ${recap.newClass}!"
                            },
                            fontFamily = DisplayFontFamily,
                            fontSize = 26.sp,
                            lineHeight = 31.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = if (hasAnyPreviousProgress) {
                                "Great work, ${recap.studentName}! Here's a recap of what you achieved before stepping into ${recap.newClass}."
                            } else {
                                "Hi ${recap.studentName}, your class has been updated! Get ready for fresh lessons, games, and speaking challenges."
                            },
                            fontFamily = BodyFontFamily,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }

                // 2. Class Transition Journey Capsule
                AnimatedVisibility(
                    visible = showJourney,
                    enter = fadeIn(tween(380)) + slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "PREVIOUS",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = recap.previousClass,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xFFFDE047), Color(0xFFF59E0B))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Moved to",
                                    tint = Color(0xFF281861),
                                    modifier = Modifier
                                        .size(20.dp)
                                        .padding(start = arrowNudge.coerceAtLeast(0f).dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "NEW CLASS",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp,
                                        color = PastelTokens.RoyalPurple
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = recap.newClass,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PastelTokens.DeepIndigoText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. 2x2 Animated Count-Up Stat Cards
                AnimatedVisibility(
                    visible = showStats,
                    enter = fadeIn(tween(400)) + slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RecapStatTile(
                                icon = Icons.Rounded.Bolt,
                                iconTint = Color(0xFF7C3AED),
                                badgeBg = Color(0xFFEDE9FE),
                                label = "XP Earned",
                                value = "$animXp",
                                subtitle = "Previous class total",
                                modifier = Modifier.weight(1f)
                            )
                            RecapStatTile(
                                icon = Icons.Rounded.MonetizationOn,
                                iconTint = Color(0xFFD97706),
                                badgeBg = Color(0xFFFEF3C7),
                                label = "Coins",
                                value = "$animCoins",
                                subtitle = "Rewards collected",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RecapStatTile(
                                icon = Icons.Rounded.LocalFireDepartment,
                                iconTint = Color(0xFFEA580C),
                                badgeBg = Color(0xFFFFEDD5),
                                label = "Best Streak",
                                value = "${animStreak}d",
                                subtitle = if (recap.streakDays == 1) "Day active" else "Days active",
                                modifier = Modifier.weight(1f)
                            )
                            RecapStatTile(
                                icon = Icons.Rounded.TaskAlt,
                                iconTint = Color(0xFF059669),
                                badgeBg = Color(0xFFD1FAE5),
                                label = "Exams Taken",
                                value = "$animExams",
                                subtitle = if (recap.examsCompleted > 0) "$animAvgExam% avg score" else "Fresh exams ahead",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 4. Skill Mastery Progress Bars
                AnimatedVisibility(
                    visible = showSkills,
                    enter = fadeIn(tween(420)) + slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White.copy(alpha = 0.96f),
                        border = BorderStroke(1.5.dp, Color.White),
                        shadowElevation = 10.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Previous Class Skills",
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PastelTokens.DeepIndigoText
                                    )
                                }

                                if (recap.vocabMastered > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = PastelTokens.TintLavenderBg,
                                        border = BorderStroke(1.dp, PastelTokens.SoftViolet.copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MenuBook,
                                                contentDescription = null,
                                                tint = PastelTokens.RoyalPurple,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "${recap.vocabMastered} words",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PastelTokens.RoyalPurple
                                            )
                                        }
                                    }
                                }
                            }

                            skills.forEachIndexed { idx, skill ->
                                val barFraction by animateFloatAsState(
                                    targetValue = if (showSkills) skill.value / 100f else 0f,
                                    animationSpec = tween(
                                        durationMillis = 850 + idx * 110,
                                        easing = FastOutSlowInEasing
                                    ),
                                    label = "skill_bar_${skill.label}"
                                )
                                val pctDisplay by animateIntAsState(
                                    targetValue = if (showSkills) skill.value else 0,
                                    animationSpec = tween(
                                        durationMillis = 850 + idx * 110,
                                        easing = FastOutSlowInEasing
                                    ),
                                    label = "skill_pct_${skill.label}"
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = skill.label,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PastelTokens.DeepIndigoText
                                        )
                                        Text(
                                            text = "$pctDisplay%",
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = skill.endColor
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0xFFEDE9FE))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(barFraction.coerceIn(0f, 1f))
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(
                                                    Brush.horizontalGradient(
                                                        colors = listOf(skill.startColor, skill.endColor)
                                                    )
                                                )
                                        )
                                    }
                                }
                            }

                            if (!hasAnyPreviousProgress) {
                                Text(
                                    text = "Complete lessons, voice games, and exams in ${recap.newClass} to watch these bars climb!",
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.5.sp,
                                    color = PastelTokens.MidVioletText,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }

                // 5. Primary CTA
                AnimatedVisibility(
                    visible = showCta,
                    enter = fadeIn(tween(360)) + slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .shadow(
                                    elevation = 14.dp,
                                    shape = RoundedCornerShape(50),
                                    ambientColor = Color(0xFFFDE047).copy(alpha = 0.45f),
                                    spotColor = Color(0xFFF59E0B).copy(alpha = 0.45f)
                                )
                                .testTag("class_recap_start_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xFFFDE047),
                                                Color(0xFFF59E0B)
                                            )
                                        )
                                    )
                                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(50)),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                ) {
                                    Text(
                                        text = "Start ${recap.newClass}",
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 16.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF281861),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = Color(0xFF281861),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Fresh progress starts now for ${recap.newClass}. You've got this!",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapStatTile(
    icon: ImageVector,
    iconTint: Color,
    badgeBg: Color,
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = 0.96f),
        border = BorderStroke(1.2.dp, Color.White),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = label,
                    fontFamily = BodyFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = PastelTokens.MidVioletText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                fontFamily = DisplayFontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PastelTokens.DeepIndigoText
            )
            Text(
                text = subtitle,
                fontFamily = BodyFontFamily,
                fontSize = 10.5.sp,
                color = PastelTokens.MidVioletText.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

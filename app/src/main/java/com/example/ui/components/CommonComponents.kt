package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.Role
import com.example.data.model.SpeakingEvaluation
import com.example.service.SpeechState
import com.example.ui.theme.*

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(PastelTokens.PrimaryPurpleVerticalGrad)
        )
        Text(
            text = title,
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 17.sp,
            letterSpacing = (-0.2).sp,
            color = PastelTokens.DeepIndigoText
        )
    }
}

@Composable
fun AppTopBar(
    role: Role,
    streak: Int,
    xp: Int,
    coins: Int,
    onRoleClick: () -> Unit,
    onCloudClick: () -> Unit,
    isCloudConnected: Boolean,
    onLogoutClick: () -> Unit,
    onAdminCredentialsClick: () -> Unit = {},
    isAdminSession: Boolean = false,
    onReturnToAdminClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isPillTopBar = role == Role.ADMIN || role == Role.TEACHER
    Surface(
        color = Color.White.copy(alpha = 0.94f),
        shape = if (isPillTopBar) RoundedCornerShape(24.dp) else RoundedCornerShape(0.dp),
        tonalElevation = 0.dp,
        shadowElevation = if (isPillTopBar) 10.dp else 4.dp,
        border = BorderStroke(
            1.4.dp,
            PastelTokens.CardBorderStrong
        ),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .then(if (isPillTopBar) Modifier.padding(horizontal = 12.dp, vertical = 6.dp) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // App Branding
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.testTag("app_branding_header")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(PastelTokens.PrimaryPurpleVerticalGrad)
                        .border(1.4.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "S",
                        fontFamily = DisplayFontFamily,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                }
                Column {
                    Text(
                        text = "Speakly",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        letterSpacing = (-0.3).sp,
                        color = PastelTokens.DeepIndigoText
                    )
                    Text(
                        text = when (role) {
                            Role.STUDENT -> "Student Studio"
                            Role.TEACHER -> "Faculty Console"
                            Role.ADMIN -> "Admin Control"
                        },
                        fontFamily = BodyFontFamily,
                        fontSize = 10.5.sp,
                        color = PastelTokens.MidVioletText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Divider for Admin & Teacher
            if (isPillTopBar) {
                Box(
                    modifier = Modifier
                        .height(26.dp)
                        .width(1.2.dp)
                        .background(PastelTokens.CardBorderStrong.copy(alpha = 0.85f))
                )
            }

            // Stat pills & Role switcher button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (role == Role.STUDENT) {
                    // Streak Pill
                    StatPill(
                        emoji = "🔥",
                        value = "$streak",
                        bgColor = PastelTokens.TintPeachBg,
                        textColor = PastelTokens.SunnyOrange,
                        testTag = "streak_pill"
                    )

                    // XP Pill
                    StatPill(
                        emoji = "⚡",
                        value = "$xp",
                        bgColor = PastelTokens.TintLavenderBg,
                        textColor = PastelTokens.RoyalPurple,
                        testTag = "xp_pill"
                    )

                    // Coins Pill
                    StatPill(
                        emoji = "🪙",
                        value = "$coins",
                        bgColor = Color(0xFFFFF7D6),
                        textColor = Color(0xFFB45309),
                        testTag = "coins_pill"
                    )
                }

                // Supabase Cloud DB Sync Icon Button
                if (role == Role.ADMIN) {
                    Surface(
                        shape = CircleShape,
                        color = if (isCloudConnected) PastelTokens.TintGreenBg else PastelTokens.TintLavenderBg,
                        border = BorderStroke(
                            1.2.dp,
                            if (isCloudConnected) PastelTokens.MintGreenDeep.copy(alpha = 0.65f) else PastelTokens.CardBorderStrong
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("cloud_connect_button")
                            .clip(CircleShape)
                            .clickable { onCloudClick() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isCloudConnected) Icons.Filled.CloudDone else Icons.Rounded.CloudQueue,
                                contentDescription = "Cloud Database Sync",
                                modifier = Modifier.size(18.dp),
                                tint = if (isCloudConnected) PastelTokens.MintGreenDeep else PastelTokens.RoyalPurple
                            )
                        }
                    }

                    // Admin Credentials Icon Button
                    Surface(
                        shape = CircleShape,
                        color = PastelTokens.TintCyanBg,
                        border = BorderStroke(1.2.dp, Color(0xFF0891B2).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("admin_credentials_header_btn")
                            .clip(CircleShape)
                            .clickable { onAdminCredentialsClick() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = "Manage Admin Credentials",
                                modifier = Modifier.size(17.dp),
                                tint = Color(0xFF0E7490)
                            )
                        }
                    }
                }

                // Switch Role Pill
                val (roleGradient, roleBorderColor, roleEmoji) = when (role) {
                    Role.ADMIN -> Triple(
                        Brush.horizontalGradient(listOf(Color(0xFF9333EA), Color(0xFF6B21E8))),
                        Color(0xFFDDD6FE),
                        "👑"
                    )
                    Role.TEACHER -> Triple(
                        Brush.horizontalGradient(listOf(Color(0xFFEC4899), Color(0xFF9333EA))),
                        Color(0xFFFCE7F3),
                        "👩‍🏫"
                    )
                    Role.STUDENT -> Triple(
                        Brush.horizontalGradient(listOf(Color(0xFF29A9FF), Color(0xFF6B21E8))),
                        Color(0xFFBFDBFE),
                        "🎓"
                    )
                }
                // Quick return to Admin panel if switched from Admin
                if (isAdminSession && role != Role.ADMIN) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = PastelTokens.SunnyGold,
                        border = BorderStroke(1.2.dp, Color.White),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("topbar_back_to_admin_button")
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onReturnToAdminClick?.invoke() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Return to Admin Panel",
                                modifier = Modifier.size(13.dp),
                                tint = PastelTokens.DeepIndigoText
                            )
                            Text(
                                text = "Admin",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.2.dp, roleBorderColor),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("role_switch_button")
                        .clip(RoundedCornerShape(20.dp))
                        .background(roleGradient)
                        .clickable { onRoleClick() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(roleEmoji, fontSize = 11.5.sp)
                        Text(
                            text = role.name,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Soft Pink Logout Button matching Student Profile
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, PastelTokens.SoftCoral.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .testTag("app_bar_logout_button")
                        .clip(CircleShape)
                        .background(PastelTokens.LogoutPinkGrad)
                        .clickable { onLogoutClick() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Logout,
                            contentDescription = "Log Out",
                            tint = Color(0xFFBE123C),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatPill(
    emoji: String,
    value: String,
    bgColor: Color,
    textColor: Color,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.5f)),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(emoji, fontSize = 14.sp)
            Text(
                value,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textColor
            )
        }
    }
}

@Composable
fun MicrophoneButton(
    speechState: SpeechState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onSimulate: (String) -> Unit,
    samplePrompt: String? = null,
    modifier: Modifier = Modifier
) {
    val isListening = speechState is SpeechState.Listening

    // Pulsing animation when recording
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.18f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(80.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    if (isListening)
                        Brush.radialGradient(listOf(CoralAccent, OrangeVibrant))
                    else
                        Brush.radialGradient(listOf(RoyalBlue, RoyalBlueDark))
                )
                .clickable {
                    if (isListening) onStop() else onStart()
                }
                .testTag("microphone_button")
        ) {
            Icon(
                imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = if (isListening) "Stop Recording" else "Start Speaking",
                tint = Color.White,
                modifier = Modifier.size(36.dp)
            )
        }

        Text(
            text = when (speechState) {
                is SpeechState.Idle -> "Tap to Speak"
                is SpeechState.Listening -> "Listening... Speak clearly"
                is SpeechState.Processing -> "Evaluating speech..."
                is SpeechState.Success -> "Voice captured!"
                is SpeechState.Error -> speechState.message
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (speechState is SpeechState.Listening) CoralAccent else MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Quick Simulated Voice Button (for rapid test / emulator without audio mic)
        samplePrompt?.let { sample ->
            TextButton(
                onClick = { onSimulate(sample) },
                modifier = Modifier.testTag("simulate_speech_button")
            ) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Test with Sample Voice", fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun SpeakingEvaluationCard(
    evaluation: SpeakingEvaluation,
    onAudioPlayExpected: (() -> Unit)? = null,
    onAudioPlayAiResponse: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF0F172A).copy(alpha = 0.95f)
        ),
        border = BorderStroke(
            1.5.dp,
            if (evaluation.isAiEvaluated) Color(0xFF38BDF8) else Color(0xFF6366F1).copy(alpha = 0.7f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("speaking_evaluation_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // AI Evaluation Tag / Mode Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (evaluation.isAiEvaluated) Color(0xFF0369A1).copy(alpha = 0.4f) else Color(0xFF334155).copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, if (evaluation.isAiEvaluated) Color(0xFF38BDF8) else Color(0xFF64748B))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(if (evaluation.isAiEvaluated) "✨" else "📱", fontSize = 11.sp)
                        Text(
                            text = if (evaluation.isAiEvaluated) "Gemini AI Live Evaluation (${evaluation.aiModelUsed})" else "On-Device Smart Evaluation",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (evaluation.isAiEvaluated) Color(0xFF7DD3FC) else Color(0xFFCBD5E1)
                        )
                    }
                }

                if (evaluation.cefrLevel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF4C1D95).copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, Color(0xFFA78BFA))
                    ) {
                        Text(
                            text = "CEFR ${evaluation.cefrLevel}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFDDD6FE),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Header with score badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    if (evaluation.overallScore >= 80)
                                        listOf(Color(0xFF10B981), Color(0xFF059669))
                                    else if (evaluation.overallScore >= 60)
                                        listOf(Color(0xFFF59E0B), Color(0xFFD97706))
                                    else
                                        listOf(Color(0xFFEF4444), Color(0xFFDC2626))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${evaluation.overallScore}%",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                    }
                    Column {
                        Text(
                            "Speaking Assessment",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                        Text(
                            if (evaluation.overallScore >= 85) "Excellent Fluency!" else if (evaluation.overallScore >= 70) "Good Effort, Keep Practicing!" else "Needs More Practice",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }

                if (onAudioPlayExpected != null) {
                    IconButton(
                        onClick = onAudioPlayExpected,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E3A8A))
                            .testTag("play_expected_audio_button")
                    ) {
                        Icon(
                            Icons.Rounded.VolumeUp,
                            contentDescription = "Listen to Native Audio",
                            tint = Color(0xFF60A5FA),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Sub-scores row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ScoreChip("Pronunciation", evaluation.pronunciationScore)
                ScoreChip("Fluency", evaluation.fluencyScore)
                ScoreChip("Grammar", evaluation.grammarScore)
                ScoreChip("Vocabulary", evaluation.vocabularyScore)
            }

            HorizontalDivider(color = Color(0xFF334155))

            // What you said
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("What we heard:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                Text(
                    "\"${evaluation.spokenText}\"",
                    fontSize = 13.5.sp,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    color = Color.White
                )
            }

            // Nova Conversational Response (if present)
            if (!evaluation.aiCoachResponse.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF1E1B4B).copy(alpha = 0.9f),
                    border = BorderStroke(1.2.dp, Color(0xFF818CF8)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("🤖", fontSize = 18.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Nova's Conversational Reply:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = Color(0xFFC084FC)
                            )
                            Text(
                                "\"${evaluation.aiCoachResponse}\"",
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }
                        if (onAudioPlayAiResponse != null) {
                            IconButton(
                                onClick = { onAudioPlayAiResponse(evaluation.aiCoachResponse) },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4338CA))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "Listen to Nova Reply",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Coach Feedback & Recommendation
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0F1E42),
                border = BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text("💡", fontSize = 16.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Nova AI Feedback:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF60A5FA)
                        )
                        Text(
                            evaluation.feedback,
                            fontSize = 12.sp,
                            color = Color(0xFFE2E8F0)
                        )
                        if (evaluation.suggestedImprovement.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "Tip: ${evaluation.suggestedImprovement}",
                                fontSize = 11.5.sp,
                                color = Color(0xFFFDE047)
                            )
                        }
                    }
                }
            }

            // Tricky words detected for practice
            if (evaluation.detectedWeakWords.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Words to Practice Pronouncing:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFCBD5E1)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        evaluation.detectedWeakWords.forEach { word ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF334155),
                                border = BorderStroke(1.dp, Color(0xFF64748B))
                            ) {
                                Text(
                                    text = word,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF1F5F9),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScoreChip(label: String, score: Int) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            "$score%",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = when {
                score >= 85 -> EmeraldSuccess
                score >= 70 -> RoyalBlue
                else -> OrangeVibrant
            }
        )
        Text(
            label,
            fontSize = 10.sp,
            color = MutedGray
        )
    }
}

@Composable
fun AdminPreviewBanner(
    currentRole: Role,
    onBackToAdminClick: () -> Unit,
    onSwitchRoleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.95f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.5.dp, PastelTokens.CardBorderStrong),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("admin_preview_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(PastelTokens.SunnyGold, PastelTokens.SunnyOrange)))
                        .border(1.4.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("👑", fontSize = 16.sp)
                }
                Column {
                    Text(
                        text = "Admin Session",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = PastelTokens.DeepIndigoText
                    )
                    Text(
                        text = "Viewing as ${currentRole.name.lowercase().replaceFirstChar { it.uppercase() }}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = PastelTokens.MidVioletText
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Switch role
                IconButton(
                    onClick = onSwitchRoleClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(PastelTokens.TintLavenderBg)
                ) {
                    Icon(
                        Icons.Rounded.SwapHoriz,
                        contentDescription = "Switch Role",
                        tint = PastelTokens.RoyalPurple,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Return to Admin Panel
                Button(
                    onClick = onBackToAdminClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PastelTokens.RoyalPurple,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("banner_back_to_admin_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = Color.White
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Back to Admin",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun RoleSwitcherDialog(
    currentRole: Role,
    onRoleSelected: (Role) -> Unit,
    onDismiss: () -> Unit,
    onVerifyPin: (Role, String) -> Boolean = { _, _ -> true },
    onLogoutClick: (() -> Unit)? = null,
    isAdminSession: Boolean = false
) {
    var pendingRole by remember { mutableStateOf<Role?>(null) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    if (pendingRole != null) {
        val target = pendingRole!!
        AlertDialog(
            onDismissRequest = {
                pendingRole = null
                pinInput = ""
                pinError = false
            },
            containerColor = Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (target == Role.ADMIN) "🛡️" else "👩‍🏫", fontSize = 22.sp)
                    Text("Staff Verification", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = PastelTokens.DeepIndigoText)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter the security PIN or password to unlock the ${target.name.lowercase().replaceFirstChar { it.uppercase() }} Portal:",
                        fontSize = 13.sp,
                        color = PastelTokens.MidVioletText
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            pinInput = it
                            pinError = false
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp),
                        label = { Text("Security PIN", color = PastelTokens.MidVioletText) },
                        placeholder = { Text("Enter security PIN", color = PastelTokens.MutedLavenderText) },
                        visualTransformation = PasswordVisualTransformation(),
                        isError = pinError,
                        supportingText = if (pinError) {
                            { Text("Incorrect PIN. Access denied.", color = PastelTokens.SoftRed) }
                        } else null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple,
                            focusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.4f),
                            unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.25f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onVerifyPin(target, pinInput)) {
                            onRoleSelected(target)
                            pendingRole = null
                            pinInput = ""
                            pinError = false
                        } else {
                            pinError = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PastelTokens.RoyalPurple,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Unlock & Switch", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingRole = null
                    pinInput = ""
                    pinError = false
                }) {
                    Text("Cancel", color = PastelTokens.MidVioletText, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                "Select User Persona",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = PastelTokens.DeepIndigoText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Switch between the available portals of Speakly:",
                    fontSize = 13.sp,
                    color = PastelTokens.MidVioletText
                )

                RoleSelectionItem(
                    title = "Student Portal",
                    subtitle = "Alex Morgan • Level A2 • 7-day streak",
                    emoji = "🦉",
                    isSelected = currentRole == Role.STUDENT,
                    onClick = { onRoleSelected(Role.STUDENT) }
                )

                RoleSelectionItem(
                    title = if (currentRole == Role.ADMIN || isAdminSession) "Teacher Portal (Direct Access • No PIN)" else "Teacher Portal (Protected)",
                    subtitle = if (currentRole == Role.ADMIN || isAdminSession) "Instant switch to faculty workspace without security PIN" else "Prof. Eleanor Vance • Classes 9 & 10 • Faculty Verification",
                    emoji = "👩‍🏫",
                    isSelected = currentRole == Role.TEACHER,
                    onClick = {
                        if (currentRole == Role.TEACHER) {
                            onDismiss()
                        } else if (currentRole == Role.ADMIN || isAdminSession) {
                            // Admin can switch to Teacher panel without security PIN
                            onRoleSelected(Role.TEACHER)
                            onDismiss()
                        } else {
                            pendingRole = Role.TEACHER
                        }
                    }
                )

                RoleSelectionItem(
                    title = if (isAdminSession) "Admin Portal (Direct Access • No PIN)" else "Admin Portal (Protected)",
                    subtitle = if (isAdminSession) "Dean Arthur Pendelton • Instant return to institutional controls" else "Dean Arthur Pendelton • Institutional Controls • Admin Verification",
                    emoji = "🛡️",
                    isSelected = currentRole == Role.ADMIN,
                    onClick = {
                        if (currentRole == Role.ADMIN) {
                            onDismiss()
                        } else if (isAdminSession) {
                            // Admin returning to Admin panel without security PIN!
                            onRoleSelected(Role.ADMIN)
                            onDismiss()
                        } else {
                            pendingRole = Role.ADMIN
                        }
                    }
                )

                if (onLogoutClick != null) {
                    HorizontalDivider(
                        color = PastelTokens.CardBorder,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    OutlinedButton(
                        onClick = onLogoutClick,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, PastelTokens.SoftCoral.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFFFFF1F2),
                            contentColor = Color(0xFFBE123C)
                        )
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFBE123C))
                        Spacer(Modifier.width(6.dp))
                        Text("Log Out & Go to Login Screen", fontSize = 12.sp, color = Color(0xFFBE123C), fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun RoleSelectionItem(
    title: String,
    subtitle: String,
    emoji: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) PastelTokens.TintLavenderBg else Color(0xFFFAF7FF),
        border = BorderStroke(
            width = if (isSelected) 1.8.dp else 1.2.dp,
            color = if (isSelected) PastelTokens.RoyalPurple else PastelTokens.CardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) Color.White else PastelTokens.TintLavenderBg.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, fontSize = 20.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = PastelTokens.DeepIndigoText)
                Text(subtitle, fontSize = 11.sp, color = PastelTokens.MidVioletText)
            }
            if (isSelected) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = PastelTokens.RoyalPurple,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun CelebrationDialog(
    xp: Int,
    coins: Int,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            // Main glowing purple-indigo glassmorphic card pushed down so the trophy overlaps the top edge
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    width = 1.dp,
                    brush = LiquidGlassBorderBrush
                ),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 72.dp)
                    .testTag("celebration_dialog_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF4C1D95),
                                    Color(0xFF2E1065),
                                    Color(0xFF1E1348),
                                    Color(0xFF2A1463)
                                )
                            )
                        )
                ) {
                    // Ambient radial glow, diagonal light streaks, and sparkle accents
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val w = size.width
                        val h = size.height

                        // Warm top radial glow directly behind trophy pedestal
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFD946EF).copy(alpha = 0.36f),
                                    Color(0xFF8B5CF6).copy(alpha = 0.20f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.5f, h * 0.08f),
                                radius = w * 0.58f
                            ),
                            center = Offset(w * 0.5f, h * 0.08f),
                            radius = w * 0.58f
                        )

                        // Bottom neon pink/violet ambient floor glow behind button
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFEC4899).copy(alpha = 0.30f),
                                    Color(0xFF6366F1).copy(alpha = 0.16f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.38f, h * 0.94f),
                                radius = w * 0.55f
                            ),
                            center = Offset(w * 0.38f, h * 0.94f),
                            radius = w * 0.55f
                        )

                        // Subtle translucent curved diagonal sheen wave
                        val sheenPath = Path().apply {
                            moveTo(0f, h * 0.24f)
                            quadraticTo(w * 0.28f, h * 0.04f, w * 0.56f, h * 0.18f)
                            quadraticTo(w * 0.80f, h * 0.29f, w, h * 0.08f)
                            lineTo(w, 0f)
                            lineTo(0f, 0f)
                            close()
                        }
                        drawPath(
                            path = sheenPath,
                            color = Color.White.copy(alpha = 0.04f)
                        )

                        // Tiny 4-point sparkle stars
                        fun drawSparkle(cx: Float, cy: Float, r: Float, color: Color) {
                            val p = Path().apply {
                                moveTo(cx, cy - r)
                                quadraticTo(cx, cy, cx + r, cy)
                                quadraticTo(cx, cy, cx, cy + r)
                                quadraticTo(cx, cy, cx - r, cy)
                                quadraticTo(cx, cy, cx, cy - r)
                                close()
                            }
                            drawPath(p, color = color)
                        }
                        drawSparkle(w * 0.12f, h * 0.21f, 9f, Color.White.copy(alpha = 0.72f))
                        drawSparkle(w * 0.84f, h * 0.24f, 11f, Color(0xFFF5D0FE).copy(alpha = 0.78f))
                        drawSparkle(w * 0.90f, h * 0.12f, 6f, Color.White.copy(alpha = 0.55f))
                    }

                    // Top-right frosted circular close button
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .testTag("celebration_close_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 74.dp, bottom = 22.dp)
                    ) {
                        // Glossy capsule headline pill
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF581C87).copy(alpha = 0.65f),
                                            Color(0xFF6D28D9).copy(alpha = 0.55f),
                                            Color(0xFF581C87).copy(alpha = 0.65f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.4.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.55f),
                                            Color(0xFFD8B4FE).copy(alpha = 0.70f),
                                            Color.White.copy(alpha = 0.45f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(50)
                                )
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = Color.White)) {
                                        append("Challenge ")
                                    }
                                    withStyle(SpanStyle(color = Color(0xFFE879F9))) {
                                        append("Completed!")
                                    }
                                },
                                fontWeight = FontWeight.Black,
                                fontSize = 23.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }

                        // Curved neon pink accent underline swoosh beneath title
                        Canvas(
                            modifier = Modifier
                                .width(136.dp)
                                .height(10.dp)
                                .offset(x = 34.dp, y = (-5).dp)
                        ) {
                            val p = Path().apply {
                                moveTo(0f, size.height * 0.85f)
                                quadraticTo(size.width * 0.5f, 0f, size.width, size.height * 0.35f)
                            }
                            drawPath(
                                path = p,
                                brush = Brush.horizontalGradient(
                                    listOf(Color(0xFFF472B6), Color(0xFFE879F9), Color(0xFFC084FC))
                                ),
                                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        // Subtitle flanked by tilted magenta burst rays
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Canvas(modifier = Modifier.size(width = 18.dp, height = 34.dp)) {
                                drawLine(
                                    color = Color(0xFFE879F9),
                                    start = Offset(2f, 2f),
                                    end = Offset(size.width - 2f, size.height * 0.32f),
                                    strokeWidth = 3.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color(0xFFE879F9),
                                    start = Offset(0f, size.height * 0.86f),
                                    end = Offset(size.width - 2f, size.height * 0.62f),
                                    strokeWidth = 3.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "You demonstrated great spoken English\nfluency and accuracy!",
                                textAlign = TextAlign.Center,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFF1F5F9),
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(10.dp))
                            Canvas(modifier = Modifier.size(width = 18.dp, height = 34.dp)) {
                                drawLine(
                                    color = Color(0xFFE879F9),
                                    start = Offset(size.width - 2f, 2f),
                                    end = Offset(2f, size.height * 0.32f),
                                    strokeWidth = 3.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color(0xFFE879F9),
                                    start = Offset(size.width, size.height * 0.86f),
                                    end = Offset(2f, size.height * 0.62f),
                                    strokeWidth = 3.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        // Two glowing side-by-side reward cards (XP & Coins)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // XP Reward Card
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.Transparent,
                                border = BorderStroke(
                                    width = 1.4.dp,
                                    brush = Brush.linearGradient(
                                        listOf(Color(0xFFE9D5FF), Color(0xFFA855F7), Color(0xFF7C3AED))
                                    )
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reward_xp")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color(0xFF6D28D9).copy(alpha = 0.90f),
                                                    Color(0xFF4C1D95).copy(alpha = 0.95f)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(text = "⚡", fontSize = 26.sp)
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = "+$xp XP",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 18.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = "Experience Points",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFE9D5FF),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            // Coins Reward Card
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.Transparent,
                                border = BorderStroke(
                                    width = 1.4.dp,
                                    brush = Brush.linearGradient(
                                        listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFD97706))
                                    )
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reward_coins")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color(0xFF926A26).copy(alpha = 0.92f),
                                                    Color(0xFF634218).copy(alpha = 0.96f)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Glossy golden star coin emblem
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFFFEF08A), Color(0xFFF59E0B))
                                                )
                                            )
                                            .border(1.4.dp, Color(0xFFFFFBEB), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFFEF9C3),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = "+$coins Coins",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 18.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = "Reward Coins",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFFEF08A),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(22.dp))

                        // Full-width vibrant pink-to-blue gradient CTA pill button
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .height(54.dp)
                                .border(
                                    width = 1.4.dp,
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFFFCE7F3),
                                            Color(0xFFDDD6FE),
                                            Color(0xFFBAE6FD)
                                        )
                                    ),
                                    shape = RoundedCornerShape(50)
                                )
                                .testTag("celebration_continue_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFFF472B6),
                                                Color(0xFFA855F7),
                                                Color(0xFF6366F1),
                                                Color(0xFF4F46E5)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Continue Learning!",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 17.sp,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Warm sunlit glow directly behind the floating golden trophy
            Canvas(
                modifier = Modifier
                    .size(width = 250.dp, height = 148.dp)
                    .align(Alignment.TopCenter)
            ) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFDE047).copy(alpha = 0.42f),
                            Color(0xFFA855F7).copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.52f),
                        radius = size.width * 0.44f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.52f),
                    radius = size.width * 0.44f
                )
            }

            // Floating 3D Golden Trophy + Laurel Wreaths + Purple Ribbon + Confetti
            Image(
                painter = painterResource(id = R.drawable.img_celebration_trophy_v2),
                contentDescription = "Golden celebration trophy",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(268.dp)
                    .height(146.dp)
                    .align(Alignment.TopCenter)
            )
        }
    }
}

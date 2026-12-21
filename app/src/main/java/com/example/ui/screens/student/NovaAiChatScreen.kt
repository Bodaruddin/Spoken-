package com.example.ui.screens.student

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.SpeakingEvaluation
import com.example.data.model.SpeakingPrompt
import com.example.service.SpeechState
import com.example.ui.MainViewModel
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.PastelGlassCard
import com.example.ui.theme.PastelTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * NovaAiChatScreen
 *
 * Pixel-perfect implementation matching the user-provided screenshot:
 * 1. Deep midnight purple background with warm horizon glow.
 * 2. Top bar: Back arrow, Nova Avatar, "Nova AI Chat" / "English Speaking Practice", Flame Streak badge (🔥 0).
 * 3. Search & Filter Bar: "Search lessons, topics or practice..." with circular purple gradient filter button.
 * 4. Lesson Banner Card: "Learn: Time Words (In, On, At)", "Practice real conversations with AI", Target bullseye button.
 * 5. Question Progress Indicator: "Question 1 of 5", 5-segment glowing purple progress bar, "20%" badge.
 * 6. Chat Bubbles:
 *    - Nova Greeting with robot avatar
 *    - Nova Question with robot avatar + "Tap to listen" audio player & waveform visualizer
 *    - Student responses with CEFR score badges
 * 7. Glowing Pulsating Microphone: Waveform lines on left/right, multi-ring neon aura, "Tap to speak".
 * 8. Bottom Search Input Bar: "Search here..." with send button.
 * 9. Action Buttons: 💡 Hint, 📖 Examples, 🔤 Translate, 🔄 Next.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NovaAiChatScreen(
    viewModel: MainViewModel,
    speechState: SpeechState,
    evaluation: SpeakingEvaluation?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val studentProfile by viewModel.studentProfile.collectAsState()
    val allTopics by viewModel.speakingPrompts.collectAsState()
    val activeTopic by viewModel.activeConversationTopic.collectAsState()
    val isAiEvaluating by viewModel.isAiEvaluating.collectAsState()

    // Handle system back navigation
    BackHandler {
        onBack()
    }

    // Audio recording permission launcher
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startSpeakingPractice()
        } else {
            Toast.makeText(context, "Microphone permission is needed to speak with Nova", Toast.LENGTH_SHORT).show()
        }
    }

    // Always resolve the freshest SpeakingPrompt from allTopics matching activeTopic.id
    val currentTopic = remember(activeTopic, allTopics) {
        val targetId = activeTopic?.id ?: allTopics.firstOrNull()?.id
        allTopics.firstOrNull { it.id == targetId }
            ?: activeTopic
            ?: allTopics.firstOrNull()
            ?: SpeakingPrompt(
                id = "topic_time_words",
                title = "Time Words (In, On, At)",
                category = "Grammar & Speaking",
                question = "When do you usually go to school?",
                followUpTip = "Practice using time prepositions: 'at 8 o'clock', 'in the morning', or 'on weekdays'.",
                recommendedKeywords = listOf("in the morning", "at 8:00 AM", "on weekdays", "usually", "schedule"),
                minSpeakingSeconds = 20,
                emoji = "🕒",
                difficultyLevel = "Beginner",
                createdBy = "Faculty"
            )
    }

    val chatMessages by viewModel.novaChatMessages.collectAsState()
    val turnCount by viewModel.novaTurnCount.collectAsState()
    val currentHint by viewModel.novaCurrentHint.collectAsState()
    val currentExamples by viewModel.novaCurrentExamples.collectAsState()

    // Load or restore persistent conversation session for this student and topic
    LaunchedEffect(currentTopic.id, currentTopic.title, currentTopic.question) {
        viewModel.loadNovaSession(currentTopic)
    }

    // Modals state
    var showHintDialog by remember { mutableStateOf(false) }
    var showExamplesDialog by remember { mutableStateOf(false) }
    var showTranslateDialog by remember { mutableStateOf(false) }
    var showRestartConfirmDialog by remember { mutableStateOf(false) }
    var showTopicPickerDialog by remember { mutableStateOf(false) }
    var showTopicFilterSheet by remember { mutableStateOf(false) }
    var showVoiceStudio by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var bottomInputText by remember { mutableStateOf("") }
    val isTtsEngineSpeaking by viewModel.ttsManager.isSpeaking.collectAsState()
    val selectedPersona by viewModel.novaVoicePersona.collectAsState()
    val selectedSpeed by viewModel.voiceSpeedPreset.collectAsState()
    val activeVoiceLabel by viewModel.activeVoiceLabel.collectAsState()
    val voiceReplyEnabled by viewModel.aiVoiceReplyEnabled.collectAsState()
    val cloudHumanVoiceEnabled by viewModel.cloudHumanVoiceEnabled.collectAsState()
    var manualTtsPlaying by remember { mutableStateOf(false) }
    val isTtsPlaying = isTtsEngineSpeaking || manualTtsPlaying

    val listState = rememberLazyListState()

    // Auto-scroll chat to latest message or Nova thinking indicator
    LaunchedEffect(chatMessages.size, isAiEvaluating) {
        val lastIndex = if (isAiEvaluating) chatMessages.size else chatMessages.size - 1
        if (lastIndex >= 0) {
            listState.animateScrollToItem(lastIndex)
        }
    }

    // Surface voice recognition errors cleanly without stalling
    LaunchedEffect(speechState) {
        if (speechState is SpeechState.Error) {
            Toast.makeText(context, speechState.message, Toast.LENGTH_SHORT).show()
            viewModel.speechManager.reset()
        }
    }

    // Pulsing animation for microphone button
    val isListening = speechState is SpeechState.Listening
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.22f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isListening) 700 else 1800, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val auraAlpha by infiniteTransition.animateFloat(
        initialValue = if (isListening) 0.6f else 0.25f,
        targetValue = if (isListening) 0.95f else 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isListening) 700 else 1800, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_alpha"
    )

    // Dreamy bright pastel orchid-lavender-to-white silk wave background matching screenshot
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFFA666FF),
                        Color(0xFFCDA0FF),
                        Color(0xFFEDD9FF),
                        Color(0xFFF6ECFF),
                        Color(0xFFE7CEFF)
                    )
                )
            )
            .testTag("nova_ai_chat_screen")
    ) {
        // Sweeping translucent lavender/pink silk light waves
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val upperWave = Path().apply {
                moveTo(0f, h * 0.24f)
                cubicTo(w * 0.30f, h * 0.14f, w * 0.72f, h * 0.30f, w, h * 0.16f)
                lineTo(w, h * 0.42f)
                cubicTo(w * 0.65f, h * 0.50f, w * 0.32f, h * 0.34f, 0f, h * 0.46f)
                close()
            }
            drawPath(
                path = upperWave,
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFFFFFFFF).copy(alpha = 0.26f),
                        Color(0xFFFCE7F3).copy(alpha = 0.34f),
                        Color(0xFFFFFFFF).copy(alpha = 0.20f)
                    )
                )
            )
            val lowerWave = Path().apply {
                moveTo(0f, h * 0.66f)
                cubicTo(w * 0.38f, h * 0.54f, w * 0.68f, h * 0.74f, w, h * 0.62f)
                lineTo(w, h * 0.88f)
                cubicTo(w * 0.62f, h * 0.96f, w * 0.30f, h * 0.80f, 0f, h * 0.90f)
                close()
            }
            drawPath(
                path = lowerWave,
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFFF9A8D4).copy(alpha = 0.28f),
                        Color(0xFFFFFFFF).copy(alpha = 0.36f),
                        Color(0xFFD8B4FE).copy(alpha = 0.28f)
                    )
                )
            )
            // Subtle dreamy sparkle dots
            drawCircle(Color.White.copy(alpha = 0.65f), radius = 3.dp.toPx(), center = Offset(w * 0.12f, h * 0.56f))
            drawCircle(Color.White.copy(alpha = 0.70f), radius = 2.5.dp.toPx(), center = Offset(w * 0.88f, h * 0.54f))
            drawCircle(Color.White.copy(alpha = 0.55f), radius = 2.dp.toPx(), center = Offset(w * 0.92f, h * 0.66f))
            drawCircle(Color.White.copy(alpha = 0.60f), radius = 2.2.dp.toPx(), center = Offset(w * 0.08f, h * 0.68f))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(6.dp))

            // =========================================================================
            // 1. TOP HEADER BAR matching pastel Nova AI • Speak screenshot
            // =========================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Glossy circular purple Back Button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = CircleShape,
                            ambientColor = Color(0xFF6B21E8).copy(alpha = 0.45f),
                            spotColor = Color(0xFF6B21E8).copy(alpha = 0.45f)
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFFA855F7), Color(0xFF6B21E8))
                            )
                        )
                        .border(1.8.dp, Color.White.copy(alpha = 0.82f), CircleShape)
                        .clickable { onBack() }
                        .testTag("nova_chat_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Owl Mascot Avatar with glowing lavender/white ring
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(50.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = Color(0xFF7C3AED).copy(alpha = 0.4f),
                            spotColor = Color(0xFF7C3AED).copy(alpha = 0.4f)
                        )
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color(0xFFC4B5FD), CircleShape)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.owl_brand_mascot_1797765877696),
                        contentDescription = "Nova AI",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }

                Spacer(Modifier.width(9.dp))

                // Header Title & Clickable Voice Selector Pill
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nova AI • Speak",
                        fontFamily = DisplayFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF9333EA), Color(0xFF6B21E8))
                                )
                            )
                            .border(1.2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .clickable { showVoiceStudio = true }
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                            .testTag("nova_chat_voice_selector_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = "Select Female Voice",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${selectedPersona.displayName} • ${selectedPersona.shortAccentLabel} ▾",
                                fontFamily = BodyFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Glossy Purple Restart Button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .shadow(
                            elevation = 5.dp,
                            shape = RoundedCornerShape(50),
                            ambientColor = Color(0xFF7C3AED).copy(alpha = 0.4f),
                            spotColor = Color(0xFF7C3AED).copy(alpha = 0.4f)
                        )
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFFA855F7), Color(0xFF6B21E8))
                            )
                        )
                        .border(1.4.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(50))
                        .clickable { showRestartConfirmDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("restart_conversation_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Restart Conversation",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Restart",
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Dark Plum Streak Pill matching screenshot (🔥 0)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF4C226D), Color(0xFF2D1247))
                            )
                        )
                        .border(1.4.dp, Color(0xFFFFCA62), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(text = "🔥", fontSize = 14.sp)
                        Text(
                            text = "${studentProfile.streakDays}",
                            fontFamily = DisplayFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFFDC7A)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val globalMilestone by viewModel.novaMilestoneTarget.collectAsState()
            val milestoneTurns = remember(currentTopic, globalMilestone) {
                if (currentTopic.milestoneTurns > 0) currentTopic.milestoneTurns else globalMilestone
            }
            val currentTurnDisplay = turnCount.coerceAtLeast(1)
            val percentVal = ((currentTurnDisplay.coerceAtMost(milestoneTurns) * 100) / milestoneTurns)

            // =========================================================================
            // 2. FROSTED WHITE TOPIC & PROGRESS BANNER CARD
            // =========================================================================
            PastelGlassCard(
                shape = RoundedCornerShape(24.dp),
                backgroundBrush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.94f), Color(0xFFF6EEFF).copy(alpha = 0.92f))
                ),
                borderColor = Color.White,
                borderWidth = 1.8.dp,
                elevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nova_active_lesson_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Circular glossy purple-ringed clock/topic badge
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFFA855F7), Color(0xFF6B21E8))
                                    )
                                )
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        ) {
                            Text(
                                text = currentTopic.emoji.ifBlank { "⏰" },
                                fontSize = 20.sp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Topic: ${currentTopic.title}",
                                fontFamily = DisplayFontFamily,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Dynamic Multi-Turn Conversation",
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF4F3885),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        // Glossy Purple Topics Pill Button
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .shadow(
                                    elevation = 5.dp,
                                    shape = RoundedCornerShape(50),
                                    ambientColor = Color(0xFF7C3AED).copy(alpha = 0.4f),
                                    spotColor = Color(0xFF7C3AED).copy(alpha = 0.4f)
                                )
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFFA855F7), Color(0xFF6B21E8))
                                    )
                                )
                                .border(1.3.dp, Color.White.copy(alpha = 0.75f), RoundedCornerShape(50))
                                .clickable { showTopicPickerDialog = true }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("topic_bullseye_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    "Topics",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Change Topic",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Turn Progress Bar Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (currentTurnDisplay >= milestoneTurns) "Turn $currentTurnDisplay • Milestone 🏆" else "Turn $currentTurnDisplay • Live Dialogue",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PastelTokens.DeepIndigoText
                        )
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(if (milestoneTurns > 10) 2.dp else 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 0 until milestoneTurns) {
                                val isFilled = i < currentTurnDisplay
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (isFilled) {
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xFF9333EA), Color(0xFF6B21E8))
                                                )
                                            } else {
                                                SolidColor(Color(0xFFD7C6FF))
                                            }
                                        )
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF9333EA), Color(0xFF6B21E8))
                                    )
                                )
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (currentTurnDisplay >= milestoneTurns) "Goal!" else "$percentVal%",
                                fontFamily = DisplayFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // =========================================================================
            // 5. CHAT MESSAGES AREA (Scrollable)
            // =========================================================================
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(chatMessages, key = { it.id }) { msg ->
                    if (msg.isNova) {
                        NovaChatBubble(
                            message = msg,
                            isPlayingAudio = isTtsPlaying,
                            onPlayAudio = { text ->
                                manualTtsPlaying = true
                                viewModel.speakAudio(text)
                                coroutineScope.launch {
                                    delay(700)
                                    manualTtsPlaying = false
                                }
                            },
                            onChooseAnotherTopic = { showTopicPickerDialog = true },
                            onRestartSession = { showRestartConfirmDialog = true }
                        )
                    } else {
                        StudentChatBubble(message = msg)
                    }
                }

                // Analyzing indicator when student speech is being evaluated
                if (isAiEvaluating) {
                    item(key = "nova_thinking_indicator") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .testTag("nova_thinking_bubble"),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.owl_brand_mascot_1797765877696),
                                contentDescription = "Nova thinking",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .border(1.8.dp, Color.White, CircleShape)
                            )
                            Spacer(Modifier.width(10.dp))
                            PastelGlassCard(
                                shape = RoundedCornerShape(
                                    topStart = 6.dp,
                                    topEnd = 20.dp,
                                    bottomEnd = 20.dp,
                                    bottomStart = 20.dp
                                ),
                                borderColor = Color.White,
                                elevation = 6.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.2.dp,
                                        color = PastelTokens.RoyalPurple,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Nova is replying...",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // =========================================================================
            // 6. GLOWING PASTEL MICROPHONE STAGE with Animated Purple Waveforms
            // =========================================================================
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    ChatWaveformVisualizer(
                        modifier = Modifier.weight(1f),
                        isActive = isListening || isTtsPlaying
                    )

                    Spacer(Modifier.width(8.dp))

                    // Multi-Ring Glowing Pastel Gradient Microphone Button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(96.dp)
                            .scale(pulseScale)
                            .testTag("nova_mic_button")
                    ) {
                        // Outer white-lavender diffused glow aura
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            Color.White.copy(alpha = auraAlpha * 0.9f),
                                            Color(0xFFF0ABFC).copy(alpha = auraAlpha * 0.5f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        // Middle crisp glowing double ring
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .border(
                                    2.5.dp,
                                    Color.White.copy(alpha = 0.85f),
                                    CircleShape
                                )
                        )

                        // Inner vibrant Cyan → Royal Violet → Magenta mic circle
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(66.dp)
                                .shadow(
                                    elevation = 10.dp,
                                    shape = CircleShape,
                                    ambientColor = Color(0xFF7C3AED),
                                    spotColor = Color(0xFFEC4899)
                                )
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xFF5CE1FF),
                                            Color(0xFF6B4EFF),
                                            Color(0xFFD926F8)
                                        )
                                    )
                                )
                                .border(2.dp, Color.White.copy(alpha = 0.82f), CircleShape)
                                .clickable(enabled = !isAiEvaluating || isListening) {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED

                                    if (speechState is SpeechState.Listening) {
                                        viewModel.stopSpeakingPractice()
                                    } else if (!isAiEvaluating) {
                                        if (hasPerm) {
                                            viewModel.startSpeakingPractice()
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                }
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (isListening) "Stop Speaking" else "Tap to Speak",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    ChatWaveformVisualizer(
                        modifier = Modifier.weight(1f),
                        isActive = isListening || isTtsPlaying
                    )
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = when {
                        isListening -> "Listening... speak now 🎙️"
                        isAiEvaluating -> "Nova AI is evaluating..."
                        else -> "Tap to speak"
                    },
                    fontFamily = DisplayFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isListening) PastelTokens.RoyalPurple else PastelTokens.DeepIndigoText,
                    modifier = Modifier.clickable {
                        if (!isListening && !isAiEvaluating) {
                            val activeQ = viewModel.activeCoachQuestion.value.ifBlank { currentTopic.question }
                            val usableCurrent = currentExamples.firstOrNull()?.takeIf {
                                !com.example.util.ExampleAnswerGenerator.isLegacyGenericExampleSet(listOf(it))
                            }
                            val sample = usableCurrent
                                ?: com.example.util.ExampleAnswerGenerator.generateForQuestion(activeQ, currentTopic).first()
                            viewModel.evaluateInputSpeech(sample)
                        }
                    }
                )
            }

            Spacer(Modifier.height(10.dp))

            // =========================================================================
            // 7. FROSTED WHITE PILL INPUT BAR with Always-Visible Purple Send Button
            // =========================================================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(50),
                        ambientColor = Color(0xFF7C3AED).copy(alpha = 0.22f),
                        spotColor = Color(0xFF7C3AED).copy(alpha = 0.22f)
                    )
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.72f))
                    .border(2.dp, Color.White, RoundedCornerShape(50))
                    .testTag("nova_bottom_input")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = "Type response",
                        tint = PastelTokens.DeepIndigoText,
                        modifier = Modifier.size(20.dp)
                    )

                    Spacer(Modifier.width(10.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        if (bottomInputText.isEmpty()) {
                            Text(
                                text = "Type your response or tap mic...",
                                fontFamily = BodyFontFamily,
                                color = PastelTokens.MidVioletText,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = bottomInputText,
                            onValueChange = { bottomInputText = it },
                            textStyle = TextStyle(
                                fontFamily = BodyFontFamily,
                                color = PastelTokens.DeepIndigoText,
                                fontSize = 13.5.sp
                            ),
                            singleLine = true,
                            cursorBrush = SolidColor(PastelTokens.RoyalPurple),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (!isAiEvaluating && bottomInputText.isNotBlank()) {
                                        val typed = bottomInputText.trim()
                                        bottomInputText = ""
                                        viewModel.evaluateInputSpeech(typed, isVoiceInput = false)
                                    }
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.width(6.dp))

                    val canSend = !isAiEvaluating && bottomInputText.isNotBlank()
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) {
                                    Brush.verticalGradient(listOf(Color(0xFFA855F7), Color(0xFF6B21E8)))
                                } else {
                                    Brush.verticalGradient(listOf(Color(0xFF9E55FF), Color(0xFF7B2CF5)))
                                }
                            )
                            .border(1.2.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                            .clickable(enabled = canSend) {
                                val typed = bottomInputText.trim()
                                bottomInputText = ""
                                viewModel.evaluateInputSpeech(typed, isVoiceInput = false)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = "Send",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // =========================================================================
            // 8. BOTTOM 4 FROSTED WHITE ACTION PILLS: Hint, Example, Translate, Next
            // =========================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionPillButton(
                    icon = "💡",
                    label = "Hint",
                    borderColor = Color.White,
                    modifier = Modifier.weight(0.95f),
                    onClick = { showHintDialog = true }
                )

                ActionPillButton(
                    icon = "📖",
                    label = "Example",
                    borderColor = Color.White,
                    modifier = Modifier.weight(1.08f),
                    onClick = { showExamplesDialog = true }
                )

                ActionPillButton(
                    icon = "🔤",
                    label = "Translate",
                    borderColor = Color.White,
                    modifier = Modifier.weight(1.12f),
                    onClick = { showTranslateDialog = true }
                )

                ActionPillButton(
                    icon = "➡️",
                    label = "Next",
                    borderColor = Color.White,
                    modifier = Modifier.weight(0.95f),
                    onClick = {
                        if (!isAiEvaluating) {
                            viewModel.advanceToNextNovaPrompt()
                        }
                    }
                )
            }
        }
    }

    // =========================================================================
    // MODALS: Voice Studio, Hint, Examples, Translate, Topic Switcher
    // =========================================================================

    if (showVoiceStudio) {
        com.example.ui.components.NovaVoiceStudioDialog(
            selectedPersona = selectedPersona,
            activeVoiceLabel = activeVoiceLabel,
            voiceReplyEnabled = voiceReplyEnabled,
            cloudHumanVoiceEnabled = cloudHumanVoiceEnabled,
            isSpeaking = isTtsEngineSpeaking,
            onSelectPersona = { viewModel.setNovaVoicePersona(it) },
            onToggleVoiceReply = { viewModel.setAiVoiceReplyEnabled(it) },
            onToggleCloudHumanVoice = { viewModel.setCloudHumanVoiceEnabled(it) },
            onPreviewVoice = { viewModel.previewNovaVoice() },
            onStopVoice = { viewModel.ttsManager.stop() },
            onDismiss = { showVoiceStudio = false },
            selectedSpeed = selectedSpeed,
            onSelectSpeed = { viewModel.setVoiceSpeedPreset(it) }
        )
    }

    // 1. Hint Dialog
    if (showHintDialog) {
        Dialog(
            onDismissRequest = { showHintDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val hintCardShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .heightIn(max = 640.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = hintCardShape,
                        ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                        spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                    )
                    .clip(hintCardShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFF6F0FF),
                                Color(0xFFEBE1FF),
                                Color(0xFFF4ECFF)
                            )
                        )
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.95f),
                                Color(0xFFA855F7).copy(alpha = 0.85f),
                                Color.White.copy(alpha = 0.90f)
                            )
                        ),
                        shape = hintCardShape
                    )
                    .testTag("nova_hint_dialog")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Glossy purple gradient header bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF7B2FF7),
                                        Color(0xFF6B21E8),
                                        Color(0xFF9333EA)
                                    )
                                )
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.24f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Glowing golden lightbulb icon with sparkles
                            Canvas(modifier = Modifier.size(36.dp)) {
                                val w = size.width
                                val h = size.height
                                // Soft golden halo
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFFDE047).copy(alpha = 0.65f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.50f, h * 0.42f),
                                        radius = w * 0.48f
                                    ),
                                    radius = w * 0.48f,
                                    center = Offset(w * 0.50f, h * 0.42f)
                                )
                                // Bulb glass
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFFFFBEB),
                                            Color(0xFFFDE047),
                                            Color(0xFFF59E0B)
                                        ),
                                        center = Offset(w * 0.42f, h * 0.34f),
                                        radius = w * 0.34f
                                    ),
                                    radius = w * 0.26f,
                                    center = Offset(w * 0.50f, h * 0.42f)
                                )
                                // Bulb base
                                drawRoundRect(
                                    color = Color(0xFFE2E8F0),
                                    topLeft = Offset(w * 0.38f, h * 0.66f),
                                    size = androidx.compose.ui.geometry.Size(w * 0.24f, h * 0.14f),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                                )
                                drawRoundRect(
                                    color = Color(0xFF94A3B8),
                                    topLeft = Offset(w * 0.41f, h * 0.80f),
                                    size = androidx.compose.ui.geometry.Size(w * 0.18f, h * 0.08f),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                                )
                                // Sparkle rays
                                val rayColor = Color(0xFFFFF7B2)
                                drawLine(rayColor, Offset(w * 0.50f, h * 0.06f), Offset(w * 0.50f, h * 0.13f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                                drawLine(rayColor, Offset(w * 0.16f, h * 0.34f), Offset(w * 0.22f, h * 0.36f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                                drawLine(rayColor, Offset(w * 0.84f, h * 0.34f), Offset(w * 0.78f, h * 0.36f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                                drawCircle(Color(0xFFFFD84D), radius = 2.dp.toPx(), center = Offset(w * 0.18f, h * 0.18f))
                                drawCircle(Color(0xFFFDE047), radius = 1.8.dp.toPx(), center = Offset(w * 0.84f, h * 0.18f))
                            }

                            Spacer(Modifier.width(8.dp))

                            Text(
                                text = "Speaking & Grammar Hint",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            IconButton(
                                onClick = { showHintDialog = false },
                                modifier = Modifier.testTag("close_hint_dialog_btn")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9))
                                            )
                                        )
                                        .border(1.3.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close Hint",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Body content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Two-part glossy Coaching Tip card
                            val tipCardShape = RoundedCornerShape(18.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = tipCardShape,
                                        ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.16f),
                                        spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.16f)
                                    )
                                    .clip(tipCardShape)
                                    .background(Color.White.copy(alpha = 0.92f))
                                    .border(
                                        1.4.dp,
                                        Brush.verticalGradient(listOf(Color.White, Color(0xFFCBB2FF))),
                                        tipCardShape
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color(0xFF7B3DF5),
                                                    Color(0xFF9F6CFF),
                                                    Color(0xFFC4B5FD)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color(0xFF5B21B6), Color(0xFF3B157A))
                                                )
                                            )
                                            .border(1.2.dp, Color(0xFFFFD166).copy(alpha = 0.9f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lightbulb,
                                            contentDescription = null,
                                            tint = Color(0xFFFFD84D),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = "Coaching Tip:",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color(0xFFFFFFFF), Color(0xFFF3ECFF))
                                            )
                                        )
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Text(
                                        text = currentHint.ifBlank {
                                            currentTopic.followUpTip.ifBlank {
                                                "Express your thoughts clearly using complete sentences and natural pronunciation."
                                            }
                                        },
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PastelTokens.DeepIndigoText,
                                        lineHeight = 21.sp
                                    )
                                }
                            }

                            // Target Vocabulary / Phrases card with overlapping pill badge
                            if (currentTopic.recommendedKeywords.isNotEmpty()) {
                                val vocabCardShape = RoundedCornerShape(18.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                ) {
                                    Surface(
                                        shape = vocabCardShape,
                                        color = Color.Transparent,
                                        border = BorderStroke(
                                            1.5.dp,
                                            Brush.verticalGradient(listOf(Color.White, Color(0xFFD8C6FF)))
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 11.dp)
                                            .shadow(
                                                elevation = 8.dp,
                                                shape = vocabCardShape,
                                                ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.14f),
                                                spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.14f)
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color(0xFFFFFFFF), Color(0xFFF3ECFF))
                                                    )
                                                )
                                                .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 14.dp)
                                        ) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                currentTopic.recommendedKeywords.forEach { keyword ->
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = PastelTokens.TintLavenderBg,
                                                        border = BorderStroke(1.dp, PastelTokens.CardBorderStrong)
                                                    ) {
                                                        Text(
                                                            text = keyword,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = PastelTokens.DeepIndigoText,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Overlapping top-left pill badge
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 14.dp)
                                            .shadow(
                                                elevation = 4.dp,
                                                shape = RoundedCornerShape(50),
                                                ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                                                spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                                            )
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xFF7C3AED), Color(0xFF5B21B6))
                                                )
                                            )
                                            .border(
                                                1.dp,
                                                Color.White.copy(alpha = 0.55f),
                                                RoundedCornerShape(50)
                                            )
                                            .padding(horizontal = 14.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "Target Vocabulary / Phrases:",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Glossy magenta-purple-to-sky-blue Got it! pill button
                        val gotItShape = RoundedCornerShape(50)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .shadow(
                                    elevation = 10.dp,
                                    shape = gotItShape,
                                    ambientColor = Color(0xFF8B3BFF).copy(alpha = 0.40f),
                                    spotColor = Color(0xFF29A9FF).copy(alpha = 0.35f)
                                )
                                .clip(gotItShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xFFD926A9),
                                            Color(0xFF8B3BFF),
                                            Color(0xFF29A9FF)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.5.dp,
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.85f),
                                            Color(0xFF93C5FD).copy(alpha = 0.85f)
                                        )
                                    ),
                                    shape = gotItShape
                                )
                                .clickable { showHintDialog = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.25f),
                                                Color.Transparent,
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Got it!",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 2. Examples Dialog
    if (showExamplesDialog) {
        Dialog(
            onDismissRequest = { showExamplesDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val activeCoachQuestion by viewModel.activeCoachQuestion.collectAsState()
            val rawQuestion = activeCoachQuestion.ifBlank { currentTopic.question }
            val cleanQuestion = remember(rawQuestion) {
                com.example.util.AssameseTranslator.extractCleanQuestion(rawQuestion)
            }
            val activeLower = remember(cleanQuestion) { cleanQuestion.lowercase().trim() }
            val isGreetingQ = remember(activeLower) {
                activeLower.contains("how are you") ||
                    activeLower.startsWith("hello") ||
                    activeLower.startsWith("hi!") ||
                    activeLower == "hi"
            }
            val curatedMatch = remember(cleanQuestion, currentTopic) {
                com.example.util.ExampleAnswerGenerator.matchCuratedExamples(cleanQuestion, currentTopic)
            }
            val lastNovaMsg = remember(chatMessages) {
                chatMessages.lastOrNull { it.isNova }
            }
            val lastNovaFollowUpClean = remember(lastNovaMsg) {
                lastNovaMsg?.evaluation?.followUpQuestion
                    ?.takeIf { it.isNotBlank() }
                    ?.let { com.example.util.AssameseTranslator.extractCleanQuestion(it) }
            }
            val lastNovaMatchesQuestion = remember(lastNovaMsg, lastNovaFollowUpClean, cleanQuestion) {
                lastNovaMsg?.evaluation != null &&
                    (lastNovaFollowUpClean == null || lastNovaFollowUpClean.equals(cleanQuestion, ignoreCase = true))
            }
            val isGeminiConfigured by viewModel.isGeminiConfigured.collectAsState()

            val usableCurrent = remember(currentExamples, isGreetingQ) {
                currentExamples.takeIf {
                    it.isNotEmpty() &&
                        !com.example.util.ExampleAnswerGenerator.isLegacyGenericExampleSet(it) &&
                        (isGreetingQ || !com.example.util.ExampleAnswerGenerator.isGreetingExampleSet(it))
                }
            }

            val needsInitialAiFetch = remember(isGeminiConfigured, curatedMatch, lastNovaMatchesQuestion, usableCurrent) {
                isGeminiConfigured &&
                    curatedMatch == null &&
                    (!lastNovaMatchesQuestion || usableCurrent == null)
            }

            // Start in loading state immediately so the user always sees a crisp loading indicator when opening Examples
            var isExamplesAiLoading by remember(cleanQuestion, currentTopic.id) { mutableStateOf(true) }
            var refreshCounter by remember(cleanQuestion, currentTopic.id) { mutableIntStateOf(0) }
            var activeListeningIndex by remember(cleanQuestion) { mutableStateOf<Int?>(null) }
            var modelExamples by remember(cleanQuestion, currentTopic.id, usableCurrent, curatedMatch, lastNovaMatchesQuestion) {
                val initial = when {
                    curatedMatch != null -> curatedMatch
                    lastNovaMatchesQuestion && usableCurrent != null -> usableCurrent
                    usableCurrent != null && isGreetingQ -> usableCurrent
                    else -> com.example.util.ExampleAnswerGenerator.generateForQuestion(cleanQuestion, currentTopic)
                }
                mutableStateOf(initial)
            }

            // Load examples with a clear loading state (real Gemini fetch for dynamic questions or user refresh; brief smooth reveal for instant local matches)
            LaunchedEffect(cleanQuestion, currentTopic.id, isGeminiConfigured, needsInitialAiFetch, refreshCounter) {
                val isManualRefresh = refreshCounter > 0
                isExamplesAiLoading = true
                try {
                    if (isManualRefresh && isGeminiConfigured) {
                        val aiList = viewModel.generateExamplesForCurrentQuestion(
                            question = cleanQuestion,
                            topic = currentTopic,
                            forceRefresh = true
                        )
                        if (aiList.isNotEmpty() && (isGreetingQ || !com.example.util.ExampleAnswerGenerator.isGreetingExampleSet(aiList))) {
                            modelExamples = aiList
                        }
                    } else if (needsInitialAiFetch) {
                        val aiList = viewModel.generateExamplesForCurrentQuestion(
                            question = cleanQuestion,
                            topic = currentTopic,
                            forceRefresh = false
                        )
                        if (aiList.isNotEmpty() && (isGreetingQ || !com.example.util.ExampleAnswerGenerator.isGreetingExampleSet(aiList))) {
                            modelExamples = aiList
                        }
                    } else {
                        delay(220)
                    }
                } catch (_: Throwable) {
                } finally {
                    isExamplesAiLoading = false
                }
            }

            val shimmerTransition = rememberInfiniteTransition(label = "examples_loading_shimmer")
            val shimmerAlpha by shimmerTransition.animateFloat(
                initialValue = 0.35f,
                targetValue = 0.85f,
                animationSpec = infiniteRepeatable(
                    animation = tween(700, easing = EaseInOutCubic),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "examples_shimmer_alpha"
            )

            val cardShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .heightIn(max = 660.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = cardShape,
                        ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                        spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                    )
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFF6F0FF),
                                Color(0xFFEBE1FF),
                                Color(0xFFF4ECFF)
                            )
                        )
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.95f),
                                Color(0xFFA855F7).copy(alpha = 0.85f),
                                Color.White.copy(alpha = 0.9f)
                            )
                        ),
                        shape = cardShape
                    )
                    .testTag("nova_examples_dialog")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Glossy purple gradient header bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF7B2FF7),
                                        Color(0xFF6B21E8),
                                        Color(0xFF9333EA)
                                    )
                                )
                            )
                    ) {
                        // Subtle top specular gloss sheen
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.24f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Stylized open book icon with sparkle accents
                            Canvas(modifier = Modifier.size(36.dp)) {
                                val w = size.width
                                val h = size.height
                                // Left & right blue covers
                                val leftCover = Path().apply {
                                    moveTo(w * 0.10f, h * 0.40f)
                                    lineTo(w * 0.48f, h * 0.30f)
                                    lineTo(w * 0.50f, h * 0.80f)
                                    lineTo(w * 0.15f, h * 0.86f)
                                    close()
                                }
                                val rightCover = Path().apply {
                                    moveTo(w * 0.90f, h * 0.40f)
                                    lineTo(w * 0.52f, h * 0.30f)
                                    lineTo(w * 0.50f, h * 0.80f)
                                    lineTo(w * 0.85f, h * 0.86f)
                                    close()
                                }
                                drawPath(
                                    leftCover,
                                    brush = Brush.linearGradient(
                                        listOf(Color(0xFF38BDF8), Color(0xFF6366F1))
                                    )
                                )
                                drawPath(
                                    rightCover,
                                    brush = Brush.linearGradient(
                                        listOf(Color(0xFF6366F1), Color(0xFF2563EB))
                                    )
                                )
                                // Crisp white pages
                                val leftPage = Path().apply {
                                    moveTo(w * 0.15f, h * 0.36f)
                                    quadraticTo(w * 0.33f, h * 0.25f, w * 0.49f, h * 0.34f)
                                    lineTo(w * 0.49f, h * 0.74f)
                                    quadraticTo(w * 0.33f, h * 0.66f, w * 0.18f, h * 0.76f)
                                    close()
                                }
                                val rightPage = Path().apply {
                                    moveTo(w * 0.85f, h * 0.36f)
                                    quadraticTo(w * 0.67f, h * 0.25f, w * 0.51f, h * 0.34f)
                                    lineTo(w * 0.51f, h * 0.74f)
                                    quadraticTo(w * 0.67f, h * 0.66f, w * 0.82f, h * 0.76f)
                                    close()
                                }
                                drawPath(leftPage, color = Color.White)
                                drawPath(rightPage, color = Color(0xFFEEF2FF))
                                // Page text hint lines
                                val lineColor = Color(0xFFA5B4FC)
                                drawLine(
                                    color = lineColor,
                                    start = Offset(w * 0.23f, h * 0.44f),
                                    end = Offset(w * 0.43f, h * 0.40f),
                                    strokeWidth = 1.6.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = lineColor,
                                    start = Offset(w * 0.24f, h * 0.56f),
                                    end = Offset(w * 0.43f, h * 0.52f),
                                    strokeWidth = 1.6.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = lineColor,
                                    start = Offset(w * 0.57f, h * 0.40f),
                                    end = Offset(w * 0.77f, h * 0.44f),
                                    strokeWidth = 1.6.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = lineColor,
                                    start = Offset(w * 0.57f, h * 0.52f),
                                    end = Offset(w * 0.76f, h * 0.56f),
                                    strokeWidth = 1.6.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                // Gold sparkles
                                drawCircle(
                                    color = Color(0xFFFFD84D),
                                    radius = 2.6.dp.toPx(),
                                    center = Offset(w * 0.14f, h * 0.18f)
                                )
                                drawCircle(
                                    color = Color(0xFFFDE047),
                                    radius = 2.0.dp.toPx(),
                                    center = Offset(w * 0.86f, h * 0.20f)
                                )
                                drawCircle(
                                    color = Color(0xFFFFC83D),
                                    radius = 1.6.dp.toPx(),
                                    center = Offset(w * 0.08f, h * 0.56f)
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Text(
                                text = "Example Model Answers",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            if (isExamplesAiLoading) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("examples_header_loader"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.22f))
                                            .border(1.2.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.2.dp
                                        )
                                    }
                                }
                            } else if (isGeminiConfigured) {
                                IconButton(
                                    onClick = { refreshCounter++ },
                                    modifier = Modifier.testTag("refresh_examples_btn")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        Color(0xFFA78BFA).copy(alpha = 0.9f),
                                                        Color(0xFF7C3AED).copy(alpha = 0.95f)
                                                    )
                                                )
                                            )
                                            .border(
                                                1.3.dp,
                                                Color.White.copy(alpha = 0.75f),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Load New Examples",
                                            tint = Color(0xFF7DD3FC),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { showExamplesDialog = false },
                                modifier = Modifier.testTag("close_examples_x_btn")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color(0xFF8B5CF6),
                                                    Color(0xFF6D28D9)
                                                )
                                            )
                                        )
                                        .border(
                                            1.3.dp,
                                            Color.White.copy(alpha = 0.75f),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close Examples",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Body content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Two-part glossy Question card
                            val questionCardShape = RoundedCornerShape(18.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = questionCardShape,
                                        ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.16f),
                                        spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.16f)
                                    )
                                    .clip(questionCardShape)
                                    .background(Color.White.copy(alpha = 0.92f))
                                    .border(
                                        1.4.dp,
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White,
                                                Color(0xFFCBB2FF)
                                            )
                                        ),
                                        questionCardShape
                                    )
                            ) {
                                // Top lavender-purple Question label strip
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color(0xFF7B3DF5),
                                                    Color(0xFF9F6CFF),
                                                    Color(0xFFC4B5FD)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        Color(0xFF5B21B6),
                                                        Color(0xFF3B157A)
                                                    )
                                                )
                                            )
                                            .border(
                                                1.2.dp,
                                                Color(0xFFFFD166).copy(alpha = 0.9f),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "?",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFFFC83D)
                                        )
                                    }
                                    Text(
                                        text = "Question:",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }

                                // Frosted white question body
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color(0xFFFFFFFF),
                                                    Color(0xFFF3ECFF)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = cleanQuestion,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText,
                                        lineHeight = 20.sp
                                    )
                                }
                            }

                            if (isExamplesAiLoading) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.White.copy(alpha = 0.92f),
                                    border = BorderStroke(1.4.dp, PastelTokens.CardBorderStrong),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .shadow(
                                            elevation = 6.dp,
                                            shape = RoundedCornerShape(18.dp),
                                            ambientColor = PastelTokens.ShadowViolet,
                                            spotColor = PastelTokens.ShadowViolet
                                        )
                                        .testTag("examples_loading_card")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = PastelTokens.RoyalPurple,
                                            strokeWidth = 2.8.dp,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Text(
                                            text = if (refreshCounter > 0) "Loading fresh AI examples..." else "Loading example answers...",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PastelTokens.DeepIndigoText
                                        )
                                        Text(
                                            text = "Preparing natural responses for this question",
                                            fontSize = 11.5.sp,
                                            color = PastelTokens.MidVioletText
                                        )
                                    }
                                }

                                repeat(2) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color.White.copy(alpha = 0.72f * shimmerAlpha + 0.2f),
                                        border = BorderStroke(
                                            1.2.dp,
                                            PastelTokens.CardBorderStrong.copy(alpha = shimmerAlpha)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(88.dp)
                                                    .height(14.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(PastelTokens.VibrantViolet.copy(alpha = 0.28f * shimmerAlpha))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(12.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(PastelTokens.SoftViolet.copy(alpha = 0.25f * shimmerAlpha))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.72f)
                                                    .height(12.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(PastelTokens.SoftViolet.copy(alpha = 0.20f * shimmerAlpha))
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Subheading row with glossy blue chat bubble icon
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Canvas(modifier = Modifier.size(32.dp)) {
                                        val w = size.width
                                        val h = size.height
                                        // Back bubble shadow tint
                                        drawRoundRect(
                                            color = Color(0xFF0A6BE6),
                                            topLeft = Offset(w * 0.14f, h * 0.12f),
                                            size = androidx.compose.ui.geometry.Size(w * 0.78f, h * 0.58f),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                        )
                                        // Front glossy sky-blue bubble
                                        drawRoundRect(
                                            brush = Brush.verticalGradient(
                                                listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8))
                                            ),
                                            topLeft = Offset(w * 0.06f, h * 0.20f),
                                            size = androidx.compose.ui.geometry.Size(w * 0.80f, h * 0.58f),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                        )
                                        // Bubble tail
                                        val tail = Path().apply {
                                            moveTo(w * 0.22f, h * 0.76f)
                                            lineTo(w * 0.12f, h * 0.94f)
                                            lineTo(w * 0.40f, h * 0.76f)
                                            close()
                                        }
                                        drawPath(tail, color = Color(0xFF1D4ED8))
                                        // Three white dots
                                        val dotY = h * 0.49f
                                        drawCircle(Color.White, radius = 2.2.dp.toPx(), center = Offset(w * 0.29f, dotY))
                                        drawCircle(Color.White, radius = 2.2.dp.toPx(), center = Offset(w * 0.46f, dotY))
                                        drawCircle(Color.White, radius = 2.2.dp.toPx(), center = Offset(w * 0.63f, dotY))
                                    }

                                    Text(
                                        text = "Here are native conversational responses you can speak:",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Example answer cards with overlapping top-left purple pill badge
                                modelExamples.forEachIndexed { idx, ex ->
                                    val isThisLoadingAudio = activeListeningIndex == idx && isTtsPlaying
                                    val exampleCardShape = RoundedCornerShape(18.dp)

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                    ) {
                                        // Frosted white/lavender card
                                        Surface(
                                            shape = exampleCardShape,
                                            color = Color.Transparent,
                                            border = BorderStroke(
                                                width = if (isThisLoadingAudio) 1.8.dp else 1.5.dp,
                                                brush = if (isThisLoadingAudio) {
                                                    Brush.horizontalGradient(
                                                        listOf(PastelTokens.SkyBlue, PastelTokens.VibrantViolet)
                                                    )
                                                } else {
                                                    Brush.verticalGradient(
                                                        listOf(Color.White, Color(0xFFD8C6FF))
                                                    )
                                                }
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 11.dp)
                                                .shadow(
                                                    elevation = 8.dp,
                                                    shape = exampleCardShape,
                                                    ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.14f),
                                                    spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.14f)
                                                )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            colors = listOf(
                                                                Color(0xFFFFFFFF),
                                                                Color(0xFFF3ECFF)
                                                            )
                                                        )
                                                    )
                                                    .padding(start = 6.dp, end = 14.dp, top = 16.dp, bottom = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Glossy circular purple speaker button (48dp touch target)
                                                IconButton(
                                                    onClick = {
                                                        activeListeningIndex = idx
                                                        viewModel.speakAudio(ex)
                                                    }
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .shadow(
                                                                elevation = 6.dp,
                                                                shape = CircleShape,
                                                                ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.4f),
                                                                spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.4f)
                                                            )
                                                            .clip(CircleShape)
                                                            .background(
                                                                Brush.verticalGradient(
                                                                    colors = listOf(
                                                                        Color(0xFFB366FF),
                                                                        Color(0xFF7B2FF7),
                                                                        Color(0xFF5B21B6)
                                                                    )
                                                                )
                                                            )
                                                            .border(
                                                                width = 1.6.dp,
                                                                color = Color.White,
                                                                shape = CircleShape
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (isThisLoadingAudio) {
                                                            CircularProgressIndicator(
                                                                color = Color.White,
                                                                strokeWidth = 2.dp,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        } else {
                                                            Icon(
                                                                imageVector = Icons.Rounded.VolumeUp,
                                                                contentDescription = "Listen Example",
                                                                tint = Color.White,
                                                                modifier = Modifier.size(21.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                // Thin vertical lavender divider
                                                Box(
                                                    modifier = Modifier
                                                        .padding(horizontal = 6.dp)
                                                        .width(1.5.dp)
                                                        .height(34.dp)
                                                        .clip(RoundedCornerShape(1.dp))
                                                        .background(
                                                            Brush.verticalGradient(
                                                                listOf(
                                                                    PastelTokens.SoftViolet.copy(alpha = 0.25f),
                                                                    PastelTokens.SoftViolet.copy(alpha = 0.85f),
                                                                    PastelTokens.SoftViolet.copy(alpha = 0.25f)
                                                                )
                                                            )
                                                        )
                                                )

                                                Text(
                                                    text = "“$ex”",
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PastelTokens.DeepIndigoText,
                                                    lineHeight = 20.sp,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(start = 6.dp)
                                                )
                                            }
                                        }

                                        // Overlapping top-left purple pill badge
                                        Box(
                                            modifier = Modifier
                                                .padding(start = 14.dp)
                                                .shadow(
                                                    elevation = 4.dp,
                                                    shape = RoundedCornerShape(50),
                                                    ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                                                    spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                                                )
                                                .clip(RoundedCornerShape(50))
                                                .background(
                                                    Brush.horizontalGradient(
                                                        colors = listOf(
                                                            Color(0xFF7C3AED),
                                                            Color(0xFF5B21B6)
                                                        )
                                                    )
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    color = Color.White.copy(alpha = 0.55f),
                                                    shape = RoundedCornerShape(50)
                                                )
                                                .padding(horizontal = 14.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "Example ${idx + 1}:",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom glossy pill actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isGeminiConfigured) {
                                val newPillShape = RoundedCornerShape(50)
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .shadow(
                                            elevation = 8.dp,
                                            shape = newPillShape,
                                            ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                                            spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                                        )
                                        .clip(newPillShape)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color(0xFF6D28D9),
                                                    Color(0xFF3E1586),
                                                    Color(0xFF5B21B6)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.5.dp,
                                            brush = Brush.verticalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.78f),
                                                    Color(0xFFC084FC).copy(alpha = 0.85f)
                                                )
                                            ),
                                            shape = newPillShape
                                        )
                                        .clickable(enabled = !isExamplesAiLoading) {
                                            refreshCounter++
                                        }
                                        .padding(horizontal = 18.dp, vertical = 12.dp)
                                        .testTag("load_more_examples_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isExamplesAiLoading) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = "Load New",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = if (isExamplesAiLoading) "Loading..." else "New",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            val practicePillShape = RoundedCornerShape(50)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .shadow(
                                        elevation = 10.dp,
                                        shape = practicePillShape,
                                        ambientColor = Color(0xFF8B3BFF).copy(alpha = 0.40f),
                                        spotColor = Color(0xFF29A9FF).copy(alpha = 0.35f)
                                    )
                                    .clip(practicePillShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xFFD926A9),
                                                Color(0xFF8B3BFF),
                                                Color(0xFF29A9FF)
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.5.dp,
                                        brush = Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.85f),
                                                Color(0xFF93C5FD).copy(alpha = 0.85f)
                                            )
                                        ),
                                        shape = practicePillShape
                                    )
                                    .clickable { showExamplesDialog = false }
                                    .testTag("close_examples_dialog_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                // Subtle glossy top sheen
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = 0.25f),
                                                    Color.Transparent,
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Practice Speaking This",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 3. Translate Dialog
    if (showTranslateDialog) {
        Dialog(
            onDismissRequest = { showTranslateDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val activeCoachQuestion by viewModel.activeCoachQuestion.collectAsState()
            val rawQuestion = activeCoachQuestion.ifBlank { currentTopic.question }
            val cleanQuestion = remember(rawQuestion) {
                com.example.util.AssameseTranslator.extractCleanQuestion(rawQuestion)
            }
            val isTimeWordsTopic = currentTopic.title.contains("Time Words", ignoreCase = true) ||
                    currentTopic.id == "topic_time_words"
            val lessonQuestions = remember(currentTopic) { getQuestionsForTopic(currentTopic) }
            val matchingLessonQ = remember(cleanQuestion, lessonQuestions) {
                lessonQuestions.firstOrNull {
                    it.questionText.trim().equals(cleanQuestion.trim(), ignoreCase = true)
                }
            }
            val bespokeAssamese = remember(matchingLessonQ, isTimeWordsTopic, cleanQuestion) {
                if (matchingLessonQ != null &&
                    (matchingLessonQ.questionNumber != 1 ||
                        (isTimeWordsTopic && cleanQuestion.contains("school", ignoreCase = true)))
                ) {
                    matchingLessonQ.assameseTranslation
                } else {
                    null
                }
            }

            val isGeminiConfigured by viewModel.isGeminiConfigured.collectAsState()
            var translationResult by remember(cleanQuestion, bespokeAssamese) {
                mutableStateOf(
                    com.example.util.AssameseTranslator.translate(
                        cleanQuestion,
                        bespokeAssamese
                    )
                )
            }
            var isAiLoading by remember(cleanQuestion, isGeminiConfigured) {
                mutableStateOf(isGeminiConfigured)
            }
            val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
            var copiedNotification by remember { mutableStateOf(false) }

            // Always use Gemini API to translate any sentence accurately when configured
            LaunchedEffect(cleanQuestion, isGeminiConfigured) {
                if (isGeminiConfigured) {
                    isAiLoading = true
                    try {
                        val aiResult = viewModel.translateToAssamese(cleanQuestion)
                        if (aiResult.assameseText.isNotBlank()) {
                            translationResult = aiResult
                        }
                    } catch (_: Throwable) {
                    } finally {
                        isAiLoading = false
                    }
                } else {
                    isAiLoading = false
                }
            }

            val transCardShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .heightIn(max = 660.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = transCardShape,
                        ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                        spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                    )
                    .clip(transCardShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFF6F0FF),
                                Color(0xFFEBE1FF),
                                Color(0xFFF4ECFF)
                            )
                        )
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.95f),
                                Color(0xFFA855F7).copy(alpha = 0.85f),
                                Color.White.copy(alpha = 0.90f)
                            )
                        ),
                        shape = transCardShape
                    )
                    .testTag("nova_translate_dialog")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Glossy purple gradient header bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF7B2FF7),
                                        Color(0xFF6B21E8),
                                        Color(0xFF9333EA)
                                    )
                                )
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.24f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Stylized glossy blue/white translation tile icon
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .shadow(4.dp, RoundedCornerShape(11.dp))
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8))
                                        )
                                    )
                                    .border(1.3.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            Spacer(Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Question Translation",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "অসমীয়া ভাষাত অৰ্থ আৰু উচ্চাৰণ",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFE9D5FF),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isAiLoading) {
                                Box(
                                    modifier = Modifier.size(40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White,
                                        strokeWidth = 2.2.dp
                                    )
                                }
                            } else if (isGeminiConfigured || translationResult.isFromAi) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                    modifier = Modifier.padding(end = 2.dp)
                                ) {
                                    Text(
                                        text = "✨ AI",
                                        fontSize = 10.5.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { showTranslateDialog = false },
                                modifier = Modifier.testTag("close_translation_x_btn")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9))
                                            )
                                        )
                                        .border(1.3.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close Translation",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Body content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Two-part glossy English Question card
                            val engCardShape = RoundedCornerShape(18.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = engCardShape,
                                        ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.16f),
                                        spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.16f)
                                    )
                                    .clip(engCardShape)
                                    .background(Color.White.copy(alpha = 0.92f))
                                    .border(
                                        1.4.dp,
                                        Brush.verticalGradient(listOf(Color.White, Color(0xFFCBB2FF))),
                                        engCardShape
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    Color(0xFF7B3DF5),
                                                    Color(0xFF9F6CFF),
                                                    Color(0xFFC4B5FD)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color(0xFF5B21B6), Color(0xFF3B157A))
                                                )
                                            )
                                            .border(1.2.dp, Color(0xFFFFD166).copy(alpha = 0.9f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "?",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFFFC83D)
                                        )
                                    }
                                    Text(
                                        text = "English Question / Prompt:",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color(0xFFFFFFFF), Color(0xFFF3ECFF))
                                            )
                                        )
                                        .padding(start = 6.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { viewModel.speakAudio(cleanQuestion) }) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .shadow(
                                                    5.dp,
                                                    CircleShape,
                                                    ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                                                    spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                                                )
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color(0xFFB366FF), Color(0xFF7B2FF7), Color(0xFF5B21B6))
                                                    )
                                                )
                                                .border(1.5.dp, Color.White, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.VolumeUp,
                                                contentDescription = "Listen English",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 6.dp)
                                            .width(1.5.dp)
                                            .height(30.dp)
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(PastelTokens.SoftViolet.copy(alpha = 0.65f))
                                    )
                                    Text(
                                        text = cleanQuestion,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText,
                                        lineHeight = 20.sp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 4.dp)
                                    )
                                }
                            }

                            // Assamese Translation card with overlapping pill badge
                            val assameseCardShape = RoundedCornerShape(18.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            ) {
                                Surface(
                                    shape = assameseCardShape,
                                    color = Color.Transparent,
                                    border = BorderStroke(
                                        1.6.dp,
                                        Brush.horizontalGradient(
                                            listOf(PastelTokens.SkyBlue, PastelTokens.SoftViolet)
                                        )
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 11.dp)
                                        .shadow(
                                            elevation = 8.dp,
                                            shape = assameseCardShape,
                                            ambientColor = PastelTokens.SkyBlueDeep.copy(alpha = 0.16f),
                                            spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.14f)
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color(0xFFFFFFFF), Color(0xFFEDF6FF))
                                                )
                                            )
                                            .padding(start = 14.dp, end = 6.dp, top = 18.dp, bottom = 14.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (isAiLoading) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.padding(vertical = 8.dp)
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        color = PastelTokens.RoyalPurple,
                                                        strokeWidth = 2.2.dp
                                                    )
                                                    Text(
                                                        text = "Translating with Gemini AI...",
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = PastelTokens.DeepIndigoText
                                                    )
                                                }
                                            } else {
                                                Text(
                                                    text = translationResult.assameseText,
                                                    fontSize = 16.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = PastelTokens.DeepIndigoText,
                                                    lineHeight = 24.sp
                                                )
                                                if (translationResult.transliteration.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = PastelTokens.TintGreenBg.copy(alpha = 0.85f),
                                                        border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.35f))
                                                    ) {
                                                        Text(
                                                            text = "উচ্চাৰণ: ${translationResult.transliteration}",
                                                            fontSize = 12.5.sp,
                                                            color = Color(0xFF065F46),
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                        )
                                                    }
                                                }
                                                if (copiedNotification) {
                                                    Text(
                                                        text = "✓ অনুবাদ কপি কৰা হ'ল (Copied!)",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF059669)
                                                    )
                                                }
                                            }
                                        }

                                        if (!isAiLoading) {
                                            IconButton(
                                                onClick = {
                                                    clipboardManager.setText(
                                                        androidx.compose.ui.text.AnnotatedString(translationResult.assameseText)
                                                    )
                                                    copiedNotification = true
                                                }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            Brush.verticalGradient(
                                                                listOf(Color(0xFF38BDF8), Color(0xFF0284C7))
                                                            )
                                                        )
                                                        .border(1.4.dp, Color.White, CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ContentCopy,
                                                        contentDescription = "Copy Translation",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Overlapping top-left Assamese pill badge
                                Box(
                                    modifier = Modifier
                                        .padding(start = 14.dp)
                                        .shadow(
                                            elevation = 4.dp,
                                            shape = RoundedCornerShape(50),
                                            ambientColor = PastelTokens.SkyBlueDeep.copy(alpha = 0.3f),
                                            spotColor = PastelTokens.SkyBlueDeep.copy(alpha = 0.3f)
                                        )
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFF0EA5E9), Color(0xFF6D28D9))
                                            )
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(50))
                                        .padding(horizontal = 14.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "অসমীয়া (Assamese):",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            // Word breakdown card with overlapping pill badge
                            if (!isAiLoading && translationResult.wordBreakdown.isNotEmpty()) {
                                val breakdownShape = RoundedCornerShape(18.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                ) {
                                    Surface(
                                        shape = breakdownShape,
                                        color = Color.Transparent,
                                        border = BorderStroke(
                                            1.4.dp,
                                            Brush.verticalGradient(listOf(Color.White, Color(0xFFD8C6FF)))
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 11.dp)
                                            .shadow(
                                                elevation = 6.dp,
                                                shape = breakdownShape,
                                                ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.12f),
                                                spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.12f)
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color(0xFFFFFFFF), Color(0xFFF3ECFF))
                                                    )
                                                )
                                                .padding(start = 12.dp, end = 12.dp, top = 19.dp, bottom = 12.dp)
                                        ) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                translationResult.wordBreakdown.take(6).forEach { (word, meaning) ->
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = PastelTokens.TintLavenderBg,
                                                        border = BorderStroke(1.dp, PastelTokens.CardBorderStrong)
                                                    ) {
                                                        Text(
                                                            text = "$word: $meaning",
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = PastelTokens.DeepIndigoText,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .padding(start = 14.dp)
                                            .shadow(4.dp, RoundedCornerShape(50))
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xFF7C3AED), Color(0xFF5B21B6))
                                                )
                                            )
                                            .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(50))
                                            .padding(horizontal = 14.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "শব্দাৰ্থ (Key Words):",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Glossy bottom Close button
                        val closeTransShape = RoundedCornerShape(50)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .shadow(
                                    elevation = 10.dp,
                                    shape = closeTransShape,
                                    ambientColor = Color(0xFF8B3BFF).copy(alpha = 0.40f),
                                    spotColor = Color(0xFF29A9FF).copy(alpha = 0.35f)
                                )
                                .clip(closeTransShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xFFD926A9),
                                            Color(0xFF8B3BFF),
                                            Color(0xFF29A9FF)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.5.dp,
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.85f),
                                            Color(0xFF93C5FD).copy(alpha = 0.85f)
                                        )
                                    ),
                                    shape = closeTransShape
                                )
                                .clickable { showTranslateDialog = false }
                                .testTag("close_translation_dialog_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.25f),
                                                Color.Transparent,
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "বুজি পালোঁ (Close)",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 3.5 Restart Conversation Confirmation Dialog
    if (showRestartConfirmDialog) {
        Dialog(
            onDismissRequest = { showRestartConfirmDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val restartCardShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = restartCardShape,
                        ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                        spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                    )
                    .clip(restartCardShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFF8F3FF),
                                Color(0xFFEDE3FF),
                                Color(0xFFF5EDFF)
                            )
                        )
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.96f),
                                Color(0xFFA855F7).copy(alpha = 0.85f),
                                Color.White.copy(alpha = 0.92f)
                            )
                        ),
                        shape = restartCardShape
                    )
                    .testTag("restart_conversation_dialog")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Glossy purple gradient header bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF7B2FF7),
                                        Color(0xFF6B21E8),
                                        Color(0xFF9333EA)
                                    )
                                )
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.25f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFFA855F7), Color(0xFF6366F1))
                                        )
                                    )
                                    .border(1.5.dp, Color.White.copy(alpha = 0.88f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Text(
                                text = "Restart Conversation?",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            IconButton(
                                onClick = { showRestartConfirmDialog = false },
                                modifier = Modifier.testTag("restart_conversation_close_btn")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9))
                                            )
                                        )
                                        .border(1.2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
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
                        }
                    }

                    // Body Content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.90f),
                            border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        append("This will clear the current dialogue history for ")
                                        withStyle(
                                            SpanStyle(
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF6D28D9)
                                            )
                                        ) {
                                            append("“${currentTopic.title.trim()}”")
                                        }
                                        append(" and start fresh with Nova. Your profile XP and coins remain saved.")
                                    },
                                    color = PastelTokens.DeepIndigoText,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )

                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFFDCFCE7),
                                    border = BorderStroke(1.dp, Color(0xFF86EFAC))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            tint = Color(0xFF047857),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "XP, coins & progress stay saved",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF065F46)
                                        )
                                    }
                                }
                            }
                        }

                        // Action Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showRestartConfirmDialog = false },
                                border = BorderStroke(1.4.dp, PastelTokens.CardBorderStrong),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.White,
                                    contentColor = PastelTokens.DeepIndigoText
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("restart_conversation_cancel_btn")
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = PastelTokens.DeepIndigoText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = RoundedCornerShape(16.dp),
                                        ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                                        spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xFF7B2FF7),
                                                Color(0xFF6B21E8),
                                                Color(0xFF9333EA)
                                            )
                                        )
                                    )
                                    .border(1.4.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                                    .clickable {
                                        showRestartConfirmDialog = false
                                        viewModel.restartNovaSession(currentTopic)
                                        Toast.makeText(context, "Conversation restarted with Nova", Toast.LENGTH_SHORT).show()
                                    }
                                    .testTag("restart_conversation_confirm_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Restart",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 4. Topic Picker / Filter Modal
    if (showTopicPickerDialog) {
        Dialog(onDismissRequest = { showTopicPickerDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF170E35),
                border = BorderStroke(1.5.dp, Color(0xFFA855F7)),
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.8f)
                    .padding(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Choose Practice Topic",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        IconButton(
                            onClick = { showTopicPickerDialog = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Close, "Close", tint = Color.White)
                        }
                    }

                    // Search input within dialog
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        placeholder = { Text("Filter by keyword...", fontSize = 13.sp, color = Color(0xFF8B7FA8)) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFFC084FC)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFA855F7),
                            unfocusedBorderColor = Color(0xFF4C2A85),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val filteredTopics = allTopics.filter {
                        searchText.isBlank() || it.title.contains(searchText, ignoreCase = true) ||
                                it.category.contains(searchText, ignoreCase = true)
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredTopics, key = { it.id }) { topic ->
                            val isSelected = topic.id == currentTopic.id
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) Color(0xFF3B1A6E) else Color(0xFF22164A),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(0xFF38BDF8) else Color(0xFF3B2568)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectConversationTopic(topic)
                                        showTopicPickerDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(topic.emoji.ifBlank { "💬" }, fontSize = 24.sp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            topic.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            "${topic.category} • ${topic.difficultyLevel}",
                                            fontSize = 11.5.sp,
                                            color = Color(0xFFDDD6FE)
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = Color(0xFF38BDF8),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// SUB-COMPONENTS
// =========================================================================

/**
 * Nova Chat Bubble with Robot Avatar on left
 */
@Composable
fun NovaChatBubble(
    message: ChatMessage,
    isPlayingAudio: Boolean,
    onPlayAudio: (String) -> Unit,
    onChooseAnotherTopic: (() -> Unit)? = null,
    onRestartSession: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        // Cute Owl Mascot Avatar matching target screenshot
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(48.dp)
                .shadow(
                    elevation = 7.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFF7C3AED).copy(alpha = 0.35f),
                    spotColor = Color(0xFF7C3AED).copy(alpha = 0.35f)
                )
                .clip(CircleShape)
                .background(Color.White)
                .padding(2.dp)
                .clip(CircleShape)
                .border(1.5.dp, Color(0xFFC4B5FD), CircleShape)
        ) {
            Image(
                painter = painterResource(id = R.drawable.owl_brand_mascot_1797765877696),
                contentDescription = "Nova",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        }

        Spacer(Modifier.width(10.dp))

        // Crisp Frosted White Speech Bubble matching target screenshot
        PastelGlassCard(
            shape = RoundedCornerShape(
                topStart = 8.dp,
                topEnd = 24.dp,
                bottomEnd = 24.dp,
                bottomStart = 24.dp
            ),
            backgroundBrush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF9F4FF).copy(alpha = 0.95f))
            ),
            borderColor = Color.White,
            borderWidth = 1.8.dp,
            elevation = 8.dp,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                val eval = message.evaluation
                if (eval != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PastelTokens.TintLavenderBg,
                        border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Text(
                            text = "Score: ${eval.overallScore}/100 • CEFR ${eval.cefrLevel} • Fluency ${eval.fluencyScore}%",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PastelTokens.RoyalPurple,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                val hasMistake = eval != null && (eval.hasGrammarMistake || !eval.correctedSentence.isNullOrBlank())
                val continuationText = remember(message.text, eval) {
                    if (eval != null) {
                        com.example.service.HumanConversationEngine.extractContinuationAfterCorrection(message.text)
                    } else {
                        message.text
                    }
                }

                if (eval != null && hasMistake) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFDF2F8),
                        border = BorderStroke(1.dp, Color(0xFFF9A8D4)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("nova_grammar_correction_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = Color(0xFFFFE4EC),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "❌ Your Sentence: \"${eval.spokenText}\"",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFB91C1C),
                                    lineHeight = 18.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }

                            if (!eval.correctedSentence.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = Color(0xFFD6F9E8),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "✅ Correct Sentence: \"${eval.correctedSentence}\"",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF065F46),
                                        lineHeight = 18.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            val explanationText = eval.grammarExplanation
                                ?.takeIf { it.isNotBlank() }
                                ?: eval.suggestedImprovement
                            if (explanationText.isNotBlank()) {
                                Text(
                                    text = "📖 Explanation: $explanationText",
                                    fontSize = 12.5.sp,
                                    color = PastelTokens.DeepIndigoText,
                                    lineHeight = 18.sp
                                )
                            }

                            if (!eval.naturalExpression.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = PastelTokens.TintBlueBg,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "🌟 Natural English: \"${eval.naturalExpression}\"",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1E3A8A),
                                        lineHeight = 18.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    val bodyText = continuationText.ifBlank { eval.followUpQuestion.orEmpty() }
                    if (bodyText.isNotBlank()) {
                        Text(
                            text = bodyText,
                            fontFamily = BodyFontFamily,
                            fontSize = 15.sp,
                            color = PastelTokens.RoyalPurple,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    if (eval != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFD6F9E8),
                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .testTag("nova_grammar_correct_badge")
                        ) {
                            Text(
                                text = "✅ Grammatically Correct",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF065F46),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val displayBody = continuationText.ifBlank { message.text }
                    Text(
                        text = displayBody,
                        fontFamily = BodyFontFamily,
                        fontSize = 15.sp,
                        color = if (message.isQuestion) PastelTokens.RoyalPurple else PastelTokens.DeepIndigoText,
                        lineHeight = 22.sp,
                        fontWeight = if (message.isQuestion) FontWeight.Bold else FontWeight.SemiBold
                    )

                    if (eval != null && !eval.naturalExpression.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PastelTokens.TintBlueBg,
                            border = BorderStroke(1.dp, PastelTokens.SkyBlue.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "🌟 Natural English: \"${eval.naturalExpression}\"",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1E3A8A),
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Closing Session Summary Card
                if (eval != null && eval.isSessionSummary) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PastelTokens.TintLavenderBg,
                        border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nova_session_summary_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "🏆 Session Summary & Next Steps",
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PastelTokens.DeepIndigoText
                            )
                            eval.improvementSuggestions.take(3).forEach { tip ->
                                Text(
                                    text = "• $tip",
                                    fontSize = 12.sp,
                                    color = PastelTokens.MidVioletText,
                                    lineHeight = 17.sp
                                )
                            }
                            if (onChooseAnotherTopic != null || onRestartSession != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (onChooseAnotherTopic != null) {
                                        Button(
                                            onClick = onChooseAnotherTopic,
                                            colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("summary_choose_topic_btn")
                                        ) {
                                            Text(
                                                "Next Topic",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    if (onRestartSession != null) {
                                        OutlinedButton(
                                            onClick = onRestartSession,
                                            border = BorderStroke(1.2.dp, PastelTokens.RoyalPurple),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("summary_restart_btn")
                                        ) {
                                            Text(
                                                "Practise Again",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PastelTokens.RoyalPurple,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Soft lavender "Tap to hear Nova speak" bar with purple speaker button & waveform
                if (!message.audioPrompt.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFEDE2FF))
                            .border(1.2.dp, Color(0xFFDCC9FF), RoundedCornerShape(50))
                            .clickable { onPlayAudio(message.audioPrompt) }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFFA855F7), Color(0xFF6B21E8))
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = if (isPlayingAudio) Icons.Rounded.GraphicEq else Icons.Rounded.VolumeUp,
                                    contentDescription = "Tap to listen",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(Modifier.width(10.dp))

                            Text(
                                text = if (isPlayingAudio) "Nova is speaking..." else "Tap to hear Nova speak",
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF5D40A0)
                            )

                            Spacer(Modifier.weight(1f))

                            AudioBarWaveformMini(isActive = isPlayingAudio)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Student Chat Bubble aligned right (glossy royal purple gradient)
 */
@Composable
fun StudentChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomEnd = 20.dp, bottomStart = 20.dp),
                    ambientColor = Color(0xFF6B21E8).copy(alpha = 0.35f),
                    spotColor = Color(0xFF6B21E8).copy(alpha = 0.35f)
                )
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomEnd = 20.dp, bottomStart = 20.dp))
                .background(PastelTokens.PrimaryPurpleGrad)
                .border(1.4.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomEnd = 20.dp, bottomStart = 20.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column {
                Text(
                    text = message.text,
                    fontFamily = BodyFontFamily,
                    fontSize = 14.sp,
                    color = Color.White,
                    lineHeight = 20.sp
                )
                if (message.evaluation != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "🎯 CEFR: ${message.evaluation.cefrLevel} (${message.evaluation.overallScore}%)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDE68A)
                    )
                }
            }
        }
    }
}

/**
 * Animated purple audio waveform visualizer lines matching screenshot
 */
@Composable
fun ChatWaveformVisualizer(
    modifier: Modifier = Modifier,
    isActive: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform")
    val heights = listOf(8, 16, 26, 14, 34, 22, 12, 28, 18, 10)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        heights.forEachIndexed { idx, baseH ->
            val animFactor by infiniteTransition.animateFloat(
                initialValue = 0.6f,
                targetValue = 1.4f,
                animationSpec = infiniteRepeatable(
                    animation = tween(400 + idx * 80, easing = EaseInOutSine),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar_$idx"
            )

            val currentH = if (isActive) (baseH * animFactor).coerceIn(6f, 38f) else baseH.toFloat()

            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .width(3.4.dp)
                    .height(currentH.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF9333EA), Color(0xFF6B21E8))
                        )
                    )
            )
        }
    }
}

/**
 * Mini royal purple audio bar waveform inside speech bubble
 */
@Composable
fun AudioBarWaveformMini(isActive: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "mini_wave")
    val heights = listOf(6, 12, 18, 14, 24, 16, 10, 18, 12, 6)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        heights.forEachIndexed { idx, h ->
            val animFactor by infiniteTransition.animateFloat(
                initialValue = 0.5f,
                targetValue = 1.3f,
                animationSpec = infiniteRepeatable(
                    animation = tween(350 + idx * 60, easing = EaseInOutSine),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "mini_bar_$idx"
            )

            val currentH = if (isActive) (h * animFactor).coerceIn(4f, 24f) else h.toFloat()

            Box(
                modifier = Modifier
                    .width(2.6.dp)
                    .height(currentH.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF6B21E8))
            )
        }
    }
}

/**
 * Bottom 4 Frosted White Action Pill Buttons (Hint | Example | Translate | Next)
 */
@Composable
fun ActionPillButton(
    icon: String,
    label: String,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .shadow(
                elevation = 5.dp,
                shape = RoundedCornerShape(50),
                ambientColor = Color(0xFF7C3AED).copy(alpha = 0.2f),
                spotColor = Color(0xFF7C3AED).copy(alpha = 0.2f)
            )
            .clip(RoundedCornerShape(50))
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF3EBFF).copy(alpha = 0.94f))
                )
            )
            .border(1.6.dp, borderColor, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag("action_pill_${label.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(text = icon, fontSize = 15.sp)
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                fontFamily = DisplayFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = PastelTokens.DeepIndigoText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =========================================================================
// DATA MODELS & QUESTION REPOSITORY
// =========================================================================

typealias ChatMessage = com.example.data.model.NovaChatMessage

data class TopicLessonQuestion(
    val questionNumber: Int,
    val questionText: String,
    val hintText: String,
    val exampleAnswers: List<String>,
    val assameseTranslation: String,
    val bengaliHindiTranslation: String
)

fun getQuestionsForTopic(topic: SpeakingPrompt): List<TopicLessonQuestion> {
    val q1Text = topic.question.ifBlank { "When do you usually go to school?" }
    val q1Tip = topic.followUpTip.ifBlank { "Use 'at' for clock times and 'in the morning' or 'on weekdays'." }
    return when {
        topic.title.contains("Time Words", ignoreCase = true) || topic.id == "topic_time_words" -> {
            val isSchoolQ1 = q1Text.contains("school", ignoreCase = true)
            listOf(
                TopicLessonQuestion(
                    questionNumber = 1,
                    questionText = q1Text,
                    hintText = q1Tip,
                    exampleAnswers = if (isSchoolQ1) {
                        listOf(
                            "I usually go to school at 8:00 AM on weekdays.",
                            "I leave for school at 8:30 in the morning."
                        )
                    } else {
                        com.example.util.ExampleAnswerGenerator.generateForQuestion(q1Text, topic)
                    },
                    assameseTranslation = if (isSchoolQ1) {
                        "তুমি সাধাৰণতে কেতিয়া স্কুললৈ যোৱা?"
                    } else {
                        com.example.util.AssameseTranslator.translate(q1Text).assameseText
                    },
                    bengaliHindiTranslation = if (isSchoolQ1) {
                        "তুমি সাধারণত কখন স্কুলে যাও? / आप आमतौर पर स्कूल कब जाते हैं?"
                    } else {
                        com.example.util.AssameseTranslator.getBengaliHindiGuidance(q1Text)
                    }
                ),
                TopicLessonQuestion(
                    questionNumber = 2,
                    questionText = "What time do you wake up in the morning?",
                    hintText = "Use 'in the morning' and 'at [time]': 'I wake up at 6:30 AM.'",
                    exampleAnswers = listOf(
                        "I usually wake up at 6:30 in the morning every day.",
                        "On weekends, I wake up a bit later at 8:00 AM."
                    ),
                    assameseTranslation = "তুমি ৰাতিপুৱা কেইবজাত সাৰ পোৱা?",
                    bengaliHindiTranslation = "তুমি সকালে কখন ওঠো? / आप सुबह कितने बजे उठते हैं?"
                ),
                TopicLessonQuestion(
                    questionNumber = 3,
                    questionText = "What activities do you like doing on Sundays?",
                    hintText = "Use 'on' with days of the week: 'On Sundays, I like to...'",
                    exampleAnswers = listOf(
                        "On Sundays, I enjoy playing football with my friends in the evening.",
                        "On Sundays, I spend time reading books and helping my parents."
                    ),
                    assameseTranslation = "দেওবাৰে তুমি কি কৰিবলৈ ভাল পোৱা?",
                    bengaliHindiTranslation = "রবিবারে তুমি কী করতে ভালোবাসো? / रविवार को आप क्या करना पसंद करते हैं?"
                ),
                TopicLessonQuestion(
                    questionNumber = 4,
                    questionText = "In which month is your birthday, and what do you do on that day?",
                    hintText = "Use 'in' for months and 'on' for days: 'My birthday is in October. On that day...'",
                    exampleAnswers = listOf(
                        "My birthday is in March. On that day, I celebrate with my family.",
                        "It is in November, and we always share sweets with neighbors."
                    ),
                    assameseTranslation = "তোমাৰ জন্মদিন কোন মাহত, আৰু সেইদিনা তুমি কি কৰা?",
                    bengaliHindiTranslation = "তোমার জন্মদিন কোন মাসে? / आपका जन्मदिन किस महीने में है?"
                ),
                TopicLessonQuestion(
                    questionNumber = 5,
                    questionText = "Where will you be at midnight on New Year's Eve?",
                    hintText = "Use 'at midnight' and 'in January': 'At midnight, I will be...'",
                    exampleAnswers = listOf(
                        "At midnight, I will be watching the fireworks countdown with my family.",
                        "I'll be at home enjoying dinner and wishing my friends a Happy New Year."
                    ),
                    assameseTranslation = "নতুন বছৰৰ নিশা ১২ বজাত তুমি ক'ত থাকিবা?",
                    bengaliHindiTranslation = "নতুন বছরের মধ্যরাতে তুমি কোথায় থাকবে? / नए साल की आधी रात को आप कहाँ होंगे?"
                )
            )
        }
        else -> {
            // Generates 5 structured progressive questions for any chosen topic
            listOf(
                TopicLessonQuestion(
                    questionNumber = 1,
                    questionText = topic.question,
                    hintText = topic.followUpTip.ifBlank { "Express your core thoughts clearly using complete sentences." },
                    exampleAnswers = com.example.util.ExampleAnswerGenerator.generateForQuestion(topic.question, topic),
                    assameseTranslation = com.example.util.AssameseTranslator.translate(topic.question).assameseText,
                    bengaliHindiTranslation = com.example.util.AssameseTranslator.getBengaliHindiGuidance(topic.question)
                ),
                TopicLessonQuestion(
                    questionNumber = 2,
                    questionText = "Why is ${topic.title} important to you personally?",
                    hintText = "Use connecting phrases like 'Firstly', 'In addition', or 'Because of this'.",
                    exampleAnswers = listOf(
                        "It is very important to me because it broadens my perspective.",
                        "Firstly, it allows me to stay productive and connect with people."
                    ),
                    assameseTranslation = "এইটো তোমাৰ বাবে কিয় গুৰুত্বপূৰ্ণ?",
                    bengaliHindiTranslation = "এটা আপনার কাছে কেন গুরুত্বপূর্ণ?"
                ),
                TopicLessonQuestion(
                    questionNumber = 3,
                    questionText = "Can you share a specific memorable moment related to this?",
                    hintText = "Use past tense verbs: 'I visited', 'I experienced', 'We organized'.",
                    exampleAnswers = listOf(
                        "A few months ago, I had a great opportunity to explore this directly.",
                        "One memorable moment was last summer when I participated with my classmates."
                    ),
                    assameseTranslation = "এই সন্দৰ্ভত এটা স্মৰণীয় মুহূৰ্ত ক'ব পাৰিবানে?",
                    bengaliHindiTranslation = "এই বিষয়ে একটি স্মরণীয় ঘটনা বলুন।"
                ),
                TopicLessonQuestion(
                    questionNumber = 4,
                    questionText = "What challenges do beginners face with ${topic.title}, and how can they improve?",
                    hintText = "Use suggestion phrases: 'In my view', 'They should practice regularly'.",
                    exampleAnswers = listOf(
                        "Many people feel hesitant at first, but daily practice builds confidence.",
                        "The primary hurdle is vocabulary, which can be improved by reading and speaking."
                    ),
                    assameseTranslation = "নতুনসকলে কি কি অসুবিধাৰ সন্মুখীন হয়?",
                    bengaliHindiTranslation = "নতুনদের কী কী সমস্যা হতে পারে?"
                ),
                TopicLessonQuestion(
                    questionNumber = 5,
                    questionText = "What are your future goals or plans related to ${topic.title}?",
                    hintText = "Use future transitions: 'In the coming year, I intend to...', 'My ultimate goal is...'",
                    exampleAnswers = listOf(
                        "In the coming year, I aim to achieve complete conversational fluency.",
                        "My goal is to master this skill so I can collaborate internationally."
                    ),
                    assameseTranslation = "ভৱিষ্যতে তোমাৰ পৰিকল্পনা কি?",
                    bengaliHindiTranslation = "ভবিষ্যতে আপনার পরিকল্পনা কী?"
                )
            )
        }
    }
}

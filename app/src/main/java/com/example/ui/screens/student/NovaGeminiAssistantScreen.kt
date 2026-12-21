package com.example.ui.screens.student

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.NovaChatMessage
import com.example.service.SpeechState
import com.example.ui.MainViewModel
import com.example.ui.StudentTab
import com.example.ui.components.NovaRichMessageContent
import com.example.ui.components.NovaRichTextFormatter
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.PastelGlassCard
import com.example.ui.theme.PastelTokens
import com.example.util.NovaAttachment
import com.example.util.NovaAttachmentHelper
import kotlinx.coroutines.launch

@Composable
fun NovaGeminiAssistantScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentUser by viewModel.currentUser.collectAsState()
    val messages by viewModel.novaGeminiMessages.collectAsState()
    val chatHistory by viewModel.novaGeminiHistory.collectAsState()
    val activeSessionId by viewModel.activeNovaGeminiSessionId.collectAsState()
    val isThinking by viewModel.isNovaGeminiThinking.collectAsState()
    val isStreaming by viewModel.isNovaGeminiStreaming.collectAsState()
    val activeMode by viewModel.novaGeminiMode.collectAsState()
    val responseLanguage by viewModel.novaGeminiLanguage.collectAsState()
    val isGeminiConfigured by viewModel.isGeminiConfigured.collectAsState()
    val voiceReplyEnabled by viewModel.aiVoiceReplyEnabled.collectAsState()
    val selectedPersona by viewModel.novaVoicePersona.collectAsState()
    val selectedSpeed by viewModel.voiceSpeedPreset.collectAsState()
    val activeVoiceLabel by viewModel.activeVoiceLabel.collectAsState()
    val cloudHumanVoiceEnabled by viewModel.cloudHumanVoiceEnabled.collectAsState()
    val speechState by viewModel.speechManager.speechState.collectAsState()
    val isTtsSpeaking by viewModel.ttsManager.isSpeaking.collectAsState()
    val pendingAttachments by viewModel.pendingNovaAttachments.collectAsState()
    val messageThumbnails by viewModel.novaAttachmentThumbnails.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var activeSpeakingMessageId by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isProcessingAttachment by remember { mutableStateOf(false) }
    var showAttachmentOptions by remember { mutableStateOf(false) }
    var showVoiceStudio by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showLanguageMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    BackHandler { viewModel.selectStudentTab(StudentTab.HOME) }

    LaunchedEffect(Unit) { viewModel.loadNovaGeminiSession() }

    LaunchedEffect(messages.size, isThinking, isStreaming) {
        if (messages.size > 1) {
            val total = messages.size + if (isThinking && !isStreaming) 1 else 0
            if (total > 0) listState.animateScrollToItem(total - 1)
        }
    }

    LaunchedEffect(isTtsSpeaking) {
        if (!isTtsSpeaking) activeSpeakingMessageId = null
    }

    fun handlePickedUri(uri: Uri, forceImage: Boolean = false, overrideName: String? = null) {
        coroutineScope.launch {
            isProcessingAttachment = true
            val result = NovaAttachmentHelper.loadAttachmentFromUri(
                context = context,
                uri = uri,
                forceImage = forceImage,
                overrideName = overrideName
            )
            isProcessingAttachment = false
            result.onSuccess { attachment ->
                viewModel.addNovaAttachment(attachment)
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Could not attach file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startSpeakingPractice()
        else Toast.makeText(context, "Microphone permission is needed for voice prompts", Toast.LENGTH_SHORT).show()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handlePickedUri(uri, forceImage = true)
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) handlePickedUri(uri, forceImage = false)
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUri
        pendingCameraUri = null
        if (success && captured != null) {
            handlePickedUri(
                uri = captured,
                forceImage = true,
                overrideName = "Camera_${System.currentTimeMillis() % 10000}.jpg"
            )
        }
    }

    fun launchCameraCapture() {
        try {
            val uri = NovaAttachmentHelper.createCameraImageUri(context)
            pendingCameraUri = uri
            cameraCaptureLauncher.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(context, "Camera unavailable on this device", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraCapture()
        else Toast.makeText(context, "Camera permission is needed to take a photo", Toast.LENGTH_SHORT).show()
    }

    val isListening = speechState is SpeechState.Listening
    val modes = remember {
        listOf(
            "General AI" to "✨",
            "Study & Math" to "🧠",
            "Coding & Tech" to "💻",
            "Creative & Ideas" to "💡",
            "Translator" to "🔤",
            "Writing Coach" to "📝",
            "Speaking Tutor" to "🗣️",
            "Grammar Fix" to "✍️",
            "Roleplay" to "🎭"
        )
    }

    val starterPrompts = remember {
        listOf(
            StarterPrompt("🧠 Explain Any Concept", "Explain how black holes work in simple words with an everyday example."),
            StarterPrompt("📐 Math Step-by-Step", "Solve 3x + 7 = 28 step-by-step and explain how to check the answer."),
            StarterPrompt("💻 Coding & Tech Help", "Write a simple Python program to check if a number is prime and explain it."),
            StarterPrompt("💡 Creative & Languages", "Give me 5 creative science project ideas, or translate any sentence to Assamese/Hindi.")
        )
    }

    val studentProfile by viewModel.studentProfile.collectAsState()
    val selectedAvatarId by viewModel.selectedStudentAvatarId.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("nova_gemini_assistant_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
        ) {
            // 1. Shared Speakly Brand Header
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                StudentBrandHeader(
                    xpPoints = studentProfile.xpPoints,
                    avatarRes = resolveStudentAvatarDrawable(selectedAvatarId),
                    lightTextOnDarkHeader = false,
                    onAvatarClick = { viewModel.selectStudentTab(StudentTab.PROFILE) }
                )
            }

            // Compact Nova controls row (Voice Studio, History, Sound, New Chat)
            NovaAssistantTopBar(
                voicePersonaName = selectedPersona.displayName,
                voiceAccentLabel = selectedPersona.shortAccentLabel,
                isSpeaking = isTtsSpeaking,
                voiceReplyEnabled = voiceReplyEnabled,
                historyCount = chatHistory.size,
                onOpenVoiceStudio = { showVoiceStudio = true },
                onToggleVoice = { viewModel.setAiVoiceReplyEnabled(!voiceReplyEnabled) },
                onOpenHistory = { showHistorySheet = true },
                onNewChat = {
                    val savedPrevious = viewModel.clearNovaGeminiSession()
                    if (savedPrevious) {
                        Toast.makeText(context, "Previous chat saved to History", Toast.LENGTH_SHORT).show()
                    }
                }
            )

        // 2. Mode Chips + Response Language Selector Strip
        val languageOptions = remember {
            listOf(
                "Auto" to "🌐 Auto",
                "Assamese" to "অসমীয়া",
                "English" to "English",
                "Hindi" to "हिन्दी",
                "Bengali" to "বাংলা"
            )
        }
        val activeLanguageLabel = languageOptions.firstOrNull { it.first == responseLanguage }?.second ?: "🌐 Auto"

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                Box {
                    val isCustomLang = responseLanguage != "Auto"
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isCustomLang) PastelTokens.RoyalPurple else Color.White.copy(alpha = 0.92f),
                        border = BorderStroke(
                            1.2.dp,
                            if (isCustomLang) Color.White.copy(alpha = 0.7f) else PastelTokens.CardBorder
                        ),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .clickable { showLanguageMenu = true }
                            .testTag("nova_language_selector_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = "Response Language",
                                tint = if (isCustomLang) Color.White else PastelTokens.RoyalPurple,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$activeLanguageLabel ▾",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isCustomLang) Color.White else PastelTokens.DeepIndigoText
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showLanguageMenu,
                        onDismissRequest = { showLanguageMenu = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        languageOptions.forEach { (key, label) ->
                            val isSelected = responseLanguage == key
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (key == "Assamese") "অসমীয়া (Assamese)" else label,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) PastelTokens.RoyalPurple else PastelTokens.DeepIndigoText
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = PastelTokens.RoyalPurple,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    viewModel.setNovaGeminiLanguage(key)
                                    showLanguageMenu = false
                                    val confirmLabel = if (key == "Assamese") "অসমীয়া (Assamese)" else key
                                    Toast.makeText(context, "Nova AI language: $confirmLabel", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }

            items(modes) { (modeName, emoji) ->
                val selected = activeMode == modeName
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) Color.Transparent else Color.White.copy(alpha = 0.92f),
                    border = BorderStroke(
                        1.2.dp,
                        if (selected) Color.White.copy(alpha = 0.7f) else PastelTokens.CardBorder
                    ),
                    shadowElevation = if (selected) 5.dp else 2.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .then(
                            if (selected) Modifier.background(PastelTokens.PrimaryPurpleGrad)
                            else Modifier
                        )
                        .clickable { viewModel.setNovaGeminiMode(modeName) }
                        .testTag("nova_mode_${modeName.lowercase().replace(" ", "_")}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(text = emoji, fontSize = 12.5.sp)
                        Text(
                            text = modeName,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else PastelTokens.DeepIndigoText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // 3. Conversation Stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.size <= 1) {
                item {
                    NovaGeminiHeroCard(
                        studentName = currentUser.name.ifBlank { "Friend" },
                        starterPrompts = starterPrompts,
                        onPromptClick = { viewModel.sendNovaGeminiMessage(it) }
                    )
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                if (msg.isNova) {
                    val isThisPlaying = isTtsSpeaking && activeSpeakingMessageId == msg.id
                    NovaGeminiResponseCard(
                        message = msg,
                        isPlayingAudio = isThisPlaying,
                        onToggleAudio = {
                            if (isThisPlaying) {
                                viewModel.ttsManager.stop()
                                activeSpeakingMessageId = null
                            } else {
                                activeSpeakingMessageId = msg.id
                                viewModel.speakAudio(NovaRichTextFormatter.formatForSpeech(msg.text))
                            }
                        },
                        onCopy = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val cleanCopy = NovaRichTextFormatter.formatForPlainCopy(msg.text)
                            clipboard.setPrimaryClip(ClipData.newPlainText("Nova AI Response", cleanCopy))
                            Toast.makeText(context, "Copied clean solution to clipboard", Toast.LENGTH_SHORT).show()
                        }
                    )
                } else {
                    NovaGeminiUserBubble(
                        message = msg,
                        thumbnail = messageThumbnails[msg.id]
                    )
                }
            }
            }

            if (isThinking && !isStreaming) {
                item { NovaThinkingIndicator() }
            }
        }

        // 4. Expandable Camera / Image / File Sheet when '+' is tapped + Pending Attachments
        AnimatedVisibility(visible = showAttachmentOptions) {
            PastelGlassCard(
                shape = RoundedCornerShape(20.dp),
                borderColor = PastelTokens.CardBorderStrong,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .testTag("nova_gemini_attachment_menu")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ComposerActionChip(
                        icon = Icons.Rounded.PhotoCamera,
                        label = "Camera",
                        accentColor = Color(0xFF38BDF8),
                        testTag = "nova_gemini_camera_btn",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showAttachmentOptions = false
                            val hasCam = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCam) launchCameraCapture()
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    )
                    ComposerActionChip(
                        icon = Icons.Rounded.Image,
                        label = "Image",
                        accentColor = Color(0xFFC084FC),
                        testTag = "nova_gemini_image_btn",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showAttachmentOptions = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                    ComposerActionChip(
                        icon = Icons.Rounded.AttachFile,
                        label = "File",
                        accentColor = Color(0xFF34D399),
                        testTag = "nova_gemini_file_btn",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showAttachmentOptions = false
                            filePickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/*",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "image/*",
                                    "*/*"
                                )
                            )
                        }
                    )
                }
            }
        }

        AnimatedVisibility(visible = pendingAttachments.isNotEmpty() || isProcessingAttachment) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(pendingAttachments, key = { it.id }) { att ->
                    PendingAttachmentChip(
                        attachment = att,
                        onRemove = { viewModel.removeNovaAttachment(att.id) }
                    )
                }
                if (isProcessingAttachment) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1E1B4B),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(strokeWidth = 2.dp, color = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                                Text("Preparing...", fontSize = 11.sp, color = Color(0xFFBAE6FD))
                            }
                        }
                    }
                }
            }
        }

        // 5. Frosted White Pill Input Bar: [Mic] [+] [Ask Nova AI anything...] [Send]
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.96f),
            border = BorderStroke(1.4.dp, PastelTokens.CardBorderStrong),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("nova_gemini_input_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 7.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mic Icon Button (Purple circle matching screenshot)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isListening) Brush.linearGradient(listOf(PastelTokens.SoftRed, Color(0xFFDC2626)))
                            else PastelTokens.PrimaryPurpleVerticalGrad
                        )
                        .clickable {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (isListening) viewModel.stopSpeakingPractice()
                            else if (hasPerm) viewModel.startSpeakingPractice()
                            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                        .testTag("nova_gemini_mic_btn")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isListening) "Stop Listening" else "Voice Prompt",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(Modifier.width(5.dp))

                // '+' Plus Icon Button (Camera / Image / File attachments)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(PastelTokens.TintLavenderBg)
                        .border(1.dp, PastelTokens.CardBorder, CircleShape)
                        .clickable { showAttachmentOptions = !showAttachmentOptions }
                        .testTag("nova_gemini_plus_btn")
                ) {
                    Icon(
                        imageVector = if (showAttachmentOptions) Icons.Rounded.Close else Icons.Rounded.Add,
                        contentDescription = if (showAttachmentOptions) "Close attachments" else "Attach camera, image or file",
                        tint = PastelTokens.RoyalPurple,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Spacer(Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 5.dp)
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = if (isListening) "Listening... speak now" else "Ask Nova AI anything...",
                            color = if (isListening) PastelTokens.RoyalPurple else PastelTokens.MutedLavenderText,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp, lineHeight = 20.sp),
                        maxLines = 4,
                        cursorBrush = SolidColor(PastelTokens.RoyalPurple),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if ((inputText.isNotBlank() || pendingAttachments.isNotEmpty()) && !isThinking) {
                                    val prompt = inputText.trim()
                                    inputText = ""
                                    showAttachmentOptions = false
                                    viewModel.sendNovaGeminiMessage(prompt)
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nova_gemini_text_field")
                    )
                }

                Spacer(Modifier.width(6.dp))

                val canSend = (inputText.isNotBlank() || pendingAttachments.isNotEmpty()) && !isThinking && !isProcessingAttachment
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isThinking -> SolidColor(PastelTokens.SoftRed)
                                canSend -> PastelTokens.PrimaryPurpleVerticalGrad
                                else -> Brush.linearGradient(listOf(Color(0xFFB388FF), Color(0xFF9155FD)))
                            }
                        )
                        .clickable(enabled = isThinking || canSend) {
                            if (isThinking) {
                                viewModel.stopNovaGeminiGeneration()
                            } else {
                                val prompt = inputText.trim()
                                inputText = ""
                                showAttachmentOptions = false
                                viewModel.sendNovaGeminiMessage(prompt)
                            }
                        }
                        .testTag("nova_gemini_send_btn")
                ) {
                    Icon(
                        imageVector = if (isThinking) Icons.Rounded.Stop else Icons.Rounded.Send,
                        contentDescription = if (isThinking) "Stop generating" else "Send Prompt",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        // 6. Indian Female Voice Studio Dialog
        if (showVoiceStudio) {
            com.example.ui.components.NovaVoiceStudioDialog(
                selectedPersona = selectedPersona,
                activeVoiceLabel = activeVoiceLabel,
                voiceReplyEnabled = voiceReplyEnabled,
                cloudHumanVoiceEnabled = cloudHumanVoiceEnabled,
                isSpeaking = isTtsSpeaking,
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
        }

        // 7. Gemini-style Left-Side Chat History Drawer
        NovaGeminiHistoryDrawerOverlay(
            visible = showHistorySheet,
            history = chatHistory,
            activeSessionId = activeSessionId,
            onSelectSession = { sessionId ->
                viewModel.openNovaGeminiHistorySession(sessionId)
            },
            onStartNewChat = {
                val savedPrevious = viewModel.clearNovaGeminiSession()
                if (savedPrevious) {
                    Toast.makeText(context, "Previous chat saved to History", Toast.LENGTH_SHORT).show()
                }
            },
            onDeleteSession = { sessionId ->
                viewModel.deleteNovaGeminiHistorySession(sessionId)
                Toast.makeText(context, "Chat deleted from History", Toast.LENGTH_SHORT).show()
            },
            onClearAllHistory = {
                viewModel.clearAllNovaGeminiHistory()
                Toast.makeText(context, "Chat history cleared", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showHistorySheet = false }
        )
    }
}

private data class StarterPrompt(val title: String, val prompt: String)

@Composable
private fun NovaAssistantTopBar(
    voicePersonaName: String,
    voiceAccentLabel: String,
    isSpeaking: Boolean,
    voiceReplyEnabled: Boolean,
    historyCount: Int,
    onOpenVoiceStudio: () -> Unit,
    onToggleVoice: () -> Unit,
    onOpenHistory: () -> Unit,
    onNewChat: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, PastelTokens.CardBorder),
            modifier = Modifier
                .clickable { onOpenVoiceStudio() }
                .testTag("nova_voice_selector_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = "Change Voice",
                    tint = PastelTokens.RoyalPurple,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (isSpeaking) "$voicePersonaName speaking..." else "$voicePersonaName • $voiceAccentLabel ▾",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = PastelTokens.DeepIndigoText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenHistory,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("nova_gemini_history_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = "Chat History",
                    tint = if (historyCount > 0) PastelTokens.RoyalPurple else PastelTokens.MidVioletText,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onToggleVoice,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("nova_gemini_voice_toggle_btn")
            ) {
                Icon(
                    if (voiceReplyEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    if (voiceReplyEnabled) "Disable Voice Reply" else "Enable Voice Reply",
                    tint = if (voiceReplyEnabled) PastelTokens.RoyalPurple else PastelTokens.MutedLavenderText,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onNewChat,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("nova_gemini_new_chat_btn")
            ) {
                Icon(
                    Icons.Rounded.AddComment,
                    "New Chat",
                    tint = PastelTokens.RoyalPurple,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ComposerActionChip(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.2.dp, PastelTokens.CardBorder),
        modifier = modifier
            .defaultMinSize(minHeight = 42.dp)
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(text = label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PendingAttachmentChip(
    attachment: NovaAttachment,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (attachment.previewBitmap != null) {
                Image(
                    bitmap = attachment.previewBitmap.asImageBitmap(),
                    contentDescription = attachment.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                )
            } else {
                Icon(Icons.Rounded.Description, attachment.displayName, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.widthIn(max = 120.dp)) {
                Text(attachment.displayName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (attachment.sizeLabel.isNotBlank()) {
                    Text(attachment.sizeLabel, fontSize = 9.5.sp, color = PastelTokens.MidVioletText, maxLines = 1)
                }
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Rounded.Close, "Remove attachment", tint = PastelTokens.SoftRed, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun NovaGeminiHeroCard(
    studentName: String,
    starterPrompts: List<StarterPrompt>,
    onPromptClick: (String) -> Unit
) {
    val firstName = studentName.trim().ifBlank { "Friend" }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Frosted Lavender Hero Banner with waving AI robot left
        PastelGlassCard(
            shape = RoundedCornerShape(24.dp),
            backgroundBrush = Brush.horizontalGradient(
                listOf(Color(0xFFEBD9FF), Color(0xFFF6EBFF), Color(0xFFF9E5FA))
            ),
            borderColor = PastelTokens.CardBorderStrong,
            elevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.nova_banner_robot_1797765849445),
                    contentDescription = "Nova AI Robot",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Hello $firstName,\nask Nova AI anything",
                            fontFamily = DisplayFontFamily,
                            fontSize = 17.sp,
                            lineHeight = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = PastelTokens.DeepIndigoText,
                            modifier = Modifier.weight(1f)
                        )
                        Text("✨", fontSize = 18.sp)
                    }
                    Text(
                        text = "Science, Math, Coding, GK, Writing, Photos & English",
                        fontFamily = BodyFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = PastelTokens.MidVioletText
                    )
                }
            }
        }

        // Suggested Starter Prompt Cards matching screenshot
        val promptStyles = listOf(
            Triple(Icons.Rounded.Psychology, Color(0xFFF472B6), PastelTokens.TintLavenderBg),
            Triple(Icons.Rounded.Calculate, Color(0xFF6366F1), PastelTokens.TintBlueBg),
            Triple(Icons.Rounded.Code, Color(0xFF0EA5E9), PastelTokens.TintCyanBg),
            Triple(Icons.Rounded.Palette, Color(0xFFF59E0B), PastelTokens.TintPeachBg),
            Triple(Icons.Rounded.PhotoCamera, Color(0xFFA855F7), PastelTokens.TintPinkBg)
        )
        starterPrompts.forEachIndexed { index, item ->
            val (icon, iconTint, circleBg) = promptStyles[index % promptStyles.size]
            val cleanTitle = item.title.replace(Regex("^[^A-Za-z0-9]+\\s*"), "")
            PastelGlassCard(
                shape = RoundedCornerShape(22.dp),
                backgroundBrush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF7F0FF).copy(alpha = 0.95f))
                ),
                borderColor = PastelTokens.CardBorder,
                elevation = 5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPromptClick(item.prompt) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(circleBg)
                            .border(1.5.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = cleanTitle,
                            tint = iconTint,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            cleanTitle,
                            fontFamily = DisplayFontFamily,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            item.prompt,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = PastelTokens.MidVioletText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(PastelTokens.TintLavenderBg)
                            .border(1.dp, PastelTokens.CardBorderStrong, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = "Ask",
                            tint = PastelTokens.RoyalPurple,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NovaGeminiUserBubble(message: NovaChatMessage, thumbnail: Bitmap?) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            color = Color.Transparent,
            shadowElevation = 4.dp,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                .background(PastelTokens.PrimaryPurpleGrad)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = message.attachmentLabel ?: "Attached photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp).clip(RoundedCornerShape(12.dp))
                    )
                }
                if (!message.attachmentLabel.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.22f)) {
                        Text(
                            text = message.attachmentLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                SelectionContainer {
                    Text(text = message.text, fontSize = 14.sp, color = Color.White, lineHeight = 20.sp)
                }
            }
        }
    }
}

@Composable
private fun NovaGeminiResponseCard(
    message: NovaChatMessage,
    isPlayingAudio: Boolean,
    onToggleAudio: () -> Unit,
    onCopy: () -> Unit
) {
    PastelGlassCard(
        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
        backgroundBrush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF3ECFF).copy(alpha = 0.95f))
        ),
        borderColor = PastelTokens.CardBorderStrong,
        elevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(16.dp))
                Text("Nova AI", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                if (!message.hint.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(8.dp), color = PastelTokens.TintLavenderBg) {
                        Text(message.hint, fontSize = 10.sp, color = PastelTokens.MidVioletText, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            SelectionContainer {
                NovaRichMessageContent(rawText = message.text, darkTheme = false)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = PastelTokens.TintLavenderBg,
                    border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp).clickable { onToggleAudio() }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(if (isPlayingAudio) Icons.Rounded.Stop else Icons.Rounded.VolumeUp, if (isPlayingAudio) "Stop Audio" else "Listen", tint = PastelTokens.RoyalPurple, modifier = Modifier.size(15.dp))
                        Text(if (isPlayingAudio) "Stop" else "Listen", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = PastelTokens.TintLavenderBg,
                    border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp).clickable { onCopy() }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.ContentCopy, "Copy response", tint = PastelTokens.RoyalPurple, modifier = Modifier.size(14.dp))
                        Text("Copy", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                    }
                }
            }
        }
    }
}

@Composable
private fun NovaThinkingIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "nova_thinking")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(650, easing = EaseInOutSine), repeatMode = RepeatMode.Reverse),
        label = "thinking_alpha"
    )
    PastelGlassCard(
        shape = RoundedCornerShape(18.dp),
        borderColor = PastelTokens.SoftViolet.copy(alpha = alpha),
        modifier = Modifier.fillMaxWidth(0.75f)
    ) {
        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(strokeWidth = 2.dp, color = PastelTokens.RoyalPurple, modifier = Modifier.size(16.dp))
            Text("Nova AI is thinking...", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.DeepIndigoText.copy(alpha = alpha))
        }
    }
}

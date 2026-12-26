package com.example.ui.screens.common

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DialogueTurn
import com.example.data.model.PronunciationDrill
import com.example.data.model.Role
import com.example.data.model.RoleplayScenario
import com.example.data.model.SpeakingPrompt
import com.example.data.model.SpeakingWeek
import com.example.data.model.VocabularyWord
import com.example.service.PhoneticsAiEngine
import com.example.ui.MainViewModel
import com.example.ui.theme.*

private val speakingFieldTextStyle = TextStyle(
    color = PastelTokens.DeepIndigoText,
    fontSize = 14.sp
)

@Composable
private fun speakingPastelFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = PastelTokens.DeepIndigoText,
    unfocusedTextColor = PastelTokens.DeepIndigoText,
    disabledTextColor = PastelTokens.MutedLavenderText,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
    focusedBorderColor = PastelTokens.RoyalPurple,
    unfocusedBorderColor = PastelTokens.CardBorderStrong,
    focusedLabelColor = PastelTokens.RoyalPurple,
    unfocusedLabelColor = PastelTokens.MidVioletText,
    focusedPlaceholderColor = PastelTokens.MutedLavenderText,
    unfocusedPlaceholderColor = PastelTokens.MutedLavenderText,
    cursorColor = PastelTokens.RoyalPurple,
    focusedLeadingIconColor = PastelTokens.RoyalPurple,
    unfocusedLeadingIconColor = PastelTokens.MidVioletText,
    focusedTrailingIconColor = PastelTokens.MidVioletText,
    unfocusedTrailingIconColor = PastelTokens.MutedLavenderText
)

private val DestructiveRed = Color(0xFFBE123C)
private val DestructiveBg = Color(0xFFFFE4EC)
private val SuccessDeep = Color(0xFF065F46)
private val WarningDeep = Color(0xFF92400E)

enum class SpeakingManageTab(val title: String, val emoji: String) {
    SPEAKING_PROMPTS("Conversation Topics", "💬"),
    PHONETICS_DRILLS("Phonetics & Drills", "🎯"),
    VOCAB_ASSAMESE("Assamese Words", "📖"),
    ENGLISH_ADVENTURE("Adventure Worlds", "🗺️")
}

@Composable
fun SpeakingAndPhoneticsManagement(
    viewModel: MainViewModel,
    userRole: Role,
    modifier: Modifier = Modifier,
    initialTab: SpeakingManageTab = SpeakingManageTab.SPEAKING_PROMPTS
) {
    var currentTab by remember { mutableStateOf(initialTab) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    // Dialog States
    var showCreatePromptDialog by remember { mutableStateOf(false) }
    var editingPrompt by remember { mutableStateOf<SpeakingPrompt?>(null) }
    var promptToDelete by remember { mutableStateOf<SpeakingPrompt?>(null) }

    var selectedWeekFilter by remember { mutableStateOf<Int?>(null) }
    var showCreateWeekDialog by remember { mutableStateOf(false) }
    var editingWeek by remember { mutableStateOf<SpeakingWeek?>(null) }
    var weekToDelete by remember { mutableStateOf<SpeakingWeek?>(null) }

    var showCreateDrillDialog by remember { mutableStateOf(false) }
    var editingDrill by remember { mutableStateOf<PronunciationDrill?>(null) }
    var drillToDelete by remember { mutableStateOf<PronunciationDrill?>(null) }

    var showCreateRoleplayDialog by remember { mutableStateOf(false) }
    var roleplayToDelete by remember { mutableStateOf<RoleplayScenario?>(null) }

    var showCreateVocabDialog by remember { mutableStateOf(false) }
    var showImportExcelDialog by remember { mutableStateOf(false) }
    var vocabToDelete by remember { mutableStateOf<VocabularyWord?>(null) }

    val prompts by viewModel.speakingPrompts.collectAsState()
    val speakingWeeks by viewModel.speakingWeeks.collectAsState()
    val drills by viewModel.pronunciationDrills.collectAsState()
    val roleplays by viewModel.roleplays.collectAsState()
    val adventureWorlds by viewModel.adventureWorlds.collectAsState()
    val vocabularyWords by viewModel.vocabularyWords.collectAsState()
    val milestoneTarget by viewModel.novaMilestoneTarget.collectAsState()
    val cloudNotice by viewModel.cloudSyncNotice.collectAsState()
    val supabaseStatus by viewModel.supabaseStatus.collectAsState()
    val pendingVocabSyncCount by viewModel.pendingVocabularySyncCount.collectAsState()
    val isSyncingVocabulary by viewModel.isSyncingVocabulary.collectAsState()
    val isAdminSession by viewModel.isAdminSession.collectAsState()

    LaunchedEffect(cloudNotice) {
        cloudNotice?.let {
            toastMessage = it
            viewModel.clearCloudSyncNotice()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("speaking_phonetics_management_screen")
    ) {
        // Management Header Banner (Pastel Frosted Glass Card)
        Surface(
            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
            color = Color.White.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PastelTokens.PrimaryPurpleGrad)
                            .padding(1.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🎙️", fontSize = 21.sp)
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "AI Speaking & Phonetics",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            color = PastelTokens.DeepIndigoText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (userRole == Role.ADMIN) "Global Curriculum & Speech Admin"
                            else "Teacher Speech Course Management",
                            fontSize = 11.sp,
                            color = PastelTokens.MidVioletText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Contextual New Button (Purple gradient pill)
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PastelTokens.PrimaryPurpleGrad)
                            .clickable {
                                when (currentTab) {
                                    SpeakingManageTab.SPEAKING_PROMPTS -> showCreatePromptDialog = true
                                    SpeakingManageTab.PHONETICS_DRILLS -> showCreateDrillDialog = true
                                    SpeakingManageTab.VOCAB_ASSAMESE -> showCreateVocabDialog = true
                                    SpeakingManageTab.ENGLISH_ADVENTURE -> { /* Handled in AdventureWorldsManagementList */ }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("create_item_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when (currentTab) {
                                    SpeakingManageTab.SPEAKING_PROMPTS -> "New Topic"
                                    SpeakingManageTab.PHONETICS_DRILLS -> "New Drill"
                                    SpeakingManageTab.VOCAB_ASSAMESE -> "Add Word"
                                    SpeakingManageTab.ENGLISH_ADVENTURE -> "Adventure"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Segmented Tab Selector (Frosted lavender pill track)
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(PastelTokens.BgSoftLavender)
                        .border(1.dp, PastelTokens.CardBorder, RoundedCornerShape(14.dp))
                        .padding(vertical = 4.dp),
                    contentPadding = PaddingValues(horizontal = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(SpeakingManageTab.values().toList()) { tab ->
                        val isSelected = currentTab == tab
                        val count = when (tab) {
                            SpeakingManageTab.SPEAKING_PROMPTS -> prompts.size
                            SpeakingManageTab.PHONETICS_DRILLS -> drills.size
                            SpeakingManageTab.VOCAB_ASSAMESE -> vocabularyWords.size
                            SpeakingManageTab.ENGLISH_ADVENTURE -> adventureWorlds.size
                        }
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (isSelected) PastelTokens.RoyalPurple else Color.White,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(11.dp))
                                .clickable { currentTab = tab }
                                .testTag("manage_tab_${tab.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tab.emoji, fontSize = 13.sp)
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = tab.title,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) Color.White.copy(alpha = 0.24f)
                                            else PastelTokens.TintLavenderBg
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "$count",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else PastelTokens.RoyalPurple,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Action Toast Feedback
        AnimatedVisibility(visible = toastMessage != null) {
            toastMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PastelTokens.TintGreenBg,
                    border = BorderStroke(1.dp, PastelTokens.MintGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessDeep, modifier = Modifier.size(16.dp))
                            Text(msg, color = SuccessDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { toastMessage = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = SuccessDeep, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Tab Content
        when (currentTab) {
            SpeakingManageTab.SPEAKING_PROMPTS -> {
                PromptsManagementList(
                    prompts = prompts,
                    weeks = speakingWeeks,
                    selectedWeekFilter = selectedWeekFilter,
                    onSelectWeekFilter = { selectedWeekFilter = it },
                    onAddWeekClick = { showCreateWeekDialog = true },
                    onEditWeekClick = { editingWeek = it },
                    onDeleteWeekClick = { weekToDelete = it },
                    milestoneTarget = milestoneTarget,
                    canManageMilestone = userRole == Role.TEACHER || userRole == Role.ADMIN,
                    onIncreaseMilestone = { viewModel.increaseNovaMilestone() },
                    onDecreaseMilestone = { viewModel.decreaseNovaMilestone() },
                    onSetMilestoneTarget = { viewModel.setNovaMilestoneTarget(it) },
                    onEdit = { editingPrompt = it },
                    onDelete = { promptToDelete = it },
                    onSpeakAudio = { viewModel.speakAudio(it) }
                )
            }
            SpeakingManageTab.PHONETICS_DRILLS -> {
                DrillsManagementList(
                    drills = drills,
                    onEdit = { editingDrill = it },
                    onDelete = { drillToDelete = it },
                    onSpeakAudio = { text, slow -> viewModel.speakAudio(text, slow) },
                    onQuickSearchAdd = { word ->
                        val result = PhoneticsAiEngine.analyzeWord(word)
                        viewModel.addSearchedWordToDrills(result)
                        toastMessage = "Added '$word' with AI IPA to phonetics drills!"
                    }
                )
            }
            SpeakingManageTab.VOCAB_ASSAMESE -> {
                TeacherVocabularyManagementList(
                    vocabularyWords = vocabularyWords,
                    supabaseStatus = supabaseStatus,
                    pendingSyncCount = pendingVocabSyncCount,
                    isSyncing = isSyncingVocabulary,
                    canConfigureDatabase = userRole == Role.ADMIN || isAdminSession,
                    onSyncNow = { viewModel.syncVocabularyNow() },
                    onConnectDatabase = { viewModel.toggleSupabaseModal(true) },
                    onAddNew = { showCreateVocabDialog = true },
                    onOpenExcelImport = { showImportExcelDialog = true },
                    onDelete = { vocabToDelete = it },
                    onSpeakAudio = { word, slow -> viewModel.speakAudio(word, slow) }
                )
            }
            SpeakingManageTab.ENGLISH_ADVENTURE -> {
                AdventureWorldsManagementList(
                    viewModel = viewModel
                )
            }
        }
    }

    // -------------------------------------------------------------
    // DIALOGS
    // -------------------------------------------------------------

    // Create Teacher Vocabulary Word Dialog (with Assamese Meaning!)
    if (showCreateVocabDialog) {
        CreateTeacherVocabularyWordDialog(
            onDismiss = { showCreateVocabDialog = false },
            onOpenExcelImport = {
                showCreateVocabDialog = false
                showImportExcelDialog = true
            },
            onCreate = { word, assamese, transliteration, ipa, syllables, pos, cat, tip, ex, meaning ->
                viewModel.addTeacherVocabularyWord(
                    word = word,
                    assameseMeaning = assamese,
                    assameseTransliteration = transliteration,
                    phonetic = ipa,
                    syllables = syllables,
                    partOfSpeech = pos,
                    category = cat,
                    coachingTip = tip,
                    exampleSentence = ex,
                    meaning = meaning
                )
                showCreateVocabDialog = false
                toastMessage = "Added '$word' ($assamese) to English-Assamese dictionary!"
            }
        )
    }

    // Import English to Assamese Words Excel / CSV Dialog
    if (showImportExcelDialog) {
        ImportAssameseWordsExcelDialog(
            onDismiss = { showImportExcelDialog = false },
            onImportWords = { parsedRows ->
                val count = viewModel.batchImportVocabularyWords(parsedRows)
                showImportExcelDialog = false
                toastMessage = "Successfully imported $count words into English-Assamese dictionary!"
            }
        )
    }

    // Delete Vocabulary Confirmation
    vocabToDelete?.let { vocab ->
        AlertDialog(
            onDismissRequest = { vocabToDelete = null },
            containerColor = Color.White,
            titleContentColor = PastelTokens.DeepIndigoText,
            textContentColor = PastelTokens.MidVioletText,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete Vocabulary Word?", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
            text = { Text("Are you sure you want to remove '${vocab.word}' (${vocab.assameseMeaning}) from the academy dictionary?", color = PastelTokens.MidVioletText) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTeacherVocabularyWord(vocab.id)
                        vocabToDelete = null
                        toastMessage = "Word deleted from dictionary."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { vocabToDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Create Speaking Prompt Dialog
    if (showCreatePromptDialog) {
        CreateSpeakingPromptDialog(
            defaultMilestone = milestoneTarget,
            weeks = speakingWeeks,
            defaultWeekNumber = selectedWeekFilter ?: (speakingWeeks.firstOrNull()?.weekNumber ?: 1),
            onDismiss = { showCreatePromptDialog = false },
            onCreate = { title, cat, q, tip, kw, sec, emoji, diff, milestone, weekNum ->
                viewModel.addSpeakingPrompt(
                    title = title,
                    category = cat,
                    question = q,
                    followUpTip = tip,
                    keywords = kw,
                    minSeconds = sec,
                    emoji = emoji,
                    difficultyLevel = diff,
                    milestoneTurns = milestone,
                    weekNumber = weekNum
                )
                showCreatePromptDialog = false
                toastMessage = "New Conversation Topic '$title' published to Week $weekNum!"
            }
        )
    }

    // Edit Speaking Prompt Dialog
    editingPrompt?.let { prompt ->
        EditSpeakingPromptDialog(
            prompt = prompt,
            defaultMilestone = milestoneTarget,
            weeks = speakingWeeks,
            onDismiss = { editingPrompt = null },
            onSave = { updated ->
                viewModel.updateSpeakingPrompt(updated)
                editingPrompt = null
                toastMessage = "Speaking prompt updated successfully!"
            }
        )
    }

    // Create New Weekly Challenge Dialog
    if (showCreateWeekDialog) {
        val nextNum = (speakingWeeks.maxOfOrNull { it.weekNumber } ?: 1) + 1
        CreateOrEditSpeakingWeekDialog(
            initialWeek = null,
            suggestedWeekNumber = nextNum,
            onDismiss = { showCreateWeekDialog = false },
            onSave = { weekNum, title, subtitle, sectionLabel ->
                val saved = viewModel.addOrUpdateSpeakingWeek(
                    weekNumber = weekNum,
                    title = title,
                    subtitle = subtitle,
                    sectionLabel = sectionLabel
                )
                selectedWeekFilter = saved.weekNumber
                showCreateWeekDialog = false
                toastMessage = "Added '${saved.title}'! Now tap '+ New Topic' to add challenges for it."
            }
        )
    }

    // Edit Weekly Challenge Dialog
    editingWeek?.let { wk ->
        CreateOrEditSpeakingWeekDialog(
            initialWeek = wk,
            suggestedWeekNumber = wk.weekNumber,
            onDismiss = { editingWeek = null },
            onSave = { weekNum, title, subtitle, sectionLabel ->
                val saved = viewModel.addOrUpdateSpeakingWeek(
                    weekNumber = weekNum,
                    title = title,
                    subtitle = subtitle,
                    sectionLabel = sectionLabel
                )
                selectedWeekFilter = saved.weekNumber
                editingWeek = null
                toastMessage = "Updated '${saved.title}'!"
            }
        )
    }

    // Delete Week Confirmation
    weekToDelete?.let { wk ->
        AlertDialog(
            onDismissRequest = { weekToDelete = null },
            containerColor = Color.White,
            titleContentColor = PastelTokens.DeepIndigoText,
            textContentColor = PastelTokens.MidVioletText,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete ${wk.title}?", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
            text = {
                Text(
                    "Remove '${wk.title}' (Week ${wk.weekNumber})? Any speaking topics assigned to it will be safely moved to Week 1.",
                    color = PastelTokens.MidVioletText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSpeakingWeek(wk.weekNumber)
                        if (selectedWeekFilter == wk.weekNumber) {
                            selectedWeekFilter = null
                        }
                        weekToDelete = null
                        toastMessage = "'${wk.title}' removed; topics moved to Week 1."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { weekToDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Delete Prompt Confirmation
    promptToDelete?.let { prompt ->
        AlertDialog(
            onDismissRequest = { promptToDelete = null },
            containerColor = Color.White,
            titleContentColor = PastelTokens.DeepIndigoText,
            textContentColor = PastelTokens.MidVioletText,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete Speaking Prompt?", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
            text = { Text("Are you sure you want to remove '${prompt.title}'? Students will no longer see this prompt in daily challenges.", color = PastelTokens.MidVioletText) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSpeakingPrompt(prompt.id)
                        promptToDelete = null
                        toastMessage = "Speaking prompt deleted."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { promptToDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Create Phonetic Drill Dialog (with AI Auto-Fill!)
    if (showCreateDrillDialog) {
        CreatePhoneticDrillDialog(
            onDismiss = { showCreateDrillDialog = false },
            onCreate = { word, ipa, focus, diff, tip ->
                viewModel.addPronunciationDrill(word, ipa, focus, diff, tip)
                showCreateDrillDialog = false
                toastMessage = "Phonetic drill for '$word' created!"
            },
            onSpeak = { text, slow -> viewModel.speakAudio(text, slow) }
        )
    }

    // Edit Phonetic Drill Dialog
    editingDrill?.let { drill ->
        EditPhoneticDrillDialog(
            drill = drill,
            onDismiss = { editingDrill = null },
            onSave = { updated ->
                viewModel.updatePronunciationDrill(updated)
                editingDrill = null
                toastMessage = "Phonetic drill updated!"
            },
            onSpeak = { text, slow -> viewModel.speakAudio(text, slow) }
        )
    }

    // Delete Drill Confirmation
    drillToDelete?.let { drill ->
        AlertDialog(
            onDismissRequest = { drillToDelete = null },
            containerColor = Color.White,
            titleContentColor = PastelTokens.DeepIndigoText,
            textContentColor = PastelTokens.MidVioletText,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete Phonetic Drill?", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
            text = { Text("Are you sure you want to delete '${drill.wordOrSentence}' from the pronunciation curriculum?", color = PastelTokens.MidVioletText) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePronunciationDrill(drill.id)
                        drillToDelete = null
                        toastMessage = "Phonetic drill deleted."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { drillToDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Create Roleplay Dialog
    if (showCreateRoleplayDialog) {
        CreateRoleplayScenarioDialog(
            onDismiss = { showCreateRoleplayDialog = false },
            onCreate = { title, sit, part, user, diff, emoji, turns ->
                viewModel.addRoleplayScenario(title, sit, part, user, diff, emoji, turns)
                showCreateRoleplayDialog = false
                toastMessage = "Roleplay '$title' created!"
            }
        )
    }

    // Delete Roleplay Confirmation
    roleplayToDelete?.let { rp ->
        AlertDialog(
            onDismissRequest = { roleplayToDelete = null },
            containerColor = Color.White,
            titleContentColor = PastelTokens.DeepIndigoText,
            textContentColor = PastelTokens.MidVioletText,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete Roleplay Scenario?", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
            text = { Text("Remove scenario '${rp.title}' from students' speaking hub?", color = PastelTokens.MidVioletText) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteRoleplayScenario(rp.id)
                        roleplayToDelete = null
                        toastMessage = "Roleplay deleted."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { roleplayToDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

// -------------------------------------------------------------
// PROMPTS LIST
// -------------------------------------------------------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromptsManagementList(
    prompts: List<SpeakingPrompt>,
    weeks: List<SpeakingWeek> = emptyList(),
    selectedWeekFilter: Int? = null,
    onSelectWeekFilter: (Int?) -> Unit = {},
    onAddWeekClick: () -> Unit = {},
    onEditWeekClick: (SpeakingWeek) -> Unit = {},
    onDeleteWeekClick: (SpeakingWeek) -> Unit = {},
    milestoneTarget: Int = 5,
    canManageMilestone: Boolean = true,
    onIncreaseMilestone: () -> Unit = {},
    onDecreaseMilestone: () -> Unit = {},
    onSetMilestoneTarget: (Int) -> Unit = {},
    onEdit: (SpeakingPrompt) -> Unit,
    onDelete: (SpeakingPrompt) -> Unit,
    onSpeakAudio: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(prompts, searchQuery, selectedWeekFilter) {
        prompts.filter { p ->
            val matchesWeek = selectedWeekFilter == null || p.weekNumber == selectedWeekFilter
            val matchesQuery = searchQuery.isBlank() ||
                p.title.contains(searchQuery, ignoreCase = true) ||
                p.category.contains(searchQuery, ignoreCase = true) ||
                p.question.contains(searchQuery, ignoreCase = true)
            matchesWeek && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Teacher Milestone Target Management Section (hidden from students)
        if (canManageMilestone) {
            item {
                PastelGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_nova_milestone_card"),
                    shape = RoundedCornerShape(22.dp),
                    backgroundBrush = PastelTokens.LavenderCardGrad,
                    borderColor = PastelTokens.SoftViolet
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🏆", fontSize = 24.sp)
                                Column {
                                    Text(
                                        "Nova AI Chatbot Milestone Goal",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText
                                    )
                                    Text(
                                        "Required conversation turns for students to achieve their milestone trophy",
                                        fontSize = 11.sp,
                                        color = PastelTokens.MidVioletText
                                    )
                                }
                            }

                            // Stepper: [-] [ Target ] [+]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PastelTokens.TintPeachBg,
                                    border = BorderStroke(1.dp, PastelTokens.SunnyGold),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onDecreaseMilestone)
                                        .testTag("teacher_decrease_milestone_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("-", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = WarningDeep)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, PastelTokens.CardBorderStrong)
                                ) {
                                    Text(
                                        text = "$milestoneTarget Turns",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PastelTokens.RoyalPurple,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PastelTokens.TintGreenBg,
                                    border = BorderStroke(1.dp, PastelTokens.MintGreen),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onIncreaseMilestone)
                                        .testTag("teacher_increase_milestone_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SuccessDeep)
                                    }
                                }
                            }
                        }

                        // Quick presets row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                3 to "3 Turns\nQuick",
                                5 to "5 Turns\nStandard",
                                8 to "8 Turns\nAdvanced",
                                10 to "10 Turns\nMastery"
                            ).forEach { (preset, label) ->
                                val isSel = milestoneTarget == preset
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSel) PastelTokens.RoyalPurple else Color.White,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSel) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetMilestoneTarget(preset) }
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Weekly Challenges Curriculum Manager (Add Week 1, Week 2 Challenge, etc.)
        item {
            PastelGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teacher_weekly_challenges_card"),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "📅 Weekly Challenges",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText
                            )
                            Text(
                                text = "Organize speaking topics into Week 1, 2nd Week Challenge, etc.",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        Button(
                            onClick = onAddWeekClick,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PastelTokens.RoyalPurple,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("teacher_add_week_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text("Add Week", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allSelected = selectedWeekFilter == null
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (allSelected) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                            border = BorderStroke(
                                1.dp,
                                if (allSelected) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectWeekFilter(null) }
                        ) {
                            Text(
                                text = "All (${prompts.size})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (allSelected) Color.White else PastelTokens.DeepIndigoText,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }

                        weeks.forEach { wk ->
                            val isSel = selectedWeekFilter == wk.weekNumber
                            val countInWeek = prompts.count { it.weekNumber == wk.weekNumber }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) PastelTokens.VibrantViolet else PastelTokens.BgSoftLavender,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSel) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectWeekFilter(wk.weekNumber) }
                                    .testTag("teacher_week_chip_${wk.weekNumber}")
                            ) {
                                Text(
                                    text = "${wk.title} ($countInWeek)",
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    val activeWeekObj = weeks.firstOrNull { it.weekNumber == selectedWeekFilter }
                    if (activeWeekObj != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PastelTokens.BgSoftLavender,
                            border = BorderStroke(1.dp, PastelTokens.CardBorderStrong)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${activeWeekObj.sectionLabel} • ${activeWeekObj.title}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText
                                    )
                                    Text(
                                        text = activeWeekObj.subtitle,
                                        fontSize = 11.sp,
                                        color = PastelTokens.MidVioletText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(onClick = { onEditWeekClick(activeWeekObj) }) {
                                        Icon(
                                            Icons.Filled.Edit,
                                            contentDescription = "Edit Week",
                                            tint = PastelTokens.RoyalPurple,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (activeWeekObj.weekNumber > 1) {
                                        IconButton(onClick = { onDeleteWeekClick(activeWeekObj) }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Delete Week",
                                                tint = DestructiveRed,
                                                modifier = Modifier.size(18.dp)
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

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search speaking prompts...", fontSize = 13.sp, color = PastelTokens.MutedLavenderText, maxLines = 1) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search", tint = PastelTokens.MidVioletText, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                textStyle = speakingFieldTextStyle,
                colors = speakingPastelFieldColors(),
                singleLine = true,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prompt_search_input")
            )
        }

        if (filtered.isEmpty()) {
            item {
                PastelGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedWeekFilter != null) {
                                "No topics in Week $selectedWeekFilter yet. Tap '+ New Topic' to add one."
                            } else {
                                "No speaking prompts found. Tap '+ New Topic' to add one."
                            },
                            color = PastelTokens.MidVioletText,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { prompt ->
            val (levelBg, levelBorder, levelInk) = when (prompt.difficultyLevel) {
                "Beginner" -> Triple(PastelTokens.TintGreenBg, PastelTokens.MintGreen, SuccessDeep)
                "Advanced" -> Triple(DestructiveBg, PastelTokens.SoftCoral, DestructiveRed)
                else -> Triple(PastelTokens.TintLavenderBg, PastelTokens.SoftViolet, PastelTokens.RoyalPurple)
            }
            val effectiveMilestone = if (prompt.milestoneTurns > 0) prompt.milestoneTurns else milestoneTarget

            PastelGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prompt_card_${prompt.id}"),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Metadata Pills
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PastelTokens.BgSoftLavender,
                            border = BorderStroke(0.8.dp, PastelTokens.CardBorderStrong)
                        ) {
                            Text(
                                text = "W${prompt.weekNumber}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PastelTokens.RoyalPurple,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PastelTokens.TintBlueBg,
                            border = BorderStroke(0.8.dp, PastelTokens.SkyBlue.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = prompt.category,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.SkyBlueDeep,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = levelBg,
                            border = BorderStroke(0.8.dp, levelBorder)
                        ) {
                            Text(
                                text = prompt.difficultyLevel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = levelInk,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PastelTokens.TintLavenderBg,
                            border = BorderStroke(0.8.dp, PastelTokens.SoftViolet)
                        ) {
                            Text(
                                text = "🏆 $effectiveMilestone turns",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.RoyalPurple,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            border = BorderStroke(0.8.dp, PastelTokens.CardBorderStrong)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Timer,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = PastelTokens.MidVioletText
                                )
                                Text(
                                    text = "Min ${prompt.minSpeakingSeconds}s",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PastelTokens.MidVioletText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Topic Title with lavender icon badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(PastelTokens.BgSoftLavender)
                                .border(1.dp, PastelTokens.CardBorderStrong, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(prompt.emoji, fontSize = 20.sp)
                        }
                        Text(
                            text = prompt.title,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.5.sp,
                            color = PastelTokens.DeepIndigoText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Prompt Question Quote Box
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PastelTokens.BgSoftLavender.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, PastelTokens.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = prompt.question,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = PastelTokens.DeepIndigoText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }

                    if (prompt.recommendedKeywords.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Recommended Keywords",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                prompt.recommendedKeywords.forEach { kw ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = PastelTokens.TintGreenBg,
                                        border = BorderStroke(0.8.dp, PastelTokens.MintGreen.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = kw,
                                            fontSize = 10.5.sp,
                                            color = SuccessDeep,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (prompt.followUpTip.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PastelTokens.TintLavenderBg,
                            border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("💡", fontSize = 13.sp)
                                Text(
                                    text = "Tip: ${prompt.followUpTip}",
                                    fontSize = 11.5.sp,
                                    color = PastelTokens.MidVioletText
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = PastelTokens.CardBorder)

                    // Action Bar: Listen TTS | Edit + Delete
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PastelTokens.TintBlueBg,
                            border = BorderStroke(1.dp, PastelTokens.SkyBlue.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSpeakAudio(prompt.question) }
                                .testTag("prompt_listen_tts_${prompt.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.VolumeUp,
                                    contentDescription = "Listen TTS",
                                    tint = PastelTokens.SkyBlueDeep,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Listen TTS",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.SkyBlueDeep,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PastelTokens.TintLavenderBg,
                                border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onEdit(prompt) }
                                    .testTag("prompt_edit_${prompt.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = "Edit Topic",
                                        tint = PastelTokens.RoyalPurple,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Edit",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.RoyalPurple,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DestructiveBg,
                                border = BorderStroke(1.dp, PastelTokens.SoftCoral),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onDelete(prompt) }
                                    .testTag("prompt_delete_${prompt.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete Topic",
                                        tint = DestructiveRed,
                                        modifier = Modifier.size(18.dp)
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

// -------------------------------------------------------------
// PHONETICS DRILLS LIST
// -------------------------------------------------------------
@Composable
fun DrillsManagementList(
    drills: List<PronunciationDrill>,
    onEdit: (PronunciationDrill) -> Unit,
    onDelete: (PronunciationDrill) -> Unit,
    onSpeakAudio: (String, Boolean) -> Unit,
    onQuickSearchAdd: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedDiff by remember { mutableStateOf("All") }

    val filtered = remember(drills, searchQuery, selectedDiff) {
        drills.filter { drill ->
            val matchQuery = searchQuery.isBlank() ||
                    drill.wordOrSentence.contains(searchQuery, ignoreCase = true) ||
                    drill.ipaPhonetic.contains(searchQuery, ignoreCase = true) ||
                    drill.audioFocus.contains(searchQuery, ignoreCase = true)
            val matchDiff = selectedDiff == "All" || drill.difficulty.equals(selectedDiff, ignoreCase = true)
            matchQuery && matchDiff
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick AI Generator Pill suggestions
        item {
            PastelGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                backgroundBrush = PastelTokens.LavenderCardGrad,
                borderColor = PastelTokens.CardBorderStrong
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("✨", fontSize = 16.sp)
                        Text(
                            "1-Tap AI Phonetic Word Importer:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = PastelTokens.RoyalPurple
                        )
                    }
                    Text(
                        "Tap any commonly mispronounced word to immediately auto-generate its IPA transcription and curriculum coaching tips:",
                        fontSize = 11.sp,
                        color = PastelTokens.MidVioletText
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val suggestions = listOf("Phenomenon", "Worcestershire", "Entrepreneur", "Specifically", "Hierarchy", "Comfortable", "Resilience")
                        items(suggestions) { word ->
                            val alreadyAdded = drills.any { it.wordOrSentence.equals(word, ignoreCase = true) }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (alreadyAdded) PastelTokens.TintGreenBg else PastelTokens.RoyalPurple,
                                border = BorderStroke(
                                    1.dp,
                                    if (alreadyAdded) PastelTokens.MintGreen else PastelTokens.RoyalPurple
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !alreadyAdded) { onQuickSearchAdd(word) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        word,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (alreadyAdded) SuccessDeep else Color.White
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (alreadyAdded) "✓" else "+",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (alreadyAdded) SuccessDeep else Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search & Filter Row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter drills by word, sound...", fontSize = 13.sp, color = PastelTokens.MutedLavenderText, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear", tint = PastelTokens.MidVioletText, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    singleLine = true,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("drill_search_input")
                )

                // Difficulty pills
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Easy", "Medium", "Hard").forEach { diff ->
                        val isSel = selectedDiff == diff
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) PastelTokens.RoyalPurple else Color.White,
                            border = BorderStroke(
                                1.dp,
                                if (isSel) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedDiff = diff }
                        ) {
                            Text(
                                diff,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { drill ->
            PastelGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drill_card_${drill.id}"),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(drill.wordOrSentence, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = PastelTokens.DeepIndigoText)
                            Text(drill.ipaPhonetic, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = PastelTokens.RoyalPurple)
                        }

                        val (diffBg, diffBorder, diffInk) = when (drill.difficulty.lowercase()) {
                            "easy" -> Triple(PastelTokens.TintGreenBg, PastelTokens.MintGreen, SuccessDeep)
                            "hard" -> Triple(DestructiveBg, PastelTokens.SoftCoral, DestructiveRed)
                            else -> Triple(PastelTokens.TintPeachBg, PastelTokens.SunnyGold, WarningDeep)
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = diffBg,
                            border = BorderStroke(0.8.dp, diffBorder)
                        ) {
                            Text(
                                text = drill.difficulty,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = diffInk,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PastelTokens.BgSoftLavender,
                        border = BorderStroke(0.8.dp, PastelTokens.CardBorder)
                    ) {
                        Text(
                            "Focus: ${drill.audioFocus}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PastelTokens.MidVioletText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    if (drill.tips.isNotBlank()) {
                        Text("Coaching tip: ${drill.tips}", fontSize = 12.sp, color = PastelTokens.MidVioletText)
                    }

                    HorizontalDivider(color = PastelTokens.CardBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { onSpeakAudio(drill.wordOrSentence, true) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = PastelTokens.TintLavenderBg,
                                    contentColor = PastelTokens.RoyalPurple
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(15.dp), tint = PastelTokens.RoyalPurple)
                                Spacer(Modifier.width(4.dp))
                                Text("0.7x Slow", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                            }

                            FilledTonalButton(
                                onClick = { onSpeakAudio(drill.wordOrSentence, false) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = PastelTokens.TintBlueBg,
                                    contentColor = PastelTokens.SkyBlueDeep
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(15.dp), tint = PastelTokens.SkyBlueDeep)
                                Spacer(Modifier.width(4.dp))
                                Text("Normal", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.SkyBlueDeep)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = { onEdit(drill) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = PastelTokens.RoyalPurple, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDelete(drill) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = DestructiveRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// ROLEPLAY LIST
// -------------------------------------------------------------
@Composable
fun RoleplayManagementList(
    scenarios: List<RoleplayScenario>,
    onDelete: (RoleplayScenario) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(scenarios, key = { it.id }) { rp ->
            PastelGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(rp.emoji, fontSize = 24.sp)
                            Column {
                                Text(rp.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PastelTokens.DeepIndigoText)
                                Text("${rp.difficulty} • ${rp.partnerRole}", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                            }
                        }

                        IconButton(onClick = { onDelete(rp) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = DestructiveRed, modifier = Modifier.size(18.dp))
                        }
                    }

                    Text("Situation: ${rp.situation}", fontSize = 12.sp, color = PastelTokens.DeepIndigoText)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PastelTokens.BgSoftLavender,
                        border = BorderStroke(0.8.dp, PastelTokens.CardBorder)
                    ) {
                        Text(
                            "${rp.turns.size} conversation turns configured",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = PastelTokens.RoyalPurple
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// DIALOG IMPLEMENTATIONS
// -------------------------------------------------------------

@Composable
fun CreateSpeakingPromptDialog(
    defaultMilestone: Int = 5,
    weeks: List<SpeakingWeek> = emptyList(),
    defaultWeekNumber: Int = 1,
    onDismiss: () -> Unit,
    onCreate: (title: String, category: String, question: String, tip: String, keywords: List<String>, minSeconds: Int, emoji: String, difficultyLevel: String, milestoneTurns: Int, weekNumber: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Personal Life") }
    var question by remember { mutableStateOf("") }
    var tip by remember { mutableStateOf("") }
    var keywordsInput by remember { mutableStateOf("") }
    var minSeconds by remember { mutableIntStateOf(25) }
    var milestoneTurns by remember(defaultMilestone) { mutableIntStateOf(defaultMilestone.coerceIn(1, 30)) }
    var weekNumber by remember(defaultWeekNumber) { mutableIntStateOf(defaultWeekNumber.coerceAtLeast(1)) }
    var emoji by remember { mutableStateOf("💬") }
    var difficultyLevel by remember { mutableStateOf("Intermediate") }

    val quickEmojis = listOf("💬", "💖", "💼", "✈️", "🍕", "🤖", "🎬", "⏰", "🎆", "🌿", "⚽", "💡", "📚", "☕", "🌟")
    val difficultyLevels = listOf("Beginner", "Intermediate", "Advanced")
    val availableWeekNumbers = remember(weeks, weekNumber) {
        val base = weeks.map { it.weekNumber }.ifEmpty { listOf(1) }
        val maxKnown = maxOf(base.maxOrNull() ?: 1, weekNumber)
        (base + listOf(weekNumber, maxKnown + 1)).distinct().sorted()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(emoji, fontSize = 22.sp)
                Text("New Conversation Topic", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Week Challenge Assignment Selector
                Text("Assign to Weekly Challenge:", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.MidVioletText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableWeekNumbers) { wkNum ->
                        val wkTitle = weeks.firstOrNull { it.weekNumber == wkNum }?.title ?: "Week $wkNum"
                        val isSelected = weekNumber == wkNum
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                            border = BorderStroke(1.dp, if (isSelected) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { weekNumber = wkNum }
                        ) {
                            Text(
                                text = wkTitle,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) Color.White else PastelTokens.DeepIndigoText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Quick Emoji Selector
                Text("Select Topic Icon / Emoji:", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.MidVioletText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickEmojis) { emo ->
                        val isSelected = emoji == emo
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                            border = BorderStroke(1.dp, if (isSelected) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { emoji = emo }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emo, fontSize = 16.sp)
                            }
                        }
                    }
                }

                // Difficulty Level Chips
                Text("Difficulty Level:", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.MidVioletText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    difficultyLevels.forEach { lvl ->
                        val isSelected = difficultyLevel == lvl
                        val (bg, border, ink) = when (lvl) {
                            "Beginner" -> Triple(PastelTokens.TintGreenBg, PastelTokens.MintGreen, SuccessDeep)
                            "Advanced" -> Triple(DestructiveBg, PastelTokens.SoftCoral, DestructiveRed)
                            else -> Triple(PastelTokens.TintLavenderBg, PastelTokens.SoftViolet, PastelTokens.RoyalPurple)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) bg else PastelTokens.BgSoftLavender.copy(alpha = 0.5f),
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) border else PastelTokens.CardBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { difficultyLevel = lvl }
                        ) {
                            Text(
                                lvl,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) ink else PastelTokens.MidVioletText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Topic Title * (e.g. Dream Travel)", color = if (title.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (e.g. Travel, Career, Tech)", color = if (category.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Starter Question for Nova AI *", color = if (question.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = keywordsInput,
                    onValueChange = { keywordsInput = it },
                    label = { Text("Keywords to Encourage (comma separated)", color = if (keywordsInput.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = tip,
                    onValueChange = { tip = it },
                    label = { Text("Follow-up Coaching Tip for Student", color = if (tip.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Target Duration: $minSeconds seconds", fontSize = 12.sp, color = PastelTokens.MidVioletText)
                    Row {
                        IconButton(onClick = { if (minSeconds > 10) minSeconds -= 5 }) {
                            Icon(Icons.Filled.Remove, contentDescription = "Decrease", tint = PastelTokens.RoyalPurple)
                        }
                        IconButton(onClick = { if (minSeconds < 120) minSeconds += 5 }) {
                            Icon(Icons.Filled.Add, contentDescription = "Increase", tint = PastelTokens.RoyalPurple)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Milestone Goal: $milestoneTurns turns", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                    Row {
                        IconButton(onClick = { if (milestoneTurns > 1) milestoneTurns -= 1 }) {
                            Icon(Icons.Filled.Remove, contentDescription = "Decrease Milestone", tint = PastelTokens.RoyalPurple)
                        }
                        IconButton(onClick = { if (milestoneTurns < 30) milestoneTurns += 1 }) {
                            Icon(Icons.Filled.Add, contentDescription = "Increase Milestone", tint = PastelTokens.RoyalPurple)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && question.isNotBlank()) {
                        val kwList = keywordsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        onCreate(title, category, question, tip, kwList, minSeconds, emoji, difficultyLevel, milestoneTurns, weekNumber)
                    }
                },
                enabled = title.isNotBlank() && question.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    "Publish Topic",
                    fontWeight = FontWeight.Bold,
                    color = if (title.isNotBlank() && question.isNotBlank()) Color.White else PastelTokens.MutedLavenderText
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun EditSpeakingPromptDialog(
    prompt: SpeakingPrompt,
    defaultMilestone: Int = 5,
    weeks: List<SpeakingWeek> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (SpeakingPrompt) -> Unit
) {
    var title by remember { mutableStateOf(prompt.title) }
    var category by remember { mutableStateOf(prompt.category) }
    var question by remember { mutableStateOf(prompt.question) }
    var tip by remember { mutableStateOf(prompt.followUpTip) }
    var keywordsInput by remember { mutableStateOf(prompt.recommendedKeywords.joinToString(", ")) }
    var minSeconds by remember { mutableIntStateOf(prompt.minSpeakingSeconds) }
    var milestoneTurns by remember(prompt.id) {
        mutableIntStateOf((if (prompt.milestoneTurns > 0) prompt.milestoneTurns else defaultMilestone).coerceIn(1, 30))
    }
    var weekNumber by remember(prompt.id) { mutableIntStateOf(prompt.weekNumber.coerceAtLeast(1)) }
    var emoji by remember { mutableStateOf(prompt.emoji) }
    var difficultyLevel by remember { mutableStateOf(prompt.difficultyLevel) }

    val quickEmojis = listOf("💬", "💖", "💼", "✈️", "🍕", "🤖", "🎬", "⏰", "🎆", "🌿", "⚽", "💡", "📚", "☕", "🌟")
    val difficultyLevels = listOf("Beginner", "Intermediate", "Advanced")
    val availableWeekNumbers = remember(weeks, weekNumber) {
        val base = weeks.map { it.weekNumber }.ifEmpty { listOf(1) }
        val maxKnown = maxOf(base.maxOrNull() ?: 1, weekNumber)
        (base + listOf(weekNumber, maxKnown + 1)).distinct().sorted()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(emoji, fontSize = 22.sp)
                Text("Edit Conversation Topic", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Week Assignment Selector
                Text("Weekly Challenge:", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.MidVioletText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableWeekNumbers) { wkNum ->
                        val wkTitle = weeks.firstOrNull { it.weekNumber == wkNum }?.title ?: "Week $wkNum"
                        val isSelected = weekNumber == wkNum
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                            border = BorderStroke(1.dp, if (isSelected) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { weekNumber = wkNum }
                        ) {
                            Text(
                                text = wkTitle,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) Color.White else PastelTokens.DeepIndigoText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Quick Emoji Selector
                Text("Topic Icon / Emoji:", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.MidVioletText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickEmojis) { emo ->
                        val isSelected = emoji == emo
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                            border = BorderStroke(1.dp, if (isSelected) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { emoji = emo }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emo, fontSize = 16.sp)
                            }
                        }
                    }
                }

                // Difficulty Level Chips
                Text("Difficulty Level:", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.MidVioletText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    difficultyLevels.forEach { lvl ->
                        val isSelected = difficultyLevel == lvl
                        val (bg, border, ink) = when (lvl) {
                            "Beginner" -> Triple(PastelTokens.TintGreenBg, PastelTokens.MintGreen, SuccessDeep)
                            "Advanced" -> Triple(DestructiveBg, PastelTokens.SoftCoral, DestructiveRed)
                            else -> Triple(PastelTokens.TintLavenderBg, PastelTokens.SoftViolet, PastelTokens.RoyalPurple)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) bg else PastelTokens.BgSoftLavender.copy(alpha = 0.5f),
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) border else PastelTokens.CardBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { difficultyLevel = lvl }
                        ) {
                            Text(
                                lvl,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) ink else PastelTokens.MidVioletText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Topic Title", color = if (title.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category", color = if (category.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Speaking Question / Starter", color = if (question.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keywordsInput,
                    onValueChange = { keywordsInput = it },
                    label = { Text("Keywords (comma separated)", color = if (keywordsInput.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tip,
                    onValueChange = { tip = it },
                    label = { Text("Coaching Tip", color = if (tip.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Target Duration: $minSeconds seconds", fontSize = 12.sp, color = PastelTokens.MidVioletText)
                    Row {
                        IconButton(onClick = { if (minSeconds > 10) minSeconds -= 5 }) {
                            Icon(Icons.Filled.Remove, contentDescription = "Decrease", tint = PastelTokens.RoyalPurple)
                        }
                        IconButton(onClick = { if (minSeconds < 120) minSeconds += 5 }) {
                            Icon(Icons.Filled.Add, contentDescription = "Increase", tint = PastelTokens.RoyalPurple)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Milestone Goal: $milestoneTurns turns", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                    Row {
                        IconButton(onClick = { if (milestoneTurns > 1) milestoneTurns -= 1 }) {
                            Icon(Icons.Filled.Remove, contentDescription = "Decrease Milestone", tint = PastelTokens.RoyalPurple)
                        }
                        IconButton(onClick = { if (milestoneTurns < 30) milestoneTurns += 1 }) {
                            Icon(Icons.Filled.Add, contentDescription = "Increase Milestone", tint = PastelTokens.RoyalPurple)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val kwList = keywordsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    onSave(prompt.copy(
                        title = title,
                        category = category,
                        question = question,
                        followUpTip = tip,
                        recommendedKeywords = kwList,
                        minSpeakingSeconds = minSeconds,
                        emoji = emoji,
                        difficultyLevel = difficultyLevel,
                        milestoneTurns = milestoneTurns,
                        weekNumber = weekNumber
                    ))
                },
                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun CreateOrEditSpeakingWeekDialog(
    initialWeek: SpeakingWeek?,
    suggestedWeekNumber: Int,
    onDismiss: () -> Unit,
    onSave: (weekNumber: Int, title: String, subtitle: String, sectionLabel: String) -> Unit
) {
    val isEditing = initialWeek != null
    var weekNumber by remember(initialWeek) {
        mutableIntStateOf((initialWeek?.weekNumber ?: suggestedWeekNumber).coerceAtLeast(1))
    }
    var title by remember(initialWeek) {
        mutableStateOf(
            initialWeek?.title ?: when (weekNumber) {
                1 -> "1st Week Challenge"
                2 -> "2nd Week Challenge"
                3 -> "3rd Week Challenge"
                else -> "Week $weekNumber Challenge"
            }
        )
    }
    var sectionLabel by remember(initialWeek) {
        mutableStateOf(initialWeek?.sectionLabel ?: "SECTION $weekNumber")
    }
    var subtitle by remember(initialWeek) {
        mutableStateOf(initialWeek?.subtitle ?: "Tap any topic to speak with Nova AI Coach")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (isEditing) "Edit Week $weekNumber" else "Add Weekly Challenge",
                fontWeight = FontWeight.Bold,
                color = PastelTokens.DeepIndigoText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isEditing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Week Number: $weekNumber", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                        Row {
                            IconButton(
                                onClick = {
                                    if (weekNumber > 1) {
                                        weekNumber -= 1
                                        sectionLabel = "SECTION $weekNumber"
                                        title = when (weekNumber) {
                                            1 -> "1st Week Challenge"
                                            2 -> "2nd Week Challenge"
                                            3 -> "3rd Week Challenge"
                                            else -> "Week $weekNumber Challenge"
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease Week", tint = PastelTokens.RoyalPurple)
                            }
                            IconButton(
                                onClick = {
                                    if (weekNumber < 52) {
                                        weekNumber += 1
                                        sectionLabel = "SECTION $weekNumber"
                                        title = when (weekNumber) {
                                            1 -> "1st Week Challenge"
                                            2 -> "2nd Week Challenge"
                                            3 -> "3rd Week Challenge"
                                            else -> "Week $weekNumber Challenge"
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase Week", tint = PastelTokens.RoyalPurple)
                            }
                        }
                    }
                }

                // Quick Week Naming Presets
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val presets = listOf(
                        "Week $weekNumber",
                        when (weekNumber) {
                            1 -> "1st Week Challenge"
                            2 -> "2nd Week Challenge"
                            3 -> "3rd Week Challenge"
                            else -> "${weekNumber}th Week Challenge"
                        },
                        "Week $weekNumber Mastery"
                    )
                    items(presets) { preset ->
                        val isSel = title == preset
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                            border = BorderStroke(1.dp, if (isSel) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { title = preset }
                        ) {
                            Text(
                                text = preset,
                                fontSize = 11.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Week Challenge Title *", color = if (title.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = sectionLabel,
                    onValueChange = { sectionLabel = it },
                    label = { Text("Section Badge (e.g. SECTION $weekNumber)", color = if (sectionLabel.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Banner Subtitle", color = if (subtitle.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(weekNumber, title, subtitle, sectionLabel)
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    if (isEditing) "Save Week" else "Create Week",
                    fontWeight = FontWeight.Bold,
                    color = if (title.isNotBlank()) Color.White else PastelTokens.MutedLavenderText
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun CreatePhoneticDrillDialog(
    onDismiss: () -> Unit,
    onCreate: (word: String, ipa: String, focus: String, difficulty: String, tips: String) -> Unit,
    onSpeak: (String, Boolean) -> Unit
) {
    var word by remember { mutableStateOf("") }
    var ipa by remember { mutableStateOf("") }
    var audioFocus by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf("Medium") }
    var tips by remember { mutableStateOf("") }
    var isAutoFilling by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("New Phonetic Drill", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = word,
                        onValueChange = { word = it },
                        label = { Text("Target Word / Sentence *", color = if (word.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = speakingFieldTextStyle,
                        colors = speakingPastelFieldColors(),
                        modifier = Modifier.weight(1f)
                    )

                    // AI Auto-Fill Button!
                    Button(
                        onClick = {
                            if (word.isNotBlank()) {
                                isAutoFilling = true
                                val analysis = PhoneticsAiEngine.analyzeWord(word)
                                ipa = analysis.ipa
                                audioFocus = analysis.audioFocus
                                difficulty = analysis.difficulty
                                tips = analysis.coachingTip
                                isAutoFilling = false
                            }
                        },
                        enabled = word.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PastelTokens.VibrantViolet,
                            contentColor = Color.White,
                            disabledContainerColor = PastelTokens.BgSoftLavender,
                            disabledContentColor = PastelTokens.MutedLavenderText
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            "✨ Auto-Fill",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (word.isNotBlank()) Color.White else PastelTokens.MutedLavenderText
                        )
                    }
                }

                OutlinedTextField(
                    value = ipa,
                    onValueChange = { ipa = it },
                    label = { Text("IPA Phonetic Notation (e.g. /ˈkʌmftəbl/)", color = if (ipa.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = audioFocus,
                    onValueChange = { audioFocus = it },
                    label = { Text("Sound Focus (e.g. 'Silent letters', 'Th-sound')", color = if (audioFocus.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Difficulty:", fontSize = 12.sp, color = PastelTokens.MidVioletText)
                    listOf("Easy", "Medium", "Hard").forEach { diff ->
                        val isSel = difficulty == diff
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                            border = BorderStroke(1.dp, if (isSel) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { difficulty = diff }
                        ) {
                            Text(
                                diff,
                                fontSize = 11.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = tips,
                    onValueChange = { tips = it },
                    label = { Text("Pronunciation Coaching Tip", color = if (tips.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (word.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(onClick = { onSpeak(word, true) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(15.dp), tint = PastelTokens.RoyalPurple)
                            Spacer(Modifier.width(4.dp))
                            Text("Test Slow", fontSize = 11.5.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = { onSpeak(word, false) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(15.dp), tint = PastelTokens.SkyBlueDeep)
                            Spacer(Modifier.width(4.dp))
                            Text("Test Normal", fontSize = 11.5.sp, color = PastelTokens.SkyBlueDeep, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (word.isNotBlank()) {
                        onCreate(word, ipa, audioFocus, difficulty, tips)
                    }
                },
                enabled = word.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    "Create Drill",
                    fontWeight = FontWeight.Bold,
                    color = if (word.isNotBlank()) Color.White else PastelTokens.MutedLavenderText
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun EditPhoneticDrillDialog(
    drill: PronunciationDrill,
    onDismiss: () -> Unit,
    onSave: (PronunciationDrill) -> Unit,
    onSpeak: (String, Boolean) -> Unit
) {
    var word by remember { mutableStateOf(drill.wordOrSentence) }
    var ipa by remember { mutableStateOf(drill.ipaPhonetic) }
    var audioFocus by remember { mutableStateOf(drill.audioFocus) }
    var difficulty by remember { mutableStateOf(drill.difficulty) }
    var tips by remember { mutableStateOf(drill.tips) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Edit Phonetic Drill", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = word,
                    onValueChange = { word = it },
                    label = { Text("Word / Sentence", color = if (word.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ipa,
                    onValueChange = { ipa = it },
                    label = { Text("IPA Phonetic", color = if (ipa.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = audioFocus,
                    onValueChange = { audioFocus = it },
                    label = { Text("Sound Focus", color = if (audioFocus.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tips,
                    onValueChange = { tips = it },
                    label = { Text("Coaching Tip", color = if (tips.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(drill.copy(
                        wordOrSentence = word,
                        ipaPhonetic = ipa,
                        audioFocus = audioFocus,
                        difficulty = difficulty,
                        tips = tips
                    ))
                },
                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun CreateRoleplayScenarioDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, situation: String, partner: String, user: String, difficulty: String, emoji: String, turns: List<DialogueTurn>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var situation by remember { mutableStateOf("") }
    var partnerRole by remember { mutableStateOf("Barista") }
    var userRole by remember { mutableStateOf("Customer") }
    var difficulty by remember { mutableStateOf("Beginner") }
    var emoji by remember { mutableStateOf("☕") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Create Roleplay Scenario", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title *", color = if (title.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = situation,
                    onValueChange = { situation = it },
                    label = { Text("Context & Situation *", color = if (situation.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = partnerRole,
                        onValueChange = { partnerRole = it },
                        label = { Text("AI Partner Role", color = if (partnerRole.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = speakingFieldTextStyle,
                        colors = speakingPastelFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = userRole,
                        onValueChange = { userRole = it },
                        label = { Text("User Role", color = if (userRole.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = speakingFieldTextStyle,
                        colors = speakingPastelFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { emoji = it },
                        label = { Text("Emoji", color = if (emoji.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = speakingFieldTextStyle,
                        colors = speakingPastelFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = difficulty,
                        onValueChange = { difficulty = it },
                        label = { Text("Level", color = if (difficulty.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = speakingFieldTextStyle,
                        colors = speakingPastelFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && situation.isNotBlank()) {
                        val sampleTurns = listOf(
                            DialogueTurn("AI", "Hello! Welcome, how may I help you today?"),
                            DialogueTurn("USER", "Hi! I am looking for assistance.", listOf("help", "looking")),
                            DialogueTurn("AI", "Certainly, I'd be glad to walk you through everything."),
                            DialogueTurn("USER", "Thank you so much, I appreciate it.", listOf("thank you", "appreciate"))
                        )
                        onCreate(title, situation, partnerRole, userRole, difficulty, emoji, sampleTurns)
                    }
                },
                enabled = title.isNotBlank() && situation.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    "Create",
                    fontWeight = FontWeight.Bold,
                    color = if (title.isNotBlank() && situation.isNotBlank()) Color.White else PastelTokens.MutedLavenderText
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

// -------------------------------------------------------------
// TEACHER VOCABULARY & ASSAMESE TRANSLATION MANAGEMENT
// -------------------------------------------------------------
@Composable
fun TeacherVocabularyManagementList(
    vocabularyWords: List<VocabularyWord>,
    supabaseStatus: com.example.data.remote.SupabaseConnectionState = com.example.data.remote.SupabaseConnectionState.Disconnected,
    pendingSyncCount: Int = 0,
    isSyncing: Boolean = false,
    canConfigureDatabase: Boolean = false,
    onSyncNow: () -> Unit = {},
    onConnectDatabase: () -> Unit = {},
    onAddNew: () -> Unit,
    onOpenExcelImport: () -> Unit = {},
    onDelete: (VocabularyWord) -> Unit,
    onSpeakAudio: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val categories = remember(vocabularyWords) {
        val base = listOf("All", "Communication", "Mindset", "Workplace", "Academic", "General")
        val extras = vocabularyWords.map { it.category.trim() }.filter { it.isNotBlank() && it !in base }.distinct().sorted()
        base + extras
    }

    val filteredWords = remember(vocabularyWords, searchQuery, selectedCategory) {
        vocabularyWords.filter { word ->
            val matchesCategory = selectedCategory == "All" || word.category.equals(selectedCategory, ignoreCase = true)
            val matchesSearch = searchQuery.isBlank() ||
                word.word.contains(searchQuery.trim(), ignoreCase = true) ||
                word.assameseMeaning.contains(searchQuery.trim(), ignoreCase = true) ||
                word.assameseTransliteration.contains(searchQuery.trim(), ignoreCase = true) ||
                word.meaning.contains(searchQuery.trim(), ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("teacher_vocabulary_management_list"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Summary & Metric Card
        item {
            PastelGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                backgroundBrush = PastelTokens.LavenderCardGrad,
                borderColor = PastelTokens.CardBorderStrong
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
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(PastelTokens.TintPeachBg)
                                    .border(1.dp, PastelTokens.SunnyGold, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("📖", fontSize = 20.sp)
                            }
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "English & Assamese Dictionary",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val totalWordCount = com.example.util.AssameseTranslator.getTotalWordCount()
                                Text(
                                    text = "$totalWordCount+ Active Words with Meaning",
                                    fontSize = 11.sp,
                                    color = WarningDeep,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onOpenExcelImport,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = PastelTokens.TintGreenBg,
                                    contentColor = SuccessDeep
                                ),
                                border = BorderStroke(1.dp, PastelTokens.MintGreen),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("teacher_import_excel_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("📊", fontSize = 13.sp)
                                    Text(
                                        text = "Import Excel",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessDeep,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Button(
                                onClick = onAddNew,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PastelTokens.RoyalPurple,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("teacher_add_word_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = "Add Word",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Every word you add here is instantly made searchable for students in the Speaking Hub, complete with Assamese script meaning, Romanized phonetics, and speech coaching tips.",
                        fontSize = 12.sp,
                        color = PastelTokens.MidVioletText
                    )

                    // Cloud Database Sync Banner
                    val isDbConnected = supabaseStatus is com.example.data.remote.SupabaseConnectionState.Connected
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDbConnected && pendingSyncCount == 0) {
                            PastelTokens.TintGreenBg
                        } else {
                            PastelTokens.TintPeachBg
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isDbConnected && pendingSyncCount == 0) PastelTokens.MintGreen
                            else PastelTokens.SunnyGold
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("vocab_db_sync_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = when {
                                        isSyncing -> "Syncing Assamese words with database..."
                                        isDbConnected && pendingSyncCount > 0 -> "$pendingSyncCount word(s) waiting to sync to Supabase"
                                        isDbConnected -> "Supabase Database Connected"
                                        pendingSyncCount > 0 -> "Database Offline • $pendingSyncCount word(s) saved locally"
                                        else -> "Database Not Connected (Local Mode)"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDbConnected && pendingSyncCount == 0) SuccessDeep else WarningDeep
                                )
                                Text(
                                    text = when {
                                        isDbConnected -> "Tap Sync DB to push local words & load cloud dictionary."
                                        canConfigureDatabase -> "Connect your Supabase URL & Anon Key to load & save Assamese words in the cloud."
                                        else -> "Ask Admin to connect Supabase to sync words across devices."
                                    },
                                    fontSize = 10.5.sp,
                                    color = PastelTokens.MidVioletText,
                                    lineHeight = 14.sp
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            if (isDbConnected) {
                                FilledTonalButton(
                                    onClick = onSyncNow,
                                    enabled = !isSyncing,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color.White,
                                        contentColor = SuccessDeep
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("vocab_sync_db_btn")
                                ) {
                                    Text(
                                        text = if (isSyncing) "Syncing..." else "Sync DB",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessDeep
                                    )
                                }
                            } else if (canConfigureDatabase) {
                                Button(
                                    onClick = onConnectDatabase,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PastelTokens.RoyalPurple,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("vocab_connect_db_btn")
                                ) {
                                    Text(
                                        text = "Connect DB",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search English or Assamese words...", fontSize = 13.sp, color = PastelTokens.MutedLavenderText) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear", tint = PastelTokens.MidVioletText, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                textStyle = speakingFieldTextStyle,
                colors = speakingPastelFieldColors(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vocab_search_input")
            )
        }

        // Category Filter Chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(categories) { cat ->
                    val isSel = selectedCategory == cat
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSel) PastelTokens.RoyalPurple else Color.White,
                        border = BorderStroke(
                            1.dp,
                            if (isSel) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedCategory = cat }
                    ) {
                        Text(
                            text = cat,
                            fontSize = 11.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Word Count Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Vocabulary Entries (${filteredWords.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = PastelTokens.DeepIndigoText
                )
            }
        }

        // Vocabulary List
        items(filteredWords) { word ->
            PastelGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vocab_word_${word.id}"),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header Row: Word, phonetic, category, delete
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = word.word,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = PastelTokens.DeepIndigoText
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = PastelTokens.TintLavenderBg
                            ) {
                                Text(
                                    text = word.phonetic,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.RoyalPurple,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = PastelTokens.BgSoftLavender
                            ) {
                                Text(
                                    text = word.partOfSpeech,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.MidVioletText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        IconButton(onClick = { onDelete(word) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = DestructiveRed, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Assamese Meaning Box (Warm pastel peach surface with crisp dark ink)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PastelTokens.TintPeachBg,
                        border = BorderStroke(1.dp, PastelTokens.SunnyGold)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("অসমীয়া অৰ্থ:", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = WarningDeep)
                            val displayAssamese = when {
                                word.assameseMeaning.isBlank() -> "অসমীয়া অনুবাদ উপলভ্য"
                                word.assameseTransliteration.isBlank() -> word.assameseMeaning
                                word.assameseMeaning.contains("(") -> word.assameseMeaning
                                else -> "${word.assameseMeaning} (${word.assameseTransliteration})"
                            }
                            Text(
                                text = displayAssamese,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText
                            )
                        }
                    }

                    // Meaning and Example Sentence
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = word.meaning,
                            fontSize = 12.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        if (word.exampleSentence.isNotBlank()) {
                            Text(
                                text = "\"${word.exampleSentence}\"",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                            )
                        }
                    }

                    // Audio Playback Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = { onSpeakAudio(word.word, true) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = PastelTokens.TintLavenderBg,
                                contentColor = PastelTokens.RoyalPurple
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(15.dp), tint = PastelTokens.RoyalPurple)
                            Spacer(Modifier.width(4.dp))
                            Text("0.7x Slow", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                        }

                        Button(
                            onClick = { onSpeakAudio(word.word, false) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PastelTokens.RoyalPurple,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text("Normal Audio", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateTeacherVocabularyWordDialog(
    onDismiss: () -> Unit,
    onOpenExcelImport: (() -> Unit)? = null,
    onCreate: (
        word: String,
        assameseMeaning: String,
        assameseTransliteration: String,
        phonetic: String,
        syllables: String,
        partOfSpeech: String,
        category: String,
        coachingTip: String,
        exampleSentence: String,
        meaning: String
    ) -> Unit
) {
    var word by remember { mutableStateOf("") }
    var assameseMeaning by remember { mutableStateOf("") }
    var assameseTransliteration by remember { mutableStateOf("") }
    var phonetic by remember { mutableStateOf("") }
    var syllables by remember { mutableStateOf("") }
    var partOfSpeech by remember { mutableStateOf("noun") }
    var category by remember { mutableStateOf("General") }
    var coachingTip by remember { mutableStateOf("") }
    var exampleSentence by remember { mutableStateOf("") }
    var meaning by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("📖", fontSize = 20.sp)
                Text("Add Word with Assamese Meaning", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = PastelTokens.DeepIndigoText)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick Excel / CSV Sheet Import Banner Option
                if (onOpenExcelImport != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PastelTokens.TintGreenBg,
                        border = BorderStroke(1.dp, PastelTokens.MintGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenExcelImport() }
                            .testTag("dialog_open_excel_import_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PastelTokens.MintGreenDeep,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("📊", fontSize = 16.sp)
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Import from Excel / CSV Sheet",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = SuccessDeep
                                    )
                                    Text(
                                        text = "Bulk upload English-to-Assamese words table (.xlsx / .csv)",
                                        fontSize = 10.5.sp,
                                        color = PastelTokens.MidVioletText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = SuccessDeep,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // English Word + Auto-detect button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = word,
                        onValueChange = {
                            word = it
                            if (it.isNotBlank()) {
                                val analysis = com.example.service.PhoneticsAiEngine.analyzeWord(it)
                                if (phonetic.isBlank()) phonetic = analysis.ipa
                                if (syllables.isBlank()) syllables = analysis.syllables
                                if (coachingTip.isBlank()) coachingTip = analysis.coachingTip
                                if (assameseMeaning.isBlank() && analysis.assameseMeaning.isNotBlank()) {
                                    assameseMeaning = analysis.assameseMeaning
                                }
                                if (assameseTransliteration.isBlank() && analysis.assameseTransliteration.isNotBlank()) {
                                    assameseTransliteration = analysis.assameseTransliteration
                                }
                            }
                        },
                        label = { Text("English Word *", color = if (word.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = speakingFieldTextStyle,
                        colors = speakingPastelFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("teacher_vocab_word_input")
                    )

                    FilledTonalButton(
                        onClick = {
                            if (word.isNotBlank()) {
                                val analysis = com.example.service.PhoneticsAiEngine.analyzeWord(word)
                                phonetic = analysis.ipa
                                syllables = analysis.syllables
                                coachingTip = analysis.coachingTip
                                assameseMeaning = analysis.assameseMeaning
                                assameseTransliteration = analysis.assameseTransliteration
                                if (meaning.isBlank()) meaning = analysis.meaning
                                if (exampleSentence.isBlank()) exampleSentence = analysis.exampleSentence
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = PastelTokens.TintLavenderBg,
                            contentColor = PastelTokens.RoyalPurple
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("✨ Auto", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                    }
                }

                // Assamese Script Meaning
                OutlinedTextField(
                    value = assameseMeaning,
                    onValueChange = { assameseMeaning = it },
                    label = { Text("অসমীয়া অৰ্থ (Assamese Meaning) *", color = if (assameseMeaning.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    placeholder = { Text("e.g. আৰামদায়ক / ধুনীয়া", color = PastelTokens.MutedLavenderText) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("teacher_vocab_assamese_input")
                )

                // Assamese Transliteration (Romanized)
                OutlinedTextField(
                    value = assameseTransliteration,
                    onValueChange = { assameseTransliteration = it },
                    label = { Text("Assamese Transliteration (Pronunciation in English)", color = if (assameseTransliteration.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    placeholder = { Text("e.g. Aaramdayok / Dhuniya", color = PastelTokens.MutedLavenderText) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // IPA Phonetic & Syllables
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = phonetic,
                        onValueChange = { phonetic = it },
                        label = { Text("IPA Phonetic", color = if (phonetic.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                        placeholder = { Text("e.g. /ˈkʌmftəbl/", color = PastelTokens.MutedLavenderText) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = speakingFieldTextStyle,
                        colors = speakingPastelFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = syllables,
                        onValueChange = { syllables = it },
                        label = { Text("Syllables", color = if (syllables.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                        placeholder = { Text("e.g. com · fort · a · ble", color = PastelTokens.MutedLavenderText) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = speakingFieldTextStyle,
                        colors = speakingPastelFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Part of Speech & Category
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = partOfSpeech,
                        onValueChange = { partOfSpeech = it },
                        label = { Text("Part of Speech", color = if (partOfSpeech.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                        placeholder = { Text("noun, verb, adj", color = PastelTokens.MutedLavenderText) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = speakingFieldTextStyle,
                        colors = speakingPastelFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category", color = if (category.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                        placeholder = { Text("Academic, General", color = PastelTokens.MutedLavenderText) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = speakingFieldTextStyle,
                        colors = speakingPastelFieldColors(),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Example Sentence
                OutlinedTextField(
                    value = exampleSentence,
                    onValueChange = { exampleSentence = it },
                    label = { Text("Example Sentence", color = if (exampleSentence.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    placeholder = { Text("e.g. We use this word in daily conversations.", color = PastelTokens.MutedLavenderText) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Speech Coaching Tip
                OutlinedTextField(
                    value = coachingTip,
                    onValueChange = { coachingTip = it },
                    label = { Text("Speech Coach Pronunciation Tip", color = if (coachingTip.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    placeholder = { Text("e.g. Stress the first syllable clearly.", color = PastelTokens.MutedLavenderText) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = speakingFieldTextStyle,
                    colors = speakingPastelFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (word.isNotBlank() && assameseMeaning.isNotBlank()) {
                        onCreate(
                            word,
                            assameseMeaning,
                            assameseTransliteration,
                            phonetic,
                            syllables,
                            partOfSpeech,
                            category,
                            coachingTip,
                            exampleSentence,
                            meaning
                        )
                    }
                },
                enabled = word.isNotBlank() && assameseMeaning.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    "Save to Dictionary",
                    fontWeight = FontWeight.Bold,
                    color = if (word.isNotBlank() && assameseMeaning.isNotBlank()) Color.White else PastelTokens.MutedLavenderText
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

// -------------------------------------------------------------
// IMPORT ENGLISH TO ASSAMESE WORDS EXCEL / CSV DIALOG
// -------------------------------------------------------------
@Composable
fun ImportAssameseWordsExcelDialog(
    onDismiss: () -> Unit,
    onImportWords: (List<com.example.util.ParsedVocabRow>) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(0) } // 0 = File Upload (.xlsx / .csv), 1 = Paste Spreadsheet Rows
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var rawInputText by remember { mutableStateOf("") }
    var parsedWords by remember { mutableStateOf<List<com.example.util.ParsedVocabRow>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isParsing by remember { mutableStateOf(false) }

    // Launcher for Android Document Picker (.xlsx and .csv files)
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            try {
                isParsing = true
                errorMessage = null
                // Query display name
                var name: String? = null
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIdx != -1 && cursor.moveToFirst()) {
                        name = cursor.getString(nameIdx)
                    }
                }
                val fileName = name ?: uri.lastPathSegment ?: "spreadsheet.xlsx"
                selectedFileName = fileName

                val rows = com.example.util.ExcelWordSheetParser.parseFromUri(context, uri, fileName)
                if (rows.isEmpty()) {
                    errorMessage = "No valid English words found in '$fileName'. Please check column headers."
                    parsedWords = emptyList()
                } else {
                    parsedWords = rows
                    errorMessage = null
                }
            } catch (e: Exception) {
                errorMessage = "Failed to parse file: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                isParsing = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("import_assamese_excel_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PastelTokens.MintGreenDeep),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("📊", fontSize = 18.sp)
                    }
                    Column {
                        Text(
                            text = "Import Excel Sheet",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            text = "English to Assamese Vocabulary",
                            fontSize = 11.sp,
                            color = SuccessDeep,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = PastelTokens.MidVioletText, modifier = Modifier.size(18.dp))
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Tab Selection: Upload File vs Paste Rows
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = PastelTokens.BgSoftLavender,
                    contentColor = PastelTokens.RoyalPurple,
                    indicator = { tabPositions ->
                        if (selectedTab < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = PastelTokens.RoyalPurple
                            )
                        }
                    },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        selectedContentColor = PastelTokens.RoyalPurple,
                        unselectedContentColor = PastelTokens.MidVioletText,
                        text = {
                            Text(
                                "📁 File (.xlsx / .csv)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedTab == 0) PastelTokens.RoyalPurple else PastelTokens.MidVioletText
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        selectedContentColor = PastelTokens.RoyalPurple,
                        unselectedContentColor = PastelTokens.MidVioletText,
                        text = {
                            Text(
                                "📋 Paste Rows",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedTab == 1) PastelTokens.RoyalPurple else PastelTokens.MidVioletText
                            )
                        }
                    )
                }

                if (selectedTab == 0) {
                    // Option 1: File Picker Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PastelTokens.TintGreenBg,
                        border = BorderStroke(1.2.dp, PastelTokens.MintGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                documentPickerLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/vnd.ms-excel",
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "text/plain",
                                        "*/*"
                                    )
                                )
                            }
                            .testTag("select_excel_file_picker_btn")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.UploadFile,
                                    contentDescription = null,
                                    tint = PastelTokens.MintGreenDeep,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = selectedFileName ?: "Tap to select .xlsx or .csv file",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (selectedFileName != null) SuccessDeep else PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Supports Excel sheets with English Word & Assamese Meaning columns",
                                fontSize = 10.5.sp,
                                color = PastelTokens.MidVioletText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Quick Sample Template Loader Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val sampleCsv = com.example.util.ExcelWordSheetParser.getSampleExcelTemplateCsv()
                                parsedWords = com.example.util.ExcelWordSheetParser.parseRawText(sampleCsv)
                                selectedFileName = "Sample_Assamese_Vocab.xlsx"
                                errorMessage = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = PastelTokens.TintLavenderBg,
                                contentColor = PastelTokens.RoyalPurple
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("load_sample_excel_template_btn")
                        ) {
                            Text("✨ Load Sample Words", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                        }

                        Spacer(Modifier.width(6.dp))

                        Text(
                            text = "Auto-fills IPA & tips",
                            fontSize = 10.sp,
                            color = PastelTokens.MidVioletText
                        )
                    }
                } else {
                    // Option 2: Paste Rows Text Field
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Paste spreadsheet rows (CSV or Tab-separated):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = PastelTokens.MidVioletText
                        )
                        OutlinedTextField(
                            value = rawInputText,
                            onValueChange = {
                                rawInputText = it
                                if (it.isNotBlank()) {
                                    val rows = com.example.util.ExcelWordSheetParser.parseRawText(it)
                                    parsedWords = rows
                                    if (rows.isEmpty()) {
                                        errorMessage = "Could not parse rows. Use: Word, Assamese Meaning"
                                    } else {
                                        errorMessage = null
                                    }
                                } else {
                                    parsedWords = emptyList()
                                }
                            },
                            placeholder = {
                                Text(
                                    "Word, অসমীয়া অৰ্থ, Transliteration, IPA\nConfidence, আত্মবিশ্বাস, Aatmabixwaas, /ˈkɒnfɪdəns/\nOpportunity, সুযোগ, Xujog, /ˌɒpəˈtjuːnɪti/",
                                    fontSize = 11.sp
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 12.sp),
                            colors = speakingPastelFieldColors(),
                            minLines = 4,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("paste_excel_rows_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    rawInputText = com.example.util.ExcelWordSheetParser.getSampleExcelTemplateCsv()
                                    parsedWords = com.example.util.ExcelWordSheetParser.parseRawText(rawInputText)
                                    errorMessage = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Paste Sample Template", fontSize = 11.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                            }

                            if (rawInputText.isNotBlank()) {
                                TextButton(
                                    onClick = { rawInputText = ""; parsedWords = emptyList() },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Clear", fontSize = 11.sp, color = DestructiveRed, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // Error Message if any
                errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DestructiveBg,
                        border = BorderStroke(1.dp, PastelTokens.SoftCoral),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = DestructiveRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Parsed Preview List
                if (parsedWords.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Preview Words (${parsedWords.size})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = SuccessDeep
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = PastelTokens.TintGreenBg,
                                border = BorderStroke(0.8.dp, PastelTokens.MintGreen)
                            ) {
                                Text(
                                    text = "Ready to Import",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessDeep,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PastelTokens.BgSoftLavender.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(parsedWords) { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.White)
                                            .border(0.8.dp, PastelTokens.CardBorder, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = row.englishWord,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = PastelTokens.DeepIndigoText
                                                )
                                                if (row.ipa.isNotBlank()) {
                                                    Text(
                                                        text = row.ipa,
                                                        fontSize = 10.sp,
                                                        color = PastelTokens.RoyalPurple
                                                    )
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = row.assameseMeaning,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = WarningDeep
                                                )
                                                if (row.assameseTransliteration.isNotBlank()) {
                                                    Text(
                                                        text = "(${row.assameseTransliteration})",
                                                        fontSize = 10.sp,
                                                        color = PastelTokens.MidVioletText
                                                    )
                                                }
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = PastelTokens.TintLavenderBg
                                        ) {
                                            Text(
                                                text = row.category,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = PastelTokens.RoyalPurple,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedWords.isNotEmpty()) {
                        onImportWords(parsedWords)
                    }
                },
                enabled = parsedWords.isNotEmpty() && !isParsing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.MintGreenDeep,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_import_excel_words_btn")
            ) {
                Text(
                    text = if (parsedWords.isEmpty()) "Import 0 Words" else "Import ${parsedWords.size} Words",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

package com.example.ui.screens.teacher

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.example.util.CertificatePdfGenerator
import com.example.ui.components.SpeaklyCertificatePreviewDialog
import com.example.util.ExcelExamSheetParser
import com.example.util.ExcelWordSheetParser
import com.example.util.ParsedMissingLetterRow
import com.example.util.ParsedSentenceBuilderRow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.components.SectionHeader
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.*
import com.example.ui.MainViewModel
import com.example.ui.screens.student.formatAvatarPointsFull
import com.example.ui.screens.student.formatAvatarPointsShort
import com.example.ui.TeacherSpeakingSection
import com.example.ui.TeacherTab
import com.example.ui.screens.common.SpeakingAndPhoneticsManagement
import com.example.ui.screens.common.SpeakingManageTab
import com.example.ui.theme.*
import com.example.util.DashboardMetricsCalculator
import com.example.util.DashboardMetricsInput
import com.example.util.ExamTimeFormatter
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun TeacherMainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val currentTab by viewModel.currentTeacherTab.collectAsState()
    val showAiKeyDialog by viewModel.showAiKeyDialog.collectAsState()

    if (showAiKeyDialog) {
        com.example.ui.components.AiApiKeyIntegrationDialog(
            viewModel = viewModel,
            onDismiss = { viewModel.closeAiKeyDialog() }
        )
    }

    when (currentTab) {
        TeacherTab.DASHBOARD -> TeacherDashboard(viewModel, modifier)
        TeacherTab.STUDENTS -> TeacherStudentsManagement(viewModel, modifier)
        TeacherTab.GAMES -> TeacherGameCreator(viewModel, modifier)
        TeacherTab.SPEAKING_REVIEW -> TeacherSpeakingReview(viewModel, modifier)
        TeacherTab.EXAMS -> TeacherExamsManagementScreen(viewModel, modifier)
    }
}


// -------------------------------------------------------------
// TEACHER DASHBOARD
// -------------------------------------------------------------
@Composable
fun TeacherDashboard(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val currentUser by viewModel.currentUser.collectAsState()
    val submissions by viewModel.submissions.collectAsState()
    val students by viewModel.adminStudents.collectAsState()
    val teachers by viewModel.adminTeachers.collectAsState()
    val exams by viewModel.exams.collectAsState()
    val examSubmissions by viewModel.examSubmissions.collectAsState()
    val assignments by viewModel.assignments.collectAsState()
    val academicClasses by viewModel.academicClasses.collectAsState()
    val wordMatches by viewModel.wordMatchChallenges.collectAsState()
    val missingLetters by viewModel.missingLettersChallenges.collectAsState()
    val sentences by viewModel.sentenceBuilderChallenges.collectAsState()
    val listenChooses by viewModel.listenChooseChallenges.collectAsState()
    val pronBattles by viewModel.pronunciationBattleChallenges.collectAsState()
    val fastVocabs by viewModel.fastVocabularyChallenges.collectAsState()
    val grammarQuestions by viewModel.grammarChallenges.collectAsState()
    val pictureVocabs by viewModel.pictureVocabChallenges.collectAsState()
    val adventureWorlds by viewModel.adventureWorlds.collectAsState()
    val pronunciationDrills by viewModel.pronunciationDrills.collectAsState()
    val speakingPrompts by viewModel.speakingPrompts.collectAsState()
    val vocabularyWords by viewModel.vocabularyWords.collectAsState()
    val isAdminSession by viewModel.isAdminSession.collectAsState()
    val maintenanceMode by viewModel.maintenanceMode.collectAsState()

    var selectedCohortScope by remember { mutableStateOf(DashboardMetricsInput.SCOPE_ALL_CLASSES) }
    var showCohortDropdown by remember { mutableStateOf(false) }
    var showXpStudentPicker by remember { mutableStateOf(false) }
    var dashboardStudentForXp by remember { mutableStateOf<StudentManagementInfo?>(null) }
    var dashboardXpNotice by remember { mutableStateOf<String?>(null) }
    val cloudNotice by viewModel.cloudSyncNotice.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.triggerCloudSync(force = false)
    }
    LaunchedEffect(cloudNotice) {
        cloudNotice?.let {
            if (it.contains("XP", ignoreCase = true) || it.contains("student", ignoreCase = true)) {
                dashboardXpNotice = it
                viewModel.clearCloudSyncNotice()
            }
        }
    }

    val cohortOptions = remember(academicClasses) {
        listOf(
            DashboardMetricsInput.SCOPE_ALL_CLASSES,
            DashboardMetricsInput.SCOPE_ACTIVE_ONLY
        ) + academicClasses
    }

    val metrics = remember(
        students,
        teachers,
        submissions,
        exams,
        examSubmissions,
        assignments,
        wordMatches,
        missingLetters,
        sentences,
        listenChooses,
        pronBattles,
        fastVocabs,
        grammarQuestions,
        pictureVocabs,
        adventureWorlds,
        pronunciationDrills,
        speakingPrompts,
        vocabularyWords,
        selectedCohortScope
    ) {
        DashboardMetricsCalculator.calculate(
            DashboardMetricsInput(
                students = students,
                teachers = teachers,
                submissions = submissions,
                exams = exams,
                examSubmissions = examSubmissions,
                assignments = assignments,
                wordMatchChallengesCount = wordMatches.size,
                missingLettersChallengesCount = missingLetters.size,
                sentenceBuilderChallengesCount = sentences.size,
                listenChooseChallengesCount = listenChooses.size,
                pronunciationBattleChallengesCount = pronBattles.size,
                fastVocabularyChallengesCount = fastVocabs.size,
                grammarChallengesCount = grammarQuestions.size,
                pictureVocabChallengesCount = pictureVocabs.size,
                adventureWorlds = adventureWorlds,
                pronunciationDrillsCount = pronunciationDrills.size,
                speakingPromptsCount = speakingPrompts.size,
                vocabularyWordsCount = vocabularyWords.size,
                scopeFilter = selectedCohortScope
            )
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("teacher_dashboard_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Admin Session Banner if viewing as Teacher
        if (isAdminSession) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.4.dp, PastelTokens.CardBorderStrong),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_admin_preview_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(PastelTokens.SunnyGold, PastelTokens.SunnyOrange))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("👑", fontSize = 16.sp)
                            }
                            Column {
                                Text(
                                    "Admin Session Active",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PastelTokens.DeepIndigoText
                                )
                                Text(
                                    "Viewing Teacher Portal • Direct return without PIN",
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText
                                )
                            }
                        }
                        Button(
                            onClick = { viewModel.returnToAdminPanel() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PastelTokens.RoyalPurple,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("teacher_dashboard_back_to_admin_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(13.dp), tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text("Back to Admin", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                }
            }
        }

        // Teacher Banner Card (Vibrant royal purple pastel hero matching Student Home & Admin)
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                border = BorderStroke(1.6.dp, Color.White.copy(alpha = 0.72f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF7C3AED),
                                    Color(0xFF9333EA),
                                    Color(0xFFEC4899).copy(alpha = 0.90f)
                                )
                            )
                        )
                ) {
                    KpiCardFluidWave(
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .align(Alignment.BottomCenter)
                    )

                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TeacherPortraitAvatar(
                            modifier = Modifier.size(66.dp)
                        )

                        Spacer(Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = currentUser.name.ifBlank { "Prof. Eleanor Vance" },
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.5.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val departmentOrBatch = currentUser.batch.ifBlank { "Class 10 & 9" }
                            Text(
                                text = "Faculty Instructor • $departmentOrBatch",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF3E8FF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF4ADE80))
                                    )
                                    Text(
                                        text = "Faculty Active Today",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        TeacherGraduationBooksIllustration(
                            modifier = Modifier.size(width = 86.dp, height = 74.dp)
                        )
                    }
                }
            }
        }

        // Maintenance Mode Control Card (Blocks all student downloads & shows maintenance page)
        item(key = "teacher_maintenance_mode_card") {
            com.example.ui.components.MaintenanceModeControlCard(
                config = maintenanceMode,
                onToggle = { enabled ->
                    viewModel.updateMaintenanceMode(enabled = enabled)
                },
                onSaveDetails = { eta, msg, subMsg ->
                    viewModel.updateMaintenanceMode(
                        enabled = maintenanceMode.enabled,
                        estimatedTime = eta,
                        message = msg,
                        subMessage = subMsg
                    )
                },
                onPreviewClick = { viewModel.setMaintenancePreviewVisible(true) }
            )
        }

        // Compact Premium AI Speech & Cloud Connection Card for Faculty
        item {
            val isGeminiConfigured by viewModel.isGeminiConfigured.collectAsState()
            val apiKeySource by viewModel.apiKeySource.collectAsState()
            val activeModel by viewModel.activeAiModel.collectAsState()

            TeacherAiConnectionCard(
                isConfigured = isGeminiConfigured,
                activeModel = activeModel,
                apiKeySource = apiKeySource,
                onClick = { viewModel.openAiKeyDialog() }
            )
        }

        // Section: Classroom Overview & Metrics (Live Real-Time Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = null,
                            tint = PastelTokens.RoyalPurple,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Classroom Overview",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.5.sp,
                            color = PastelTokens.DeepIndigoText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.94f),
                            shadowElevation = 4.dp,
                            border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showCohortDropdown = true }
                                .testTag("teacher_kpi_scope_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterList,
                                    contentDescription = null,
                                    tint = PastelTokens.RoyalPurple,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = selectedCohortScope,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.DeepIndigoText
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = PastelTokens.RoyalPurple,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showCohortDropdown,
                            onDismissRequest = { showCohortDropdown = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            cohortOptions.forEach { scope ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = scope,
                                            fontSize = 12.sp,
                                            color = if (scope == selectedCohortScope) PastelTokens.RoyalPurple else PastelTokens.DeepIndigoText,
                                            fontWeight = if (scope == selectedCohortScope) FontWeight.ExtraBold else FontWeight.Medium
                                        )
                                    },
                                    onClick = {
                                        selectedCohortScope = scope
                                        showCohortDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Row 1: Enrolled Students & Pending Voice
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TeacherMetricCard(
                        title = "Enrolled Students",
                        value = "${metrics.totalStudents}",
                        icon = Icons.Rounded.Groups,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teacher_kpi_students_card"),
                        tag = "${metrics.activeStudents} Active",
                        growth = "${metrics.distinctClassesCount} ${if (metrics.distinctClassesCount == 1) "class" else "classes"} • ${metrics.needsHelpStudentsCount} <80%",
                        watermarkIcon = Icons.Rounded.Groups,
                        statusIcon = Icons.Rounded.People,
                        statusColor = Color(0xFF38BDF8),
                        onClick = { viewModel.selectTeacherTab(TeacherTab.STUDENTS) }
                    )
                    TeacherMetricCard(
                        title = "Pending Voice",
                        value = "${metrics.pendingVoiceSubmissions}",
                        icon = Icons.Rounded.Headphones,
                        color = Color(0xFFF59E0B),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teacher_kpi_pending_voice_card"),
                        tag = if (metrics.pendingVoiceSubmissions > 0) "Needs Review" else "All Reviewed",
                        growth = "${metrics.gradedVoiceSubmissions} graded of ${metrics.totalVoiceSubmissions} total",
                        watermarkIcon = Icons.Rounded.Mic,
                        statusIcon = if (metrics.pendingVoiceSubmissions > 0) Icons.Rounded.PendingActions else Icons.Rounded.CheckCircle,
                        statusColor = if (metrics.pendingVoiceSubmissions > 0) Color(0xFFFBBF24) else Color(0xFF4ADE80),
                        onClick = {
                            viewModel.selectTeacherSpeakingSection(TeacherSpeakingSection.SUBMISSIONS)
                            viewModel.selectTeacherTab(TeacherTab.SPEAKING_REVIEW)
                        }
                    )
                }

                // Row 2: Avg Speaking Fluency & Active Practice Drills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TeacherMetricCard(
                        title = "Avg Speaking Fluency",
                        value = metrics.avgFluencyScoreFormatted,
                        icon = Icons.Rounded.Mic,
                        color = Color(0xFF10B981),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teacher_kpi_fluency_card"),
                        tag = "Speak ${metrics.avgSpeakingScore.roundToInt()}%",
                        growth = "${metrics.topFluencyStudentsCount} top performers (≥85%)",
                        watermarkIcon = Icons.Rounded.TrendingUp,
                        statusIcon = Icons.Rounded.Insights,
                        statusColor = if (metrics.avgFluencyScore >= 80.0) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                        onClick = { viewModel.selectTeacherTab(TeacherTab.STUDENTS) }
                    )
                    TeacherMetricCard(
                        title = "Active Practice Drills",
                        value = "${metrics.totalPracticeDrills}",
                        icon = Icons.Rounded.SportsEsports,
                        color = Color(0xFFA855F7),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teacher_kpi_drills_card"),
                        tag = "${metrics.activePracticeCategoriesCount} Categories",
                        growth = "${metrics.totalSpeakingPrompts} prompts • ${metrics.totalPronunciationDrills} drills",
                        watermarkIcon = Icons.Rounded.SportsEsports,
                        statusIcon = Icons.Rounded.Extension,
                        statusColor = Color(0xFFC084FC),
                        onClick = { viewModel.selectTeacherTab(TeacherTab.GAMES) }
                    )
                }
            }
        }

        // Section: Faculty Quick Operations
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("🚀", fontSize = 18.sp)
                Text(
                    text = "Faculty Quick Operations",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.5.sp,
                    color = PastelTokens.DeepIndigoText
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TeacherQuickOperationCard(
                    title = "Manage Students",
                    subtitle = "Roster & CEFR Levels",
                    icon = Icons.Rounded.ManageAccounts,
                    color = Color(0xFF29A9FF),
                    gradient = listOf(Color(0xFF29A9FF), Color(0xFF0A6BE6)),
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.selectTeacherTab(TeacherTab.STUDENTS) }
                )
                TeacherQuickOperationCard(
                    title = "Add Game Challenge",
                    subtitle = "Word match, sentence, etc.",
                    icon = Icons.Rounded.SportsEsports,
                    color = Color(0xFFA855F7),
                    gradient = listOf(Color(0xFFA855F7), Color(0xFF6B21E8)),
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.selectTeacherTab(TeacherTab.GAMES) }
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TeacherQuickActionCard(
                    title = "AI Speaking",
                    subtitle = "Speech Prompts & Tasks",
                    icon = "🎙️",
                    color = PastelTokens.MintGreenDeep,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.selectTeacherSpeakingSection(TeacherSpeakingSection.MANAGE_SPEAKING)
                        viewModel.selectTeacherTab(TeacherTab.SPEAKING_REVIEW)
                    }
                )
                TeacherQuickActionCard(
                    title = "Phonetics & Drills",
                    subtitle = "IPA & Accent Coach",
                    icon = "🎯",
                    color = PastelTokens.SunnyOrange,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.selectTeacherSpeakingSection(TeacherSpeakingSection.MANAGE_PHONETICS)
                        viewModel.selectTeacherTab(TeacherTab.SPEAKING_REVIEW)
                    }
                )
            }
        }

        // Quick Access: Award XP Points to Any Student
        item(key = "teacher_dashboard_award_xp_card") {
            PastelGlassCard(
                borderColor = Color(0xFFF59E0B).copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { showXpStudentPicker = true }
                    .testTag("teacher_dashboard_add_xp_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFFFFBEB), Color(0xFFFEF3C7))
                            )
                        )
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFD97706),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Add XP Points to Any Student",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp,
                            color = Color(0xFF78350F)
                        )
                        Text(
                            text = "Tap to pick any learner and award bonus XP instantly",
                            fontSize = 11.5.sp,
                            color = Color(0xFF92400E)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFD97706)
                    ) {
                        Text(
                            text = "+XP",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        dashboardXpNotice?.let { msg ->
            item(key = "teacher_dashboard_xp_notice") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PastelTokens.TintGreenBg,
                    border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = msg,
                            color = Color(0xFF065F46),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { dashboardXpNotice = null },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = Color(0xFF065F46), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Quick Access: English & Assamese Vocabulary Words Management
        item {
            PastelGlassCard(
                borderColor = PastelTokens.SunnyGold.copy(alpha = 0.85f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
                        viewModel.selectTeacherSpeakingSection(TeacherSpeakingSection.MANAGE_SPEAKING)
                        viewModel.selectTeacherTab(TeacherTab.SPEAKING_REVIEW)
                    }
                    .testTag("teacher_assamese_vocab_shortcut_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PastelTokens.TintPeachBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("📖", fontSize = 24.sp)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "English & Assamese Vocabulary",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = PastelTokens.DeepIndigoText
                            )
                            Text(
                                text = "Add words with Assamese meanings, IPA & syllables so students can search and practice them.",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText
                            )
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.selectTeacherSpeakingSection(TeacherSpeakingSection.MANAGE_SPEAKING)
                            viewModel.selectTeacherTab(TeacherTab.SPEAKING_REVIEW)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PastelTokens.SunnyOrange,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Word", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
            }
        }

        // Action Quick Access for Speaking Review
        item {
            PastelGlassCard(
                borderColor = PastelTokens.SkyBlue.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
                        viewModel.selectTeacherSpeakingSection(TeacherSpeakingSection.SUBMISSIONS)
                        viewModel.selectTeacherTab(TeacherTab.SPEAKING_REVIEW)
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PastelTokens.TintBlueBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = PastelTokens.SkyBlueDeep, modifier = Modifier.size(22.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Review Spoken Submissions", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = PastelTokens.DeepIndigoText)
                            val pendingLabel = when (metrics.pendingVoiceSubmissions) {
                                0 -> "All ${metrics.totalVoiceSubmissions} voice recordings have been graded"
                                1 -> "1 voice audio recording waiting for grading"
                                else -> "${metrics.pendingVoiceSubmissions} voice audio recordings waiting for grading"
                            }
                            Text(pendingLabel, fontSize = 12.sp, color = PastelTokens.MidVioletText)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(PastelTokens.TintBlueBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = PastelTokens.SkyBlueDeep)
                    }
                }
            }
        }

        // Dynamic Cohort Attention & Phoneme Alerts Card
        item {
            PastelGlassCard(
                borderColor = PastelTokens.SunnyGold.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("⚠️ Cohort Attention & Phoneme Alerts", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = PastelTokens.DeepIndigoText)
                    metrics.cohortAlerts.forEach { alert ->
                        WeakAreaRow(
                            area = alert.title,
                            count = alert.badge,
                            isWarning = alert.isWarning
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(56.dp))
        }
    }

    if (showXpStudentPicker) {
        SelectStudentToAddXpDialog(
            students = students,
            onDismiss = { showXpStudentPicker = false },
            onStudentSelected = { picked ->
                showXpStudentPicker = false
                dashboardStudentForXp = picked
            }
        )
    }

    dashboardStudentForXp?.let { student ->
        val latest = students.firstOrNull { it.id == student.id } ?: student
        AwardStudentXpDialog(
            student = latest,
            onDismiss = { dashboardStudentForXp = null },
            onConfirmAward = { deltaXp, reason ->
                val updated = viewModel.awardStudentXpPoints(
                    studentId = latest.id,
                    deltaXp = deltaXp,
                    reason = reason,
                    studentEmail = latest.email
                )
                dashboardStudentForXp = null
                if (updated != null) {
                    dashboardXpNotice = "Added +${formatAvatarPointsFull(deltaXp)} XP to ${updated.name}! New total: ${formatAvatarPointsFull(updated.xpPoints)} XP"
                    viewModel.speakAudio("Added $deltaXp XP points to ${updated.name}")
                } else {
                    dashboardXpNotice = "Unable to add XP to ${latest.name}. Please refresh and try again."
                }
            }
        )
    }
}

// -------------------------------------------------------------
// TEACHER STUDENTS MANAGEMENT (COMPREHENSIVE)
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TeacherStudentsManagement(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val students by viewModel.adminStudents.collectAsState()
    val academicClasses by viewModel.academicClasses.collectAsState()
    val isSyncingCloud by viewModel.isSyncingCloud.collectAsState()
    val lastCloudSyncError by viewModel.lastCloudSyncError.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var selectedBatchFilter by remember { mutableStateOf("All") }
    var selectedStudentForDetail by remember { mutableStateOf<StudentManagementInfo?>(null) }
    var studentForXpAward by remember { mutableStateOf<StudentManagementInfo?>(null) }
    var studentForKudos by remember { mutableStateOf<StudentManagementInfo?>(null) }
    var isSendingKudos by remember { mutableStateOf(false) }
    var showXpStudentPicker by remember { mutableStateOf(false) }
    var studentPendingForceLogout by remember { mutableStateOf<StudentManagementInfo?>(null) }
    var actionToast by remember { mutableStateOf<String?>(null) }
    val cloudNotice by viewModel.cloudSyncNotice.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.triggerCloudSync()
    }
    LaunchedEffect(cloudNotice) {
        cloudNotice?.let {
            if (it.contains("XP", ignoreCase = true) || it.contains("student", ignoreCase = true)) {
                actionToast = it
                viewModel.clearCloudSyncNotice()
            }
        }
    }
    LaunchedEffect(actionToast) {
        if (actionToast != null) {
            delay(4500L)
            actionToast = null
        }
    }

    // Dialog State Controllers
    var showManageClassesDialog by remember { mutableStateOf(false) }
    var showCreateStudentDialog by remember { mutableStateOf(false) }

    val filteredStudents = remember(students, searchQuery, selectedBatchFilter) {
        students.filter { student ->
            val matchesQuery = student.name.contains(searchQuery, ignoreCase = true) ||
                    student.email.contains(searchQuery, ignoreCase = true) ||
                    student.batch.contains(searchQuery, ignoreCase = true)
            val matchesBatch = when (selectedBatchFilter) {
                "All" -> true
                "Needs Help (<80%)" -> student.speakingScore < 80
                "Top Fluency (≥85%)" -> student.speakingScore >= 85
                else -> student.batch.equals(selectedBatchFilter, ignoreCase = true)
            }
            matchesQuery && matchesBatch
        }
    }

    var activeStudentSubTab by remember { mutableStateOf("ROSTER") }

    Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Frosted white sub-tab pill bar
        Surface(
            color = Color.White.copy(alpha = 0.94f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (activeStudentSubTab == "ROSTER") PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable { activeStudentSubTab = "ROSTER" }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)) {
                        Text(
                            "👥 Cohort Roster",
                            color = if (activeStudentSubTab == "ROSTER") Color.White else PastelTokens.DeepIndigoText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (activeStudentSubTab == "ADVENTURE") PastelTokens.VibrantViolet else PastelTokens.BgSoftLavender,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable { activeStudentSubTab = "ADVENTURE" }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)) {
                        Text(
                            "🗺️ Adventure Progress",
                            color = if (activeStudentSubTab == "ADVENTURE") Color.White else PastelTokens.DeepIndigoText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (activeStudentSubTab == "ADVENTURE") {
            com.example.ui.screens.common.TeacherAdventureProgressTracker(
                viewModel = viewModel,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
                    .testTag("teacher_students_screen"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
            ) {
        item {
            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Assigned Students Cohort", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = PastelTokens.DeepIndigoText)
                            Text("Manage student levels, class groups, and enrollments", fontSize = 12.sp, color = PastelTokens.MidVioletText)
                        }
                        Surface(
                            shape = CircleShape,
                            color = PastelTokens.TintLavenderBg,
                            border = BorderStroke(1.dp, PastelTokens.CardBorderStrong)
                        ) {
                            IconButton(
                                onClick = { viewModel.triggerCloudSync(force = true) },
                                modifier = Modifier.testTag("teacher_students_refresh_btn")
                            ) {
                                if (isSyncingCloud) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = PastelTokens.RoyalPurple
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = "Refresh students from cloud",
                                        tint = PastelTokens.RoyalPurple
                                    )
                                }
                            }
                        }
                    }

                    if (!viewModel.supabaseService.isConfigured() || lastCloudSyncError != null) {
                        val bannerText = if (!viewModel.supabaseService.isConfigured()) {
                            "Cloud database is not connected. Newly registered students from other devices require Supabase setup."
                        } else {
                            "Cloud sync issue: ${lastCloudSyncError.orEmpty()}"
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PastelTokens.TintPeachBg,
                            border = BorderStroke(1.dp, PastelTokens.SunnyOrange.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bannerText,
                                    fontSize = 12.sp,
                                    color = Color(0xFF92400E),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Action Controls: Manage Classes (Add/Delete) & Create New Student Account
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showManageClassesDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.2.dp, PastelTokens.SoftViolet),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PastelTokens.TintLavenderBg,
                                contentColor = PastelTokens.RoyalPurple
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("teacher_manage_classes_btn"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Class, contentDescription = null, modifier = Modifier.size(16.dp), tint = PastelTokens.RoyalPurple)
                            Spacer(Modifier.width(6.dp))
                            Text("Manage Classes", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                        }

                        Button(
                            onClick = { showCreateStudentDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("teacher_create_student_btn"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Create Account", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    Button(
                        onClick = { showXpStudentPicker = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD97706),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("teacher_header_add_xp_btn"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("Add XP Points to Any Student", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search by name, email, or class...", fontSize = 13.sp, color = PastelTokens.MutedLavenderText) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear", tint = PastelTokens.MidVioletText)
                                }
                            }
                        },
                        textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White.copy(alpha = 0.92f),
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true
                    )

                    // Dynamic Filter Pills (using dynamic academicClasses)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        val filters = listOf("All") + academicClasses + listOf("Needs Help (<80%)", "Top Fluency (≥85%)")
                        items(filters) { f ->
                            val isSel = selectedBatchFilter == f
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedBatchFilter = f },
                                label = {
                                    Text(
                                        f,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PastelTokens.RoyalPurple,
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White.copy(alpha = 0.92f),
                                    labelColor = PastelTokens.DeepIndigoText
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSel,
                                    borderColor = PastelTokens.CardBorderStrong,
                                    selectedBorderColor = PastelTokens.RoyalPurple
                                )
                            )
                        }
                    }
                }
            }
        }

        actionToast?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PastelTokens.TintGreenBg,
                    border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, color = Color(0xFF065F46), fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                }
            }
        }

        if (filteredStudents.isEmpty()) {
            item {
                PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No students match the criteria", fontSize = 14.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        items(filteredStudents) { student ->
            TeacherStudentCard(
                student = student,
                onManageClick = { selectedStudentForDetail = student },
                onAddXpClick = { studentForXpAward = student },
                onForceLogoutClick = { studentPendingForceLogout = student },
                onAssignDrill = {
                    val teacher = viewModel.currentUser.value.name.ifBlank { "Faculty" }
                    viewModel.createAssignment(
                        title = "Target Pronunciation Drill - ${student.name}",
                        instructions = "Complete 15-minute voice challenge and pronunciation assessment assigned by $teacher.",
                        targetClass = student.batch.ifBlank { student.studentClass.ifBlank { "All Classes" } },
                        dueDate = "In 3 Days",
                        topicType = "Speaking Drill"
                    )
                    actionToast = "Assigned 15-minute voice challenge to ${student.name}!"
                    viewModel.speakAudio("Target pronunciation drill assigned to ${student.name}")
                }
            )
        }
    }
        }
    }

    // Floating always-visible feedback banner (visible even when scrolled down the roster)
    actionToast?.let { msg ->
        val isError = msg.startsWith("Unable") || msg.startsWith("Could not") || msg.startsWith("Only teachers")
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isError) Color(0xFFFFE4EC) else PastelTokens.TintGreenBg,
            border = BorderStroke(
                1.2.dp,
                if (isError) Color(0xFFFB7185) else PastelTokens.MintGreenDeep.copy(alpha = 0.6f)
            ),
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clickable { actionToast = null }
                .testTag("teacher_students_toast_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = if (isError) Color(0xFFBE123C) else Color(0xFF047857),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = msg,
                    color = if (isError) Color(0xFF9F1239) else Color(0xFF065F46),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
    }

    // Dialog 1: Manage Academic Classes (Add Class & Delete Class)
    if (showManageClassesDialog) {
        ManageClassesDialog(
            classes = academicClasses,
            students = students,
            onAddClass = { newClass ->
                val success = viewModel.addClass(newClass)
                if (success) {
                    actionToast = "Added new class: $newClass"
                } else {
                    actionToast = "Class '$newClass' already exists or is empty."
                }
            },
            onDeleteClass = { classToDelete ->
                val success = viewModel.deleteClass(classToDelete)
                if (success) {
                    actionToast = "Deleted class '$classToDelete'"
                    if (selectedBatchFilter == classToDelete) {
                        selectedBatchFilter = "All"
                    }
                }
            },
            onDismiss = { showManageClassesDialog = false }
        )
    }

    // Dialog 2: Create Student Account with Drop-down Class Option
    if (showCreateStudentDialog) {
        TeacherCreateStudentAccountDialog(
            classes = academicClasses,
            onDismiss = { showCreateStudentDialog = false },
            onCreate = { name, email, selectedClass, level, pin, notes ->
                viewModel.addStudent(
                    name = name,
                    email = email,
                    batch = selectedClass,
                    level = level,
                    notes = notes
                )
                actionToast = "Created student account for $name in $selectedClass!"
                showCreateStudentDialog = false
            }
        )
    }

    // Confirmation Dialog: Force Logout Student
    studentPendingForceLogout?.let { target ->
        AlertDialog(
            onDismissRequest = { studentPendingForceLogout = null },
            containerColor = Color.White,
            title = {
                Text(
                    "Log Out Student?",
                    fontWeight = FontWeight.ExtraBold,
                    color = PastelTokens.DeepIndigoText
                )
            },
            text = {
                Text(
                    "This will sign ${target.name} out of their account. They will need to enter their email and security PIN to log back in.",
                    fontSize = 13.sp,
                    color = PastelTokens.MidVioletText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ok = viewModel.forceLogoutStudent(target.id, target.name)
                        studentPendingForceLogout = null
                        actionToast = if (ok) {
                            "Signed out ${target.name}. They will be asked to log in again."
                        } else {
                            "Unable to sign out ${target.name}."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE11D48),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_teacher_force_logout_btn")
                ) {
                    Text("Log Out Student", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { studentPendingForceLogout = null }) {
                    Text("Cancel", color = PastelTokens.MidVioletText, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Comprehensive Student Detail & Management Dialog
    selectedStudentForDetail?.let { student ->
        val latestStudent = students.firstOrNull { it.id == student.id } ?: student
        StudentDetailDialog(
            student = latestStudent,
            classes = academicClasses,
            onDismiss = { selectedStudentForDetail = null },
            onAwardXpClick = { studentForXpAward = latestStudent },
            onSendKudosClick = { studentForKudos = latestStudent },
            onSave = { updated ->
                val classChanged = !latestStudent.batch.trim().equals(updated.batch.trim(), ignoreCase = true)
                val saved = viewModel.updateStudent(updated)
                selectedStudentForDetail = null
                if (saved) {
                    actionToast = if (classChanged) {
                        "Changed ${updated.name}'s class to ${updated.batch} and reset student panel progress!"
                    } else {
                        "Updated profile & level for ${updated.name}!"
                    }
                }
            }
        )
    }

    if (showXpStudentPicker) {
        SelectStudentToAddXpDialog(
            students = students,
            onDismiss = { showXpStudentPicker = false },
            onStudentSelected = { picked ->
                showXpStudentPicker = false
                studentForXpAward = picked
            }
        )
    }

    // Award XP Points Dialog
    studentForXpAward?.let { student ->
        val latestStudent = students.firstOrNull { it.id == student.id } ?: student
        AwardStudentXpDialog(
            student = latestStudent,
            onDismiss = { studentForXpAward = null },
            onConfirmAward = { deltaXp, reason ->
                val updated = viewModel.awardStudentXpPoints(
                    studentId = latestStudent.id,
                    deltaXp = deltaXp,
                    reason = reason,
                    studentEmail = latestStudent.email
                )
                studentForXpAward = null
                if (updated != null) {
                    actionToast = "Added +${formatAvatarPointsFull(deltaXp)} XP to ${updated.name}! New total: ${formatAvatarPointsFull(updated.xpPoints)} XP"
                    viewModel.speakAudio("Added $deltaXp XP points to ${updated.name}")
                } else {
                    actionToast = "Unable to add XP to ${latestStudent.name}. Please refresh and try again."
                }
            }
        )
    }

    studentForKudos?.let { student ->
        val latestStudent = students.firstOrNull { it.id == student.id } ?: student
        com.example.ui.screens.student.SendKudosDialog(
            student = latestStudent,
            isSending = isSendingKudos,
            onDismiss = { if (!isSendingKudos) studentForKudos = null },
            onSend = { emoji, sticker, message ->
                isSendingKudos = true
                viewModel.sendTeacherKudos(
                    studentId = latestStudent.id,
                    studentName = latestStudent.name,
                    studentEmail = latestStudent.email,
                    emoji = emoji,
                    sticker = sticker,
                    message = message
                ) { ok ->
                    isSendingKudos = false
                    studentForKudos = null
                    actionToast = if (ok) {
                        "Sent $emoji $sticker shoutout to ${latestStudent.name}!"
                    } else {
                        "Saved shoutout locally for ${latestStudent.name}; will appear after sync."
                    }
                }
            }
        )
    }
}

// -------------------------------------------------------------
// MANAGE CLASSES DIALOG (ADD & DELETE CLASS)
// -------------------------------------------------------------
@Composable
fun ManageClassesDialog(
    classes: List<String>,
    students: List<StudentManagementInfo>,
    onAddClass: (String) -> Unit,
    onDeleteClass: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newClassName by remember { mutableStateOf("") }
    var classToDeleteConfirmation by remember { mutableStateOf<String?>(null) }
    var addError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Class, contentDescription = null, tint = PastelTokens.RoyalPurple)
                Text("Manage Academic Classes", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = PastelTokens.DeepIndigoText)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Add new classes or remove existing cohorts. Changes will instantly reflect across student registration, assignment targets, and class filters.",
                    fontSize = 12.sp,
                    color = PastelTokens.MidVioletText,
                    lineHeight = 16.sp
                )

                // Add Class Input Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PastelTokens.BgSoftLavender,
                    border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.AddCircle, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(16.dp))
                            Text("Add New Class", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PastelTokens.DeepIndigoText)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newClassName,
                                onValueChange = {
                                    newClassName = it
                                    addError = null
                                },
                                placeholder = { Text("e.g. Class 5 or Spoken Batch A", fontSize = 12.sp, color = PastelTokens.MutedLavenderText) },
                                textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedBorderColor = PastelTokens.RoyalPurple,
                                    unfocusedBorderColor = PastelTokens.CardBorderStrong,
                                    focusedTextColor = PastelTokens.DeepIndigoText,
                                    unfocusedTextColor = PastelTokens.DeepIndigoText,
                                    cursorColor = PastelTokens.RoyalPurple
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_class_input"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )

                            Button(
                                onClick = {
                                    val trimmed = newClassName.trim()
                                    if (trimmed.isBlank()) {
                                        addError = "Please enter a class name"
                                    } else if (classes.any { it.equals(trimmed, ignoreCase = true) }) {
                                        addError = "Class '$trimmed' already exists"
                                    } else {
                                        onAddClass(trimmed)
                                        newClassName = ""
                                        addError = null
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("submit_add_class_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White)
                            ) {
                                Text("Add", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }

                        if (addError != null) {
                            Text(addError!!, color = Color(0xFFBE123C), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Existing Classes List
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Existing Classes (${classes.size}):", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PastelTokens.DeepIndigoText)

                    if (classes.isEmpty()) {
                        Text("No classes created yet. Add your first class above.", fontSize = 12.sp, color = PastelTokens.MidVioletText)
                    } else {
                        classes.forEach { cls ->
                            val count = students.count { it.batch.equals(cls, ignoreCase = true) }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, PastelTokens.CardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.School, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(18.dp))
                                        Text(cls, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PastelTokens.DeepIndigoText)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = PastelTokens.TintLavenderBg
                                        ) {
                                            Text(
                                                "$count students",
                                                fontSize = 11.sp,
                                                color = PastelTokens.RoyalPurple,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFFFE4EC)
                                    ) {
                                        IconButton(
                                            onClick = { classToDeleteConfirmation = cls },
                                            modifier = Modifier.testTag("delete_class_${cls.lowercase().replace(" ", "_")}")
                                        ) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Delete Class $cls",
                                                tint = Color(0xFFBE123C),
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
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )

    // Delete Confirmation Sub-Dialog
    classToDeleteConfirmation?.let { cls ->
        val count = students.count { it.batch.equals(cls, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { classToDeleteConfirmation = null },
            containerColor = Color.White,
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFBE123C)) },
            title = { Text("Delete $cls?", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
            text = {
                Text(
                    if (count > 0)
                        "Are you sure you want to delete '$cls'? There are currently $count students enrolled in this class. They will remain in the system, but this class option will be deleted."
                    else
                        "Are you sure you want to delete '$cls'?",
                    fontSize = 13.sp,
                    color = PastelTokens.MidVioletText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteClass(cls)
                        classToDeleteConfirmation = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48), contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_class_btn")
                ) {
                    Text("Delete Class", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { classToDeleteConfirmation = null }) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

// -------------------------------------------------------------
// TEACHER CREATE STUDENT ACCOUNT DIALOG (WITH CLASS DROPDOWN)
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherCreateStudentAccountDialog(
    classes: List<String>,
    onDismiss: () -> Unit,
    onCreate: (name: String, email: String, selectedClass: String, level: LearningLevel, pin: String, notes: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedClass by remember(classes) {
        mutableStateOf(classes.firstOrNull() ?: AcademicClasses.DEFAULT_CLASS)
    }
    var classDropdownExpanded by remember { mutableStateOf(false) }
    var selectedLevel by remember { mutableStateOf(LearningLevel.BEGINNER) }
    var securityPin by remember { mutableStateOf("1234") }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val inputColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.White,
        unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
        focusedBorderColor = PastelTokens.RoyalPurple,
        unfocusedBorderColor = PastelTokens.CardBorderStrong,
        focusedTextColor = PastelTokens.DeepIndigoText,
        unfocusedTextColor = PastelTokens.DeepIndigoText,
        focusedLabelColor = PastelTokens.RoyalPurple,
        unfocusedLabelColor = PastelTokens.MidVioletText,
        cursorColor = PastelTokens.RoyalPurple
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = PastelTokens.RoyalPurple)
                Text("Create Student Account", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = PastelTokens.DeepIndigoText)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Enroll a student into your cohort. Select their academic class from the dropdown menu and set initial CEFR proficiency.",
                    fontSize = 12.sp,
                    color = PastelTokens.MidVioletText,
                    lineHeight = 16.sp
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text("Full Name", color = PastelTokens.MidVioletText) },
                    placeholder = { Text("e.g. Maya Sharma", color = PastelTokens.MutedLavenderText) },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth().testTag("teacher_new_student_name"),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                    },
                    label = { Text("Email Address", color = PastelTokens.MidVioletText) },
                    placeholder = { Text("e.g. maya.s@linguaquest.edu", color = PastelTokens.MutedLavenderText) },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth().testTag("teacher_new_student_email"),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                // Dropdown Option to Select Class
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Select Academic Class", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)

                    ExposedDropdownMenuBox(
                        expanded = classDropdownExpanded,
                        onExpandedChange = { classDropdownExpanded = !classDropdownExpanded },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_class_dropdown_box")
                    ) {
                        OutlinedTextField(
                            value = selectedClass,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Assigned Class", color = PastelTokens.MidVioletText) },
                            leadingIcon = { Icon(Icons.Rounded.School, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = classDropdownExpanded) },
                            textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                                .testTag("teacher_class_dropdown_field"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                                focusedBorderColor = PastelTokens.RoyalPurple,
                                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                                focusedTextColor = PastelTokens.DeepIndigoText,
                                unfocusedTextColor = PastelTokens.DeepIndigoText
                            )
                        )

                        ExposedDropdownMenu(
                            expanded = classDropdownExpanded,
                            onDismissRequest = { classDropdownExpanded = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            classes.forEach { cls ->
                                val isSelected = selectedClass == cls
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            cls,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) PastelTokens.RoyalPurple else PastelTokens.DeepIndigoText
                                        )
                                    },
                                    leadingIcon = {
                                        if (isSelected) {
                                            Icon(Icons.Filled.Check, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(16.dp))
                                        }
                                    },
                                    onClick = {
                                        selectedClass = cls
                                        classDropdownExpanded = false
                                    },
                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                )
                            }
                        }
                    }
                }

                // Learning Level Selection
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Starting Learning Level", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LearningLevel.values()) { lvl ->
                            val isSel = selectedLevel == lvl
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedLevel = lvl },
                                label = {
                                    Text(
                                        "${lvl.cefr} ${lvl.displayName}",
                                        fontSize = 11.sp,
                                        color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PastelTokens.RoyalPurple,
                                    containerColor = PastelTokens.BgSoftLavender
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSel,
                                    borderColor = PastelTokens.CardBorderStrong,
                                    selectedBorderColor = PastelTokens.RoyalPurple
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = securityPin,
                    onValueChange = {
                        securityPin = it
                        errorMessage = null
                    },
                    label = { Text("Security PIN (4-6 digits)", color = PastelTokens.MidVioletText) },
                    placeholder = { Text("Default 1234", color = PastelTokens.MutedLavenderText) },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth().testTag("teacher_new_student_pin"),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Teacher Notes (Optional)", color = PastelTokens.MidVioletText) },
                    placeholder = { Text("e.g. Focus on pronunciation...", color = PastelTokens.MutedLavenderText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    minLines = 2
                )

                if (errorMessage != null) {
                    Text(errorMessage!!, color = Color(0xFFBE123C), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank() || email.isBlank()) {
                        errorMessage = "Student name and email are required."
                    } else if (securityPin.trim().length < 4) {
                        errorMessage = "Security PIN must be at least 4 digits."
                    } else {
                        onCreate(name.trim(), email.trim(), selectedClass, selectedLevel, securityPin.trim(), notes.trim())
                    }
                },
                modifier = Modifier.testTag("submit_create_student_account_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Create Account", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun TeacherStudentCard(
    student: StudentManagementInfo,
    onManageClick: () -> Unit,
    onAssignDrill: () -> Unit,
    onAddXpClick: () -> Unit = {},
    onForceLogoutClick: () -> Unit = {}
) {
    PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = PastelTokens.TintLavenderBg,
                    border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(student.avatarEmoji, fontSize = 26.sp)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(student.name, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = PastelTokens.DeepIndigoText)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PastelTokens.RoyalPurple
                        ) {
                            Text(student.level.cefr, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                    Text("${student.email} • Class: ${student.studentClass}", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (student.isActive) PastelTokens.TintGreenBg else Color(0xFFFFE4EC),
                    border = BorderStroke(1.dp, if (student.isActive) PastelTokens.MintGreenDeep.copy(alpha = 0.45f) else Color(0xFFFB7185).copy(alpha = 0.6f))
                ) {
                    Text(
                        if (student.isActive) "Active" else "Paused",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (student.isActive) Color(0xFF065F46) else Color(0xFFBE123C),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Speaking Proficiency Progress
            val scoreColor = if (student.speakingScore >= 80) PastelTokens.MintGreenDeep else PastelTokens.SunnyOrange
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Speaking Score", fontSize = 12.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.Medium)
                Text("${student.speakingScore}%", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = scoreColor)
            }
            LinearProgressIndicator(
                progress = { student.speakingScore / 100f },
                color = scoreColor,
                trackColor = PastelTokens.TintLavenderBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            // Diagnostic Badges (Soft pastel tinted tiles)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PastelTokens.TintCyanBg,
                    border = BorderStroke(1.dp, PastelTokens.SkyBlue.copy(alpha = 0.28f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Pronunciation", fontSize = 9.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.Medium)
                        Text("${student.pronunciationScore}%", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0369A1))
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PastelTokens.TintBlueBg,
                    border = BorderStroke(1.dp, PastelTokens.SkyBlueDeep.copy(alpha = 0.25f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Fluency", fontSize = 9.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.Medium)
                        Text("${student.fluencyScore}%", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = PastelTokens.SkyBlueDeep)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PastelTokens.TintPeachBg,
                    border = BorderStroke(1.dp, PastelTokens.SunnyOrange.copy(alpha = 0.30f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Streak", fontSize = 9.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.Medium)
                        Text("🔥 ${student.streakDays}d", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFC2410C))
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF3C7),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("XP Points", fontSize = 9.sp, color = Color(0xFF92400E), fontWeight = FontWeight.Medium)
                        Text(
                            "⭐ ${if (student.xpPoints >= 10_000) formatAvatarPointsShort(student.xpPoints) else formatAvatarPointsFull(student.xpPoints)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFB45309),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Action Buttons (2 balanced rows for clean touch targets & readability)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onAddXpClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD97706),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("teacher_add_xp_btn_${student.id}")
                    ) {
                        Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(Modifier.width(5.dp))
                        Text("Add XP", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onAssignDrill,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, PastelTokens.SoftViolet),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PastelTokens.TintLavenderBg,
                            contentColor = PastelTokens.RoyalPurple
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(15.dp), tint = PastelTokens.RoyalPurple)
                        Spacer(Modifier.width(4.dp))
                        Text("Assign Drill", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple, maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onManageClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                        Spacer(Modifier.width(5.dp))
                        Text("Diagnostics & Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                    }
                    IconButton(
                        onClick = onForceLogoutClick,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFEF3C7))
                            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .testTag("teacher_logout_student_${student.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Log out ${student.name}",
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TEACHER GAME & CHALLENGE CREATOR
// -------------------------------------------------------------
enum class GameCategoryFilter(val title: String, val emoji: String) {
    WORD_MATCH("Vocabulary Challenge", "🧩"),
    MISSING_LETTERS("Missing Letters", "🔤"),
    SENTENCE_BUILDER("Sentence Builder", "🏗️"),
    LISTEN_CHOOSE("Listen & Choose", "🎧"),
    PRONUNCIATION_BATTLE("Pronunciation Battle", "⚔️"),
    FAST_VOCABULARY("Fast Vocabulary", "⏱️"),
    PICTURE_VOCAB("Picture Vocabulary", "🖼️"),
    GRAMMAR_CHALLENGE("Grammar Challenge", "⚡"),
    ENGLISH_ADVENTURE("English Adventure", "🗺️")
}

// Active editing state for game challenges
data class ActiveEditingChallenge(
    val category: GameCategoryFilter,
    val id: String,
    val field1: String,
    val field2: String,
    val field3: String = "",
    val field4: String = "",
    val field5: String = "",
    val field6: String = "",
    val field7: String = "",
    val onSaveWithExtras: ((f1: String, f2: String, f3: String, f4: String, f5: String, f6: String, f7: String) -> Unit)? = null,
    val onSave: (f1: String, f2: String, f3: String, f4: String, f5: String) -> Unit = { _, _, _, _, _ -> }
)

@Composable
fun TeacherGameCreator(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    var selectedCategory by remember { mutableStateOf(GameCategoryFilter.WORD_MATCH) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showCreatePackDialog by remember { mutableStateOf(false) }
    var editingSentencePack by remember { mutableStateOf<SentenceBuilderPack?>(null) }
    var packPendingDelete by remember { mutableStateOf<SentenceBuilderPack?>(null) }
    var selectedSentencePackId by remember { mutableStateOf<String?>(null) }
    var showCreateGrammarPackDialog by remember { mutableStateOf(false) }
    var editingGrammarPack by remember { mutableStateOf<GrammarChallengePack?>(null) }
    var grammarPackPendingDelete by remember { mutableStateOf<GrammarChallengePack?>(null) }
    var selectedGrammarPackId by remember { mutableStateOf<String?>(null) }
    var showCreateGrammarQuestionDialog by remember { mutableStateOf(false) }
    var editingGrammarQuestion by remember { mutableStateOf<GrammarChallengeQuestion?>(null) }
    var showCreateFastVocabPackDialog by remember { mutableStateOf(false) }
    var editingFastVocabPack by remember { mutableStateOf<FastVocabularyPack?>(null) }
    var fastVocabPackPendingDelete by remember { mutableStateOf<FastVocabularyPack?>(null) }
    var selectedFastVocabPackId by remember { mutableStateOf<String?>(null) }
    var showCreateFastVocabQuestionDialog by remember { mutableStateOf(false) }
    var editingFastVocabQuestion by remember { mutableStateOf<FastVocabularyChallenge?>(null) }
    var selectedVocabActivityFilter by remember { mutableStateOf<VocabularyActivityType?>(null) }
    var editingVocabModeConfig by remember { mutableStateOf<VocabularyModeConfig?>(null) }
    var showCreateVocabChallengeDialog by remember { mutableStateOf(false) }
    var editingVocabChallenge by remember { mutableStateOf<WordMatchChallenge?>(null) }
    var showBulkImportMissingLettersDialog by remember { mutableStateOf(false) }
    var showBulkImportSentenceBuilderDialog by remember { mutableStateOf(false) }
    var bulkImportCategory by remember { mutableStateOf<GameCategoryFilter?>(null) }
    var showManageCategoriesDialog by remember { mutableStateOf(false) }
    var activeEditingChallenge by remember { mutableStateOf<ActiveEditingChallenge?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    val cloudNotice by viewModel.cloudSyncNotice.collectAsState()
    LaunchedEffect(Unit) {
        viewModel.refreshGameChallengesFromCloud()
    }
    LaunchedEffect(cloudNotice) {
        cloudNotice?.let {
            statusMsg = it
            viewModel.clearCloudSyncNotice()
        }
    }
    var isSearchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val currentUser by viewModel.currentUser.collectAsState()

    val wordMatches by viewModel.wordMatchChallenges.collectAsState()
    val vocabularyModeConfigs by viewModel.vocabularyModeConfigs.collectAsState()
    val missingLetters by viewModel.missingLettersChallenges.collectAsState()
    val missingLettersCategories by viewModel.missingLettersCategories.collectAsState()
    var selectedMissingLettersCategory by remember { mutableStateOf("All") }
    val sentenceBuilderPacks by viewModel.sentenceBuilderPacks.collectAsState()
    val sentenceBuilders by viewModel.sentenceBuilderChallenges.collectAsState()
    val listenChooses by viewModel.listenChooseChallenges.collectAsState()
    val pronunciationBattles by viewModel.pronunciationBattleChallenges.collectAsState()
    val fastVocabPacks by viewModel.fastVocabularyPacks.collectAsState()
    val fastVocabs by viewModel.fastVocabularyChallenges.collectAsState()
    val pictureVocabs by viewModel.pictureVocabChallenges.collectAsState()
    val grammarChallengePacks by viewModel.grammarChallengePacks.collectAsState()
    val grammarChallenges by viewModel.grammarChallenges.collectAsState()

    val activeSentencePack = remember(sentenceBuilderPacks, selectedSentencePackId) {
        sentenceBuilderPacks.firstOrNull { it.id == selectedSentencePackId }
    }
    val activeGrammarPack = remember(grammarChallengePacks, selectedGrammarPackId) {
        grammarChallengePacks.firstOrNull { it.id == selectedGrammarPackId }
    }
    val activeFastVocabPack = remember(fastVocabPacks, selectedFastVocabPackId) {
        fastVocabPacks.firstOrNull { it.id == selectedFastVocabPackId }
    }

    if (selectedCategory == GameCategoryFilter.SENTENCE_BUILDER && activeSentencePack != null) {
        BackHandler {
            selectedSentencePackId = null
        }
    }
    if (selectedCategory == GameCategoryFilter.GRAMMAR_CHALLENGE && activeGrammarPack != null) {
        BackHandler {
            selectedGrammarPackId = null
        }
    }
    if (selectedCategory == GameCategoryFilter.FAST_VOCABULARY && activeFastVocabPack != null) {
        BackHandler {
            selectedFastVocabPackId = null
        }
    }

    val filteredWordMatches = remember(wordMatches, searchQuery, selectedVocabActivityFilter) {
        val q = searchQuery.trim()
        wordMatches.filter { item ->
            val type = VocabularyActivityType.fromName(item.activityType)
            val matchesMode = selectedVocabActivityFilter == null || type == selectedVocabActivityFilter
            val matchesQuery = q.isBlank() ||
                item.word.contains(q, ignoreCase = true) ||
                item.definition.contains(q, ignoreCase = true) ||
                item.synonym.contains(q, ignoreCase = true) ||
                item.antonym.contains(q, ignoreCase = true) ||
                item.scrambleHint.contains(q, ignoreCase = true) ||
                item.category.contains(q, ignoreCase = true) ||
                type.title.contains(q, ignoreCase = true)
            matchesMode && matchesQuery
        }
    }
    val filteredMissingLetters = remember(missingLetters, searchQuery, selectedMissingLettersCategory) {
        missingLetters.filter { item ->
            val matchesCat = selectedMissingLettersCategory == "All" || item.category.equals(selectedMissingLettersCategory, ignoreCase = true)
            val matchesQuery = searchQuery.isBlank() || (
                item.fullWord.contains(searchQuery.trim(), ignoreCase = true) ||
                item.hint.contains(searchQuery.trim(), ignoreCase = true) ||
                item.category.contains(searchQuery.trim(), ignoreCase = true)
            )
            matchesCat && matchesQuery
        }
    }
    val filteredSentencePacks = remember(sentenceBuilderPacks, searchQuery) {
        if (searchQuery.isBlank()) sentenceBuilderPacks
        else sentenceBuilderPacks.filter {
            it.title.contains(searchQuery.trim(), ignoreCase = true) ||
            it.description.contains(searchQuery.trim(), ignoreCase = true) ||
            it.difficulty.contains(searchQuery.trim(), ignoreCase = true)
        }
    }
    val filteredSentenceBuilders = remember(sentenceBuilders, activeSentencePack, searchQuery) {
        val scoped = if (activeSentencePack != null) {
            sentenceBuilders.filter { it.packId == activeSentencePack.id }
        } else {
            sentenceBuilders
        }
        if (searchQuery.isBlank()) scoped
        else scoped.filter { it.targetSentence.contains(searchQuery.trim(), ignoreCase = true) || it.hint.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val filteredListenChooses = remember(listenChooses, searchQuery) {
        if (searchQuery.isBlank()) listenChooses
        else listenChooses.filter { it.question.contains(searchQuery.trim(), ignoreCase = true) || it.audioScript.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val filteredPronunciationBattles = remember(pronunciationBattles, searchQuery) {
        if (searchQuery.isBlank()) pronunciationBattles
        else pronunciationBattles.filter { it.challengeSentence.contains(searchQuery.trim(), ignoreCase = true) || it.targetPhonemeFocus.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val filteredFastVocabPacks = remember(fastVocabPacks, searchQuery) {
        if (searchQuery.isBlank()) fastVocabPacks
        else fastVocabPacks.filter {
            it.title.contains(searchQuery.trim(), ignoreCase = true) ||
            it.description.contains(searchQuery.trim(), ignoreCase = true) ||
            it.themeStyle.contains(searchQuery.trim(), ignoreCase = true)
        }
    }
    val filteredFastVocabs = remember(fastVocabs, activeFastVocabPack, searchQuery) {
        val scoped = if (activeFastVocabPack != null) {
            fastVocabs.filter { it.packId == activeFastVocabPack.id }
        } else {
            fastVocabs
        }
        if (searchQuery.isBlank()) scoped
        else scoped.filter { it.word.contains(searchQuery.trim(), ignoreCase = true) || it.prompt.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val filteredPictureVocabs = remember(pictureVocabs, searchQuery) {
        if (searchQuery.isBlank()) pictureVocabs
        else pictureVocabs.filter {
            it.word.contains(searchQuery.trim(), ignoreCase = true) ||
            it.clue.contains(searchQuery.trim(), ignoreCase = true) ||
            it.phonetic.contains(searchQuery.trim(), ignoreCase = true)
        }
    }
    val filteredGrammarPacks = remember(grammarChallengePacks, searchQuery) {
        if (searchQuery.isBlank()) grammarChallengePacks
        else grammarChallengePacks.filter {
            it.title.contains(searchQuery.trim(), ignoreCase = true) ||
            it.description.contains(searchQuery.trim(), ignoreCase = true) ||
            it.themeStyle.contains(searchQuery.trim(), ignoreCase = true)
        }
    }
    val filteredGrammarChallenges = remember(grammarChallenges, activeGrammarPack, searchQuery) {
        val scoped = if (activeGrammarPack != null) {
            grammarChallenges.filter { it.packId == activeGrammarPack.id }
        } else {
            grammarChallenges
        }
        if (searchQuery.isBlank()) scoped
        else scoped.filter {
            it.question.contains(searchQuery.trim(), ignoreCase = true) ||
            it.explanation.contains(searchQuery.trim(), ignoreCase = true) ||
            it.category.contains(searchQuery.trim(), ignoreCase = true)
        }
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .testTag("teacher_game_creator_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
        ) {
        // 1. Hero Banner: Game & Challenge Creator (glossy purple-to-pink matching Student/Admin hero)
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF7C3AED),
                                    Color(0xFF9333EA),
                                    Color(0xFFEC4899).copy(alpha = 0.90f)
                                )
                            )
                        )
                ) {
                    // Fluid white wave accent at bottom
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .align(Alignment.BottomCenter)
                    ) {
                        KpiCardFluidWave(color = Color.White.copy(alpha = 0.22f))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.24f))
                                    .border(1.2.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("🎮", fontSize = 24.sp)
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "Game & Challenge Creator",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.5.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "Publish & edit interactive learning",
                                    fontSize = 11.5.sp,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Button(
                            onClick = {
                                when {
                                    selectedCategory == GameCategoryFilter.WORD_MATCH -> showCreateVocabChallengeDialog = true
                                    selectedCategory == GameCategoryFilter.SENTENCE_BUILDER && activeSentencePack == null -> showCreatePackDialog = true
                                    selectedCategory == GameCategoryFilter.GRAMMAR_CHALLENGE && activeGrammarPack == null -> showCreateGrammarPackDialog = true
                                    selectedCategory == GameCategoryFilter.GRAMMAR_CHALLENGE && activeGrammarPack != null -> showCreateGrammarQuestionDialog = true
                                    selectedCategory == GameCategoryFilter.FAST_VOCABULARY && activeFastVocabPack == null -> showCreateFastVocabPackDialog = true
                                    selectedCategory == GameCategoryFilter.FAST_VOCABULARY && activeFastVocabPack != null -> showCreateFastVocabQuestionDialog = true
                                    else -> showCreateDialog = true
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = PastelTokens.RoyalPurple
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "New",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PastelTokens.RoyalPurple,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 2. Horizontal Category Tabs Carousel
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(GameCategoryFilter.values()) { cat ->
                    val isSel = selectedCategory == cat
                    val tabShape = RoundedCornerShape(18.dp)

                    Surface(
                        shape = tabShape,
                        color = if (isSel) PastelTokens.RoyalPurple else Color.White.copy(alpha = 0.94f),
                        border = BorderStroke(1.2.dp, if (isSel) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong),
                        shadowElevation = if (isSel) 6.dp else 2.dp,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable {
                                selectedCategory = cat
                                if (cat != GameCategoryFilter.SENTENCE_BUILDER) {
                                    selectedSentencePackId = null
                                }
                                if (cat != GameCategoryFilter.GRAMMAR_CHALLENGE) {
                                    selectedGrammarPackId = null
                                }
                                if (cat != GameCategoryFilter.FAST_VOCABULARY) {
                                    selectedFastVocabPackId = null
                                }
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            when (cat) {
                                GameCategoryFilter.WORD_MATCH -> Text("🧩", fontSize = 16.sp)
                                GameCategoryFilter.MISSING_LETTERS -> {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isSel) Color.White.copy(alpha = 0.25f) else PastelTokens.TintBlueBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "abc",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSel) Color.White else PastelTokens.SkyBlueDeep
                                        )
                                    }
                                }
                                GameCategoryFilter.SENTENCE_BUILDER -> Text("🏗️", fontSize = 16.sp)
                                GameCategoryFilter.LISTEN_CHOOSE -> Text("🎧", fontSize = 16.sp)
                                GameCategoryFilter.PRONUNCIATION_BATTLE -> Text("🎙️", fontSize = 16.sp)
                                GameCategoryFilter.FAST_VOCABULARY -> Text("⚡", fontSize = 16.sp)
                                GameCategoryFilter.PICTURE_VOCAB -> Text("🖼️", fontSize = 16.sp)
                                GameCategoryFilter.GRAMMAR_CHALLENGE -> Text("📚", fontSize = 16.sp)
                                GameCategoryFilter.ENGLISH_ADVENTURE -> Text("🗺️", fontSize = 16.sp)
                            }
                            Text(
                                cat.title,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 3. Action Banner: "+ Add New Challenge"
        item {
            val isSentencePackList = selectedCategory == GameCategoryFilter.SENTENCE_BUILDER && activeSentencePack == null
            val isInsideSentencePack = selectedCategory == GameCategoryFilter.SENTENCE_BUILDER && activeSentencePack != null
            val isGrammarPackList = selectedCategory == GameCategoryFilter.GRAMMAR_CHALLENGE && activeGrammarPack == null
            val isInsideGrammarPack = selectedCategory == GameCategoryFilter.GRAMMAR_CHALLENGE && activeGrammarPack != null
            val isFastVocabPackList = selectedCategory == GameCategoryFilter.FAST_VOCABULARY && activeFastVocabPack == null
            val isInsideFastVocabPack = selectedCategory == GameCategoryFilter.FAST_VOCABULARY && activeFastVocabPack != null
            val bannerAction = {
                when {
                    selectedCategory == GameCategoryFilter.WORD_MATCH -> showCreateVocabChallengeDialog = true
                    isSentencePackList -> showCreatePackDialog = true
                    isGrammarPackList -> showCreateGrammarPackDialog = true
                    isInsideGrammarPack -> showCreateGrammarQuestionDialog = true
                    isFastVocabPackList -> showCreateFastVocabPackDialog = true
                    isInsideFastVocabPack -> showCreateFastVocabQuestionDialog = true
                    else -> showCreateDialog = true
                }
            }
            val bannerTitle = when {
                selectedCategory == GameCategoryFilter.WORD_MATCH -> "+ Add Vocabulary Challenge Item"
                isSentencePackList -> "+ Add New Challenge"
                isInsideSentencePack -> "+ Add Sentences to ${activeSentencePack!!.title}"
                isGrammarPackList -> "+ Add New Grammar Challenge"
                isInsideGrammarPack -> "+ Add Questions to ${activeGrammarPack!!.title}"
                isFastVocabPackList -> "+ Add New Fast Vocabulary Challenge"
                isInsideFastVocabPack -> "+ Add Questions to ${activeFastVocabPack!!.title}"
                else -> "+ Add New ${selectedCategory.title}"
            }
            val bannerSubtitle = when {
                selectedCategory == GameCategoryFilter.WORD_MATCH -> "Add Picture Match, Meanings, Synonyms, Opposites, Antonyms or Scramble words"
                isSentencePackList -> "Create a challenge level & add many sentences inside"
                isInsideSentencePack -> "Add one or multiple sentences into this challenge"
                isGrammarPackList -> "Create a grammar topic challenge & add many questions inside"
                isInsideGrammarPack -> "Add one or multiple grammar questions inside this challenge"
                isFastVocabPackList -> "Create a blitz challenge card & add many vocabulary questions inside"
                isInsideFastVocabPack -> "Add one or multiple timed vocabulary questions into this challenge"
                else -> "Create a question or drill to publish"
            }

            PastelGlassCard(
                shape = RoundedCornerShape(20.dp),
                backgroundBrush = PastelTokens.PrimaryPurpleGrad,
                borderColor = Color.White.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { bannerAction() }
                    .testTag(
                        when {
                            isSentencePackList -> "add_sentence_pack_banner"
                            isGrammarPackList -> "add_grammar_pack_banner"
                            isInsideGrammarPack -> "add_grammar_question_banner"
                            isFastVocabPackList -> "add_fast_vocab_pack_banner"
                            isInsideFastVocabPack -> "add_fast_vocab_question_banner"
                            else -> "add_game_item_banner"
                        }
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.24f))
                                .border(1.2.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                bannerTitle,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                bannerSubtitle,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                "Add New",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PastelTokens.RoyalPurple,
                                maxLines = 1
                            )
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        if (selectedCategory == GameCategoryFilter.WORD_MATCH) {
            item {
                BulkExcelImportBannerCard(
                    title = "Bulk Vocabulary Excel Import",
                    subtitle = "Upload .xlsx / .csv for Picture, Meaning, Synonyms, Opposites or Scramble",
                    testTag = "word_match_bulk_import_banner",
                    onClick = { bulkImportCategory = GameCategoryFilter.WORD_MATCH }
                )
            }
            item {
                TeacherVocabularyChallengeManagementHeader(
                    modeConfigs = vocabularyModeConfigs,
                    allChallenges = wordMatches,
                    selectedFilter = selectedVocabActivityFilter,
                    onSelectFilter = { selectedVocabActivityFilter = it },
                    onToggleModeEnabled = { cfg, enabled ->
                        viewModel.updateVocabularyModeConfig(cfg.copy(isEnabled = enabled))
                        statusMsg = if (enabled) {
                            "Enabled '${cfg.title}' on Student Portal."
                        } else {
                            "Disabled '${cfg.title}' on Student Portal."
                        }
                    },
                    onEditModeConfig = { cfg ->
                        editingVocabModeConfig = cfg
                    }
                )
            }
        }

        if (selectedCategory == GameCategoryFilter.MISSING_LETTERS) {
            item {
                PastelGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().testTag("missing_letters_management_toolbar")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Action buttons row: Bulk Excel Import & Manage Categories
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showBulkImportMissingLettersDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("missing_letters_bulk_import_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PastelTokens.MintGreenDeep,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("📊", fontSize = 16.sp)
                                    Text(
                                        "Bulk Excel Import",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { showManageCategoriesDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("missing_letters_manage_categories_btn"),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = PastelTokens.TintLavenderBg,
                                    contentColor = PastelTokens.RoyalPurple
                                ),
                                border = BorderStroke(1.2.dp, PastelTokens.SoftViolet),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("🏷️", fontSize = 16.sp)
                                    Text(
                                        "Categories (${missingLettersCategories.size})",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = PastelTokens.RoyalPurple,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Category filter chips
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Filter by Category:",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PastelTokens.MidVioletText
                                )
                                Text(
                                    "${filteredMissingLetters.size} showing",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.RoyalPurple
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // "All" Chip
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (selectedMissingLettersCategory == "All") PastelTokens.RoyalPurple else Color.White,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selectedMissingLettersCategory == "All") PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable { selectedMissingLettersCategory = "All" }
                                        .testTag("category_filter_all")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "All (${missingLetters.size})",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selectedMissingLettersCategory == "All") Color.White else PastelTokens.DeepIndigoText
                                        )
                                    }
                                }

                                missingLettersCategories.forEach { cat ->
                                    val count = missingLetters.count { it.category.equals(cat, ignoreCase = true) }
                                    val isSelected = selectedMissingLettersCategory.equals(cat, ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (isSelected) PastelTokens.VibrantViolet else Color.White,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) PastelTokens.VibrantViolet else PastelTokens.CardBorderStrong
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable { selectedMissingLettersCategory = cat }
                                            .testTag("category_filter_${cat.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(
                                                text = "$cat ($count)",
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) Color.White else PastelTokens.DeepIndigoText
                                            )
                                        }
                                    }
                                }

                                // Quick Add Category Chip
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = PastelTokens.TintLavenderBg,
                                    border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable { showManageCategoriesDialog = true }
                                        .testTag("add_category_chip_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Add Category", tint = PastelTokens.RoyalPurple, modifier = Modifier.size(14.dp))
                                        Text("Add Category", fontSize = 11.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedCategory == GameCategoryFilter.SENTENCE_BUILDER && activeSentencePack == null) {
            item {
                BulkExcelImportBannerCard(
                    title = "Bulk Sentence Excel Import",
                    subtitle = "Upload .xlsx / .csv into any Sentence Builder challenge pack",
                    testTag = "sentence_builder_top_bulk_import_banner",
                    onClick = { showBulkImportSentenceBuilderDialog = true }
                )
            }
        }

        if (selectedCategory == GameCategoryFilter.SENTENCE_BUILDER && activeSentencePack != null) {
            item {
                PastelGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    backgroundBrush = Brush.verticalGradient(listOf(PastelTokens.TintLavenderBg, Color.White)),
                    borderColor = PastelTokens.SoftViolet.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_active_sentence_pack_header")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PastelTokens.RoyalPurple,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { selectedSentencePackId = null }
                                    .testTag("teacher_back_to_sentence_packs_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to Challenges",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = activeSentencePack.title,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = PastelTokens.DeepIndigoText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = PastelTokens.TintPeachBg,
                                        border = BorderStroke(0.8.dp, PastelTokens.SunnyGold)
                                    ) {
                                        Text(
                                            text = "${activeSentencePack.difficulty} • +${activeSentencePack.xpReward} XP",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF92400E),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = activeSentencePack.description,
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { editingSentencePack = activeSentencePack },
                            modifier = Modifier.testTag("edit_active_sentence_pack_btn")
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit Challenge",
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            item {
                PastelGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    backgroundBrush = Brush.verticalGradient(listOf(PastelTokens.TintGreenBg, Color.White)),
                    borderColor = PastelTokens.MintGreenDeep.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sentence_builder_management_toolbar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .border(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("📊", fontSize = 18.sp)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Bulk Sentence Excel Import",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.5.sp,
                                    color = PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Upload .xlsx / .csv into '${activeSentencePack.title}'",
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = { showBulkImportSentenceBuilderDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.MintGreenDeep, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("sentence_builder_bulk_import_btn")
                        ) {
                            Icon(
                                Icons.Rounded.UploadFile,
                                contentDescription = "Import Excel Sheet",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Import Sheet",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (selectedCategory == GameCategoryFilter.GRAMMAR_CHALLENGE && activeGrammarPack != null) {
            item {
                PastelGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    backgroundBrush = Brush.verticalGradient(listOf(PastelTokens.TintLavenderBg, Color.White)),
                    borderColor = PastelTokens.SoftViolet.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_active_grammar_pack_header")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PastelTokens.RoyalPurple,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { selectedGrammarPackId = null }
                                    .testTag("teacher_back_to_grammar_packs_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to Grammar Challenges",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = activeGrammarPack.title,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = PastelTokens.DeepIndigoText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = PastelTokens.TintPeachBg,
                                        border = BorderStroke(0.8.dp, PastelTokens.SunnyGold)
                                    ) {
                                        Text(
                                            text = "${activeGrammarPack.themeStyle} • +${activeGrammarPack.xpReward} XP",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF92400E),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = activeGrammarPack.description,
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { editingGrammarPack = activeGrammarPack },
                            modifier = Modifier.testTag("edit_active_grammar_pack_btn")
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit Grammar Challenge",
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        if (selectedCategory == GameCategoryFilter.FAST_VOCABULARY && activeFastVocabPack != null) {
            item {
                PastelGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    backgroundBrush = Brush.verticalGradient(listOf(PastelTokens.TintLavenderBg, Color.White)),
                    borderColor = PastelTokens.SoftViolet.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_active_fast_vocab_pack_header")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PastelTokens.RoyalPurple,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { selectedFastVocabPackId = null }
                                    .testTag("teacher_back_to_fast_vocab_packs_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to Fast Vocabulary Challenges",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = activeFastVocabPack.title,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = PastelTokens.DeepIndigoText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = PastelTokens.TintPeachBg,
                                        border = BorderStroke(0.8.dp, PastelTokens.SunnyGold)
                                    ) {
                                        Text(
                                            text = "${activeFastVocabPack.durationSeconds}s • +${activeFastVocabPack.xpReward} XP",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF92400E),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = activeFastVocabPack.description,
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { editingFastVocabPack = activeFastVocabPack },
                            modifier = Modifier.testTag("edit_active_fast_vocab_pack_btn")
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit Fast Vocabulary Challenge",
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Universal Bulk Excel Sheet Import banner for all remaining games
        if (selectedCategory in setOf(
                GameCategoryFilter.LISTEN_CHOOSE,
                GameCategoryFilter.PRONUNCIATION_BATTLE,
                GameCategoryFilter.FAST_VOCABULARY,
                GameCategoryFilter.PICTURE_VOCAB,
                GameCategoryFilter.GRAMMAR_CHALLENGE,
                GameCategoryFilter.ENGLISH_ADVENTURE
            )
        ) {
            val bulkSubtitle = when (selectedCategory) {
                GameCategoryFilter.GRAMMAR_CHALLENGE -> activeGrammarPack?.let {
                    "Upload .xlsx / .csv into '${it.title}'"
                } ?: "Upload .xlsx / .csv into any Grammar Challenge pack"
                GameCategoryFilter.FAST_VOCABULARY -> activeFastVocabPack?.let {
                    "Upload .xlsx / .csv into '${it.title}'"
                } ?: "Upload .xlsx / .csv into any Fast Vocabulary pack"
                GameCategoryFilter.ENGLISH_ADVENTURE -> "Upload .xlsx / .csv quest levels into any Adventure World"
                else -> "Upload .xlsx / .csv or paste rows for ${selectedCategory.title}"
            }
            item {
                BulkExcelImportBannerCard(
                    title = "Bulk ${selectedCategory.title} Excel Import",
                    subtitle = bulkSubtitle,
                    testTag = "${selectedCategory.name.lowercase()}_bulk_import_banner",
                    onClick = { bulkImportCategory = selectedCategory }
                )
            }
        }

        statusMsg?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PastelTokens.TintGreenBg,
                    border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, color = Color(0xFF065F46), fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                }
            }
        }

        // 4. Section Header with Layers Icon, Title, Count, and Search Button
        val (categoryHeaderLabel, currentCount) = when (selectedCategory) {
            GameCategoryFilter.WORD_MATCH -> {
                val filterLabel = selectedVocabActivityFilter?.let { "${it.title} Items" } ?: "Vocabulary Challenge Items"
                filterLabel to filteredWordMatches.size
            }
            GameCategoryFilter.MISSING_LETTERS -> "Existing Missing Letters Challenges" to filteredMissingLetters.size
            GameCategoryFilter.SENTENCE_BUILDER -> if (activeSentencePack == null) {
                "Sentence Builder Challenges" to filteredSentencePacks.size
            } else {
                "Sentences in ${activeSentencePack.title}" to filteredSentenceBuilders.size
            }
            GameCategoryFilter.LISTEN_CHOOSE -> "Existing Listen & Choose Drills" to filteredListenChooses.size
            GameCategoryFilter.PRONUNCIATION_BATTLE -> "Existing Pronunciation Battles" to filteredPronunciationBattles.size
            GameCategoryFilter.FAST_VOCABULARY -> if (activeFastVocabPack == null) {
                "Fast Vocabulary Challenges" to filteredFastVocabPacks.size
            } else {
                "Questions in ${activeFastVocabPack.title}" to filteredFastVocabs.size
            }
            GameCategoryFilter.GRAMMAR_CHALLENGE -> if (activeGrammarPack == null) {
                "Grammar Challenges" to filteredGrammarPacks.size
            } else {
                "Questions in ${activeGrammarPack.title}" to filteredGrammarChallenges.size
            }
            GameCategoryFilter.PICTURE_VOCAB -> "Existing Picture Vocabulary Items" to filteredPictureVocabs.size
            GameCategoryFilter.ENGLISH_ADVENTURE -> "English Adventure Worlds" to viewModel.adventureWorlds.value.size
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = PastelTokens.RoyalPurple,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        "$categoryHeaderLabel ($currentCount)",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = PastelTokens.DeepIndigoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Circular search toggle button
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.94f),
                    border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong)
                ) {
                    IconButton(
                        onClick = { isSearchVisible = !isSearchVisible }
                    ) {
                        Icon(
                            if (isSearchVisible) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "Search",
                            tint = PastelTokens.RoyalPurple,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (isSearchVisible) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter ${selectedCategory.title} challenges...", fontSize = 12.sp, color = PastelTokens.MutedLavenderText) },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear", tint = PastelTokens.MidVioletText, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White.copy(alpha = 0.92f),
                        focusedBorderColor = PastelTokens.RoyalPurple,
                        unfocusedBorderColor = PastelTokens.CardBorderStrong,
                        focusedTextColor = PastelTokens.DeepIndigoText,
                        unfocusedTextColor = PastelTokens.DeepIndigoText,
                        cursorColor = PastelTokens.RoyalPurple
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Items based on selected category with Edit & Delete support and alternating cyber neon themes
        when (selectedCategory) {
            GameCategoryFilter.WORD_MATCH -> {
                itemsIndexed(filteredWordMatches, key = { _, item -> item.id }) { index, item ->
                    val (cardTitle, cardSubtitle, cardTag) = formatVocabularyChallengeCardContent(item)
                    GameItemCard(
                        title = cardTitle,
                        subtitle = cardSubtitle,
                        tag = cardTag,
                        createdBy = item.createdBy,
                        index = index,
                        onPlayAudio = { viewModel.speakAudio(item.word) },
                        onEdit = { editingVocabChallenge = item },
                        onDelete = {
                            viewModel.deleteWordMatchChallenge(item.id)
                            statusMsg = "Deleted '${item.word}' from Vocabulary Challenge."
                        }
                    )
                }
            }
            GameCategoryFilter.MISSING_LETTERS -> {
                item(key = "missing_letters_rewards_settings") {
                    GameRewardSettingsCard(
                        title = "Missing Letters Rewards",
                        subtitle = "Set XP Points and Coins awarded per solved word (applies to all ${missingLetters.size} items)",
                        itemCount = missingLetters.size,
                        defaultXp = missingLetters.firstOrNull()?.xpReward ?: 40,
                        defaultCoins = missingLetters.firstOrNull()?.coinReward ?: 15,
                        testTagPrefix = "missing_letters",
                        onApplyToAll = { xp, coins ->
                            val count = viewModel.updateAllMissingLettersRewards(xp, coins)
                            statusMsg = "Updated rewards to +$xp XP & +$coins Coins for all $count Missing Letters items!"
                        }
                    )
                }
                itemsIndexed(filteredMissingLetters) { index, item ->
                    GameItemCard(
                        title = item.fullWord,
                        subtitle = "Clue: ${item.hint}",
                        tag = "+${item.xpReward} XP • +${item.coinReward} Coins • ${item.category}",
                        createdBy = item.createdBy,
                        index = index,
                        onPlayAudio = { viewModel.speakAudio(item.fullWord) },
                        onEdit = {
                            activeEditingChallenge = ActiveEditingChallenge(
                                category = GameCategoryFilter.MISSING_LETTERS,
                                id = item.id,
                                field1 = item.fullWord,
                                field2 = item.hint,
                                field3 = item.category,
                                field6 = item.xpReward.toString(),
                                field7 = item.coinReward.toString(),
                                onSaveWithExtras = { f1, f2, f3, _, _, f6, f7 ->
                                    val xp = f6.trim().toIntOrNull()?.coerceIn(0, 50000) ?: item.xpReward
                                    val coins = f7.trim().toIntOrNull()?.coerceIn(0, 50000) ?: item.coinReward
                                    val cat = f3.ifBlank { "General" }
                                    viewModel.updateMissingLettersChallenge(
                                        item.copy(
                                            fullWord = f1.uppercase(),
                                            hint = f2,
                                            category = cat,
                                            xpReward = xp,
                                            coinReward = coins
                                        )
                                    )
                                    statusMsg = "Updated '${f1.uppercase()}' (+$xp XP • +$coins Coins) in '$cat'!"
                                }
                            )
                        },
                        onDelete = { viewModel.deleteMissingLettersChallenge(item.id) }
                    )
                }
            }
            GameCategoryFilter.SENTENCE_BUILDER -> {
                if (activeSentencePack == null) {
                    itemsIndexed(filteredSentencePacks) { index, pack ->
                        val sentenceCount = sentenceBuilders.count { it.packId == pack.id }
                        val packAccent = when (pack.difficulty.lowercase()) {
                            "easy" -> Color(0xFF10B981)
                            "medium" -> Color(0xFF0EA5E9)
                            "hard" -> Color(0xFFA855F7)
                            else -> if (index % 2 == 0) Color(0xFF10B981) else Color(0xFF38BDF8)
                        }
                        val stars = when (pack.difficulty.lowercase()) {
                            "hard" -> "⭐⭐⭐"
                            "medium" -> "⭐⭐"
                            else -> "⭐"
                        }

                        PastelGlassCard(
                            shape = RoundedCornerShape(22.dp),
                            borderColor = packAccent.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedSentencePackId = pack.id }
                                .testTag("teacher_sentence_pack_card_${pack.id}")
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = packAccent.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, packAccent.copy(alpha = 0.4f)),
                                            modifier = Modifier.size(width = 58.dp, height = 46.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(stars, fontSize = if (stars.length >= 3) 12.sp else 15.sp)
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = pack.title,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 15.sp,
                                                color = PastelTokens.DeepIndigoText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = pack.description,
                                                fontSize = 12.sp,
                                                color = PastelTokens.MidVioletText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { editingSentencePack = pack },
                                            modifier = Modifier.testTag("edit_sentence_pack_${pack.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.Edit,
                                                contentDescription = "Edit Challenge",
                                                tint = PastelTokens.RoyalPurple,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Surface(shape = CircleShape, color = Color(0xFFFFE4EC)) {
                                            IconButton(
                                                onClick = { packPendingDelete = pack },
                                                modifier = Modifier.testTag("delete_sentence_pack_${pack.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = "Delete Challenge",
                                                    tint = Color(0xFFBE123C),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = packAccent.copy(alpha = 0.14f),
                                            border = BorderStroke(0.8.dp, packAccent.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "🎯 $sentenceCount ${if (sentenceCount == 1) "Sentence" else "Sentences"}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PastelTokens.DeepIndigoText,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = PastelTokens.TintPeachBg,
                                            border = BorderStroke(0.8.dp, PastelTokens.SunnyGold)
                                        ) {
                                            Text(
                                                text = "⚡ +${pack.xpReward} XP",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF92400E),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = { selectedSentencePackId = pack.id },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("open_sentence_pack_${pack.id}")
                                    ) {
                                        Text(
                                            text = "Add / Edit →",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (filteredSentenceBuilders.isEmpty()) {
                        item {
                            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("📝", fontSize = 32.sp)
                                    Text(
                                        "No sentences inside '${activeSentencePack.title}' yet",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = PastelTokens.DeepIndigoText,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Tap '+ Add Sentences' or 'Import Sheet' above to add many sentences to this challenge.",
                                        fontSize = 12.sp,
                                        color = PastelTokens.MidVioletText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(filteredSentenceBuilders) { index, item ->
                            GameItemCard(
                                title = item.targetSentence,
                                subtitle = "Hint: ${item.hint}" + if (item.assameseTranslation.isNotBlank()) "\n🇮🇳 অসমীয়া: ${item.assameseTranslation}" else "",
                                tag = activeSentencePack.title,
                                createdBy = item.createdBy,
                                index = index,
                                onPlayAudio = { viewModel.speakAudio(item.targetSentence) },
                                onEdit = {
                                    activeEditingChallenge = ActiveEditingChallenge(
                                        category = GameCategoryFilter.SENTENCE_BUILDER,
                                        id = item.id,
                                        field1 = item.targetSentence,
                                        field2 = item.hint,
                                        field3 = item.assameseTranslation,
                                        onSave = { f1, f2, f3, _, _ ->
                                            viewModel.updateSentenceBuilderChallenge(item.copy(targetSentence = f1, hint = f2, assameseTranslation = f3))
                                            statusMsg = "Updated sentence in '${activeSentencePack.title}'!"
                                        }
                                    )
                                },
                                onDelete = { viewModel.deleteSentenceBuilderChallenge(item.id) }
                            )
                        }
                    }
                }
            }
            GameCategoryFilter.LISTEN_CHOOSE -> {
                item(key = "listen_choose_rewards_settings") {
                    GameRewardSettingsCard(
                        title = "Listen & Choose Rewards",
                        subtitle = "Set XP Points and Coins awarded per correct answer (applies to all ${listenChooses.size} items)",
                        itemCount = listenChooses.size,
                        defaultXp = listenChooses.firstOrNull()?.xpReward ?: 40,
                        defaultCoins = listenChooses.firstOrNull()?.coinReward ?: 15,
                        testTagPrefix = "listen_choose",
                        onApplyToAll = { xp, coins ->
                            val count = viewModel.updateAllListenChooseRewards(xp, coins)
                            statusMsg = "Updated rewards to +$xp XP & +$coins Coins for all $count Listen & Choose items!"
                        }
                    )
                }
                itemsIndexed(filteredListenChooses) { index, item ->
                    GameItemCard(
                        title = item.question,
                        subtitle = "Audio Speech: \"${item.audioScript}\"",
                        tag = "+${item.xpReward} XP • +${item.coinReward} Coins • Answer: ${item.options.getOrNull(item.correctIndex) ?: ""}",
                        createdBy = item.createdBy,
                        index = index,
                        onPlayAudio = { viewModel.speakAudio(item.audioScript) },
                        onEdit = {
                            activeEditingChallenge = ActiveEditingChallenge(
                                category = GameCategoryFilter.LISTEN_CHOOSE,
                                id = item.id,
                                field1 = item.audioScript,
                                field2 = item.question,
                                field3 = item.options.getOrNull(0) ?: "",
                                field4 = item.options.getOrNull(1) ?: "",
                                field5 = item.options.getOrNull(2) ?: "",
                                field6 = item.xpReward.toString(),
                                field7 = item.coinReward.toString(),
                                onSaveWithExtras = { f1, f2, f3, f4, f5, f6, f7 ->
                                    val opts = listOf(f3.ifBlank { "Option 1" }, f4.ifBlank { "Option 2" }, f5.ifBlank { "Option 3" })
                                    val xp = f6.trim().toIntOrNull()?.coerceIn(0, 50000) ?: item.xpReward
                                    val coins = f7.trim().toIntOrNull()?.coerceIn(0, 50000) ?: item.coinReward
                                    viewModel.updateListenChooseChallenge(
                                        item.copy(
                                            audioScript = f1,
                                            question = f2,
                                            options = opts,
                                            xpReward = xp,
                                            coinReward = coins
                                        )
                                    )
                                    statusMsg = "Updated Listen & Choose (+$xp XP • +$coins Coins)!"
                                }
                            )
                        },
                        onDelete = { viewModel.deleteListenChooseChallenge(item.id) }
                    )
                }
            }
            GameCategoryFilter.PRONUNCIATION_BATTLE -> {
                item(key = "pronunciation_battle_rewards_settings") {
                    GameRewardSettingsCard(
                        title = "Pronunciation Battle Rewards",
                        subtitle = "Set XP Points and Coins awarded per won battle (applies to all ${pronunciationBattles.size} items)",
                        itemCount = pronunciationBattles.size,
                        defaultXp = pronunciationBattles.firstOrNull()?.xpReward ?: 60,
                        defaultCoins = pronunciationBattles.firstOrNull()?.coinReward ?: 20,
                        testTagPrefix = "pronunciation_battle",
                        onApplyToAll = { xp, coins ->
                            val count = viewModel.updateAllPronunciationBattleRewards(xp, coins)
                            statusMsg = "Updated rewards to +$xp XP & +$coins Coins for all $count Pronunciation Battle items!"
                        }
                    )
                }
                itemsIndexed(filteredPronunciationBattles) { index, item ->
                    GameItemCard(
                        title = item.challengeSentence,
                        subtitle = "Phoneme Focus: ${item.targetPhonemeFocus}",
                        tag = "+${item.xpReward} XP • +${item.coinReward} Coins • Passing: ${item.passingScore}% (${item.difficulty})",
                        createdBy = item.createdBy,
                        index = index,
                        onPlayAudio = { viewModel.speakAudio(item.challengeSentence) },
                        onEdit = {
                            activeEditingChallenge = ActiveEditingChallenge(
                                category = GameCategoryFilter.PRONUNCIATION_BATTLE,
                                id = item.id,
                                field1 = item.challengeSentence,
                                field2 = item.targetPhonemeFocus,
                                field3 = item.difficulty,
                                field6 = item.xpReward.toString(),
                                field7 = item.coinReward.toString(),
                                onSaveWithExtras = { f1, f2, f3, _, _, f6, f7 ->
                                    val xp = f6.trim().toIntOrNull()?.coerceIn(0, 50000) ?: item.xpReward
                                    val coins = f7.trim().toIntOrNull()?.coerceIn(0, 50000) ?: item.coinReward
                                    viewModel.updatePronunciationBattleChallenge(
                                        item.copy(
                                            challengeSentence = f1,
                                            targetPhonemeFocus = f2,
                                            difficulty = f3,
                                            xpReward = xp,
                                            coinReward = coins
                                        )
                                    )
                                    statusMsg = "Updated Pronunciation Battle (+$xp XP • +$coins Coins)!"
                                }
                            )
                        },
                        onDelete = { viewModel.deletePronunciationBattleChallenge(item.id) }
                    )
                }
            }
            GameCategoryFilter.FAST_VOCABULARY -> {
                if (activeFastVocabPack == null) {
                    itemsIndexed(filteredFastVocabPacks) { index, pack ->
                        val questionCount = fastVocabs.count { it.packId == pack.id }
                        val packAccent = when (pack.themeStyle.lowercase().trim()) {
                            "easy" -> Color(0xFF22C55E)
                            "medium" -> Color(0xFF38BDF8)
                            "hard" -> Color(0xFFA855F7)
                            "mixed" -> Color(0xFFF59E0B)
                            else -> listOf(
                                Color(0xFF22C55E),
                                Color(0xFF38BDF8),
                                Color(0xFFA855F7),
                                Color(0xFFF59E0B)
                            )[index % 4]
                        }
                        val packEmoji = when (pack.themeStyle.lowercase().trim()) {
                            "easy" -> "🍏"
                            "medium" -> "📖"
                            "hard" -> "🏆"
                            "mixed" -> "🔤"
                            else -> "⚡"
                        }

                        PastelGlassCard(
                            shape = RoundedCornerShape(22.dp),
                            borderColor = packAccent.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedFastVocabPackId = pack.id }
                                .testTag("teacher_fast_vocab_pack_card_${pack.id}")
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = packAccent.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, packAccent.copy(alpha = 0.4f)),
                                            modifier = Modifier.size(width = 54.dp, height = 46.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(packEmoji, fontSize = 20.sp)
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = pack.title,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 15.sp,
                                                color = PastelTokens.DeepIndigoText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = pack.description,
                                                fontSize = 12.sp,
                                                color = PastelTokens.MidVioletText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { editingFastVocabPack = pack },
                                            modifier = Modifier.testTag("edit_fast_vocab_pack_${pack.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.Edit,
                                                contentDescription = "Edit Fast Vocabulary Challenge",
                                                tint = PastelTokens.RoyalPurple,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Surface(shape = CircleShape, color = Color(0xFFFFE4EC)) {
                                            IconButton(
                                                onClick = { fastVocabPackPendingDelete = pack },
                                                modifier = Modifier.testTag("delete_fast_vocab_pack_${pack.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = "Delete Fast Vocabulary Challenge",
                                                    tint = Color(0xFFBE123C),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = packAccent.copy(alpha = 0.14f),
                                            border = BorderStroke(0.8.dp, packAccent.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "🎯 $questionCount ${if (questionCount == 1) "Q" else "Qs"}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PastelTokens.DeepIndigoText,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = PastelTokens.TintBlueBg,
                                            border = BorderStroke(0.8.dp, PastelTokens.SkyBlue.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = "⏱️ ${pack.durationSeconds}s",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PastelTokens.SkyBlueDeep,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = PastelTokens.TintPeachBg,
                                            border = BorderStroke(0.8.dp, PastelTokens.SunnyGold)
                                        ) {
                                            Text(
                                                text = "⚡ +${pack.xpReward} XP",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF92400E),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = { selectedFastVocabPackId = pack.id },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("open_fast_vocab_pack_${pack.id}")
                                    ) {
                                        Text(
                                            text = "Add / Edit →",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (filteredFastVocabs.isEmpty()) {
                        item {
                            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("⚡", fontSize = 32.sp)
                                    Text(
                                        "No questions inside '${activeFastVocabPack.title}' yet",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = PastelTokens.DeepIndigoText,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Tap '+ Add Questions' above to add many vocabulary questions inside this challenge.",
                                        fontSize = 12.sp,
                                        color = PastelTokens.MidVioletText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(filteredFastVocabs) { index, item ->
                            val answerText = item.options.getOrNull(item.correctIndex) ?: ""
                            GameItemCard(
                                title = item.word,
                                subtitle = "${item.prompt}\nAnswer: $answerText",
                                tag = "${activeFastVocabPack.title} • ${item.options.size} options",
                                createdBy = item.createdBy,
                                index = index,
                                onPlayAudio = { viewModel.speakAudio(item.word) },
                                onEdit = { editingFastVocabQuestion = item },
                                onDelete = { viewModel.deleteFastVocabularyChallenge(item.id) }
                            )
                        }
                    }
                }
            }
            GameCategoryFilter.GRAMMAR_CHALLENGE -> {
                if (activeGrammarPack == null) {
                    itemsIndexed(filteredGrammarPacks) { index, pack ->
                        val questionCount = grammarChallenges.count { it.packId == pack.id }
                        val packAccent = when (pack.themeStyle.lowercase().trim()) {
                            "tenses" -> Color(0xFF38BDF8)
                            "narration" -> Color(0xFFA855F7)
                            "determiners" -> Color(0xFF10B981)
                            "prepositions" -> Color(0xFFF97316)
                            else -> listOf(
                                Color(0xFF38BDF8),
                                Color(0xFFA855F7),
                                Color(0xFF10B981),
                                Color(0xFFF97316)
                            )[index % 4]
                        }
                        val packEmoji = when (pack.themeStyle.lowercase().trim()) {
                            "tenses" -> "📘"
                            "narration" -> "💬"
                            "determiners" -> "🔤"
                            "prepositions" -> "🧩"
                            else -> "⚡"
                        }

                        PastelGlassCard(
                            shape = RoundedCornerShape(22.dp),
                            borderColor = packAccent.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedGrammarPackId = pack.id }
                                .testTag("teacher_grammar_pack_card_${pack.id}")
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = packAccent.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, packAccent.copy(alpha = 0.4f)),
                                            modifier = Modifier.size(width = 54.dp, height = 46.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(packEmoji, fontSize = 20.sp)
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = pack.title,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 15.sp,
                                                color = PastelTokens.DeepIndigoText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = pack.description,
                                                fontSize = 12.sp,
                                                color = PastelTokens.MidVioletText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { editingGrammarPack = pack },
                                            modifier = Modifier.testTag("edit_grammar_pack_${pack.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.Edit,
                                                contentDescription = "Edit Grammar Challenge",
                                                tint = PastelTokens.RoyalPurple,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Surface(shape = CircleShape, color = Color(0xFFFFE4EC)) {
                                            IconButton(
                                                onClick = { grammarPackPendingDelete = pack },
                                                modifier = Modifier.testTag("delete_grammar_pack_${pack.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = "Delete Grammar Challenge",
                                                    tint = Color(0xFFBE123C),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = packAccent.copy(alpha = 0.14f),
                                            border = BorderStroke(0.8.dp, packAccent.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "🎯 $questionCount ${if (questionCount == 1) "Q" else "Qs"}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PastelTokens.DeepIndigoText,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = PastelTokens.TintPeachBg,
                                            border = BorderStroke(0.8.dp, PastelTokens.SunnyGold)
                                        ) {
                                            Text(
                                                text = "⚡ +${pack.xpReward} XP",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF92400E),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = { selectedGrammarPackId = pack.id },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("open_grammar_pack_${pack.id}")
                                    ) {
                                        Text(
                                            text = "Add / Edit →",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (filteredGrammarChallenges.isEmpty()) {
                        item {
                            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("⚡", fontSize = 32.sp)
                                    Text(
                                        "No questions inside '${activeGrammarPack.title}' yet",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = PastelTokens.DeepIndigoText,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Tap '+ Add Questions' above to add many quiz questions inside this challenge.",
                                        fontSize = 12.sp,
                                        color = PastelTokens.MidVioletText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(filteredGrammarChallenges) { index, item ->
                            val answerText = item.options.getOrNull(item.correctIndex) ?: ""
                            GameItemCard(
                                title = item.question,
                                subtitle = "Answer: $answerText • Rule: ${item.explanation}",
                                tag = "${activeGrammarPack.themeStyle} • ${item.options.size} options",
                                createdBy = item.createdBy,
                                index = index,
                                onPlayAudio = { viewModel.speakAudio(item.question) },
                                onEdit = { editingGrammarQuestion = item },
                                onDelete = { viewModel.deleteGrammarChallenge(item.id) }
                            )
                        }
                    }
                }
            }
            GameCategoryFilter.PICTURE_VOCAB -> {
                item(key = "picture_vocab_rewards_settings") {
                    PictureVocabRewardSettingsCard(
                        items = pictureVocabs,
                        onApplyToAll = { xp, coins ->
                            val count = viewModel.updateAllPictureVocabRewards(xp, coins)
                            statusMsg = "Updated rewards to +$xp XP & +$coins Coins for all $count Picture Vocabulary items!"
                        }
                    )
                }
                itemsIndexed(filteredPictureVocabs) { index, item ->
                    GameItemCard(
                        title = "${item.emoji} ${item.word}",
                        subtitle = "${item.phonetic} • ${item.clue}",
                        tag = "+${item.xpReward} XP • +${item.coinReward} Coins • ${item.options.joinToString(", ")}",
                        createdBy = item.createdBy,
                        index = index,
                        onPlayAudio = { viewModel.speakAudio(item.word) },
                        onEdit = {
                            activeEditingChallenge = ActiveEditingChallenge(
                                category = GameCategoryFilter.PICTURE_VOCAB,
                                id = item.id,
                                field1 = item.word,
                                field2 = item.emoji,
                                field3 = item.phonetic,
                                field4 = item.clue,
                                field5 = item.options.joinToString(", "),
                                field6 = item.xpReward.toString(),
                                field7 = item.coinReward.toString(),
                                onSaveWithExtras = { f1, f2, f3, f4, f5, f6, f7 ->
                                    val opts = f5.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(f1) }
                                    val xp = f6.trim().toIntOrNull()?.coerceIn(0, 5000) ?: item.xpReward
                                    val coins = f7.trim().toIntOrNull()?.coerceIn(0, 5000) ?: item.coinReward
                                    viewModel.updatePictureVocabChallenge(
                                        item.copy(
                                            word = f1.trim(),
                                            emoji = f2.trim().ifBlank { "🖼️" },
                                            phonetic = f3.trim(),
                                            clue = f4.trim(),
                                            options = opts,
                                            xpReward = xp,
                                            coinReward = coins
                                        )
                                    )
                                    statusMsg = "Updated '${f1.trim()}' (+$xp XP • +$coins Coins)!"
                                }
                            )
                        },
                        onDelete = { viewModel.deletePictureVocabChallenge(item.id) }
                    )
                }
            }
            GameCategoryFilter.ENGLISH_ADVENTURE -> {
                item {
                    com.example.ui.screens.common.AdventureWorldsManagementList(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 450.dp, max = 750.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)
                    )
                }
            }
        }
    }
    }

    if (showCreatePackDialog) {
        SentencePackEditorDialog(
            initialPack = null,
            onDismiss = { showCreatePackDialog = false },
            onSave = { title, description, difficulty, xpReward ->
                val created = viewModel.addSentenceBuilderPack(
                    title = title,
                    description = description,
                    difficulty = difficulty,
                    xpReward = xpReward,
                    createdBy = currentUser.name.ifBlank { "Faculty Instructor" }
                )
                statusMsg = "Created challenge '${created.title}'! Now add sentences inside it."
                selectedSentencePackId = created.id
                showCreatePackDialog = false
            }
        )
    }

    editingSentencePack?.let { pack ->
        SentencePackEditorDialog(
            initialPack = pack,
            onDismiss = { editingSentencePack = null },
            onSave = { title, description, difficulty, xpReward ->
                viewModel.updateSentenceBuilderPack(
                    pack.copy(
                        title = title,
                        description = description,
                        difficulty = difficulty,
                        xpReward = xpReward
                    )
                )
                statusMsg = "Updated challenge '$title'!"
                editingSentencePack = null
            }
        )
    }

    packPendingDelete?.let { pack ->
        val sentenceCount = sentenceBuilders.count { it.packId == pack.id }
        AlertDialog(
            onDismissRequest = { packPendingDelete = null },
            containerColor = Color.White,
            titleContentColor = PastelTokens.DeepIndigoText,
            textContentColor = PastelTokens.MidVioletText,
            title = { Text("Delete Challenge?", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
            text = {
                Text(
                    if (sentenceCount > 0) {
                        "Are you sure you want to delete '${pack.title}' and its $sentenceCount ${if (sentenceCount == 1) "sentence" else "sentences"}?"
                    } else {
                        "Are you sure you want to delete '${pack.title}'?"
                    },
                    color = PastelTokens.MidVioletText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSentenceBuilderPack(pack.id)
                        if (selectedSentencePackId == pack.id) selectedSentencePackId = null
                        statusMsg = "Deleted challenge '${pack.title}'."
                        packPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBE123C), contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_delete_sentence_pack_btn")
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { packPendingDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showCreateDialog) {
        CreateGameChallengeDialog(
            category = selectedCategory,
            authorName = currentUser.name.ifBlank { "Faculty Instructor" },
            onDismiss = { showCreateDialog = false },
            onCreated = {
                val syncingSuffix = if (viewModel.supabaseService.isConfigured()) {
                    " — syncing to Supabase database..."
                } else {
                    "!"
                }
                statusMsg = if (selectedCategory == GameCategoryFilter.SENTENCE_BUILDER && activeSentencePack != null) {
                    "Saved sentences into '${activeSentencePack.title}'$syncingSuffix"
                } else {
                    "Saved new challenge for ${selectedCategory.title}$syncingSuffix"
                }
                showCreateDialog = false
            },
            viewModel = viewModel,
            targetSentencePack = activeSentencePack,
            onOpenBulkImport = {
                showCreateDialog = false
                when (selectedCategory) {
                    GameCategoryFilter.SENTENCE_BUILDER -> showBulkImportSentenceBuilderDialog = true
                    GameCategoryFilter.MISSING_LETTERS -> showBulkImportMissingLettersDialog = true
                    else -> bulkImportCategory = selectedCategory
                }
            }
        )
    }

    if (showBulkImportMissingLettersDialog) {
        BulkImportMissingLettersDialog(
            onDismiss = { showBulkImportMissingLettersDialog = false },
            onImported = { count ->
                statusMsg = if (viewModel.supabaseService.isConfigured()) {
                    "Saved $count Missing Letters items locally — syncing to Supabase database..."
                } else {
                    "Successfully imported $count challenges from spreadsheet!"
                }
                showBulkImportMissingLettersDialog = false
            },
            viewModel = viewModel
        )
    }

    if (showBulkImportSentenceBuilderDialog) {
        BulkImportSentenceBuilderDialog(
            onDismiss = { showBulkImportSentenceBuilderDialog = false },
            onImported = { count ->
                val packTitle = activeSentencePack?.title ?: "Sentence Builder"
                statusMsg = if (viewModel.supabaseService.isConfigured()) {
                    "Saved $count sentences into '$packTitle' locally — syncing to Supabase database..."
                } else {
                    "Successfully imported $count sentences into '$packTitle'!"
                }
                showBulkImportSentenceBuilderDialog = false
            },
            viewModel = viewModel,
            targetPackId = activeSentencePack?.id ?: sentenceBuilderPacks.firstOrNull()?.id ?: "sb_pack_easy",
            targetPackTitle = activeSentencePack?.title ?: sentenceBuilderPacks.firstOrNull()?.title ?: "Easy Challenge"
        )
    }

    bulkImportCategory?.let { cat ->
        BulkGameExcelImportDialog(
            category = cat,
            viewModel = viewModel,
            authorName = currentUser.name.ifBlank { "Faculty Instructor" },
            initialVocabMode = selectedVocabActivityFilter,
            initialGrammarPackId = activeGrammarPack?.id,
            initialFastVocabPackId = activeFastVocabPack?.id,
            onDismiss = { bulkImportCategory = null },
            onImported = { count, destLabel ->
                statusMsg = if (viewModel.supabaseService.isConfigured()) {
                    "Saved $count items into '$destLabel' locally — syncing to Supabase database..."
                } else {
                    "Successfully imported $count items into '$destLabel'!"
                }
                bulkImportCategory = null
            }
        )
    }

    if (showManageCategoriesDialog) {
        ManageMissingLettersCategoriesDialog(
            onDismiss = { showManageCategoriesDialog = false },
            viewModel = viewModel
        )
    }

    activeEditingChallenge?.let { editing ->
        EditGameChallengeDialog(
            editing = editing,
            onDismiss = { activeEditingChallenge = null },
            onSaved = { activeEditingChallenge = null }
        )
    }

    editingVocabModeConfig?.let { cfg ->
        VocabularyChallengeModeConfigDialog(
            config = cfg,
            onDismiss = { editingVocabModeConfig = null },
            onSave = { updated ->
                viewModel.updateVocabularyModeConfig(updated)
                statusMsg = "Updated '${updated.title}' mode settings & synced to Student Portal!"
                editingVocabModeConfig = null
            }
        )
    }

    if (showCreateVocabChallengeDialog) {
        VocabularyChallengeEditorDialog(
            initialItem = null,
            defaultActivityType = selectedVocabActivityFilter ?: VocabularyActivityType.PICTURE_MATCHING,
            onOpenBulkImport = {
                showCreateVocabChallengeDialog = false
                bulkImportCategory = GameCategoryFilter.WORD_MATCH
            },
            onDismiss = { showCreateVocabChallengeDialog = false },
            onSave = { word, definition, category, activityType, emoji, synonym, antonym, distractors, scrambleHint, keepOpen ->
                viewModel.addWordMatchChallenge(
                    word = word,
                    definition = definition,
                    category = category,
                    createdBy = currentUser.name.ifBlank { "Faculty Instructor" },
                    activityType = activityType.name,
                    pictureEmoji = emoji,
                    synonym = synonym,
                    antonym = antonym,
                    distractors = distractors,
                    scrambleHint = scrambleHint
                )
                statusMsg = "Published '$word' to ${activityType.title}!"
                if (!keepOpen) {
                    showCreateVocabChallengeDialog = false
                }
            }
        )
    }

    editingVocabChallenge?.let { item ->
        VocabularyChallengeEditorDialog(
            initialItem = item,
            onDismiss = { editingVocabChallenge = null },
            onSave = { word, definition, category, activityType, emoji, synonym, antonym, distractors, scrambleHint, _ ->
                viewModel.updateWordMatchChallenge(
                    item.copy(
                        word = word,
                        definition = definition,
                        category = category,
                        activityType = activityType.name,
                        pictureEmoji = emoji,
                        synonym = synonym,
                        antonym = antonym,
                        distractors = distractors,
                        scrambleHint = scrambleHint
                    )
                )
                statusMsg = "Updated '$word' (${activityType.title})!"
                editingVocabChallenge = null
            }
        )
    }

    if (showCreateGrammarPackDialog) {
        GrammarPackEditorDialog(
            initialPack = null,
            onDismiss = { showCreateGrammarPackDialog = false },
            onSave = { title, description, themeStyle, xpReward ->
                val created = viewModel.addGrammarChallengePack(
                    title = title,
                    description = description,
                    themeStyle = themeStyle,
                    xpReward = xpReward,
                    createdBy = currentUser.name.ifBlank { "Faculty Instructor" }
                )
                statusMsg = "Created '${created.title}'! Now add questions inside it."
                selectedGrammarPackId = created.id
                showCreateGrammarPackDialog = false
            }
        )
    }

    editingGrammarPack?.let { pack ->
        GrammarPackEditorDialog(
            initialPack = pack,
            onDismiss = { editingGrammarPack = null },
            onSave = { title, description, themeStyle, xpReward ->
                viewModel.updateGrammarChallengePack(
                    pack.copy(
                        title = title,
                        description = description,
                        themeStyle = themeStyle,
                        xpReward = xpReward
                    )
                )
                statusMsg = "Updated grammar challenge '$title'!"
                editingGrammarPack = null
            }
        )
    }

    grammarPackPendingDelete?.let { pack ->
        val questionCount = grammarChallenges.count { it.packId == pack.id }
        AlertDialog(
            onDismissRequest = { grammarPackPendingDelete = null },
            containerColor = Color.White,
            titleContentColor = PastelTokens.DeepIndigoText,
            textContentColor = PastelTokens.MidVioletText,
            title = { Text("Delete Grammar Challenge?", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
            text = {
                Text(
                    if (questionCount > 0) {
                        "Are you sure you want to delete '${pack.title}' and its $questionCount ${if (questionCount == 1) "question" else "questions"}?"
                    } else {
                        "Are you sure you want to delete '${pack.title}'?"
                    },
                    color = PastelTokens.MidVioletText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteGrammarChallengePack(pack.id)
                        if (selectedGrammarPackId == pack.id) selectedGrammarPackId = null
                        statusMsg = "Deleted grammar challenge '${pack.title}'."
                        grammarPackPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBE123C), contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_delete_grammar_pack_btn")
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { grammarPackPendingDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showCreateGrammarQuestionDialog && activeGrammarPack != null) {
        GrammarQuestionEditorDialog(
            pack = activeGrammarPack,
            initialQuestion = null,
            authorName = currentUser.name.ifBlank { "Faculty Instructor" },
            onOpenBulkImport = {
                showCreateGrammarQuestionDialog = false
                bulkImportCategory = GameCategoryFilter.GRAMMAR_CHALLENGE
            },
            onDismiss = { showCreateGrammarQuestionDialog = false },
            onAddQuestion = { question, options, correctIdx, explanation ->
                viewModel.addGrammarChallenge(
                    question = question,
                    options = options,
                    correctIndex = correctIdx,
                    explanation = explanation,
                    category = activeGrammarPack.themeStyle,
                    createdBy = currentUser.name.ifBlank { "Faculty Instructor" },
                    packId = activeGrammarPack.id
                )
                statusMsg = "Added question to '${activeGrammarPack.title}' & synced to students!"
            },
            onSaveEdit = { _, _, _, _ -> }
        )
    }

    editingGrammarQuestion?.let { question ->
        val owningPack = grammarChallengePacks.firstOrNull { it.id == question.packId } ?: activeGrammarPack
        GrammarQuestionEditorDialog(
            pack = owningPack,
            initialQuestion = question,
            authorName = currentUser.name.ifBlank { "Faculty Instructor" },
            onDismiss = { editingGrammarQuestion = null },
            onAddQuestion = { _, _, _, _ -> },
            onSaveEdit = { qText, options, correctIdx, explanation ->
                viewModel.updateGrammarChallenge(
                    question.copy(
                        question = qText,
                        options = options,
                        correctIndex = correctIdx,
                        explanation = explanation,
                        category = owningPack?.themeStyle ?: question.category
                    )
                )
                statusMsg = "Updated grammar question!"
                editingGrammarQuestion = null
            }
        )
    }

    if (showCreateFastVocabPackDialog) {
        FastVocabPackEditorDialog(
            initialPack = null,
            onDismiss = { showCreateFastVocabPackDialog = false },
            onSave = { title, description, themeStyle, durationSeconds, xpReward ->
                val created = viewModel.addFastVocabularyPack(
                    title = title,
                    description = description,
                    themeStyle = themeStyle,
                    durationSeconds = durationSeconds,
                    xpReward = xpReward,
                    createdBy = currentUser.name.ifBlank { "Faculty Instructor" }
                )
                statusMsg = "Created '${created.title}'! Now add vocabulary questions inside it."
                selectedFastVocabPackId = created.id
                showCreateFastVocabPackDialog = false
            }
        )
    }

    editingFastVocabPack?.let { pack ->
        FastVocabPackEditorDialog(
            initialPack = pack,
            onDismiss = { editingFastVocabPack = null },
            onSave = { title, description, themeStyle, durationSeconds, xpReward ->
                viewModel.updateFastVocabularyPack(
                    pack.copy(
                        title = title,
                        description = description,
                        themeStyle = themeStyle,
                        durationSeconds = durationSeconds,
                        xpReward = xpReward
                    )
                )
                statusMsg = "Updated fast vocabulary challenge '$title'!"
                editingFastVocabPack = null
            }
        )
    }

    fastVocabPackPendingDelete?.let { pack ->
        val questionCount = fastVocabs.count { it.packId == pack.id }
        AlertDialog(
            onDismissRequest = { fastVocabPackPendingDelete = null },
            containerColor = Color.White,
            titleContentColor = PastelTokens.DeepIndigoText,
            textContentColor = PastelTokens.MidVioletText,
            title = { Text("Delete Vocabulary Challenge?", fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText) },
            text = {
                Text(
                    if (questionCount > 0) {
                        "Are you sure you want to delete '${pack.title}' and its $questionCount ${if (questionCount == 1) "question" else "questions"}?"
                    } else {
                        "Are you sure you want to delete '${pack.title}'?"
                    },
                    color = PastelTokens.MidVioletText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteFastVocabularyPack(pack.id)
                        if (selectedFastVocabPackId == pack.id) selectedFastVocabPackId = null
                        statusMsg = "Deleted fast vocabulary challenge '${pack.title}'."
                        fastVocabPackPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBE123C), contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_delete_fast_vocab_pack_btn")
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { fastVocabPackPendingDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showCreateFastVocabQuestionDialog && activeFastVocabPack != null) {
        FastVocabQuestionEditorDialog(
            pack = activeFastVocabPack,
            initialQuestion = null,
            onOpenBulkImport = {
                showCreateFastVocabQuestionDialog = false
                bulkImportCategory = GameCategoryFilter.FAST_VOCABULARY
            },
            onDismiss = { showCreateFastVocabQuestionDialog = false },
            onAddQuestion = { word, prompt, options, correctIdx ->
                viewModel.addFastVocabularyChallenge(
                    word = word,
                    prompt = prompt,
                    options = options,
                    correctIndex = correctIdx,
                    createdBy = currentUser.name.ifBlank { "Faculty Instructor" },
                    packId = activeFastVocabPack.id
                )
                statusMsg = "Added question '$word' to '${activeFastVocabPack.title}' & synced to students!"
            },
            onSaveEdit = { _, _, _, _ -> }
        )
    }

    editingFastVocabQuestion?.let { question ->
        val owningPack = fastVocabPacks.firstOrNull { it.id == question.packId } ?: activeFastVocabPack
        FastVocabQuestionEditorDialog(
            pack = owningPack,
            initialQuestion = question,
            onDismiss = { editingFastVocabQuestion = null },
            onAddQuestion = { _, _, _, _ -> },
            onSaveEdit = { word, prompt, options, correctIdx ->
                viewModel.updateFastVocabularyChallenge(
                    question.copy(
                        word = word,
                        prompt = prompt,
                        options = options,
                        correctIndex = correctIdx
                    )
                )
                statusMsg = "Updated fast vocabulary question '$word'!"
                editingFastVocabQuestion = null
            }
        )
    }
}

// Data class and theme selector for radiant GameItemCards
data class GameCardTheme(
    val borderColor: Color,
    val bgGrad: List<Color>,
    val iconGrad: List<Color>,
    val iconType: String,
    val pillBg: Color,
    val pillBorder: Color,
    val pillText: Color,
    val accentColor: Color
)

fun getGameCardTheme(title: String, tag: String, index: Int): GameCardTheme {
    return when {
        title.equals("Eloquence", ignoreCase = true) || (tag.equals("Communication", ignoreCase = true) && index % 3 == 0) -> {
            GameCardTheme(
                borderColor = PastelTokens.SkyBlue.copy(alpha = 0.45f),
                bgGrad = listOf(PastelTokens.TintBlueBg, PastelTokens.TintBlueEnd.copy(alpha = 0.7f)),
                iconGrad = listOf(Color(0xFF38BDF8), Color(0xFF0A6BE6)),
                iconType = "megaphone",
                pillBg = Color.White.copy(alpha = 0.85f),
                pillBorder = PastelTokens.SkyBlue.copy(alpha = 0.45f),
                pillText = PastelTokens.SkyBlueDeep,
                accentColor = PastelTokens.SkyBlueDeep
            )
        }
        title.equals("Resilience", ignoreCase = true) || tag.equals("Mindset", ignoreCase = true) || (index % 3 == 1) -> {
            GameCardTheme(
                borderColor = PastelTokens.MintGreenDeep.copy(alpha = 0.40f),
                bgGrad = listOf(PastelTokens.TintGreenBg, PastelTokens.TintGreenEnd.copy(alpha = 0.7f)),
                iconGrad = listOf(Color(0xFF34E2A7), Color(0xFF059669)),
                iconType = "mountain",
                pillBg = Color.White.copy(alpha = 0.85f),
                pillBorder = PastelTokens.MintGreenDeep.copy(alpha = 0.40f),
                pillText = Color(0xFF065F46),
                accentColor = Color(0xFF065F46)
            )
        }
        title.equals("Articulation", ignoreCase = true) || (index % 3 == 2) -> {
            GameCardTheme(
                borderColor = PastelTokens.SoftViolet.copy(alpha = 0.55f),
                bgGrad = listOf(PastelTokens.TintLavenderBg, PastelTokens.TintLavenderEnd.copy(alpha = 0.72f)),
                iconGrad = listOf(Color(0xFFA855F7), Color(0xFF6B21E8)),
                iconType = "microphone",
                pillBg = Color.White.copy(alpha = 0.85f),
                pillBorder = PastelTokens.SoftViolet.copy(alpha = 0.55f),
                pillText = PastelTokens.RoyalPurple,
                accentColor = PastelTokens.RoyalPurple
            )
        }
        else -> {
            GameCardTheme(
                borderColor = PastelTokens.SkyBlue.copy(alpha = 0.45f),
                bgGrad = listOf(PastelTokens.TintBlueBg, PastelTokens.TintBlueEnd.copy(alpha = 0.7f)),
                iconGrad = listOf(Color(0xFF38BDF8), Color(0xFF0A6BE6)),
                iconType = "megaphone",
                pillBg = Color.White.copy(alpha = 0.85f),
                pillBorder = PastelTokens.SkyBlue.copy(alpha = 0.45f),
                pillText = PastelTokens.SkyBlueDeep,
                accentColor = PastelTokens.SkyBlueDeep
            )
        }
    }
}

@Composable
fun ChallengeBadgeIcon(iconType: String, modifier: Modifier = Modifier) {
    when (iconType) {
        "megaphone" -> {
            Icon(
                Icons.Filled.Campaign,
                contentDescription = null,
                tint = Color.White,
                modifier = modifier
            )
        }
        "mountain" -> {
            Canvas(modifier = modifier) {
                val w = size.width
                val h = size.height
                // Mountain body (Forest Green)
                val mtnPath = Path().apply {
                    moveTo(w * 0.12f, h * 0.88f)
                    lineTo(w * 0.50f, h * 0.28f)
                    lineTo(w * 0.88f, h * 0.88f)
                    close()
                }
                drawPath(mtnPath, Color(0xFF047857))

                // Left darker shading
                val shadePath = Path().apply {
                    moveTo(w * 0.12f, h * 0.88f)
                    lineTo(w * 0.50f, h * 0.28f)
                    lineTo(w * 0.50f, h * 0.88f)
                    close()
                }
                drawPath(shadePath, Color(0xFF065F46))

                // Snow cap
                val snowPath = Path().apply {
                    moveTo(w * 0.35f, h * 0.52f)
                    lineTo(w * 0.50f, h * 0.28f)
                    lineTo(w * 0.65f, h * 0.52f)
                    lineTo(w * 0.55f, h * 0.46f)
                    lineTo(w * 0.45f, h * 0.50f)
                    close()
                }
                drawPath(snowPath, Color.White)

                // Yellow Flagpole on peak
                drawLine(
                    color = Color(0xFFFEF08A),
                    start = Offset(w * 0.50f, h * 0.30f),
                    end = Offset(w * 0.50f, h * 0.10f),
                    strokeWidth = 2.5.dp.toPx()
                )
                // Yellow triangular flag waving to the right
                val flagPath = Path().apply {
                    moveTo(w * 0.50f, h * 0.10f)
                    lineTo(w * 0.76f, h * 0.18f)
                    lineTo(w * 0.50f, h * 0.26f)
                    close()
                }
                drawPath(flagPath, Color(0xFFFACC15))
            }
        }
        "microphone" -> {
            Icon(
                Icons.Filled.Mic,
                contentDescription = null,
                tint = Color.White,
                modifier = modifier
            )
        }
        else -> {
            Icon(
                Icons.Filled.SportsEsports,
                contentDescription = null,
                tint = Color.White,
                modifier = modifier
            )
        }
    }
}

@Composable
fun GameItemCard(
    title: String,
    subtitle: String,
    tag: String,
    createdBy: String,
    onPlayAudio: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    index: Int = 0
) {
    val theme = getGameCardTheme(title = title, tag = tag, index = index)

    PastelGlassCard(
        shape = RoundedCornerShape(22.dp),
        backgroundBrush = Brush.verticalGradient(theme.bgGrad),
        borderColor = theme.borderColor,
        borderWidth = 1.4.dp,
        elevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("game_item_card_$title")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left 3D Icon Badge
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(theme.iconGrad))
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    ChallengeBadgeIcon(iconType = theme.iconType, modifier = Modifier.size(32.dp))
                }

                // Middle Info Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Category Tag Pill
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = theme.pillBg,
                        border = BorderStroke(1.dp, theme.pillBorder)
                    ) {
                        Text(
                            text = tag,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = theme.pillText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.5.sp,
                        color = PastelTokens.DeepIndigoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = PastelTokens.MidVioletText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )

                    Text(
                        text = "Published by: $createdBy",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = theme.accentColor
                    )
                }

                // Right Actions Column
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onPlayAudio,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.85f))
                                .border(1.dp, theme.borderColor, RoundedCornerShape(10.dp))
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Play Audio",
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFFFE4EC))
                                .border(1.dp, Color(0xFFFB7185).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete",
                                tint = Color(0xFFBE123C),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Bottom: Edit Pill Button
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PastelTokens.RoyalPurple,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { onEdit() }
                            .testTag("edit_pill_btn_$title")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Edit",
                                fontSize = 12.sp,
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

// Universal Edit Challenge Dialog
@Composable
fun GameRewardSettingsCard(
    title: String,
    subtitle: String,
    itemCount: Int,
    defaultXp: Int,
    defaultCoins: Int,
    testTagPrefix: String,
    onApplyToAll: (xp: Int, coins: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var xpInput by remember(defaultXp) { mutableStateOf(defaultXp.toString()) }
    var coinInput by remember(defaultCoins) { mutableStateOf(defaultCoins.toString()) }

    val fieldStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White.copy(alpha = 0.9f),
        focusedBorderColor = PastelTokens.RoyalPurple,
        unfocusedBorderColor = PastelTokens.CardBorderStrong,
        focusedTextColor = PastelTokens.DeepIndigoText,
        unfocusedTextColor = PastelTokens.DeepIndigoText,
        focusedLabelColor = PastelTokens.RoyalPurple,
        unfocusedLabelColor = PastelTokens.MidVioletText,
        cursorColor = PastelTokens.RoyalPurple
    )

    PastelGlassCard(
        shape = RoundedCornerShape(20.dp),
        borderColor = PastelTokens.SoftViolet.copy(alpha = 0.5f),
        modifier = modifier.fillMaxWidth().testTag("${testTagPrefix}_reward_settings_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("🏆", fontSize = 20.sp)
                Column {
                    Text(
                        title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = PastelTokens.DeepIndigoText
                    )
                    Text(
                        subtitle,
                        fontSize = 11.sp,
                        color = PastelTokens.MidVioletText
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = xpInput,
                    onValueChange = { v -> xpInput = v.filter { it.isDigit() }.take(5) },
                    label = { Text("XP Points", color = PastelTokens.MidVioletText) },
                    singleLine = true,
                    textStyle = fieldStyle,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                    ),
                    modifier = Modifier.weight(1f).testTag("${testTagPrefix}_global_xp_input")
                )
                OutlinedTextField(
                    value = coinInput,
                    onValueChange = { v -> coinInput = v.filter { it.isDigit() }.take(5) },
                    label = { Text("Coins", color = PastelTokens.MidVioletText) },
                    singleLine = true,
                    textStyle = fieldStyle,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                    ),
                    modifier = Modifier.weight(1f).testTag("${testTagPrefix}_global_coin_input")
                )
                Button(
                    onClick = {
                        val xp = xpInput.toIntOrNull()?.coerceIn(0, 50000) ?: defaultXp
                        val coins = coinInput.toIntOrNull()?.coerceIn(0, 50000) ?: defaultCoins
                        onApplyToAll(xp, coins)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PastelTokens.RoyalPurple,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    enabled = itemCount > 0,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_apply_rewards_btn")
                ) {
                    Text("Apply All", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun PictureVocabRewardSettingsCard(
    items: List<PictureVocabChallenge>,
    onApplyToAll: (xp: Int, coins: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    GameRewardSettingsCard(
        title = "Picture Vocabulary Rewards",
        subtitle = "Set XP and Coins awarded per correct picture (applies to all ${items.size} items)",
        itemCount = items.size,
        defaultXp = items.firstOrNull()?.xpReward ?: 40,
        defaultCoins = items.firstOrNull()?.coinReward ?: 15,
        testTagPrefix = "picture_vocab",
        onApplyToAll = onApplyToAll,
        modifier = modifier
    )
}

@Composable
fun EditGameChallengeDialog(
    editing: ActiveEditingChallenge,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var f1 by remember { mutableStateOf(editing.field1) }
    var f2 by remember { mutableStateOf(editing.field2) }
    var f3 by remember { mutableStateOf(editing.field3) }
    var f4 by remember { mutableStateOf(editing.field4) }
    var f5 by remember { mutableStateOf(editing.field5) }
    var f6 by remember { mutableStateOf(editing.field6.ifBlank { "40" }) }
    var f7 by remember { mutableStateOf(editing.field7.ifBlank { "15" }) }

    val fieldStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.White,
        unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
        focusedBorderColor = PastelTokens.RoyalPurple,
        unfocusedBorderColor = PastelTokens.CardBorderStrong,
        focusedTextColor = PastelTokens.DeepIndigoText,
        unfocusedTextColor = PastelTokens.DeepIndigoText,
        focusedLabelColor = PastelTokens.RoyalPurple,
        unfocusedLabelColor = PastelTokens.MidVioletText,
        cursorColor = PastelTokens.RoyalPurple
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(editing.category.emoji, fontSize = 24.sp)
                Text("Edit ${editing.category.title} Question", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = PastelTokens.DeepIndigoText)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (editing.category) {
                    GameCategoryFilter.WORD_MATCH -> {
                        OutlinedTextField(value = f1, onValueChange = { f1 = it }, label = { Text("Word", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Definition", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text("Category", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    }
                    GameCategoryFilter.MISSING_LETTERS -> {
                        OutlinedTextField(value = f1, onValueChange = { f1 = it }, label = { Text("Full Word", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Clue / Hint", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text("Category (e.g. Animals, Vegetables, Fruits)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = f6,
                                onValueChange = { v -> f6 = v.filter { it.isDigit() }.take(5) },
                                label = { Text("XP Points", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("edit_missing_letters_xp_input")
                            )
                            OutlinedTextField(
                                value = f7,
                                onValueChange = { v -> f7 = v.filter { it.isDigit() }.take(5) },
                                label = { Text("Coins", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("edit_missing_letters_coin_input")
                            )
                        }
                    }
                    GameCategoryFilter.SENTENCE_BUILDER -> {
                        OutlinedTextField(value = f1, onValueChange = { f1 = it }, label = { Text("Target Sentence", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Grammar Hint", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text("Assamese Translation (অসমীয়া অনুবাদ - optional)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    }
                    GameCategoryFilter.LISTEN_CHOOSE -> {
                        OutlinedTextField(value = f1, onValueChange = { f1 = it }, label = { Text("Audio Script Spoken (TTS)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Question Prompt", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text("Correct Option", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f4, onValueChange = { f4 = it }, label = { Text("Distractor Option 1", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f5, onValueChange = { f5 = it }, label = { Text("Distractor Option 2", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = f6,
                                onValueChange = { v -> f6 = v.filter { it.isDigit() }.take(5) },
                                label = { Text("XP Points", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("edit_listen_choose_xp_input")
                            )
                            OutlinedTextField(
                                value = f7,
                                onValueChange = { v -> f7 = v.filter { it.isDigit() }.take(5) },
                                label = { Text("Coins", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("edit_listen_choose_coin_input")
                            )
                        }
                    }
                    GameCategoryFilter.PRONUNCIATION_BATTLE -> {
                        OutlinedTextField(value = f1, onValueChange = { f1 = it }, label = { Text("Challenge Sentence", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Phoneme Focus", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text("Difficulty (Easy, Medium, Hard)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = f6,
                                onValueChange = { v -> f6 = v.filter { it.isDigit() }.take(5) },
                                label = { Text("XP Points", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("edit_pronunciation_battle_xp_input")
                            )
                            OutlinedTextField(
                                value = f7,
                                onValueChange = { v -> f7 = v.filter { it.isDigit() }.take(5) },
                                label = { Text("Coins", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("edit_pronunciation_battle_coin_input")
                            )
                        }
                    }
                    GameCategoryFilter.FAST_VOCABULARY -> {
                        OutlinedTextField(value = f1, onValueChange = { f1 = it }, label = { Text("Target Word", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Prompt / Meaning", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text("Correct Option", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f4, onValueChange = { f4 = it }, label = { Text("Distractor Option 1", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f5, onValueChange = { f5 = it }, label = { Text("Distractor Option 2", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    }
                    GameCategoryFilter.GRAMMAR_CHALLENGE -> {
                        OutlinedTextField(value = f1, onValueChange = { f1 = it }, label = { Text("Question Sentence with blank ___", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Correct Option", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text("Distractor Option 1", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f4, onValueChange = { f4 = it }, label = { Text("Distractor Option 2", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f5, onValueChange = { f5 = it }, label = { Text("Grammar Rule Explanation", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    }
                    GameCategoryFilter.PICTURE_VOCAB -> {
                        OutlinedTextField(value = f1, onValueChange = { f1 = it }, label = { Text("Target Word (e.g. Telescope)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text("Emoji / Visual (e.g. 🔭)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text("Phonetic Guide (e.g. /ˈtel.ɪ.skəʊp/)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f4, onValueChange = { f4 = it }, label = { Text("Clue / Definition", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = f5, onValueChange = { f5 = it }, label = { Text("Options (comma separated, must include target word)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = f6,
                                onValueChange = { v -> f6 = v.filter { it.isDigit() }.take(4) },
                                label = { Text("XP Reward", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("edit_picture_vocab_xp_input")
                            )
                            OutlinedTextField(
                                value = f7,
                                onValueChange = { v -> f7 = v.filter { it.isDigit() }.take(4) },
                                label = { Text("Coin Reward", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("edit_picture_vocab_coin_input")
                            )
                        }
                    }
                    GameCategoryFilter.ENGLISH_ADVENTURE -> {
                        Text("Manage English Adventure missions directly from the world cards.", color = PastelTokens.MidVioletText)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val extrasSaver = editing.onSaveWithExtras
                    if (extrasSaver != null) {
                        extrasSaver(f1, f2, f3, f4, f5, f6, f7)
                    } else {
                        editing.onSave(f1, f2, f3, f4, f5)
                    }
                    onSaved()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Changes", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}


// -------------------------------------------------------------
// TEACHER SPEAKING REVIEW
// -------------------------------------------------------------
@Composable
fun TeacherSpeakingReview(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val currentSection by viewModel.teacherSpeakingSection.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
    ) {
        // Frosted white top section selector pill bar for Teacher
        Surface(
            color = Color.White.copy(alpha = 0.94f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TeacherSpeakingSection.values().forEach { sec ->
                    val isSel = currentSection == sec
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSel) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                        border = if (isSel) null else BorderStroke(1.dp, PastelTokens.CardBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { viewModel.selectTeacherSpeakingSection(sec) }
                            .testTag("teacher_section_${sec.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(sec.emoji, fontSize = 14.sp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = sec.title,
                                fontSize = 12.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        when (currentSection) {
            TeacherSpeakingSection.SUBMISSIONS -> {
                TeacherSubmissionsGradingView(viewModel = viewModel, modifier = Modifier.weight(1f))
            }
            TeacherSpeakingSection.MANAGE_SPEAKING -> {
                SpeakingAndPhoneticsManagement(
                    viewModel = viewModel,
                    userRole = Role.TEACHER,
                    modifier = Modifier.weight(1f),
                    initialTab = SpeakingManageTab.SPEAKING_PROMPTS
                )
            }
            TeacherSpeakingSection.MANAGE_PHONETICS -> {
                SpeakingAndPhoneticsManagement(
                    viewModel = viewModel,
                    userRole = Role.TEACHER,
                    modifier = Modifier.weight(1f),
                    initialTab = SpeakingManageTab.PHONETICS_DRILLS
                )
            }
            TeacherSpeakingSection.ADVENTURE_WORLDS -> {
                com.example.ui.screens.common.AdventureWorldsManagementList(
                    viewModel = viewModel,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun TeacherSubmissionsGradingView(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val submissions by viewModel.submissions.collectAsState()
    var selectedSubmission by remember { mutableStateOf<StudentSubmission?>(submissions.firstOrNull()) }
    var fluencyScore by remember { mutableFloatStateOf(85f) }
    var grammarScore by remember { mutableFloatStateOf(88f) }
    var pronunciationScore by remember { mutableFloatStateOf(82f) }
    var teacherFeedbackInput by remember { mutableStateOf("Excellent clarity and pace. Keep practicing the sentence rhythm!") }
    var submitToast by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("teacher_speaking_review_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
    ) {
        item {
            SectionHeader("Student Voice Recordings to Grade")
        }

        submitToast?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PastelTokens.TintGreenBg,
                    border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, color = Color(0xFF065F46), fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                }
            }
        }

        // Submission selector list
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(submissions) { sub ->
                    val isSel = selectedSubmission?.id == sub.id
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSel) PastelTokens.RoyalPurple else Color.White.copy(alpha = 0.94f),
                        border = BorderStroke(1.2.dp, if (isSel) PastelTokens.RoyalPurple else PastelTokens.CardBorderStrong),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { selectedSubmission = sub }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(sub.studentAvatar, fontSize = 16.sp)
                            Text(
                                text = sub.studentName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (sub.status == "PENDING") {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(PastelTokens.SunnyOrange))
                            }
                        }
                    }
                }
            }
        }

        selectedSubmission?.let { sub ->
            item {
                PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sub.studentName,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Recorded: ${sub.submittedDate} • ${sub.audioDurationSeconds}s audio",
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { viewModel.speakAudio(sub.studentTranscript) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("play_recording_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Play Recording",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Speech Transcript
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PastelTokens.TintBlueBg,
                            border = BorderStroke(1.dp, PastelTokens.SkyBlue.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Student Audio Transcript:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.SkyBlueDeep)
                                Text("\"${sub.studentTranscript}\"", fontSize = 13.sp, color = PastelTokens.DeepIndigoText)
                            }
                        }

                        // Grading Sliders
                        Text("Teacher Evaluation Criteria:", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PastelTokens.DeepIndigoText)

                        GradingSlider("Fluency & Conversational Flow", fluencyScore) { fluencyScore = it }
                        GradingSlider("Pronunciation Accuracy & Accent", pronunciationScore) { pronunciationScore = it }
                        GradingSlider("Grammar & Lexical Resource", grammarScore) { grammarScore = it }

                        // Quick Feedback Chips
                        Text("Suggested Feedback Templates:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.MidVioletText)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Terrific rhythm!", "Work on voiced TH", "Natural intonation").forEach { chip ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PastelTokens.TintLavenderBg,
                                    border = BorderStroke(1.dp, PastelTokens.SoftViolet.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable { teacherFeedbackInput = "$teacherFeedbackInput $chip" }
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(chip, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.RoyalPurple)
                                    }
                                }
                            }
                        }

                        // Feedback Input
                        OutlinedTextField(
                            value = teacherFeedbackInput,
                            onValueChange = { teacherFeedbackInput = it },
                            label = { Text("Personalized Improvement Feedback", color = PastelTokens.MidVioletText) },
                            textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White.copy(alpha = 0.92f),
                                focusedBorderColor = PastelTokens.RoyalPurple,
                                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                                focusedTextColor = PastelTokens.DeepIndigoText,
                                unfocusedTextColor = PastelTokens.DeepIndigoText,
                                cursorColor = PastelTokens.RoyalPurple
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )

                        val overall = ((fluencyScore + pronunciationScore + grammarScore) / 3).toInt()

                        Button(
                            onClick = {
                                viewModel.repository.gradeSubmission(sub.id, overall, teacherFeedbackInput)
                                submitToast = "Grade of $overall% and feedback sent to ${sub.studentName}!"
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.MintGreenDeep, contentColor = Color.White)
                        ) {
                            Text("Publish Grade ($overall%) & Send to Student", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TEACHER ASSIGNMENTS & LIVE CLASSES
// -------------------------------------------------------------
// -------------------------------------------------------------
// TEACHER MCQ EXAMINATIONS & STUDENT CERTIFICATES
// -------------------------------------------------------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherExamsManagementScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val exams by viewModel.exams.collectAsState()
    val examSubmissions by viewModel.examSubmissions.collectAsState()
    val academicClasses by viewModel.academicClasses.collectAsState()

    var showCreateExamDialog by remember { mutableStateOf(false) }
    var editingExam by remember { mutableStateOf<Exam?>(null) }
    var selectedExamForSubmissions by remember { mutableStateOf<Exam?>(null) }
    var selectedSubmissionForCert by remember { mutableStateOf<ExamSubmission?>(null) }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    var selectedClassFilter by remember { mutableStateOf("All Classes") }
    var selectedExamStatusTab by remember { mutableStateOf("Live") } // "Live", "Scheduled", "Closed"
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        viewModel.refreshExamsFromCloud()
        while (true) {
            delay(1000L)
            currentTimeMillis = System.currentTimeMillis()
        }
    }

    val filteredExams = remember(exams, selectedClassFilter) {
        if (selectedClassFilter == "All Classes") exams
        else exams.filter { it.targetClass == selectedClassFilter || it.targetClass == "All Classes" }
    }

    val liveExams = remember(filteredExams, currentTimeMillis) {
        filteredExams
            .filter { it.isOpenForStudentAt(currentTimeMillis) }
            .sortedWith(
                compareBy<Exam>(
                    { if (it.availableUntilMillis > 0L) 0 else 1 },
                    { if (it.availableUntilMillis > 0L) it.availableUntilMillis else Long.MAX_VALUE }
                )
            )
    }
    val scheduledExams = remember(filteredExams, currentTimeMillis) {
        filteredExams
            .filter { it.isPublished && it.isBeforeStartAt(currentTimeMillis) && !it.isExpiredAt(currentTimeMillis) }
            .sortedBy { it.availableFromMillis }
    }
    val closedExams = remember(filteredExams, currentTimeMillis) {
        filteredExams
            .filter { !it.isPublished || it.isExpiredAt(currentTimeMillis) }
            .sortedByDescending { it.availableUntilMillis }
    }
    val totalLiveCount = remember(exams, currentTimeMillis) {
        exams.count { it.isOpenForStudentAt(currentTimeMillis) }
    }

    LaunchedEffect(scheduledExams.isEmpty(), selectedExamStatusTab) {
        if (selectedExamStatusTab == "Scheduled" && scheduledExams.isEmpty()) {
            selectedExamStatusTab = "Live"
        }
    }

    val displayedExams = when (selectedExamStatusTab) {
        "Closed" -> closedExams
        "Scheduled" -> scheduledExams
        else -> liveExams
    }

    val totalSubmissions = examSubmissions.size
    val totalPassed = examSubmissions.count { it.isPassed }
    val avgScore = if (examSubmissions.isNotEmpty()) examSubmissions.map { it.percentage }.average().toInt() else 0

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        // --- Top Header Card ---
        item {
            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = "Examination Management",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = PastelTokens.DeepIndigoText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Create MCQ & written tests, grade answers & award certs",
                            fontSize = 11.5.sp,
                            color = PastelTokens.MidVioletText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { showCreateExamDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("teacher_create_exam_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Create Exam",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // --- Status Banner if any ---
        toastMsg?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PastelTokens.TintGreenBg,
                    border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, color = Color(0xFF065F46), fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                }
            }
        }

        // --- Stats Row ---
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TeacherExamStatBox(
                    label = "Live Exams",
                    value = "$totalLiveCount",
                    icon = Icons.Rounded.Quiz,
                    color = PastelTokens.MintGreenDeep,
                    modifier = Modifier.weight(1f)
                )
                TeacherExamStatBox(
                    label = "Submissions",
                    value = "$totalSubmissions",
                    icon = Icons.Rounded.People,
                    color = PastelTokens.RoyalPurple,
                    modifier = Modifier.weight(1f)
                )
                TeacherExamStatBox(
                    label = "Certificates",
                    value = "$totalPassed",
                    icon = Icons.Rounded.WorkspacePremium,
                    color = Color(0xFFD97706),
                    modifier = Modifier.weight(1f)
                )
                TeacherExamStatBox(
                    label = "Avg Score",
                    value = "$avgScore%",
                    icon = Icons.Rounded.Speed,
                    color = PastelTokens.MintGreenDeep,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // --- Class Filter Chips ---
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                val targets = listOf("All Classes") + academicClasses
                items(targets) { cls ->
                    val isSel = selectedClassFilter == cls
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedClassFilter = cls },
                        label = {
                            Text(
                                text = cls,
                                fontSize = 12.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.White.copy(alpha = 0.94f),
                            labelColor = PastelTokens.DeepIndigoText,
                            selectedContainerColor = PastelTokens.RoyalPurple,
                            selectedLabelColor = Color.White
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSel,
                            borderColor = PastelTokens.CardBorderStrong,
                            selectedBorderColor = PastelTokens.RoyalPurple
                        )
                    )
                }
            }
        }

        // --- Separate Live vs Closed Exams Switcher ---
        item {
            PastelGlassCard(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exam_status_tabs_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isLiveSelected = selectedExamStatusTab == "Live"
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = if (isLiveSelected) Color(0xFF059669) else Color.White.copy(alpha = 0.72f),
                        border = BorderStroke(
                            1.dp,
                            if (isLiveSelected) Color(0xFF047857) else PastelTokens.CardBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .clickable { selectedExamStatusTab = "Live" }
                            .testTag("teacher_exams_tab_live")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isLiveSelected) Color(0xFFA7F3D0) else Color(0xFF10B981))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Live",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isLiveSelected) Color.White else PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(Modifier.width(5.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isLiveSelected) Color.White.copy(alpha = 0.22f) else PastelTokens.TintGreenBg
                            ) {
                                Text(
                                    text = "${liveExams.size}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isLiveSelected) Color.White else Color(0xFF065F46),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (scheduledExams.isNotEmpty()) {
                        val isSchedSelected = selectedExamStatusTab == "Scheduled"
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = if (isSchedSelected) PastelTokens.SkyBlueDeep else Color.White.copy(alpha = 0.72f),
                            border = BorderStroke(
                                1.dp,
                                if (isSchedSelected) PastelTokens.SkyBlueDeep else PastelTokens.CardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .clickable { selectedExamStatusTab = "Scheduled" }
                                .testTag("teacher_exams_tab_scheduled")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = if (isSchedSelected) Color.White else PastelTokens.SkyBlueDeep,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Soon",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSchedSelected) Color.White else PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isSchedSelected) Color.White.copy(alpha = 0.22f) else PastelTokens.TintBlueBg
                                ) {
                                    Text(
                                        text = "${scheduledExams.size}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSchedSelected) Color.White else PastelTokens.SkyBlueDeep,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    val isClosedSelected = selectedExamStatusTab == "Closed"
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = if (isClosedSelected) Color(0xFFE11D48) else Color.White.copy(alpha = 0.72f),
                        border = BorderStroke(
                            1.dp,
                            if (isClosedSelected) Color(0xFFBE123C) else PastelTokens.CardBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .clickable { selectedExamStatusTab = "Closed" }
                            .testTag("teacher_exams_tab_closed")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (isClosedSelected) Color.White else Color(0xFFBE123C),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Closed",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isClosedSelected) Color.White else PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(Modifier.width(5.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isClosedSelected) Color.White.copy(alpha = 0.22f) else Color(0xFFFFE4EC)
                            ) {
                                Text(
                                    text = "${closedExams.size}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isClosedSelected) Color.White else Color(0xFFBE123C),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (displayedExams.isEmpty()) {
            item {
                PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = when (selectedExamStatusTab) {
                                    "Closed" -> Icons.Rounded.EventBusy
                                    "Scheduled" -> Icons.Rounded.Schedule
                                    else -> Icons.Rounded.Assignment
                                },
                                contentDescription = null,
                                tint = when (selectedExamStatusTab) {
                                    "Closed" -> Color(0xFFBE123C)
                                    "Scheduled" -> PastelTokens.SkyBlueDeep
                                    else -> PastelTokens.RoyalPurple
                                },
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = when (selectedExamStatusTab) {
                                    "Closed" -> "No closed exams for $selectedClassFilter yet."
                                    "Scheduled" -> "No upcoming scheduled exams for $selectedClassFilter."
                                    else -> "No live exams running for $selectedClassFilter right now."
                                },
                                fontSize = 13.sp,
                                color = PastelTokens.MidVioletText,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                            if (selectedExamStatusTab == "Live" && closedExams.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { selectedExamStatusTab = "Closed" },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.6f)),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        "View Closed Exams (${closedExams.size})",
                                        color = Color(0xFFBE123C),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            } else if (selectedExamStatusTab != "Closed") {
                                TextButton(
                                    onClick = { showCreateExamDialog = true },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("+ Create New Exam", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- Exam Cards List (Strictly Separated by Status Tab) ---
        items(displayedExams, key = { it.id }) { exam ->
            val submissionsForThisExam = examSubmissions.filter { it.examId == exam.id }

            PastelGlassCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Category & Class Row + Edit/Delete Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PastelTokens.TintBlueBg,
                                border = BorderStroke(1.dp, PastelTokens.SkyBlue.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.School, contentDescription = null, tint = PastelTokens.SkyBlueDeep, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = "Target: ${exam.targetClass}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.SkyBlueDeep,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PastelTokens.TintLavenderBg,
                                border = BorderStroke(1.dp, PastelTokens.SoftViolet.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = exam.subjectCategory,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.RoyalPurple,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Horizontal Edit & Delete buttons (min 48.dp touch target)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PastelTokens.TintLavenderBg,
                                border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { editingExam = exam }
                                    .testTag("teacher_edit_exam_btn_${exam.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Edit Exam",
                                        tint = PastelTokens.RoyalPurple,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Edit",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.RoyalPurple,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFFFE4EC),
                                border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable {
                                        viewModel.deleteExam(exam.id)
                                        toastMsg = "Deleted exam: ${exam.title}"
                                    }
                                    .testTag("teacher_delete_exam_btn_${exam.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete Exam",
                                        tint = Color(0xFFBE123C),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(exam.title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = PastelTokens.DeepIndigoText)
                    Text(exam.description, fontSize = 12.sp, color = PastelTokens.MidVioletText, maxLines = 2, overflow = TextOverflow.Ellipsis)

                    // Specs Row (Duration, Questions, Total Marks, Pass %)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PastelTokens.BgSoftLavender, RoundedCornerShape(12.dp))
                            .border(1.dp, PastelTokens.CardBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("⏱️ ${exam.durationMinutes}m", fontSize = 11.sp, color = PastelTokens.SkyBlueDeep, fontWeight = FontWeight.Bold)
                        Text("📝 ${exam.questionBreakdownLabel}", fontSize = 11.sp, color = PastelTokens.DeepIndigoText, fontWeight = FontWeight.SemiBold)
                        Text("🎯 ${exam.totalMarks}M", fontSize = 11.sp, color = Color(0xFFB45309), fontWeight = FontWeight.Bold)
                        Text("🏆 ${exam.passingPercentage}%", fontSize = 11.sp, color = Color(0xFF065F46), fontWeight = FontWeight.Bold)
                    }

                    // Student Access Window Status Banner
                    run {
                        val isExpired = exam.isExpiredAt(currentTimeMillis)
                        val isUnpublished = !exam.isPublished
                        val isBeforeStart = exam.isBeforeStartAt(currentTimeMillis)
                        val statusBg = when {
                            isExpired || isUnpublished -> Color(0xFFFFE4EC)
                            isBeforeStart -> PastelTokens.TintBlueBg
                            else -> PastelTokens.TintGreenBg
                        }
                        val statusBorder = when {
                            isExpired || isUnpublished -> Color(0xFFFB7185)
                            isBeforeStart -> PastelTokens.SkyBlue
                            else -> PastelTokens.MintGreenDeep
                        }
                        val statusText = when {
                            isUnpublished -> "🔒 Closed • Unpublished (Hidden from Student Panel)"
                            isExpired -> "🔒 Closed • Ended ${ExamTimeFormatter.formatShortDateTime(exam.availableUntilMillis)}"
                            isBeforeStart && exam.availableUntilMillis > 0L -> "🕒 Scheduled • Auto-publishes ${ExamTimeFormatter.formatShortDateTime(exam.availableFromMillis)} → ${ExamTimeFormatter.formatShortDateTime(exam.availableUntilMillis)}"
                            isBeforeStart -> "🕒 Scheduled • Auto-publishes ${ExamTimeFormatter.formatShortDateTime(exam.availableFromMillis)} (in ${ExamTimeFormatter.formatCountdown(exam.availableFromMillis - currentTimeMillis)})"
                            exam.availableUntilMillis > 0L -> "🟢 Live Window • Closes in ${ExamTimeFormatter.formatCountdown(exam.availableUntilMillis - currentTimeMillis)} (${ExamTimeFormatter.formatTimeOnly(exam.availableUntilMillis)})"
                            exam.hasTimeWindow -> "🟢 Live Since ${ExamTimeFormatter.formatShortDateTime(exam.availableFromMillis)}"
                            else -> "🟢 Live • Always Open to Students"
                        }
                        val statusColor = when {
                            isExpired || isUnpublished -> Color(0xFFBE123C)
                            isBeforeStart -> PastelTokens.SkyBlueDeep
                            else -> Color(0xFF065F46)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = statusBg,
                            border = BorderStroke(1.dp, statusBorder.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Result Declaration Mode & Manual Release Controls (Admin & Teacher)
                    val isAutoMode = exam.autoDeclareResults
                    val isResultsVisible = exam.areResultsVisibleToStudents
                    val resultBg = when {
                        isAutoMode -> PastelTokens.TintCyanBg
                        isResultsVisible -> PastelTokens.TintGreenBg
                        else -> PastelTokens.TintPeachBg
                    }
                    val resultBorder = when {
                        isAutoMode -> PastelTokens.SkyBlue
                        isResultsVisible -> PastelTokens.MintGreenDeep
                        else -> PastelTokens.SunnyOrange
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = resultBg,
                        border = BorderStroke(1.dp, resultBorder.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_exam_result_mode_card_${exam.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = when {
                                        isAutoMode -> "⚡ Instant Auto Results"
                                        isResultsVisible -> "✅ Manual Mode • Results Declared"
                                        else -> "🔒 Manual Mode • Results Held"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isAutoMode -> Color(0xFF0369A1)
                                        isResultsVisible -> Color(0xFF065F46)
                                        else -> Color(0xFF92400E)
                                    }
                                )
                                Text(
                                    text = when {
                                        isAutoMode -> "Students see results immediately after completing exam"
                                        isResultsVisible -> "Students can now view their scores, answers & certificates"
                                        else -> "Hidden from students until Admin or Teacher declares results"
                                    },
                                    fontSize = 10.5.sp,
                                    color = PastelTokens.MidVioletText
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!isAutoMode && !isResultsVisible) {
                                    Button(
                                        onClick = {
                                            viewModel.setExamResultsDeclared(exam.id, true)
                                            toastMsg = "Results declared for '${exam.title}'!"
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.MintGreenDeep, contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("teacher_declare_results_btn_${exam.id}")
                                    ) {
                                        Icon(Icons.Rounded.Campaign, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Declare Results", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                } else if (!isAutoMode && isResultsVisible) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.setExamResultsDeclared(exam.id, false)
                                            toastMsg = "Results hidden for '${exam.title}' until re-declared."
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.2.dp, PastelTokens.SunnyOrange.copy(alpha = 0.7f)),
                                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Color(0xFFB45309)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("teacher_hide_results_btn_${exam.id}")
                                    ) {
                                        Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Hide Results", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        val nextAuto = !isAutoMode
                                        viewModel.setExamResultDeclarationMode(exam.id, nextAuto)
                                        toastMsg = if (nextAuto) {
                                            "Switched '${exam.title}' to Instant Auto Results."
                                        } else {
                                            "Switched '${exam.title}' to Manual Result Declaration."
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = PastelTokens.DeepIndigoText),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("teacher_toggle_result_mode_btn_${exam.id}")
                                ) {
                                    Text(
                                        text = if (isAutoMode) "Switch to Manual" else "Switch to Auto",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Submissions bar & Review Action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Student Submissions: ${submissionsForThisExam.size}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText
                            )
                            val passedForExam = submissionsForThisExam.count { it.isPassed }
                            Text(
                                "$passedForExam / ${submissionsForThisExam.size} Earned Certificate",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (passedForExam > 0) Color(0xFF065F46) else PastelTokens.MidVioletText
                            )
                        }

                        Button(
                            onClick = { selectedExamForSubmissions = exam },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Assessment, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Results & Certs", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }

    // --- Create Exam Dialog (MCQ & Long Answer) ---
    if (showCreateExamDialog) {
        TeacherCreateOrEditExamDialog(
            academicClasses = academicClasses,
            existingExam = null,
            onDismiss = { showCreateExamDialog = false },
            onExamSaved = { savedExam ->
                showCreateExamDialog = false
                val now = System.currentTimeMillis()
                selectedExamStatusTab = when {
                    !savedExam.isPublished || savedExam.isExpiredAt(now) -> "Closed"
                    savedExam.isBeforeStartAt(now) -> "Scheduled"
                    else -> "Live"
                }
                toastMsg = "Published exam '${savedExam.title}' (${savedExam.questionBreakdownLabel}, ${savedExam.durationMinutes} mins)!"
            },
            viewModel = viewModel
        )
    }

    // --- Edit Existing Exam Dialog ---
    editingExam?.let { examToEdit ->
        TeacherCreateOrEditExamDialog(
            academicClasses = academicClasses,
            existingExam = examToEdit,
            onDismiss = { editingExam = null },
            onExamSaved = { updatedExam ->
                editingExam = null
                toastMsg = "Updated exam '${updatedExam.title}'!"
            },
            viewModel = viewModel
        )
    }

    var submissionToGrade by remember { mutableStateOf<Pair<Exam, ExamSubmission>?>(null) }

    // --- Submissions & Results Dialog ---
    selectedExamForSubmissions?.let { selectedExam ->
        val exam = exams.find { it.id == selectedExam.id } ?: selectedExam
        val submissionsForExam = examSubmissions.filter { it.examId == exam.id }

        AlertDialog(
            onDismissRequest = { selectedExamForSubmissions = null },
            containerColor = Color.White,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(exam.title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = PastelTokens.DeepIndigoText)
                    Text("Submissions & Earned Certificates (${submissionsForExam.size})", fontSize = 11.5.sp, color = PastelTokens.MidVioletText)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Result Visibility Banner inside Submissions Dialog
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            exam.autoDeclareResults -> PastelTokens.TintCyanBg
                            exam.areResultsVisibleToStudents -> PastelTokens.TintGreenBg
                            else -> PastelTokens.TintPeachBg
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                exam.autoDeclareResults -> PastelTokens.SkyBlue
                                exam.areResultsVisibleToStudents -> PastelTokens.MintGreenDeep
                                else -> PastelTokens.SunnyOrange
                            }.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = when {
                                    exam.autoDeclareResults -> "⚡ Instant Auto Results Enabled"
                                    exam.areResultsVisibleToStudents -> "✅ Manual Results Declared to Students"
                                    else -> "🔒 Results Held (Hidden from Students)"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!exam.autoDeclareResults && !exam.resultsDeclared) {
                                    Button(
                                        onClick = {
                                            viewModel.setExamResultsDeclared(exam.id, true)
                                            toastMsg = "Results declared for '${exam.title}'!"
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.MintGreenDeep, contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("dialog_declare_results_btn_${exam.id}")
                                    ) {
                                        Text("Declare Results Now", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                } else if (!exam.autoDeclareResults && exam.resultsDeclared) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.setExamResultsDeclared(exam.id, false)
                                            toastMsg = "Results hidden for '${exam.title}'."
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, PastelTokens.SunnyOrange),
                                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Color(0xFFB45309)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("dialog_hide_results_btn_${exam.id}")
                                    ) {
                                        Text("Hide Results", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val nextAuto = !exam.autoDeclareResults
                                        viewModel.setExamResultDeclarationMode(exam.id, nextAuto)
                                        toastMsg = if (nextAuto) {
                                            "Enabled Instant Auto Results for '${exam.title}'."
                                        } else {
                                            "Switched '${exam.title}' to Manual Result Declaration."
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = PastelTokens.RoyalPurple),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("dialog_toggle_result_mode_btn_${exam.id}")
                                ) {
                                    Text(
                                        text = if (exam.autoDeclareResults) "Use Manual" else "Use Instant Auto",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.RoyalPurple
                                    )
                                }
                            }
                        }
                    }

                    if (submissionsForExam.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            Text("No students have submitted this exam yet.", fontSize = 13.sp, color = PastelTokens.MidVioletText)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(submissionsForExam) { sub ->
                            val isPending = sub.gradingStatus == "PENDING_REVIEW"
                            val hasWrittenToReview = exam.hasLongQuestions || sub.writtenAnswers.isNotEmpty()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = PastelTokens.BgSoftLavender.copy(alpha = 0.7f),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isPending -> PastelTokens.SkyBlue
                                        sub.isPassed -> PastelTokens.MintGreenDeep.copy(alpha = 0.6f)
                                        else -> PastelTokens.CardBorderStrong
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(sub.studentAvatar, fontSize = 20.sp)
                                            Column {
                                                Text(sub.studentName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PastelTokens.DeepIndigoText)
                                                Text(
                                                    if (isPending) {
                                                        "Class ${sub.studentClass} • ⏳ Needs Written Grading"
                                                    } else {
                                                        "Class ${sub.studentClass} • Score: ${sub.scoreObtained}/${sub.totalMarks} (${sub.percentage}%) • Grade ${sub.displayGrade}"
                                                    },
                                                    fontSize = 10.5.sp,
                                                    color = if (isPending) PastelTokens.SkyBlueDeep else PastelTokens.MidVioletText
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (hasWrittenToReview) {
                                            Button(
                                                onClick = { submissionToGrade = exam to sub },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isPending) PastelTokens.RoyalPurple else PastelTokens.TintLavenderBg,
                                                    contentColor = if (isPending) Color.White else PastelTokens.RoyalPurple
                                                ),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("teacher_grade_submission_btn_${sub.id}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.RateReview,
                                                    contentDescription = null,
                                                    tint = if (isPending) Color.White else PastelTokens.RoyalPurple,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    if (isPending) "Grade Written" else "Edit Grade",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isPending) Color.White else PastelTokens.RoyalPurple
                                                )
                                            }
                                        }

                                        if (sub.isPassed && !isPending) {
                                            Button(
                                                onClick = { selectedSubmissionForCert = sub },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.SunnyGold),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = Color(0xFF78350F), modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text("Certificate", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                                            }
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
                TextButton(onClick = { selectedExamForSubmissions = null }) {
                    Text("Close", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // --- Teacher Written Answer Grading Dialog ---
    submissionToGrade?.let { (examToGrade, subToGrade) ->
        TeacherGradeWrittenExamDialog(
            exam = examToGrade,
            submission = subToGrade,
            onDismiss = { submissionToGrade = null },
            onSaveGrade = { scoresMap, feedback ->
                val graded = viewModel.gradeExamSubmission(
                    submissionId = subToGrade.id,
                    longAnswerScores = scoresMap,
                    teacherFeedback = feedback
                )
                submissionToGrade = null
                if (graded != null) {
                    toastMsg = "Graded ${graded.studentName}: ${graded.scoreObtained}/${graded.totalMarks} (${graded.percentage}%)"
                }
            }
        )
    }

    // --- Teacher Certificate Preview Dialog with PDF Download ---
    selectedSubmissionForCert?.let { sub ->
        SpeaklyCertificatePreviewDialog(
            initialSubmission = sub,
            allSubmissions = examSubmissions,
            onDismiss = { selectedSubmissionForCert = null },
            onDownloadPdf = { submissionToDownload ->
                CertificatePdfGenerator.generateCertificatePdf(
                    context = context,
                    submission = submissionToDownload,
                    onSuccess = { file ->
                        Toast.makeText(context, "Certificate PDF downloaded to Downloads!", Toast.LENGTH_LONG).show()
                        CertificatePdfGenerator.openOrSharePdf(context, file)
                    },
                    onError = { err ->
                        Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        )
    }
}

// -------------------------------------------------------------
// TEACHER CREATE / EDIT EXAM DIALOG WITH TIME WINDOW & MCQ BUILDER
// -------------------------------------------------------------
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun TeacherCreateOrEditExamDialog(
    academicClasses: List<String>,
    existingExam: Exam? = null,
    onDismiss: () -> Unit,
    onExamSaved: (Exam) -> Unit,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val isEditing = existingExam != null
    var title by remember(existingExam?.id) { mutableStateOf(existingExam?.title ?: "") }
    var description by remember(existingExam?.id) { mutableStateOf(existingExam?.description ?: "") }
    var selectedClass by remember(existingExam?.id) { mutableStateOf(existingExam?.targetClass ?: AcademicClasses.DEFAULT_CLASS) }
    var selectedCategory by remember(existingExam?.id) { mutableStateOf(existingExam?.subjectCategory ?: "English Grammar") }
    var selectedDurationMinutes by remember(existingExam?.id) { mutableIntStateOf(existingExam?.durationMinutes ?: 15) }
    var passingPercentage by remember(existingExam?.id) { mutableIntStateOf(existingExam?.passingPercentage ?: 60) }
    var autoDeclareResults by remember(existingExam?.id) {
        mutableStateOf(existingExam?.autoDeclareResults ?: true)
    }

    // Availability Window State (Auto-publishes at Start Time; optionally auto-hides after End Time)
    val initialNow = remember { System.currentTimeMillis() }
    var useTimeWindow by remember(existingExam?.id) {
        mutableStateOf(existingExam?.hasTimeWindow == true)
    }
    var hasEndTime by remember(existingExam?.id) {
        mutableStateOf(
            if (existingExam != null && existingExam.hasTimeWindow) existingExam.availableUntilMillis > 0L
            else true
        )
    }
    var windowStartMillis by remember(existingExam?.id) {
        mutableLongStateOf(
            if (existingExam != null && existingExam.availableFromMillis > 0L) existingExam.availableFromMillis
            else initialNow
        )
    }
    var windowEndMillis by remember(existingExam?.id) {
        mutableLongStateOf(
            if (existingExam != null && existingExam.availableUntilMillis > 0L) existingExam.availableUntilMillis
            else initialNow + 60 * 60_000L
        )
    }
    var activePickerTarget by remember { mutableStateOf<String?>(null) } // "START" or "END"

    // Dynamic list of questions being composed
    val questionsList = remember(existingExam?.id) {
        mutableStateListOf<ExamQuestion>().apply {
            if (existingExam != null) {
                addAll(existingExam.questions)
            }
        }
    }

    // Excel / CSV Question Import state
    var showExcelImportPanel by remember { mutableStateOf(false) }
    var excelPasteText by remember { mutableStateOf("") }
    var excelImportNotice by remember { mutableStateOf<String?>(null) }
    var excelImportError by remember { mutableStateOf<String?>(null) }

    // Form inputs for adding or editing a single question
    var editingQuestionIndex by remember { mutableStateOf<Int?>(null) }
    var currentQuestionType by remember { mutableStateOf(ExamQuestionType.MCQ) }
    var currentQuestionText by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correctOptIndex by remember { mutableIntStateOf(0) }
    var expectedLongAnswer by remember { mutableStateOf("") }
    var marksForQuestion by remember { mutableIntStateOf(5) }
    var useCustomMarks by remember { mutableStateOf(false) }
    var customMarksText by remember { mutableStateOf("") }
    var questionExplanation by remember { mutableStateOf("") }

    val examExcelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                var resolvedName = "exam_sheet.xlsx"
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            resolvedName = cursor.getString(nameIdx)?.trim().orEmpty().ifBlank { resolvedName }
                        }
                    }
                }
                val result = ExcelExamSheetParser.parseFromUri(context, uri, resolvedName)
                if (result.questions.isNotEmpty()) {
                    questionsList.addAll(result.questions)
                    editingQuestionIndex = null
                    excelImportError = null
                    val skippedSuffix = if (result.skippedRows > 0) " • ${result.skippedRows} skipped" else ""
                    excelImportNotice = "Imported ${result.questions.size} questions (${result.mcqCount} MCQ, ${result.longCount} Written) from ${result.fileName}$skippedSuffix"
                    Toast.makeText(context, "Imported ${result.questions.size} exam questions!", Toast.LENGTH_SHORT).show()
                } else {
                    excelImportNotice = null
                    excelImportError = "No valid questions found in $resolvedName. Check columns: Question, Option A–D, Correct, Marks."
                }
            } catch (e: Exception) {
                excelImportNotice = null
                excelImportError = "Could not read file: ${e.message ?: "invalid Excel/CSV format"}"
            }
        }
    }

    val totalCalculatedMarks = questionsList.sumOf { it.marks }
    val isWindowInvalid = useTimeWindow && hasEndTime && windowEndMillis <= windowStartMillis
    val isScheduledForFuture = useTimeWindow && windowStartMillis > System.currentTimeMillis() + 5_000L

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (isEditing) "✏️" else "📝", fontSize = 20.sp)
                Column {
                    Text(
                        text = if (isEditing) "Edit Examination" else "Create Examination",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = PastelTokens.DeepIndigoText
                    )
                    Text(
                        text = "Add MCQ or Long Written Questions & set schedule",
                        fontSize = 11.5.sp,
                        color = PastelTokens.MutedLavenderText
                    )
                }
            }
        },
        text = {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PastelTokens.DeepIndigoText,
                unfocusedTextColor = PastelTokens.DeepIndigoText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                focusedBorderColor = PastelTokens.RoyalPurple,
                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                focusedLabelColor = PastelTokens.RoyalPurple,
                unfocusedLabelColor = PastelTokens.MidVioletText,
                focusedPlaceholderColor = PastelTokens.MutedLavenderText,
                unfocusedPlaceholderColor = PastelTokens.MutedLavenderText,
                cursorColor = PastelTokens.RoyalPurple
            )
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = PastelTokens.BgSoftLavender,
                labelColor = PastelTokens.DeepIndigoText,
                selectedContainerColor = PastelTokens.RoyalPurple,
                selectedLabelColor = Color.White
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Exam Title
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Exam Title", color = if (title.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    placeholder = { Text("e.g. Class 10 Mid-Term Grammar & Phonetics", color = PastelTokens.MutedLavenderText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exam_dialog_title_input")
                )

                // Description
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Instructions / Description", color = if (description.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                    placeholder = { Text("e.g. Answer all multiple choice questions before time runs out.", color = PastelTokens.MutedLavenderText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )

                // Target Class Selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Target Student Class:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PastelTokens.DeepIndigoText)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (listOf("All Classes") + academicClasses).forEach { cls ->
                            val isSel = selectedClass == cls
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedClass = cls },
                                label = {
                                    Text(
                                        cls,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                    )
                                },
                                colors = chipColors
                            )
                        }
                    }
                }

                // Subject Category
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Subject / Category:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PastelTokens.DeepIndigoText)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "English Grammar",
                            "Phonetics & Pronunciation",
                            "Vocabulary & Idioms",
                            "Spoken English & Fluency"
                        ).forEach { cat ->
                            val isSel = selectedCategory == cat
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedCategory = cat },
                                label = {
                                    Text(
                                        cat,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                    )
                                },
                                colors = chipColors
                            )
                        }
                    }
                }

                // Time Duration Selector (Exam Timer)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Selected Exam Time (Timer):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PastelTokens.DeepIndigoText)
                        Text(
                            "$selectedDurationMinutes Minutes",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = PastelTokens.RoyalPurple
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(5, 10, 15, 20, 30, 45, 60).forEach { mins ->
                            val isSel = selectedDurationMinutes == mins
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedDurationMinutes = mins },
                                label = {
                                    Text(
                                        "$mins Mins",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                    )
                                },
                                colors = chipColors
                            )
                        }
                    }
                }

                // --- Student Access Window (Schedule & Auto-Hide After Time Over) ---
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PastelTokens.TintBlueBg.copy(alpha = 0.65f),
                    border = BorderStroke(
                        1.dp,
                        if (useTimeWindow) PastelTokens.SkyBlueDeep.copy(alpha = 0.6f) else PastelTokens.CardBorderStrong
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Publish & Schedule",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = PastelTokens.SkyBlueDeep
                                )
                                Text(
                                    "Publish right away or auto-publish at a selected time",
                                    fontSize = 10.5.sp,
                                    color = PastelTokens.MidVioletText
                                )
                            }
                        }

                        // Explicit Publish Now vs Save & Schedule mode selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !useTimeWindow,
                                onClick = { useTimeWindow = false },
                                label = {
                                    Text(
                                        "🚀 Publish Now",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (!useTimeWindow) Color.White else PastelTokens.DeepIndigoText
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.White,
                                    labelColor = PastelTokens.DeepIndigoText,
                                    selectedContainerColor = PastelTokens.MintGreenDeep,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("exam_mode_publish_now")
                            )
                            FilterChip(
                                selected = useTimeWindow,
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    useTimeWindow = true
                                    if (windowStartMillis <= now + 60_000L) {
                                        windowStartMillis = now + 60 * 60_000L
                                        windowEndMillis = windowStartMillis + 60 * 60_000L
                                    } else if (windowEndMillis <= windowStartMillis) {
                                        windowEndMillis = windowStartMillis + 60 * 60_000L
                                    }
                                },
                                label = {
                                    Text(
                                        "🕒 Save & Schedule",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (useTimeWindow) Color.White else PastelTokens.DeepIndigoText
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.White,
                                    labelColor = PastelTokens.DeepIndigoText,
                                    selectedContainerColor = PastelTokens.RoyalPurple,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("exam_mode_save_schedule")
                            )
                        }

                        if (!useTimeWindow) {
                            Text(
                                "Exam will publish immediately and stay open for students anytime.",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText
                            )
                        } else {
                            // Quick Auto-Publish Start Time Presets
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "Quick Auto-Publish Time:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PastelTokens.DeepIndigoText
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val tomorrow9Am = remember {
                                        Calendar.getInstance().apply {
                                            add(Calendar.DAY_OF_YEAR, 1)
                                            set(Calendar.HOUR_OF_DAY, 9)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }.timeInMillis
                                    }
                                    listOf(
                                        "+15m" to (System.currentTimeMillis() + 15 * 60_000L),
                                        "+1 Hour" to (System.currentTimeMillis() + 60 * 60_000L),
                                        "+3 Hours" to (System.currentTimeMillis() + 3 * 60 * 60_000L),
                                        "Tomorrow 9 AM" to tomorrow9Am
                                    ).forEach { (label, startMs) ->
                                        val isSel = kotlin.math.abs(windowStartMillis - startMs) < 90_000L
                                        FilterChip(
                                            selected = isSel,
                                            onClick = {
                                                val prevDuration = (windowEndMillis - windowStartMillis).coerceAtLeast(30 * 60_000L)
                                                windowStartMillis = startMs
                                                windowEndMillis = startMs + prevDuration
                                            },
                                            label = {
                                                Text(
                                                    label,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                                )
                                            },
                                            colors = chipColors
                                        )
                                    }
                                }
                            }

                            // Custom Start Time Selector (Auto-Publish Time)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Auto-Publish Date & Time", fontSize = 10.5.sp, color = PastelTokens.MutedLavenderText)
                                        Text(
                                            ExamTimeFormatter.formatShortDateTime(windowStartMillis),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PastelTokens.DeepIndigoText
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(
                                            onClick = {
                                                val now = System.currentTimeMillis()
                                                val prevDuration = (windowEndMillis - windowStartMillis).coerceAtLeast(15 * 60_000L)
                                                windowStartMillis = now
                                                windowEndMillis = now + prevDuration
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("Now", fontSize = 11.sp, color = PastelTokens.MintGreenDeep, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { activePickerTarget = "START" },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text("Pick", fontSize = 11.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            // Optional End Time toggle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Set Closing Time (Auto-Hide)",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PastelTokens.DeepIndigoText
                                    )
                                    Text(
                                        if (hasEndTime) "Exam closes automatically after end time" else "Exam stays open after auto-publishing",
                                        fontSize = 10.sp,
                                        color = PastelTokens.MidVioletText
                                    )
                                }
                                Switch(
                                    checked = hasEndTime,
                                    onCheckedChange = { enabled ->
                                        hasEndTime = enabled
                                        if (enabled && windowEndMillis <= windowStartMillis) {
                                            windowEndMillis = windowStartMillis + 60 * 60_000L
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = PastelTokens.RoyalPurple
                                    ),
                                    modifier = Modifier.testTag("exam_end_time_switch")
                                )
                            }

                            // Custom End Time Selector
                            AnimatedVisibility(visible = hasEndTime) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, if (isWindowInvalid) Color(0xFFDC2626) else PastelTokens.CardBorderStrong),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("End Time (Auto-Hide)", fontSize = 10.5.sp, color = PastelTokens.MutedLavenderText)
                                            Text(
                                                ExamTimeFormatter.formatShortDateTime(windowEndMillis),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFB45309)
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { activePickerTarget = "END" },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text("Pick", fontSize = 11.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            if (isWindowInvalid) {
                                Text(
                                    "⚠️ End time must be after Start time.",
                                    fontSize = 11.sp,
                                    color = Color(0xFFBE123C),
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else if (isScheduledForFuture) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PastelTokens.TintGreenBg,
                                    border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "✓ Automatically publishes to students on ${ExamTimeFormatter.formatShortDateTime(windowStartMillis)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF065F46),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // --- Result Declaration Mode (Instant Auto vs Manual Declaration) ---
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (autoDeclareResults) PastelTokens.TintBlueBg.copy(alpha = 0.5f) else PastelTokens.TintPeachBg.copy(alpha = 0.7f),
                    border = BorderStroke(
                        1.dp,
                        if (autoDeclareResults) PastelTokens.SkyBlueDeep.copy(alpha = 0.5f) else PastelTokens.SunnyGold
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Result Declaration After Exam",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = if (autoDeclareResults) PastelTokens.SkyBlueDeep else Color(0xFF92400E)
                        )
                        Text(
                            text = "Choose whether students see results right after completing the exam or wait for manual declaration.",
                            fontSize = 10.5.sp,
                            color = PastelTokens.MidVioletText
                        )

                        // Option 1: Instant Auto Results
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (autoDeclareResults) Color.White else Color.White.copy(alpha = 0.75f),
                            border = BorderStroke(
                                width = if (autoDeclareResults) 1.5.dp else 1.dp,
                                color = if (autoDeclareResults) PastelTokens.SkyBlueDeep else PastelTokens.CardBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { autoDeclareResults = true }
                                .testTag("exam_result_mode_auto")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = autoDeclareResults,
                                    onClick = { autoDeclareResults = true },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = PastelTokens.SkyBlueDeep,
                                        unselectedColor = PastelTokens.MutedLavenderText
                                    )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "⚡ Instant Auto Results",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText
                                    )
                                    Text(
                                        text = "Automatically declare score & certificate immediately after exam completion.",
                                        fontSize = 10.5.sp,
                                        color = PastelTokens.MidVioletText
                                    )
                                }
                            }
                        }

                        // Option 2: Manual Result Declaration
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (!autoDeclareResults) Color.White else Color.White.copy(alpha = 0.75f),
                            border = BorderStroke(
                                width = if (!autoDeclareResults) 1.5.dp else 1.dp,
                                color = if (!autoDeclareResults) Color(0xFFD97706) else PastelTokens.CardBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { autoDeclareResults = false }
                                .testTag("exam_result_mode_manual")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = !autoDeclareResults,
                                    onClick = { autoDeclareResults = false },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = Color(0xFFD97706),
                                        unselectedColor = PastelTokens.MutedLavenderText
                                    )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "🔒 Manual Result Declaration",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText
                                    )
                                    Text(
                                        text = "Hide marks & certificates after submission until Admin or Teacher clicks Declare Results.",
                                        fontSize = 10.5.sp,
                                        color = PastelTokens.MidVioletText
                                    )
                                }
                            }
                        }
                    }
                }

                // Passing Percentage Selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Passing Score to Earn Certificate:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PastelTokens.DeepIndigoText)
                        Text("$passingPercentage%", fontWeight = FontWeight.ExtraBold, color = PastelTokens.MintGreenDeep, fontSize = 12.sp)
                    }
                    Slider(
                        value = passingPercentage.toFloat().coerceIn(30f, 90f),
                        onValueChange = { passingPercentage = Math.round(it).coerceIn(30, 90) },
                        valueRange = 30f..90f,
                        steps = 5,
                        colors = SliderDefaults.colors(
                            thumbColor = PastelTokens.MintGreenDeep,
                            activeTrackColor = PastelTokens.MintGreenDeep,
                            inactiveTrackColor = PastelTokens.TintGreenBg
                        )
                    )
                }

                HorizontalDivider(color = PastelTokens.CardBorder)

                // --- MCQ Questions Builder Section ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Questions (${questionsList.size} Added)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            "Total Marks: $totalCalculatedMarks",
                            fontSize = 11.sp,
                            color = Color(0xFFB45309),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Quick Helper to load a question pack
                    OutlinedButton(
                        onClick = {
                            val sampleQuestions = when (selectedCategory) {
                                "Phonetics & Pronunciation" -> listOf(
                                    ExamQuestion("sq1", "Which sound does the IPA symbol /ʃ/ represent in English?", listOf("The 'ch' sound in 'chair'", "The 'sh' sound in 'shine'", "The 's' sound in 'sun'", "The 'j' sound in 'jump'"), 1, 5, "/ʃ/ is the voiceless postalveolar fricative."),
                                    ExamQuestion("sq2", "In which word is the letter 'p' silent?", listOf("Pencil", "Psychology", "Purple", "Paper"), 1, 5, "Initial 'p' before 's' in Greek roots is silent."),
                                    ExamQuestion("sq3", "Which word contains the diphthong /eɪ/?", listOf("Play", "See", "Car", "Door"), 0, 5, "'Play' /pleɪ/ features the closing diphthong /eɪ/."),
                                    ExamQuestion("sq4", "Where is stress placed in 'IMPOSSIBLE'?", listOf("First syllable (IM-)", "Second syllable (-POS-)", "Third syllable (-si-)", "Fourth syllable (-ble)"), 1, 5, "Stress falls on second syllable /ɪmˈpɒs.ə.bəl/."),
                                    ExamQuestion("sq5", "Which IPA vowel is the short open front unrounded vowel?", listOf("/æ/ as in 'cat'", "/uː/ as in 'goose'", "/ɑː/ as in 'car'", "/ɔː/ as in 'thought'"), 0, 5, "/æ/ is the short vowel in cat, trap, hat.")
                                )
                                "Vocabulary & Idioms" -> listOf(
                                    ExamQuestion("sq1", "What does 'A piece of cake' signify?", listOf("An expensive meal", "Something very easy to do", "A bakery item", "A sudden surprise"), 1, 5, "Signifies an easy task."),
                                    ExamQuestion("sq2", "Select the synonym of 'PRAGMATIC':", listOf("Idealistic", "Practical", "Careless", "Hesitant"), 1, 5, "Pragmatic means practical."),
                                    ExamQuestion("sq3", "Complete the idiom: 'Beat around the ______'", listOf("table", "bush", "corner", "street"), 1, 5, "'Beat around the bush' means avoiding the main topic."),
                                    ExamQuestion("sq4", "Which word describes someone who speaks many languages?", listOf("Monoglot", "Polyglot", "Diplomat", "Novelist"), 1, 5, "Polyglot speaks multiple languages."),
                                    ExamQuestion("sq5", "Choose the antonym of 'BENEVOLENT':", listOf("Kind", "Generous", "Malevolent", "Sympathetic"), 2, 5, "Malevolent means wishing evil.")
                                )
                                else -> listOf(
                                    ExamQuestion("sq1", "Choose the correct past participle form of the irregular verb 'SWIM':", listOf("Swam", "Swum", "Swimming", "Swimmed"), 1, 5, "Past participle is 'swum' (swim, swam, swum)."),
                                    ExamQuestion("sq2", "Select the correct pronoun: 'Neither of the boys brought ______ lunch.'", listOf("their", "his", "they're", "its"), 1, 5, "'Neither' is grammatically singular and takes 'his'."),
                                    ExamQuestion("sq3", "Identify the passive form: 'She writes insightful essays.'", listOf("Insightful essays are written by her.", "Insightful essays were written by her.", "She has written essays.", "Essays had been written."), 0, 5, "Present simple active becomes 'are written' in passive."),
                                    ExamQuestion("sq4", "Which conjunction expresses condition?", listOf("Although", "Unless", "Because", "Therefore"), 1, 5, "'Unless' means 'if not'."),
                                    ExamQuestion("sq5", "Select the correct sentence with proper subject-verb agreement:", listOf("The flock of sheep were grazing peacefully.", "The flock of sheep was grazing peacefully.", "The flock of sheeps is grazing.", "The flock are grazing."), 1, 5, "Collective noun 'flock' is singular.")
                                )
                            }
                            questionsList.clear()
                            questionsList.addAll(sampleQuestions)
                            editingQuestionIndex = null
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("⚡ Load Sample MCQs", fontSize = 11.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                    }
                }

                // --- Bulk Import Exam Questions via Excel (.xlsx) or CSV ---
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PastelTokens.TintGreenBg.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.TableChart,
                                    contentDescription = null,
                                    tint = Color(0xFF065F46),
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        "Import via Excel / CSV",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color(0xFF065F46)
                                    )
                                    Text(
                                        "Bulk add MCQ & Long Answer questions",
                                        fontSize = 10.sp,
                                        color = PastelTokens.MidVioletText
                                    )
                                }
                            }
                            TextButton(
                                onClick = { showExcelImportPanel = !showExcelImportPanel },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("exam_excel_template_btn"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    if (showExcelImportPanel) "Hide" else "Paste / Format",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.RoyalPurple
                                )
                            }
                        }

                        Button(
                            onClick = { examExcelPickerLauncher.launch("*/*") },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PastelTokens.MintGreenDeep,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("exam_import_excel_btn")
                        ) {
                            Icon(
                                Icons.Rounded.UploadFile,
                                contentDescription = "Upload Excel or CSV file",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Upload Excel (.xlsx) / CSV Sheet",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        if (!excelImportNotice.isNullOrBlank()) {
                            Text(
                                text = "✓ $excelImportNotice",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF065F46)
                            )
                        }
                        if (!excelImportError.isNullOrBlank()) {
                            Text(
                                text = "⚠️ $excelImportError",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFBE123C)
                            )
                        }

                        AnimatedVisibility(visible = showExcelImportPanel) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Columns: Type, Question, Option A, Option B, Option C, Option D, Correct (A-D), Marks, Explanation, Expected Answer",
                                    fontSize = 10.sp,
                                    color = PastelTokens.DeepIndigoText
                                )
                                OutlinedTextField(
                                    value = excelPasteText,
                                    onValueChange = { excelPasteText = it },
                                    label = {
                                        Text(
                                            "Paste Excel / CSV Rows",
                                            color = if (excelPasteText.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            "Type,Question,Option A,Option B,...",
                                            fontSize = 10.5.sp,
                                            color = PastelTokens.MutedLavenderText
                                        )
                                    },
                                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 11.5.sp),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(10.dp),
                                    minLines = 3,
                                    maxLines = 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("exam_excel_paste_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            excelPasteText = ExcelExamSheetParser.getSampleExamCsv()
                                            excelImportError = null
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Load Sample", fontSize = 11.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = {
                                            val result = ExcelExamSheetParser.parseFromText(excelPasteText)
                                            if (result.questions.isNotEmpty()) {
                                                questionsList.addAll(result.questions)
                                                editingQuestionIndex = null
                                                excelImportError = null
                                                val skippedSuffix = if (result.skippedRows > 0) " • ${result.skippedRows} skipped" else ""
                                                excelImportNotice = "Imported ${result.questions.size} questions (${result.mcqCount} MCQ, ${result.longCount} Written)$skippedSuffix"
                                                excelPasteText = ""
                                                showExcelImportPanel = false
                                                Toast.makeText(context, "Imported ${result.questions.size} exam questions!", Toast.LENGTH_SHORT).show()
                                            } else {
                                                excelImportNotice = null
                                                excelImportError = "No valid rows found. Tap 'Load Sample' to check format."
                                            }
                                        },
                                        enabled = excelPasteText.isNotBlank(),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PastelTokens.RoyalPurple,
                                            contentColor = Color.White,
                                            disabledContainerColor = PastelTokens.BgSoftLavender,
                                            disabledContentColor = PastelTokens.MutedLavenderText
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("exam_excel_paste_import_btn")
                                    ) {
                                        Text(
                                            "Import Rows",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (excelPasteText.isNotBlank()) Color.White else PastelTokens.MutedLavenderText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Added Questions List View (with Edit & Remove controls)
                questionsList.forEachIndexed { qIndex, q ->
                    val isBeingEdited = editingQuestionIndex == qIndex
                    val isLongQ = q.questionType == ExamQuestionType.LONG_ANSWER
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isBeingEdited) PastelTokens.TintLavenderBg else PastelTokens.BgSoftLavender.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, if (isBeingEdited) PastelTokens.RoyalPurple else PastelTokens.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isLongQ) PastelTokens.TintLavenderBg else PastelTokens.TintBlueBg
                                    ) {
                                        Text(
                                            text = if (isLongQ) "WRITTEN" else "MCQ",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isLongQ) PastelTokens.RoyalPurple else PastelTokens.SkyBlueDeep,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        "Q${qIndex + 1}: ${q.question}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = PastelTokens.DeepIndigoText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (isLongQ) {
                                        "Long Written Answer Box • ${q.marks} Marks"
                                    } else {
                                        "Correct: Option ${listOf("A", "B", "C", "D").getOrElse(q.correctOptionIndex) { "" }} • ${q.marks} Marks"
                                    },
                                    fontSize = 10.5.sp,
                                    color = if (isLongQ) PastelTokens.RoyalPurple else PastelTokens.MintGreenDeep,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        editingQuestionIndex = qIndex
                                        currentQuestionType = q.questionType
                                        currentQuestionText = q.question
                                        optA = q.options.getOrElse(0) { "" }
                                        optB = q.options.getOrElse(1) { "" }
                                        optC = q.options.getOrElse(2) { "" }
                                        optD = q.options.getOrElse(3) { "" }
                                        correctOptIndex = q.correctOptionIndex
                                        expectedLongAnswer = q.expectedAnswer
                                        marksForQuestion = q.marks
                                        val presetsForType = if (q.questionType == ExamQuestionType.LONG_ANSWER) {
                                            listOf(5, 10, 15, 20)
                                        } else {
                                            listOf(2, 5, 10)
                                        }
                                        if (q.marks in presetsForType) {
                                            useCustomMarks = false
                                            customMarksText = ""
                                        } else {
                                            useCustomMarks = true
                                            customMarksText = q.marks.toString()
                                        }
                                        questionExplanation = q.explanation
                                    }
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit Question", tint = PastelTokens.RoyalPurple, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        if (editingQuestionIndex == qIndex) editingQuestionIndex = null
                                        questionsList.removeAt(qIndex)
                                    }
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color(0xFFBE123C), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Add / Edit Question Sub-Form
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PastelTokens.BgSoftLavender.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (editingQuestionIndex != null) "Editing Question Q${editingQuestionIndex!! + 1}" else "Add a Question",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = PastelTokens.RoyalPurple
                            )
                            if (editingQuestionIndex != null) {
                                TextButton(
                                    onClick = {
                                        editingQuestionIndex = null
                                        currentQuestionText = ""
                                        optA = ""
                                        optB = ""
                                        optC = ""
                                        optD = ""
                                        expectedLongAnswer = ""
                                        questionExplanation = ""
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("Cancel Edit", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                                }
                            }
                        }

                        // Question Type Toggle (MCQ vs Long Written Answer)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Question Format:", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = PastelTokens.DeepIndigoText)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = currentQuestionType == ExamQuestionType.MCQ,
                                    onClick = {
                                        currentQuestionType = ExamQuestionType.MCQ
                                        if (!useCustomMarks && marksForQuestion > 10) marksForQuestion = 5
                                    },
                                    label = {
                                        Text(
                                            "MCQ (Options)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (currentQuestionType == ExamQuestionType.MCQ) Color.White else PastelTokens.DeepIndigoText
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = Color.White,
                                        labelColor = PastelTokens.DeepIndigoText,
                                        selectedContainerColor = PastelTokens.SkyBlueDeep,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("question_type_mcq_chip")
                                )
                                FilterChip(
                                    selected = currentQuestionType == ExamQuestionType.LONG_ANSWER,
                                    onClick = {
                                        currentQuestionType = ExamQuestionType.LONG_ANSWER
                                        if (!useCustomMarks && marksForQuestion < 5) marksForQuestion = 10
                                    },
                                    label = {
                                        Text(
                                            "Long Answer (Box)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (currentQuestionType == ExamQuestionType.LONG_ANSWER) Color.White else PastelTokens.DeepIndigoText
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = Color.White,
                                        labelColor = PastelTokens.DeepIndigoText,
                                        selectedContainerColor = PastelTokens.RoyalPurple,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("question_type_long_chip")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = currentQuestionText,
                            onValueChange = { currentQuestionText = it },
                            placeholder = {
                                Text(
                                    if (currentQuestionType == ExamQuestionType.LONG_ANSWER) {
                                        "Enter essay / long question prompt..."
                                    } else {
                                        "Enter question prompt..."
                                    },
                                    fontSize = 12.sp,
                                    color = PastelTokens.MutedLavenderText
                                )
                            },
                            textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exam_question_prompt_input"),
                            minLines = if (currentQuestionType == ExamQuestionType.LONG_ANSWER) 3 else 2
                        )

                        if (currentQuestionType == ExamQuestionType.MCQ) {
                            OutlinedTextField(
                                value = optA,
                                onValueChange = { optA = it },
                                label = { Text("Option A", color = if (optA.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                                textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = optB,
                                onValueChange = { optB = it },
                                label = { Text("Option B", color = if (optB.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                                textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = optC,
                                onValueChange = { optC = it },
                                label = { Text("Option C", color = if (optC.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                                textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = optD,
                                onValueChange = { optD = it },
                                label = { Text("Option D", color = if (optD.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                                textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            // Correct Option Selector
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Which option is correct?", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = PastelTokens.DeepIndigoText)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("A", "B", "C", "D").forEachIndexed { idx, label ->
                                        val isSel = correctOptIndex == idx
                                        FilterChip(
                                            selected = isSel,
                                            onClick = { correctOptIndex = idx },
                                            label = {
                                                Text(
                                                    label,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = Color.White,
                                                labelColor = PastelTokens.DeepIndigoText,
                                                selectedContainerColor = PastelTokens.MintGreenDeep,
                                                selectedLabelColor = Color.White
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PastelTokens.TintLavenderBg,
                                border = BorderStroke(1.dp, PastelTokens.SoftViolet.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "✍️ Students will see a multi-line Answer Box to type their full written response.",
                                    fontSize = 11.sp,
                                    color = PastelTokens.RoyalPurple,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            OutlinedTextField(
                                value = expectedLongAnswer,
                                onValueChange = { expectedLongAnswer = it },
                                label = { Text("Model / Expected Answer (Optional)", color = if (expectedLongAnswer.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple) },
                                placeholder = {
                                    Text(
                                        "Key points or sample answer for grading & student review...",
                                        fontSize = 11.sp,
                                        color = PastelTokens.MutedLavenderText
                                    )
                                },
                                textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exam_long_expected_answer_input")
                            )
                        }

                        // Marks for this question
                        val markOptions = if (currentQuestionType == ExamQuestionType.LONG_ANSWER) {
                            listOf(5, 10, 15, 20)
                        } else {
                            listOf(2, 5, 10)
                        }
                        val parsedCustomMarks = customMarksText.toIntOrNull()
                        val isCustomMarksValid = !useCustomMarks || (parsedCustomMarks != null && parsedCustomMarks in 1..999)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Marks:", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = PastelTokens.DeepIndigoText)
                                Text(
                                    text = if (isCustomMarksValid) "$marksForQuestion pts" else "Enter valid marks",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCustomMarksValid) PastelTokens.RoyalPurple else Color(0xFFBE123C)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                markOptions.forEach { m ->
                                    val isSel = !useCustomMarks && marksForQuestion == m
                                    FilterChip(
                                        selected = isSel,
                                        onClick = {
                                            useCustomMarks = false
                                            marksForQuestion = m
                                        },
                                        label = {
                                            Text(
                                                "$m pts",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                            )
                                        },
                                        colors = chipColors,
                                        modifier = Modifier.testTag("exam_marks_chip_$m")
                                    )
                                }
                                FilterChip(
                                    selected = useCustomMarks,
                                    onClick = {
                                        useCustomMarks = true
                                        if (customMarksText.isBlank()) {
                                            customMarksText = marksForQuestion.toString()
                                        }
                                    },
                                    label = {
                                        Text(
                                            if (useCustomMarks && parsedCustomMarks != null && parsedCustomMarks in 1..999) {
                                                "Custom ($parsedCustomMarks)"
                                            } else {
                                                "Custom"
                                            },
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (useCustomMarks) Color.White else PastelTokens.DeepIndigoText
                                        )
                                    },
                                    colors = chipColors,
                                    modifier = Modifier.testTag("custom_marks_chip")
                                )
                            }
                            AnimatedVisibility(visible = useCustomMarks) {
                                OutlinedTextField(
                                    value = customMarksText,
                                    onValueChange = { raw ->
                                        val digitsOnly = raw.filter { it.isDigit() }.take(3)
                                        customMarksText = digitsOnly
                                        val parsed = digitsOnly.toIntOrNull()
                                        if (parsed != null && parsed in 1..999) {
                                            marksForQuestion = parsed
                                        }
                                    },
                                    label = {
                                        Text(
                                            "Custom Marks (1–999)",
                                            color = if (isCustomMarksValid) PastelTokens.RoyalPurple else Color(0xFFBE123C)
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            "e.g. 1, 3, 4, 7, 12",
                                            fontSize = 11.sp,
                                            color = PastelTokens.MutedLavenderText
                                        )
                                    },
                                    supportingText = if (!isCustomMarksValid) {
                                        {
                                            Text(
                                                "Enter marks from 1 to 999",
                                                fontSize = 10.5.sp,
                                                color = Color(0xFFBE123C)
                                            )
                                        }
                                    } else null,
                                    isError = !isCustomMarksValid,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = TextStyle(
                                        color = PastelTokens.DeepIndigoText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_marks_input")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = questionExplanation,
                            onValueChange = { questionExplanation = it },
                            label = {
                                Text(
                                    if (currentQuestionType == ExamQuestionType.LONG_ANSWER) {
                                        "Grading Note / Tip (Optional)"
                                    } else {
                                        "Explanation (Optional)"
                                    },
                                    color = if (questionExplanation.isBlank()) PastelTokens.MidVioletText else PastelTokens.RoyalPurple
                                )
                            },
                            placeholder = { Text("Rationale displayed in review", fontSize = 11.sp, color = PastelTokens.MutedLavenderText) },
                            textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        val canAddQuestion = currentQuestionText.isNotBlank() &&
                            isCustomMarksValid &&
                            (currentQuestionType == ExamQuestionType.LONG_ANSWER ||
                                (optA.isNotBlank() && optB.isNotBlank()))

                        Button(
                            onClick = {
                                if (canAddQuestion) {
                                    val editIdx = editingQuestionIndex
                                    val newQuestion = if (currentQuestionType == ExamQuestionType.LONG_ANSWER) {
                                        ExamQuestion(
                                            id = if (editIdx != null) questionsList[editIdx].id else "q_${System.currentTimeMillis()}_${questionsList.size}",
                                            question = currentQuestionText.trim(),
                                            options = emptyList(),
                                            correctOptionIndex = 0,
                                            marks = marksForQuestion,
                                            explanation = questionExplanation.trim(),
                                            questionType = ExamQuestionType.LONG_ANSWER,
                                            expectedAnswer = expectedLongAnswer.trim()
                                        )
                                    } else {
                                        ExamQuestion(
                                            id = if (editIdx != null) questionsList[editIdx].id else "q_${System.currentTimeMillis()}_${questionsList.size}",
                                            question = currentQuestionText.trim(),
                                            options = listOf(
                                                optA.trim(),
                                                optB.trim(),
                                                optC.ifBlank { "None of the above" }.trim(),
                                                optD.ifBlank { "All of the above" }.trim()
                                            ),
                                            correctOptionIndex = correctOptIndex,
                                            marks = marksForQuestion,
                                            explanation = questionExplanation.trim(),
                                            questionType = ExamQuestionType.MCQ,
                                            expectedAnswer = ""
                                        )
                                    }
                                    if (editIdx != null && editIdx in questionsList.indices) {
                                        questionsList[editIdx] = newQuestion
                                        editingQuestionIndex = null
                                    } else {
                                        questionsList.add(newQuestion)
                                    }
                                    currentQuestionText = ""
                                    optA = ""
                                    optB = ""
                                    optC = ""
                                    optD = ""
                                    expectedLongAnswer = ""
                                    questionExplanation = ""
                                }
                            },
                            enabled = canAddQuestion,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PastelTokens.RoyalPurple,
                                contentColor = Color.White,
                                disabledContainerColor = PastelTokens.BgSoftLavender,
                                disabledContentColor = PastelTokens.MutedLavenderText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("add_exam_question_btn")
                        ) {
                            Icon(
                                if (editingQuestionIndex != null) Icons.Rounded.Check else Icons.Filled.Add,
                                contentDescription = null,
                                tint = if (canAddQuestion) Color.White else PastelTokens.MutedLavenderText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = when {
                                    editingQuestionIndex != null -> "Update Question Q${editingQuestionIndex!! + 1}"
                                    currentQuestionType == ExamQuestionType.LONG_ANSWER -> "Add Long Question to Exam"
                                    else -> "Add MCQ Question to Exam"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (canAddQuestion) Color.White else PastelTokens.MutedLavenderText
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && !isWindowInvalid,
                onClick = {
                    val finalQuestions = if (questionsList.isEmpty()) {
                        listOf(
                            ExamQuestion("def_1", "Choose the correct past participle form of 'WRITE':", listOf("Wrote", "Written", "Writing", "Writted"), 1, 5, "Past participle is 'written'."),
                            ExamQuestion("def_2", "Identify the correct preposition: 'She is interested ______ learning French.'", listOf("on", "in", "with", "about"), 1, 5, "Interested takes 'in'."),
                            ExamQuestion("def_3", "Which sentence is grammatically correct?", listOf("Neither he nor I are going.", "Neither he nor I am going.", "Neither he nor I is going.", "Neither him nor me is going."), 1, 5, "In 'neither... nor', the verb agrees with the subject closest to it ('I am')."),
                            ExamQuestion("def_4", "What does 'break the ice' mean?", listOf("To smash frozen water", "To make people feel more comfortable in a social setting", "To stop talking", "To cancel a plan"), 1, 5, "Idiom meaning initiating conversation."),
                            ExamQuestion("def_5", "Select the silent letter in 'SUBTLE':", listOf("s", "b", "t", "l"), 1, 5, "The letter 'b' is silent in subtle.")
                        )
                    } else {
                        questionsList.toList()
                    }

                    val fromMillis = if (useTimeWindow) windowStartMillis else 0L
                    val untilMillis = if (useTimeWindow && hasEndTime) windowEndMillis else 0L
                    val dueLabel = when {
                        isScheduledForFuture && untilMillis == 0L -> "Auto-publishes ${ExamTimeFormatter.formatShortDateTime(fromMillis)}"
                        useTimeWindow && untilMillis > 0L -> "Closes ${ExamTimeFormatter.formatShortDateTime(untilMillis)}"
                        else -> "Always Open"
                    }

                    val saved = if (existingExam != null) {
                        viewModel.updateExam(
                            examId = existingExam.id,
                            title = title,
                            description = description.ifBlank { "Complete all multiple choice questions within the allotted time." },
                            targetClass = selectedClass,
                            subjectCategory = selectedCategory,
                            durationMinutes = selectedDurationMinutes,
                            passingPercentage = passingPercentage,
                            questions = finalQuestions,
                            availableFromMillis = fromMillis,
                            availableUntilMillis = untilMillis,
                            dueDate = dueLabel,
                            autoDeclareResults = autoDeclareResults
                        ) ?: existingExam
                    } else {
                        viewModel.createExam(
                            title = title,
                            description = description.ifBlank { "Complete all multiple choice questions within the allotted time." },
                            targetClass = selectedClass,
                            subjectCategory = selectedCategory,
                            durationMinutes = selectedDurationMinutes,
                            passingPercentage = passingPercentage,
                            questions = finalQuestions,
                            availableFromMillis = fromMillis,
                            availableUntilMillis = untilMillis,
                            dueDate = dueLabel,
                            autoDeclareResults = autoDeclareResults
                        )
                    }
                    if (isScheduledForFuture) {
                        Toast.makeText(
                            context,
                            "Saved & scheduled! Auto-publishes on ${ExamTimeFormatter.formatShortDateTime(fromMillis)}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    onExamSaved(saved)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isScheduledForFuture) PastelTokens.RoyalPurple else PastelTokens.MintGreenDeep,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("exam_dialog_save_btn")
            ) {
                val isBtnEnabled = title.isNotBlank() && !isWindowInvalid
                if (isScheduledForFuture) {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = if (isBtnEnabled) Color.White else PastelTokens.MutedLavenderText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = when {
                        isScheduledForFuture -> "Save & Schedule"
                        isEditing -> "Save Changes ✓"
                        else -> "Publish Exam 🚀"
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (isBtnEnabled) Color.White else PastelTokens.MutedLavenderText
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )

    // Date & Time Picker Modal for Start or End of Student Access Window
    activePickerTarget?.let { target ->
        val initialMillis = if (target == "START") windowStartMillis else windowEndMillis
        ExamScheduleDateTimePickerDialog(
            title = if (target == "START") "Select Exam Start Time" else "Select Exam End Time (Auto-Hide)",
            initialMillis = initialMillis,
            onDismiss = { activePickerTarget = null },
            onConfirm = { pickedMillis ->
                if (target == "START") {
                    windowStartMillis = pickedMillis
                    if (windowEndMillis <= pickedMillis) {
                        windowEndMillis = pickedMillis + 30 * 60_000L
                    }
                } else {
                    windowEndMillis = pickedMillis
                }
                activePickerTarget = null
            }
        )
    }
}

@Composable
private fun TeacherGradeWrittenExamDialog(
    exam: Exam,
    submission: ExamSubmission,
    onDismiss: () -> Unit,
    onSaveGrade: (longAnswerScores: Map<String, Int>, teacherFeedback: String) -> Unit
) {
    val longQuestions = remember(exam.id) {
        exam.questions.filter { it.questionType == ExamQuestionType.LONG_ANSWER }
    }
    val scoresMap = remember(submission.id) {
        mutableStateMapOf<String, Int>().apply {
            longQuestions.forEach { q ->
                put(q.id, submission.longAnswerScores[q.id] ?: 0)
            }
        }
    }
    var teacherFeedback by remember(submission.id) { mutableStateOf(submission.teacherFeedback) }

    val mcqEarned = remember(exam.id, submission.id) {
        exam.questions
            .filter { it.questionType == ExamQuestionType.MCQ }
            .sumOf { q ->
                if (submission.selectedAnswers[q.id] == q.correctOptionIndex) q.marks else 0
            }
    }
    val longEarned = longQuestions.sumOf { q -> scoresMap[q.id] ?: 0 }
    val previewTotal = mcqEarned + longEarned
    val maxTotal = exam.questions.sumOf { it.marks }.let { if (it > 0) it else submission.totalMarks }
    val previewPct = if (maxTotal > 0) (previewTotal * 100) / maxTotal else 0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Column {
                Text("Grade Written Answers", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = PastelTokens.DeepIndigoText)
                Text(
                    "${submission.studentName} • ${exam.title}",
                    fontSize = 11.5.sp,
                    color = PastelTokens.MutedLavenderText
                )
            }
        },
        text = {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PastelTokens.DeepIndigoText,
                unfocusedTextColor = PastelTokens.DeepIndigoText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                focusedBorderColor = PastelTokens.RoyalPurple,
                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                focusedLabelColor = PastelTokens.RoyalPurple,
                unfocusedLabelColor = PastelTokens.MidVioletText,
                focusedPlaceholderColor = PastelTokens.MutedLavenderText,
                unfocusedPlaceholderColor = PastelTokens.MutedLavenderText,
                cursorColor = PastelTokens.RoyalPurple
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PastelTokens.TintBlueBg.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, PastelTokens.SkyBlue.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Projected Final Score", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                            Text(
                                "$previewTotal / $maxTotal ($previewPct%)",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = if (previewPct >= exam.passingPercentage) Color(0xFF065F46) else Color(0xFF92400E)
                            )
                        }
                        if (exam.mcqCount > 0) {
                            Text(
                                "MCQ: $mcqEarned pts",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.SkyBlueDeep
                            )
                        }
                    }
                }

                if (longQuestions.isEmpty()) {
                    Text(
                        "No long-answer questions found in this exam.",
                        fontSize = 12.5.sp,
                        color = PastelTokens.MutedLavenderText
                    )
                } else {
                    longQuestions.forEachIndexed { idx, q ->
                        val studentText = submission.writtenAnswers[q.id].orEmpty()
                        val currentAwarded = scoresMap[q.id] ?: 0
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PastelTokens.BgSoftLavender.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Written Q${idx + 1}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = PastelTokens.RoyalPurple
                                    )
                                    Text(
                                        "Max ${q.marks} Marks",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color(0xFFB45309)
                                    )
                                }
                                Text(q.question, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.DeepIndigoText)

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, PastelTokens.CardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            "Student's Written Answer:",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PastelTokens.SkyBlueDeep
                                        )
                                        Text(
                                            text = studentText.ifBlank { "(No written answer submitted)" },
                                            fontSize = 12.sp,
                                            color = if (studentText.isBlank()) PastelTokens.MutedLavenderText else PastelTokens.DeepIndigoText
                                        )
                                    }
                                }

                                if (q.expectedAnswer.isNotBlank()) {
                                    Text(
                                        text = "Reference Answer: ${q.expectedAnswer}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF065F46),
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Award Marks:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PastelTokens.DeepIndigoText)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { scoresMap[q.id] = (currentAwarded - 1).coerceAtLeast(0) },
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                                        ) {
                                            Text("-", fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                                        }
                                        Text(
                                            "$currentAwarded / ${q.marks}",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp,
                                            color = PastelTokens.MintGreenDeep
                                        )
                                        OutlinedButton(
                                            onClick = { scoresMap[q.id] = (currentAwarded + 1).coerceAtMost(q.marks) },
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                                        ) {
                                            Text("+", fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                                        }
                                        TextButton(
                                            onClick = { scoresMap[q.id] = q.marks },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("Full", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = teacherFeedback,
                    onValueChange = { teacherFeedback = it },
                    label = { Text("Teacher Feedback (Optional)", color = PastelTokens.MidVioletText) },
                    placeholder = { Text("Great explanation and clear sentence structure!", color = PastelTokens.MutedLavenderText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveGrade(scoresMap.toMap(), teacherFeedback) },
                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.MintGreenDeep, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp).testTag("save_teacher_exam_grade_btn")
            ) {
                Text("Save Grade", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamScheduleDateTimePickerDialog(
    title: String,
    initialMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val initCal = remember(initialMillis) {
        Calendar.getInstance().apply { timeInMillis = if (initialMillis > 0L) initialMillis else System.currentTimeMillis() }
    }
    var dayOffset by remember(initialMillis) {
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val initStart = Calendar.getInstance().apply {
            timeInMillis = initCal.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffDays = ((initStart.timeInMillis - todayStart.timeInMillis) / 86_400_000L).toInt().coerceIn(0, 30)
        mutableIntStateOf(diffDays)
    }
    var customDateMillis by remember(initialMillis) { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val timeState = rememberTimePickerState(
        initialHour = initCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = initCal.get(Calendar.MINUTE),
        is24Hour = false
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            border = BorderStroke(1.4.dp, PastelTokens.CardBorderStrong),
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = PastelTokens.DeepIndigoText)

                // Quick Day Selection + Custom Date Picker trigger
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val chipColors = FilterChipDefaults.filterChipColors(
                        containerColor = PastelTokens.BgSoftLavender,
                        labelColor = PastelTokens.DeepIndigoText,
                        selectedContainerColor = PastelTokens.RoyalPurple,
                        selectedLabelColor = Color.White
                    )
                    FilterChip(
                        selected = customDateMillis == null && dayOffset == 0,
                        onClick = { customDateMillis = null; dayOffset = 0 },
                        label = {
                            Text(
                                "Today",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (customDateMillis == null && dayOffset == 0) Color.White else PastelTokens.DeepIndigoText
                            )
                        },
                        colors = chipColors
                    )
                    FilterChip(
                        selected = customDateMillis == null && dayOffset == 1,
                        onClick = { customDateMillis = null; dayOffset = 1 },
                        label = {
                            Text(
                                "Tomorrow",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (customDateMillis == null && dayOffset == 1) Color.White else PastelTokens.DeepIndigoText
                            )
                        },
                        colors = chipColors
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pick Date", fontSize = 11.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                    }
                }

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(
                        state = timeState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = PastelTokens.BgSoftLavender,
                            selectorColor = PastelTokens.RoyalPurple,
                            clockDialSelectedContentColor = Color.White,
                            clockDialUnselectedContentColor = PastelTokens.DeepIndigoText,
                            periodSelectorSelectedContainerColor = PastelTokens.RoyalPurple,
                            periodSelectorSelectedContentColor = Color.White,
                            periodSelectorUnselectedContainerColor = PastelTokens.BgSoftLavender,
                            periodSelectorUnselectedContentColor = PastelTokens.DeepIndigoText,
                            timeSelectorSelectedContainerColor = PastelTokens.TintLavenderBg,
                            timeSelectorSelectedContentColor = PastelTokens.RoyalPurple,
                            timeSelectorUnselectedContainerColor = PastelTokens.BgSoftLavender,
                            timeSelectorUnselectedContentColor = PastelTokens.DeepIndigoText
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val resultCal = Calendar.getInstance()
                            val pickedDate = customDateMillis
                            if (pickedDate != null) {
                                val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                                    timeInMillis = pickedDate
                                }
                                resultCal.set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                resultCal.set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                resultCal.set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            } else {
                                resultCal.add(Calendar.DAY_OF_YEAR, dayOffset)
                            }
                            resultCal.set(Calendar.HOUR_OF_DAY, timeState.hour)
                            resultCal.set(Calendar.MINUTE, timeState.minute)
                            resultCal.set(Calendar.SECOND, 0)
                            resultCal.set(Calendar.MILLISECOND, 0)
                            onConfirm(resultCal.timeInMillis)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Apply Time", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initCal.timeInMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = Color.White),
            confirmButton = {
                TextButton(
                    onClick = {
                        customDateMillis = datePickerState.selectedDateMillis
                        showDatePicker = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("OK", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.MidVioletText)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun TeacherExamStatBox(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    PastelGlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        backgroundBrush = Brush.verticalGradient(
            listOf(Color.White, color.copy(alpha = 0.12f))
        ),
        borderColor = color.copy(alpha = 0.42f),
        borderWidth = 1.2.dp,
        elevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            }
            Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = PastelTokens.DeepIndigoText)
            Text(label, fontSize = 9.5.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}


// -------------------------------------------------------------
// HELPER COMPOSABLES & DIALOGS
// -------------------------------------------------------------
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StudentDetailDialog(
    student: StudentManagementInfo,
    classes: List<String> = AcademicClasses.DEFAULT_CLASSES,
    onDismiss: () -> Unit,
    onAwardXpClick: (() -> Unit)? = null,
    onSendKudosClick: (() -> Unit)? = null,
    onSave: (StudentManagementInfo) -> Unit
) {
    var name by remember { mutableStateOf(student.name) }
    var email by remember { mutableStateOf(student.email) }
    var batch by remember { mutableStateOf(student.batch) }
    var classDropdownExpanded by remember { mutableStateOf(false) }
    var selectedLevel by remember { mutableStateOf(student.level) }
    var notes by remember { mutableStateOf(student.teacherNotes) }
    var isActive by remember { mutableStateOf(student.isActive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(student.avatarEmoji, fontSize = 28.sp)
                Column {
                    Text("Student Profile & Management", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = PastelTokens.DeepIndigoText)
                    Text("ID: ${student.id} • Joined: ${student.joinedDate}", fontSize = 11.sp, color = PastelTokens.MutedLavenderText)
                }
            }
        },
        text = {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PastelTokens.DeepIndigoText,
                unfocusedTextColor = PastelTokens.DeepIndigoText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                focusedBorderColor = PastelTokens.RoyalPurple,
                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                focusedLabelColor = PastelTokens.RoyalPurple,
                unfocusedLabelColor = PastelTokens.MidVioletText,
                cursorColor = PastelTokens.RoyalPurple
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .testTag("student_detail_dialog_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Proficiency Scores Radar", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PastelTokens.DeepIndigoText)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScorePill("Speaking", "${student.speakingScore}%", Modifier.weight(1f))
                        ScorePill("Pronunciation", "${student.pronunciationScore}%", Modifier.weight(1f))
                        ScorePill("Fluency", "${student.fluencyScore}%", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScorePill("Grammar", "${student.grammarScore}%", Modifier.weight(1f))
                        ScorePill("Vocabulary", "${student.vocabularyScore}%", Modifier.weight(1f))
                        ScorePill("Listening", "${student.listeningScore}%", Modifier.weight(1f))
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFEF3C7),
                        border = BorderStroke(1.2.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Student XP Balance",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF92400E)
                                )
                                Text(
                                    "⭐ ${formatAvatarPointsFull(student.xpPoints)} XP",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF78350F)
                                )
                            }
                            if (onAwardXpClick != null) {
                                Button(
                                    onClick = onAwardXpClick,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFD97706),
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("student_detail_add_xp_btn")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add XP", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                }
                            }
                        }
                    }
                }

                if (onSendKudosClick != null) {
                    item {
                        OutlinedButton(
                            onClick = onSendKudosClick,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.2.dp, PastelTokens.RoyalPurple.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PastelTokens.TintLavenderBg,
                                contentColor = PastelTokens.RoyalPurple
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("student_detail_send_kudos_btn")
                        ) {
                            Text(
                                text = "🌟 Send Kudos / Shoutout",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PastelTokens.RoyalPurple
                            )
                        }
                    }
                }

                item {
                    Text("CEFR Learning Level:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PastelTokens.DeepIndigoText)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LearningLevel.values()) { lvl ->
                            val isSel = selectedLevel == lvl
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedLevel = lvl },
                                label = {
                                    Text(
                                        "${lvl.cefr} ${lvl.displayName}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = PastelTokens.BgSoftLavender,
                                    labelColor = PastelTokens.DeepIndigoText,
                                    selectedContainerColor = PastelTokens.RoyalPurple,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name", color = PastelTokens.MidVioletText) },
                        textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address", color = PastelTokens.MidVioletText) },
                        textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Assigned Class", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)

                        val classList = if (classes.isNotEmpty()) classes else AcademicClasses.DEFAULT_CLASSES
                        ExposedDropdownMenuBox(
                            expanded = classDropdownExpanded,
                            onExpandedChange = { classDropdownExpanded = !classDropdownExpanded },
                            modifier = Modifier.fillMaxWidth().testTag("edit_student_class_dropdown_box")
                        ) {
                            OutlinedTextField(
                                value = batch,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Class", color = PastelTokens.MidVioletText) },
                                textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                                leadingIcon = { Icon(Icons.Rounded.School, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = classDropdownExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth().testTag("edit_student_class_field"),
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors
                            )

                            ExposedDropdownMenu(
                                expanded = classDropdownExpanded,
                                onDismissRequest = { classDropdownExpanded = false },
                                modifier = Modifier.background(Color.White)
                            ) {
                                classList.forEach { cls ->
                                    val isSelected = batch == cls
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                cls,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) PastelTokens.RoyalPurple else PastelTokens.DeepIndigoText
                                            )
                                        },
                                        leadingIcon = {
                                            if (isSelected) {
                                                Icon(Icons.Filled.Check, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(16.dp))
                                            }
                                        },
                                        onClick = {
                                            batch = cls
                                            classDropdownExpanded = false
                                        },
                                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                    )
                                }
                            }
                        }

                        if (!batch.trim().equals(student.batch.trim(), ignoreCase = true)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PastelTokens.TintPeachBg,
                                border = BorderStroke(1.dp, PastelTokens.SunnyGold),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("class_change_reset_warning")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.WarningAmber,
                                        contentDescription = "Class change reset warning",
                                        tint = Color(0xFFD97706),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Changing class from ${student.batch} to $batch will reset all student panel progress (XP, coins, streak, CEFR scores, adventure map, games, exams, certificates, and AI chat history).",
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = Color(0xFF92400E),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Teacher Evaluation Notes", color = PastelTokens.MidVioletText) },
                        textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Enrollment Status", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                        Switch(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PastelTokens.RoyalPurple
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        student.copy(
                            name = name,
                            email = email,
                            batch = batch,
                            level = selectedLevel,
                            teacherNotes = notes,
                            isActive = isActive
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save Changes", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun ScorePill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = PastelTokens.TintLavenderBg,
        border = BorderStroke(1.dp, PastelTokens.CardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 9.5.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.Medium)
            Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = PastelTokens.RoyalPurple)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AwardStudentXpDialog(
    student: StudentManagementInfo,
    onDismiss: () -> Unit,
    onConfirmAward: (deltaXp: Int, reason: String) -> Unit
) {
    val presets = remember { listOf(50, 100, 250, 500, 1_000, 5_000, 10_000) }
    var amountText by remember { mutableStateOf("100") }
    var reason by remember { mutableStateOf("") }

    val parsedAmount = amountText.trim().toIntOrNull() ?: 0
    val isValid = parsedAmount in 1..500_000
    val projectedTotal = (student.xpPoints.toLong() + if (isValid) parsedAmount.toLong() else 0L)
        .coerceAtMost(Int.MAX_VALUE.toLong())
        .toInt()

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = PastelTokens.DeepIndigoText,
        unfocusedTextColor = PastelTokens.DeepIndigoText,
        focusedContainerColor = Color.White,
        unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
        focusedBorderColor = Color(0xFFD97706),
        unfocusedBorderColor = PastelTokens.CardBorderStrong,
        focusedLabelColor = Color(0xFFB45309),
        unfocusedLabelColor = PastelTokens.MidVioletText,
        cursorColor = Color(0xFFD97706)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        modifier = Modifier.testTag("award_student_xp_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFEF3C7),
                    border = BorderStroke(1.2.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(student.avatarEmoji, fontSize = 22.sp)
                    }
                }
                Column {
                    Text(
                        "Add XP Points",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = PastelTokens.DeepIndigoText
                    )
                    Text(
                        "${student.name} • ${student.studentClass}",
                        fontSize = 11.5.sp,
                        color = PastelTokens.MidVioletText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live balance preview banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEF3C7),
                    border = BorderStroke(1.2.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "Current XP",
                                fontSize = 10.5.sp,
                                color = Color(0xFF92400E),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "⭐ ${formatAvatarPointsFull(student.xpPoints)}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF78350F)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(18.dp)
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "New Balance",
                                fontSize = 10.5.sp,
                                color = Color(0xFF065F46),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "⭐ ${formatAvatarPointsFull(projectedTotal)}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF047857)
                            )
                        }
                    }
                }

                Text(
                    "Quick Select",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PastelTokens.DeepIndigoText
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    presets.forEach { preset ->
                        val selected = parsedAmount == preset
                        FilterChip(
                            selected = selected,
                            onClick = { amountText = preset.toString() },
                            label = {
                                Text(
                                    "+${formatAvatarPointsFull(preset)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (selected) Color.White else Color(0xFF92400E)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color(0xFFFEF3C7),
                                labelColor = Color(0xFF92400E),
                                selectedContainerColor = Color(0xFFD97706),
                                selectedLabelColor = Color.White
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = Color(0xFFF59E0B).copy(alpha = 0.5f),
                                selectedBorderColor = Color(0xFFB45309)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("award_xp_preset_$preset")
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        amountText = input.filter { it.isDigit() }.take(6)
                    },
                    label = { Text("Custom XP Points", color = PastelTokens.MidVioletText) },
                    placeholder = { Text("Enter 1 – 500,000", color = PastelTokens.MutedLavenderText) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFD97706))
                    },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = amountText.isNotEmpty() && !isValid,
                    supportingText = if (amountText.isNotEmpty() && !isValid) {
                        {
                            Text(
                                "Enter an amount between 1 and 500,000 XP",
                                color = Color(0xFFBE123C),
                                fontSize = 11.sp
                            )
                        }
                    } else null,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("award_xp_amount_input")
                )

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(120) },
                    label = { Text("Reason (optional)", color = PastelTokens.MidVioletText) },
                    placeholder = { Text("e.g., Great speaking practice", color = PastelTokens.MutedLavenderText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("award_xp_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmAward(parsedAmount, reason.trim()) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFD97706),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFFE2E8F0),
                    disabledContentColor = Color(0xFF94A3B8)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_award_xp_btn")
            ) {
                Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (isValid) Color.White else Color(0xFF94A3B8))
                Spacer(Modifier.width(5.dp))
                Text(
                    if (isValid) "Add ${formatAvatarPointsFull(parsedAmount)} XP" else "Add XP",
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isValid) Color.White else Color(0xFF94A3B8)
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun SelectStudentToAddXpDialog(
    students: List<StudentManagementInfo>,
    onDismiss: () -> Unit,
    onStudentSelected: (StudentManagementInfo) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(students, query) {
        val q = query.trim()
        if (q.isBlank()) students
        else students.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.email.contains(q, ignoreCase = true) ||
                it.batch.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        modifier = Modifier.testTag("select_student_for_xp_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFEF3C7),
                    border = BorderStroke(1.2.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(22.dp))
                    }
                }
                Column {
                    Text(
                        "Pick a Student",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = PastelTokens.DeepIndigoText
                    )
                    Text(
                        "Choose any learner to add XP points",
                        fontSize = 11.5.sp,
                        color = PastelTokens.MidVioletText
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search name, email, or class...", fontSize = 12.5.sp, color = PastelTokens.MutedLavenderText) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Color(0xFFD97706)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search", tint = PastelTokens.MidVioletText)
                            }
                        }
                    },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PastelTokens.DeepIndigoText,
                        unfocusedTextColor = PastelTokens.DeepIndigoText,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                        focusedBorderColor = Color(0xFFD97706),
                        unfocusedBorderColor = PastelTokens.CardBorderStrong,
                        cursorColor = Color(0xFFD97706)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("xp_picker_search_input")
                )

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (students.isEmpty()) "No students found yet. Refresh or create an account first." else "No students match \"$query\"",
                            color = PastelTokens.MidVioletText,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { s ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = PastelTokens.BgSoftLavender.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable { onStudentSelected(s) }
                                    .testTag("xp_picker_student_${s.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(s.avatarEmoji, fontSize = 22.sp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = s.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = PastelTokens.DeepIndigoText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = s.studentClass,
                                            fontSize = 11.sp,
                                            color = PastelTokens.MidVioletText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFFFEF3C7),
                                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = "⭐ ${if (s.xpPoints >= 10_000) formatAvatarPointsShort(s.xpPoints) else formatAvatarPointsFull(s.xpPoints)}",
                                            color = Color(0xFF92400E),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

// -------------------------------------------------------------
// MANAGE MISSING LETTERS CATEGORIES DIALOG
// -------------------------------------------------------------
@Composable
fun ManageMissingLettersCategoriesDialog(
    onDismiss: () -> Unit,
    viewModel: MainViewModel
) {
    val categories by viewModel.missingLettersCategories.collectAsState()
    val challenges by viewModel.missingLettersChallenges.collectAsState()
    var newCategoryInput by remember { mutableStateOf("") }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("🏷️", fontSize = 22.sp)
                Text("Manage Categories", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = PastelTokens.DeepIndigoText)
            }
        },
        text = {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PastelTokens.DeepIndigoText,
                unfocusedTextColor = PastelTokens.DeepIndigoText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedBorderColor = PastelTokens.RoyalPurple,
                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                focusedPlaceholderColor = PastelTokens.MutedLavenderText,
                unfocusedPlaceholderColor = PastelTokens.MutedLavenderText,
                cursorColor = PastelTokens.RoyalPurple
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Organize your Missing Letters challenges by category or topic. Deleting a category automatically moves its challenges to 'General'.",
                    fontSize = 12.sp,
                    color = PastelTokens.MidVioletText
                )

                // Add Category Input Box
                Surface(
                    color = PastelTokens.BgSoftLavender.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, PastelTokens.CardBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Add New Category",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newCategoryInput,
                                onValueChange = { newCategoryInput = it },
                                placeholder = { Text("e.g. Science, Space, Food", fontSize = 12.sp, color = PastelTokens.MutedLavenderText) },
                                textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                                colors = fieldColors,
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("new_category_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Button(
                                onClick = {
                                    val trimmed = newCategoryInput.trim()
                                    if (trimmed.isNotBlank()) {
                                        val added = viewModel.addMissingLettersCategory(trimmed)
                                        if (added) {
                                            actionMessage = "Category '$trimmed' added successfully!"
                                            isError = false
                                            newCategoryInput = ""
                                        } else {
                                            actionMessage = "Category '$trimmed' already exists."
                                            isError = true
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PastelTokens.RoyalPurple,
                                    contentColor = Color.White,
                                    disabledContainerColor = PastelTokens.CardBorder,
                                    disabledContentColor = PastelTokens.MutedLavenderText
                                ),
                                enabled = newCategoryInput.isNotBlank(),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("add_category_confirm_button")
                            ) {
                                Text("+ Add", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                actionMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isError) Color(0xFFFFE4EC) else PastelTokens.TintGreenBg,
                        border = BorderStroke(1.dp, if (isError) PastelTokens.SoftCoral else PastelTokens.MintGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            color = if (isError) Color(0xFFBE123C) else Color(0xFF065F46),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Current Categories List
                Text("Existing Categories (${categories.size}):", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PastelTokens.DeepIndigoText)

                categories.forEach { cat ->
                    val count = challenges.count { it.category.equals(cat, ignoreCase = true) }
                    val isGeneral = cat.equals("General", ignoreCase = true)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("category_card_${cat.lowercase()}"),
                        color = Color.White,
                        border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                        shape = RoundedCornerShape(12.dp)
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🏷️", fontSize = 14.sp)
                                Column {
                                    Text(cat, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PastelTokens.DeepIndigoText)
                                    Text("$count challenge${if (count != 1) "s" else ""}", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                                }
                            }

                            if (!isGeneral) {
                                IconButton(
                                    onClick = {
                                        val removed = viewModel.deleteMissingLettersCategory(cat)
                                        if (removed) {
                                            actionMessage = "Deleted '$cat'. Challenges moved to 'General'."
                                            isError = false
                                        }
                                    },
                                    modifier = Modifier.testTag("delete_category_${cat.lowercase()}")
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete $cat",
                                        tint = Color(0xFFBE123C),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = PastelTokens.BgSoftLavender
                                ) {
                                    Text(
                                        "Default",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PastelTokens.RoyalPurple,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp).testTag("close_categories_dialog")
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

// -------------------------------------------------------------
// BULK IMPORT MISSING LETTERS DIALOG
// -------------------------------------------------------------
@Composable
fun BulkImportMissingLettersDialog(
    onDismiss: () -> Unit,
    onImported: (count: Int) -> Unit,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUser.collectAsState()
    val availableCategories by viewModel.missingLettersCategories.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = File Upload (.xlsx/.csv), 1 = Paste Sheet Data
    var selectedDefaultCategory by remember { mutableStateOf(availableCategories.firstOrNull() ?: "General") }
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var rawInputText by remember { mutableStateOf("") }
    var parsedRows by remember { mutableStateOf<List<ParsedMissingLetterRow>>(emptyList()) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessing = true
            errorMessage = null
            successMessage = null
            try {
                var fileName: String? = null
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1) {
                            fileName = cursor.getString(nameIndex)
                        }
                    }
                }
                val resolvedName = fileName ?: uri.lastPathSegment ?: "missing_letters.xlsx"
                selectedFileName = resolvedName

                val rows = ExcelWordSheetParser.parseMissingLettersFromUri(
                    context = context,
                    uri = uri,
                    fileName = resolvedName,
                    defaultCategory = selectedDefaultCategory
                )

                if (rows.isEmpty()) {
                    errorMessage = "No valid word challenges found in '$resolvedName'. Format required: Word, Meaning/Clue Hint, Category"
                    parsedRows = emptyList()
                } else {
                    parsedRows = rows
                    errorMessage = null
                }
            } catch (e: Exception) {
                errorMessage = "Failed to parse file: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                isProcessing = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bulk_import_missing_letters_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PastelTokens.MintGreenDeep),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("📊", fontSize = 18.sp)
                    }
                    Column {
                        Text(
                            text = "Bulk Excel Sheet Import",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            text = "Missing Letters Challenges",
                            fontSize = 11.sp,
                            color = PastelTokens.MintGreenDeep,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = PastelTokens.MidVioletText)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Tab Selector: Upload File vs Paste Sheet Data
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = PastelTokens.BgSoftLavender,
                    contentColor = PastelTokens.RoyalPurple
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                "📁 Upload .xlsx / .csv",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedTab == 0) PastelTokens.RoyalPurple else PastelTokens.MidVioletText
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                "📋 Paste / Template",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedTab == 1) PastelTokens.RoyalPurple else PastelTokens.MidVioletText
                            )
                        }
                    )
                }

                // Default Category Selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Target Category (if unspecified in sheet):", fontSize = 11.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCategories.forEach { cat ->
                            val isSel = selectedDefaultCategory.equals(cat, true)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSel) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedDefaultCategory = cat
                                        if (parsedRows.isNotEmpty()) {
                                            parsedRows = parsedRows.map { row ->
                                                if (row.category.isBlank() || row.category == "General") row.copy(category = cat) else row
                                            }
                                        }
                                    }
                            ) {
                                Text(
                                    text = cat,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                if (selectedTab == 0) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PastelTokens.BgSoftLavender.copy(alpha = 0.65f),
                        border = BorderStroke(1.5.dp, if (selectedFileName != null) PastelTokens.MintGreenDeep else PastelTokens.SoftViolet),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { filePickerLauncher.launch("*/*") }
                            .testTag("choose_excel_file_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(if (selectedFileName != null) "📄" else "📥", fontSize = 32.sp)
                            Text(
                                text = selectedFileName ?: "Tap to Select Excel (.xlsx) or CSV File",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = PastelTokens.DeepIndigoText,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Columns: Word, Meaning/Clue Hint, Category",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { filePickerLauncher.launch("*/*") },
                                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.padding(top = 4.dp).heightIn(min = 48.dp)
                            ) {
                                Text("Browse Device Files", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Paste CSV / Excel rows:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.DeepIndigoText)
                            TextButton(
                                onClick = {
                                    val sample = ExcelWordSheetParser.getSampleMissingLettersCsv()
                                    rawInputText = sample
                                    parsedRows = ExcelWordSheetParser.parseMissingLettersFromText(sample, selectedDefaultCategory)
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("load_sample_template_button")
                            ) {
                                Text("💡 Load Sample Template", fontSize = 11.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedTextField(
                            value = rawInputText,
                            onValueChange = {
                                rawInputText = it
                                if (it.isNotBlank()) {
                                    parsedRows = ExcelWordSheetParser.parseMissingLettersFromText(it, selectedDefaultCategory)
                                }
                            },
                            placeholder = {
                                Text(
                                    "Word,Meaning / Clue Hint,Category\nELEPHANT,The largest land animal,Animals\nBROCCOLI,Green cabbage vegetable,Vegetables",
                                    fontSize = 11.sp,
                                    color = PastelTokens.MutedLavenderText
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = PastelTokens.DeepIndigoText,
                                unfocusedTextColor = PastelTokens.DeepIndigoText,
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                                focusedBorderColor = PastelTokens.RoyalPurple,
                                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                                cursorColor = PastelTokens.RoyalPurple
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .testTag("paste_excel_text_field"),
                            textStyle = TextStyle(fontSize = 12.sp, color = PastelTokens.DeepIndigoText)
                        )
                    }
                }

                if (isProcessing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = PastelTokens.RoyalPurple)
                        Spacer(Modifier.width(8.dp))
                        Text("Parsing spreadsheet rows...", fontSize = 12.sp, color = PastelTokens.MidVioletText)
                    }
                }

                errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFFE4EC),
                        border = BorderStroke(1.dp, PastelTokens.SoftCoral),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚠️ $err",
                            color = Color(0xFFBE123C),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                successMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PastelTokens.TintGreenBg,
                        border = BorderStroke(1.dp, PastelTokens.MintGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "✅ $msg",
                            color = Color(0xFF065F46),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (parsedRows.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Previewing ${parsedRows.size} Challenges:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(0xFF065F46)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PastelTokens.TintGreenBg
                            ) {
                                Text(
                                    "${parsedRows.size} ready",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF065F46),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PastelTokens.BgSoftLavender.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, PastelTokens.CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(parsedRows) { idx, row ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, PastelTokens.CardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        "${idx + 1}. ${row.word}",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.sp,
                                                        color = PastelTokens.DeepIndigoText
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = PastelTokens.TintLavenderBg
                                                    ) {
                                                        Text(
                                                            row.category,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = PastelTokens.RoyalPurple,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    row.hint,
                                                    fontSize = 11.sp,
                                                    color = PastelTokens.MidVioletText,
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedRows.isNotEmpty()) {
                        val author = currentUser.name.ifBlank { "Faculty Instructor" }
                        val rowsToImport = parsedRows.map { Triple(it.word, it.hint, it.category) }
                        val count = viewModel.bulkImportMissingLetters(rowsToImport, author)
                        successMessage = "Successfully imported $count challenges!"
                        onImported(count)
                    }
                },
                enabled = parsedRows.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.MintGreenDeep,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("execute_bulk_import_button")
            ) {
                Text(
                    text = if (parsedRows.isNotEmpty()) "Import All (${parsedRows.size}) 🚀" else "Import Challenges",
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

// -------------------------------------------------------------
// BULK IMPORT SENTENCE BUILDER EXCEL DIALOG
// -------------------------------------------------------------
@Composable
fun BulkImportSentenceBuilderDialog(
    onDismiss: () -> Unit,
    onImported: (count: Int) -> Unit,
    viewModel: MainViewModel,
    targetPackId: String = "sb_pack_easy",
    targetPackTitle: String = "Easy Challenge"
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUser.collectAsState()
    val allPacks by viewModel.sentenceBuilderPacks.collectAsState()
    var selectedPackId by remember(targetPackId, allPacks) {
        mutableStateOf(
            allPacks.firstOrNull { it.id == targetPackId }?.id
                ?: allPacks.firstOrNull()?.id
                ?: targetPackId
        )
    }
    val selectedPackTitle = remember(selectedPackId, allPacks, targetPackTitle) {
        allPacks.firstOrNull { it.id == selectedPackId }?.title ?: targetPackTitle
    }

    val hintPresets = listOf("Assemble syntax", "Daily Speaking", "Present Simple", "Past Simple", "Question Form")
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = File Upload (.xlsx/.csv), 1 = Paste / Template
    var defaultHint by remember { mutableStateOf("Assemble syntax") }
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var rawInputText by remember { mutableStateOf("") }
    var parsedRows by remember { mutableStateOf<List<ParsedSentenceBuilderRow>>(emptyList()) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessing = true
            errorMessage = null
            successMessage = null
            try {
                var fileName: String? = null
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1) {
                            fileName = cursor.getString(nameIndex)
                        }
                    }
                }
                val resolvedName = fileName ?: uri.lastPathSegment ?: "sentences.xlsx"
                selectedFileName = resolvedName

                val rows = ExcelWordSheetParser.parseSentenceBuildersFromUri(
                    context = context,
                    uri = uri,
                    fileName = resolvedName,
                    defaultHint = defaultHint
                )

                if (rows.isEmpty()) {
                    errorMessage = "No valid sentences found in '$resolvedName'. Expected columns: Target Sentence, Grammar Hint, Assamese Translation (optional)."
                    parsedRows = emptyList()
                } else {
                    parsedRows = rows
                    errorMessage = null
                }
            } catch (e: Exception) {
                errorMessage = "Failed to parse spreadsheet: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                isProcessing = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bulk_import_sentence_builder_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PastelTokens.MintGreenDeep),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("📊", fontSize = 18.sp)
                    }
                    Column {
                        Text(
                            text = "Bulk Sentence Excel Import",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            text = "Into: $selectedPackTitle",
                            fontSize = 11.sp,
                            color = PastelTokens.MintGreenDeep,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = PastelTokens.MidVioletText)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = PastelTokens.BgSoftLavender,
                    contentColor = PastelTokens.RoyalPurple
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                "📁 Upload .xlsx / .csv",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedTab == 0) PastelTokens.RoyalPurple else PastelTokens.MidVioletText
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                "📋 Paste / Template",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedTab == 1) PastelTokens.RoyalPurple else PastelTokens.MidVioletText
                            )
                        }
                    )
                }

                if (allPacks.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Import into Sentence Challenge Pack:", fontSize = 11.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allPacks.forEach { pack ->
                                val isSel = selectedPackId == pack.id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedPackId = pack.id }
                                ) {
                                    Text(
                                        text = pack.title,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Default Hint (if unspecified in sheet):", fontSize = 11.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        hintPresets.forEach { preset ->
                            val isSel = defaultHint.equals(preset, true)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSel) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        defaultHint = preset
                                        if (parsedRows.isNotEmpty() && selectedTab == 1 && rawInputText.isNotBlank()) {
                                            parsedRows = ExcelWordSheetParser.parseSentenceBuildersFromText(rawInputText, preset)
                                        }
                                    }
                            ) {
                                Text(
                                    text = preset,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                if (selectedTab == 0) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PastelTokens.BgSoftLavender.copy(alpha = 0.65f),
                        border = BorderStroke(1.5.dp, if (selectedFileName != null) PastelTokens.MintGreenDeep else PastelTokens.SoftViolet),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { filePickerLauncher.launch("*/*") }
                            .testTag("choose_sentence_excel_file_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(if (selectedFileName != null) "📄" else "📥", fontSize = 32.sp)
                            Text(
                                text = selectedFileName ?: "Tap to Select Excel (.xlsx) or CSV File",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = PastelTokens.DeepIndigoText,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Columns: Target Sentence, Grammar Hint, Assamese Translation",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { filePickerLauncher.launch("*/*") },
                                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.padding(top = 4.dp).heightIn(min = 48.dp)
                            ) {
                                Text("Browse Device Files", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Paste CSV / Excel rows:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.DeepIndigoText)
                            TextButton(
                                onClick = {
                                    val sample = ExcelWordSheetParser.getSampleSentenceBuilderCsv()
                                    rawInputText = sample
                                    parsedRows = ExcelWordSheetParser.parseSentenceBuildersFromText(sample, defaultHint)
                                    errorMessage = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("load_sentence_sample_template_button")
                            ) {
                                Text("💡 Load Sample Template", fontSize = 11.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedTextField(
                            value = rawInputText,
                            onValueChange = {
                                rawInputText = it
                                errorMessage = null
                                parsedRows = if (it.isNotBlank()) {
                                    ExcelWordSheetParser.parseSentenceBuildersFromText(it, defaultHint)
                                } else {
                                    emptyList()
                                }
                            },
                            placeholder = {
                                Text(
                                    "Target Sentence,Grammar Hint,Assamese Translation\nShe speaks English fluently.,Present Simple,তাই সাৱলীলভাৱে ইংৰাজী কয়।\nCould you repeat that slowly?,Polite Request,",
                                    fontSize = 11.sp,
                                    color = PastelTokens.MutedLavenderText
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = PastelTokens.DeepIndigoText,
                                unfocusedTextColor = PastelTokens.DeepIndigoText,
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                                focusedBorderColor = PastelTokens.RoyalPurple,
                                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                                cursorColor = PastelTokens.RoyalPurple
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .testTag("paste_sentence_excel_text_field"),
                            textStyle = TextStyle(fontSize = 12.sp, color = PastelTokens.DeepIndigoText)
                        )
                    }
                }

                if (isProcessing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = PastelTokens.RoyalPurple)
                        Spacer(Modifier.width(8.dp))
                        Text("Parsing spreadsheet sentences...", fontSize = 12.sp, color = PastelTokens.MidVioletText)
                    }
                }

                errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFFE4EC),
                        border = BorderStroke(1.dp, PastelTokens.SoftCoral),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚠️ $err",
                            color = Color(0xFFBE123C),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                successMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PastelTokens.TintGreenBg,
                        border = BorderStroke(1.dp, PastelTokens.MintGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "✅ $msg",
                            color = Color(0xFF065F46),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (parsedRows.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Previewing ${parsedRows.size} Sentences:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(0xFF065F46)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PastelTokens.TintGreenBg
                            ) {
                                Text(
                                    "${parsedRows.size} ready",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF065F46),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PastelTokens.BgSoftLavender.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, PastelTokens.CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(parsedRows) { idx, row ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, PastelTokens.CardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                "${idx + 1}. ${row.targetSentence}",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.5.sp,
                                                color = PastelTokens.DeepIndigoText
                                            )
                                            Text(
                                                text = "Hint: ${row.hint}" + if (row.assameseTranslation.isNotBlank()) " • ${row.assameseTranslation}" else "",
                                                fontSize = 11.sp,
                                                color = PastelTokens.MidVioletText,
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
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedRows.isNotEmpty()) {
                        val author = currentUser.name.ifBlank { "Faculty Instructor" }
                        val rowsToImport = parsedRows.map {
                            Triple(it.targetSentence, it.hint, it.assameseTranslation)
                        }
                        val count = viewModel.bulkImportSentenceBuilders(rowsToImport, author, selectedPackId)
                        successMessage = "Successfully imported $count sentences!"
                        onImported(count)
                    }
                },
                enabled = parsedRows.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.MintGreenDeep,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("execute_sentence_bulk_import_button")
            ) {
                Text(
                    text = if (parsedRows.isNotEmpty()) "Import All (${parsedRows.size}) 🚀" else "Import Sentences",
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

// -------------------------------------------------------------
// CREATE / EDIT SENTENCE BUILDER CHALLENGE PACK DIALOG
// -------------------------------------------------------------
@Composable
fun SentencePackEditorDialog(
    initialPack: SentenceBuilderPack?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, difficulty: String, xpReward: Int) -> Unit
) {
    val difficulties = listOf("Easy" to 40, "Medium" to 60, "Hard" to 100)
    var title by remember { mutableStateOf(initialPack?.title ?: "") }
    var description by remember { mutableStateOf(initialPack?.description ?: "") }
    var difficulty by remember { mutableStateOf(initialPack?.difficulty ?: "Easy") }
    var xpText by remember { mutableStateOf((initialPack?.xpReward ?: 40).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🏗️", fontSize = 22.sp)
                Text(
                    if (initialPack == null) "Create Sentence Challenge" else "Edit Sentence Challenge",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = PastelTokens.DeepIndigoText
                )
            }
        },
        text = {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PastelTokens.DeepIndigoText,
                unfocusedTextColor = PastelTokens.DeepIndigoText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                focusedBorderColor = PastelTokens.RoyalPurple,
                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                focusedLabelColor = PastelTokens.RoyalPurple,
                unfocusedLabelColor = PastelTokens.MidVioletText,
                cursorColor = PastelTokens.RoyalPurple
            )
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = PastelTokens.BgSoftLavender,
                labelColor = PastelTokens.DeepIndigoText,
                selectedContainerColor = PastelTokens.RoyalPurple,
                selectedLabelColor = Color.White
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Challenge Name (e.g. Easy Challenge, Daily Verbs)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sentence_pack_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (e.g. Build simple and short sentences.)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sentence_pack_desc_input")
                )

                Text("Difficulty Level:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    difficulties.forEach { (level, defaultXp) ->
                        val isSel = difficulty.equals(level, ignoreCase = true)
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                difficulty = level
                                if (initialPack == null || xpText == "40" || xpText == "60" || xpText == "100") {
                                    xpText = defaultXp.toString()
                                }
                            },
                            label = {
                                val stars = when (level) {
                                    "Hard" -> "⭐⭐⭐"
                                    "Medium" -> "⭐⭐"
                                    else -> "⭐"
                                }
                                Text(
                                    "$stars $level",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                )
                            },
                            colors = chipColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = xpText,
                    onValueChange = { input -> xpText = input.filter { it.isDigit() } },
                    label = { Text("XP Reward per Sentence (e.g. 40, 60, 100)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val xp = (xpText.toIntOrNull() ?: 40).coerceIn(10, 500)
                    onSave(
                        title.trim().ifBlank { "$difficulty Challenge" },
                        description.trim().ifBlank { "Build grammatically correct sentences." },
                        difficulty,
                        xp
                    )
                },
                enabled = title.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("save_sentence_pack_btn")
            ) {
                Text(
                    if (initialPack == null) "Create Challenge 🚀" else "Save Changes",
                    fontWeight = FontWeight.Bold,
                    color = if (title.trim().isNotEmpty()) Color.White else PastelTokens.MutedLavenderText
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
// CREATE / EDIT GRAMMAR CHALLENGE PACK DIALOG
// -------------------------------------------------------------
@Composable
fun GrammarPackEditorDialog(
    initialPack: GrammarChallengePack?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, themeStyle: String, xpReward: Int) -> Unit
) {
    val themes = listOf(
        "Tenses" to "📘",
        "Narration" to "💬",
        "Determiners" to "🔤",
        "Prepositions" to "🧩"
    )
    var title by remember { mutableStateOf(initialPack?.title ?: "") }
    var description by remember { mutableStateOf(initialPack?.description ?: "") }
    var themeStyle by remember { mutableStateOf(initialPack?.themeStyle ?: "Tenses") }
    var xpText by remember { mutableStateOf((initialPack?.xpReward ?: 40).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("⚡", fontSize = 22.sp)
                Text(
                    if (initialPack == null) "Create Grammar Challenge" else "Edit Grammar Challenge",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = PastelTokens.DeepIndigoText
                )
            }
        },
        text = {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PastelTokens.DeepIndigoText,
                unfocusedTextColor = PastelTokens.DeepIndigoText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                focusedBorderColor = PastelTokens.RoyalPurple,
                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                focusedLabelColor = PastelTokens.RoyalPurple,
                unfocusedLabelColor = PastelTokens.MidVioletText,
                cursorColor = PastelTokens.RoyalPurple
            )
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = PastelTokens.BgSoftLavender,
                labelColor = PastelTokens.DeepIndigoText,
                selectedContainerColor = PastelTokens.RoyalPurple,
                selectedLabelColor = Color.White
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Challenge Title (e.g. Voice Challenge)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grammar_pack_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (e.g. Practice Active and Passive Voice.)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grammar_pack_desc_input")
                )

                Text("Card Theme Style:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    themes.forEach { (styleName, iconEmoji) ->
                        val isSel = themeStyle.equals(styleName, ignoreCase = true)
                        FilterChip(
                            selected = isSel,
                            onClick = { themeStyle = styleName },
                            label = {
                                Text(
                                    "$iconEmoji $styleName",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                )
                            },
                            colors = chipColors
                        )
                    }
                }

                OutlinedTextField(
                    value = xpText,
                    onValueChange = { input -> xpText = input.filter { it.isDigit() } },
                    label = { Text("Challenge XP Reward (e.g. 40, 60)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val xp = (xpText.toIntOrNull() ?: 40).coerceIn(10, 500)
                    onSave(
                        title.trim().ifBlank { "$themeStyle Challenge" },
                        description.trim().ifBlank { "Test your grammar skills with fun quizzes!" },
                        themeStyle,
                        xp
                    )
                },
                enabled = title.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("save_grammar_pack_btn")
            ) {
                Text(
                    if (initialPack == null) "Create Challenge 🚀" else "Save Changes",
                    fontWeight = FontWeight.Bold,
                    color = if (title.trim().isNotEmpty()) Color.White else PastelTokens.MutedLavenderText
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
// CREATE / EDIT GRAMMAR QUESTION INSIDE A CHALLENGE PACK
// -------------------------------------------------------------
@Composable
fun GrammarQuestionEditorDialog(
    pack: GrammarChallengePack?,
    initialQuestion: GrammarChallengeQuestion?,
    authorName: String,
    onOpenBulkImport: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onAddQuestion: (question: String, options: List<String>, correctIndex: Int, explanation: String) -> Unit,
    onSaveEdit: (question: String, options: List<String>, correctIndex: Int, explanation: String) -> Unit
) {
    val isEditing = initialQuestion != null
    var questionText by remember { mutableStateOf(initialQuestion?.question ?: "") }
    var opt1 by remember { mutableStateOf(initialQuestion?.options?.getOrNull(0) ?: "") }
    var opt2 by remember { mutableStateOf(initialQuestion?.options?.getOrNull(1) ?: "") }
    var opt3 by remember { mutableStateOf(initialQuestion?.options?.getOrNull(2) ?: "") }
    var opt4 by remember { mutableStateOf(initialQuestion?.options?.getOrNull(3) ?: "") }
    var correctIndex by remember { mutableIntStateOf((initialQuestion?.correctIndex ?: 0).coerceIn(0, 3)) }
    var explanation by remember { mutableStateOf(initialQuestion?.explanation ?: "") }
    var addedCount by remember { mutableIntStateOf(0) }

    fun buildValidPayload(): Triple<List<String>, Int, String>? {
        val raw = listOf(opt1.trim(), opt2.trim(), opt3.trim(), opt4.trim())
        val indexedNonBlank = raw.mapIndexedNotNull { idx, value ->
            if (value.isNotBlank()) idx to value else null
        }
        if (questionText.isBlank() || indexedNonBlank.size < 2) return null
        val mappedCorrect = indexedNonBlank.indexOfFirst { it.first == correctIndex }.let {
            if (it >= 0) it else 0
        }
        val cleanOptions = indexedNonBlank.map { it.second }
        val cleanRule = explanation.trim().ifBlank { "Standard grammatical syntax rule." }
        return Triple(cleanOptions, mappedCorrect, cleanRule)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isEditing) "Edit Grammar Question" else "Add Question to ${pack?.title ?: "Challenge"}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = PastelTokens.DeepIndigoText
                )
                if (!isEditing && addedCount > 0) {
                    Text(
                        text = "✓ $addedCount ${if (addedCount == 1) "question" else "questions"} added so far",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PastelTokens.MintGreenDeep
                    )
                }
            }
        },
        text = {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PastelTokens.DeepIndigoText,
                unfocusedTextColor = PastelTokens.DeepIndigoText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                focusedBorderColor = PastelTokens.RoyalPurple,
                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                focusedLabelColor = PastelTokens.RoyalPurple,
                unfocusedLabelColor = PastelTokens.MidVioletText,
                cursorColor = PastelTokens.RoyalPurple
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (!isEditing && onOpenBulkImport != null) {
                    BulkExcelInlineCallout(
                        title = "Bulk Grammar Excel Import",
                        subtitle = "Upload .xlsx / .csv questions into ${pack?.title ?: "this pack"}",
                        testTag = "grammar_dialog_open_bulk_import_btn",
                        onClick = onOpenBulkImport
                    )
                }
                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it },
                    label = { Text("Question Prompt (with ___ blank)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grammar_question_prompt_input")
                )
                OutlinedTextField(
                    value = opt1,
                    onValueChange = { opt1 = it },
                    label = { Text("Option A", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opt2,
                    onValueChange = { opt2 = it },
                    label = { Text("Option B", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opt3,
                    onValueChange = { opt3 = it },
                    label = { Text("Option C (optional)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opt4,
                    onValueChange = { opt4 = it },
                    label = { Text("Option D (optional)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Select Correct Answer:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val labels = listOf("A", "B", "C", "D")
                    labels.forEachIndexed { idx, letter ->
                        FilterChip(
                            selected = correctIndex == idx,
                            onClick = { correctIndex = idx },
                            label = {
                                Text(
                                    letter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (correctIndex == idx) Color.White else PastelTokens.DeepIndigoText
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = PastelTokens.BgSoftLavender,
                                labelColor = PastelTokens.DeepIndigoText,
                                selectedContainerColor = PastelTokens.MintGreenDeep,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = { Text("Grammar Explanation / Rule", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val payload = buildValidPayload()
            Button(
                onClick = {
                    if (isEditing && payload != null) {
                        onSaveEdit(questionText.trim(), payload.first, payload.second, payload.third)
                    } else if (!isEditing && payload != null) {
                        onAddQuestion(questionText.trim(), payload.first, payload.second, payload.third)
                        onDismiss()
                    } else if (!isEditing && addedCount > 0 && questionText.isBlank()) {
                        onDismiss()
                    }
                },
                enabled = payload != null || (!isEditing && addedCount > 0 && questionText.isBlank()),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("save_grammar_question_btn")
            ) {
                val canSubmit = payload != null || (!isEditing && addedCount > 0 && questionText.isBlank())
                Text(
                    when {
                        isEditing -> "Save Changes"
                        addedCount > 0 && questionText.isBlank() -> "Done ✓"
                        else -> "Publish Question 🚀"
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (canSubmit) Color.White else PastelTokens.MutedLavenderText
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isEditing) {
                    val payload = buildValidPayload()
                    OutlinedButton(
                        onClick = {
                            if (payload != null) {
                                onAddQuestion(questionText.trim(), payload.first, payload.second, payload.third)
                                questionText = ""
                                opt1 = ""
                                opt2 = ""
                                opt3 = ""
                                opt4 = ""
                                explanation = ""
                                correctIndex = 0
                                addedCount++
                            }
                        },
                        enabled = payload != null,
                        border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("save_and_add_another_grammar_btn")
                    ) {
                        Text("+ Add Another", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (addedCount > 0) "Close" else "Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    )
}

// -------------------------------------------------------------
// CREATE / EDIT FAST VOCABULARY CHALLENGE PACK DIALOG
// -------------------------------------------------------------
@Composable
fun FastVocabPackEditorDialog(
    initialPack: FastVocabularyPack?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, themeStyle: String, durationSeconds: Int, xpReward: Int) -> Unit
) {
    val themes = listOf(
        "Easy" to "🍏",
        "Medium" to "📖",
        "Hard" to "🏆",
        "Mixed" to "🔤"
    )
    var title by remember { mutableStateOf(initialPack?.title ?: "") }
    var description by remember { mutableStateOf(initialPack?.description ?: "") }
    var themeStyle by remember { mutableStateOf(initialPack?.themeStyle ?: "Easy") }
    var durationText by remember { mutableStateOf((initialPack?.durationSeconds ?: 60).toString()) }
    var xpText by remember { mutableStateOf((initialPack?.xpReward ?: 40).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("⚡", fontSize = 22.sp)
                Text(
                    if (initialPack == null) "Create Vocabulary Challenge" else "Edit Vocabulary Challenge",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = PastelTokens.DeepIndigoText
                )
            }
        },
        text = {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PastelTokens.DeepIndigoText,
                unfocusedTextColor = PastelTokens.DeepIndigoText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                focusedBorderColor = PastelTokens.RoyalPurple,
                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                focusedLabelColor = PastelTokens.RoyalPurple,
                unfocusedLabelColor = PastelTokens.MidVioletText,
                cursorColor = PastelTokens.RoyalPurple
            )
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = PastelTokens.BgSoftLavender,
                labelColor = PastelTokens.DeepIndigoText,
                selectedContainerColor = PastelTokens.RoyalPurple,
                selectedLabelColor = Color.White
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Challenge Title (e.g. Easy, Idioms Blitz)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fast_vocab_pack_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (e.g. Everyday core vocabulary)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fast_vocab_pack_desc_input")
                )

                Text("Card Color & Artwork Style:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    themes.forEach { (styleName, iconEmoji) ->
                        val isSel = themeStyle.equals(styleName, ignoreCase = true)
                        FilterChip(
                            selected = isSel,
                            onClick = { themeStyle = styleName },
                            label = {
                                Text(
                                    "$iconEmoji $styleName",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                                )
                            },
                            colors = chipColors
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { input -> durationText = input.filter { it.isDigit() } },
                        label = { Text("Time (sec)", color = PastelTokens.MidVioletText) },
                        textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = xpText,
                        onValueChange = { input -> xpText = input.filter { it.isDigit() } },
                        label = { Text("XP Reward", color = PastelTokens.MidVioletText) },
                        textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val secs = (durationText.toIntOrNull() ?: 60).coerceIn(15, 300)
                    val xp = (xpText.toIntOrNull() ?: 40).coerceIn(10, 500)
                    onSave(
                        title.trim().ifBlank { themeStyle },
                        description.trim().ifBlank { "Think fast & pick the right meaning!" },
                        themeStyle,
                        secs,
                        xp
                    )
                },
                enabled = title.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("save_fast_vocab_pack_btn")
            ) {
                Text(
                    if (initialPack == null) "Create Challenge 🚀" else "Save Changes",
                    fontWeight = FontWeight.Bold,
                    color = if (title.trim().isNotEmpty()) Color.White else PastelTokens.MutedLavenderText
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
// CREATE / EDIT FAST VOCABULARY QUESTION INSIDE A CHALLENGE PACK
// -------------------------------------------------------------
@Composable
fun FastVocabQuestionEditorDialog(
    pack: FastVocabularyPack?,
    initialQuestion: FastVocabularyChallenge?,
    onOpenBulkImport: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onAddQuestion: (word: String, prompt: String, options: List<String>, correctIndex: Int) -> Unit,
    onSaveEdit: (word: String, prompt: String, options: List<String>, correctIndex: Int) -> Unit
) {
    val isEditing = initialQuestion != null
    var wordText by remember { mutableStateOf(initialQuestion?.word ?: "") }
    var promptText by remember { mutableStateOf(initialQuestion?.prompt ?: "") }
    var opt1 by remember { mutableStateOf(initialQuestion?.options?.getOrNull(0) ?: "") }
    var opt2 by remember { mutableStateOf(initialQuestion?.options?.getOrNull(1) ?: "") }
    var opt3 by remember { mutableStateOf(initialQuestion?.options?.getOrNull(2) ?: "") }
    var opt4 by remember { mutableStateOf(initialQuestion?.options?.getOrNull(3) ?: "") }
    var correctIndex by remember { mutableIntStateOf((initialQuestion?.correctIndex ?: 0).coerceIn(0, 3)) }
    var addedCount by remember { mutableIntStateOf(0) }

    fun buildValidPayload(): Triple<String, List<String>, Int>? {
        val raw = listOf(opt1.trim(), opt2.trim(), opt3.trim(), opt4.trim())
        val indexedNonBlank = raw.mapIndexedNotNull { idx, value ->
            if (value.isNotBlank()) idx to value else null
        }
        if (wordText.isBlank() || indexedNonBlank.size < 2) return null
        val mappedCorrect = indexedNonBlank.indexOfFirst { it.first == correctIndex }.let {
            if (it >= 0) it else 0
        }
        val cleanPrompt = promptText.trim().ifBlank { "Choose the closest meaning for '${wordText.trim()}':" }
        return Triple(cleanPrompt, indexedNonBlank.map { it.second }, mappedCorrect)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isEditing) "Edit Vocabulary Question" else "Add Question to ${pack?.title ?: "Challenge"}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = PastelTokens.DeepIndigoText
                )
                if (!isEditing && addedCount > 0) {
                    Text(
                        text = "✓ $addedCount ${if (addedCount == 1) "question" else "questions"} added so far",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PastelTokens.MintGreenDeep
                    )
                }
            }
        },
        text = {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PastelTokens.DeepIndigoText,
                unfocusedTextColor = PastelTokens.DeepIndigoText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                focusedBorderColor = PastelTokens.RoyalPurple,
                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                focusedLabelColor = PastelTokens.RoyalPurple,
                unfocusedLabelColor = PastelTokens.MidVioletText,
                cursorColor = PastelTokens.RoyalPurple
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (!isEditing && onOpenBulkImport != null) {
                    BulkExcelInlineCallout(
                        title = "Bulk Fast Vocabulary Excel Import",
                        subtitle = "Upload .xlsx / .csv words into ${pack?.title ?: "this pack"}",
                        testTag = "fast_vocab_dialog_open_bulk_import_btn",
                        onClick = onOpenBulkImport
                    )
                }
                OutlinedTextField(
                    value = wordText,
                    onValueChange = { wordText = it },
                    label = { Text("Target Word (e.g. Radiant)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fast_vocab_word_input")
                )
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    label = { Text("Question Prompt (optional)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fast_vocab_prompt_input")
                )
                OutlinedTextField(
                    value = opt1,
                    onValueChange = { opt1 = it },
                    label = { Text("Option A", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opt2,
                    onValueChange = { opt2 = it },
                    label = { Text("Option B", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opt3,
                    onValueChange = { opt3 = it },
                    label = { Text("Option C (optional)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opt4,
                    onValueChange = { opt4 = it },
                    label = { Text("Option D (optional)", color = PastelTokens.MidVioletText) },
                    textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Select Correct Answer:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val labels = listOf("A", "B", "C", "D")
                    labels.forEachIndexed { idx, letter ->
                        FilterChip(
                            selected = correctIndex == idx,
                            onClick = { correctIndex = idx },
                            label = {
                                Text(
                                    letter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (correctIndex == idx) Color.White else PastelTokens.DeepIndigoText
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = PastelTokens.BgSoftLavender,
                                labelColor = PastelTokens.DeepIndigoText,
                                selectedContainerColor = PastelTokens.MintGreenDeep,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            val payload = buildValidPayload()
            Button(
                onClick = {
                    if (isEditing && payload != null) {
                        onSaveEdit(wordText.trim(), payload.first, payload.second, payload.third)
                    } else if (!isEditing && payload != null) {
                        onAddQuestion(wordText.trim(), payload.first, payload.second, payload.third)
                        onDismiss()
                    } else if (!isEditing && addedCount > 0 && wordText.isBlank()) {
                        onDismiss()
                    }
                },
                enabled = payload != null || (!isEditing && addedCount > 0 && wordText.isBlank()),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = PastelTokens.BgSoftLavender,
                    disabledContentColor = PastelTokens.MutedLavenderText
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("save_fast_vocab_question_btn")
            ) {
                val canSubmit = payload != null || (!isEditing && addedCount > 0 && wordText.isBlank())
                Text(
                    when {
                        isEditing -> "Save Changes"
                        addedCount > 0 && wordText.isBlank() -> "Done ✓"
                        else -> "Publish Question 🚀"
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (canSubmit) Color.White else PastelTokens.MutedLavenderText
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isEditing) {
                    val payload = buildValidPayload()
                    OutlinedButton(
                        onClick = {
                            if (payload != null) {
                                onAddQuestion(wordText.trim(), payload.first, payload.second, payload.third)
                                wordText = ""
                                promptText = ""
                                opt1 = ""
                                opt2 = ""
                                opt3 = ""
                                opt4 = ""
                                correctIndex = 0
                                addedCount++
                            }
                        },
                        enabled = payload != null,
                        border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("save_and_add_another_fast_vocab_btn")
                    ) {
                        Text("+ Add Another", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (addedCount > 0) "Close" else "Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    )
}

// -------------------------------------------------------------
// UNIVERSAL CREATE CHALLENGE DIALOG
// -------------------------------------------------------------
@Composable
fun CreateGameChallengeDialog(
    category: GameCategoryFilter,
    authorName: String,
    onDismiss: () -> Unit,
    onCreated: () -> Unit,
    viewModel: MainViewModel,
    targetSentencePack: SentenceBuilderPack? = null,
    onOpenBulkImport: (() -> Unit)? = null
) {
    var field1 by remember { mutableStateOf("") }
    var field2 by remember { mutableStateOf("") }
    var field3 by remember { mutableStateOf("") }
    var field4 by remember { mutableStateOf("") }
    var field5 by remember { mutableStateOf("") }
    var pvXpInput by remember(category) { mutableStateOf(if (category == GameCategoryFilter.PRONUNCIATION_BATTLE) "60" else "40") }
    var pvCoinInput by remember(category) { mutableStateOf(if (category == GameCategoryFilter.PRONUNCIATION_BATTLE) "20" else "15") }
    var correctIndex by remember { mutableIntStateOf(0) }
    var addedSentencesCount by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(category.emoji, fontSize = 24.sp)
                Text(
                    if (category == GameCategoryFilter.SENTENCE_BUILDER && targetSentencePack != null) {
                        "Add Sentence to ${targetSentencePack.title}"
                    } else {
                        "Add ${category.title} Challenge"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = PastelTokens.DeepIndigoText
                )
            }
        },
        text = {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PastelTokens.DeepIndigoText,
                unfocusedTextColor = PastelTokens.DeepIndigoText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                focusedBorderColor = PastelTokens.RoyalPurple,
                unfocusedBorderColor = PastelTokens.CardBorderStrong,
                focusedLabelColor = PastelTokens.RoyalPurple,
                unfocusedLabelColor = PastelTokens.MidVioletText,
                focusedPlaceholderColor = PastelTokens.MutedLavenderText,
                unfocusedPlaceholderColor = PastelTokens.MutedLavenderText,
                cursorColor = PastelTokens.RoyalPurple
            )
            val fieldStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.sp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onOpenBulkImport != null &&
                    category != GameCategoryFilter.MISSING_LETTERS &&
                    category != GameCategoryFilter.SENTENCE_BUILDER
                ) {
                    BulkExcelInlineCallout(
                        title = "Bulk ${category.title} Excel Import",
                        subtitle = "Upload .xlsx / .csv or paste spreadsheet rows",
                        testTag = "dialog_open_${category.name.lowercase()}_bulk_import_btn",
                        onClick = onOpenBulkImport
                    )
                }
                when (category) {
                    GameCategoryFilter.WORD_MATCH -> {
                        OutlinedTextField(value = field1, onValueChange = { field1 = it }, label = { Text("Word (e.g. Eloquence)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field2, onValueChange = { field2 = it }, label = { Text("Definition (e.g. Fluent speech)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field3, onValueChange = { field3 = it }, label = { Text("Category (e.g. Communication)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    }
                    GameCategoryFilter.MISSING_LETTERS -> {
                        val missingLettersCategories by viewModel.missingLettersCategories.collectAsState()
                        var isAddingCategory by remember { mutableStateOf(false) }
                        var newCatName by remember { mutableStateOf("") }

                        OutlinedTextField(
                            value = field1,
                            onValueChange = { field1 = it },
                            label = { Text("Full Word (e.g. ELEPHANT, BROCCOLI)", color = PastelTokens.MidVioletText) },
                            textStyle = fieldStyle,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("missing_letters_word_input")
                        )
                        OutlinedTextField(
                            value = field2,
                            onValueChange = { field2 = it },
                            label = { Text("Meaning / Clue Hint", color = PastelTokens.MidVioletText) },
                            textStyle = fieldStyle,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("missing_letters_hint_input")
                        )
                        OutlinedTextField(
                            value = field3,
                            onValueChange = { field3 = it },
                            label = { Text("Category (e.g. Animals, Vegetables, Fruits)", color = PastelTokens.MidVioletText) },
                            textStyle = fieldStyle,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("missing_letters_category_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = pvXpInput,
                                onValueChange = { v -> pvXpInput = v.filter { it.isDigit() }.take(5) },
                                label = { Text("XP Points", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("create_missing_letters_xp_input")
                            )
                            OutlinedTextField(
                                value = pvCoinInput,
                                onValueChange = { v -> pvCoinInput = v.filter { it.isDigit() }.take(5) },
                                label = { Text("Coins", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("create_missing_letters_coin_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Categories:", fontSize = 11.sp, color = PastelTokens.MidVioletText, fontWeight = FontWeight.SemiBold)
                            TextButton(
                                onClick = { isAddingCategory = !isAddingCategory },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("toggle_add_category_btn")
                            ) {
                                Text(if (isAddingCategory) "✕ Close" else "+ Add Category", fontSize = 11.sp, color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (isAddingCategory) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = newCatName,
                                    onValueChange = { newCatName = it },
                                    placeholder = { Text("Category name...", fontSize = 11.sp, color = PastelTokens.MutedLavenderText) },
                                    textStyle = fieldStyle,
                                    colors = fieldColors,
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("inline_category_input"),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                Button(
                                    onClick = {
                                        val trimmed = newCatName.trim()
                                        if (trimmed.isNotBlank()) {
                                            viewModel.addMissingLettersCategory(trimmed)
                                            field3 = trimmed
                                            newCatName = ""
                                            isAddingCategory = false
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                                    enabled = newCatName.isNotBlank(),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("inline_save_category_btn")
                                ) {
                                    Text("Add", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            missingLettersCategories.forEach { cat ->
                                val isSelected = field3.equals(cat, ignoreCase = true)
                                val isGeneral = cat.equals("General", ignoreCase = true)

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { field3 = cat }
                                        .testTag("suggested_category_${cat.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 10.dp, end = if (!isGeneral) 6.dp else 10.dp, top = 6.dp, bottom = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = cat,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else PastelTokens.DeepIndigoText
                                        )
                                        if (!isGeneral) {
                                            Icon(
                                                Icons.Filled.Close,
                                                contentDescription = "Delete category $cat",
                                                tint = if (isSelected) Color.White.copy(alpha = 0.85f) else Color(0xFFBE123C),
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable {
                                                        viewModel.deleteMissingLettersCategory(cat)
                                                        if (field3.equals(cat, ignoreCase = true)) {
                                                            field3 = "General"
                                                        }
                                                    }
                                                    .testTag("delete_category_chip_${cat.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (onOpenBulkImport != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PastelTokens.TintGreenBg,
                                border = BorderStroke(1.dp, PastelTokens.MintGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenBulkImport() }
                                    .testTag("dialog_open_bulk_import_btn")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("📊", fontSize = 16.sp)
                                        Column {
                                            Text(
                                                "Bulk Excel Sheet Import",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = Color(0xFF065F46)
                                            )
                                            Text(
                                                "Upload .xlsx / .csv or paste rows",
                                                fontSize = 10.sp,
                                                color = PastelTokens.MidVioletText
                                            )
                                        }
                                    }
                                    Text(
                                        "Open Import →",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF065F46)
                                    )
                                }
                            }
                        }
                    }
                    GameCategoryFilter.SENTENCE_BUILDER -> {
                        if (targetSentencePack != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PastelTokens.TintLavenderBg,
                                border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "🎯 Challenge: ${targetSentencePack.title} (${targetSentencePack.difficulty})",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.RoyalPurple,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }

                        if (addedSentencesCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PastelTokens.TintGreenBg,
                                border = BorderStroke(1.dp, PastelTokens.MintGreen),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "✓ Added $addedSentencesCount ${if (addedSentencesCount == 1) "sentence" else "sentences"}! Enter another below or tap Done.",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF065F46),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }

                        OutlinedTextField(value = field1, onValueChange = { field1 = it }, label = { Text("Target Sentence (e.g. She speaks English)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field2, onValueChange = { field2 = it }, label = { Text("Grammar Hint / Category", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field3, onValueChange = { field3 = it }, label = { Text("Assamese Translation (অসমীয়া অনুবাদ - optional)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())

                        if (onOpenBulkImport != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PastelTokens.TintGreenBg,
                                border = BorderStroke(1.dp, PastelTokens.MintGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenBulkImport() }
                                    .testTag("dialog_open_sentence_bulk_import_btn")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("📊", fontSize = 16.sp)
                                        Column {
                                            Text(
                                                "Bulk Sentence Excel Import",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = Color(0xFF065F46)
                                            )
                                            Text(
                                                "Upload .xlsx / .csv or paste rows",
                                                fontSize = 10.sp,
                                                color = PastelTokens.MidVioletText
                                            )
                                        }
                                    }
                                    Text(
                                        "Open Import →",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF065F46)
                                    )
                                }
                            }
                        }
                    }
                    GameCategoryFilter.LISTEN_CHOOSE -> {
                        OutlinedTextField(value = field1, onValueChange = { field1 = it }, label = { Text("Audio Script Spoken (TTS)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field2, onValueChange = { field2 = it }, label = { Text("Question Prompt", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field3, onValueChange = { field3 = it }, label = { Text("Option 1 (Correct by default)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field4, onValueChange = { field4 = it }, label = { Text("Option 2 (Distractor)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field5, onValueChange = { field5 = it }, label = { Text("Option 3 (Distractor)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = pvXpInput,
                                onValueChange = { v -> pvXpInput = v.filter { it.isDigit() }.take(5) },
                                label = { Text("XP Points", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("create_listen_choose_xp_input")
                            )
                            OutlinedTextField(
                                value = pvCoinInput,
                                onValueChange = { v -> pvCoinInput = v.filter { it.isDigit() }.take(5) },
                                label = { Text("Coins", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("create_listen_choose_coin_input")
                            )
                        }
                    }
                    GameCategoryFilter.PRONUNCIATION_BATTLE -> {
                        OutlinedTextField(value = field1, onValueChange = { field1 = it }, label = { Text("Challenge Sentence", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field2, onValueChange = { field2 = it }, label = { Text("Phoneme Focus (e.g. Voiced TH sound)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field3, onValueChange = { field3 = it }, label = { Text("Difficulty (Easy, Medium, Hard)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = pvXpInput,
                                onValueChange = { v -> pvXpInput = v.filter { it.isDigit() }.take(5) },
                                label = { Text("XP Points", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("create_pronunciation_battle_xp_input")
                            )
                            OutlinedTextField(
                                value = pvCoinInput,
                                onValueChange = { v -> pvCoinInput = v.filter { it.isDigit() }.take(5) },
                                label = { Text("Coins", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("create_pronunciation_battle_coin_input")
                            )
                        }
                    }
                    GameCategoryFilter.FAST_VOCABULARY -> {
                        OutlinedTextField(value = field1, onValueChange = { field1 = it }, label = { Text("Target Word", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field2, onValueChange = { field2 = it }, label = { Text("Prompt (e.g. Select synonym for)", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field3, onValueChange = { field3 = it }, label = { Text("Correct Option", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field4, onValueChange = { field4 = it }, label = { Text("Distractor Option 1", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field5, onValueChange = { field5 = it }, label = { Text("Distractor Option 2", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    }
                    GameCategoryFilter.GRAMMAR_CHALLENGE -> {
                        OutlinedTextField(value = field1, onValueChange = { field1 = it }, label = { Text("Question Sentence with blank ___", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field2, onValueChange = { field2 = it }, label = { Text("Correct Option", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field3, onValueChange = { field3 = it }, label = { Text("Distractor Option 1", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field4, onValueChange = { field4 = it }, label = { Text("Distractor Option 2", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = field5, onValueChange = { field5 = it }, label = { Text("Grammar Rule Explanation", color = PastelTokens.MidVioletText) }, textStyle = fieldStyle, colors = fieldColors, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    }
                    GameCategoryFilter.PICTURE_VOCAB -> {
                        OutlinedTextField(
                            value = field1,
                            onValueChange = { field1 = it },
                            label = { Text("Target Word (e.g. Microscope, Satellite)", color = PastelTokens.MidVioletText) },
                            textStyle = fieldStyle,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = field2,
                                onValueChange = { field2 = it },
                                label = { Text("Visual Emoji (e.g. 🔬, 🛰️)", color = PastelTokens.MidVioletText) },
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = field3,
                                onValueChange = { field3 = it },
                                label = { Text("Phonetic (e.g. /ˈmaɪ.krə.skəʊp/)", color = PastelTokens.MidVioletText) },
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.5f)
                            )
                        }
                        OutlinedTextField(
                            value = field4,
                            onValueChange = { field4 = it },
                            label = { Text("Clue / Hint (Definition for student)", color = PastelTokens.MidVioletText) },
                            textStyle = fieldStyle,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = field5,
                            onValueChange = { field5 = it },
                            label = { Text("Quiz Options (comma-separated, e.g. Microscope, Telescope, Lens, Camera)", color = PastelTokens.MidVioletText) },
                            textStyle = fieldStyle,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = pvXpInput,
                                onValueChange = { v -> pvXpInput = v.filter { it.isDigit() }.take(4) },
                                label = { Text("XP Reward (e.g. 40)", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("create_picture_vocab_xp_input")
                            )
                            OutlinedTextField(
                                value = pvCoinInput,
                                onValueChange = { v -> pvCoinInput = v.filter { it.isDigit() }.take(4) },
                                label = { Text("Coin Reward (e.g. 15)", color = PastelTokens.MidVioletText) },
                                singleLine = true,
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f).testTag("create_picture_vocab_coin_input")
                            )
                        }
                    }
                    GameCategoryFilter.ENGLISH_ADVENTURE -> {
                        OutlinedTextField(
                            value = field1,
                            onValueChange = { field1 = it },
                            label = { Text("Game / Level Title (e.g. Sunken Temple Explorer)", color = PastelTokens.MidVioletText) },
                            textStyle = fieldStyle,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = field2,
                            onValueChange = { field2 = it },
                            label = { Text("Adventure Description (e.g. Master marine adjectives)", color = PastelTokens.MidVioletText) },
                            textStyle = fieldStyle,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = field3,
                            onValueChange = { field3 = it },
                            label = { Text("Target Speaking Sentence / Phrase", color = PastelTokens.MidVioletText) },
                            textStyle = fieldStyle,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = field4,
                                onValueChange = { field4 = it },
                                label = { Text("Icon Emoji (e.g. 🏛️, ⚓, 🗼)", color = PastelTokens.MidVioletText) },
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = field5,
                                onValueChange = { field5 = it },
                                label = { Text("XP Reward (e.g. 80)", color = PastelTokens.MidVioletText) },
                                textStyle = fieldStyle,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (category) {
                        GameCategoryFilter.WORD_MATCH -> {
                            if (field1.isNotBlank() && field2.isNotBlank()) {
                                viewModel.addWordMatchChallenge(field1, field2, field3.ifBlank { "General" }, authorName)
                                onCreated()
                            }
                        }
                        GameCategoryFilter.MISSING_LETTERS -> {
                            if (field1.isNotBlank()) {
                                viewModel.addMissingLettersChallenge(
                                    fullWord = field1,
                                    hint = field2.ifBlank { "English Vocabulary Word" },
                                    category = field3.ifBlank { "General" },
                                    createdBy = authorName,
                                    xpReward = pvXpInput.toIntOrNull()?.coerceIn(0, 50000) ?: 40,
                                    coinReward = pvCoinInput.toIntOrNull()?.coerceIn(0, 50000) ?: 15
                                )
                                onCreated()
                            }
                        }
                        GameCategoryFilter.SENTENCE_BUILDER -> {
                            val destPackId = targetSentencePack?.id ?: "sb_pack_easy"
                            if (field1.isNotBlank()) {
                                viewModel.addSentenceBuilderChallenge(
                                    targetSentence = field1,
                                    hint = field2.ifBlank { "Assemble syntax" },
                                    assameseTranslation = field3.trim(),
                                    createdBy = authorName,
                                    packId = destPackId
                                )
                                onCreated()
                            } else if (addedSentencesCount > 0) {
                                onCreated()
                            }
                        }
                        GameCategoryFilter.LISTEN_CHOOSE -> {
                            if (field1.isNotBlank() && field2.isNotBlank()) {
                                val opts = listOf(field3.ifBlank { "Option A" }, field4.ifBlank { "Option B" }, field5.ifBlank { "Option C" })
                                viewModel.addListenChooseChallenge(
                                    audioScript = field1,
                                    question = field2,
                                    options = opts,
                                    correctIndex = 0,
                                    createdBy = authorName,
                                    xpReward = pvXpInput.toIntOrNull()?.coerceIn(0, 50000) ?: 40,
                                    coinReward = pvCoinInput.toIntOrNull()?.coerceIn(0, 50000) ?: 15
                                )
                                onCreated()
                            }
                        }
                        GameCategoryFilter.PRONUNCIATION_BATTLE -> {
                            if (field1.isNotBlank()) {
                                viewModel.addPronunciationBattleChallenge(
                                    sentence = field1,
                                    phonemeFocus = field2.ifBlank { "Clear pronunciation" },
                                    difficulty = field3.ifBlank { "Medium" },
                                    passingScore = 80,
                                    createdBy = authorName,
                                    xpReward = pvXpInput.toIntOrNull()?.coerceIn(0, 50000) ?: 60,
                                    coinReward = pvCoinInput.toIntOrNull()?.coerceIn(0, 50000) ?: 20
                                )
                                onCreated()
                            }
                        }
                        GameCategoryFilter.FAST_VOCABULARY -> {
                            if (field1.isNotBlank()) {
                                val opts = listOf(field3.ifBlank { "Correct meaning" }, field4.ifBlank { "Wrong meaning 1" }, field5.ifBlank { "Wrong meaning 2" })
                                viewModel.addFastVocabularyChallenge(field1, field2.ifBlank { "Choose the meaning" }, opts, 0, authorName)
                                onCreated()
                            }
                        }
                        GameCategoryFilter.GRAMMAR_CHALLENGE -> {
                            if (field1.isNotBlank()) {
                                val opts = listOf(field2.ifBlank { "Correct form" }, field3.ifBlank { "Incorrect 1" }, field4.ifBlank { "Incorrect 2" })
                                viewModel.addGrammarChallenge(field1, opts, 0, field5.ifBlank { "Standard grammatical syntax rule." }, "Grammar", authorName)
                                onCreated()
                            }
                        }
                        GameCategoryFilter.PICTURE_VOCAB -> {
                            if (field1.isNotBlank()) {
                                val opts = field5.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .let { list ->
                                        if (!list.contains(field1.trim())) (list + field1.trim()) else list
                                    }
                                    .ifEmpty { listOf(field1.trim(), "Option B", "Option C", "Option D") }
                                viewModel.addPictureVocabChallenge(
                                    word = field1.trim(),
                                    emoji = field2.ifBlank { "🖼️" }.trim(),
                                    phonetic = field3.ifBlank { "/${field1.trim().lowercase()}/" }.trim(),
                                    clue = field4.ifBlank { "Visual object recognition challenge" }.trim(),
                                    options = opts,
                                    createdBy = authorName,
                                    xpReward = pvXpInput.toIntOrNull()?.coerceIn(0, 5000) ?: 40,
                                    coinReward = pvCoinInput.toIntOrNull()?.coerceIn(0, 5000) ?: 15
                                )
                                onCreated()
                            }
                        }
                        GameCategoryFilter.ENGLISH_ADVENTURE -> {
                            if (field1.isNotBlank()) {
                                val targetWorldId = "world_vocab"
                                val xp = field5.toIntOrNull() ?: 80
                                val newLvl = viewModel.addAdventureLevel(
                                    worldId = targetWorldId,
                                    title = field1.trim(),
                                    description = field2.ifBlank { "Explore and conquer this spoken English quest." },
                                    emoji = field4.ifBlank { "⭐" },
                                    xp = xp,
                                    coins = (xp / 2).coerceAtLeast(20)
                                )
                                if (newLvl != null && field3.isNotBlank()) {
                                    viewModel.addAdventureMission(
                                        worldId = targetWorldId,
                                        levelId = newLvl.id,
                                        title = "${field1.trim()} Speaking Challenge",
                                        description = "Speak this sentence with clear pronunciation.",
                                        type = AdventureMissionType.SPEAKING_CHALLENGE,
                                        targetSentence = field3.trim(),
                                        options = emptyList(),
                                        correctAnswer = field3.trim(),
                                        clue = "Listen closely and enunciate clearly.",
                                        xp = xp / 2,
                                        coins = 20
                                    )
                                }
                                onCreated()
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    if (category == GameCategoryFilter.SENTENCE_BUILDER && field1.isBlank() && addedSentencesCount > 0) {
                        "Done ✓"
                    } else {
                        "Publish to Students 🚀"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (category == GameCategoryFilter.SENTENCE_BUILDER) {
                    OutlinedButton(
                        onClick = {
                            if (field1.isNotBlank()) {
                                val destPackId = targetSentencePack?.id ?: "sb_pack_easy"
                                viewModel.addSentenceBuilderChallenge(
                                    targetSentence = field1,
                                    hint = field2.ifBlank { "Assemble syntax" },
                                    assameseTranslation = field3.trim(),
                                    createdBy = authorName,
                                    packId = destPackId
                                )
                                field1 = ""
                                field2 = ""
                                field3 = ""
                                addedSentencesCount++
                            }
                        },
                        enabled = field1.isNotBlank(),
                        border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("save_and_add_another_sentence_btn")
                    ) {
                        Text("+ Add Another", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (addedSentencesCount > 0) "Close" else "Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    )
}

@Composable
fun KpiCardFluidWave(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val wavePath = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.70f)
            cubicTo(
                w * 0.35f, h * 0.90f,
                w * 0.60f, h * 0.35f,
                w, h * 0.50f
            )
            lineTo(w, h)
            close()
        }

        drawPath(
            path = wavePath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    color.copy(alpha = 0.45f),
                    color.copy(alpha = 0.10f)
                ),
                startY = h * 0.3f,
                endY = h
            )
        )
    }
}

@Composable
fun TeacherPortraitAvatar(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.sweepGradient(
                    listOf(
                        Color(0xFFEC4899),
                        Color(0xFF818CF8),
                        Color(0xFF06B6D4),
                        Color(0xFFEC4899)
                    )
                )
            )
            .padding(2.5.dp)
            .clip(CircleShape)
            .background(Color(0xFF1E1B4B)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
            val w = size.width
            val h = size.height

            // Soft circular vignette background
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF3B82F6), Color(0xFF1E1B4B)),
                    center = Offset(w * 0.5f, h * 0.4f),
                    radius = w * 0.5f
                )
            )

            // Inner golden rim
            drawCircle(
                color = Color(0xFFFBBF24).copy(alpha = 0.65f),
                radius = w * 0.48f,
                style = Stroke(width = 1.5f)
            )

            // Body / Blue blazer
            val bodyPath = Path().apply {
                moveTo(w * 0.20f, h)
                cubicTo(w * 0.20f, h * 0.72f, w * 0.80f, h * 0.72f, w * 0.80f, h)
                close()
            }
            drawPath(bodyPath, Color(0xFF2563EB))

            // White shirt collar
            val shirtPath = Path().apply {
                moveTo(w * 0.42f, h * 0.68f)
                lineTo(w * 0.50f, h * 0.82f)
                lineTo(w * 0.58f, h * 0.68f)
                close()
            }
            drawPath(shirtPath, Color.White)

            // Red folder/book held in left arm
            val bookPath = Path().apply {
                moveTo(w * 0.58f, h * 0.82f)
                lineTo(w * 0.84f, h * 0.82f)
                lineTo(w * 0.84f, h)
                lineTo(w * 0.58f, h)
                close()
            }
            drawPath(bookPath, Color(0xFFE11D48))

            // Neck
            drawRect(
                color = Color(0xFFFED7AA),
                topLeft = Offset(w * 0.44f, h * 0.58f),
                size = Size(w * 0.12f, h * 0.14f)
            )

            // Hair (back)
            drawCircle(
                color = Color(0xFF5A2A18),
                radius = w * 0.28f,
                center = Offset(w * 0.5f, h * 0.44f)
            )

            // Face
            drawCircle(
                color = Color(0xFFFED7AA),
                radius = w * 0.21f,
                center = Offset(w * 0.5f, h * 0.44f)
            )

            // Hair bangs/sides
            val hairLeft = Path().apply {
                moveTo(w * 0.30f, h * 0.46f)
                cubicTo(w * 0.28f, h * 0.30f, w * 0.44f, h * 0.24f, w * 0.50f, h * 0.30f)
                cubicTo(w * 0.40f, h * 0.34f, w * 0.34f, h * 0.40f, w * 0.30f, h * 0.46f)
                close()
            }
            drawPath(hairLeft, Color(0xFF5A2A18))

            val hairRight = Path().apply {
                moveTo(w * 0.70f, h * 0.46f)
                cubicTo(w * 0.72f, h * 0.30f, w * 0.56f, h * 0.24f, w * 0.50f, h * 0.30f)
                cubicTo(w * 0.60f, h * 0.34f, w * 0.66f, h * 0.40f, w * 0.70f, h * 0.46f)
                close()
            }
            drawPath(hairRight, Color(0xFF5A2A18))

            // Spectacles / Glasses (round frames)
            val glassY = h * 0.43f
            val glassR = w * 0.08f
            drawCircle(
                color = Color(0xFF1E293B),
                radius = glassR,
                center = Offset(w * 0.41f, glassY),
                style = Stroke(width = 2f)
            )
            drawCircle(
                color = Color(0xFF1E293B),
                radius = glassR,
                center = Offset(w * 0.59f, glassY),
                style = Stroke(width = 2f)
            )
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(w * 0.49f, glassY),
                end = Offset(w * 0.51f, glassY),
                strokeWidth = 2f
            )

            // Friendly smile
            val smilePath = Path().apply {
                moveTo(w * 0.44f, h * 0.55f)
                cubicTo(w * 0.47f, h * 0.58f, w * 0.53f, h * 0.58f, w * 0.56f, h * 0.55f)
            }
            drawPath(smilePath, Color(0xFFE11D48), style = Stroke(width = 2f))
        }
    }
}

@Composable
fun TeacherGraduationBooksIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Book Stack at bottom
        // Book 1 (Bottom Book - Cyan & Light Gray)
        val b1Y = h * 0.72f
        val b1H = h * 0.12f
        val spine1 = Path().apply {
            moveTo(w * 0.18f, b1Y)
            lineTo(w * 0.52f, b1Y + b1H * 0.75f)
            lineTo(w * 0.52f, b1Y + b1H * 1.75f)
            lineTo(w * 0.18f, b1Y + b1H)
            close()
        }
        drawPath(spine1, Color(0xFF0284C7))

        val pages1 = Path().apply {
            moveTo(w * 0.52f, b1Y + b1H * 0.75f)
            lineTo(w * 0.88f, b1Y + b1H * 0.2f)
            lineTo(w * 0.88f, b1Y + b1H * 1.2f)
            lineTo(w * 0.52f, b1Y + b1H * 1.75f)
            close()
        }
        drawPath(pages1, Color(0xFFF1F5F9))

        // Book 2 (Middle Book - Vibrant Magenta/Pink & White)
        val b2Y = h * 0.58f
        val b2H = h * 0.11f
        val spine2 = Path().apply {
            moveTo(w * 0.22f, b2Y)
            lineTo(w * 0.56f, b2Y + b2H * 0.75f)
            lineTo(w * 0.56f, b2Y + b2H * 1.75f)
            lineTo(w * 0.22f, b2Y + b2H)
            close()
        }
        drawPath(spine2, Color(0xFFD946EF))

        val pages2 = Path().apply {
            moveTo(w * 0.56f, b2Y + b2H * 0.75f)
            lineTo(w * 0.90f, b2Y + b2H * 0.2f)
            lineTo(w * 0.90f, b2Y + b2H * 1.2f)
            lineTo(w * 0.56f, b2Y + b2H * 1.75f)
            close()
        }
        drawPath(pages2, Color(0xFFEDE9FE))

        // Book 3 (Top Book - Vibrant Indigo/Blue & White)
        val b3Y = h * 0.46f
        val b3H = h * 0.10f
        val spine3 = Path().apply {
            moveTo(w * 0.20f, b3Y)
            lineTo(w * 0.54f, b3Y + b3H * 0.75f)
            lineTo(w * 0.54f, b3Y + b3H * 1.75f)
            lineTo(w * 0.20f, b3Y + b3H)
            close()
        }
        drawPath(spine3, Color(0xFF4F46E5))

        val pages3 = Path().apply {
            moveTo(w * 0.54f, b3Y + b3H * 0.75f)
            lineTo(w * 0.86f, b3Y + b3H * 0.2f)
            lineTo(w * 0.86f, b3Y + b3H * 1.2f)
            lineTo(w * 0.54f, b3Y + b3H * 1.75f)
            close()
        }
        drawPath(pages3, Color(0xFFE2E8F0))

        // Mortarboard Cap (Graduation Hat) resting on top book
        val capBand = Path().apply {
            moveTo(w * 0.40f, h * 0.38f)
            lineTo(w * 0.68f, h * 0.38f)
            lineTo(w * 0.65f, h * 0.48f)
            lineTo(w * 0.43f, h * 0.48f)
            close()
        }
        drawPath(capBand, Color(0xFF1E1B4B))

        val diamondTop = Path().apply {
            moveTo(w * 0.54f, h * 0.12f)
            lineTo(w * 0.92f, h * 0.25f)
            lineTo(w * 0.52f, h * 0.38f)
            lineTo(w * 0.14f, h * 0.25f)
            close()
        }
        drawPath(
            diamondTop,
            Brush.linearGradient(
                listOf(Color(0xFF38BDF8), Color(0xFF4F46E5), Color(0xFF1E1B4B)),
                start = Offset(w * 0.14f, h * 0.12f),
                end = Offset(w * 0.92f, h * 0.38f)
            )
        )
        drawPath(
            diamondTop,
            Color(0xFF93C5FD).copy(alpha = 0.8f),
            style = Stroke(width = 1.8f)
        )

        drawCircle(
            color = Color(0xFFFBBF24),
            radius = 3.5f,
            center = Offset(w * 0.53f, h * 0.25f)
        )

        val tasselCord = Path().apply {
            moveTo(w * 0.53f, h * 0.25f)
            cubicTo(
                w * 0.70f, h * 0.22f,
                w * 0.86f, h * 0.24f,
                w * 0.92f, h * 0.26f
            )
            lineTo(w * 0.93f, h * 0.46f)
        }
        drawPath(
            tasselCord,
            Color(0xFFFBBF24),
            style = Stroke(width = 2.2f)
        )

        val tasselFringe = Path().apply {
            moveTo(w * 0.90f, h * 0.44f)
            lineTo(w * 0.96f, h * 0.44f)
            lineTo(w * 0.95f, h * 0.54f)
            lineTo(w * 0.89f, h * 0.54f)
            close()
        }
        drawPath(tasselFringe, Color(0xFFF59E0B))
    }
}

@Composable
fun TeacherMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    tag: String = "Active",
    growth: String = "",
    watermarkIcon: ImageVector? = null,
    statusIcon: ImageVector = Icons.Rounded.Insights,
    statusColor: Color = Color(0xFF4ADE80),
    onClick: (() -> Unit)? = null
) {
    val (bgStart, bgEnd, accentDeep) = when (color) {
        Color(0xFF38BDF8) -> Triple(PastelTokens.TintBlueBg, PastelTokens.TintBlueEnd, Color(0xFF0369A1))
        Color(0xFFF59E0B) -> Triple(PastelTokens.TintPeachBg, PastelTokens.TintPeachEnd, Color(0xFFB45309))
        Color(0xFF10B981) -> Triple(PastelTokens.TintGreenBg, PastelTokens.TintGreenEnd, Color(0xFF047857))
        Color(0xFFA855F7) -> Triple(PastelTokens.TintLavenderBg, PastelTokens.TintLavenderEnd, PastelTokens.RoyalPurple)
        else -> Triple(PastelTokens.TintLavenderBg, PastelTokens.TintLavenderEnd, PastelTokens.RoyalPurple)
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        border = BorderStroke(1.4.dp, Color.White.copy(alpha = 0.85f)),
        modifier = if (onClick != null) modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick) else modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(bgStart, bgEnd.copy(alpha = 0.78f))))
        ) {
            KpiCardFluidWave(
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .align(Alignment.BottomCenter)
            )

            Icon(
                imageVector = watermarkIcon ?: icon,
                contentDescription = null,
                tint = accentDeep.copy(alpha = 0.14f),
                modifier = Modifier
                    .size(40.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = (-10).dp, y = (-8).dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(color, accentDeep)))
                            .border(1.2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.86f),
                        border = BorderStroke(1.dp, accentDeep.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = tag,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentDeep,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                            maxLines = 1
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = value,
                        fontFamily = DisplayFontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        color = PastelTokens.DeepIndigoText,
                        maxLines = 1
                    )
                    Text(
                        text = title,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = PastelTokens.MidVioletText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = accentDeep,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = growth,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentDeep,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun TeacherQuickOperationCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    gradient: List<Color>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(gradient))
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color.White.copy(alpha = 0.24f))
                            .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = gradient.last(),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun TeacherQuickActionCard(
    title: String,
    subtitle: String,
    icon: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isGreen = color == EmeraldSuccess || color == PastelTokens.MintGreenDeep
    val bgTint = if (isGreen) PastelTokens.TintGreenBg else PastelTokens.TintPeachBg
    val accent = if (isGreen) PastelTokens.MintGreenDeep else PastelTokens.SunnyOrange

    PastelGlassCard(
        borderColor = accent.copy(alpha = 0.4f),
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgTint),
                    contentAlignment = Alignment.Center
                ) {
                    Text(icon, fontSize = 22.sp)
                }

                Surface(
                    shape = CircleShape,
                    color = bgTint,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = PastelTokens.DeepIndigoText)
                Text(subtitle, fontSize = 11.sp, color = PastelTokens.MidVioletText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun WeakAreaRow(area: String, count: String, isWarning: Boolean = true) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isWarning) Color(0xFFFFF1F2) else PastelTokens.TintGreenBg.copy(alpha = 0.6f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = area,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = PastelTokens.DeepIndigoText,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White.copy(alpha = 0.9f)
        ) {
            Text(
                text = count,
                fontSize = 10.5.sp,
                color = if (isWarning) Color(0xFFBE123C) else Color(0xFF047857),
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun GradingSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.DeepIndigoText)
            Text("${value.toInt()}%", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = PastelTokens.RoyalPurple)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 50f..100f,
            steps = 9,
            colors = SliderDefaults.colors(
                thumbColor = PastelTokens.RoyalPurple,
                activeTrackColor = PastelTokens.RoyalPurple,
                inactiveTrackColor = PastelTokens.TintLavenderBg
            )
        )
    }
}

@Composable
fun TeacherAiConnectionCard(
    isConfigured: Boolean,
    activeModel: String,
    apiKeySource: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgStart = if (isConfigured) PastelTokens.TintBlueBg else PastelTokens.TintPeachBg
    val bgEnd = if (isConfigured) PastelTokens.TintLavenderBg else Color(0xFFFFF7ED)
    val accent = if (isConfigured) PastelTokens.RoyalPurple else PastelTokens.SunnyOrange
    val statusBg = if (isConfigured) PastelTokens.TintGreenBg else Color(0xFFFEF3C7)
    val statusText = if (isConfigured) Color(0xFF047857) else Color(0xFFB45309)

    val compactSource = when {
        apiKeySource.contains("Secrets", ignoreCase = true) -> "Secrets Key"
        apiKeySource.contains("Saved", ignoreCase = true) -> "Saved Key"
        apiKeySource.contains("Proxy", ignoreCase = true) || apiKeySource.contains("Custom", ignoreCase = true) -> "Custom Endpoint"
        else -> apiKeySource
    }

    PastelGlassCard(
        shape = RoundedCornerShape(22.dp),
        backgroundBrush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.96f), bgStart.copy(alpha = 0.92f), bgEnd.copy(alpha = 0.92f))),
        borderColor = accent.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .testTag("teacher_gemini_api_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        if (isConfigured) PastelTokens.PrimaryPurpleVerticalGrad
                        else Brush.linearGradient(listOf(PastelTokens.SunnyGold, PastelTokens.SunnyOrange))
                    )
                    .border(1.2.dp, Color.White, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isConfigured) Icons.Rounded.Bolt else Icons.Rounded.VpnKey,
                    contentDescription = if (isConfigured) "AI Speech Connected" else "Connect AI Key",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Gemini Speech API",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        color = PastelTokens.DeepIndigoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusBg,
                        border = BorderStroke(0.8.dp, statusText.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.5.dp)
                                    .clip(CircleShape)
                                    .background(statusText)
                            )
                            Text(
                                text = if (isConfigured) "LIVE" else "SETUP",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp,
                                color = statusText,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text(
                    text = if (isConfigured) "$activeModel • $compactSource" else "Link API key for Nova AI voice",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = PastelTokens.MidVioletText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent,
                modifier = Modifier.clip(RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isConfigured) Icons.Rounded.Tune else Icons.Rounded.Key,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isConfigured) "Manage" else "Connect",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}


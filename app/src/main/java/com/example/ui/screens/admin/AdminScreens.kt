package com.example.ui.screens.admin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SectionHeader
import com.example.data.model.LearningLevel
import com.example.data.model.Role
import com.example.data.model.StudentManagementInfo
import com.example.data.model.User
import com.example.data.model.VocabularyActivityType
import com.example.data.model.VocabularyModeConfig
import com.example.data.model.WordMatchChallenge
import com.example.ui.AdminSpeakingSection
import com.example.ui.AdminTab
import com.example.ui.MainViewModel
import com.example.ui.screens.common.SpeakingAndPhoneticsManagement
import com.example.ui.screens.common.SpeakingManageTab
import com.example.ui.screens.teacher.ActiveEditingChallenge
import com.example.ui.screens.teacher.CreateGameChallengeDialog
import com.example.ui.screens.teacher.EditGameChallengeDialog
import com.example.ui.screens.teacher.GameCategoryFilter
import com.example.ui.screens.teacher.GameItemCard
import com.example.ui.screens.teacher.TeacherVocabularyChallengeManagementHeader
import com.example.ui.screens.teacher.VocabularyChallengeEditorDialog
import com.example.ui.screens.teacher.VocabularyChallengeModeConfigDialog
import com.example.ui.screens.teacher.formatVocabularyChallengeCardContent
import com.example.ui.theme.*
import com.example.util.DashboardMetricsCalculator
import com.example.util.DashboardMetricsInput
import kotlin.math.roundToInt

@Composable
fun AdminMainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val currentTab by viewModel.currentAdminTab.collectAsState()
    val showAiKeyDialog by viewModel.showAiKeyDialog.collectAsState()
    if (showAiKeyDialog) {
        com.example.ui.components.AiApiKeyIntegrationDialog(
            viewModel = viewModel,
            onDismiss = { viewModel.closeAiKeyDialog() }
        )
    }

    when (currentTab) {
        AdminTab.DASHBOARD -> AdminDashboard(viewModel, modifier)
        AdminTab.STUDENTS -> AdminStudentsManagement(viewModel, modifier)
        AdminTab.GAMES -> AdminGamesManagement(viewModel, modifier)
        AdminTab.TEACHERS -> AdminTeachersManagement(viewModel, modifier)
        AdminTab.CURRICULUM -> AdminCurriculumManagement(viewModel, modifier)
    }
}


// -------------------------------------------------------------
// ADMIN DASHBOARD
// -------------------------------------------------------------
@Composable
fun AdminDashboard(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val currentUser by viewModel.currentUser.collectAsState()
    val students by viewModel.adminStudents.collectAsState()
    val teachers by viewModel.adminTeachers.collectAsState()
    val submissions by viewModel.submissions.collectAsState()
    val exams by viewModel.exams.collectAsState()
    val examSubmissions by viewModel.examSubmissions.collectAsState()
    val assignments by viewModel.assignments.collectAsState()
    val announcements by viewModel.announcements.collectAsState()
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
    val maintenanceMode by viewModel.maintenanceMode.collectAsState()

    var selectedScope by remember { mutableStateOf(DashboardMetricsInput.SCOPE_ALL_CLASSES) }
    var showScopeDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.triggerCloudSync(force = false)
    }

    val scopeOptions = remember(academicClasses) {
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
        announcements,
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
        selectedScope
    ) {
        DashboardMetricsCalculator.calculate(
            DashboardMetricsInput(
                students = students,
                teachers = teachers,
                submissions = submissions,
                exams = exams,
                examSubmissions = examSubmissions,
                assignments = assignments,
                announcements = announcements,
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
                scopeFilter = selectedScope
            )
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp)
            .testTag("admin_dashboard_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Card: Dean Arthur Pendelton (Vibrant royal purple pastel hero matching Student Home)
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.6.dp, Color.White.copy(alpha = 0.72f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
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
                    // Fluid translucent wave in hero card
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
                        // Golden double-ringed shield emblem with open book
                        GoldenAcademicShieldEmblem(
                            modifier = Modifier.size(56.dp)
                        )

                        Spacer(Modifier.width(12.dp))

                        // Admin Info
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = currentUser.name.ifBlank { "Dean Arthur Pendelton" },
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Global Academic Administrator",
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF3E8FF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.School,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Speakly University",
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.5.sp,
                                    color = Color.White.copy(alpha = 0.95f),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (maintenanceMode.enabled) Color(0xFFFBBF24) else Color(0xFF4ADE80))
                                    )
                                    Text(
                                        text = if (maintenanceMode.enabled) "Maintenance Mode" else "Institution Online",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        // Greek/Roman university building with pediment, pillars, dome, flag, and green trees
                        UniversityBuildingIllustration(
                            modifier = Modifier.size(width = 80.dp, height = 72.dp)
                        )
                    }
                }
            }
        }

        // Maintenance Mode Control Card (Blocks all student downloads & shows maintenance page)
        item(key = "admin_maintenance_mode_card") {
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

        // Section 1: Institution KPI Overview (Matching Screenshot 2x3 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Header with Dropdown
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
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = null,
                            tint = PastelTokens.RoyalPurple,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Institution KPI Overview",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                    }

                    // Dropdown Scope Selector (Frosted white pill matching Student Panel)
                    Box {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.94f),
                            shadowElevation = 4.dp,
                            border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showScopeDropdown = true }
                                .testTag("admin_kpi_scope_selector")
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
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = selectedScope,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.DeepIndigoText
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = PastelTokens.RoyalPurple,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showScopeDropdown,
                            onDismissRequest = { showScopeDropdown = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            scopeOptions.forEach { scope ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = scope,
                                            fontSize = 12.sp,
                                            color = if (scope == selectedScope) PastelTokens.RoyalPurple else PastelTokens.DeepIndigoText,
                                            fontWeight = if (scope == selectedScope) FontWeight.ExtraBold else FontWeight.Medium
                                        )
                                    },
                                    onClick = {
                                        selectedScope = scope
                                        showScopeDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Row 1: Total Students & Faculty Teachers
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    AdminKpiCard(
                        title = "Total Students",
                        value = "${metrics.totalStudents}",
                        tag = "${metrics.distinctClassesCount} ${if (metrics.distinctClassesCount == 1) "Class" else "Classes"}",
                        growth = "${metrics.activeStudents} active • ${metrics.inactiveStudents} inactive",
                        color = Color(0xFF38BDF8),
                        watermarkIcon = Icons.Rounded.Groups,
                        statusIcon = Icons.Rounded.People,
                        statusColor = Color(0xFF38BDF8),
                        onClick = { viewModel.selectAdminTab(AdminTab.STUDENTS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_kpi_students_card")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    AdminKpiCard(
                        title = "Faculty Teachers",
                        value = "${metrics.totalTeachers}",
                        tag = "${metrics.activeTeachers} Active",
                        growth = "${metrics.totalExams} exams • ${metrics.totalAssignments} tasks",
                        color = Color(0xFFA855F7),
                        watermarkIcon = Icons.Rounded.Groups,
                        statusIcon = Icons.Rounded.VerifiedUser,
                        statusColor = Color(0xFFC084FC),
                        onClick = { viewModel.selectAdminTab(AdminTab.TEACHERS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_kpi_teachers_card")
                    ) {
                        Text("👩‍🏫", fontSize = 22.sp)
                    }
                }

                // Row 2: Active Learners & Avg Speaking Score
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    AdminKpiCard(
                        title = "Active Learners",
                        value = "${metrics.activeStudents}",
                        tag = "${metrics.activeRatePercent}% Active",
                        growth = "${metrics.activeStreakStudents} with active streak",
                        color = Color(0xFF10B981),
                        watermarkIcon = Icons.Rounded.BarChart,
                        statusIcon = Icons.Rounded.LocalFireDepartment,
                        statusColor = Color(0xFF4ADE80),
                        onClick = { viewModel.selectAdminTab(AdminTab.STUDENTS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_kpi_active_card")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    AdminKpiCard(
                        title = "Avg Speaking Score",
                        value = metrics.avgSpeakingScoreFormatted,
                        tag = "${metrics.scoredStudentsCount} Rated",
                        growth = "Pron ${metrics.avgPronunciationScore.roundToInt()}% • Flu ${metrics.avgFluencyScore.roundToInt()}%",
                        color = Color(0xFFF59E0B),
                        watermarkIcon = Icons.Rounded.TrendingUp,
                        statusIcon = Icons.Rounded.Insights,
                        statusColor = if (metrics.avgSpeakingScore >= 80.0) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                        onClick = { viewModel.selectAdminTab(AdminTab.STUDENTS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_kpi_speaking_card")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Row 3: Arcade Challenges & Voice Practice Time
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    AdminKpiCard(
                        title = "Arcade Challenges",
                        value = "${metrics.totalArcadeChallenges}",
                        tag = "${metrics.activeGameModesCount} Modes",
                        growth = "${metrics.totalAdventureMissions} adventure missions",
                        color = Color(0xFF06B6D4),
                        watermarkIcon = Icons.Rounded.SportsEsports,
                        tagIcon = Icons.Rounded.GridView,
                        statusIcon = Icons.Rounded.Extension,
                        statusColor = Color(0xFF22D3EE),
                        onClick = { viewModel.selectAdminTab(AdminTab.GAMES) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_kpi_games_card")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    AdminKpiCard(
                        title = "Voice Practice Time",
                        value = metrics.voicePracticeFormatted,
                        tag = "${metrics.totalVoiceSubmissions} Clips",
                        growth = "${metrics.pendingVoiceSubmissions} pending • ${metrics.gradedVoiceSubmissions} graded",
                        color = Color(0xFFFB7185),
                        watermarkIcon = Icons.Rounded.Mic,
                        statusIcon = Icons.Rounded.Schedule,
                        statusColor = Color(0xFFFDA4AF),
                        onClick = { viewModel.selectAdminTab(AdminTab.CURRICULUM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_kpi_practice_card")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Section 2: Executive Rapid Operations (Matching Screenshot 4-card gradient row)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🚀", fontSize = 18.sp)
                    Text(
                        "Executive Rapid Operations",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = PastelTokens.DeepIndigoText
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Card 1: Add Student (Purple-violet glossy gradient)
                    RapidOperationCard(
                        title = "Add\nStudent",
                        icon = Icons.Rounded.GroupAdd,
                        gradient = listOf(Color(0xFFA855F7), Color(0xFF6B21E8)),
                        borderColor = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.selectAdminTab(AdminTab.STUDENTS) }
                    )

                    // Card 2: Manage Faculty (Sky-blue glossy gradient)
                    RapidOperationCard(
                        title = "Manage\nFaculty",
                        icon = Icons.Rounded.CoPresent,
                        gradient = listOf(Color(0xFF29A9FF), Color(0xFF0A6BE6)),
                        borderColor = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.selectAdminTab(AdminTab.TEACHERS) }
                    )

                    // Card 3: Create Challenge (Mint-emerald glossy gradient)
                    RapidOperationCard(
                        title = "Create\nChallenge",
                        icon = Icons.Rounded.GridView,
                        gradient = listOf(Color(0xFF34E2A7), Color(0xFF059669)),
                        borderColor = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.selectAdminTab(AdminTab.GAMES) }
                    )

                    // Card 4: View Reports (Sunny orange-gold glossy gradient)
                    RapidOperationCard(
                        title = "View\nReports",
                        icon = Icons.Rounded.TrendingUp,
                        gradient = listOf(Color(0xFFFFC83D), Color(0xFFFF7A18)),
                        borderColor = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.selectAdminTab(AdminTab.CURRICULUM) }
                    )
                }

                // Secondary Rapid Actions
                PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    viewModel.selectAdminSpeakingSection(AdminSpeakingSection.SPEAKING_PROMPTS)
                                    viewModel.selectAdminTab(AdminTab.CURRICULUM)
                                },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 46.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PastelTokens.MintGreenDeep,
                                    contentColor = Color.White
                                )
                            ) {
                                Text("🎙️ AI Speaking", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                            Button(
                                onClick = {
                                    viewModel.selectAdminSpeakingSection(AdminSpeakingSection.PHONETICS_DRILLS)
                                    viewModel.selectAdminTab(AdminTab.CURRICULUM)
                                },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 46.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PastelTokens.SunnyOrange,
                                    contentColor = Color.White
                                )
                            ) {
                                Text("🎯 Phonetics", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                        }

                        // Gemini AI Key Integration Settings Button
                        val isGeminiConfigured by viewModel.isGeminiConfigured.collectAsState()
                        Button(
                            onClick = { viewModel.openAiKeyDialog() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 46.dp)
                                .testTag("admin_gemini_api_key_btn"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PastelTokens.RoyalPurple,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = if (isGeminiConfigured) "⚡ Gemini AI Active • Manage API Key" else "🔑 Configure Gemini AI Speech Evaluation Key",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }

                        // Direct switch to Teacher Panel for Admin without Security PIN
                        OutlinedButton(
                            onClick = { viewModel.switchRole(Role.TEACHER) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 46.dp)
                                .testTag("admin_switch_to_teacher_panel_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PastelTokens.TintLavenderBg.copy(alpha = 0.7f),
                                contentColor = PastelTokens.RoyalPurple
                            ),
                            border = BorderStroke(1.4.dp, PastelTokens.SoftViolet)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp), tint = PastelTokens.RoyalPurple)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "👩‍🏫 Switch to Teacher Panel (Direct Access • No PIN)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.RoyalPurple,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Direct switch to Student Panel for Admin without Security PIN
                        OutlinedButton(
                            onClick = { viewModel.switchRole(Role.STUDENT) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 46.dp)
                                .testTag("admin_switch_to_student_panel_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PastelTokens.TintBlueBg.copy(alpha = 0.8f),
                                contentColor = PastelTokens.SkyBlueDeep
                            ),
                            border = BorderStroke(1.4.dp, PastelTokens.SkyBlue)
                        ) {
                            Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(16.dp), tint = PastelTokens.SkyBlueDeep)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "🎓 Switch to Student Panel (Direct Access • Preview as Student)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.SkyBlueDeep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Account Permissions & Registration Controls
        item {
            val allowStudentReg by viewModel.allowStudentRegistration.collectAsState()
            val allowTeacherReg by viewModel.allowTeacherRegistration.collectAsState()

            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PastelTokens.TintLavenderBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            "Account Registration & Access Permissions",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                    }
                    Text(
                        "Manage student onboarding permissions. Faculty instructors are added directly by the Administrator in the Faculty tab.",
                        fontSize = 12.sp,
                        color = PastelTokens.MidVioletText
                    )

                    // Student Registration Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                "Allow Students to Create New Account",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = PastelTokens.DeepIndigoText
                            )
                            Text(
                                "When enabled, learners can self-register and set their PIN on the sign-in screen",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText
                            )
                        }
                        Switch(
                            checked = allowStudentReg,
                            onCheckedChange = { viewModel.setAllowStudentRegistration(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PastelTokens.RoyalPurple,
                                uncheckedThumbColor = PastelTokens.RoyalPurple,
                                uncheckedTrackColor = PastelTokens.TintLavenderBg
                            )
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PastelTokens.TintBlueBg.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, PastelTokens.SkyBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("👨‍🏫", fontSize = 16.sp)
                            Text(
                                "Faculty members cannot self-register; they are added by Admin in the Faculty tab with their assigned security PIN.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = PastelTokens.DeepIndigoText,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }

        // Live Campus Activity Feed
        item {
            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(18.dp))
                        Text(
                            "Campus Live Activity Stream",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                    }
                    if (metrics.recentActivities.isEmpty()) {
                        Text(
                            "No student activity recorded yet for ${metrics.scopeLabel}.",
                            fontSize = 12.sp,
                            color = PastelTokens.MidVioletText
                        )
                    } else {
                        metrics.recentActivities.forEach { activity ->
                            AdminActivityRow(activity.title, activity.timestamp, activity.icon)
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// ADMIN STUDENTS MANAGEMENT (FULL CRUD & DIAGNOSTICS)
// -------------------------------------------------------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminStudentsManagement(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val students by viewModel.adminStudents.collectAsState()
    val academicClasses by viewModel.academicClasses.collectAsState()
    val isSyncingCloud by viewModel.isSyncingCloud.collectAsState()
    val lastCloudSyncError by viewModel.lastCloudSyncError.collectAsState()
    val supabaseStatus by viewModel.supabaseStatus.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedStudentForEdit by remember { mutableStateOf<StudentManagementInfo?>(null) }
    var studentForXpAward by remember { mutableStateOf<StudentManagementInfo?>(null) }
    var studentForKudos by remember { mutableStateOf<StudentManagementInfo?>(null) }
    var isSendingKudos by remember { mutableStateOf(false) }
    var studentPendingForceLogout by remember { mutableStateOf<StudentManagementInfo?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedBatchFilter by remember { mutableStateOf("All") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    val cloudNotice by viewModel.cloudSyncNotice.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.triggerCloudSync()
    }
    LaunchedEffect(cloudNotice) {
        cloudNotice?.let {
            if (it.contains("XP", ignoreCase = true) || it.contains("student", ignoreCase = true)) {
                statusMsg = it
                viewModel.clearCloudSyncNotice()
            }
        }
    }

    val filteredStudents = remember(students, searchQuery, selectedBatchFilter) {
        students.filter { s ->
            val matchesQuery = s.name.contains(searchQuery, ignoreCase = true) ||
                    s.email.contains(searchQuery, ignoreCase = true) ||
                    s.batch.contains(searchQuery, ignoreCase = true)
            val matchesBatch = when (selectedBatchFilter) {
                "All" -> true
                "Active" -> s.isActive
                "Needs Attention" -> s.speakingScore < 80
                else -> s.batch.equals(selectedBatchFilter, ignoreCase = true)
            }
            matchesQuery && matchesBatch
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("admin_students_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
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
                                .clip(RoundedCornerShape(14.dp))
                                .background(PastelTokens.PrimaryPurpleVerticalGrad),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🎓", fontSize = 21.sp)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Student Roster",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1
                            )
                            Text(
                                "${students.size} enrolled learners",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = PastelTokens.MidVioletText,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.triggerCloudSync(force = true) },
                            modifier = Modifier.testTag("admin_students_refresh_btn")
                        ) {
                            if (isSyncingCloud) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = PastelTokens.RoyalPurple
                                )
                            } else {
                                Icon(
                                    Icons.Filled.Refresh,
                                    contentDescription = "Refresh students from cloud",
                                    tint = PastelTokens.RoyalPurple
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                viewModel.repository.bulkImportStudents(3)
                                statusMsg = "Successfully imported 3 student records via CSV spreadsheet!"
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = PastelTokens.TintLavenderBg,
                                contentColor = PastelTokens.RoyalPurple
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(13.dp), tint = PastelTokens.RoyalPurple)
                            Spacer(Modifier.width(3.dp))
                            Text("CSV", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = PastelTokens.RoyalPurple, maxLines = 1)
                        }

                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PastelTokens.RoyalPurple,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(13.dp), tint = Color.White)
                            Spacer(Modifier.width(3.dp))
                            Text("Add", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }

        val isCloudConnected = supabaseStatus is com.example.data.remote.SupabaseConnectionState.Connected &&
            viewModel.supabaseService.isConfigured()
        if (!isCloudConnected || lastCloudSyncError != null) {
            item {
                val bannerText = if (!isCloudConnected) {
                    "Cloud database is not connected. Connect Supabase in Settings to see newly registered students from other devices."
                } else {
                    "Cloud sync issue: ${lastCloudSyncError.orEmpty()}"
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFFF7D6),
                    border = BorderStroke(1.2.dp, PastelTokens.SunnyGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = bannerText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF78350F),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                placeholder = { Text("Filter by student name, email, or class...", fontSize = 13.sp, color = PastelTokens.MutedLavenderText) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear", tint = PastelTokens.MidVioletText)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PastelTokens.RoyalPurple,
                    unfocusedBorderColor = PastelTokens.CardBorderStrong,
                    focusedTextColor = PastelTokens.DeepIndigoText,
                    unfocusedTextColor = PastelTokens.DeepIndigoText,
                    cursorColor = PastelTokens.RoyalPurple,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White.copy(alpha = 0.92f)
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true
            )
        }

        // Filter Pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filters = listOf("All") + academicClasses + listOf("Active", "Needs Attention")
                items(filters) { f ->
                    val isSel = selectedBatchFilter == f
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedBatchFilter = f },
                        label = {
                            Text(
                                f,
                                fontSize = 12.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PastelTokens.RoyalPurple,
                            containerColor = Color.White.copy(alpha = 0.9f),
                            selectedLabelColor = Color.White,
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

        statusMsg?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PastelTokens.TintGreenBg,
                    border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, color = Color(0xFF065F46), fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(11.dp))
                }
            }
        }

        items(filteredStudents) { s ->
            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(PastelTokens.TintLavenderBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(s.avatarEmoji, fontSize = 26.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(s.name, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = PastelTokens.DeepIndigoText)
                                Surface(shape = RoundedCornerShape(8.dp), color = PastelTokens.RoyalPurple) {
                                    Text(s.level.cefr, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                                }
                            }
                            Text("${s.email} • Class: ${s.studentClass}", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                            Text("ID: ${s.id} • Joined: ${s.joinedDate}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.RoyalPurple)
                        }

                        Switch(
                            checked = s.isActive,
                            onCheckedChange = { viewModel.toggleStudentActive(s.id) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PastelTokens.RoyalPurple,
                                uncheckedThumbColor = PastelTokens.RoyalPurple,
                                uncheckedTrackColor = PastelTokens.TintLavenderBg
                            )
                        )
                    }

                    // Score summary bar
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PastelTokens.BgSoftLavender.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Speaking: ${s.speakingScore}% • ⭐ ${s.xpPoints} XP", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                            Text("Pron: ${s.pronunciationScore}% • Flu: ${s.fluencyScore}%", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { studentForXpAward = s },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFD97706),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("admin_add_xp_btn_${s.id}")
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text("Add XP", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }

                        OutlinedButton(
                            onClick = { selectedStudentForEdit = s },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, PastelTokens.SoftViolet),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = PastelTokens.RoyalPurple
                            ),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(14.dp), tint = PastelTokens.RoyalPurple)
                            Spacer(Modifier.width(4.dp))
                            Text("Profile & Levels", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple, maxLines = 1)
                        }

                        IconButton(
                            onClick = { studentPendingForceLogout = s },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFEF3C7))
                                .testTag("admin_logout_student_${s.id}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Log out ${s.name}",
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = { viewModel.deleteStudent(s.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFFE4EC))
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color(0xFFBE123C), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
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
                        statusMsg = if (ok) {
                            "Signed out ${target.name}. They will be asked to log in again."
                        } else {
                            "Unable to sign out ${target.name}."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE11D48),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_admin_force_logout_btn")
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

    // Add Student Dialog
    if (showAddDialog) {
        var newStudentName by remember { mutableStateOf("") }
        var newStudentEmail by remember { mutableStateOf("") }
        var newStudentClass by remember { mutableStateOf(com.example.data.model.AcademicClasses.DEFAULT_CLASS) }
        var newStudentLevel by remember { mutableStateOf(LearningLevel.BEGINNER) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = Color.White,
            title = { Text("Create New Student Account", fontWeight = FontWeight.ExtraBold, color = PastelTokens.DeepIndigoText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newStudentName,
                        onValueChange = { newStudentName = it },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText),
                        label = { Text("Student Full Name", color = PastelTokens.MidVioletText) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newStudentEmail,
                        onValueChange = { newStudentEmail = it },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText),
                        label = { Text("Email Address", color = PastelTokens.MidVioletText) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Select Class
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.School, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(16.dp))
                            Text("Select Class:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PastelTokens.DeepIndigoText)
                            Text("($newStudentClass)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = PastelTokens.RoyalPurple)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            academicClasses.forEach { cls ->
                                val isSel = newStudentClass == cls
                                FilterChip(
                                    selected = isSel,
                                    onClick = { newStudentClass = cls },
                                    label = { Text(cls, fontSize = 11.sp, color = if (isSel) Color.White else PastelTokens.DeepIndigoText) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PastelTokens.RoyalPurple,
                                        containerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.6f)
                                    )
                                )
                            }
                        }
                    }

                    Text("Starting CEFR Level:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LearningLevel.values()) { lvl ->
                            val isSel = newStudentLevel == lvl
                            FilterChip(
                                selected = isSel,
                                onClick = { newStudentLevel = lvl },
                                label = { Text(lvl.cefr, fontSize = 11.sp, color = if (isSel) Color.White else PastelTokens.DeepIndigoText) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PastelTokens.RoyalPurple,
                                    containerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.6f)
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newStudentName.isNotBlank() && newStudentEmail.isNotBlank()) {
                            viewModel.addStudent(newStudentName, newStudentEmail, newStudentClass, newStudentLevel)
                            statusMsg = "Created student account for $newStudentName in $newStudentClass!"
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Create Account", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = PastelTokens.MidVioletText) }
            }
        )
    }

    // Edit Student Dialog
    selectedStudentForEdit?.let { s ->
        val latest = students.firstOrNull { it.id == s.id } ?: s
        com.example.ui.screens.teacher.StudentDetailDialog(
            student = latest,
            classes = academicClasses,
            onDismiss = { selectedStudentForEdit = null },
            onAwardXpClick = { studentForXpAward = latest },
            onSendKudosClick = { studentForKudos = latest },
            onSave = { updated ->
                val classChanged = !latest.batch.trim().equals(updated.batch.trim(), ignoreCase = true)
                val saved = viewModel.updateStudent(updated)
                selectedStudentForEdit = null
                if (saved) {
                    statusMsg = if (classChanged) {
                        "Changed ${updated.name}'s class to ${updated.batch} and reset student panel progress!"
                    } else {
                        "Updated student ${updated.name} successfully!"
                    }
                }
            }
        )
    }

    studentForXpAward?.let { s ->
        val latest = students.firstOrNull { it.id == s.id } ?: s
        com.example.ui.screens.teacher.AwardStudentXpDialog(
            student = latest,
            onDismiss = { studentForXpAward = null },
            onConfirmAward = { deltaXp, reason ->
                val updated = viewModel.awardStudentXpPoints(
                    studentId = latest.id,
                    deltaXp = deltaXp,
                    reason = reason,
                    studentEmail = latest.email
                )
                studentForXpAward = null
                if (updated != null) {
                    statusMsg = "Added +${com.example.ui.screens.student.formatAvatarPointsFull(deltaXp)} XP to ${updated.name}! New total: ${com.example.ui.screens.student.formatAvatarPointsFull(updated.xpPoints)} XP"
                } else {
                    statusMsg = "Unable to add XP to ${latest.name}. Please refresh and try again."
                }
            }
        )
    }

    studentForKudos?.let { s ->
        val latest = students.firstOrNull { it.id == s.id } ?: s
        com.example.ui.screens.student.SendKudosDialog(
            student = latest,
            isSending = isSendingKudos,
            onDismiss = { if (!isSendingKudos) studentForKudos = null },
            onSend = { emoji, sticker, message ->
                isSendingKudos = true
                viewModel.sendTeacherKudos(
                    studentId = latest.id,
                    studentName = latest.name,
                    studentEmail = latest.email,
                    emoji = emoji,
                    sticker = sticker,
                    message = message
                ) { ok ->
                    isSendingKudos = false
                    studentForKudos = null
                    statusMsg = if (ok) {
                        "Sent $emoji $sticker shoutout to ${latest.name}!"
                    } else {
                        "Saved shoutout locally for ${latest.name}; will appear after sync."
                    }
                }
            }
        )
    }
}

// -------------------------------------------------------------
// ADMIN GAMES & CURRICULUM MANAGEMENT
// -------------------------------------------------------------
@Composable
fun AdminGamesManagement(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    var selectedCategory by remember { mutableStateOf(GameCategoryFilter.WORD_MATCH) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeEditingChallenge by remember { mutableStateOf<ActiveEditingChallenge?>(null) }
    var selectedVocabActivityFilter by remember { mutableStateOf<VocabularyActivityType?>(null) }
    var editingVocabModeConfig by remember { mutableStateOf<VocabularyModeConfig?>(null) }
    var showCreateVocabChallengeDialog by remember { mutableStateOf(false) }
    var editingVocabChallenge by remember { mutableStateOf<WordMatchChallenge?>(null) }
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

    val wordMatches by viewModel.wordMatchChallenges.collectAsState()
    val vocabularyModeConfigs by viewModel.vocabularyModeConfigs.collectAsState()
    val filteredWordMatches = remember(wordMatches, selectedVocabActivityFilter) {
        if (selectedVocabActivityFilter == null) wordMatches
        else wordMatches.filter { VocabularyActivityType.fromName(it.activityType) == selectedVocabActivityFilter }
    }
    val missingLetters by viewModel.missingLettersChallenges.collectAsState()
    val sentenceBuilders by viewModel.sentenceBuilderChallenges.collectAsState()
    val listenChooses by viewModel.listenChooseChallenges.collectAsState()
    val pronunciationBattles by viewModel.pronunciationBattleChallenges.collectAsState()
    val fastVocabs by viewModel.fastVocabularyChallenges.collectAsState()
    val grammarChallenges by viewModel.grammarChallenges.collectAsState()
    val pictureVocabs by viewModel.pictureVocabChallenges.collectAsState()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("admin_games_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PastelTokens.PrimaryPurpleVerticalGrad),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🎮", fontSize = 21.sp)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Curriculum Games Hub Manager",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.5.sp,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Institutional repository of arcade games",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText,
                                maxLines = 1
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (selectedCategory == GameCategoryFilter.WORD_MATCH) {
                                showCreateVocabChallengeDialog = true
                            } else {
                                showCreateDialog = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text("New", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                    }
                }
            }
        }

        // Category Switcher
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(GameCategoryFilter.values()) { cat ->
                    val isSel = selectedCategory == cat
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSel) PastelTokens.RoyalPurple else Color.White.copy(alpha = 0.92f),
                        shadowElevation = if (isSel) 6.dp else 2.dp,
                        border = BorderStroke(1.2.dp, if (isSel) Color.White.copy(alpha = 0.5f) else PastelTokens.CardBorderStrong),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedCategory = cat }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(cat.emoji, fontSize = 16.sp)
                            Text(
                                cat.title,
                                fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Prominent "+ Add New Challenge / Game" vibrant pastel banner card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.4.dp, Color.White.copy(alpha = 0.8f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (selectedCategory == GameCategoryFilter.WORD_MATCH) {
                            showCreateVocabChallengeDialog = true
                        } else {
                            showCreateDialog = true
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PastelTokens.PrimaryPurpleGrad)
                        .padding(14.dp),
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
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "+ Add New ${selectedCategory.title} Question",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                "Author questions and immediately deploy to student arcade",
                                fontSize = 11.sp,
                                color = Color(0xFFF3E8FF),
                                maxLines = 1
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (selectedCategory == GameCategoryFilter.WORD_MATCH) {
                                showCreateVocabChallengeDialog = true
                            } else {
                                showCreateDialog = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = PastelTokens.RoyalPurple),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Add New", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = PastelTokens.RoyalPurple, maxLines = 1)
                    }
                }
            }
        }

        statusMsg?.let { msg ->
            item {
                val isError = msg.contains("failed", ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isError) Color(0xFFFEE2E2) else Color(0xFFDCFCE7),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            color = if (isError) CoralAccent else EmeraldSuccess,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { statusMsg = null },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss status notice",
                                tint = if (isError) CoralAccent else EmeraldSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Category Content with Edit & Delete support
        when (selectedCategory) {
            GameCategoryFilter.WORD_MATCH -> {
                item {
                    TeacherVocabularyChallengeManagementHeader(
                        modeConfigs = vocabularyModeConfigs,
                        allChallenges = wordMatches,
                        selectedFilter = selectedVocabActivityFilter,
                        onSelectFilter = { selectedVocabActivityFilter = it },
                        onToggleModeEnabled = { cfg, enabled ->
                            viewModel.updateVocabularyModeConfig(cfg.copy(isEnabled = enabled))
                            statusMsg = if (enabled) {
                                "Dean Arthur Pendelton enabled '${cfg.title}'."
                            } else {
                                "Dean Arthur Pendelton disabled '${cfg.title}'."
                            }
                        },
                        onEditModeConfig = { cfg -> editingVocabModeConfig = cfg }
                    )
                }
                item {
                    val filterLabel = selectedVocabActivityFilter?.let { "${it.title} Items" } ?: "Vocabulary Challenge Items"
                    Text("$filterLabel (${filteredWordMatches.size})", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = PastelTokens.DeepIndigoText)
                }
                items(filteredWordMatches, key = { it.id }) { item ->
                    val (cardTitle, cardSubtitle, cardTag) = formatVocabularyChallengeCardContent(item)
                    GameItemCard(
                        title = cardTitle,
                        subtitle = cardSubtitle,
                        tag = cardTag,
                        createdBy = item.createdBy,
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
                item { Text("Missing Letters Challenges (${missingLetters.size} active)", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = PastelTokens.DeepIndigoText) }
                item(key = "admin_missing_letters_rewards_settings") {
                    com.example.ui.screens.teacher.GameRewardSettingsCard(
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
                items(missingLetters) { item ->
                    GameItemCard(
                        title = item.fullWord,
                        subtitle = "Clue: ${item.hint}",
                        tag = "+${item.xpReward} XP • +${item.coinReward} Coins • ${item.category}",
                        createdBy = item.createdBy,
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
                                    statusMsg = "Dean Arthur Pendelton updated '${f1.uppercase()}' (+$xp XP • +$coins Coins) in '$cat'!"
                                }
                            )
                        },
                        onDelete = { viewModel.deleteMissingLettersChallenge(item.id) }
                    )
                }
            }
            GameCategoryFilter.SENTENCE_BUILDER -> {
                item { Text("Sentence Builder Challenges (${sentenceBuilders.size} active)", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = PastelTokens.DeepIndigoText) }
                items(sentenceBuilders) { item ->
                    GameItemCard(
                        title = item.targetSentence,
                        subtitle = "Hint: ${item.hint}" + if (item.assameseTranslation.isNotBlank()) "\n🇮🇳 অসমীয়া: ${item.assameseTranslation}" else "",
                        tag = "Syntax Assembly",
                        createdBy = item.createdBy,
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
                                    statusMsg = "Dean Arthur Pendelton updated sentence builder challenge!"
                                }
                            )
                        },
                        onDelete = { viewModel.deleteSentenceBuilderChallenge(item.id) }
                    )
                }
            }
            GameCategoryFilter.LISTEN_CHOOSE -> {
                item { Text("Listen & Choose Challenges (${listenChooses.size} items)", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = PastelTokens.DeepIndigoText) }
                item(key = "admin_listen_choose_rewards_settings") {
                    com.example.ui.screens.teacher.GameRewardSettingsCard(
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
                items(listenChooses) { item ->
                    GameItemCard(
                        title = item.question,
                        subtitle = "Audio: \"${item.audioScript}\"",
                        tag = "+${item.xpReward} XP • +${item.coinReward} Coins • Answer: ${item.options.getOrNull(item.correctIndex) ?: ""}",
                        createdBy = item.createdBy,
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
                                    statusMsg = "Dean Arthur Pendelton updated Listen & Choose (+$xp XP • +$coins Coins)!"
                                }
                            )
                        },
                        onDelete = { viewModel.deleteListenChooseChallenge(item.id) }
                    )
                }
            }
            GameCategoryFilter.PRONUNCIATION_BATTLE -> {
                item { Text("Pronunciation Battles (${pronunciationBattles.size} challenges)", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = PastelTokens.DeepIndigoText) }
                item(key = "admin_pronunciation_battle_rewards_settings") {
                    com.example.ui.screens.teacher.GameRewardSettingsCard(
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
                items(pronunciationBattles) { item ->
                    GameItemCard(
                        title = item.challengeSentence,
                        subtitle = "Phoneme Focus: ${item.targetPhonemeFocus}",
                        tag = "+${item.xpReward} XP • +${item.coinReward} Coins • Target: ${item.passingScore}% (${item.difficulty})",
                        createdBy = item.createdBy,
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
                                    statusMsg = "Dean Arthur Pendelton updated Pronunciation Battle (+$xp XP • +$coins Coins)!"
                                }
                            )
                        },
                        onDelete = { viewModel.deletePronunciationBattleChallenge(item.id) }
                    )
                }
            }
            GameCategoryFilter.FAST_VOCABULARY -> {
                item { Text("Fast Vocabulary Blitzes (${fastVocabs.size} drills)", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = PastelTokens.DeepIndigoText) }
                items(fastVocabs) { item ->
                    GameItemCard(
                        title = item.word,
                        subtitle = item.prompt,
                        tag = "Answer: ${item.options.getOrNull(item.correctIndex) ?: ""}",
                        createdBy = item.createdBy,
                        onPlayAudio = { viewModel.speakAudio(item.word) },
                        onEdit = {
                            activeEditingChallenge = ActiveEditingChallenge(
                                category = GameCategoryFilter.FAST_VOCABULARY,
                                id = item.id,
                                field1 = item.word,
                                field2 = item.prompt,
                                field3 = item.options.getOrNull(0) ?: "",
                                field4 = item.options.getOrNull(1) ?: "",
                                field5 = item.options.getOrNull(2) ?: "",
                                onSave = { f1, f2, f3, f4, f5 ->
                                    val opts = listOf(f3, f4, f5)
                                    viewModel.updateFastVocabularyChallenge(item.copy(word = f1, prompt = f2, options = opts))
                                    statusMsg = "Dean Arthur Pendelton updated fast vocabulary item '${f1}'!"
                                }
                            )
                        },
                        onDelete = { viewModel.deleteFastVocabularyChallenge(item.id) }
                    )
                }
            }
            GameCategoryFilter.GRAMMAR_CHALLENGE -> {
                item { Text("Grammar Master Challenges (${grammarChallenges.size} questions)", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = PastelTokens.DeepIndigoText) }
                items(grammarChallenges) { item ->
                    GameItemCard(
                        title = item.question,
                        subtitle = "Rule: ${item.explanation}",
                        tag = item.category,
                        createdBy = item.createdBy,
                        onPlayAudio = { viewModel.speakAudio(item.question) },
                        onEdit = {
                            activeEditingChallenge = ActiveEditingChallenge(
                                category = GameCategoryFilter.GRAMMAR_CHALLENGE,
                                id = item.id,
                                field1 = item.question,
                                field2 = item.options.getOrNull(0) ?: "",
                                field3 = item.options.getOrNull(1) ?: "",
                                field4 = item.options.getOrNull(2) ?: "",
                                field5 = item.explanation,
                                onSave = { f1, f2, f3, f4, f5 ->
                                    val opts = listOf(f2, f3, f4)
                                    viewModel.updateGrammarChallenge(item.copy(question = f1, options = opts, explanation = f5))
                                    statusMsg = "Dean Arthur Pendelton updated grammar challenge question!"
                                }
                            )
                        },
                        onDelete = { viewModel.deleteGrammarChallenge(item.id) }
                    )
                }
            }
            GameCategoryFilter.PICTURE_VOCAB -> {
                item { Text("Picture Vocabulary (${pictureVocabs.size} items)", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = PastelTokens.DeepIndigoText) }
                item(key = "admin_picture_vocab_rewards_settings") {
                    com.example.ui.screens.teacher.PictureVocabRewardSettingsCard(
                        items = pictureVocabs,
                        onApplyToAll = { xp, coins ->
                            val count = viewModel.updateAllPictureVocabRewards(xp, coins)
                            statusMsg = "Updated rewards to +$xp XP & +$coins Coins for all $count Picture Vocabulary items!"
                        }
                    )
                }
                items(pictureVocabs) { item ->
                    GameItemCard(
                        title = "${item.emoji} ${item.word}",
                        subtitle = "${item.phonetic} • ${item.clue}",
                        tag = "+${item.xpReward} XP • +${item.coinReward} Coins • ${item.options.joinToString(", ")}",
                        createdBy = item.createdBy,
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
                                    statusMsg = "Dean Arthur Pendelton updated '${f1.trim()}' (+$xp XP • +$coins Coins)!"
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

    if (showCreateDialog) {
        CreateGameChallengeDialog(
            category = selectedCategory,
            authorName = "Dean Arthur Pendelton",
            onDismiss = { showCreateDialog = false },
            onCreated = {
                statusMsg = "Dean Arthur Pendelton published new challenge to ${selectedCategory.title}!"
                showCreateDialog = false
            },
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
                statusMsg = "Dean Arthur Pendelton updated '${updated.title}' mode settings!"
                editingVocabModeConfig = null
            }
        )
    }

    if (showCreateVocabChallengeDialog) {
        VocabularyChallengeEditorDialog(
            initialItem = null,
            defaultActivityType = selectedVocabActivityFilter ?: VocabularyActivityType.PICTURE_MATCHING,
            onDismiss = { showCreateVocabChallengeDialog = false },
            onSave = { word, definition, category, activityType, emoji, synonym, antonym, distractors, scrambleHint, keepOpen ->
                viewModel.addWordMatchChallenge(
                    word = word,
                    definition = definition,
                    category = category,
                    createdBy = "Dean Arthur Pendelton",
                    activityType = activityType.name,
                    pictureEmoji = emoji,
                    synonym = synonym,
                    antonym = antonym,
                    distractors = distractors,
                    scrambleHint = scrambleHint
                )
                statusMsg = "Dean Arthur Pendelton published '$word' to ${activityType.title}!"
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
                statusMsg = "Dean Arthur Pendelton updated '$word' (${activityType.title})!"
                editingVocabChallenge = null
            }
        )
    }
}

// -------------------------------------------------------------
// ADMIN TEACHERS MANAGEMENT
// -------------------------------------------------------------
@Composable
fun AdminTeachersManagement(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val teachers by viewModel.adminTeachers.collectAsState()
    var showAddTeacherDialog by remember { mutableStateOf(false) }
    var selectedTeacherForEdit by remember { mutableStateOf<User?>(null) }
    var teacherToDelete by remember { mutableStateOf<User?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val filteredTeachers = remember(teachers, searchQuery) {
        if (searchQuery.isBlank()) teachers
        else teachers.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                    it.email.contains(searchQuery, ignoreCase = true) ||
                    it.batch.contains(searchQuery, ignoreCase = true) ||
                    it.id.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("admin_teachers_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header Card with Add and Switch options
        item {
            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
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
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(PastelTokens.PrimaryPurpleVerticalGrad),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("👨‍🏫", fontSize = 21.sp)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "Faculty & Instructors (${teachers.size})",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = PastelTokens.DeepIndigoText,
                                    maxLines = 1
                                )
                                Text(
                                    "Edit, delete & configure instructor permissions",
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText,
                                    maxLines = 1
                                )
                            }
                        }

                        Button(
                            onClick = { showAddTeacherDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("add_teacher_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text("Add", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                        }
                    }

                    // Direct Quick Switch to Teacher Panel without PIN
                    OutlinedButton(
                        onClick = { viewModel.switchRole(Role.TEACHER) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("admin_switch_to_teacher_portal_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PastelTokens.TintLavenderBg.copy(alpha = 0.7f),
                            contentColor = PastelTokens.RoyalPurple
                        ),
                        border = BorderStroke(1.2.dp, PastelTokens.SoftViolet)
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp), tint = PastelTokens.RoyalPurple)
                        Spacer(Modifier.width(6.dp))
                        Text("Switch to Teacher Panel (Direct Access • No PIN)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                    }

                    // Direct Quick Switch to Student Panel without PIN
                    OutlinedButton(
                        onClick = { viewModel.switchRole(Role.STUDENT) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("admin_switch_to_student_portal_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PastelTokens.TintBlueBg.copy(alpha = 0.8f),
                            contentColor = PastelTokens.SkyBlueDeep
                        ),
                        border = BorderStroke(1.2.dp, PastelTokens.SkyBlue)
                    ) {
                        Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(16.dp), tint = PastelTokens.SkyBlueDeep)
                        Spacer(Modifier.width(6.dp))
                        Text("Switch to Student Panel (Direct Access • Preview as Student)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PastelTokens.SkyBlueDeep)
                    }
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                placeholder = { Text("Search faculty by name, email, or department...", fontSize = 13.sp, color = PastelTokens.MutedLavenderText) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear", tint = PastelTokens.MidVioletText)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PastelTokens.RoyalPurple,
                    unfocusedBorderColor = PastelTokens.CardBorderStrong,
                    focusedTextColor = PastelTokens.DeepIndigoText,
                    unfocusedTextColor = PastelTokens.DeepIndigoText,
                    cursorColor = PastelTokens.RoyalPurple,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White.copy(alpha = 0.92f)
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true
            )
        }

        statusMsg?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PastelTokens.TintGreenBg,
                    border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(msg, color = Color(0xFF065F46), fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { statusMsg = null }, modifier = Modifier.minimumInteractiveComponentSize().size(28.dp)) {
                            Icon(Icons.Filled.Clear, contentDescription = "Dismiss", tint = Color(0xFF065F46), modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        if (filteredTeachers.isEmpty()) {
            item {
                PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("👨‍🏫", fontSize = 36.sp)
                        Text("No faculty members found", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = PastelTokens.DeepIndigoText)
                        Text("Try a different search term or add a new teacher above.", fontSize = 12.sp, color = PastelTokens.MidVioletText)
                    }
                }
            }
        }

        items(filteredTeachers, key = { it.id }) { t ->
            PastelGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teacher_card_${t.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(PastelTokens.TintLavenderBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(t.avatarEmoji, fontSize = 26.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(t.name, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = PastelTokens.DeepIndigoText)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (t.isActive) PastelTokens.TintGreenBg else Color(0xFFF3F4F6)
                                ) {
                                    Text(
                                        if (t.isActive) "Active Faculty" else "Inactive",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (t.isActive) Color(0xFF047857) else PastelTokens.MutedLavenderText,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(t.email, fontSize = 12.sp, color = PastelTokens.MidVioletText)
                            Text("Assigned Department: ${t.batch}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.RoyalPurple)
                            Text("ID: ${t.id}", fontSize = 10.sp, color = PastelTokens.MutedLavenderText)
                        }

                        // Toggle Active Status
                        Switch(
                            checked = t.isActive,
                            onCheckedChange = { viewModel.toggleTeacherActive(t.id) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PastelTokens.RoyalPurple,
                                uncheckedThumbColor = PastelTokens.RoyalPurple,
                                uncheckedTrackColor = PastelTokens.TintLavenderBg
                            )
                        )
                    }

                    // Security PIN Info Badge
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PastelTokens.BgSoftLavender.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, PastelTokens.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(14.dp))
                                Text(
                                    "Security PIN: ",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PastelTokens.MidVioletText
                                )
                                Text(
                                    t.securityPin.ifBlank { "7321" },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PastelTokens.RoyalPurple
                                )
                            }
                            Text("Used for teacher login", fontSize = 10.sp, color = PastelTokens.MutedLavenderText)
                        }
                    }

                    // Action Buttons: Edit and Delete
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { selectedTeacherForEdit = t },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, PastelTokens.SoftViolet),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = PastelTokens.RoyalPurple
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("edit_teacher_button_${t.id}"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = PastelTokens.RoyalPurple)
                            Spacer(Modifier.width(4.dp))
                            Text("Edit Teacher", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                        }

                        IconButton(
                            onClick = { teacherToDelete = t },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(Color(0xFFFFE4EC))
                                .testTag("delete_teacher_button_${t.id}")
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete Teacher",
                                tint = Color(0xFFBE123C),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Add Teacher Dialog
    if (showAddTeacherDialog) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var department by remember { mutableStateOf("Spoken English Dept") }
        var securityPin by remember { mutableStateOf("") }
        var pinVisible by remember { mutableStateOf(false) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddTeacherDialog = false },
            containerColor = Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("👨‍🏫", fontSize = 22.sp)
                    Text("Add Faculty Instructor", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = PastelTokens.DeepIndigoText)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorMsg = null
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText),
                        label = { Text("Teacher Name", color = PastelTokens.MidVioletText) },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMsg = null
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText),
                        label = { Text("Institutional Email", color = PastelTokens.MidVioletText) },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = department,
                        onValueChange = {
                            department = it
                            errorMsg = null
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText),
                        label = { Text("Department / Cohort", color = PastelTokens.MidVioletText) },
                        leadingIcon = { Icon(Icons.Rounded.School, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = securityPin,
                        onValueChange = {
                            securityPin = it
                            errorMsg = null
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText),
                        label = { Text("Set Security PIN", color = PastelTokens.MidVioletText) },
                        placeholder = { Text("e.g. 4-6 digit numeric PIN", color = PastelTokens.MutedLavenderText) },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                        trailingIcon = {
                            IconButton(onClick = { pinVisible = !pinVisible }) {
                                Icon(
                                    imageVector = if (pinVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = if (pinVisible) "Hide PIN" else "Show PIN",
                                    tint = PastelTokens.MidVioletText
                                )
                            }
                        },
                        visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        supportingText = {
                            Text("Assigned PIN for teacher to sign into teacher panel.", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (errorMsg != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFFE4EC),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg ?: "",
                                color = Color(0xFFBE123C),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isBlank() || email.isBlank()) {
                            errorMsg = "Please enter both teacher name and institutional email."
                        } else if (securityPin.trim().length < 4) {
                            errorMsg = "Security PIN must be at least 4 digits."
                        } else {
                            viewModel.addTeacher(name, email, department, securityPin)
                            statusMsg = "Added $name to Academic Faculty with custom Security PIN!"
                            showAddTeacherDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Register Teacher", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTeacherDialog = false }) { Text("Cancel", color = PastelTokens.MidVioletText) }
            }
        )
    }

    // Edit Teacher Dialog
    selectedTeacherForEdit?.let { teacher ->
        var editName by remember { mutableStateOf(teacher.name) }
        var editEmail by remember { mutableStateOf(teacher.email) }
        var editDept by remember { mutableStateOf(teacher.batch) }
        var editPin by remember { mutableStateOf(teacher.securityPin.ifBlank { "7321" }) }
        var editPinVisible by remember { mutableStateOf(false) }
        var editActive by remember { mutableStateOf(teacher.isActive) }
        var editAvatar by remember { mutableStateOf(teacher.avatarEmoji) }
        var editErrorMsg by remember { mutableStateOf<String?>(null) }

        val emojiOptions = listOf("👩‍🏫", "👨‍🏫", "👩‍💼", "🧑‍🏫", "🎓", "🦉")

        AlertDialog(
            onDismissRequest = { selectedTeacherForEdit = null },
            containerColor = Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(editAvatar, fontSize = 22.sp)
                    Text("Edit Teacher Details", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = PastelTokens.DeepIndigoText)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Emoji Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        emojiOptions.forEach { emoji ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (editAvatar == emoji) PastelTokens.TintLavenderBg else Color.Transparent
                                    )
                                    .border(
                                        width = if (editAvatar == emoji) 1.5.dp else 0.dp,
                                        color = if (editAvatar == emoji) PastelTokens.RoyalPurple else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { editAvatar = emoji },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 20.sp)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editName,
                        onValueChange = {
                            editName = it
                            editErrorMsg = null
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText),
                        label = { Text("Teacher Full Name", color = PastelTokens.MidVioletText) },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editEmail,
                        onValueChange = {
                            editEmail = it
                            editErrorMsg = null
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText),
                        label = { Text("Institutional Email", color = PastelTokens.MidVioletText) },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editDept,
                        onValueChange = {
                            editDept = it
                            editErrorMsg = null
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText),
                        label = { Text("Department / Cohort", color = PastelTokens.MidVioletText) },
                        leadingIcon = { Icon(Icons.Rounded.School, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editPin,
                        onValueChange = {
                            editPin = it
                            editErrorMsg = null
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(color = PastelTokens.DeepIndigoText),
                        label = { Text("Security PIN", color = PastelTokens.MidVioletText) },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = PastelTokens.RoyalPurple) },
                        trailingIcon = {
                            IconButton(onClick = { editPinVisible = !editPinVisible }) {
                                Icon(
                                    imageVector = if (editPinVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = if (editPinVisible) "Hide PIN" else "Show PIN",
                                    tint = PastelTokens.MidVioletText
                                )
                            }
                        },
                        visualTransformation = if (editPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        supportingText = {
                            Text("Security PIN used to unlock Teacher panel.", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Active Faculty Status", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText)
                        Switch(
                            checked = editActive,
                            onCheckedChange = { editActive = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PastelTokens.RoyalPurple
                            )
                        )
                    }

                    if (editErrorMsg != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFFE4EC),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = editErrorMsg ?: "",
                                color = Color(0xFFBE123C),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editName.isBlank() || editEmail.isBlank()) {
                            editErrorMsg = "Please enter both teacher name and email."
                        } else if (editPin.trim().length < 4) {
                            editErrorMsg = "Security PIN must be at least 4 digits."
                        } else {
                            val updated = teacher.copy(
                                name = editName.trim(),
                                email = editEmail.trim(),
                                batch = editDept.trim().ifBlank { "Spoken English Dept" },
                                securityPin = editPin.trim(),
                                avatarEmoji = editAvatar,
                                isActive = editActive
                            )
                            viewModel.updateTeacher(updated)
                            statusMsg = "Updated ${updated.name} successfully!"
                            selectedTeacherForEdit = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("save_teacher_edits_button")
                ) {
                    Text("Save Changes", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedTeacherForEdit = null }) {
                    Text("Cancel", color = PastelTokens.MidVioletText)
                }
            }
        )
    }

    // Delete Teacher Confirmation Dialog
    teacherToDelete?.let { teacher ->
        AlertDialog(
            onDismissRequest = { teacherToDelete = null },
            containerColor = Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = Color(0xFFBE123C))
                    Text("Delete Faculty Teacher", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = PastelTokens.DeepIndigoText)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Are you sure you want to remove ${teacher.name} (${teacher.email}) from faculty?",
                        fontSize = 14.sp,
                        color = PastelTokens.DeepIndigoText
                    )
                    Text(
                        "This will revoke their access to the Teacher Panel and assignments. This action cannot be undone.",
                        fontSize = 12.sp,
                        color = PastelTokens.MidVioletText
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTeacher(teacher.id)
                        statusMsg = "Removed ${teacher.name} from faculty."
                        teacherToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.SoftRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_delete_teacher_button")
                ) {
                    Text("Delete Teacher", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { teacherToDelete = null }) {
                    Text("Cancel", color = PastelTokens.MidVioletText)
                }
            }
        )
    }
}

// -------------------------------------------------------------
// ADMIN CURRICULUM MANAGEMENT
// -------------------------------------------------------------
enum class AdminCurriculumSection(val title: String, val emoji: String) {
    COURSES("CEFR Framework", "📚"),
    EXAMS("Exams & Results", "📝"),
    SPEAKING("AI Speaking", "🎙️"),
    PHONETICS("Phonetics & Drills", "🎯"),
    ADVENTURE("English Adventure", "🗺️")
}

@Composable
fun AdminCurriculumManagement(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val adminSpeakingSection by viewModel.adminSpeakingSection.collectAsState()
    var selectedSection by remember { mutableStateOf(AdminCurriculumSection.COURSES) }

    LaunchedEffect(adminSpeakingSection) {
        selectedSection = when (adminSpeakingSection) {
            AdminSpeakingSection.SPEAKING_PROMPTS -> AdminCurriculumSection.SPEAKING
            AdminSpeakingSection.PHONETICS_DRILLS -> AdminCurriculumSection.PHONETICS
            AdminSpeakingSection.ADVENTURE_WORLDS -> AdminCurriculumSection.ADVENTURE
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
    ) {
        // Top Section Selector for Admin (frosted white pill bar matching Student Panel)
        Surface(
            color = Color.White.copy(alpha = 0.92f),
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 6.dp,
            border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AdminCurriculumSection.values().forEach { sec ->
                    val isSel = selectedSection == sec
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSel) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.dp,
                            if (isSel) PastelTokens.RoyalPurple else PastelTokens.CardBorder
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedSection = sec }
                            .testTag("admin_curriculum_section_${sec.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(sec.emoji, fontSize = 14.sp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = sec.title,
                                fontSize = 12.sp,
                                fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSel) Color.White else PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        when (selectedSection) {
            AdminCurriculumSection.COURSES -> {
                AdminCurriculumFrameworkView(viewModel = viewModel, modifier = Modifier.weight(1f))
            }
            AdminCurriculumSection.EXAMS -> {
                com.example.ui.screens.teacher.TeacherExamsManagementScreen(
                    viewModel = viewModel,
                    modifier = Modifier.weight(1f)
                )
            }
            AdminCurriculumSection.SPEAKING -> {
                SpeakingAndPhoneticsManagement(
                    viewModel = viewModel,
                    userRole = Role.ADMIN,
                    modifier = Modifier.weight(1f),
                    initialTab = SpeakingManageTab.SPEAKING_PROMPTS
                )
            }
            AdminCurriculumSection.PHONETICS -> {
                SpeakingAndPhoneticsManagement(
                    viewModel = viewModel,
                    userRole = Role.ADMIN,
                    modifier = Modifier.weight(1f),
                    initialTab = SpeakingManageTab.PHONETICS_DRILLS
                )
            }
            AdminCurriculumSection.ADVENTURE -> {
                com.example.ui.screens.common.AdventureWorldsManagementList(
                    viewModel = viewModel,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}


@Composable
fun AdminCurriculumFrameworkView(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val levels = LearningLevel.values()
    var exportToast by remember { mutableStateOf<String?>(null) }
    var notificationsEnabled by remember { mutableStateOf(true) }
    var offlineSyncEnabled by remember { mutableStateOf(true) }
    val supabaseStatus by viewModel.supabaseStatus.collectAsState()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PastelTokens.PrimaryPurpleVerticalGrad),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("📚", fontSize = 21.sp)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Course Curriculum",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1
                            )
                            Text(
                                "CEFR framework & speaking levels",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText,
                                maxLines = 1
                            )
                        }
                    }

                    Button(
                        onClick = { exportToast = "Report exported to Speakly_Academic_Audit.pdf" },
                        colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text("Export", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                    }
                }
            }
        }

        exportToast?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PastelTokens.TintBlueBg,
                    border = BorderStroke(1.dp, PastelTokens.SkyBlue.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, color = PastelTokens.SkyBlueDeep, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                }
            }
        }

        items(levels) { lvl ->
            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(PastelTokens.PrimaryPurpleVerticalGrad)
                        ) {
                            Text(
                                lvl.cefr,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                lvl.displayName,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1
                            )
                            Text(
                                "18 Lessons • 42 Speaking Tasks",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PastelTokens.TintGreenBg,
                        border = BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.4f))
                    ) {
                        Text(
                            "Published",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF047857),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        item {
            Text(
                "Institutional Governance & Synchronization",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                color = PastelTokens.DeepIndigoText
            )
        }

        item {
            PastelGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Automated Daily Reminders", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PastelTokens.DeepIndigoText)
                            Text("Push notification reminders for student streaks", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                        }
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { notificationsEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PastelTokens.RoyalPurple
                            )
                        )
                    }

                    HorizontalDivider(color = PastelTokens.CardBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Offline Data Synchronization", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PastelTokens.DeepIndigoText)
                            Text("Automatic background sync when device reconnects", fontSize = 11.sp, color = PastelTokens.MidVioletText)
                        }
                        Switch(
                            checked = offlineSyncEnabled,
                            onCheckedChange = { offlineSyncEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PastelTokens.RoyalPurple
                            )
                        )
                    }

                    HorizontalDivider(color = PastelTokens.CardBorder)

                    val isDbConnected = supabaseStatus is com.example.data.remote.SupabaseConnectionState.Connected
                    val isDbConnecting = supabaseStatus is com.example.data.remote.SupabaseConnectionState.Connecting
                    val isDbError = supabaseStatus is com.example.data.remote.SupabaseConnectionState.Error
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Supabase Cloud Database", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PastelTokens.DeepIndigoText)
                            Text(
                                text = when (val status = supabaseStatus) {
                                    is com.example.data.remote.SupabaseConnectionState.Connected ->
                                        "Connected • ${status.url.removePrefix("https://").removePrefix("http://")}"
                                    is com.example.data.remote.SupabaseConnectionState.Connecting ->
                                        "Testing connection to Supabase..."
                                    is com.example.data.remote.SupabaseConnectionState.Error ->
                                        "Connection failed • Tap to retry"
                                    is com.example.data.remote.SupabaseConnectionState.Disconnected ->
                                        "External PostgreSQL tables & student metrics sync"
                                },
                                fontSize = 11.sp,
                                color = when {
                                    isDbConnected -> Color(0xFF047857)
                                    isDbConnecting -> Color(0xFFB45309)
                                    isDbError -> Color(0xFFBE123C)
                                    else -> PastelTokens.MidVioletText
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { viewModel.toggleSupabaseModal(true) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    isDbConnected -> PastelTokens.MintGreenDeep
                                    isDbError -> PastelTokens.SoftRed
                                    else -> PastelTokens.RoyalPurple
                                }
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            if (isDbConnected) {
                                Icon(
                                    Icons.Filled.CloudDone,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                text = when {
                                    isDbConnected -> "Connected"
                                    isDbConnecting -> "Connecting..."
                                    isDbError -> "Retry DB"
                                    else -> "Connect DB"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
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

// -------------------------------------------------------------
// REUSABLE DASHBOARD CARDS
// -------------------------------------------------------------
@Composable
fun GoldenAcademicShieldEmblem(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFBBF24),
                        Color(0xFFD97706),
                        Color(0xFF92400E)
                    )
                )
            )
            .border(2.5.dp, Color(0xFFFDE68A), CircleShape)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            // Inner golden ring
            drawCircle(
                color = Color(0xFFFDE68A).copy(alpha = 0.5f),
                radius = w * 0.44f,
                style = Stroke(width = 1.5f)
            )

            // Shield Path
            val shieldW = w * 0.58f
            val shieldH = h * 0.65f
            val sx = (w - shieldW) / 2f
            val sy = (h - shieldH) / 2f + 2f

            val shieldPath = Path().apply {
                moveTo(sx, sy)
                lineTo(sx + shieldW, sy)
                lineTo(sx + shieldW, sy + shieldH * 0.55f)
                cubicTo(
                    sx + shieldW, sy + shieldH * 0.85f,
                    cx, sy + shieldH,
                    cx, sy + shieldH
                )
                cubicTo(
                    cx, sy + shieldH,
                    sx, sy + shieldH * 0.85f,
                    sx, sy + shieldH * 0.55f
                )
                close()
            }

            // Fill Shield with Royal Blue Gradient
            drawPath(
                path = shieldPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF2563EB), Color(0xFF1E3A8A)),
                    startY = sy,
                    endY = sy + shieldH
                )
            )

            // Shield Golden Border
            drawPath(
                path = shieldPath,
                color = Color(0xFFFDE68A),
                style = Stroke(width = 2f)
            )

            // Laurel dots along outer rim
            val laurelColor = Color(0xFFFEF08A)
            for (angle in listOf(-140f, -115f, -90f, -65f, -40f, 40f, 65f, 90f, 115f, 140f)) {
                val rad = Math.toRadians(angle.toDouble())
                val r = w * 0.40f
                val lx = cx + (r * Math.cos(rad)).toFloat()
                val ly = cy + (r * Math.sin(rad)).toFloat()
                drawCircle(
                    color = laurelColor,
                    radius = 2.2f,
                    center = Offset(lx, ly)
                )
            }
        }

        // Open book icon inside the shield
        Icon(
            imageVector = Icons.Rounded.MenuBook,
            contentDescription = null,
            tint = Color(0xFFF0F9FF),
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun UniversityBuildingIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val shrubColorDark = Color(0xFF059669)
        val shrubColorLight = Color(0xFF10B981)
        val buildingBaseColor = Color(0xFF818CF8)
        val buildingLightColor = Color(0xFFE0E7FF)
        val columnHighlight = Color(0xFFFFFFFF)
        val columnShadow = Color(0xFF6366F1)
        val roofColor = Color(0xFFC7D2FE)
        val pedimentBorder = Color(0xFFE0E7FF)
        val flagPoleColor = Color(0xFFE2E8F0)

        // 1. Shrubbery mounds at left and right base
        drawCircle(
            color = shrubColorDark,
            radius = w * 0.12f,
            center = Offset(w * 0.12f, h * 0.82f)
        )
        drawCircle(
            color = shrubColorLight,
            radius = w * 0.09f,
            center = Offset(w * 0.18f, h * 0.85f)
        )
        drawCircle(
            color = shrubColorDark,
            radius = w * 0.12f,
            center = Offset(w * 0.88f, h * 0.82f)
        )
        drawCircle(
            color = shrubColorLight,
            radius = w * 0.09f,
            center = Offset(w * 0.82f, h * 0.85f)
        )

        // 2. Front stairs (3 tiers)
        val stepBottom = h * 0.88f
        val stepH = h * 0.035f
        drawRoundRect(
            color = buildingBaseColor.copy(alpha = 0.8f),
            topLeft = Offset(w * 0.10f, stepBottom),
            size = Size(w * 0.80f, stepH),
            cornerRadius = CornerRadius(2f, 2f)
        )
        drawRoundRect(
            color = buildingLightColor.copy(alpha = 0.9f),
            topLeft = Offset(w * 0.14f, stepBottom - stepH),
            size = Size(w * 0.72f, stepH),
            cornerRadius = CornerRadius(2f, 2f)
        )
        drawRoundRect(
            color = columnHighlight,
            topLeft = Offset(w * 0.18f, stepBottom - stepH * 2),
            size = Size(w * 0.64f, stepH),
            cornerRadius = CornerRadius(2f, 2f)
        )

        // 3. Portico back wall & entrance arch
        val porticoTop = h * 0.45f
        val porticoBottom = stepBottom - stepH * 2
        val porticoHeight = porticoBottom - porticoTop
        drawRect(
            color = Color(0xFF1E1B4B).copy(alpha = 0.75f),
            topLeft = Offset(w * 0.20f, porticoTop),
            size = Size(w * 0.60f, porticoHeight)
        )
        val doorW = w * 0.16f
        val doorH = porticoHeight * 0.65f
        val doorX = (w - doorW) / 2f
        val doorY = porticoBottom - doorH
        drawRoundRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(doorX, doorY),
            size = Size(doorW, doorH),
            cornerRadius = CornerRadius(doorW / 2, doorW / 2)
        )

        // 4. Columns (4 classical pillars)
        val numColumns = 4
        val colWidth = w * 0.055f
        val colLeft = w * 0.22f
        val colRight = w * 0.78f - colWidth
        val colSpacing = (colRight - colLeft) / (numColumns - 1)

        for (i in 0 until numColumns) {
            val cx = colLeft + i * colSpacing
            drawRect(
                color = columnHighlight,
                topLeft = Offset(cx - 2f, porticoBottom - 4f),
                size = Size(colWidth + 4f, 4f)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(columnHighlight, buildingLightColor, columnShadow.copy(alpha = 0.7f)),
                    startX = cx,
                    endX = cx + colWidth
                ),
                topLeft = Offset(cx, porticoTop + 5f),
                size = Size(colWidth, porticoHeight - 9f)
            )
            drawRect(
                color = columnHighlight,
                topLeft = Offset(cx - 3f, porticoTop),
                size = Size(colWidth + 6f, 5f)
            )
        }

        // 5. Entablature (horizontal beam above columns)
        val entablatureTop = porticoTop - h * 0.055f
        val entablatureHeight = h * 0.055f
        drawRect(
            color = buildingLightColor,
            topLeft = Offset(w * 0.16f, entablatureTop),
            size = Size(w * 0.68f, entablatureHeight)
        )
        drawLine(
            color = columnShadow,
            start = Offset(w * 0.16f, entablatureTop + entablatureHeight),
            end = Offset(w * 0.84f, entablatureTop + entablatureHeight),
            strokeWidth = 2f
        )

        // 6. Triangular Pediment
        val pedimentTop = h * 0.22f
        val pedimentPath = Path().apply {
            moveTo(w * 0.50f, pedimentTop)
            lineTo(w * 0.86f, entablatureTop)
            lineTo(w * 0.14f, entablatureTop)
            close()
        }
        drawPath(
            path = pedimentPath,
            brush = Brush.verticalGradient(
                colors = listOf(buildingLightColor, roofColor),
                startY = pedimentTop,
                endY = entablatureTop
            )
        )
        drawPath(
            path = pedimentPath,
            color = pedimentBorder,
            style = Stroke(width = 2.5f)
        )

        // 7. Dome / cupola & Flagpole on roof
        val domeW = w * 0.14f
        val domeH = h * 0.08f
        val domeX = (w - domeW) / 2f
        val domeY = pedimentTop - domeH * 0.75f
        drawArc(
            color = columnHighlight,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(domeX, domeY),
            size = Size(domeW, domeH)
        )

        val poleX = w * 0.50f
        val poleTop = h * 0.04f
        drawLine(
            color = flagPoleColor,
            start = Offset(poleX, domeY),
            end = Offset(poleX, poleTop),
            strokeWidth = 2.5f
        )

        // Waving Flag
        val flagPath = Path().apply {
            moveTo(poleX, poleTop)
            cubicTo(
                poleX + w * 0.06f, poleTop - 3f,
                poleX + w * 0.09f, poleTop + 6f,
                poleX + w * 0.14f, poleTop + 2f
            )
            lineTo(poleX + w * 0.14f, poleTop + h * 0.055f)
            cubicTo(
                poleX + w * 0.09f, poleTop + h * 0.055f + 4f,
                poleX + w * 0.06f, poleTop + h * 0.055f - 3f,
                poleX, poleTop + h * 0.055f
            )
            close()
        }
        drawPath(
            path = flagPath,
            color = Color(0xFFF8FAFC)
        )
    }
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
fun AdminKpiCard(
    title: String,
    value: String,
    tag: String,
    growth: String,
    color: Color,
    watermarkIcon: ImageVector,
    modifier: Modifier = Modifier,
    tagIcon: ImageVector? = null,
    statusIcon: ImageVector = Icons.Rounded.Insights,
    statusColor: Color = Color(0xFF4ADE80),
    onClick: (() -> Unit)? = null,
    iconContent: @Composable () -> Unit
) {
    val (bgStart, bgEnd, accentDeep) = when (color) {
        Color(0xFF38BDF8) -> Triple(PastelTokens.TintBlueBg, PastelTokens.TintBlueEnd, Color(0xFF0369A1))
        Color(0xFFA855F7) -> Triple(PastelTokens.TintLavenderBg, PastelTokens.TintLavenderEnd, PastelTokens.RoyalPurple)
        Color(0xFF10B981) -> Triple(PastelTokens.TintGreenBg, PastelTokens.TintGreenEnd, Color(0xFF047857))
        Color(0xFFF59E0B) -> Triple(PastelTokens.TintPeachBg, PastelTokens.TintPeachEnd, Color(0xFFB45309))
        Color(0xFF06B6D4) -> Triple(PastelTokens.TintCyanBg, PastelTokens.TintCyanEnd, Color(0xFF0E7490))
        Color(0xFFFB7185) -> Triple(PastelTokens.TintPinkBg, PastelTokens.TintPinkEnd, Color(0xFFBE123C))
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
            // Soft white fluid wave at bottom
            KpiCardFluidWave(
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .align(Alignment.BottomCenter)
            )

            // Subtle watermark icon in bottom-right corner
            Icon(
                imageVector = watermarkIcon,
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
                // Header Row: Left Vivid Icon Circle + Right Frosted Tag Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(color, accentDeep)
                                )
                            )
                            .border(1.2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        iconContent()
                    }

                    // Tag Pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.86f),
                        border = BorderStroke(1.dp, accentDeep.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (tagIcon != null) {
                                Icon(
                                    imageVector = tagIcon,
                                    contentDescription = null,
                                    tint = accentDeep,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                            Text(
                                text = tag,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentDeep,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Middle Content: Title + Big Deep Indigo Value
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = PastelTokens.MidVioletText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = value,
                        fontFamily = DisplayFontFamily,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Black,
                        color = PastelTokens.DeepIndigoText,
                        maxLines = 1
                    )
                }

                // Bottom row: live breakdown indicator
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
fun RapidOperationCard(
    title: String,
    icon: ImageVector,
    gradient: List<Color>,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 7.dp),
        border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.85f)),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(gradient))
                .padding(vertical = 14.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = title,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    lineHeight = 13.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AdminActivityRow(activity: String, time: String, icon: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PastelTokens.BgSoftLavender.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, fontSize = 15.sp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(activity, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.DeepIndigoText)
            Text(time, fontSize = 10.sp, color = PastelTokens.MidVioletText)
        }
    }
}

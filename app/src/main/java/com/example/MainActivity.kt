package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.Role
import com.example.ui.MainViewModel
import com.example.ui.StudentTab
import com.example.ui.components.*
import com.example.ui.screens.admin.AdminMainScreen
import com.example.ui.screens.student.*
import com.example.ui.screens.teacher.TeacherMainScreen
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.*
import com.example.util.CertificatePdfGenerator
import com.example.util.ExamFocusGuard
import com.example.util.ExamScreenshotProtectionEffect

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                SpeaklyApp()
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        ExamFocusGuard.onUserLeaveHint(isChangingConfigurations = isChangingConfigurations)
    }

    override fun onMultiWindowModeChanged(
        isInMultiWindowMode: Boolean,
        newConfig: android.content.res.Configuration
    ) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        ExamFocusGuard.onMultiWindowChanged(isInMultiWindowMode)
    }
}

@Composable
fun SpeaklyApp(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUser.collectAsState()
    val studentProfile by viewModel.studentProfile.collectAsState()
    val currentStudentTab by viewModel.currentStudentTab.collectAsState()
    val currentTeacherTab by viewModel.currentTeacherTab.collectAsState()
    val currentAdminTab by viewModel.currentAdminTab.collectAsState()
    val showRoleSwitcher by viewModel.showRoleSwitcher.collectAsState()
    val showSupabaseModal by viewModel.showSupabaseModal.collectAsState()
    val supabaseStatus by viewModel.supabaseStatus.collectAsState()
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    val celebrationReward by viewModel.celebrationReward.collectAsState()
    val showAdminCredentialsModal by viewModel.showAdminCredentialsModal.collectAsState()
    val isAdminSession by viewModel.isAdminSession.collectAsState()
    val activeStudentExam by viewModel.activeStudentExam.collectAsState()
    val activeExamReview by viewModel.activeExamReview.collectAsState()
    val activeExamCertificate by viewModel.activeExamCertificate.collectAsState()
    val examAutoSubmitNotice by viewModel.examAutoSubmitNotice.collectAsState()
    val examSubmittedPendingNotice by viewModel.examSubmittedPendingNotice.collectAsState()
    val pendingClassRecap by viewModel.pendingClassRecap.collectAsState()
    val maintenanceMode by viewModel.maintenanceMode.collectAsState()
    val isCheckingMaintenance by viewModel.isCheckingMaintenance.collectAsState()
    val showMaintenancePreview by viewModel.showMaintenancePreview.collectAsState()

    // Prevent screenshots, screen recording, and Recents thumbnails while taking or reviewing an exam
    ExamScreenshotProtectionEffect(enabled = activeStudentExam != null || activeExamReview != null)

    // Runtime Permission for Microphone Audio Recording
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasAudioPermission = isGranted
    }

    LaunchedEffect(Unit) {
        if (!hasAudioPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    if (!isLoggedIn) {
        // Dedicated Login Screen with Student, Teacher, and Admin options
        com.example.ui.screens.auth.LoginScreen(viewModel = viewModel)
    } else if (currentUser.role == Role.STUDENT && !isAdminSession && maintenanceMode.enabled) {
        // Strictly show ONLY Maintenance Mode page for students so zero student screens/downloads run
        MaintenanceModeScreen(
            config = maintenanceMode,
            isChecking = isCheckingMaintenance,
            isPreview = false,
            onRefreshClick = { viewModel.refreshMaintenanceStatusFromStudent() },
            onLogoutClick = { viewModel.logout() }
        )
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            val strongTopPurple = (currentUser.role == Role.STUDENT && currentStudentTab == StudentTab.HOME) ||
                (currentUser.role == Role.ADMIN && currentAdminTab == com.example.ui.AdminTab.DASHBOARD) ||
                (currentUser.role == Role.TEACHER && currentTeacherTab == com.example.ui.TeacherTab.DASHBOARD)
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .studentPastelBackground(strongTopPurple = strongTopPurple),
                containerColor = Color.Transparent,
                contentColor = PastelTokens.DeepIndigoText,
                topBar = {
                    if (currentUser.role != Role.STUDENT) {
                        AppTopBar(
                            role = currentUser.role,
                            streak = studentProfile.streakDays,
                            xp = studentProfile.xpPoints,
                            coins = studentProfile.coins,
                            onRoleClick = { viewModel.toggleRoleSwitcher(true) },
                            onAdminCredentialsClick = {
                                if (currentUser.role == Role.ADMIN) {
                                    viewModel.toggleAdminCredentialsModal(true)
                                }
                            },
                            onCloudClick = {
                                if (currentUser.role == Role.ADMIN) {
                                    viewModel.toggleSupabaseModal(true)
                                }
                            },
                            isCloudConnected = supabaseStatus is com.example.data.remote.SupabaseConnectionState.Connected,
                            onLogoutClick = { viewModel.logout() },
                            isAdminSession = isAdminSession,
                            onReturnToAdminClick = { viewModel.returnToAdminPanel() }
                        )
                    } else if (isAdminSession) {
                        AdminPreviewBanner(
                            currentRole = currentUser.role,
                            onBackToAdminClick = { viewModel.returnToAdminPanel() },
                            onSwitchRoleClick = { viewModel.toggleRoleSwitcher(true) }
                        )
                    }
                },
                bottomBar = {
                    when (currentUser.role) {
                        Role.TEACHER -> {
                            TeacherBottomBar(
                                currentTab = currentTeacherTab,
                                onTabSelected = { viewModel.selectTeacherTab(it) }
                            )
                        }
                        Role.ADMIN -> {
                            AdminBottomBar(
                                currentTab = currentAdminTab,
                                onTabSelected = { viewModel.selectAdminTab(it) }
                            )
                        }
                        Role.STUDENT -> {
                            val exams by viewModel.exams.collectAsState()
                            val examSubmissions by viewModel.examSubmissions.collectAsState()
                            val pendingCount = remember(exams, examSubmissions, currentUser) {
                                com.example.ui.screens.student.getPendingStudentExams(
                                    exams = exams,
                                    examSubmissions = examSubmissions,
                                    studentId = currentUser.id,
                                    studentName = currentUser.name,
                                    studentClass = currentUser.studentClass,
                                    currentTimeMillis = System.currentTimeMillis()
                                ).size
                            }
                            StudentBottomBar(
                                currentTab = currentStudentTab,
                                onTabSelected = { viewModel.selectStudentTab(it) },
                                pendingTasksCount = pendingCount
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    StudentPastelScope {
                        when (currentUser.role) {
                            Role.TEACHER -> {
                                TeacherMainScreen(viewModel = viewModel)
                            }
                            Role.ADMIN -> {
                                AdminMainScreen(viewModel = viewModel)
                            }
                            Role.STUDENT -> {
                                when (currentStudentTab) {
                                    StudentTab.HOME -> StudentHomeScreen(viewModel = viewModel)
                                    StudentTab.EXAMS -> StudentExamsScreen(viewModel = viewModel)
                                    StudentTab.PRACTICE -> SpeakingHubScreen(viewModel = viewModel)
                                    StudentTab.NOVA_AI -> NovaGeminiAssistantScreen(viewModel = viewModel)
                                    StudentTab.GAMES -> GamesHubScreen(viewModel = viewModel)
                                    StudentTab.LEADERBOARD -> StudentLeaderboardScreen(viewModel = viewModel)
                                    StudentTab.PROFILE -> StudentProfileScreen(viewModel = viewModel)
                                }
                            }
                        }
                    }
                }
            }

            // Fullscreen Student Exam Flow Overlays (rendered directly inside Activity window for exact insets)
            activeStudentExam?.let { exam ->
                LiveExamModal(
                    exam = exam,
                    onDismiss = { viewModel.closeStudentExam() },
                    onSubmit = { answersMap, writtenMap, timeTakenSeconds ->
                        val newSub = viewModel.submitStudentExam(
                            examId = exam.id,
                            selectedAnswers = answersMap,
                            timeTakenSeconds = timeTakenSeconds,
                            writtenAnswers = writtenMap
                        )
                        val latestExam = viewModel.exams.value.find { it.id == exam.id } ?: exam
                        viewModel.closeStudentExam()
                        when {
                            !latestExam.areResultsVisibleToStudents -> {
                                viewModel.showExamSubmittedPendingNotice(latestExam, newSub)
                            }
                            newSub.gradingStatus == "PENDING_REVIEW" -> {
                                viewModel.openExamReview(latestExam, newSub)
                            }
                            else -> {
                                viewModel.openExamCertificate(newSub)
                            }
                        }
                    },
                    onAutoSubmittedForLeaving = { reason, answersMap, writtenMap, timeTakenSeconds ->
                        val newSub = viewModel.submitStudentExam(
                            examId = exam.id,
                            selectedAnswers = answersMap,
                            timeTakenSeconds = timeTakenSeconds,
                            writtenAnswers = writtenMap
                        )
                        val latestExam = viewModel.exams.value.find { it.id == exam.id } ?: exam
                        val answeredCount = latestExam.questions.count { q ->
                            if (q.questionType == com.example.data.model.ExamQuestionType.LONG_ANSWER) {
                                !writtenMap[q.id].isNullOrBlank()
                            } else {
                                answersMap.containsKey(q.id)
                            }
                        }
                        viewModel.closeStudentExam()
                        viewModel.showExamAutoSubmitNotice(
                            exam = latestExam,
                            submission = newSub,
                            answeredCount = answeredCount,
                            totalQuestions = latestExam.questionsCount,
                            reason = reason
                        )
                    }
                )
            }

            examSubmittedPendingNotice?.let { notice ->
                ExamSubmittedPendingDialog(
                    examTitle = notice.exam.title,
                    onDismiss = { viewModel.dismissExamSubmittedPendingNotice() }
                )
            }

            examAutoSubmitNotice?.let { notice ->
                val liveExam = viewModel.exams.value.find { it.id == notice.exam.id } ?: notice.exam
                val canRevealResult = liveExam.areResultsVisibleToStudents
                AlertDialog(
                    onDismissRequest = { viewModel.dismissExamAutoSubmitNotice() },
                    title = {
                        Text(
                            text = "⚠️ Exam Auto-Submitted",
                            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = notice.reason.detail,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                            )
                            Text(
                                text = "Your exam \"${liveExam.title}\" was automatically submitted with ${notice.answeredCount} of ${notice.totalQuestions} completed question(s)."
                            )
                            Text(
                                text = when {
                                    !canRevealResult ->
                                        "Your answers have been saved. Results will be shown once declared by your teacher or admin."
                                    notice.submission.gradingStatus == "PENDING_REVIEW" ->
                                        "Your completed answers have been sent to your teacher for review."
                                    else ->
                                        "Recorded Score: ${notice.submission.scoreObtained}/${notice.submission.totalMarks} (${notice.submission.percentage}%)."
                                },
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                            )
                        }
                    },
                    confirmButton = {
                        if (canRevealResult) {
                            Button(
                                onClick = {
                                    viewModel.dismissExamAutoSubmitNotice()
                                    viewModel.openExamReview(liveExam, notice.submission)
                                },
                                modifier = Modifier.testTag("exam_auto_submitted_view_result_btn")
                            ) {
                                Text("View Result")
                            }
                        } else {
                            Button(
                                onClick = { viewModel.dismissExamAutoSubmitNotice() },
                                modifier = Modifier.testTag("exam_auto_submitted_ok_btn")
                            ) {
                                Text("OK")
                            }
                        }
                    },
                    dismissButton = if (canRevealResult) {
                        {
                            TextButton(
                                onClick = { viewModel.dismissExamAutoSubmitNotice() },
                                modifier = Modifier.testTag("exam_auto_submitted_ok_btn")
                            ) {
                                Text("OK")
                            }
                        }
                    } else {
                        null
                    }
                )
            }

            activeExamReview?.let { (exam, sub) ->
                ExamReviewDialog(
                    exam = exam,
                    submission = sub,
                    onDismiss = { viewModel.closeExamReview() },
                    onViewCertificate = {
                        viewModel.closeExamReview()
                        viewModel.openExamCertificate(sub)
                    }
                )
            }

            activeExamCertificate?.let { sub ->
                SpeaklyCertificatePreviewDialog(
                    initialSubmission = sub,
                    allSubmissions = emptyList(),
                    onDismiss = { viewModel.closeExamCertificate() },
                    onDownloadPdf = { submissionToDownload ->
                        CertificatePdfGenerator.generateCertificatePdf(
                            context = context,
                            submission = submissionToDownload,
                            onSuccess = { file ->
                                Toast.makeText(context, "Certificate PDF downloaded: ${file.name}", Toast.LENGTH_LONG).show()
                                CertificatePdfGenerator.openOrSharePdf(context, file)
                            },
                            onError = { err ->
                                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                )
            }

            if (currentUser.role == Role.STUDENT && activeStudentExam == null) {
                pendingClassRecap?.let { recap ->
                    com.example.ui.components.ClassTransitionRecapOverlay(
                        recap = recap,
                        onDismiss = { viewModel.dismissClassRecap() }
                    )
                }
            }

            if (showMaintenancePreview) {
                MaintenanceModeScreen(
                    config = maintenanceMode,
                    isChecking = false,
                    isPreview = true,
                    onClosePreview = { viewModel.setMaintenancePreviewVisible(false) }
                )
            }
        }
    }

    // Admin Credentials Management Modal (restricted to Admin)
    if (showAdminCredentialsModal && currentUser.role == Role.ADMIN) {
        AdminCredentialsDialog(
            viewModel = viewModel,
            onDismiss = { viewModel.toggleAdminCredentialsModal(false) }
        )
    }

    // Supabase Cloud Connect Modal (strictly restricted to Admin)
    if (showSupabaseModal && (currentUser.role == Role.ADMIN || isAdminSession)) {
        SupabaseConnectDialog(
            viewModel = viewModel,
            onDismiss = { viewModel.toggleSupabaseModal(false) }
        )
    }

    // Role Switcher Dialog Modal (accessible to staff or whenever invoked)
    if (showRoleSwitcher) {
        RoleSwitcherDialog(
            currentRole = currentUser.role,
            onRoleSelected = { viewModel.switchRole(it) },
            onVerifyPin = { role, pin -> viewModel.verifyRolePin(role, pin) },
            onDismiss = { viewModel.toggleRoleSwitcher(false) },
            onLogoutClick = { viewModel.logout() },
            isAdminSession = isAdminSession
        )
    }

    // Celebration & Gamification Reward Modal
    celebrationReward?.let { (xp, coins) ->
        CelebrationDialog(
            xp = xp,
            coins = coins,
            onDismiss = { viewModel.dismissCelebration() }
        )
    }
}

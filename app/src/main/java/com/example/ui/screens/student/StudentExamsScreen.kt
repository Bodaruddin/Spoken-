package com.example.ui.screens.student

import android.content.Context
import android.os.CountDownTimer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.Exam
import com.example.data.model.ExamQuestion
import com.example.data.model.ExamQuestionType
import com.example.data.model.ExamSubmission
import com.example.ui.MainViewModel
import com.example.ui.theme.*
import com.example.util.CertificatePdfGenerator
import com.example.util.DialogScreenshotProtectionEffect
import com.example.util.ExamFocusGuard
import com.example.util.ExamFocusProtectionEffect
import com.example.util.ExamLeaveReason
import com.example.util.ExamScreenshotProtectionEffect
import com.example.util.ExamTimeFormatter
import com.example.util.findActivity
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentExamsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val exams by viewModel.exams.collectAsState()
    val examSubmissions by viewModel.examSubmissions.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    var selectedStatusFilter by remember { mutableStateOf("All") } // "All", "Pending", "Completed"
    var selectedCategoryFilter by remember { mutableStateOf("All Categories") }
    var selectedClassFilter by remember { mutableStateOf("All Classes") }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.refreshExamsFromCloud()
    }

    // Real-time 1-second ticker so scheduled exams unlock and expired exams auto-hide immediately
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(1000L)
            currentTimeMillis = System.currentTimeMillis()
        }
    }

    val studentClass = currentUser.studentClass

    // Map of completed submissions for this student keyed by examId
    val studentSubmissionsMap = remember(examSubmissions, currentUser) {
        val normId = currentUser.id.trim()
        val normName = currentUser.name.trim()
        examSubmissions.filter { sub ->
            val idMatch = normId.isNotEmpty() && sub.studentId.trim().equals(normId, ignoreCase = true)
            val nameMatch = normName.isNotEmpty() && sub.studentName.trim().equals(normName, ignoreCase = true)
            idMatch || nameMatch
        }.associateBy { it.examId }
    }

    // Class-eligible published exams for this student
    val eligibleExams = remember(exams, studentClass, selectedClassFilter) {
        exams.filter { exam ->
            exam.isPublished && isExamForStudentClass(
                exam = exam,
                studentClass = studentClass,
                selectedClassFilter = selectedClassFilter
            )
        }
    }

    // Filter and sort exams: all new/pending exams first (open now before scheduled), then already-given exams
    val filteredExams = remember(
        eligibleExams,
        selectedStatusFilter,
        selectedCategoryFilter,
        searchQuery,
        studentSubmissionsMap,
        currentTimeMillis
    ) {
        filterAndSortStudentExams(
            eligibleExams = eligibleExams,
            studentSubmissionsMap = studentSubmissionsMap,
            selectedStatusFilter = selectedStatusFilter,
            selectedCategoryFilter = selectedCategoryFilter,
            searchQuery = searchQuery,
            currentTimeMillis = currentTimeMillis
        )
    }

    val pendingCount = remember(eligibleExams, studentSubmissionsMap, currentTimeMillis) {
        eligibleExams.count { exam ->
            !studentSubmissionsMap.containsKey(exam.id) && !exam.isExpiredAt(currentTimeMillis)
        }
    }
    val completedCount = remember(eligibleExams, studentSubmissionsMap) {
        eligibleExams.count { exam ->
            studentSubmissionsMap.containsKey(exam.id)
        }
    }
    val certCount = remember(eligibleExams, studentSubmissionsMap) {
        eligibleExams.count { exam ->
            exam.areResultsVisibleToStudents && studentSubmissionsMap[exam.id]?.isPassed == true
        }
    }

    val studentProfile by viewModel.studentProfile.collectAsState()
    val selectedAvatarId by viewModel.selectedStudentAvatarId.collectAsState()
    var showClassMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp)
    ) {
        // --- Shared Brand Header ---
        item {
            StudentBrandHeader(
                xpPoints = studentProfile.xpPoints,
                avatarRes = resolveStudentAvatarDrawable(selectedAvatarId),
                lightTextOnDarkHeader = false,
                onAvatarClick = { viewModel.selectStudentTab(com.example.ui.StudentTab.PROFILE) }
            )
        }

        // --- Header Banner Section ---
        item {
            PastelGlassCard(
                shape = RoundedCornerShape(24.dp),
                backgroundBrush = Brush.horizontalGradient(
                    listOf(Color(0xFFFFFFFF).copy(alpha = 0.96f), Color(0xFFF0E4FF).copy(alpha = 0.95f))
                ),
                borderColor = PastelTokens.CardBorderStrong,
                elevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_exams_header_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 3D glossy purple clipboard badge
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(PastelTokens.PrimaryPurpleVerticalGrad)
                            .border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AssignmentTurnedIn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Online Examination\nCenter",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.5.sp,
                                lineHeight = 19.sp,
                                color = PastelTokens.DeepIndigoText,
                                modifier = Modifier.weight(1f)
                            )
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.Transparent,
                                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.8f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(PastelTokens.PrimaryPurpleGrad)
                                        .clickable { showClassMenu = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (selectedClassFilter == "All Classes") studentClass else selectedClassFilter,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Filter class",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showClassMenu,
                                    onDismissRequest = { showClassMenu = false },
                                    modifier = Modifier.background(Color.White)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("All Classes", color = PastelTokens.DeepIndigoText, fontWeight = FontWeight.Medium) },
                                        onClick = {
                                            selectedClassFilter = "All Classes"
                                            showClassMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(studentClass, color = PastelTokens.DeepIndigoText, fontWeight = FontWeight.Medium) },
                                        onClick = {
                                            selectedClassFilter = studentClass
                                            showClassMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Enrolled in $studentClass • Timed assessments with verified certificates",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = PastelTokens.MidVioletText
                        )
                    }
                }
            }
        }

        // --- 3 Pastel Gradient Stat Tiles ---
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricPill(
                    title = "Available",
                    value = "$pendingCount",
                    icon = Icons.Rounded.CalendarMonth,
                    color = PastelTokens.SkyBlueDeep,
                    bgStart = PastelTokens.TintBlueBg,
                    bgEnd = PastelTokens.TintBlueEnd,
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    title = "Completed",
                    value = "$completedCount",
                    icon = Icons.Rounded.TaskAlt,
                    color = PastelTokens.MintGreenDeep,
                    bgStart = PastelTokens.TintGreenBg,
                    bgEnd = PastelTokens.TintGreenEnd,
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    title = "Certificates",
                    value = "$certCount",
                    icon = Icons.Rounded.WorkspacePremium,
                    color = PastelTokens.SunnyOrange,
                    bgStart = PastelTokens.TintPeachBg,
                    bgEnd = PastelTokens.TintPeachEnd,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedStatusFilter = "Certificates" }
                )
            }
        }

        // --- Search & Filter Bar ---
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontFamily = BodyFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = PastelTokens.DeepIndigoText
                        ),
                        placeholder = {
                            Text(
                                "Search by exam title, grammar topic...",
                                fontSize = 12.5.sp,
                                color = PastelTokens.MutedLavenderText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = PastelTokens.MidVioletText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White.copy(alpha = 0.94f),
                            focusedBorderColor = PastelTokens.VibrantViolet,
                            unfocusedBorderColor = PastelTokens.CardBorder,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText,
                            cursorColor = PastelTokens.RoyalPurple
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.95f),
                        border = BorderStroke(1.3.dp, PastelTokens.CardBorder),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                selectedStatusFilter = "All"
                                selectedCategoryFilter = "All Categories"
                                searchQuery = ""
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Reset filters",
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Status Filter Chips
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statusOptions = listOf(
                        Triple("All", "All Exams", Icons.Rounded.Star),
                        Triple("Pending", "Pending ($pendingCount)", Icons.Rounded.Schedule),
                        Triple("Completed", "Done ($completedCount)", Icons.Rounded.CheckCircle),
                        Triple("Certificates", "Certificates", Icons.Rounded.EmojiEvents)
                    )
                    items(statusOptions) { (statusKey, label, chipIcon) ->
                        val isSelected = selectedStatusFilter == statusKey
                        val iconTint = when {
                            isSelected -> Color.White
                            statusKey == "Completed" -> PastelTokens.MintGreenDeep
                            statusKey == "Certificates" -> PastelTokens.SunnyGold
                            else -> PastelTokens.RoyalPurple
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) Color.Transparent else Color.White.copy(alpha = 0.92f),
                            border = BorderStroke(
                                1.2.dp,
                                if (isSelected) Color.White.copy(alpha = 0.7f) else PastelTokens.CardBorder
                            ),
                            shadowElevation = if (isSelected) 6.dp else 2.dp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (isSelected) Modifier.background(PastelTokens.PrimaryPurpleGrad)
                                    else Modifier
                                )
                                .clickable { selectedStatusFilter = statusKey }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = chipIcon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = label,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Category Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    val categories = listOf(
                        "All Categories" to Icons.Rounded.MenuBook,
                        "English Grammar" to Icons.Rounded.AutoStories,
                        "Phonetics & Pronunciation" to Icons.Rounded.Headphones,
                        "Vocabulary & Idioms" to Icons.Rounded.Translate,
                        "Spoken English & Fluency" to Icons.Rounded.RecordVoiceOver
                    )
                    items(categories) { (cat, icon) ->
                        val isSelected = selectedCategoryFilter == cat
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) Color.Transparent else Color.White.copy(alpha = 0.90f),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) Color.White.copy(alpha = 0.6f) else PastelTokens.CardBorder
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (isSelected) Modifier.background(PastelTokens.PrimaryPurpleGrad)
                                    else Modifier
                                )
                                .clickable { selectedCategoryFilter = cat }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else PastelTokens.RoyalPurple,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = cat,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- Exams List ---
        if (filteredExams.isEmpty()) {
            item {
                PastelGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("📋", fontSize = 36.sp)
                        Text(
                            "No Exams Found",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            text = if (searchQuery.isNotEmpty()) "No exams match your search query." else "All scheduled exams for this category have been checked.",
                            fontSize = 12.sp,
                            color = PastelTokens.MidVioletText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        items(filteredExams, key = { it.id }) { exam ->
            val submission = studentSubmissionsMap[exam.id]

            ExamCard(
                exam = exam,
                submission = submission,
                currentTimeMillis = currentTimeMillis,
                onStartExam = {
                    if (exam.isOpenForStudentAt(currentTimeMillis)) {
                        viewModel.openStudentExam(exam)
                    } else if (exam.isBeforeStartAt(currentTimeMillis)) {
                        Toast.makeText(
                            context,
                            "Exam opens at ${ExamTimeFormatter.formatShortDateTime(exam.availableFromMillis)}",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(context, "Exam access window has ended.", Toast.LENGTH_SHORT).show()
                    }
                },
                onViewCertificate = { submission?.let { viewModel.openExamCertificate(it) } },
                onDownloadPdf = {
                    submission?.let { sub ->
                        CertificatePdfGenerator.generateCertificatePdf(
                            context = context,
                            submission = sub,
                            onSuccess = { file ->
                                Toast.makeText(context, "Certificate PDF downloaded: ${file.name}", Toast.LENGTH_LONG).show()
                                CertificatePdfGenerator.openOrSharePdf(context, file)
                            },
                            onError = { err ->
                                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                },
                onReviewQuestions = {
                    submission?.let { sub ->
                        viewModel.openExamReview(exam, sub)
                    }
                }
            )
        }
    }
}

// -------------------------------------------------------------
// EXAM CARD COMPOSABLE (Pastel Lavender Frosted Design)
// -------------------------------------------------------------
@Composable
private fun ExamCard(
    exam: Exam,
    submission: ExamSubmission?,
    currentTimeMillis: Long,
    onStartExam: () -> Unit,
    onViewCertificate: () -> Unit,
    onDownloadPdf: () -> Unit,
    onReviewQuestions: () -> Unit
) {
    val isCompleted = submission != null
    val isBeforeStart = exam.isBeforeStartAt(currentTimeMillis)
    val isOpenNow = exam.isOpenForStudentAt(currentTimeMillis)
    val isPhonetics = exam.subjectCategory.contains("Phonetic", ignoreCase = true) ||
        exam.title.contains("Phonetic", ignoreCase = true)

    PastelGlassCard(
        shape = RoundedCornerShape(24.dp),
        backgroundBrush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF6EEFF).copy(alpha = 0.95f))
        ),
        borderColor = if (isCompleted) PastelTokens.MintGreen else PastelTokens.CardBorderStrong,
        elevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exam_card_${exam.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Pills Row: Subject • Class • Duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PastelTokens.RoyalPurple
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isPhonetics) Icons.Rounded.Headphones else Icons.Rounded.MenuBook,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = exam.subjectCategory.split(" ").first(),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PastelTokens.TintBlueBg,
                        border = BorderStroke(1.dp, PastelTokens.TintBlueEnd)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = null,
                                tint = PastelTokens.SkyBlueDeep,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = exam.targetClass,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.SkyBlueDeep,
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = PastelTokens.TintPinkBg,
                    border = BorderStroke(1.dp, PastelTokens.TintPinkEnd)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            tint = PastelTokens.CandyPinkDeep,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${exam.durationMinutes} Mins",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PastelTokens.DeepIndigoText,
                            maxLines = 1
                        )
                    }
                }
            }

            // Middle: 3D Icon Art + Title/Desc + Start CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                if (isPhonetics) listOf(Color(0xFFCDE7FF), Color(0xFFEEE5FF))
                                else listOf(Color(0xFFEBD9FF), Color(0xFFFFDEF2))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(
                            id = if (isPhonetics) R.drawable.home_card_speaking_1797765821256
                            else R.drawable.home_card_phonetics_1797765823384
                        ),
                        contentDescription = exam.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = exam.title,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        color = PastelTokens.DeepIndigoText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = exam.description,
                        fontFamily = BodyFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = PastelTokens.MidVioletText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isCompleted) {
                    Box(
                        modifier = Modifier
                            .shadow(
                                elevation = 6.dp,
                                shape = RoundedCornerShape(16.dp),
                                ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                                spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isOpenNow) PastelTokens.PrimaryPurpleVerticalGrad
                                else Brush.verticalGradient(listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8)))
                            )
                            .clickable(enabled = isOpenNow) { onStartExam() }
                            .testTag("student_start_exam_btn_${exam.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = if (isBeforeStart) Icons.Rounded.LockClock else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    isBeforeStart -> "Soon"
                                    exam.hasLongQuestions -> "Start\nExam →"
                                    else -> "Start MCQ\nExam →"
                                },
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Bottom Metadata Bar (MCQs | Pass | Marks)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PastelTokens.BgSoftLavender, RoundedCornerShape(12.dp))
                    .border(1.dp, PastelTokens.CardBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ParamBadge(icon = Icons.Rounded.Quiz, label = exam.questionBreakdownLabel, tint = PastelTokens.RoyalPurple)
                VerticalDivider(modifier = Modifier.height(14.dp), color = PastelTokens.CardBorderStrong)
                ParamBadge(icon = Icons.Rounded.Star, label = "Pass: ${exam.passingPercentage}%", tint = PastelTokens.SunnyGold)
                VerticalDivider(modifier = Modifier.height(14.dp), color = PastelTokens.CardBorderStrong)
                ParamBadge(icon = Icons.Rounded.BarChart, label = "${exam.totalMarks} Marks", tint = PastelTokens.SkyBlueDeep)
            }

            // Completed / Scheduled Window Status
            if (isCompleted && submission != null) {
                val isAwaitingDeclaration = !exam.areResultsVisibleToStudents
                val isPendingReview = submission.gradingStatus == "PENDING_REVIEW"

                if (isAwaitingDeclaration) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PastelTokens.TintPeachBg,
                        border = BorderStroke(1.dp, PastelTokens.SunnyOrange.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_exam_awaiting_result_${exam.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "🔒 Submitted • Result Pending",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = Color(0xFF9A3412)
                                )
                                Text(
                                    text = "Answers saved safely. Results appear once declared.",
                                    fontSize = 11.sp,
                                    color = PastelTokens.DeepIndigoText
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PastelTokens.SunnyOrange
                            ) {
                                Text(
                                    text = "PENDING",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isPendingReview -> PastelTokens.TintBlueBg
                            submission.isPassed -> PastelTokens.TintGreenBg
                            else -> PastelTokens.TintPinkBg
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isPendingReview -> PastelTokens.SkyBlue
                                submission.isPassed -> PastelTokens.MintGreenDeep
                                else -> PastelTokens.SoftCoral
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isPendingReview -> "⏳ Pending Teacher Grading"
                                        submission.isPassed -> "🏆 Passed • Grade ${submission.displayGrade}"
                                        else -> "⚠️ Needs Improvement"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = PastelTokens.DeepIndigoText
                                )
                                Text(
                                    text = if (isPendingReview) {
                                        "Score so far: ${submission.scoreObtained}/${submission.totalMarks}"
                                    } else {
                                        "Score: ${submission.scoreObtained}/${submission.totalMarks} (${submission.percentage}%)"
                                    },
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when {
                                    isPendingReview -> PastelTokens.SkyBlueDeep
                                    submission.isPassed -> PastelTokens.MintGreenDeep
                                    else -> PastelTokens.SoftRed
                                }
                            ) {
                                Text(
                                    text = if (isPendingReview) "REVIEW" else "${submission.percentage}%",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.5.sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onReviewQuestions,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.3.dp, PastelTokens.CardBorderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = PastelTokens.RoyalPurple
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Review",
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.RoyalPurple
                            )
                        }

                        if (submission.isPassed) {
                            Button(
                                onClick = onViewCertificate,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.SunnyGold),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .heightIn(min = 48.dp),
                                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 8.dp)
                            ) {
                                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = Color(0xFF78350F), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Certificate", fontFamily = BodyFontFamily, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                            }

                            IconButton(
                                onClick = onDownloadPdf,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(PastelTokens.TintBlueBg)
                                    .border(1.dp, PastelTokens.SkyBlue, RoundedCornerShape(12.dp))
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Download PDF", tint = PastelTokens.SkyBlueDeep, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            } else if (exam.hasTimeWindow) {
                val remainingUntilClose = (exam.availableUntilMillis - currentTimeMillis).coerceAtLeast(0L)
                val isUrgentClose = !isBeforeStart && exam.availableUntilMillis > 0L && remainingUntilClose <= 5 * 60_000L
                val statusText = when {
                    isBeforeStart ->
                        "Scheduled • Opens in ${ExamTimeFormatter.formatCountdown(exam.availableFromMillis - currentTimeMillis)}"
                    exam.availableUntilMillis > 0L ->
                        "Live Window • Closes in ${ExamTimeFormatter.formatCountdown(remainingUntilClose)}"
                    else ->
                        "Opened at ${ExamTimeFormatter.formatShortDateTime(exam.availableFromMillis)}"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        isBeforeStart -> PastelTokens.TintLavenderBg
                        isUrgentClose -> PastelTokens.TintPinkBg
                        else -> PastelTokens.TintGreenBg
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            isBeforeStart -> PastelTokens.SoftViolet
                            isUrgentClose -> PastelTokens.SoftCoral
                            else -> PastelTokens.MintGreen
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_exam_window_banner_${exam.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isBeforeStart) Icons.Rounded.Schedule else Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = PastelTokens.DeepIndigoText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = statusText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PastelTokens.DeepIndigoText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParamBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = PastelTokens.RoyalPurple
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = PastelTokens.DeepIndigoText, maxLines = 1)
    }
}

@Composable
private fun MetricPill(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    bgStart: Color = PastelTokens.TintBlueBg,
    bgEnd: Color = PastelTokens.TintBlueEnd,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(bgStart, bgEnd)))
                .padding(horizontal = 9.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(color),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
            Column {
                Text(
                    value,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = PastelTokens.DeepIndigoText,
                    maxLines = 1
                )
                Text(
                    title,
                    fontFamily = BodyFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PastelTokens.DeepIndigoText.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
        }
    }
}

// -------------------------------------------------------------
// LIVE MCQ EXAM MODAL
// -------------------------------------------------------------
@Composable
internal fun LiveExamModal(
    exam: Exam,
    onDismiss: () -> Unit,
    onSubmit: (selectedAnswers: Map<String, Int>, writtenAnswers: Map<String, String>, timeTakenSeconds: Int) -> Unit,
    onAutoSubmittedForLeaving: ((ExamLeaveReason, Map<String, Int>, Map<String, String>, Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    ExamScreenshotProtectionEffect(enabled = true)
    var hasStarted by remember { mutableStateOf(false) }
    var currentQuestionIndex by remember { mutableStateOf(0) }
    val selectedAnswers = remember { mutableStateMapOf<String, Int>() }
    val writtenAnswers = remember { mutableStateMapOf<String, String>() }
    var timeRemainingSeconds by remember(exam.id) { mutableIntStateOf(exam.durationMinutes * 60) }
    var effectiveDurationSeconds by remember(exam.id) { mutableIntStateOf(exam.durationMinutes * 60) }
    var showSubmitConfirmation by remember { mutableStateOf(false) }
    var modalNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val hasSubmittedFlag = remember(exam.id) { AtomicBoolean(false) }

    fun submitOnce(leaveReason: ExamLeaveReason? = null) {
        if (!hasSubmittedFlag.compareAndSet(false, true)) return
        showSubmitConfirmation = false
        ExamFocusGuard.disarm(exam.id)
        val timeTaken = (effectiveDurationSeconds - timeRemainingSeconds).coerceAtLeast(1)
        val answersSnapshot = selectedAnswers.toMap()
        val writtenSnapshot = writtenAnswers.toMap()
        if (leaveReason != null && onAutoSubmittedForLeaving != null) {
            onAutoSubmittedForLeaving(leaveReason, answersSnapshot, writtenSnapshot, timeTaken)
        } else {
            onSubmit(answersSnapshot, writtenSnapshot, timeTaken)
        }
    }

    // Auto-submit immediately with completed answers if student minimizes, switches apps, or enters split-screen
    ExamFocusProtectionEffect(
        examId = exam.id,
        enabled = hasStarted,
        onLeaveDetected = { reason ->
            submitOnce(leaveReason = reason)
        }
    )

    // Dismiss automatically if the scheduled window ends before the student presses Begin
    LaunchedEffect(hasStarted, exam.id) {
        if (!hasStarted && exam.hasTimeWindow) {
            while (!hasStarted) {
                modalNowMillis = System.currentTimeMillis()
                if (exam.isExpiredAt(modalNowMillis)) {
                    Toast.makeText(context, "Exam access window has ended.", Toast.LENGTH_SHORT).show()
                    onDismiss()
                    break
                }
                kotlinx.coroutines.delay(1000L)
            }
        }
    }

    // Countdown Timer (capped to teacher's scheduled close deadline if earlier)
    DisposableEffect(hasStarted) {
        if (!hasStarted) return@DisposableEffect onDispose { }

        val baseSeconds = exam.durationMinutes * 60
        val startRemaining = if (exam.availableUntilMillis > 0L) {
            val windowSec = ((exam.availableUntilMillis - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(1)
            minOf(baseSeconds, windowSec)
        } else {
            baseSeconds
        }
        timeRemainingSeconds = startRemaining
        effectiveDurationSeconds = startRemaining

        val timer = object : CountDownTimer(startRemaining * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                timeRemainingSeconds = (millisUntilFinished / 1000L).toInt()
            }

            override fun onFinish() {
                timeRemainingSeconds = 0
                // Auto-submit exam when timer or access window reaches 0
                submitOnce(leaveReason = null)
            }
        }.start()

        onDispose { timer.cancel() }
    }

    BackHandler {
        if (!hasStarted) onDismiss() else showSubmitConfirmation = true
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060919)),
        color = Color(0xFF060919)
    ) {
            if (!hasStarted) {
                // Pre-Exam Briefing Screen
                PreExamBriefing(
                    exam = exam,
                    currentTimeMillis = modalNowMillis,
                    onCancel = onDismiss,
                    onBegin = {
                        val inMultiWindow = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
                            activity?.isInMultiWindowMode == true
                        if (inMultiWindow) {
                            Toast.makeText(
                                context,
                                "Please exit split-screen or floating window mode before starting the exam.",
                                Toast.LENGTH_LONG
                            ).show()
                            return@PreExamBriefing
                        }
                        val now = System.currentTimeMillis()
                        if (exam.isOpenForStudentAt(now)) {
                            hasStarted = true
                        } else {
                            Toast.makeText(context, "This exam is outside its allowed schedule.", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    }
                )
            } else {
                // Active Test Taking UI
                ActiveExamContent(
                    exam = exam,
                    currentQuestionIndex = currentQuestionIndex,
                    timeRemainingSeconds = timeRemainingSeconds,
                    selectedAnswers = selectedAnswers,
                    writtenAnswers = writtenAnswers,
                    onBackClick = { showSubmitConfirmation = true },
                    onSelectQuestion = { idx -> currentQuestionIndex = idx },
                    onSelectMcqOption = { qId, optIdx -> selectedAnswers[qId] = optIdx },
                    onUpdateWrittenAnswer = { qId, text -> writtenAnswers[qId] = text },
                    onPrevious = { if (currentQuestionIndex > 0) currentQuestionIndex-- },
                    onNext = { currentQuestionIndex++ },
                    onSubmitClick = { showSubmitConfirmation = true }
                )
            }
        }

    // Submit Confirmation Dialog
    if (showSubmitConfirmation) {
        val answeredCount = exam.questions.count { q ->
            if (q.questionType == ExamQuestionType.LONG_ANSWER) {
                !writtenAnswers[q.id].isNullOrBlank()
            } else {
                selectedAnswers.containsKey(q.id)
            }
        }
        val unansweredCount = (exam.questionsCount - answeredCount).coerceAtLeast(0)

        SubmitExamConfirmationDialog(
            answeredCount = answeredCount,
            totalQuestions = exam.questionsCount,
            unansweredCount = unansweredCount,
            hasLongQuestions = exam.hasLongQuestions,
            onDismiss = { showSubmitConfirmation = false },
            onConfirm = { submitOnce(leaveReason = null) }
        )
    }
}

@Composable
private fun SubmitExamConfirmationDialog(
    answeredCount: Int,
    totalQuestions: Int,
    unansweredCount: Int,
    hasLongQuestions: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        DialogScreenshotProtectionEffect(enabled = true)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .widthIn(max = 420.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            // Main glowing violet-indigo glassmorphic card pushed down so the 3D clipboard overlaps its top edge
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    width = 1.8.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0xFFC084FC).copy(alpha = 0.90f),
                            Color(0xFF38BDF8).copy(alpha = 0.80f),
                            Color(0xFF6366F1).copy(alpha = 0.72f),
                            Color(0xFFE879F9).copy(alpha = 0.88f)
                        )
                    )
                ),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 56.dp)
                    .testTag("exam_submit_dialog_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF3B1378),
                                    Color(0xFF210B4F),
                                    Color(0xFF15093A),
                                    Color(0xFF260F59)
                                )
                            )
                        )
                ) {
                    // Ambient radial glows and subtle silk wave curves matching the mockup
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val w = size.width
                        val h = size.height

                        // Top-left violet-magenta aura
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFC026D3).copy(alpha = 0.42f),
                                    Color(0xFF7C3AED).copy(alpha = 0.22f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.16f, h * 0.08f),
                                radius = w * 0.56f
                            ),
                            center = Offset(w * 0.16f, h * 0.08f),
                            radius = w * 0.56f
                        )

                        // Top-right cool cyan-blue sheen
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF38BDF8).copy(alpha = 0.30f),
                                    Color(0xFF4F46E5).copy(alpha = 0.14f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.90f, h * 0.08f),
                                radius = w * 0.46f
                            ),
                            center = Offset(w * 0.90f, h * 0.08f),
                            radius = w * 0.46f
                        )

                        // Bottom-right neon pink-violet glow beneath Confirm & Submit button
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFD946EF).copy(alpha = 0.34f),
                                    Color(0xFF7C3AED).copy(alpha = 0.18f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.80f, h * 0.94f),
                                radius = w * 0.56f
                            ),
                            center = Offset(w * 0.80f, h * 0.94f),
                            radius = w * 0.56f
                        )

                        // Subtle translucent upper silk wave
                        val topWave = Path().apply {
                            moveTo(0f, h * 0.28f)
                            quadraticTo(w * 0.28f, h * 0.05f, w * 0.55f, h * 0.22f)
                            quadraticTo(w * 0.82f, h * 0.36f, w, h * 0.16f)
                            lineTo(w, 0f)
                            lineTo(0f, 0f)
                            close()
                        }
                        drawPath(topWave, color = Color.White.copy(alpha = 0.045f))

                        // Subtle lower sweeping contour
                        val bottomWave = Path().apply {
                            moveTo(0f, h)
                            lineTo(0f, h * 0.72f)
                            quadraticTo(w * 0.34f, h * 0.96f, w * 0.76f, h * 0.70f)
                            quadraticTo(w * 0.92f, h * 0.60f, w, h * 0.65f)
                            lineTo(w, h)
                            close()
                        }
                        drawPath(bottomWave, color = Color(0xFF8B5CF6).copy(alpha = 0.08f))
                    }

                    // Top-right frosted circular close button (keeps 48.dp touch target)
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .testTag("exam_submit_close_btn")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF312E81).copy(alpha = 0.65f))
                                .border(1.2.dp, Color.White.copy(alpha = 0.42f), CircleShape),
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
                            .padding(start = 20.dp, end = 20.dp, top = 66.dp, bottom = 22.dp)
                    ) {
                        // Bold italic two-tone headline matching mockup
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontStyle = FontStyle.Italic
                                    )
                                ) {
                                    append("Submit ")
                                }
                                withStyle(
                                    SpanStyle(
                                        color = Color(0xFFF0ABFC),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontStyle = FontStyle.Italic
                                    )
                                ) {
                                    append("Examination?")
                                }
                            },
                            fontSize = 26.sp,
                            letterSpacing = 0.2.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )

                        // Curved neon magenta-pink swoosh underline beneath "Examination?"
                        Canvas(
                            modifier = Modifier
                                .width(156.dp)
                                .height(10.dp)
                                .offset(x = 22.dp, y = 2.dp)
                        ) {
                            val p = Path().apply {
                                moveTo(0f, size.height * 0.85f)
                                quadraticTo(size.width * 0.50f, 0f, size.width, size.height * 0.50f)
                            }
                            drawPath(
                                path = p,
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFFEC4899).copy(alpha = 0.85f),
                                        Color(0xFFF0ABFC),
                                        Color(0xFFC084FC).copy(alpha = 0.85f)
                                    )
                                ),
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        // Divider line with glowing center star
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Transparent,
                                                Color(0xFFC084FC).copy(alpha = 0.45f)
                                            )
                                        )
                                    )
                            )
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = Color(0xFFD8B4FE),
                                modifier = Modifier.size(18.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFFC084FC).copy(alpha = 0.45f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        // Info badge + body copy row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Glowing circular violet info badge
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                Color(0xFF7C3AED).copy(alpha = 0.36f),
                                                Color(0xFF312E81).copy(alpha = 0.55f)
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.4.dp,
                                        brush = Brush.linearGradient(
                                            listOf(
                                                Color(0xFFE9D5FF).copy(alpha = 0.65f),
                                                Color(0xFF8B5CF6).copy(alpha = 0.40f)
                                            )
                                        ),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Examination summary",
                                    tint = Color(0xFFE9D5FF),
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "You have answered $answeredCount of $totalQuestions questions.",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.5.sp,
                                    lineHeight = 21.sp
                                )
                                if (unansweredCount > 0) {
                                    Text(
                                        text = "Warning: $unansweredCount question(s) remain unanswered.",
                                        color = Color(0xFFFB7185),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        lineHeight = 19.sp
                                    )
                                }
                                Text(
                                    text = if (hasLongQuestions) {
                                        "Your written answers will be sent to your teacher for review and final grading."
                                    } else {
                                        "Once submitted, your final marks and verified certificate will be generated immediately."
                                    },
                                    color = Color(0xFFE2E8F0).copy(alpha = 0.88f),
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        // Side-by-side full-pill action buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left: frosted dark Continue Test pill
                            Surface(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(50),
                                color = Color.Transparent,
                                border = BorderStroke(
                                    width = 1.3.dp,
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.48f),
                                            Color(0xFFC4B5FD).copy(alpha = 0.35f),
                                            Color.White.copy(alpha = 0.40f)
                                        )
                                    )
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("exam_continue_test_btn")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color(0xFF4C1D95).copy(alpha = 0.42f),
                                                    Color(0xFF1E1B4B).copy(alpha = 0.72f)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Continue Test",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Right: vibrant neon pink-to-purple Confirm & Submit pill
                            Button(
                                onClick = onConfirm,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .weight(1.12f)
                                    .height(50.dp)
                                    .border(
                                        width = 1.4.dp,
                                        brush = Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFFFCE7F3),
                                                Color(0xFFF5D0FE),
                                                Color(0xFFDDD6FE)
                                            )
                                        ),
                                        shape = RoundedCornerShape(50)
                                    )
                                    .testTag("exam_confirm_submit_btn")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    Color(0xFFFF3D9A),
                                                    Color(0xFFEC4899),
                                                    Color(0xFFC026D3),
                                                    Color(0xFF8B5CF6)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Confirm & Submit",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Soft pink-violet aura directly behind the floating clipboard badge
            Canvas(
                modifier = Modifier
                    .size(width = 230.dp, height = 114.dp)
                    .align(Alignment.TopCenter)
            ) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE879F9).copy(alpha = 0.44f),
                            Color(0xFF8B5CF6).copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.58f),
                        radius = size.width * 0.42f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.58f),
                    radius = size.width * 0.42f
                )
            }

            // Floating 3D Purple Clipboard + Green Checkmark Badge + Burst Rays
            Image(
                painter = painterResource(id = R.drawable.img_exam_submit_badge),
                contentDescription = "Examination submission checklist badge",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(248.dp)
                    .height(98.dp)
                    .align(Alignment.TopCenter)
            )
        }
    }
}

// PreExamBriefing moved to PreExamBriefingScreen.kt

// -------------------------------------------------------------
// EXAM REVIEW DIALOG (CORRECT/INCORRECT ANSWERS)
// -------------------------------------------------------------
@Composable
internal fun ExamReviewDialog(
    exam: Exam,
    submission: ExamSubmission,
    onDismiss: () -> Unit,
    onViewCertificate: () -> Unit
) {
    ExamScreenshotProtectionEffect(enabled = true)
    BackHandler { onDismiss() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060919)),
        color = Color(0xFF060919)
    ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                    Text("Exam Answers Review", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    if (submission.isPassed) {
                        TextButton(onClick = onViewCertificate) {
                            Text("Certificate 🏆", color = AmberGold, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Spacer(Modifier.width(48.dp))
                    }
                }

                val isPendingReview = submission.gradingStatus == "PENDING_REVIEW"

                // Score Banner + Questions List in a single scrollable LazyColumn
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("exam_review_lazy_column"),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "review_score_banner") {
                        // Review Score Banner
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = CyberNavySurface),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(exam.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                                        Text(
                                            if (isPendingReview) {
                                                "Written answers submitted • Current score: ${submission.scoreObtained}/${submission.totalMarks}"
                                            } else {
                                                "Score: ${submission.scoreObtained}/${submission.totalMarks} (${submission.percentage}%) • Grade ${submission.displayGrade}"
                                            },
                                            fontSize = 12.sp,
                                            color = Color(0xFF38BDF8)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            isPendingReview -> Color(0xFF0284C7)
                                            submission.isPassed -> EmeraldSuccess
                                            else -> CoralAccent
                                        }
                                    ) {
                                        Text(
                                            text = when {
                                                isPendingReview -> "PENDING"
                                                submission.isPassed -> "PASSED"
                                                else -> "RETAKE"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                if (submission.teacherFeedback.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF0F172A),
                                        border = BorderStroke(1.dp, Color(0xFF334155)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "👩‍🏫 Teacher Feedback: ${submission.teacherFeedback}",
                                            fontSize = 11.5.sp,
                                            color = Color(0xFFFDE68A),
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(
                        count = exam.questions.size,
                        key = { qIdx -> exam.questions[qIdx].id.ifBlank { "review_q_$qIdx" } }
                    ) { qIdx ->
                        val q = exam.questions[qIdx]

                        if (q.questionType == ExamQuestionType.LONG_ANSWER) {
                            val studentAnswer = submission.writtenAnswers[q.id].orEmpty()
                            val awardedScore = submission.longAnswerScores[q.id]

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF0B132B)),
                                border = BorderStroke(
                                    1.dp,
                                    if (isPendingReview) Color(0xFF8B5CF6).copy(alpha = 0.55f)
                                    else EmeraldSuccess.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Question ${qIdx + 1} • Written (${q.marks} Marks)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = Color(0xFFC4B5FD)
                                        )
                                        Text(
                                            text = if (isPendingReview || awardedScore == null) {
                                                "⏳ Pending Review"
                                            } else {
                                                "Scored: $awardedScore / ${q.marks}"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = if (isPendingReview || awardedScore == null) Color(0xFF7DD3FC) else EmeraldSuccess
                                        )
                                    }

                                    Text(q.question, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White)

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF090D26),
                                        border = BorderStroke(1.dp, Color(0xFF334155)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                "Your Written Answer:",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF93C5FD)
                                            )
                                            Text(
                                                text = studentAnswer.ifBlank { "(No answer submitted)" },
                                                fontSize = 12.5.sp,
                                                color = if (studentAnswer.isBlank()) Color(0xFF64748B) else Color.White
                                            )
                                        }
                                    }

                                    if (q.expectedAnswer.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0xFF06281E),
                                            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "📘 Model Answer: ${q.expectedAnswer}",
                                                fontSize = 11.5.sp,
                                                color = Color(0xFFA7F3D0),
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }

                                    if (q.explanation.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF0F172A),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "💡 Note: ${q.explanation}",
                                                fontSize = 11.5.sp,
                                                color = Color(0xFF38BDF8),
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            val selectedOptIdx = submission.selectedAnswers[q.id]
                            val isCorrect = selectedOptIdx != null && selectedOptIdx == q.correctOptionIndex

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF0B132B)),
                                border = BorderStroke(
                                    1.dp,
                                    if (isCorrect) EmeraldSuccess.copy(alpha = 0.4f) else CoralAccent.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Question ${qIdx + 1} (${q.marks} Marks)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = Color(0xFF93C5FD)
                                        )
                                        Text(
                                            text = if (isCorrect) "✓ Correct (+${q.marks})" else "✗ Incorrect (0)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = if (isCorrect) EmeraldSuccess else CoralAccent
                                        )
                                    }

                                    Text(q.question, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White)

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        val letters = listOf("A", "B", "C", "D")
                                        q.options.forEachIndexed { optIdx, optText ->
                                            val isChosen = selectedOptIdx == optIdx
                                            val isTheCorrectOne = q.correctOptionIndex == optIdx

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = when {
                                                    isTheCorrectOne -> EmeraldSuccess.copy(alpha = 0.2f)
                                                    isChosen && !isTheCorrectOne -> CoralAccent.copy(alpha = 0.2f)
                                                    else -> Color.Transparent
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    when {
                                                        isTheCorrectOne -> EmeraldSuccess
                                                        isChosen && !isTheCorrectOne -> CoralAccent
                                                        else -> Color(0xFF1E293B)
                                                    }
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        "${letters.getOrElse(optIdx) { "" }}.",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = when {
                                                            isTheCorrectOne -> EmeraldSuccess
                                                            isChosen && !isTheCorrectOne -> CoralAccent
                                                            else -> Color(0xFF94A3B8)
                                                        }
                                                    )
                                                    Text(
                                                        optText,
                                                        fontSize = 12.5.sp,
                                                        color = when {
                                                            isTheCorrectOne -> Color.White
                                                            isChosen && !isTheCorrectOne -> Color(0xFFFCA5A5)
                                                            else -> Color(0xFF94A3B8)
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (isTheCorrectOne) {
                                                        Text("✓ Correct Answer", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = EmeraldSuccess)
                                                    } else if (isChosen) {
                                                        Text("Your Choice", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoralAccent)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (q.explanation.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF0F172A),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "💡 Explanation: ${q.explanation}",
                                                fontSize = 11.5.sp,
                                                color = Color(0xFF38BDF8),
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Done Button
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("exam_review_close_button")
                ) {
                    Text("Close Review", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
}

internal fun isExamForStudentClass(
    exam: Exam,
    studentClass: String,
    selectedClassFilter: String = "All Classes"
): Boolean {
    val target = exam.targetClass.trim()
    val enrolled = studentClass.trim()
    return when {
        selectedClassFilter != "All Classes" -> {
            target.equals(selectedClassFilter.trim(), ignoreCase = true) ||
                target.equals("All Classes", ignoreCase = true)
        }
        enrolled.equals("Batch Alpha", ignoreCase = true) || enrolled.isBlank() -> {
            true
        }
        else -> {
            target.equals("All Classes", ignoreCase = true) ||
                target.equals(enrolled, ignoreCase = true)
        }
    }
}

internal fun getPendingStudentExams(
    exams: List<Exam>,
    examSubmissions: List<ExamSubmission>,
    studentId: String,
    studentName: String,
    studentClass: String,
    currentTimeMillis: Long = System.currentTimeMillis()
): List<Exam> {
    val normId = studentId.trim()
    val normName = studentName.trim()
    val completedExamIds = examSubmissions.asSequence()
        .filter { sub ->
            val idMatch = normId.isNotEmpty() && sub.studentId.trim().equals(normId, ignoreCase = true)
            val nameMatch = normName.isNotEmpty() && sub.studentName.trim().equals(normName, ignoreCase = true)
            idMatch || nameMatch
        }
        .map { it.examId }
        .toSet()

    return exams.filter { exam ->
        exam.isPublished &&
            isExamForStudentClass(exam = exam, studentClass = studentClass) &&
            !exam.isExpiredAt(currentTimeMillis) &&
            !completedExamIds.contains(exam.id)
    }
}

internal fun filterAndSortStudentExams(
    eligibleExams: List<Exam>,
    studentSubmissionsMap: Map<String, ExamSubmission>,
    selectedStatusFilter: String,
    selectedCategoryFilter: String,
    searchQuery: String,
    currentTimeMillis: Long
): List<Exam> {
    return eligibleExams
        .filter { exam ->
            val hasCompleted = studentSubmissionsMap.containsKey(exam.id)
            val isExpired = exam.isExpiredAt(currentTimeMillis)

            // Auto-hide expired uncompleted exams; keep expired completed exams accessible in Done/Certificates
            val isVisibleForWindow = when {
                !hasCompleted && isExpired -> false
                hasCompleted && isExpired && (selectedStatusFilter == "All" || selectedStatusFilter == "Pending") -> false
                else -> true
            }

            val matchesStatus = when (selectedStatusFilter) {
                "Pending" -> !hasCompleted
                "Completed" -> hasCompleted
                "Certificates" -> hasCompleted && exam.areResultsVisibleToStudents && (studentSubmissionsMap[exam.id]?.isPassed == true)
                else -> true
            }

            val matchesCategory = selectedCategoryFilter == "All Categories" ||
                exam.subjectCategory.equals(selectedCategoryFilter, ignoreCase = true)

            val matchesSearch = searchQuery.isBlank() ||
                exam.title.contains(searchQuery, ignoreCase = true) ||
                exam.description.contains(searchQuery, ignoreCase = true) ||
                exam.teacherName.contains(searchQuery, ignoreCase = true)

            isVisibleForWindow && matchesStatus && matchesCategory && matchesSearch
        }
        .sortedWith(
            compareBy<Exam> { exam ->
                // Unattempted (new/pending) exams strictly before already-given exams
                if (studentSubmissionsMap.containsKey(exam.id)) 1 else 0
            }.thenBy { exam ->
                // Within pending exams, show currently open exams ahead of upcoming scheduled exams
                if (!studentSubmissionsMap.containsKey(exam.id) && !exam.isOpenForStudentAt(currentTimeMillis)) 1 else 0
            }
        )
}

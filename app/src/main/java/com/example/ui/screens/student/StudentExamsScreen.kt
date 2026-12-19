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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CyberMidnightBg)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp)
    ) {
        // --- Header Banner Section ---
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = CyberNavySurface),
                border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF8B5CF6)))),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_exams_header_card")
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
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("🎓", fontSize = 18.sp)
                                Text(
                                    text = "Online Examination Center",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = Color.White
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Enrolled in $studentClass • Timed assessments with verified certificates",
                                fontSize = 12.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0F172A),
                            border = BorderStroke(1.dp, Color(0xFF0284C7))
                        ) {
                            Text(
                                text = studentClass,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF38BDF8),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // 3 Metric Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPill(
                            title = "Available",
                            value = "$pendingCount",
                            icon = Icons.Rounded.PendingActions,
                            color = Color(0xFF38BDF8),
                            modifier = Modifier.weight(1f)
                        )
                        MetricPill(
                            title = "Completed",
                            value = "$completedCount",
                            icon = Icons.Rounded.TaskAlt,
                            color = EmeraldSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPill(
                            title = "Certificates",
                            value = "$certCount",
                            icon = Icons.Rounded.WorkspacePremium,
                            color = AmberGold,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedStatusFilter = "Certificates" }
                        )
                    }
                }
            }
        }

        // --- Search & Filter Bar ---
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Search Input
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by exam title, grammar topic...", fontSize = 13.sp, color = Color(0xFF64748B)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF0B132B),
                        unfocusedContainerColor = Color(0xFF0B132B),
                        focusedBorderColor = Color(0xFF38BDF8),
                        unfocusedBorderColor = Color(0xFF1E293B),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Status Filter Chips (horizontally scrollable so labels stay on one clean line)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statusOptions = listOf(
                        "All" to "All Exams",
                        "Pending" to "Pending ($pendingCount)",
                        "Completed" to "Done ($completedCount)",
                        "Certificates" to "Certificates 🏆 ($certCount)"
                    )
                    items(statusOptions) { (statusKey, label) ->
                        val isSelected = selectedStatusFilter == statusKey
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedStatusFilter = statusKey },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color(0xFF0F172A),
                                labelColor = Color(0xFF94A3B8),
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = Color.White
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = Color(0xFF1E293B),
                                selectedBorderColor = Color(0xFF38BDF8)
                            )
                        )
                    }
                }

                // Category Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    val categories = listOf(
                        "All Categories",
                        "English Grammar",
                        "Phonetics & Pronunciation",
                        "Vocabulary & Idioms",
                        "Spoken English & Fluency"
                    )
                    items(categories) { cat ->
                        val isSelected = selectedCategoryFilter == cat
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) Color(0xFF8B5CF6).copy(alpha = 0.35f) else Color(0xFF0A0F29),
                            border = BorderStroke(1.dp, if (isSelected) Color(0xFFA78BFA) else Color(0xFF1E293B)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { selectedCategoryFilter = cat }
                        ) {
                            Text(
                                text = cat,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color(0xFFE9D5FF) else Color(0xFF94A3B8),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // --- Exams List ---
        if (filteredExams.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CyberNavySurface),
                    border = BorderStroke(1.dp, Color(0xFF1E293B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("📋", fontSize = 36.sp)
                        Text("No Exams Found", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                        Text(
                            text = if (searchQuery.isNotEmpty()) "No exams match your search query." else "All scheduled exams for this category have been checked.",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        items(filteredExams, key = { it.id }) { exam ->
            val submission = studentSubmissionsMap[exam.id]
            val isCompleted = submission != null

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
// EXAM CARD COMPOSABLE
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

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CyberCardBg),
        border = BorderStroke(
            1.2.dp,
            if (isCompleted) EmeraldSuccess.copy(alpha = 0.5f) else Color(0xFF38BDF8).copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exam_card_${exam.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Category & Class Badge Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF1E1B4B),
                        border = BorderStroke(1.dp, Color(0xFF818CF8).copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = exam.subjectCategory,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFA78BFA),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF0F2537),
                        border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = exam.targetClass,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = "Instructor: ${exam.teacherName}",
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Exam Title & Description
            Text(
                text = exam.title,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color.White
            )

            Text(
                text = exam.description,
                fontSize = 12.5.sp,
                color = Color(0xFFCBD5E1),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Key Exam Parameters Row (Time, Questions, Marks, Pass)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B132B), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ParamBadge(icon = Icons.Rounded.Timer, label = "${exam.durationMinutes} Mins")
                VerticalDivider(modifier = Modifier.height(18.dp), color = Color(0xFF1E293B))
                ParamBadge(icon = Icons.Rounded.Quiz, label = exam.questionBreakdownLabel)
                VerticalDivider(modifier = Modifier.height(18.dp), color = Color(0xFF1E293B))
                ParamBadge(icon = Icons.Rounded.Scoreboard, label = "${exam.totalMarks} Marks")
                VerticalDivider(modifier = Modifier.height(18.dp), color = Color(0xFF1E293B))
                ParamBadge(icon = Icons.Rounded.Verified, label = "Pass: ${exam.passingPercentage}%")
            }

            // Completed State vs Start State
            if (isCompleted && submission != null) {
                val isAwaitingDeclaration = !exam.areResultsVisibleToStudents
                val isPendingReview = submission.gradingStatus == "PENDING_REVIEW"

                if (isAwaitingDeclaration) {
                    // Results are held for manual declaration by Admin/Teacher
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1E1B4B),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_exam_awaiting_result_${exam.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("🔒", fontSize = 15.sp)
                                    Text(
                                        text = "Submitted • Result Pending Declaration",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color(0xFFFCD34D)
                                    )
                                }
                                Text(
                                    text = "Your answers are safely recorded. Score, review, and certificate will appear once your teacher or admin declares the results.",
                                    fontSize = 11.sp,
                                    color = Color(0xFFE2E8F0)
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AmberGold.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f))
                            ) {
                                Text(
                                    text = "PENDING",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.5.sp,
                                    color = Color(0xFFFCD34D),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                } else {
                    // Completed Summary Strip (Results Declared / Instant Auto)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isPendingReview -> Color(0xFF172554)
                            submission.isPassed -> Color(0xFF0A2E1F)
                            else -> Color(0xFF2E1313)
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isPendingReview -> Color(0xFF38BDF8)
                                submission.isPassed -> EmeraldSuccess
                                else -> CoralAccent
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
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        when {
                                            isPendingReview -> "⏳"
                                            submission.isPassed -> "🏆"
                                            else -> "⚠️"
                                        },
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = when {
                                            isPendingReview -> "Submitted • Pending Teacher Grading"
                                            submission.isPassed -> "Passed • Grade ${submission.displayGrade}"
                                            else -> "Needs Improvement"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = when {
                                            isPendingReview -> Color(0xFF7DD3FC)
                                            submission.isPassed -> EmeraldSuccess
                                            else -> CoralAccent
                                        }
                                    )
                                }
                                Text(
                                    text = if (isPendingReview) {
                                        if (exam.mcqCount > 0) {
                                            "MCQ Score so far: ${submission.scoreObtained}/${submission.totalMarks} • Written answers sent to teacher"
                                        } else {
                                            "Your written answers have been submitted for teacher review"
                                        }
                                    } else {
                                        "Score: ${submission.scoreObtained}/${submission.totalMarks} (${submission.percentage}%) • Cert ID: ${submission.certificateId}"
                                    },
                                    fontSize = 11.sp,
                                    color = Color(0xFFE2E8F0)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when {
                                    isPendingReview -> Color(0xFF0284C7)
                                    submission.isPassed -> EmeraldSuccess
                                    else -> CoralAccent
                                }
                            ) {
                                Text(
                                    text = if (isPendingReview) "REVIEW" else "${submission.percentage}%",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (isPendingReview) 11.sp else 13.sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Action buttons for completed exam
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onReviewQuestions,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF64748B)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF94A3B8)),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Review", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        if (submission.isPassed) {
                            Button(
                                onClick = onViewCertificate,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberGold
                                ),
                                modifier = Modifier.weight(1.3f),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = Color(0xFF78350F), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Certificate", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                            }

                            IconButton(
                                onClick = onDownloadPdf,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF1E293B))
                                    .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(12.dp))
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Download PDF", tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            } else {
                // Teacher-scheduled access window status pill
                if (exam.hasTimeWindow) {
                    val remainingUntilClose = (exam.availableUntilMillis - currentTimeMillis).coerceAtLeast(0L)
                    val isUrgentClose = !isBeforeStart && exam.availableUntilMillis > 0L && remainingUntilClose <= 5 * 60_000L
                    val bannerColor = when {
                        isBeforeStart -> Color(0xFF1E1B4B)
                        isUrgentClose -> Color(0xFF3F1D1D)
                        else -> Color(0xFF0A2E2A)
                    }
                    val borderColor = when {
                        isBeforeStart -> Color(0xFF818CF8)
                        isUrgentClose -> CoralAccent
                        else -> Color(0xFF10B981)
                    }
                    val textColor = when {
                        isBeforeStart -> Color(0xFFC7D2FE)
                        isUrgentClose -> Color(0xFFFCA5A5)
                        else -> Color(0xFF6EE7B7)
                    }
                    val statusText = when {
                        isBeforeStart ->
                            "Scheduled • Opens in ${ExamTimeFormatter.formatCountdown(exam.availableFromMillis - currentTimeMillis)} (${ExamTimeFormatter.formatShortDateTime(exam.availableFromMillis)})"
                        exam.availableUntilMillis > 0L ->
                            "Live Window • Closes in ${ExamTimeFormatter.formatCountdown(remainingUntilClose)} (${ExamTimeFormatter.formatTimeOnly(exam.availableUntilMillis)})"
                        else ->
                            "Opened at ${ExamTimeFormatter.formatShortDateTime(exam.availableFromMillis)}"
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = bannerColor,
                        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_exam_window_banner_${exam.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isBeforeStart) Icons.Rounded.Schedule else Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = textColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = statusText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                        }
                    }
                }

                // Pending: Start Exam CTA
                Button(
                    onClick = onStartExam,
                    enabled = isOpenNow,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent
                    ),
                    contentPadding = PaddingValues(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("student_start_exam_btn_${exam.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (isOpenNow) {
                                    Brush.horizontalGradient(listOf(Color(0xFF0072FF), Color(0xFF00C6FF)))
                                } else {
                                    Brush.horizontalGradient(listOf(Color(0xFF1E293B), Color(0xFF334155)))
                                },
                                RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isBeforeStart) {
                                Icon(Icons.Rounded.LockClock, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(16.dp))
                                Text(
                                    "Opens ${ExamTimeFormatter.formatShortDateTime(exam.availableFromMillis)}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color(0xFFCBD5E1)
                                )
                            } else {
                                Text(
                                    text = if (exam.hasLongQuestions) "Start Exam" else "Start MCQ Exam",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParamBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(13.dp))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFE2E8F0))
    }
}

@Composable
private fun MetricPill(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0B132B),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
            }
            Column {
                Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = Color.White)
                Text(title, fontSize = 9.sp, color = Color(0xFF94A3B8))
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
                val currentQuestion = exam.questions.getOrNull(currentQuestionIndex)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Top App Bar with Title & Countdown Timer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = exam.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Question ${currentQuestionIndex + 1} of ${exam.questionsCount}",
                                fontSize = 11.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }

                        // Live Countdown Timer Badge & Screenshot Shield Indicator
                        val isLowTime = timeRemainingSeconds < 120
                        val minutes = timeRemainingSeconds / 60
                        val seconds = timeRemainingSeconds % 60
                        val timeStr = String.format("%02d:%02d", minutes, seconds)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF0F172A),
                                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.55f)),
                                modifier = Modifier.testTag("exam_screenshot_protected_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.VerifiedUser,
                                        contentDescription = "Screenshots Disabled",
                                        tint = Color(0xFF34D399),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "No Capture",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF6EE7B7)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isLowTime) Color(0xFF450A0A) else Color(0xFF0B1938),
                                border = BorderStroke(1.2.dp, if (isLowTime) Color(0xFFEF4444) else Color(0xFF38BDF8))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Alarm,
                                        contentDescription = null,
                                        tint = if (isLowTime) Color(0xFFEF4444) else Color(0xFF38BDF8),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = timeStr,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = if (isLowTime) Color(0xFFEF4444) else Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Linear Progress Bar
                    val progress = (currentQuestionIndex + 1).toFloat() / exam.questionsCount.coerceAtLeast(1)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = Color(0xFF38BDF8),
                        trackColor = Color(0xFF1E293B)
                    )

                    // Quick Question Selector Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(exam.questions.size) { idx ->
                            val q = exam.questions[idx]
                            val isCurrent = idx == currentQuestionIndex
                            val isAnswered = if (q.questionType == ExamQuestionType.LONG_ANSWER) {
                                !writtenAnswers[q.id].isNullOrBlank()
                            } else {
                                selectedAnswers.containsKey(q.id)
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isCurrent -> Color(0xFF2563EB)
                                    isAnswered -> EmeraldSuccess.copy(alpha = 0.35f)
                                    else -> Color(0xFF0F172A)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isCurrent -> Color(0xFF60A5FA)
                                        isAnswered -> EmeraldSuccess
                                        else -> Color(0xFF1E293B)
                                    }
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { currentQuestionIndex = idx }
                            ) {
                                Text(
                                    text = "Q${idx + 1}",
                                    fontSize = 11.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    // Question Content Card
                    currentQuestion?.let { q ->
                        val selectedOpt = selectedAnswers[q.id]
                        val currentWritten = writtenAnswers[q.id] ?: ""
                        val isLongQuestion = q.questionType == ExamQuestionType.LONG_ANSWER

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0D1432)),
                            border = BorderStroke(1.2.dp, Color(0xFF1E293B)),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Question Number, Type Badge & Points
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
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF1E293B)
                                        ) {
                                            Text(
                                                text = "Question ${currentQuestionIndex + 1}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF93C5FD),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isLongQuestion) Color(0xFF312E81) else Color(0xFF0F2537),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isLongQuestion) Color(0xFFA78BFA).copy(alpha = 0.6f) else Color(0xFF0284C7).copy(alpha = 0.5f)
                                            )
                                        ) {
                                            Text(
                                                text = if (isLongQuestion) "✍️ Written Answer" else "MCQ",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isLongQuestion) Color(0xFFE9D5FF) else Color(0xFF7DD3FC),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "+${q.marks} Marks",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = AmberGold
                                    )
                                }

                                // Question Prompt Text
                                Text(
                                    text = q.question,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    lineHeight = 22.sp
                                )

                                Spacer(Modifier.height(4.dp))

                                if (isLongQuestion) {
                                    val wordCount = remember(currentWritten) {
                                        currentWritten.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color(0xFF070B1F),
                                        border = BorderStroke(
                                            1.4.dp,
                                            if (currentWritten.isNotBlank()) Color(0xFF8B5CF6) else Color(0xFF1E293B)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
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
                                                Text(
                                                    text = "Your Answer Box",
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFC4B5FD)
                                                )
                                                Text(
                                                    text = "$wordCount words • ${currentWritten.length} chars",
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF94A3B8)
                                                )
                                            }

                                            OutlinedTextField(
                                                value = currentWritten,
                                                onValueChange = { writtenAnswers[q.id] = it },
                                                placeholder = {
                                                    Text(
                                                        "Write your detailed answer clearly inside this box...",
                                                        fontSize = 13.5.sp,
                                                        color = Color(0xFF64748B)
                                                    )
                                                },
                                                minLines = 7,
                                                maxLines = 14,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedContainerColor = Color(0xFF0B132B),
                                                    unfocusedContainerColor = Color(0xFF0B132B),
                                                    focusedBorderColor = Color(0xFF8B5CF6),
                                                    unfocusedBorderColor = Color(0xFF334155),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White,
                                                    cursorColor = Color(0xFF38BDF8)
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("exam_long_answer_input_${q.id}")
                                            )

                                            Text(
                                                text = "Tip: Write in complete sentences. Your teacher will review and award up to ${q.marks} marks.",
                                                fontSize = 11.sp,
                                                color = Color(0xFF94A3B8)
                                            )
                                        }
                                    }
                                } else {
                                    // Options A, B, C, D
                                    val optionLetters = listOf("A", "B", "C", "D")
                                    q.options.forEachIndexed { optIdx, optText ->
                                        val isSelected = selectedOpt == optIdx
                                        val letter = optionLetters.getOrElse(optIdx) { "${optIdx + 1}" }

                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSelected) Color(0xFF1E3A8A).copy(alpha = 0.6f) else Color(0xFF070B1F),
                                            border = BorderStroke(
                                                1.5.dp,
                                                if (isSelected) Color(0xFF38BDF8) else Color(0xFF1E293B)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { selectedAnswers[q.id] = optIdx }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                // Letter Circle Badge
                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSelected) Color(0xFF38BDF8) else Color(0xFF1E293B)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = letter,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isSelected) Color(0xFF090D26) else Color(0xFFCBD5E1)
                                                    )
                                                }

                                                Text(
                                                    text = optText,
                                                    fontSize = 14.sp,
                                                    color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                                                    modifier = Modifier.weight(1f)
                                                )

                                                RadioButton(
                                                    selected = isSelected,
                                                    onClick = { selectedAnswers[q.id] = optIdx },
                                                    colors = RadioButtonDefaults.colors(
                                                        selectedColor = Color(0xFF38BDF8),
                                                        unselectedColor = Color(0xFF475569)
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Navigation Buttons Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Previous Button
                        OutlinedButton(
                            onClick = { if (currentQuestionIndex > 0) currentQuestionIndex-- },
                            enabled = currentQuestionIndex > 0,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Previous", fontSize = 12.sp)
                        }

                        // Next or Finish Button
                        if (currentQuestionIndex < exam.questionsCount - 1) {
                            Button(
                                onClick = { currentQuestionIndex++ },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Next", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        } else {
                            Button(
                                onClick = { showSubmitConfirmation = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Submit Exam", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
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

// -------------------------------------------------------------
// PRE-EXAM BRIEFING COMPOSABLE
// -------------------------------------------------------------
@Composable
private fun PreExamBriefing(
    exam: Exam,
    currentTimeMillis: Long,
    onCancel: () -> Unit,
    onBegin: () -> Unit
) {
    val canBegin = exam.isOpenForStudentAt(currentTimeMillis)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Close / Cancel Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("exam_briefing_close_button")
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = Color.White)
            }
            Text("Examination Instructions", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
            Spacer(Modifier.width(48.dp))
        }

        Spacer(Modifier.height(12.dp))

        // Scrollable exam details & rules so bottom actions are never pushed off-screen
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("exam_instructions_scroll_container")
                .verticalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = CyberNavySurface),
                border = BorderStroke(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF1E1B4B),
                        border = BorderStroke(1.dp, Color(0xFF818CF8))
                    ) {
                        Text(
                            text = exam.subjectCategory,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFA78BFA),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Text(
                        text = exam.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White
                    )

                    Text(
                        text = exam.description,
                        fontSize = 13.sp,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }

            // Rules & Parameters Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0B132B)),
                border = BorderStroke(1.dp, Color(0xFF1E293B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Examination Guidelines", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)

                    RuleItem(icon = Icons.Rounded.Timer, title = "Time Limit: ${exam.durationMinutes} Minutes", desc = "Timer starts immediately. Assessment auto-submits when time expires.")
                    if (exam.availableUntilMillis > 0L) {
                        RuleItem(
                            icon = Icons.Rounded.Schedule,
                            title = "Access Closes: ${ExamTimeFormatter.formatShortDateTime(exam.availableUntilMillis)}",
                            desc = "Exam automatically hides from the student panel once this window ends."
                        )
                    }
                    RuleItem(
                        icon = Icons.Rounded.Quiz,
                        title = "${exam.questionBreakdownLabel} (${exam.questionsCount} Total)",
                        desc = if (exam.hasLongQuestions) {
                            "Includes written answer questions evaluated by your teacher. Total marks: ${exam.totalMarks}."
                        } else {
                            "Each question carries ${exam.questions.firstOrNull()?.marks ?: 5} marks. Total marks: ${exam.totalMarks}."
                        }
                    )
                    RuleItem(icon = Icons.Rounded.WorkspacePremium, title = "Pass Criteria: ${exam.passingPercentage}% (${exam.passingMarks} Marks)", desc = "Score ${exam.passingPercentage}% or above to generate your official Verified Certificate.")
                    RuleItem(icon = Icons.Rounded.Download, title = "PDF Certificate Download", desc = "Includes your score, award grade, official seal, and faculty digital signatures.")
                    RuleItem(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "Screenshot & Screen Recording Blocked",
                        desc = "Screenshots, screen recording, and app-switcher previews are disabled during this exam for academic integrity."
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Action Buttons pinned safely above the navigation bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF475569)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .testTag("exam_briefing_cancel_button")
            ) {
                Text(
                    text = "Not Now",
                    color = Color(0xFFCBD5E1),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onBegin,
                enabled = canBegin,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2563EB),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFF1E293B),
                    disabledContentColor = Color(0xFF64748B)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1.35f)
                    .heightIn(min = 50.dp)
                    .testTag("exam_briefing_begin_button")
            ) {
                Text(
                    text = "Begin Exam 🚀",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RuleItem(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, desc: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp).offset(y = 2.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = Color.White)
            Text(desc, fontSize = 11.sp, color = Color(0xFF94A3B8))
        }
    }
}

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

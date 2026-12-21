package com.example.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Exam
import com.example.data.model.ExamQuestionType
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily

private val ActiveExamDeepIndigo = Color(0xFF1F1147)
private val ActiveExamSubIndigo = Color(0xFF453478)
private val ActiveExamRoyalViolet = Color(0xFF7B2AE3)

@Composable
internal fun ActiveExamContent(
    exam: Exam,
    currentQuestionIndex: Int,
    timeRemainingSeconds: Int,
    selectedAnswers: Map<String, Int>,
    writtenAnswers: Map<String, String>,
    onBackClick: () -> Unit,
    onSelectQuestion: (Int) -> Unit,
    onSelectMcqOption: (questionId: String, optionIndex: Int) -> Unit,
    onUpdateWrittenAnswer: (questionId: String, text: String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSubmitClick: () -> Unit
) {
    val currentQuestion = exam.questions.getOrNull(currentQuestionIndex)
    val isLowTime = timeRemainingSeconds < 120
    val minutes = timeRemainingSeconds / 60
    val seconds = timeRemainingSeconds % 60
    val timeStr = String.format("%02d:%02d", minutes, seconds)
    val progress = ((currentQuestionIndex + 1).toFloat() / exam.questionsCount.coerceAtLeast(1))
        .coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF4A13B8),
                        0.16f to Color(0xFF7D34EE),
                        0.42f to Color(0xFFB572FF),
                        0.72f to Color(0xFFD0A3FF),
                        1.0f to Color(0xFF8A38F2)
                    )
                )
            )
    ) {
        // Silky layered backdrop waves
        ActiveExamBackdrop(modifier = Modifier.fillMaxSize())

        // Bottom deep-purple motivational wave banner behind nav bar
        ExamFooterWave(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 15.dp)
                .padding(top = 6.dp, bottom = 74.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top App Bar: Glossy back button, title + subtitle, No Capture pill, Timer pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("active_exam_back_button")
                        .clip(CircleShape)
                        .clickable(onClick = onBackClick),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .shadow(6.dp, CircleShape, ambientColor = Color(0xFF2B076E))
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFFA25BFF), Color(0xFF6A20DF))
                                )
                            )
                            .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exam.title,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Question ${currentQuestionIndex + 1} of ${exam.questionsCount}",
                        fontFamily = BodyFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = Color(0xFFEDE2FF)
                    )
                }

                // No Capture badge
                Row(
                    modifier = Modifier
                        .testTag("exam_screenshot_protected_badge")
                        .clip(CircleShape)
                        .background(Color(0xFF0A3248).copy(alpha = 0.72f))
                        .border(1.3.dp, Color(0xFF2DD4BF).copy(alpha = 0.85f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = "Screenshots Disabled",
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "No Capture",
                        fontFamily = DisplayFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD1FAE5)
                    )
                }

                // Live Countdown Timer pill
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isLowTime) Color(0xFF7F1D1D).copy(alpha = 0.88f)
                            else Color(0xFF42188F).copy(alpha = 0.82f)
                        )
                        .border(
                            1.3.dp,
                            if (isLowTime) Color(0xFFFCA5A5) else Color(0xFFD8B4FE).copy(alpha = 0.85f),
                            CircleShape
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = if (isLowTime) Color(0xFFFCA5A5) else Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = timeStr,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = if (isLowTime) Color(0xFFFEE2E2) else Color.White
                    )
                }
            }

            // Question Selector Pills Row (Q1..Qn)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 1.dp)
            ) {
                items(exam.questions.size) { idx ->
                    val q = exam.questions[idx]
                    val isCurrent = idx == currentQuestionIndex
                    val isAnswered = if (q.questionType == ExamQuestionType.LONG_ANSWER) {
                        !writtenAnswers[q.id].isNullOrBlank()
                    } else {
                        selectedAnswers.containsKey(q.id)
                    }

                    val pillShape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 34.dp, minHeight = 32.dp)
                            .clip(pillShape)
                            .background(
                                brush = when {
                                    isCurrent -> Brush.verticalGradient(
                                        listOf(Color(0xFFB778FF), Color(0xFF7D2AE8))
                                    )
                                    isAnswered -> Brush.verticalGradient(
                                        listOf(
                                            Color(0xFF10B981).copy(alpha = 0.65f),
                                            Color(0xFF047857).copy(alpha = 0.65f)
                                        )
                                    )
                                    else -> Brush.verticalGradient(
                                        listOf(
                                            Color(0xFF3E1B82).copy(alpha = 0.78f),
                                            Color(0xFF2D1166).copy(alpha = 0.78f)
                                        )
                                    )
                                }
                            )
                            .border(
                                width = if (isCurrent) 1.6.dp else 1.dp,
                                color = when {
                                    isCurrent -> Color.White
                                    isAnswered -> Color(0xFF6EE7B7)
                                    else -> Color.White.copy(alpha = 0.30f)
                                },
                                shape = pillShape
                            )
                            .clickable { onSelectQuestion(idx) }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Q${idx + 1}",
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }

            // Sleek glowing blush-pink progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF351470).copy(alpha = 0.65f))
                    .border(1.dp, Color.White.copy(alpha = 0.42f), CircleShape)
                    .padding(1.5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction = progress.coerceAtLeast(0.06f))
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.White,
                                    Color(0xFFFFB5E8),
                                    Color(0xFFD58BFF)
                                )
                            )
                        )
                )
            }

            // Scrollable Question Card + Options
            currentQuestion?.let { q ->
                val selectedOpt = selectedAnswers[q.id]
                val currentWritten = writtenAnswers[q.id] ?: ""
                val isLongQuestion = q.questionType == ExamQuestionType.LONG_ANSWER

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Main Frosted White-Lavender Question Card
                    val qCardShape = RoundedCornerShape(26.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 12.dp,
                                shape = qCardShape,
                                ambientColor = Color(0xFF471299).copy(alpha = 0.30f),
                                spotColor = Color(0xFF471299).copy(alpha = 0.30f)
                            )
                            .clip(qCardShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFFFFFFFF),
                                        Color(0xFFF6ECFF),
                                        Color(0xFFEBD6FF)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(700f, 380f)
                                )
                            )
                            .border(1.6.dp, Color.White, qCardShape)
                    ) {
                        // Subtle decorative lavender wave across upper right
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val w = size.width
                            val h = size.height
                            val wave = Path().apply {
                                moveTo(w * 0.40f, 0f)
                                cubicTo(w * 0.58f, h * 0.14f, w * 0.72f, h * 0.44f, w, h * 0.30f)
                                lineTo(w, 0f)
                                close()
                            }
                            drawPath(
                                wave,
                                brush = Brush.linearGradient(
                                    listOf(
                                        Color(0xFFD9B8FF).copy(alpha = 0.46f),
                                        Color(0xFFEFDFFF).copy(alpha = 0.25f)
                                    )
                                )
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Badge Row: Question X, MCQ/Written, Star +Marks
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xFF9F5BFF), Color(0xFF752BE8))
                                                )
                                            )
                                            .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = "Question ${currentQuestionIndex + 1}",
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFF6B3FD9).copy(alpha = 0.88f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isLongQuestion) Icons.Rounded.Edit
                                            else Icons.AutoMirrored.Rounded.FormatListBulleted,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (isLongQuestion) "Written" else "MCQ",
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }

                                // Golden Star + Marks pill
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFF7140DF).copy(alpha = 0.78f))
                                        .padding(horizontal = 10.dp, vertical = 4.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFFD644),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "+${q.marks} Marks",
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.5.sp,
                                        color = Color(0xFFFFE57F)
                                    )
                                }
                            }

                            // Book+Pencil Illustration | Vertical divider | Question Prompt
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OpenBookPencilIllustration(
                                    modifier = Modifier.size(width = 74.dp, height = 64.dp)
                                )

                                Box(
                                    modifier = Modifier
                                        .width(1.6.dp)
                                        .height(54.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color(0xFF7E3AF2).copy(alpha = 0.25f),
                                                    Color(0xFF5B21B6).copy(alpha = 0.80f),
                                                    Color(0xFF7E3AF2).copy(alpha = 0.25f)
                                                )
                                            )
                                        )
                                )

                                Text(
                                    text = q.question,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ActiveExamDeepIndigo,
                                    lineHeight = 21.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Answer Area: Long Answer Box or Glossy MCQ Pills
                    if (isLongQuestion) {
                        val wordCount = remember(currentWritten) {
                            currentWritten.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                        }
                        val boxShape = RoundedCornerShape(24.dp)
                        Surface(
                            shape = boxShape,
                            color = Color.Transparent,
                            border = BorderStroke(
                                1.5.dp,
                                if (currentWritten.isNotBlank()) ActiveExamRoyalViolet else Color.White
                            ),
                            shadowElevation = 8.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFFFFFFFF), Color(0xFFF3E7FF))
                                        )
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Your Answer Box",
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ActiveExamDeepIndigo
                                    )
                                    Text(
                                        text = "$wordCount words • ${currentWritten.length} chars",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ActiveExamSubIndigo
                                    )
                                }

                                OutlinedTextField(
                                    value = currentWritten,
                                    onValueChange = { onUpdateWrittenAnswer(q.id, it) },
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        fontFamily = BodyFontFamily,
                                        fontSize = 14.sp,
                                        lineHeight = 21.sp,
                                        color = ActiveExamDeepIndigo
                                    ),
                                    placeholder = {
                                        Text(
                                            "Write your detailed answer clearly inside this box...",
                                            fontFamily = BodyFontFamily,
                                            fontSize = 13.5.sp,
                                            color = ActiveExamSubIndigo.copy(alpha = 0.65f)
                                        )
                                    },
                                    minLines = 7,
                                    maxLines = 14,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color(0xFFFAF6FF),
                                        focusedBorderColor = ActiveExamRoyalViolet,
                                        unfocusedBorderColor = Color(0xFFCBB2F5),
                                        focusedTextColor = ActiveExamDeepIndigo,
                                        unfocusedTextColor = ActiveExamDeepIndigo,
                                        cursorColor = ActiveExamRoyalViolet
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("exam_long_answer_input_${q.id}")
                                )

                                Text(
                                    text = "Tip: Write in complete sentences. Your teacher will review and award up to ${q.marks} marks.",
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.sp,
                                    color = ActiveExamSubIndigo
                                )
                            }
                        }
                    } else {
                        val optionLetters = listOf("A", "B", "C", "D")
                        q.options.forEachIndexed { optIdx, optText ->
                            val isSelected = selectedOpt == optIdx
                            val letter = optionLetters.getOrElse(optIdx) { "${optIdx + 1}" }
                            val optShape = CircleShape

                            Surface(
                                shape = optShape,
                                color = Color.Transparent,
                                border = BorderStroke(
                                    width = if (isSelected) 2.2.dp else 1.5.dp,
                                    color = if (isSelected) ActiveExamRoyalViolet else Color.White
                                ),
                                shadowElevation = if (isSelected) 10.dp else 6.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 66.dp)
                                    .clip(optShape)
                                    .clickable { onSelectMcqOption(q.id, optIdx) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .background(
                                            Brush.linearGradient(
                                                colors = if (isSelected) {
                                                    listOf(Color(0xFFEDE0FF), Color(0xFFE0C8FF))
                                                } else {
                                                    listOf(
                                                        Color(0xFFFFFFFF),
                                                        Color(0xFFF6ECFF),
                                                        Color(0xFFEEDBFF)
                                                    )
                                                }
                                            )
                                        )
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // Glossy Radiant Purple Letter Circle
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .shadow(4.dp, CircleShape, ambientColor = Color(0xFF6B21E8))
                                            .clip(CircleShape)
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(Color(0xFF9F5BFF), Color(0xFF671EDB))
                                                )
                                            )
                                            .border(1.2.dp, Color.White.copy(alpha = 0.72f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = letter,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    }

                                    Text(
                                        text = optText,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 14.5.sp,
                                        lineHeight = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ActiveExamDeepIndigo,
                                        modifier = Modifier.weight(1f)
                                    )

                                    // Custom Radio Ring / Selected Check Circle
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) ActiveExamRoyalViolet else Color.Transparent
                                            )
                                            .border(
                                                width = 2.4.dp,
                                                color = ActiveExamRoyalViolet,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Buttons: Previous | Next / Submit Exam
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val canGoPrev = currentQuestionIndex > 0
                Surface(
                    onClick = onPrevious,
                    enabled = canGoPrev,
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(
                        1.5.dp,
                        Color.White.copy(alpha = if (canGoPrev) 0.58f else 0.30f)
                    ),
                    shadowElevation = if (canGoPrev) 8.dp else 2.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .alpha(if (canGoPrev) 1f else 0.65f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF6B28BF),
                                        Color(0xFF421480),
                                        Color(0xFF2D0D5B)
                                    )
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "Previous",
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                if (currentQuestionIndex < exam.questionsCount - 1) {
                    Surface(
                        onClick = onNext,
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.6.dp, Color.White.copy(alpha = 0.90f)),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFFE78FFF),
                                            Color(0xFFC14EFF),
                                            Color(0xFF8C2BE8)
                                        )
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Next",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(7.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = onSubmitClick,
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.6.dp, Color.White.copy(alpha = 0.90f)),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .weight(1.15f)
                            .heightIn(min = 52.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF34D399),
                                            Color(0xFF10B981),
                                            Color(0xFF047857)
                                        )
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Submit Exam",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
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

@Composable
private fun ActiveExamBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Deep violet swoop behind header & Q-chips
        val topSwoop = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.72f, 0f)
            cubicTo(w * 0.55f, h * 0.14f, w * 0.25f, h * 0.08f, 0f, h * 0.19f)
            close()
        }
        drawPath(
            topSwoop,
            brush = Brush.linearGradient(
                listOf(Color(0xFF380C9E).copy(alpha = 0.75f), Color(0xFF6B22DC).copy(alpha = 0.35f))
            )
        )

        // Bright lavender silk ribbon sweeping mid screen
        val midRibbon = Path().apply {
            moveTo(0f, h * 0.30f)
            cubicTo(w * 0.32f, h * 0.20f, w * 0.68f, h * 0.38f, w, h * 0.24f)
            lineTo(w, h * 0.56f)
            cubicTo(w * 0.68f, h * 0.68f, w * 0.28f, h * 0.50f, 0f, h * 0.62f)
            close()
        }
        drawPath(
            midRibbon,
            brush = Brush.horizontalGradient(
                listOf(
                    Color(0xFFD9A6FF).copy(alpha = 0.28f),
                    Color(0xFFF3E2FF).copy(alpha = 0.22f),
                    Color(0xFFC27BFF).copy(alpha = 0.26f)
                )
            )
        )
    }
}

@Composable
private fun ExamFooterWave(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.height(106.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft upper pink-lavender ribbon
            val outerWave = Path().apply {
                moveTo(0f, h * 0.40f)
                cubicTo(w * 0.28f, h * 0.04f, w * 0.72f, h * 0.56f, w, h * 0.14f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                outerWave,
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFFA04BF7).copy(alpha = 0.55f), Color(0xFFD47BFF).copy(alpha = 0.48f))
                )
            )

            // Main deep royal-purple bottom curve extending seamlessly edge-to-edge
            val innerWave = Path().apply {
                moveTo(0f, h * 0.50f)
                cubicTo(w * 0.32f, h * 0.22f, w * 0.68f, h * 0.48f, w, h * 0.26f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                innerWave,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF5215BA), Color(0xFF340B82)),
                    startY = h * 0.24f,
                    endY = h
                )
            )

            // Subtle blue sparkle beside the cap
            drawSparkleStar(Offset(w * 0.22f, h * 0.22f), 7.dp.toPx(), Color(0xFF60A5FA).copy(alpha = 0.85f))
        }

        // Stacked books + Graduation cap on bottom left above system bar
        GradCapBooksIllustration(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 10.dp, bottom = 2.dp)
                .size(width = 76.dp, height = 74.dp)
        )

        // Centered "You Can Do It!" decorative motto above system bar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlourishLines(modifier = Modifier.size(width = 30.dp, height = 10.dp))
            Text(
                text = "You Can Do It!",
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color.White
            )
            FlourishLines(modifier = Modifier.size(width = 30.dp, height = 10.dp))
        }
    }
}

@Composable
private fun FlourishLines(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val topLine = Path().apply {
            moveTo(0f, h * 0.30f)
            quadraticTo(w * 0.5f, h * 0.08f, w, h * 0.30f)
        }
        val botLine = Path().apply {
            moveTo(0f, h * 0.72f)
            quadraticTo(w * 0.5f, h * 0.94f, w, h * 0.72f)
        }
        drawPath(topLine, Color.White.copy(alpha = 0.72f), style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
        drawPath(botLine, Color.White.copy(alpha = 0.72f), style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawSparkleStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.34f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner * 0.45f, center.y - inner * 0.45f, center.x + radius, center.y)
        quadraticTo(center.x + inner * 0.45f, center.y + inner * 0.45f, center.x, center.y + radius)
        quadraticTo(center.x - inner * 0.45f, center.y + inner * 0.45f, center.x - radius, center.y)
        quadraticTo(center.x - inner * 0.45f, center.y - inner * 0.45f, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = color)
}

@Composable
private fun OpenBookPencilIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Sparkle motion dots
        drawLine(Color(0xFFC4B5FD), Offset(w * 0.14f, h * 0.24f), Offset(w * 0.20f, h * 0.30f), 2.2.dp.toPx(), StrokeCap.Round)
        drawLine(Color(0xFFFFD54F), Offset(w * 0.24f, h * 0.16f), Offset(w * 0.27f, h * 0.24f), 2.2.dp.toPx(), StrokeCap.Round)

        rotate(-14f, pivot = Offset(w * 0.48f, h * 0.58f)) {
            // Purple cover
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF8C3CFF), Color(0xFF5313D1))),
                topLeft = Offset(w * 0.08f, h * 0.32f),
                size = Size(w * 0.80f, h * 0.54f),
                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
            )
            // Left white page
            val leftPage = Path().apply {
                moveTo(w * 0.47f, h * 0.35f)
                cubicTo(w * 0.36f, h * 0.26f, w * 0.22f, h * 0.25f, w * 0.13f, h * 0.30f)
                lineTo(w * 0.13f, h * 0.72f)
                cubicTo(w * 0.22f, h * 0.67f, w * 0.36f, h * 0.68f, w * 0.47f, h * 0.77f)
                close()
            }
            drawPath(leftPage, brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFEEE2FF))))
            // Right white page
            val rightPage = Path().apply {
                moveTo(w * 0.49f, h * 0.35f)
                cubicTo(w * 0.60f, h * 0.26f, w * 0.74f, h * 0.25f, w * 0.83f, h * 0.30f)
                lineTo(w * 0.83f, h * 0.72f)
                cubicTo(w * 0.74f, h * 0.67f, w * 0.60f, h * 0.68f, w * 0.49f, h * 0.77f)
                close()
            }
            drawPath(rightPage, brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFEEE2FF))))
            drawLine(Color(0xFF6A29E8), Offset(w * 0.48f, h * 0.36f), Offset(w * 0.48f, h * 0.78f), 1.8.dp.toPx())
            listOf(0.43f, 0.53f, 0.63f).forEach { yf ->
                drawLine(Color(0xFFC0A6F5), Offset(w * 0.20f, h * yf), Offset(w * 0.40f, h * (yf + 0.02f)), 1.9.dp.toPx(), StrokeCap.Round)
                drawLine(Color(0xFFC0A6F5), Offset(w * 0.56f, h * (yf + 0.02f)), Offset(w * 0.74f, h * yf), 1.9.dp.toPx(), StrokeCap.Round)
            }
        }

        // Yellow-orange pencil diagonally over right page
        rotate(34f, pivot = Offset(w * 0.68f, h * 0.44f)) {
            val px = w * 0.63f
            val py = h * 0.14f
            val pw = w * 0.14f
            val ph = h * 0.54f
            drawRoundRect(Color(0xFFFF7A9A), Offset(px, py - h * 0.08f), Size(pw, h * 0.10f), CornerRadius(3.dp.toPx(), 3.dp.toPx()))
            drawRect(Color(0xFFE2E8F0), Offset(px, py), Size(pw, h * 0.06f))
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFFFFCA28), Color(0xFFFF9800)), startX = px, endX = px + pw),
                topLeft = Offset(px, py + h * 0.06f),
                size = Size(pw, ph * 0.76f)
            )
            val tip = Path().apply {
                moveTo(px, py + h * 0.06f + ph * 0.76f)
                lineTo(px + pw, py + h * 0.06f + ph * 0.76f)
                lineTo(px + pw / 2f, py + h * 0.06f + ph * 0.98f)
                close()
            }
            drawPath(tip, Color(0xFFFFE0B2))
            val lead = Path().apply {
                moveTo(px + pw * 0.30f, py + h * 0.06f + ph * 0.89f)
                lineTo(px + pw * 0.70f, py + h * 0.06f + ph * 0.89f)
                lineTo(px + pw / 2f, py + h * 0.06f + ph * 0.98f)
                close()
            }
            drawPath(lead, Color(0xFF4E342E))
        }
    }
}

@Composable
private fun GradCapBooksIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Bottom blue book
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFF2563EB), Color(0xFF1D4ED8))),
            topLeft = Offset(w * 0.06f, h * 0.74f),
            size = Size(w * 0.86f, h * 0.22f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        )
        drawRoundRect(Color(0xFFF8FAFC), Offset(w * 0.14f, h * 0.79f), Size(w * 0.72f, h * 0.12f), CornerRadius(3.dp.toPx(), 3.dp.toPx()))

        // Middle coral-orange book
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFFFF7043), Color(0xFFE64A19))),
            topLeft = Offset(w * 0.10f, h * 0.54f),
            size = Size(w * 0.80f, h * 0.20f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        )
        drawRoundRect(Color(0xFFFFF8E1), Offset(w * 0.18f, h * 0.59f), Size(w * 0.66f, h * 0.10f), CornerRadius(3.dp.toPx(), 3.dp.toPx()))

        // Graduation cap skull base
        val capBase = Path().apply {
            moveTo(w * 0.28f, h * 0.34f)
            lineTo(w * 0.72f, h * 0.34f)
            lineTo(w * 0.70f, h * 0.54f)
            quadraticTo(w * 0.50f, h * 0.62f, w * 0.30f, h * 0.54f)
            close()
        }
        drawPath(capBase, brush = Brush.verticalGradient(listOf(Color(0xFF312E81), Color(0xFF1E1B4B))))

        // Diamond mortarboard top
        val board = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.96f, h * 0.28f)
            lineTo(w * 0.50f, h * 0.44f)
            lineTo(w * 0.04f, h * 0.28f)
            close()
        }
        drawPath(
            board,
            brush = Brush.linearGradient(
                listOf(Color(0xFF4F46E5), Color(0xFF2563EB), Color(0xFF1E1B4B)),
                start = Offset(w * 0.2f, h * 0.1f),
                end = Offset(w * 0.8f, h * 0.45f)
            )
        )
        drawPath(board, Color(0xFF818CF8).copy(alpha = 0.65f), style = Stroke(1.2.dp.toPx(), join = StrokeJoin.Round))

        // Golden tassel
        val tasselLine = Path().apply {
            moveTo(w * 0.50f, h * 0.26f)
            lineTo(w * 0.14f, h * 0.36f)
            lineTo(w * 0.14f, h * 0.56f)
        }
        drawPath(tasselLine, Color(0xFFFFCA28), style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Color(0xFFFFD54F), radius = 3.dp.toPx(), center = Offset(w * 0.50f, h * 0.26f))
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFD54F), Color(0xFFF59E0B))),
            topLeft = Offset(w * 0.10f, h * 0.55f),
            size = Size(w * 0.08f, h * 0.16f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
    }
}

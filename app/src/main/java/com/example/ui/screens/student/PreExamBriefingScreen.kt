package com.example.ui.screens.student

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Exam
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.util.ExamTimeFormatter

private val ExamDeepIndigo = Color(0xFF1F1147)
private val ExamSubIndigo = Color(0xFF423175)
private val ExamPillDark = Color(0xFF4F1A9C)
private val ExamPillDarkBottom = Color(0xFF311164)

@Composable
internal fun PreExamBriefing(
    exam: Exam,
    currentTimeMillis: Long,
    onCancel: () -> Unit,
    onBegin: () -> Unit
) {
    val canBegin = exam.isOpenForStudentAt(currentTimeMillis)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF6B22E2),
                        0.18f to Color(0xFF8C41F5),
                        0.42f to Color(0xFFB36FFF),
                        0.72f to Color(0xFFBE7BFF),
                        1.0f to Color(0xFFA04AF7)
                    )
                )
            )
    ) {
        // Silky layered royal-violet & orchid wave backdrop
        ExamBriefingBackdrop(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 14.dp)
        ) {
            // Top Header: frosted X, title + subtitle, tilted 3D clipboard & pencil
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("exam_briefing_close_button")
                        .clip(CircleShape)
                        .clickable(onClick = onCancel),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.30f),
                                        Color(0xFFB887FF).copy(alpha = 0.22f)
                                    )
                                )
                            )
                            .border(
                                width = 1.25.dp,
                                color = Color.White.copy(alpha = 0.62f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Examination Instructions",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                        lineHeight = 22.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Please read the guidelines carefully before starting",
                        fontFamily = BodyFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        color = Color(0xFFF3EBFF),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(6.dp))

                ClipboardPencilIllustration(
                    modifier = Modifier.size(width = 76.dp, height = 74.dp)
                )
            }

            // Scrollable Exam Info Card + Guidelines Glass Container
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("exam_instructions_scroll_container")
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Exam Info Card
                ExamHeroCard(exam = exam)

                // Examination Guidelines Outer Glass Container
                ExamGuidelinesCard(exam = exam)
            }

            Spacer(Modifier.height(10.dp))

            // Bottom Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Not Now dark plum glossy capsule
                Surface(
                    onClick = onCancel,
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(
                        1.4.dp,
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.55f),
                                Color(0xFFC29BFF).copy(alpha = 0.35f)
                            )
                        )
                    ),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("exam_briefing_cancel_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF6B28BF),
                                        Color(0xFF421480),
                                        Color(0xFF2E0D5C)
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
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "Not Now",
                                fontFamily = DisplayFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Begin Exam glowing orchid-violet capsule
                Surface(
                    onClick = onBegin,
                    enabled = canBegin,
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(
                        1.6.dp,
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (canBegin) 0.92f else 0.38f),
                                Color(0xFFE0B8FF).copy(alpha = if (canBegin) 0.65f else 0.25f)
                            )
                        )
                    ),
                    shadowElevation = if (canBegin) 12.dp else 2.dp,
                    modifier = Modifier
                        .weight(1.22f)
                        .heightIn(min = 52.dp)
                        .alpha(if (canBegin) 1f else 0.62f)
                        .testTag("exam_briefing_begin_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFFD9A6FF),
                                        Color(0xFF9F4BF9),
                                        Color(0xFF7B2AE3)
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
                                imageVector = Icons.Rounded.RocketLaunch,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "Begin Exam",
                                fontFamily = DisplayFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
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

@Composable
private fun ExamBriefingBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Deep royal violet upper curve behind header
        val topWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.16f)
            cubicTo(w * 0.72f, h * 0.11f, w * 0.40f, h * 0.21f, 0f, h * 0.15f)
            close()
        }
        drawPath(
            path = topWave,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF3E10A8), Color(0xFF6B22DC).copy(alpha = 0.75f)),
                start = Offset(0f, 0f),
                end = Offset(w, h * 0.16f)
            )
        )

        // Bright orchid silky ribbon sweeping top-left to mid-right
        val midWave = Path().apply {
            moveTo(0f, h * 0.26f)
            cubicTo(w * 0.28f, h * 0.18f, w * 0.65f, h * 0.34f, w, h * 0.22f)
            lineTo(w, h * 0.46f)
            cubicTo(w * 0.65f, h * 0.56f, w * 0.32f, h * 0.40f, 0f, h * 0.50f)
            close()
        }
        drawPath(
            path = midWave,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFFD9A6FF).copy(alpha = 0.28f),
                    Color(0xFFE9C9FF).copy(alpha = 0.18f),
                    Color(0xFFB36CFF).copy(alpha = 0.26f)
                )
            )
        )

        // Soft glowing bottom wave pool behind buttons
        val bottomWave = Path().apply {
            moveTo(0f, h * 0.84f)
            cubicTo(w * 0.30f, h * 0.78f, w * 0.70f, h * 0.90f, w, h * 0.82f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = bottomWave,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF933CF2).copy(alpha = 0.45f),
                    Color(0xFF7624D9).copy(alpha = 0.62f)
                ),
                startY = h * 0.80f,
                endY = h
            )
        )

        // Golden & warm-white sparkle stars around clipboard area
        drawFourPointStar(Offset(w * 0.60f, h * 0.045f), 6.dp.toPx(), Color(0xFFFFD866))
        drawFourPointStar(Offset(w * 0.70f, h * 0.095f), 9.dp.toPx(), Color(0xFFFFE58F))
        drawFourPointStar(Offset(w * 0.94f, h * 0.032f), 5.5.dp.toPx(), Color(0xFFFFDF73))
        drawFourPointStar(Offset(w * 0.71f, h * 0.048f), 4.dp.toPx(), Color.White.copy(alpha = 0.85f))
        drawCircle(Color(0xFFFFDA66).copy(alpha = 0.85f), radius = 2.5.dp.toPx(), center = Offset(w * 0.92f, h * 0.13f))
    }
}

@Composable
private fun ExamHeroCard(exam: Exam) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = Color(0xFF4F14A8).copy(alpha = 0.35f),
                spotColor = Color(0xFF4F14A8).copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFF6EEFF),
                        Color(0xFFEEDCFF)
                    ),
                    start = Offset.Zero,
                    end = Offset(700f, 500f)
                )
            )
            .border(width = 1.6.dp, color = Color.White, shape = shape)
    ) {
        // Subtle sweeping lavender wave ribbon across upper-right of the card
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val upperWave = Path().apply {
                moveTo(w * 0.42f, 0f)
                cubicTo(w * 0.62f, h * 0.04f, w * 0.72f, h * 0.40f, w, h * 0.34f)
                lineTo(w, 0f)
                close()
            }
            drawPath(
                path = upperWave,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFD5B0FF).copy(alpha = 0.50f),
                        Color(0xFFEBD6FF).copy(alpha = 0.30f)
                    ),
                    start = Offset(w * 0.5f, 0f),
                    end = Offset(w, h * 0.36f)
                )
            )
            val waveHighlight = Path().apply {
                moveTo(w * 0.42f, 0f)
                cubicTo(w * 0.62f, h * 0.04f, w * 0.72f, h * 0.40f, w, h * 0.34f)
            }
            drawPath(
                path = waveHighlight,
                color = Color.White.copy(alpha = 0.72f),
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Glossy purple subject pill
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF9E5BFF), Color(0xFF752BE8))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = exam.subjectCategory,
                    fontFamily = DisplayFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            // Bold Exam Title
            Text(
                text = exam.title,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 21.sp,
                lineHeight = 25.sp,
                color = ExamDeepIndigo
            )

            // Subtle divider line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFD9C2FF).copy(alpha = 0.2f),
                                Color(0xFFCFAEFD).copy(alpha = 0.8f),
                                Color(0xFFD9C2FF).copy(alpha = 0.2f)
                            )
                        )
                    )
            )

            // Open Book 3D illustration + description text
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OpenBookIllustration(
                    modifier = Modifier.size(width = 76.dp, height = 62.dp)
                )

                Text(
                    text = exam.description,
                    fontFamily = BodyFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = ExamDeepIndigo.copy(alpha = 0.90f),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ExamGuidelinesCard(exam: Exam) {
    val containerShape = RoundedCornerShape(26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = containerShape,
                ambientColor = Color(0xFF471299).copy(alpha = 0.28f),
                spotColor = Color(0xFF471299).copy(alpha = 0.28f)
            )
            .clip(containerShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF8C3BF0).copy(alpha = 0.56f),
                        Color(0xFFAD5BFF).copy(alpha = 0.44f),
                        Color(0xFF913DF2).copy(alpha = 0.52f)
                    )
                )
            )
            .border(
                width = 1.4.dp,
                color = Color.White.copy(alpha = 0.62f),
                shape = containerShape
            )
            .padding(horizontal = 11.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Pill Header with Trophy flanked by soft lines
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.5.dp)
                        .background(Color.White.copy(alpha = 0.42f))
                )

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF7725E0), Color(0xFF5A16BD))
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    MiniTrophyIcon(modifier = Modifier.size(18.dp))
                    Text(
                        text = "Examination Guidelines",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = Color.White
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.5.dp)
                        .background(Color.White.copy(alpha = 0.42f))
                )
            }

            // 1. Time Limit
            GuidelinePillCard(
                title = "Time Limit: ${exam.durationMinutes} Minutes",
                desc = "Timer starts immediately. Assessment auto-submits when time expires.",
                iconContent = { Stopwatch3DIcon(modifier = Modifier.size(46.dp)) }
            )

            // Optional Scheduled Access Closes row
            if (exam.availableUntilMillis > 0L) {
                GuidelinePillCard(
                    title = "Access Closes: ${ExamTimeFormatter.formatShortDateTime(exam.availableUntilMillis)}",
                    desc = "Exam automatically hides from the student panel once this window ends.",
                    iconContent = { Stopwatch3DIcon(modifier = Modifier.size(46.dp), accentViolet = true) }
                )
            }

            // 2. Question Breakdown
            GuidelinePillCard(
                title = "${exam.questionBreakdownLabel} (${exam.questionsCount} Total)",
                desc = if (exam.hasLongQuestions) {
                    "Includes written answer questions evaluated by your teacher. Total marks: ${exam.totalMarks}."
                } else {
                    "Each question carries ${exam.questions.firstOrNull()?.marks ?: 5} marks. Total marks: ${exam.totalMarks}."
                },
                iconContent = { ChecklistDoc3DIcon(modifier = Modifier.size(46.dp)) }
            )

            // 3. Pass Criteria
            GuidelinePillCard(
                title = "Pass Criteria: ${exam.passingPercentage}% (${exam.passingMarks} Marks)",
                desc = "Score ${exam.passingPercentage}% or above to generate your official Verified Certificate.",
                iconContent = { AwardMedal3DIcon(modifier = Modifier.size(46.dp)) }
            )

            // 4. PDF Certificate Download
            GuidelinePillCard(
                title = "PDF Certificate Download",
                desc = "Includes your score, award grade, official seal, and faculty digital signatures.",
                iconContent = { PdfBadge3DIcon(modifier = Modifier.size(46.dp)) }
            )

            // 5. Screenshot & Screen Recording Blocked
            GuidelinePillCard(
                title = "Screenshot & Screen Recording Blocked",
                desc = "Screenshots, screen recording, and app-switcher previews are disabled during this exam for academic integrity.",
                iconContent = { GreenShield3DIcon(modifier = Modifier.size(46.dp)) }
            )
        }
    }
}

@Composable
private fun GuidelinePillCard(
    title: String,
    desc: String,
    iconContent: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 5.dp,
                shape = shape,
                ambientColor = Color(0xFF471299).copy(alpha = 0.22f),
                spotColor = Color(0xFF471299).copy(alpha = 0.22f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFF6ECFF),
                        Color(0xFFEDD9FF)
                    ),
                    start = Offset.Zero,
                    end = Offset(700f, 160f)
                )
            )
            .border(width = 1.4.dp, color = Color.White, shape = shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            iconContent()
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.5.sp,
                lineHeight = 17.sp,
                color = ExamDeepIndigo
            )
            Text(
                text = desc,
                fontFamily = BodyFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.2.sp,
                lineHeight = 14.5.sp,
                color = ExamSubIndigo
            )
        }
    }
}

// -------------------------------------------------------------
// CUSTOM GLOSSY 3D-STYLE VECTOR ILLUSTRATIONS
// -------------------------------------------------------------

private fun DrawScope.drawFourPointStar(center: Offset, radius: Float, color: Color) {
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
private fun ClipboardPencilIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        rotate(degrees = 11f, pivot = Offset(w * 0.48f, h * 0.50f)) {
            // Soft shadow
            drawRoundRect(
                color = Color(0xFF28066E).copy(alpha = 0.28f),
                topLeft = Offset(w * 0.14f, h * 0.16f),
                size = Size(w * 0.62f, h * 0.78f),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )
            // Purple-blue board backing
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF7B4DFF), Color(0xFF4217B8))
                ),
                topLeft = Offset(w * 0.12f, h * 0.12f),
                size = Size(w * 0.60f, h * 0.76f),
                cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
            )
            // White paper sheet
            drawRoundRect(
                color = Color(0xFFFCF9FF),
                topLeft = Offset(w * 0.18f, h * 0.20f),
                size = Size(w * 0.48f, h * 0.62f),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )
            // Top blue-periwinkle clip
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF9FB4FF), Color(0xFF5A6CF5))
                ),
                topLeft = Offset(w * 0.28f, h * 0.08f),
                size = Size(w * 0.28f, h * 0.13f),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawCircle(
                color = Color(0xFF401BA8),
                radius = 2.6.dp.toPx(),
                center = Offset(w * 0.42f, h * 0.11f)
            )
            // 3 Checkboxes + lines
            val rowYs = listOf(0.32f, 0.49f, 0.66f)
            rowYs.forEach { ry ->
                val y = h * ry
                drawRoundRect(
                    color = Color(0xFF6A48F5).copy(alpha = 0.20f),
                    topLeft = Offset(w * 0.22f, y - 4.5.dp.toPx()),
                    size = Size(9.dp.toPx(), 9.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                val check = Path().apply {
                    moveTo(w * 0.235f, y)
                    lineTo(w * 0.26f, y + 2.5.dp.toPx())
                    lineTo(w * 0.305f, y - 3.dp.toPx())
                }
                drawPath(
                    check,
                    color = Color(0xFF5B3AF5),
                    style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawLine(
                    color = Color(0xFFB5A4E0),
                    start = Offset(w * 0.36f, y - 1.5.dp.toPx()),
                    end = Offset(w * 0.59f, y - 1.5.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFD6C9F5),
                    start = Offset(w * 0.36f, y + 2.5.dp.toPx()),
                    end = Offset(w * 0.54f, y + 2.5.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Yellow-orange pencil tilted across right
        rotate(degrees = 44f, pivot = Offset(w * 0.72f, h * 0.56f)) {
            val px = w * 0.65f
            val py = h * 0.20f
            val pw = w * 0.13f
            val ph = h * 0.54f
            // Eraser
            drawRoundRect(
                color = Color(0xFFFF7A9A),
                topLeft = Offset(px, py - h * 0.08f),
                size = Size(pw, h * 0.10f),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            // Metal ferrule
            drawRect(
                color = Color(0xFFE2E8F0),
                topLeft = Offset(px, py),
                size = Size(pw, h * 0.06f)
            )
            // Pencil body
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFFFFB703), Color(0xFFFF9800), Color(0xFFE86A00)),
                    startX = px,
                    endX = px + pw
                ),
                topLeft = Offset(px, py + h * 0.06f),
                size = Size(pw, ph * 0.78f)
            )
            // Wooden tip
            val tipPath = Path().apply {
                moveTo(px, py + h * 0.06f + ph * 0.78f)
                lineTo(px + pw, py + h * 0.06f + ph * 0.78f)
                lineTo(px + pw / 2f, py + h * 0.06f + ph * 0.98f)
                close()
            }
            drawPath(tipPath, color = Color(0xFFFFE0B2))
            // Lead point
            val leadPath = Path().apply {
                moveTo(px + pw * 0.30f, py + h * 0.06f + ph * 0.90f)
                lineTo(px + pw * 0.70f, py + h * 0.06f + ph * 0.90f)
                lineTo(px + pw / 2f, py + h * 0.06f + ph * 0.98f)
                close()
            }
            drawPath(leadPath, color = Color(0xFF3E2723))
        }
    }
}

@Composable
private fun OpenBookIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Motion sparks top-left
        drawLine(
            color = Color(0xFFFFB300),
            start = Offset(w * 0.06f, h * 0.24f),
            end = Offset(w * 0.14f, h * 0.32f),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFFFCA28),
            start = Offset(w * 0.15f, h * 0.12f),
            end = Offset(w * 0.19f, h * 0.24f),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )

        rotate(degrees = -14f, pivot = Offset(w * 0.52f, h * 0.58f)) {
            // Purple cover base
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF8C3CFF), Color(0xFF5313D1))
                ),
                topLeft = Offset(w * 0.10f, h * 0.30f),
                size = Size(w * 0.80f, h * 0.56f),
                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
            )
            // Left white curved page
            val leftPage = Path().apply {
                moveTo(w * 0.49f, h * 0.33f)
                cubicTo(w * 0.38f, h * 0.23f, w * 0.24f, h * 0.22f, w * 0.15f, h * 0.27f)
                lineTo(w * 0.15f, h * 0.72f)
                cubicTo(w * 0.24f, h * 0.67f, w * 0.38f, h * 0.68f, w * 0.49f, h * 0.77f)
                close()
            }
            drawPath(leftPage, brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFEEE2FF))))
            // Right white curved page
            val rightPage = Path().apply {
                moveTo(w * 0.51f, h * 0.33f)
                cubicTo(w * 0.62f, h * 0.23f, w * 0.76f, h * 0.22f, w * 0.85f, h * 0.27f)
                lineTo(w * 0.85f, h * 0.72f)
                cubicTo(w * 0.76f, h * 0.67f, w * 0.62f, h * 0.68f, w * 0.51f, h * 0.77f)
                close()
            }
            drawPath(rightPage, brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFEEE2FF))))

            // Spine divider
            drawLine(
                color = Color(0xFF6A29E8),
                start = Offset(w * 0.50f, h * 0.34f),
                end = Offset(w * 0.50f, h * 0.78f),
                strokeWidth = 2.dp.toPx()
            )
            // Page text lines
            listOf(0.41f, 0.51f, 0.61f).forEach { yFrac ->
                drawLine(
                    color = Color(0xFFC0A6F5),
                    start = Offset(w * 0.22f, h * yFrac),
                    end = Offset(w * 0.42f, h * (yFrac + 0.02f)),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFC0A6F5),
                    start = Offset(w * 0.58f, h * (yFrac + 0.02f)),
                    end = Offset(w * 0.78f, h * yFrac),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun MiniTrophyIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Left & right handles
        drawArc(
            color = Color(0xFFFFB703),
            startAngle = 90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.05f, h * 0.20f),
            size = Size(w * 0.30f, h * 0.34f),
            style = Stroke(width = 2.dp.toPx())
        )
        drawArc(
            color = Color(0xFFFFB703),
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.65f, h * 0.20f),
            size = Size(w * 0.30f, h * 0.34f),
            style = Stroke(width = 2.dp.toPx())
        )
        // Cup
        val cup = Path().apply {
            moveTo(w * 0.20f, h * 0.14f)
            lineTo(w * 0.80f, h * 0.14f)
            cubicTo(w * 0.78f, h * 0.56f, w * 0.60f, h * 0.65f, w * 0.50f, h * 0.65f)
            cubicTo(w * 0.40f, h * 0.65f, w * 0.22f, h * 0.56f, w * 0.20f, h * 0.14f)
            close()
        }
        drawPath(cup, brush = Brush.verticalGradient(listOf(Color(0xFFFFE566), Color(0xFFFFA000))))
        // Stem & base
        drawRect(Color(0xFFFFA000), topLeft = Offset(w * 0.43f, h * 0.64f), size = Size(w * 0.14f, h * 0.16f))
        drawRoundRect(
            color = Color(0xFFFF8F00),
            topLeft = Offset(w * 0.28f, h * 0.78f),
            size = Size(w * 0.44f, h * 0.14f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }
}

@Composable
private fun Stopwatch3DIcon(modifier: Modifier = Modifier, accentViolet: Boolean = false) {
    val bodyTop = if (accentViolet) Color(0xFFB388FF) else Color(0xFF4FC3F7)
    val bodyBot = if (accentViolet) Color(0xFF651FFF) else Color(0xFF1D4ED8)
    val speedColor = if (accentViolet) Color(0xFFD1C4E9) else Color(0xFF93C5FD)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.58f
        val cy = h * 0.56f
        val r = w * 0.34f

        // Speed lines on left
        listOf(0.40f to 0.08f, 0.54f to 0.04f, 0.68f to 0.11f).forEach { (yf, xStart) ->
            drawLine(
                color = speedColor,
                start = Offset(w * xStart, h * yf),
                end = Offset(w * 0.22f, h * yf),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        // Top button
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(bodyTop, bodyBot)),
            topLeft = Offset(cx - w * 0.10f, h * 0.08f),
            size = Size(w * 0.20f, h * 0.10f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
        drawRect(bodyBot, topLeft = Offset(cx - w * 0.045f, h * 0.16f), size = Size(w * 0.09f, h * 0.08f))
        // Side pusher
        rotate(38f, pivot = Offset(cx + r * 0.78f, cy - r * 0.72f)) {
            drawRoundRect(
                color = bodyTop,
                topLeft = Offset(cx + r * 0.66f, cy - r * 0.84f),
                size = Size(w * 0.12f, h * 0.08f),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
        // Outer body
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(bodyTop, bodyBot),
                center = Offset(cx - r * 0.28f, cy - r * 0.30f),
                radius = r * 1.4f
            ),
            radius = r,
            center = Offset(cx, cy)
        )
        // White dial
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White, Color(0xFFE0F2FE))),
            radius = r * 0.76f,
            center = Offset(cx, cy)
        )
        // Tick marks
        listOf(-90f, 0f, 90f, 180f).forEach { deg ->
            rotate(deg, pivot = Offset(cx, cy)) {
                drawLine(
                    color = bodyBot,
                    start = Offset(cx, cy - r * 0.64f),
                    end = Offset(cx, cy - r * 0.50f),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        // Hands
        drawLine(bodyBot, Offset(cx, cy), Offset(cx + r * 0.04f, cy - r * 0.42f), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
        drawLine(Color(0xFF3B82F6), Offset(cx, cy), Offset(cx - r * 0.26f, cy + r * 0.22f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(bodyBot, radius = 2.5.dp.toPx(), center = Offset(cx, cy))
    }
}

@Composable
private fun ChecklistDoc3DIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Rounded purple-backed sheet
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF5B21B6))),
            topLeft = Offset(w * 0.16f, h * 0.10f),
            size = Size(w * 0.68f, h * 0.80f),
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
        )
        // Inner white page
        drawRoundRect(
            color = Color(0xFFFDFBFF),
            topLeft = Offset(w * 0.22f, h * 0.16f),
            size = Size(w * 0.56f, h * 0.68f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        )
        // Corner question dot badge
        drawCircle(
            color = Color(0xFF7C3AED),
            radius = 5.5.dp.toPx(),
            center = Offset(w * 0.36f, h * 0.31f)
        )
        drawLine(Color.White, Offset(w * 0.36f, h * 0.27f), Offset(w * 0.36f, h * 0.32f), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(Color.White, radius = 1.dp.toPx(), center = Offset(w * 0.36f, h * 0.355f))
        // Check rows
        listOf(0.51f, 0.68f).forEach { yf ->
            val y = h * yf
            val check = Path().apply {
                moveTo(w * 0.29f, y)
                lineTo(w * 0.34f, y + 3.dp.toPx())
                lineTo(w * 0.42f, y - 4.dp.toPx())
            }
            drawPath(check, color = Color(0xFF6D28D9), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawLine(Color(0xFF8B5CF6), Offset(w * 0.49f, y), Offset(w * 0.70f, y), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
        }
        drawLine(Color(0xFFA78BFA), Offset(w * 0.49f, h * 0.31f), Offset(w * 0.70f, h * 0.31f), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
private fun AwardMedal3DIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.42f

        // Left & right pink-red ribbons
        val leftRibbon = Path().apply {
            moveTo(cx - w * 0.14f, cy + h * 0.16f)
            lineTo(cx - w * 0.28f, h * 0.90f)
            lineTo(cx - w * 0.12f, h * 0.80f)
            lineTo(cx - w * 0.02f, h * 0.92f)
            lineTo(cx - w * 0.01f, cy + h * 0.18f)
            close()
        }
        val rightRibbon = Path().apply {
            moveTo(cx + w * 0.14f, cy + h * 0.16f)
            lineTo(cx + w * 0.28f, h * 0.90f)
            lineTo(cx + w * 0.12f, h * 0.80f)
            lineTo(cx + w * 0.02f, h * 0.92f)
            lineTo(cx + w * 0.01f, cy + h * 0.18f)
            close()
        }
        drawPath(leftRibbon, brush = Brush.verticalGradient(listOf(Color(0xFFFF4D6D), Color(0xFFE11D48))))
        drawPath(rightRibbon, brush = Brush.verticalGradient(listOf(Color(0xFFFF6B8A), Color(0xFFBE123C))))

        // Scalloped golden outer medal
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFE566), Color(0xFFFF9800)),
                center = Offset(cx - w * 0.08f, cy - h * 0.08f),
                radius = w * 0.40f
            ),
            radius = w * 0.31f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color(0xFFF59E0B),
            radius = w * 0.23f,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx())
        )
        // Bright gold star
        drawFourPointStar(Offset(cx, cy), w * 0.14f, Color(0xFFFFF59D))
    }
}

@Composable
private fun PdfBadge3DIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val docPath = Path().apply {
            moveTo(w * 0.22f, h * 0.10f)
            lineTo(w * 0.62f, h * 0.10f)
            lineTo(w * 0.82f, h * 0.30f)
            lineTo(w * 0.82f, h * 0.82f)
            quadraticTo(w * 0.82f, h * 0.90f, w * 0.72f, h * 0.90f)
            lineTo(w * 0.24f, h * 0.90f)
            quadraticTo(w * 0.16f, h * 0.90f, w * 0.16f, h * 0.82f)
            lineTo(w * 0.16f, h * 0.18f)
            quadraticTo(w * 0.16f, h * 0.10f, w * 0.22f, h * 0.10f)
            close()
        }
        drawPath(
            docPath,
            brush = Brush.verticalGradient(listOf(Color(0xFFFF5C5C), Color(0xFFDC2626), Color(0xFFB91C1C)))
        )
        // Folded corner flap
        val fold = Path().apply {
            moveTo(w * 0.62f, h * 0.10f)
            lineTo(w * 0.62f, h * 0.30f)
            lineTo(w * 0.82f, h * 0.30f)
            close()
        }
        drawPath(fold, color = Color(0xFFFCA5A5))
        // Crisp PDF label
        drawContext.canvas.nativeCanvas.drawText(
            "PDF",
            w * 0.49f,
            h * 0.65f,
            Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = w * 0.27f
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
            }
        )
    }
}

@Composable
private fun GreenShield3DIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.10f)
            lineTo(w * 0.84f, h * 0.24f)
            cubicTo(w * 0.84f, h * 0.58f, w * 0.68f, h * 0.80f, w * 0.50f, h * 0.91f)
            cubicTo(w * 0.32f, h * 0.80f, w * 0.16f, h * 0.58f, w * 0.16f, h * 0.24f)
            close()
        }
        drawPath(
            shield,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF34D399), Color(0xFF10B981), Color(0xFF047857)),
                start = Offset(w * 0.2f, h * 0.1f),
                end = Offset(w * 0.8f, h * 0.9f)
            )
        )
        drawPath(
            shield,
            color = Color(0xFFA7F3D0).copy(alpha = 0.85f),
            style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round)
        )
        val check = Path().apply {
            moveTo(w * 0.34f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.62f)
            lineTo(w * 0.68f, h * 0.38f)
        }
        drawPath(
            check,
            color = Color.White,
            style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

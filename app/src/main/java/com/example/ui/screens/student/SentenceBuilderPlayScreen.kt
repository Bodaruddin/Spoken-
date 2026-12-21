@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SentenceBuilderChallenge
import com.example.data.model.SentenceBuilderPack
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldSuccess
import com.example.util.AssameseTranslator

private data class SentenceBuilderToken(val id: Int, val text: String)

@Composable
fun SentenceBuilderPlayScreen(
    activePack: SentenceBuilderPack,
    packChallenges: List<SentenceBuilderChallenge>,
    sessionChallenges: List<SentenceBuilderChallenge>,
    safeIndex: Int,
    roundNumber: Int,
    completedSentenceIds: Set<String>,
    onBackToChallenges: () -> Unit,
    onSpeakAudio: (String) -> Unit,
    onSentenceCompleted: (SentenceBuilderChallenge) -> Unit,
    onRewardWin: (xp: Int, coins: Int) -> Unit,
    onNextSentence: () -> Unit,
    onPlayAgain: () -> Unit,
    onTranslateSentence: (suspend (String) -> AssameseTranslator.TranslationResult)? = null,
    modifier: Modifier = Modifier
) {
    val current = sessionChallenges.getOrNull(safeIndex)
    val scrollState = rememberScrollState()

    LaunchedEffect(roundNumber, safeIndex) {
        scrollState.animateScrollTo(0)
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        GamePastelBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Bar: Glowing Challenges Back Pill + Center Title + Glowing XP Pill
            SentenceBuilderPlayHeader(
                packTitle = activePack.title,
                sentenceCount = sessionChallenges.size,
                difficulty = activePack.difficulty,
                xpReward = activePack.xpReward,
                onBackClick = onBackToChallenges
            )

            if (current == null) {
                SentenceBuilderEmptyPackCard(
                    packTitle = activePack.title,
                    onChooseAnother = onBackToChallenges
                )
            } else {
                // Tokenize target sentence with unique IDs to handle duplicate words cleanly
                val initialTokens = remember(roundNumber, current.id) {
                    current.targetSentence.trim().split(Regex("\\s+")).mapIndexed { index, word ->
                        SentenceBuilderToken(index, word)
                    }
                }
                val shuffledChips = remember(roundNumber, current.id) {
                    val shuffled = initialTokens.shuffled()
                    if (initialTokens.size > 1 && shuffled.map { it.text } == initialTokens.map { it.text }) {
                        shuffled.reversed()
                    } else {
                        shuffled
                    }
                }

                var selectedChips by remember(roundNumber, current.id) { mutableStateOf(listOf<SentenceBuilderToken>()) }
                var isCorrect by remember(roundNumber, current.id) { mutableStateOf<Boolean?>(null) }
                var hasAwarded by remember(roundNumber, current.id) { mutableStateOf(false) }

                val remainingChips = remember(shuffledChips, selectedChips) {
                    val selectedIds = selectedChips.map { it.id }.toSet()
                    shuffledChips.filterNot { selectedIds.contains(it.id) }
                }

                // Main Frosted Pastel Glass Card
                GamePastelCard(
                    cornerRadius = 26.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sb_main_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Card Header: Purple List Icon Badge + Title + Cyan Counter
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
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFFA855F7), Color(0xFF6366F1))
                                            )
                                        )
                                        .border(
                                            1.1.dp,
                                            Color(0xFFE9D5FF).copy(alpha = 0.7f),
                                            RoundedCornerShape(11.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                Text(
                                    text = "Assemble Sentence Syntax:",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.5.sp,
                                    color = GamePastelColors.InkDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Column(horizontalAlignment = Alignment.End) {
                                GamePastelBadge(
                                    text = "${safeIndex + 1}/${sessionChallenges.size}",
                                    fontSize = 11.5.sp
                                )
                                if (current.createdBy.isNotBlank() && current.createdBy != "System") {
                                    Text(
                                        text = "By ${current.createdBy}",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 10.sp,
                                        color = GamePastelColors.InkSoft,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Soft Lavender Hint Banner
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFFF3E8FF),
                            border = BorderStroke(1.3.dp, Color(0xFFC084FC)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSpeakAudio(current.hint) }
                                .testTag("sb_hint_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = "Hint",
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(
                                            SpanStyle(
                                                color = Color(0xFF7C3AED),
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        ) {
                                            append("Hint:  ")
                                        }
                                        withStyle(
                                            SpanStyle(
                                                color = GamePastelColors.InkDark,
                                                fontWeight = FontWeight.Medium
                                            )
                                        ) {
                                            append(current.hint)
                                        }
                                    },
                                    fontFamily = BodyFontFamily,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Listen to hint",
                                    tint = Color(0xFF7C3AED),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Assembled Sentence Section
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SentenceBuilderSectionTitle(title = "Your Assembled Sentence:")
                                if (selectedChips.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            selectedChips = emptyList()
                                            isCorrect = null
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("sb_clear_all_btn")
                                    ) {
                                        Text(
                                            text = "Clear All",
                                            fontFamily = BodyFontFamily,
                                            fontSize = 12.sp,
                                            color = Color(0xFFDC2626),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Dashed-Border Pastel Assembly Tray
                            val trayBorderColor = when {
                                isCorrect == true -> GamePastelColors.SuccessBorder
                                isCorrect == false -> GamePastelColors.ErrorBorder
                                selectedChips.isNotEmpty() -> Color(0xFF7C3AED)
                                else -> Color(0xFFA855F7).copy(alpha = 0.65f)
                            }
                            val trayCornerRadius = 18.dp

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 96.dp)
                                    .clip(RoundedCornerShape(trayCornerRadius))
                                    .background(Color.White.copy(alpha = 0.85f))
                                    .drawBehind {
                                        val strokeWidth = 1.6.dp.toPx()
                                        val cornerPx = trayCornerRadius.toPx()
                                        drawRoundRect(
                                            color = trayBorderColor,
                                            topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
                                            size = size.copy(
                                                width = size.width - strokeWidth,
                                                height = size.height - strokeWidth
                                            ),
                                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                                            style = Stroke(
                                                width = strokeWidth,
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
                                            )
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp)
                                    .testTag("sb_assembled_tray"),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (selectedChips.isEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null,
                                            tint = Color(0xFF7C3AED),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Tap the word chips below in grammatical order...",
                                            fontFamily = BodyFontFamily,
                                            fontSize = 13.5.sp,
                                            color = GamePastelColors.InkSoft,
                                            lineHeight = 19.sp
                                        )
                                    }
                                } else {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        selectedChips.forEachIndexed { index, chip ->
                                            Surface(
                                                shape = RoundedCornerShape(13.dp),
                                                color = Color.Transparent,
                                                border = BorderStroke(
                                                    1.3.dp,
                                                    Brush.horizontalGradient(
                                                        listOf(Color(0xFFE9D5FF), Color(0xFF67E8F9))
                                                    )
                                                ),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(13.dp))
                                                    .clickable {
                                                        selectedChips = selectedChips.filterIndexed { i, _ -> i != index }
                                                        isCorrect = null
                                                    }
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .background(
                                                            Brush.horizontalGradient(
                                                                listOf(Color(0xFF7C3AED), Color(0xFF2563EB))
                                                            )
                                                        )
                                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                                ) {
                                                    Text(
                                                        text = chip.text,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp
                                                    )
                                                    Spacer(Modifier.width(5.dp))
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Remove ${chip.text}",
                                                        tint = Color.White.copy(alpha = 0.85f),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Available Words Section
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SentenceBuilderSectionTitle(title = "Available Words:")

                            if (remainingChips.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFFF3E8FF),
                                    border = BorderStroke(1.dp, Color(0xFFA855F7).copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "✓ All words placed! Tap 'Verify Sentence Syntax' below.",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 12.5.sp,
                                        color = Color(0xFF6B21A8),
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    remainingChips.forEach { chip ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color.White,
                                            border = BorderStroke(
                                                1.5.dp,
                                                Color(0xFF9333EA).copy(alpha = 0.55f)
                                            ),
                                            shadowElevation = 4.dp,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 46.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    selectedChips = selectedChips + chip
                                                    isCorrect = null
                                                    onSpeakAudio(chip.text)
                                                }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = chip.text,
                                                    fontFamily = DisplayFontFamily,
                                                    color = GamePastelColors.InkDark,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.5.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Radiant Pink-to-Violet Primary CTA Button ("Verify Sentence Syntax")
                        GamePastelPrimaryButton(
                            onClick = {
                                val constructed = selectedChips.joinToString(" ") { it.text }
                                fun normalize(s: String) = s.replace(Regex("[.,!?;:]"), "").trim().lowercase()
                                if (normalize(constructed) == normalize(current.targetSentence)) {
                                    isCorrect = true
                                    onSentenceCompleted(current)
                                    if (!hasAwarded) {
                                        hasAwarded = true
                                        onRewardWin(activePack.xpReward, 20)
                                    }
                                    onSpeakAudio(current.targetSentence)
                                } else {
                                    isCorrect = false
                                }
                            },
                            height = 54.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .testTag("sb_verify_syntax_btn")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF6D28D9),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Verify Sentence Syntax",
                                fontFamily = DisplayFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.5.sp
                            )
                        }

                        // Incorrect Feedback Banner
                        if (isCorrect == false) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = GamePastelColors.ErrorBg,
                                border = BorderStroke(1.4.dp, GamePastelColors.ErrorBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "❌ Not quite right yet. Tap words to remove from tray and re-arrange into correct syntax.",
                                    fontFamily = BodyFontFamily,
                                    color = GamePastelColors.ErrorInk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // Assamese Translation & Round Progression
                        if (isCorrect == true) {
                            var translation by remember(current.id) {
                                mutableStateOf(
                                    AssameseTranslator.translate(current.targetSentence, current.assameseTranslation)
                                )
                            }
                            var isTranslatingWithAi by remember(current.id) {
                                mutableStateOf(onTranslateSentence != null)
                            }
                            LaunchedEffect(current.id, onTranslateSentence) {
                                if (onTranslateSentence != null) {
                                    isTranslatingWithAi = true
                                    try {
                                        val aiTrans = onTranslateSentence(current.targetSentence)
                                        if (aiTrans.assameseText.isNotBlank()) {
                                            translation = aiTrans
                                        }
                                    } catch (_: Throwable) {
                                    } finally {
                                        isTranslatingWithAi = false
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = GamePastelColors.SuccessBg,
                                border = BorderStroke(1.4.dp, GamePastelColors.SuccessBorder),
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
                                            text = "অসমীয়া অনুবাদ (Assamese Translation):",
                                            fontFamily = BodyFontFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GamePastelColors.SuccessInk
                                        )
                                        if (isTranslatingWithAi) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                color = Color(0xFF059669),
                                                strokeWidth = 2.dp
                                            )
                                        } else if (translation.isFromAi) {
                                            Text(
                                                text = "✨ AI Translation",
                                                fontFamily = BodyFontFamily,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF6D28D9)
                                            )
                                        }
                                    }
                                    Text(
                                        text = translation.assameseText,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GamePastelColors.InkDark
                                    )

                                    Text(
                                        text = "শব্দার্থ (Word Meanings):",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = GamePastelColors.InkMuted
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        translation.wordBreakdown.forEach { (en, asWord) ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color.White,
                                                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f))
                                            ) {
                                                Text(
                                                    text = "$en: $asWord",
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = GamePastelColors.InkDark,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            val isLastSentence = safeIndex >= sessionChallenges.lastIndex
                            if (isLastSentence && completedSentenceIds.size >= sessionChallenges.size) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color(0xFFFFFBEB),
                                    border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "🏆 ${activePack.title} Completed!",
                                            fontFamily = DisplayFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 16.sp,
                                            color = GamePastelColors.InkDark
                                        )
                                        Text(
                                            text = if (packChallenges.size > sessionChallenges.size) {
                                                "Finished all ${sessionChallenges.size} sentences! Tap Play Again for a fresh set."
                                            } else {
                                                "Finished all ${sessionChallenges.size} sentences! Tap Play Again for a reshuffled round."
                                            },
                                            fontFamily = BodyFontFamily,
                                            fontSize = 12.5.sp,
                                            color = GamePastelColors.InkMuted,
                                            textAlign = TextAlign.Center
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            GamePastelPrimaryButton(
                                                onClick = { onPlayAgain() },
                                                modifier = Modifier
                                                    .weight(1.1f)
                                                    .testTag("sb_play_again_btn")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Refresh,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "Play Again",
                                                    fontFamily = DisplayFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 13.5.sp,
                                                    color = Color.White
                                                )
                                            }

                                            GamePastelSecondaryButton(
                                                onClick = { onBackToChallenges() },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("sb_other_challenges_btn")
                                            ) {
                                                Text(
                                                    text = "Challenges",
                                                    fontFamily = DisplayFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.5.sp,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Transparent,
                                    border = BorderStroke(1.2.dp, Color(0xFF6EE7B7).copy(alpha = 0.75f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            selectedChips = emptyList()
                                            isCorrect = null
                                            hasAwarded = false
                                            onNextSentence()
                                        }
                                        .testTag("sb_next_sentence_btn")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xFF10B981), Color(0xFF059669))
                                                )
                                            ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "Next Sentence",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.5.sp,
                                            color = Color.White
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SentenceBuilderPlayHeader(
    packTitle: String,
    sentenceCount: Int,
    difficulty: String,
    xpReward: Int,
    onBackClick: () -> Unit
) {
    GamePastelHeader(
        title = packTitle,
        subtitle = "$sentenceCount ${if (sentenceCount == 1) "Sentence" else "Sentences"} • $difficulty",
        onBack = onBackClick,
        backTestTag = "sb_back_to_challenges_btn",
        trailing = {
            GamePastelXpPill(xpText = "+$xpReward XP")
        }
    )
}

@Composable
private fun SentenceBuilderSectionTitle(title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFF62D7), Color(0xFF7C3AED))
                    )
                )
        )
        Text(
            text = title,
            fontFamily = DisplayFontFamily,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = GamePastelColors.InkDark
        )
    }
}

@Composable
private fun SentenceBuilderEmptyPackCard(
    packTitle: String,
    onChooseAnother: () -> Unit
) {
    GamePastelCard(
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "No Sentences in This Challenge",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                color = GamePastelColors.InkDark
            )
            Text(
                text = "Ask your teacher to add sentences to '$packTitle', or select another challenge.",
                fontFamily = BodyFontFamily,
                fontSize = 12.5.sp,
                color = GamePastelColors.InkMuted,
                textAlign = TextAlign.Center
            )
            GamePastelPrimaryButton(onClick = onChooseAnother) {
                Text(
                    "Choose Another Challenge",
                    fontFamily = DisplayFontFamily,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

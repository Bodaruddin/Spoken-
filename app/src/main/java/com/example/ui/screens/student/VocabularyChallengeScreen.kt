@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.VocabularyActivityType
import com.example.data.model.VocabularyChallengeProgress
import com.example.data.model.VocabularyModeConfig
import com.example.data.model.WordMatchChallenge
import com.example.ui.MainViewModel
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldSuccess

private const val VOCAB_CHALLENGE_ROUND_SIZE = 10

private object VocabularyRoundHistory {
    private val seenIdsByMode = mutableMapOf<VocabularyActivityType, Set<String>>()
    private val lastRoundIdsByMode = mutableMapOf<VocabularyActivityType, List<String>>()

    fun nextRoundIds(
        mode: VocabularyActivityType,
        pool: List<WordMatchChallenge>,
        roundSize: Int = VOCAB_CHALLENGE_ROUND_SIZE
    ): List<String> {
        if (pool.isEmpty()) return emptyList()
        val targetCount = minOf(roundSize, pool.size)
        val seenIds = seenIdsByMode[mode].orEmpty()
        val lastRoundIds = lastRoundIdsByMode[mode].orEmpty()
        val lastRoundSet = lastRoundIds.toSet()
        val lastFirstId = lastRoundIds.firstOrNull()

        val unseen = pool.filterNot { it.id in seenIds }.shuffled()
        val selected = if (unseen.size >= targetCount) {
            val picked = unseen.take(targetCount)
            seenIdsByMode[mode] = seenIds + picked.map { it.id }
            picked
        } else {
            val needed = (targetCount - unseen.size).coerceAtLeast(0)
            val seenNotLast = pool.filter { it.id in seenIds && it.id !in lastRoundSet }.shuffled()
            val seenFromLast = pool.filter { it.id in seenIds && it.id in lastRoundSet }.shuffled()
            val fill = (seenNotLast + seenFromLast).take(needed)
            val combined = (unseen + fill).shuffled().toMutableList()
            if (combined.size > 1 && lastFirstId != null && combined.first().id == lastFirstId) {
                val swapIndex = combined.indexOfFirst { it.id != lastFirstId }
                if (swapIndex > 0) {
                    val first = combined[0]
                    combined[0] = combined[swapIndex]
                    combined[swapIndex] = first
                }
            }
            seenIdsByMode[mode] = combined.map { it.id }.toSet()
            combined.toList()
        }

        val ids = selected.map { it.id }
        lastRoundIdsByMode[mode] = ids
        return ids
    }
}

private data class ActivityPalette(
    val borderColor: Color,
    val badgeBg: Color,
    val buttonGradient: List<Color>,
    val cardGradient: List<Color>,
    val accentText: Color
)

private fun paletteForActivity(type: VocabularyActivityType): ActivityPalette = when (type) {
    VocabularyActivityType.PICTURE_MATCHING -> ActivityPalette(
        borderColor = Color(0xFF38BDF8),
        badgeBg = Color(0xFF0369A1),
        buttonGradient = listOf(Color(0xFF00D2FF), Color(0xFF0284C7)),
        cardGradient = listOf(Color(0xFF0E295E), Color(0xFF091B42)),
        accentText = Color(0xFF7DD3FC)
    )
    VocabularyActivityType.MEANING_MATCHING -> ActivityPalette(
        borderColor = Color(0xFFC084FC),
        badgeBg = Color(0xFF6D28D9),
        buttonGradient = listOf(Color(0xFFA855F7), Color(0xFF7C3AED)),
        cardGradient = listOf(Color(0xFF281259), Color(0xFF180A3A)),
        accentText = Color(0xFFE9D5FF)
    )
    VocabularyActivityType.SYNONYMS -> ActivityPalette(
        borderColor = Color(0xFF34D399),
        badgeBg = Color(0xFF047857),
        buttonGradient = listOf(Color(0xFF10B981), Color(0xFF059669)),
        cardGradient = listOf(Color(0xFF083D32), Color(0xFF06251F)),
        accentText = Color(0xFF6EE7B7)
    )
    VocabularyActivityType.OPPOSITE_WORDS -> ActivityPalette(
        borderColor = Color(0xFFFBBF24),
        badgeBg = Color(0xFFB45309),
        buttonGradient = listOf(Color(0xFFF59E0B), Color(0xFFEA580C)),
        cardGradient = listOf(Color(0xFF472109), Color(0xFF2B1304)),
        accentText = Color(0xFFFDE68A)
    )
    VocabularyActivityType.ANTONYMS -> ActivityPalette(
        borderColor = Color(0xFFFB7185),
        badgeBg = Color(0xFFBE123C),
        buttonGradient = listOf(Color(0xFFF43F5E), Color(0xFFE11D48)),
        cardGradient = listOf(Color(0xFF4C0D24), Color(0xFF2C0715)),
        accentText = Color(0xFFFDA4AF)
    )
    VocabularyActivityType.WORD_SCRAMBLE -> ActivityPalette(
        borderColor = Color(0xFFF472B6),
        badgeBg = Color(0xFFBE185D),
        buttonGradient = listOf(Color(0xFFEC4899), Color(0xFFDB2777)),
        cardGradient = listOf(Color(0xFF4C0D38), Color(0xFF2C0721)),
        accentText = Color(0xFFFBCFE8)
    )
}

@Composable
fun VocabularyChallengeGame(
    viewModel: MainViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val challenges by viewModel.wordMatchChallenges.collectAsState()
    val modeConfigs by viewModel.vocabularyModeConfigs.collectAsState()
    val progress by viewModel.vocabularyChallengeProgress.collectAsState()
    val studentProfile by viewModel.studentProfile.collectAsState()

    var activeMode by remember { mutableStateOf<VocabularyModeConfig?>(null) }

    BackHandler {
        if (activeMode != null) {
            activeMode = null
        } else {
            onClose()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("vocabulary_challenge_root")
    ) {
        VocabularyChallengeBackdrop(modifier = Modifier.fillMaxSize())
        val selected = activeMode
        if (selected == null) {
            VocabularyChallengeSelectionView(
                xpPoints = studentProfile.xpPoints,
                modeConfigs = modeConfigs,
                allChallenges = challenges,
                progress = progress,
                onBack = onClose,
                onSelectMode = { config -> activeMode = config }
            )
        } else {
            val modeItems = remember(challenges, selected.activityType) {
                val filtered = challenges.filter {
                    VocabularyActivityType.fromName(it.activityType) == selected.activityType
                }
                if (filtered.isNotEmpty()) filtered else challenges
            }
            VocabularyActivityPlayView(
                config = selected,
                items = modeItems,
                allChallenges = challenges,
                onSpeak = { viewModel.speakAudio(it) },
                onBackToModes = { activeMode = null },
                onRoundFinished = { correct, total, xpAwarded ->
                    viewModel.recordVocabularyChallengeResult(
                        activityType = selected.activityType,
                        correctCount = correct,
                        totalCount = total,
                        xpAwarded = xpAwarded
                    )
                }
            )
        }
    }
}

@Composable
private fun VocabularyChallengeSelectionView(
    xpPoints: Int,
    modeConfigs: List<VocabularyModeConfig>,
    allChallenges: List<WordMatchChallenge>,
    progress: VocabularyChallengeProgress,
    onBack: () -> Unit,
    onSelectMode: (VocabularyModeConfig) -> Unit
) {
    val enabledConfigs = remember(modeConfigs) { modeConfigs.filter { it.isEnabled } }

    val deepIndigo = Color(0xFF1F1147)
    val subIndigo = Color(0xFF3E2D73)

    Box(modifier = Modifier.fillMaxSize()) {
        // Bottom curving purple wave accent with stacked books, graduation cap, and sparkles
        VocabularyFooterAccent(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header Bar matching screenshot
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
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onBack() }
                            .testTag("vocab_challenge_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .shadow(6.dp, CircleShape, ambientColor = Color(0xFF380C9E))
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFFA25BFF), Color(0xFF671EDB))
                                    )
                                )
                                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Arcade",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = Color(0xFFFFD84D),
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = "Vocabulary Challenge",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${modeConfigs.size} Interactive Word Mastery Modes",
                            fontFamily = BodyFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = Color(0xFFF3EBFF),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Glossy dark-violet XP capsule with golden star
                Box(
                    modifier = Modifier
                        .shadow(6.dp, CircleShape, ambientColor = Color(0xFF380C9E))
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF5D21B6), Color(0xFF311170))
                            )
                        )
                        .border(1.4.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFD84D),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "$xpPoints XP",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = Color(0xFFFFE57F)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("vocab_challenge_modes_list"),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                // Frosted White-Lavender Hero Banner
                item {
                    val heroShape = RoundedCornerShape(26.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 10.dp,
                                shape = heroShape,
                                ambientColor = Color(0xFF471299).copy(alpha = 0.28f),
                                spotColor = Color(0xFF471299).copy(alpha = 0.28f)
                            )
                            .clip(heroShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFFFFFFFF),
                                        Color(0xFFF6ECFF),
                                        Color(0xFFE9D3FF)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(720f, 260f)
                                )
                            )
                            .border(1.8.dp, Color.White, heroShape)
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val w = size.width
                            val h = size.height
                            val wave = Path().apply {
                                moveTo(w * 0.36f, 0f)
                                cubicTo(w * 0.56f, h * 0.14f, w * 0.72f, h * 0.44f, w, h * 0.28f)
                                lineTo(w, 0f)
                                close()
                            }
                            drawPath(
                                wave,
                                brush = Brush.linearGradient(
                                    listOf(
                                        Color(0xFFD6B4FF).copy(alpha = 0.45f),
                                        Color(0xFFEEDDFF).copy(alpha = 0.22f)
                                    )
                                )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VocabOpenBook3D(
                                withSparkles = true,
                                ribbonColor = Color(0xFFFFB703),
                                modifier = Modifier.size(width = 72.dp, height = 64.dp)
                            )

                            Box(
                                modifier = Modifier
                                    .width(1.5.dp)
                                    .height(54.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color(0xFF7E3AF2).copy(alpha = 0.20f),
                                                Color(0xFF5B21B6).copy(alpha = 0.75f),
                                                Color(0xFF7E3AF2).copy(alpha = 0.20f)
                                            )
                                        )
                                    )
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Choose Your Vocabulary Activity",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = deepIndigo
                                )
                                Text(
                                    text = "Build mastery through Picture Matching, Meanings, Synonyms, Opposite Words, Antonyms & Word Scramble.",
                                    fontFamily = BodyFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.8.sp,
                                    lineHeight = 16.sp,
                                    color = subIndigo
                                )
                            }
                        }
                    }
                }

                if (enabledConfigs.isEmpty()) {
                    item {
                        val emptyShape = RoundedCornerShape(24.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(8.dp, emptyShape, ambientColor = Color(0xFF471299).copy(alpha = 0.24f))
                                .clip(emptyShape)
                                .background(
                                    Brush.verticalGradient(listOf(Color.White, Color(0xFFF3E7FF)))
                                )
                                .border(1.6.dp, Color.White, emptyShape)
                                .padding(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("🧩", fontSize = 36.sp)
                                Text(
                                    text = "No activities are enabled right now",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = deepIndigo
                                )
                                Text(
                                    text = "Ask your teacher to enable Vocabulary Challenge activities in the Teacher Panel.",
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.sp,
                                    color = subIndigo,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(enabledConfigs, key = { _, cfg -> cfg.activityType.name }) { _, cfg ->
                        val modeCount = remember(allChallenges, cfg.activityType) {
                            allChallenges.count {
                                VocabularyActivityType.fromName(it.activityType) == cfg.activityType
                            }
                        }
                        val isCompleted = cfg.activityType.name in progress.completedModes
                        val cardShape = RoundedCornerShape(26.dp)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(
                                    elevation = 10.dp,
                                    shape = cardShape,
                                    ambientColor = Color(0xFF471299).copy(alpha = 0.26f),
                                    spotColor = Color(0xFF471299).copy(alpha = 0.26f)
                                )
                                .clip(cardShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFFFFFFFF),
                                            Color(0xFFF6ECFF),
                                            Color(0xFFE9D3FF)
                                        ),
                                        start = Offset.Zero,
                                        end = Offset(720f, 300f)
                                    )
                                )
                                .border(1.8.dp, Color.White, cardShape)
                                .clickable(enabled = modeCount > 0 || allChallenges.isNotEmpty()) {
                                    onSelectMode(cfg)
                                }
                                .testTag("vocab_mode_card_${cfg.activityType.name.lowercase()}")
                        ) {
                            // Subtle lavender sheen wave
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val w = size.width
                                val h = size.height
                                val wave = Path().apply {
                                    moveTo(w * 0.44f, 0f)
                                    cubicTo(w * 0.62f, h * 0.16f, w * 0.76f, h * 0.48f, w, h * 0.30f)
                                    lineTo(w, 0f)
                                    close()
                                }
                                drawPath(
                                    wave,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            Color(0xFFD6B4FF).copy(alpha = 0.42f),
                                            Color(0xFFEEDDFF).copy(alpha = 0.18f)
                                        )
                                    )
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Glossy 3D mode icon
                                Box(
                                    modifier = Modifier.size(66.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    VocabularyMode3DIcon(
                                        type = cfg.activityType,
                                        modifier = Modifier.size(64.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .width(1.5.dp)
                                        .height(68.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color(0xFF7E3AF2).copy(alpha = 0.16f),
                                                    Color(0xFF5B21B6).copy(alpha = 0.72f),
                                                    Color(0xFF7E3AF2).copy(alpha = 0.16f)
                                                )
                                            )
                                        )
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = cfg.title,
                                            fontFamily = DisplayFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 17.sp,
                                            color = deepIndigo,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isCompleted) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF10B981))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "✓ Done",
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = cfg.subtitle,
                                        fontFamily = BodyFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = subIndigo,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        modifier = Modifier.padding(top = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val displayRoundSize = minOf(VOCAB_CHALLENGE_ROUND_SIZE, modeCount)
                                        // Royal-purple Words pill
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(Color(0xFF8B4CF6), Color(0xFF6328DB))
                                                    )
                                                )
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "$displayRoundSize Words",
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        // Royal-purple XP pill
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(Color(0xFF7B3AE8), Color(0xFF531BBF))
                                                    )
                                                )
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "⚡ +${cfg.xpReward} XP",
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFFFE57F),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                // Glossy pink-magenta -> violet -> blue Play pill button
                                Surface(
                                    onClick = { onSelectMode(cfg) },
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.92f)),
                                    shadowElevation = 8.dp,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("vocab_play_btn_${cfg.activityType.name.lowercase()}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        Color(0xFFFF62D7),
                                                        Color(0xFFB337F2),
                                                        Color(0xFF5B3AF5)
                                                    )
                                                )
                                            )
                                            .padding(horizontal = 13.dp, vertical = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = "Play ${cfg.title}",
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Text(
                                                text = "Play",
                                                fontFamily = DisplayFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.5.sp,
                                                color = Color.White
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
    }
}

@Composable
private fun VocabularyActivityPlayView(
    config: VocabularyModeConfig,
    items: List<WordMatchChallenge>,
    allChallenges: List<WordMatchChallenge>,
    onSpeak: (String) -> Unit,
    onBackToModes: () -> Unit,
    onRoundFinished: (correct: Int, total: Int, xpAwarded: Int) -> Unit
) {
    val palette = paletteForActivity(config.activityType)
    val scrollState = rememberScrollState()
    var roundSeed by remember(config.activityType) { mutableIntStateOf(0) }

    val itemsById = remember(items) { items.associateBy { it.id } }
    var sessionIds by remember(config.activityType, roundSeed) {
        mutableStateOf(
            VocabularyRoundHistory.nextRoundIds(
                mode = config.activityType,
                pool = items,
                roundSize = VOCAB_CHALLENGE_ROUND_SIZE
            )
        )
    }

    LaunchedEffect(config.activityType, roundSeed, items) {
        if (items.isEmpty()) return@LaunchedEffect
        val validIds = sessionIds.filter { it in itemsById }
        val targetCount = minOf(VOCAB_CHALLENGE_ROUND_SIZE, items.size)
        if (validIds.isEmpty()) {
            sessionIds = VocabularyRoundHistory.nextRoundIds(
                mode = config.activityType,
                pool = items,
                roundSize = VOCAB_CHALLENGE_ROUND_SIZE
            )
        } else if (validIds.size < targetCount) {
            val existingSet = validIds.toSet()
            val extras = items
                .filterNot { it.id in existingSet }
                .shuffled()
                .take(targetCount - validIds.size)
                .map { it.id }
            if (extras.isNotEmpty()) {
                sessionIds = validIds + extras
            }
        }
    }

    val roundItems = remember(sessionIds, itemsById, items) {
        val resolved = sessionIds.mapNotNull { itemsById[it] }
        if (resolved.isNotEmpty()) resolved else items.take(VOCAB_CHALLENGE_ROUND_SIZE)
    }

    var currentIndex by remember(config.activityType, roundSeed) { mutableIntStateOf(0) }
    var correctCount by remember(config.activityType, roundSeed) { mutableIntStateOf(0) }
    var streak by remember(config.activityType, roundSeed) { mutableIntStateOf(0) }
    var isRoundComplete by remember(config.activityType, roundSeed) { mutableStateOf(false) }
    var rewardSent by remember(config.activityType, roundSeed) { mutableStateOf(false) }

    LaunchedEffect(roundSeed, currentIndex, isRoundComplete) {
        scrollState.animateScrollTo(0)
    }

    LaunchedEffect(isRoundComplete) {
        if (isRoundComplete && !rewardSent && roundItems.isNotEmpty()) {
            rewardSent = true
            val accuracyRatio = correctCount.toFloat() / roundItems.size.toFloat()
            val earnedXp = (config.xpReward * maxOf(0.4f, accuracyRatio)).toInt().coerceAtLeast(15)
            onRoundFinished(correctCount, roundItems.size, earnedXp)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active Round Header
        GamePastelHeader(
            title = config.title,
            subtitle = "Earn up to +${config.xpReward} XP",
            leadingEmoji = config.activityType.emoji,
            onBack = onBackToModes,
            backTestTag = "vocab_play_back_btn",
            trailing = if (streak > 0) {
                {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFFFF3E0),
                        border = BorderStroke(1.3.dp, Color(0xFFF59E0B))
                    ) {
                        Text(
                            text = "🔥 $streak",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            color = Color(0xFFB45309),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            } else null
        )

        if (roundItems.isEmpty()) {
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
                    Text(config.activityType.emoji, fontSize = 42.sp)
                    Text(
                        "No questions available yet",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = GamePastelColors.InkDark
                    )
                    Text(
                        "Ask your teacher to add items for ${config.title}.",
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        color = GamePastelColors.InkMuted,
                        textAlign = TextAlign.Center
                    )
                    GamePastelPrimaryButton(onClick = onBackToModes) {
                        Text(
                            "Back to Activities",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
            return@Column
        }

        if (isRoundComplete) {
            val total = roundItems.size
            val accuracy = ((correctCount * 100f) / total).toInt()
            val earnedXp = (config.xpReward * maxOf(0.4f, correctCount.toFloat() / total)).toInt().coerceAtLeast(15)
            val earnedCoins = (correctCount * 4).coerceAtLeast(5)

            GamePastelCard(
                cornerRadius = 26.dp,
                contentPadding = PaddingValues(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vocab_round_summary_card")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("🏆", fontSize = 54.sp)
                    Text(
                        text = "${config.title} Complete!",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = GamePastelColors.InkDark,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "$correctCount of $total Correct • $accuracy% Accuracy",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFF6D28D9)
                    )
                    Text(
                        text = if (items.size > total) {
                            "Finished all $total words! Tap Play Again for a brand-new set."
                        } else {
                            "Finished all $total words! Tap Play Again for a reshuffled round."
                        },
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        color = GamePastelColors.InkMuted,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RewardChip(label = "+$earnedXp XP", bg = Color(0xFF6328DB), border = Color.White)
                        RewardChip(label = "+$earnedCoins Coins", bg = Color(0xFFD97706), border = Color(0xFFFFE57F))
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GamePastelSecondaryButton(
                            onClick = onBackToModes,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vocab_all_modes_btn")
                        ) {
                            Text(
                                "All Modes",
                                fontFamily = DisplayFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        GamePastelPrimaryButton(
                            onClick = { roundSeed += 1 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vocab_play_again_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Play Again",
                                fontFamily = DisplayFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        } else {
            val safeIndex = currentIndex.coerceIn(0, roundItems.lastIndex)
            val currentItem = roundItems[safeIndex]

            // Progress Indicator Row
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Question ${safeIndex + 1} of ${roundItems.size}",
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Score: $correctCount/${roundItems.size}",
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = GamePastelColors.GoldXp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.32f))
                        .border(1.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(50))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(((safeIndex + 1).toFloat() / roundItems.size.toFloat()).coerceIn(0.05f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(GamePastelColors.TrackFillColors))
                    )
                }
            }

            if (config.activityType == VocabularyActivityType.WORD_SCRAMBLE) {
                WordScrambleQuestionCard(
                    item = currentItem,
                    roundSeed = roundSeed,
                    palette = palette,
                    isLast = safeIndex == roundItems.lastIndex,
                    onSpeak = onSpeak,
                    onCompleted = { solvedOnFirstOrRetry ->
                        if (solvedOnFirstOrRetry) {
                            correctCount += 1
                            streak += 1
                        } else {
                            streak = 0
                        }
                        if (safeIndex < roundItems.lastIndex) {
                            currentIndex = safeIndex + 1
                        } else {
                            isRoundComplete = true
                        }
                    }
                )
            } else {
                McqVocabularyQuestionCard(
                    activityType = config.activityType,
                    item = currentItem,
                    roundSeed = roundSeed,
                    allChallenges = allChallenges,
                    palette = palette,
                    isLast = safeIndex == roundItems.lastIndex,
                    onSpeak = onSpeak,
                    onAdvance = { wasCorrect ->
                        if (wasCorrect) {
                            correctCount += 1
                            streak += 1
                        } else {
                            streak = 0
                        }
                        if (safeIndex < roundItems.lastIndex) {
                            currentIndex = safeIndex + 1
                        } else {
                            isRoundComplete = true
                        }
                    }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun RewardChip(label: String, bg: Color, border: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.2.dp, border)
    ) {
        Text(
            text = label,
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.5.sp,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun McqVocabularyQuestionCard(
    activityType: VocabularyActivityType,
    item: WordMatchChallenge,
    roundSeed: Int,
    allChallenges: List<WordMatchChallenge>,
    palette: ActivityPalette,
    isLast: Boolean,
    onSpeak: (String) -> Unit,
    onAdvance: (wasCorrect: Boolean) -> Unit
) {
    val (correctAnswer, options) = remember(item.id, activityType, roundSeed, allChallenges) {
        buildMcqForActivity(item, activityType, allChallenges)
    }

    var selectedOption by remember(item.id, activityType, roundSeed) { mutableStateOf<String?>(null) }
    var showClue by remember(item.id, activityType, roundSeed) { mutableStateOf(false) }
    val isAnswered = selectedOption != null
    val isCorrect = selectedOption == correctAnswer

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Frosted Question Hero Card
        GamePastelCard(
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vocab_question_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GamePastelBadge(text = item.category.ifBlank { "General" })

                    if (activityType != VocabularyActivityType.PICTURE_MATCHING || isAnswered) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onSpeak(item.word) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(GamePastelColors.PillPurpleBrush)
                                    .border(1.4.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Pronounce word",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                when (activityType) {
                    VocabularyActivityType.PICTURE_MATCHING -> {
                        Box(
                            modifier = Modifier
                                .size(106.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(listOf(Color.White, Color(0xFFEDE0FF)))
                                )
                                .border(2.5.dp, Color(0xFF9333EA).copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(item.pictureEmoji.ifBlank { "🖼️" }, fontSize = 56.sp)
                        }
                        Text(
                            text = "Which English word matches this picture?",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = GamePastelColors.InkDark,
                            textAlign = TextAlign.Center
                        )
                    }
                    VocabularyActivityType.MEANING_MATCHING -> {
                        Text(
                            text = "CHOOSE THE EXACT MEANING",
                            fontFamily = BodyFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF6D28D9),
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = item.word,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 27.sp,
                            color = GamePastelColors.InkDark,
                            textAlign = TextAlign.Center
                        )
                    }
                    VocabularyActivityType.SYNONYMS -> {
                        Text(
                            text = "FIND THE SYNONYM (SIMILAR MEANING)",
                            fontFamily = BodyFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF6D28D9),
                            letterSpacing = 0.8.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = item.word,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 27.sp,
                            color = GamePastelColors.InkDark,
                            textAlign = TextAlign.Center
                        )
                    }
                    VocabularyActivityType.OPPOSITE_WORDS -> {
                        Text(
                            text = "FIND THE OPPOSITE WORD (ANTONYM)",
                            fontFamily = BodyFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF6D28D9),
                            letterSpacing = 0.8.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = item.word,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 27.sp,
                            color = GamePastelColors.InkDark,
                            textAlign = TextAlign.Center
                        )
                    }
                    VocabularyActivityType.ANTONYMS -> {
                        Text(
                            text = "FIND THE ANTONYM (CONTRASTING WORD)",
                            fontFamily = BodyFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF6D28D9),
                            letterSpacing = 0.8.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = item.word,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 27.sp,
                            color = GamePastelColors.InkDark,
                            textAlign = TextAlign.Center
                        )
                    }
                    VocabularyActivityType.WORD_SCRAMBLE -> {}
                }

                if (activityType != VocabularyActivityType.MEANING_MATCHING && item.definition.isNotBlank()) {
                    TextButton(onClick = { showClue = !showClue }) {
                        Text(
                            text = if (showClue) "Hide Clue" else "💡 Show Clue",
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF7C3AED)
                        )
                    }
                    AnimatedVisibility(visible = showClue) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFF3E8FF),
                            border = BorderStroke(1.dp, Color(0xFFC084FC))
                        ) {
                            Text(
                                text = item.definition,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                color = GamePastelColors.InkMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4 Frosted Answer Option Pills
        val optionLabels = listOf("A", "B", "C", "D")
        options.forEachIndexed { idx, opt ->
            val isThisSelected = selectedOption == opt
            val isThisCorrect = opt == correctAnswer
            val bgColor = when {
                !isAnswered -> Color(0xFFFBF7FF)
                isThisCorrect -> GamePastelColors.SuccessBg
                isThisSelected && !isThisCorrect -> GamePastelColors.ErrorBg
                else -> Color(0xFFF5ECFF).copy(alpha = 0.72f)
            }
            val borderColor = when {
                !isAnswered -> Color.White
                isThisCorrect -> GamePastelColors.SuccessBorder
                isThisSelected && !isThisCorrect -> GamePastelColors.ErrorBorder
                else -> Color.White.copy(alpha = 0.6f)
            }
            val textColor = when {
                isAnswered && isThisCorrect -> GamePastelColors.SuccessInk
                isAnswered && isThisSelected && !isThisCorrect -> GamePastelColors.ErrorInk
                else -> GamePastelColors.InkDark
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = bgColor,
                border = BorderStroke(1.6.dp, borderColor),
                shadowElevation = if (!isAnswered) 6.dp else 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .clickable(enabled = !isAnswered) {
                        selectedOption = opt
                        onSpeak(item.word)
                    }
                    .testTag("vocab_option_$idx")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isAnswered && isThisCorrect -> Brush.verticalGradient(listOf(Color(0xFF34D399), Color(0xFF059669)))
                                    isAnswered && isThisSelected && !isThisCorrect -> Brush.verticalGradient(listOf(Color(0xFFF87171), Color(0xFFDC2626)))
                                    else -> GamePastelColors.PillPurpleBrush
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = optionLabels.getOrElse(idx) { "?" },
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                    Text(
                        text = opt,
                        fontFamily = BodyFontFamily,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor,
                        modifier = Modifier.weight(1f)
                    )
                    if (isAnswered && isThisCorrect) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Correct", tint = GamePastelColors.SuccessBorder)
                    } else if (isAnswered && isThisSelected) {
                        Icon(Icons.Rounded.Cancel, contentDescription = "Incorrect", tint = GamePastelColors.ErrorBorder)
                    }
                }
            }
        }

        // Answer Feedback + Next Button
        AnimatedVisibility(visible = isAnswered) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (isCorrect) GamePastelColors.SuccessBg else GamePastelColors.ErrorBg,
                border = BorderStroke(1.6.dp, if (isCorrect) GamePastelColors.SuccessBorder else GamePastelColors.ErrorBorder),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isCorrect) "✓ Spot on!" else "Answer: $correctAnswer",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = if (isCorrect) GamePastelColors.SuccessInk else GamePastelColors.ErrorInk
                    )
                    if (item.definition.isNotBlank()) {
                        Text(
                            text = "${item.word}: ${item.definition}",
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp,
                            color = GamePastelColors.InkDark
                        )
                    }
                    GamePastelPrimaryButton(
                        onClick = { onAdvance(isCorrect) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vocab_next_question_btn")
                    ) {
                        Text(
                            text = if (isLast) "Finish Challenge 🏆" else "Next Word →",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WordScrambleQuestionCard(
    item: WordMatchChallenge,
    roundSeed: Int,
    palette: ActivityPalette,
    isLast: Boolean,
    onSpeak: (String) -> Unit,
    onCompleted: (solvedWithoutReveal: Boolean) -> Unit
) {
    val cleanTarget = remember(item.id) {
        item.word.trim().uppercase().filter { it.isLetter() }.ifBlank { "WORD" }
    }

    var scrambleSeed by remember(item.id, roundSeed) { mutableIntStateOf(0) }
    val letterTiles = remember(cleanTarget, roundSeed, scrambleSeed) {
        val indexed = cleanTarget.mapIndexed { idx, ch -> idx to ch }
        var shuffled = indexed.shuffled()
        if (cleanTarget.toSet().size > 1 && shuffled.map { it.second }.joinToString("") == cleanTarget) {
            shuffled = indexed.reversed()
        }
        shuffled
    }

    var placedIndices by remember(item.id, roundSeed) { mutableStateOf<List<Int>>(emptyList()) }
    var checkedCorrect by remember(item.id, roundSeed) { mutableStateOf<Boolean?>(null) }
    var revealedFullAnswer by remember(item.id, roundSeed) { mutableStateOf(false) }

    val builtWord = placedIndices.map { tileIdx -> letterTiles[tileIdx].second }.joinToString("")
    val hintText = item.scrambleHint.ifBlank { item.definition }.ifBlank { "Unscramble the English word" }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Frosted Scramble Clue Card
        GamePastelCard(
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GamePastelBadge(text = "🔀 ${cleanTarget.length} Letters • ${item.category}")

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSpeak(cleanTarget) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(GamePastelColors.PillPurpleBrush)
                                .border(1.4.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Hear pronunciation hint",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Text(item.pictureEmoji.ifBlank { "🔀" }, fontSize = 40.sp)
                Text(
                    text = hintText,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = GamePastelColors.InkDark,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Frosted Answer Slots Card
        GamePastelCard(
            cornerRadius = 22.dp,
            borderColor = when (checkedCorrect) {
                true -> GamePastelColors.SuccessBorder
                false -> GamePastelColors.ErrorBorder
                null -> Color.White
            },
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Tap letters below to build the word (tap a slot to undo)",
                    fontFamily = BodyFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = GamePastelColors.InkSoft,
                    textAlign = TextAlign.Center
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    for (slot in 0 until cleanTarget.length) {
                        val tileIdx = placedIndices.getOrNull(slot)
                        val ch = tileIdx?.let { letterTiles[it].second.toString() } ?: ""
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (ch.isNotEmpty()) Color(0xFF6D28D9) else Color(0xFFF3E8FF),
                            border = BorderStroke(
                                1.5.dp,
                                if (ch.isNotEmpty()) Color.White else Color(0xFFC084FC)
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(enabled = tileIdx != null && checkedCorrect != true) {
                                    placedIndices = placedIndices.filterIndexed { i, _ -> i != slot }
                                    checkedCorrect = null
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = ch,
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = if (ch.isNotEmpty()) Color.White else GamePastelColors.InkSoft
                                )
                            }
                        }
                    }
                }
            }
        }

        // Scrambled Tile Bank
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            letterTiles.forEachIndexed { idx, (_, ch) ->
                val isUsed = idx in placedIndices
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isUsed) Color.White.copy(alpha = 0.25f) else Color.White,
                    border = BorderStroke(
                        1.5.dp,
                        if (isUsed) Color.White.copy(alpha = 0.35f) else Color(0xFF9333EA).copy(alpha = 0.55f)
                    ),
                    shadowElevation = if (isUsed) 0.dp else 5.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(enabled = !isUsed && checkedCorrect != true) {
                            placedIndices = placedIndices + idx
                            checkedCorrect = null
                        }
                        .testTag("scramble_tile_$idx")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isUsed) "" else ch.toString(),
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = GamePastelColors.InkDark
                        )
                    }
                }
            }
        }

        // Controls Row: Clear, Shuffle, Hint
        if (checkedCorrect != true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GamePastelSecondaryButton(
                    onClick = {
                        placedIndices = emptyList()
                        checkedCorrect = null
                    },
                    height = 48.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("↺ Clear", fontFamily = BodyFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                }
                GamePastelSecondaryButton(
                    onClick = {
                        placedIndices = emptyList()
                        checkedCorrect = null
                        scrambleSeed += 1
                    },
                    height = 48.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("🔀 Mix", fontFamily = BodyFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                }
                GamePastelSecondaryButton(
                    onClick = {
                        val nextPos = placedIndices.size.coerceAtMost(cleanTarget.length - 1)
                        val neededChar = cleanTarget[nextPos]
                        val matchIdx = letterTiles.indexOfFirst { (origIdx, ch) ->
                            ch == neededChar && letterTiles.indexOfFirst { it.first == origIdx } !in placedIndices
                        }
                        if (matchIdx >= 0 && placedIndices.size < cleanTarget.length) {
                            placedIndices = placedIndices + matchIdx
                            checkedCorrect = null
                        }
                    },
                    height = 48.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("💡 Hint", fontFamily = BodyFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = GamePastelColors.GoldXp)
                }
            }

            GamePastelPrimaryButton(
                onClick = {
                    val ok = builtWord.equals(cleanTarget, ignoreCase = true)
                    checkedCorrect = ok
                    if (ok) {
                        onSpeak(cleanTarget)
                    }
                },
                enabled = placedIndices.size == cleanTarget.length,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scramble_check_btn")
            ) {
                Text(
                    "✓ Check Word",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }

        if (checkedCorrect == false) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = GamePastelColors.ErrorBg,
                border = BorderStroke(1.4.dp, GamePastelColors.ErrorBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Not quite! Try rearranging tiles.",
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = GamePastelColors.ErrorInk,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            revealedFullAnswer = true
                            checkedCorrect = true
                            onSpeak(cleanTarget)
                        }
                    ) {
                        Text("Show Answer", color = Color(0xFF6D28D9), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        AnimatedVisibility(visible = checkedCorrect == true) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = GamePastelColors.SuccessBg,
                border = BorderStroke(1.6.dp, GamePastelColors.SuccessBorder),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (revealedFullAnswer) "Answer: $cleanTarget" else "✓ Unscrambled: $cleanTarget!",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.5.sp,
                        color = GamePastelColors.SuccessInk
                    )
                    if (item.definition.isNotBlank()) {
                        Text(item.definition, fontFamily = BodyFontFamily, fontSize = 12.5.sp, color = GamePastelColors.InkDark)
                    }
                    GamePastelPrimaryButton(
                        onClick = { onCompleted(!revealedFullAnswer) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scramble_next_btn")
                    ) {
                        Text(
                            text = if (isLast) "Finish Challenge 🏆" else "Next Word →",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

private fun buildMcqForActivity(
    item: WordMatchChallenge,
    activityType: VocabularyActivityType,
    allChallenges: List<WordMatchChallenge>
): Pair<String, List<String>> {
    val correct: String
    val poolFallback: List<String>

    when (activityType) {
        VocabularyActivityType.PICTURE_MATCHING -> {
            correct = item.word.ifBlank { "Word" }
            poolFallback = allChallenges.map { it.word } + listOf("Telescope", "Compass", "Volcano", "Microscope", "Trophy", "Lighthouse")
        }
        VocabularyActivityType.MEANING_MATCHING -> {
            correct = item.definition.ifBlank { "Expressive English term" }
            poolFallback = allChallenges.map { it.definition } + listOf(
                "Speaking fluently and clearly",
                "Recovering quickly from hardship",
                "Careful attention to every detail",
                "Practical rather than purely theoretical"
            )
        }
        VocabularyActivityType.SYNONYMS -> {
            correct = item.synonym.ifBlank { item.definition }.ifBlank { "Similar" }
            poolFallback = allChallenges.mapNotNull { it.synonym.takeIf { s -> s.isNotBlank() } } +
                allChallenges.map { it.word } +
                listOf("Lively", "Hardworking", "Concise", "Brave", "Authentic", "Immense")
        }
        VocabularyActivityType.OPPOSITE_WORDS -> {
            correct = item.antonym.ifBlank { "Opposite" }
            poolFallback = allChallenges.mapNotNull { it.antonym.takeIf { a -> a.isNotBlank() } } +
                allChallenges.map { it.word } +
                listOf("Modern", "Scarce", "Pessimistic", "Opaque", "Shrink", "Temporary")
        }
        VocabularyActivityType.ANTONYMS -> {
            correct = item.antonym.ifBlank { "Antonym" }
            poolFallback = allChallenges.mapNotNull { it.antonym.takeIf { a -> a.isNotBlank() } } +
                allChallenges.map { it.word } +
                listOf("Defeat", "Stingy", "Cowardice", "Conflict", "Descend", "Rigid")
        }
        VocabularyActivityType.WORD_SCRAMBLE -> {
            correct = item.word
            poolFallback = emptyList()
        }
    }

    val chosenDistractors = LinkedHashSet<String>()
    item.distractors.forEach { d ->
        val clean = d.trim()
        if (clean.isNotEmpty() && !clean.equals(correct, ignoreCase = true)) {
            chosenDistractors.add(clean)
        }
    }
    poolFallback.shuffled().forEach { candidate ->
        if (chosenDistractors.size < 3) {
            val clean = candidate.trim()
            if (clean.isNotEmpty() && !clean.equals(correct, ignoreCase = true) && !clean.equals(item.word, ignoreCase = true)) {
                chosenDistractors.add(clean)
            }
        }
    }

    val options = (listOf(correct) + chosenDistractors.take(3)).shuffled()
    return correct to options
}

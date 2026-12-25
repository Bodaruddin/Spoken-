package com.example.ui.screens.student

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.MainViewModel
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldSuccess
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private data class PictureVocabUiItem(
    val id: String,
    val emoji: String,
    val correctWord: String,
    val phonetic: String,
    val clue: String,
    val options: List<String>,
    val xpReward: Int = 40,
    val coinReward: Int = 15
)

private const val PICTURE_VOCAB_ROUND_SIZE = 10

private object PictureVocabRoundHistory {
    var seenIds: Set<String> = emptySet()
    var lastRoundIds: Set<String> = emptySet()
    var lastFirstId: String? = null
}

private fun pickNextPictureVocabRound(
    pool: List<PictureVocabUiItem>,
    seenIds: Set<String>,
    lastRoundIds: Set<String>,
    lastFirstId: String?,
    roundSize: Int = PICTURE_VOCAB_ROUND_SIZE
): Pair<List<PictureVocabUiItem>, Set<String>> {
    if (pool.isEmpty()) return emptyList<PictureVocabUiItem>() to emptySet()
    val targetCount = minOf(roundSize, pool.size)
    val unseen = pool.filterNot { it.id in seenIds }.shuffled()

    return if (unseen.size >= targetCount) {
        val round = unseen.take(targetCount)
        round to (seenIds + round.map { it.id })
    } else {
        val neededFromSeen = (targetCount - unseen.size).coerceAtLeast(0)
        // Prefer seen items that were NOT in the immediately preceding round so Play Again maximizes fresh pictures
        val seenNotInLastRound = pool.filter { it.id in seenIds && it.id !in lastRoundIds }.shuffled()
        val seenInLastRound = pool.filter { it.id in seenIds && it.id in lastRoundIds }.shuffled()
        val recycled = (seenNotInLastRound + seenInLastRound).take(neededFromSeen)
        val combined = (unseen + recycled).toMutableList()
        if (combined.size > 1 && lastFirstId != null && combined.first().id == lastFirstId) {
            val swapIndex = combined.indexOfFirst { it.id != lastFirstId }
            if (swapIndex > 0) {
                val first = combined[0]
                combined[0] = combined[swapIndex]
                combined[swapIndex] = first
            }
        }
        combined.toList() to combined.map { it.id }.toSet()
    }
}

@DrawableRes
private fun resolvePictureVocabDrawable(word: String): Int? {
    val key = word.trim().lowercase()
    return when {
        key.contains("stethoscope") -> R.drawable.img_vocab_stethoscope
        key.contains("airplane") || key.contains("aeroplane") || key == "plane" -> R.drawable.img_vocab_airplane
        key.contains("library") -> R.drawable.img_vocab_library
        key.contains("cooking") || key == "cook" -> R.drawable.img_vocab_cooking
        key.contains("guitar") -> R.drawable.img_vocab_guitar
        else -> null
    }
}

private fun buildHighlightedClue(clue: String): AnnotatedString {
    val cleanClue = clue.trim().let { if (it.endsWith(".") || it.endsWith("!") || it.endsWith("?")) it else "$it." }

    // Highlight key descriptive phrases in warm gold to match the visual hierarchy
    val curatedPhrases = listOf(
        "medical doctors",
        "listen to heart and lungs",
        "flying vehicle",
        "fixed wings",
        "containing books",
        "reading or study",
        "preparing food",
        "combining ingredients",
        "six strings",
        "fingers or pick",
        "full speed",
        "short distance"
    )

    val ranges = mutableListOf<IntRange>()
    val lowerClue = cleanClue.lowercase()
    for (phrase in curatedPhrases) {
        val idx = lowerClue.indexOf(phrase)
        if (idx >= 0) {
            ranges.add(idx until (idx + phrase.length))
        }
    }

    // Generic smart fallback for custom teacher-added clues: emphasize the action/detail after "to " or "for " or "with "
    if (ranges.isEmpty()) {
        val markers = listOf(" to ", " for ", " with ", " used by ", " that ")
        for (marker in markers) {
            val idx = lowerClue.indexOf(marker)
            if (idx > 0 && idx + marker.length < cleanClue.length - 3) {
                val start = idx + marker.length
                val end = cleanClue.length.let { if (cleanClue.endsWith(".")) it - 1 else it }
                if (end > start) {
                    ranges.add(start until end)
                    break
                }
            }
        }
    }

    if (ranges.isEmpty()) {
        return AnnotatedString(cleanClue)
    }

    val sortedRanges = ranges.sortedBy { it.first }
    return buildAnnotatedString {
        var cursor = 0
        for (range in sortedRanges) {
            if (range.first < cursor) continue
            if (range.first > cursor) {
                append(cleanClue.substring(cursor, range.first))
            }
            withStyle(
                SpanStyle(
                    color = Color(0xFF7C3AED),
                    fontWeight = FontWeight.ExtraBold
                )
            ) {
                append(cleanClue.substring(range.first, range.last + 1))
            }
            cursor = range.last + 1
        }
        if (cursor < cleanClue.length) {
            append(cleanClue.substring(cursor))
        }
    }
}

@Composable
fun PictureVocabGame(
    viewModel: MainViewModel,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val dynamicChallenges by viewModel.pictureVocabChallenges.collectAsState()
    val items = remember(dynamicChallenges) {
        if (dynamicChallenges.isNotEmpty()) {
            dynamicChallenges.map {
                PictureVocabUiItem(
                    id = it.id,
                    emoji = it.emoji,
                    correctWord = it.word,
                    phonetic = it.phonetic,
                    clue = it.clue,
                    options = if (it.options.contains(it.word)) it.options else (it.options + it.word),
                    xpReward = it.xpReward,
                    coinReward = it.coinReward
                )
            }
        } else {
            listOf(
                PictureVocabUiItem(
                    "pv_1",
                    "🩺",
                    "Stethoscope",
                    "/ˈsteθ.ə.skəʊp/",
                    "An instrument used by medical doctors to listen to heart and lungs",
                    listOf("Stethoscope", "Microscope", "Thermometer", "Telescope")
                ),
                PictureVocabUiItem(
                    "pv_2",
                    "✈️",
                    "Airplane",
                    "/ˈeə.pleɪn/",
                    "A powered flying vehicle with fixed wings",
                    listOf("Airplane", "Helicopter", "Submarine", "Spaceship")
                ),
                PictureVocabUiItem(
                    "pv_3",
                    "📚",
                    "Library",
                    "/ˈlaɪ.brər.i/",
                    "A quiet room or building containing books for reading or study",
                    listOf("Library", "Bakery", "Auditorium", "Laboratory")
                ),
                PictureVocabUiItem(
                    "pv_4",
                    "🍳",
                    "Cooking",
                    "/ˈkʊk.ɪŋ/",
                    "The practice or skill of preparing food by combining ingredients",
                    listOf("Cooking", "Gardening", "Sewing", "Painting")
                ),
                PictureVocabUiItem(
                    "pv_5",
                    "🎸",
                    "Guitar",
                    "/ɡɪˈtɑːr/",
                    "A musical instrument having six strings played with fingers or pick",
                    listOf("Guitar", "Violin", "Drum", "Saxophone")
                ),
                PictureVocabUiItem(
                    "pv_6",
                    "🏃",
                    "Sprinting",
                    "/ˈsprɪn.tɪŋ/",
                    "Running at full speed over a short distance",
                    listOf("Sprinting", "Swimming", "Jumping", "Climbing")
                )
            )
        }
    }

    BackHandler {
        onClose()
    }

    var roundNumber by remember { mutableIntStateOf(0) }
    var sessionItemIds by remember { mutableStateOf<List<String>>(emptyList()) }

    fun startNewRound() {
        val (round, updatedSeen) = pickNextPictureVocabRound(
            pool = items,
            seenIds = PictureVocabRoundHistory.seenIds,
            lastRoundIds = PictureVocabRoundHistory.lastRoundIds,
            lastFirstId = PictureVocabRoundHistory.lastFirstId,
            roundSize = PICTURE_VOCAB_ROUND_SIZE
        )
        val newRoundIds = round.map { it.id }
        PictureVocabRoundHistory.seenIds = updatedSeen
        PictureVocabRoundHistory.lastRoundIds = newRoundIds.toSet()
        round.firstOrNull()?.id?.let { PictureVocabRoundHistory.lastFirstId = it }
        sessionItemIds = newRoundIds
        roundNumber += 1
    }

    val itemById = remember(items) { items.associateBy { it.id } }

    // Keep the active 10-picture round stable during gameplay, while initializing on entry
    // or topping up if additional cloud pictures arrive after opening.
    LaunchedEffect(items) {
        if (items.isEmpty()) {
            sessionItemIds = emptyList()
            return@LaunchedEffect
        }
        val validCurrentIds = sessionItemIds.filter { it in itemById }
        val targetCount = minOf(PICTURE_VOCAB_ROUND_SIZE, items.size)
        if (validCurrentIds.isEmpty()) {
            startNewRound()
        } else if (validCurrentIds.size < targetCount) {
            val existingSet = validCurrentIds.toSet()
            val extras = items
                .filterNot { it.id in existingSet }
                .sortedBy { if (it.id in PictureVocabRoundHistory.seenIds) 1 else 0 }
                .take(targetCount - validCurrentIds.size)
                .map { it.id }
            if (extras.isNotEmpty()) {
                val mergedIds = validCurrentIds + extras
                sessionItemIds = mergedIds
                PictureVocabRoundHistory.seenIds = PictureVocabRoundHistory.seenIds + extras
                PictureVocabRoundHistory.lastRoundIds = mergedIds.toSet()
            }
        }
    }

    val sessionItems = remember(sessionItemIds, itemById, items) {
        val resolved = sessionItemIds.mapNotNull { itemById[it] }
        if (resolved.isNotEmpty()) resolved else items.take(PICTURE_VOCAB_ROUND_SIZE)
    }

    var itemIndex by remember(roundNumber) { mutableIntStateOf(0) }
    var completedItemIds by remember(roundNumber) { mutableStateOf(setOf<String>()) }
    val safeIndex = if (sessionItems.isNotEmpty()) itemIndex.coerceIn(0, sessionItems.lastIndex) else 0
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Picture Vocabulary Header Row
            PictureVocabTopHeader(onClose = onClose)

            if (sessionItems.isEmpty()) {
                PictureVocabEmptyStateCard()
            } else {
                val current = sessionItems[safeIndex]
                val drawableRes = remember(current.correctWord) {
                    resolvePictureVocabDrawable(current.correctWord)
                }
                val shuffledOptions = remember(roundNumber, current.id) {
                    current.options.shuffled()
                }

                var selectedOption by remember(roundNumber, current.id) { mutableStateOf<String?>(null) }
                var isVerified by remember(roundNumber, current.id) { mutableStateOf<Boolean?>(null) }
                var showSelectPrompt by remember(roundNumber, current.id) { mutableStateOf(false) }
                var hasAwarded by remember(roundNumber, current.id) { mutableStateOf(false) }
                var isWaveformPlaying by remember(roundNumber, current.id) { mutableStateOf(false) }
                var showExpandedImage by remember(roundNumber, current.id) { mutableStateOf(false) }

                LaunchedEffect(isWaveformPlaying) {
                    if (isWaveformPlaying) {
                        delay(2800L)
                        isWaveformPlaying = false
                    }
                }

                // Main Frosted Pastel Glass Quiz Card
                GamePastelCard(
                    cornerRadius = 26.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("picture_vocab_main_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Quiz Title Row + Counter Pill ("1 / 7")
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
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFFFF62D7), Color(0xFF7C3AED))
                                            )
                                        )
                                        .border(1.2.dp, Color.White, RoundedCornerShape(11.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                Text(
                                    text = "Picture Vocabulary Quiz",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.sp,
                                    color = GamePastelColors.InkDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            GamePastelBadge(
                                text = "${safeIndex + 1} / ${sessionItems.size}",
                                fontSize = 12.5.sp,
                                modifier = Modifier.testTag("picture_vocab_counter_pill")
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color(0xFF9333EA).copy(alpha = 0.18f))
                        )

                        // Visual Showcase Card with Real Studio Image + Expand Button
                        PictureVocabVisualCard(
                            drawableRes = drawableRes,
                            emoji = current.emoji,
                            contentDescription = "Vocabulary visual clue",
                            onExpandClick = { showExpandedImage = true }
                        )

                        // Audio Waveform Player Strip ("Listen Carefully")
                        PictureVocabAudioBar(
                            isPlaying = isWaveformPlaying,
                            onPlayClick = {
                                isWaveformPlaying = true
                                val spokenText = if (isVerified == true) {
                                    "${current.correctWord}. ${current.clue}"
                                } else {
                                    current.clue
                                }
                                viewModel.speakAudio(spokenText, slow = false)
                            }
                        )

                        // Glowing Lightbulb Clue Card with Gold Keyword Highlights
                        PictureVocabClueBox(
                            clue = current.clue
                        )

                        // 4 Radio Option Pills (options shuffled per round)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            shuffledOptions.forEachIndexed { idx, opt ->
                                val isSelected = selectedOption == opt
                                val isCorrectAnswer = opt.equals(current.correctWord, ignoreCase = true)
                                PictureVocabOptionRow(
                                    label = opt,
                                    index = idx,
                                    isSelected = isSelected,
                                    isCorrectAnswer = isCorrectAnswer,
                                    verifiedState = isVerified,
                                    onClick = {
                                        if (isVerified != true) {
                                            selectedOption = opt
                                            showSelectPrompt = false
                                            if (isVerified == false) {
                                                isVerified = null
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        // Inline Feedback Banner (on verification or missing selection)
                        AnimatedVisibility(
                            visible = showSelectPrompt || isVerified != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            val bannerBorder = when {
                                isVerified == true -> GamePastelColors.SuccessBorder
                                isVerified == false -> GamePastelColors.ErrorBorder
                                else -> Color(0xFFF59E0B)
                            }
                            val bannerBg = when {
                                isVerified == true -> GamePastelColors.SuccessBg
                                isVerified == false -> GamePastelColors.ErrorBg
                                else -> Color(0xFFFFFBEB)
                            }
                            val bannerInk = when {
                                isVerified == true -> GamePastelColors.SuccessInk
                                isVerified == false -> GamePastelColors.ErrorInk
                                else -> Color(0xFF92400E)
                            }
                            val bannerText = when {
                                isVerified == true -> {
                                    val phoneticPart = current.phonetic.takeIf { it.isNotBlank() }?.let { "  •  $it" }.orEmpty()
                                    "Correct! ${current.correctWord}$phoneticPart  (+${current.xpReward} XP • +${current.coinReward} Coins)"
                                }
                                isVerified == false -> "Not quite right — select another option or tap Clear All to retry."
                                else -> "Please select an option before verifying your answer."
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = bannerBg,
                                border = BorderStroke(1.3.dp, bannerBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("picture_vocab_feedback_banner")
                            ) {
                                Text(
                                    text = bannerText,
                                    fontFamily = BodyFontFamily,
                                    color = bannerInk,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }

                        val isRoundCompleted = isVerified == true &&
                            safeIndex >= sessionItems.lastIndex &&
                            completedItemIds.size >= sessionItems.size

                        if (isRoundCompleted) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xFFFFFBEB),
                                border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                                    .testTag("picture_vocab_round_completed_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "🏆 Round Completed!",
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        color = GamePastelColors.InkDark
                                    )
                                    Text(
                                        text = if (items.size > sessionItems.size) {
                                            "Awesome job completing all ${sessionItems.size} pictures! Tap Play Again for ${minOf(PICTURE_VOCAB_ROUND_SIZE, items.size)} different pictures."
                                        } else {
                                            "Awesome job completing all ${sessionItems.size} pictures! Tap Play Again for a reshuffled round."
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
                                            onClick = { startNewRound() },
                                            modifier = Modifier
                                                .weight(1.28f)
                                                .testTag("picture_vocab_play_again_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = "Play Again",
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Spacer(Modifier.width(7.dp))
                                            Text(
                                                text = "Play Again",
                                                fontFamily = DisplayFontFamily,
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 14.5.sp,
                                                maxLines = 1
                                            )
                                        }

                                        GamePastelSecondaryButton(
                                            onClick = { onClose() },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("picture_vocab_done_btn")
                                        ) {
                                            Text(
                                                text = "Done",
                                                fontFamily = DisplayFontFamily,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Action Buttons Row: Clear All + Verify Answer / Next Picture
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GamePastelSecondaryButton(
                                    onClick = {
                                        selectedOption = null
                                        isVerified = null
                                        showSelectPrompt = false
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("picture_vocab_clear_all_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Clear Selection",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Clear All",
                                        fontFamily = DisplayFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1
                                    )
                                }

                                val isReadyForNext = isVerified == true
                                GamePastelPrimaryButton(
                                    onClick = {
                                        if (isReadyForNext) {
                                            itemIndex = (safeIndex + 1) % sessionItems.size
                                            selectedOption = null
                                            isVerified = null
                                            showSelectPrompt = false
                                            hasAwarded = false
                                        } else {
                                            val chosen = selectedOption
                                            if (chosen == null) {
                                                showSelectPrompt = true
                                            } else {
                                                val correct = chosen.equals(current.correctWord, ignoreCase = true)
                                                isVerified = correct
                                                showSelectPrompt = false
                                                if (correct) {
                                                    completedItemIds = completedItemIds + current.id
                                                    if (!hasAwarded) {
                                                        hasAwarded = true
                                                        viewModel.rewardGameWin(current.xpReward, current.coinReward)
                                                    }
                                                    viewModel.speakAudio(current.correctWord)
                                                }
                                            }
                                        }
                                    },
                                    brush = if (isReadyForNext) {
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF10B981), Color(0xFF059669))
                                        )
                                    } else {
                                        GamePastelColors.PrimaryBtnBrush
                                    },
                                    modifier = Modifier
                                        .weight(1.28f)
                                        .testTag("picture_vocab_verify_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isReadyForNext) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Check,
                                        contentDescription = if (isReadyForNext) "Next Picture" else "Verify Answer",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        text = if (isReadyForNext) "Next Picture" else "Verify Answer",
                                        fontFamily = DisplayFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Expanded Image Zoom Modal
                if (showExpandedImage) {
                    PictureVocabExpandedDialog(
                        drawableRes = drawableRes,
                        emoji = current.emoji,
                        clue = current.clue,
                        phonetic = if (isVerified == true) current.phonetic else null,
                        onPlayAudio = {
                            isWaveformPlaying = true
                            viewModel.speakAudio(
                                if (isVerified == true) "${current.correctWord}. ${current.clue}" else current.clue
                            )
                        },
                        onDismiss = { showExpandedImage = false }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PictureVocabTopHeader(
    onClose: () -> Unit
) {
    GamePastelHeader(
        title = "Picture Vocabulary",
        subtitle = "Interactive Learning Challenge",
        onBack = onClose,
        backTestTag = "close_game_button",
        modifier = Modifier.testTag("picture_vocab_header")
    )
}

@Composable
private fun PictureVocabVisualCard(
    @DrawableRes drawableRes: Int?,
    emoji: String,
    contentDescription: String,
    onExpandClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFEAF2FF),
        border = BorderStroke(
            1.6.dp,
            Brush.linearGradient(
                listOf(
                    Color(0xFFE0F2FE),
                    Color(0xFF93C5FD),
                    Color(0xFFBAE6FD)
                )
            )
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(178.dp)
            .testTag("picture_vocab_image_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (drawableRes != null) {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Polished studio fallback for custom/additional vocabulary items
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color(0xFFF8FAFC),
                                    Color(0xFFE2ECFD),
                                    Color(0xFFCFE0FA)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color(0xFF3B82F6).copy(alpha = 0.08f),
                            radius = size.minDimension * 0.42f
                        )
                        drawCircle(
                            color = Color(0xFF6366F1).copy(alpha = 0.06f),
                            radius = size.minDimension * 0.30f
                        )
                    }
                    Text(
                        text = emoji,
                        fontSize = 76.sp
                    )
                }
            }

            // Top-Right Expand / Fullscreen Button (48dp touch target)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .clickable { onExpandClick() }
                    .testTag("picture_vocab_expand_btn"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color(0xFF1E293B).copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Expand Picture",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PictureVocabAudioBar(
    isPlaying: Boolean,
    onPlayClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "vocab_waveform")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val barHeights = remember {
        listOf(
            0.22f, 0.42f, 0.30f, 0.64f, 0.44f,
            0.80f, 0.54f, 0.96f, 0.68f, 0.88f,
            0.48f, 0.76f, 0.58f, 0.40f, 0.62f,
            0.34f, 0.24f
        )
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFFF3E8FF),
        border = BorderStroke(1.3.dp, Color(0xFFC084FC)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .clickable { onPlayClick() }
            .testTag("picture_vocab_audio_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Glossy Circular Purple Play Button
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(GamePastelColors.PrimaryBtnBrush)
                    .border(1.6.dp, Color.White, CircleShape)
                    .clickable { onPlayClick() }
                    .testTag("picture_vocab_play_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                    contentDescription = "Listen Carefully",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(26.dp)
                    .background(Color(0xFF9333EA).copy(alpha = 0.25f))
            )

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
            ) {
                val count = barHeights.size
                val barW = (size.width / (count * 2.0f)).coerceIn(2.2.dp.toPx(), 4.dp.toPx())
                val totalW = count * barW
                val gap = ((size.width - totalW) / maxOf(1, count - 1)).coerceAtLeast(2.dp.toPx())
                val waveBrush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFFFF62D7),
                        Color(0xFF9333EA),
                        Color(0xFF6366F1)
                    )
                )

                barHeights.forEachIndexed { i, base ->
                    val dynamicScale = if (isPlaying) {
                        val wave = sin(wavePhase + i * 0.55f)
                        (0.65f + 0.35f * wave).coerceIn(0.32f, 1.05f)
                    } else {
                        1f
                    }
                    val h = (size.height * base * dynamicScale).coerceIn(4.dp.toPx(), size.height)
                    val x = i * (barW + gap)
                    val y = (size.height - h) / 2f
                    drawRoundRect(
                        brush = waveBrush,
                        topLeft = Offset(x, y),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                        alpha = if (i == 0 || i == count - 1) 0.55f else 0.96f
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(26.dp)
                    .background(Color(0xFF9333EA).copy(alpha = 0.25f))
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(GamePastelColors.PillPurpleBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = "Listen Carefully",
                    fontFamily = BodyFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = GamePastelColors.InkDark,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PictureVocabClueBox(
    clue: String
) {
    val styledClue = remember(clue) { buildHighlightedClue(clue) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.88f),
        border = BorderStroke(1.3.dp, Color(0xFFA855F7).copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("picture_vocab_clue_box")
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
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFEF3C7)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = "Clue Hint",
                    tint = Color(0xFFD97706),
                    modifier = Modifier.size(22.dp)
                )
            }

            Text(
                text = styledClue,
                fontFamily = BodyFontFamily,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                color = GamePastelColors.InkDark,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PictureVocabOptionRow(
    label: String,
    index: Int,
    isSelected: Boolean,
    isCorrectAnswer: Boolean,
    verifiedState: Boolean?,
    onClick: () -> Unit
) {
    val isVerifiedCorrect = verifiedState != null && isCorrectAnswer
    val isVerifiedWrong = verifiedState == false && isSelected && !isCorrectAnswer

    val rowBgColor = when {
        isVerifiedCorrect -> GamePastelColors.SuccessBg
        isVerifiedWrong -> GamePastelColors.ErrorBg
        isSelected -> Color(0xFFEDE0FF)
        else -> Color.White.copy(alpha = 0.94f)
    }

    val rowBorderColor = when {
        isVerifiedCorrect -> GamePastelColors.SuccessBorder
        isVerifiedWrong -> GamePastelColors.ErrorBorder
        isSelected -> Color(0xFF7C3AED)
        else -> Color(0xFFC084FC).copy(alpha = 0.55f)
    }

    val labelColor = when {
        isVerifiedCorrect -> GamePastelColors.SuccessInk
        isVerifiedWrong -> GamePastelColors.ErrorInk
        else -> GamePastelColors.InkDark
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = rowBgColor,
        border = BorderStroke(if (isSelected || isVerifiedCorrect || isVerifiedWrong) 2.dp else 1.4.dp, rowBorderColor),
        shadowElevation = if (isSelected) 5.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = verifiedState != true, onClick = onClick)
            .testTag("picture_vocab_option_$index")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isVerifiedCorrect -> GamePastelColors.SuccessBorder
                            isVerifiedWrong -> GamePastelColors.ErrorBorder
                            isSelected -> Color(0xFF7C3AED)
                            else -> Color(0xFFF3E8FF)
                        }
                    )
                    .border(
                        width = 1.6.dp,
                        color = when {
                            isVerifiedCorrect -> GamePastelColors.SuccessBorder
                            isVerifiedWrong -> GamePastelColors.ErrorBorder
                            isSelected -> Color.White
                            else -> Color(0xFFA855F7)
                        },
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isVerifiedCorrect -> {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Correct",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    isVerifiedWrong -> {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Incorrect",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    isSelected -> {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }
            }

            Text(
                text = label,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp,
                color = labelColor,
                modifier = Modifier.weight(1f)
            )

            if (isVerifiedCorrect) {
                Text(
                    text = "Correct",
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GamePastelColors.SuccessInk
                )
            } else if (isVerifiedWrong) {
                Text(
                    text = "Try Again",
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GamePastelColors.ErrorInk
                )
            }
        }
    }
}

@Composable
private fun PictureVocabExpandedDialog(
    @DrawableRes drawableRes: Int?,
    emoji: String,
    clue: String,
    phonetic: String?,
    onPlayAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GamePastelCard(
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .testTag("picture_vocab_expanded_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Visual Clue Preview",
                        fontFamily = DisplayFontFamily,
                        color = GamePastelColors.InkDark,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF5D21B6),
                        border = BorderStroke(1.2.dp, Color.White),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onDismiss() }
                            .testTag("picture_vocab_close_preview_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Preview",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color(0xFFC084FC)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    if (drawableRes != null) {
                        Image(
                            painter = painterResource(id = drawableRes),
                            contentDescription = "Expanded vocabulary photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 104.sp)
                        }
                    }
                }

                if (!phonetic.isNullOrBlank()) {
                    Text(
                        text = "Phonetic: $phonetic",
                        fontFamily = BodyFontFamily,
                        color = Color(0xFF6D28D9),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = buildHighlightedClue(clue),
                    fontFamily = BodyFontFamily,
                    color = GamePastelColors.InkDark,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                GamePastelPrimaryButton(
                    onClick = onPlayAudio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("picture_vocab_preview_listen_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Listen to clue",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Listen Carefully",
                        fontFamily = DisplayFontFamily,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PictureVocabEmptyStateCard() {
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
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(GamePastelColors.PillPurpleBrush),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "No Picture Vocabulary challenges found.",
                fontFamily = DisplayFontFamily,
                color = GamePastelColors.InkDark,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.5.sp
            )
            Text(
                text = "Teachers can add new picture quizzes from the Teacher Panel.",
                fontFamily = BodyFontFamily,
                color = GamePastelColors.InkMuted,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

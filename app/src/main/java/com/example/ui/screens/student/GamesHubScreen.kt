@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)

package com.example.ui.screens.student

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.*
import com.example.ui.ActiveGameType
import com.example.ui.MainViewModel
import com.example.ui.components.MicrophoneButton
import com.example.ui.theme.*
import com.example.util.AssameseTranslator
import kotlinx.coroutines.delay

@Composable
fun GamesHubScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val activeGame by viewModel.activeGame.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshGameChallengesFromCloud()
    }

    val sentenceBuilders by viewModel.sentenceBuilderChallenges.collectAsState()
    val wordMatches by viewModel.wordMatchChallenges.collectAsState()
    val missingLetters by viewModel.missingLettersChallenges.collectAsState()
    val listenChooses by viewModel.listenChooseChallenges.collectAsState()
    val pronunciationBattles by viewModel.pronunciationBattleChallenges.collectAsState()
    val fastVocabs by viewModel.fastVocabularyChallenges.collectAsState()
    val grammarQuestions by viewModel.grammarChallenges.collectAsState()
    val pictureVocabs by viewModel.pictureVocabChallenges.collectAsState()

    val studentProfile by viewModel.studentProfile.collectAsState()
    val selectedAvatarId by viewModel.selectedStudentAvatarId.collectAsState()
    var selectedCategory by remember { mutableStateOf("All Games") }

    val filteredGames = remember(selectedCategory) {
        when (selectedCategory) {
            "Vocabulary" -> arcadeGameCatalog.filter {
                it.gameType in listOf(ActiveGameType.WORD_MATCH, ActiveGameType.MISSING_LETTERS, ActiveGameType.FAST_VOCABULARY, ActiveGameType.PICTURE_VOCAB)
            }
            "Grammar" -> arcadeGameCatalog.filter {
                it.gameType in listOf(ActiveGameType.GRAMMAR_CHALLENGE, ActiveGameType.SENTENCE_BUILDER)
            }
            "Speaking" -> arcadeGameCatalog.filter {
                it.gameType in listOf(ActiveGameType.PRONUNCIATION_BATTLE, ActiveGameType.LISTEN_CHOOSE)
            }
            else -> arcadeGameCatalog
        }
    }

    if (activeGame != null) {
        ActiveGameRunner(
            gameType = activeGame!!,
            viewModel = viewModel,
            onClose = { viewModel.closeGame() },
            modifier = modifier
        )
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 18.dp),
            modifier = modifier
                .fillMaxSize()
                .testTag("arcade_games_grid")
        ) {
            item(span = { GridItemSpan(2) }) {
                StudentBrandHeader(
                    xpPoints = studentProfile.xpPoints,
                    avatarRes = resolveStudentAvatarDrawable(selectedAvatarId),
                    lightTextOnDarkHeader = false,
                    onAvatarClick = { viewModel.selectStudentTab(com.example.ui.StudentTab.PROFILE) }
                )
            }

            item(span = { GridItemSpan(2) }) {
                ArcadeHeroCard(
                    onStartPlaying = {
                        val first = filteredGames.firstOrNull() ?: arcadeGameCatalog.first()
                        viewModel.launchGame(first.gameType)
                    }
                )
            }

            item(span = { GridItemSpan(2) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    val cats = listOf(
                        "All Games" to Icons.Rounded.SportsEsports,
                        "Vocabulary" to Icons.Rounded.MenuBook,
                        "Grammar" to Icons.Rounded.TextFields,
                        "Speaking" to Icons.Rounded.Mic,
                        "Fun" to Icons.Rounded.Star
                    )
                    cats.forEach { (cat, icon) ->
                        val isSelected = selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 42.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isSelected) {
                                        Brush.verticalGradient(listOf(Color(0xFFA95EFF), Color(0xFF6B21E8)))
                                    } else {
                                        Brush.verticalGradient(listOf(Color.White, Color(0xFFF6EEFF)))
                                    }
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) Color(0xFFE9CEFF) else Color(0xFFE1D0FF),
                                    shape = RoundedCornerShape(50)
                                )
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else PastelTokens.RoyalPurple,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = cat,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            items(filteredGames) { config ->
                val count = when (config.gameType) {
                    ActiveGameType.WORD_MATCH -> wordMatches.size
                    ActiveGameType.MISSING_LETTERS -> missingLetters.size
                    ActiveGameType.SENTENCE_BUILDER -> sentenceBuilders.size
                    ActiveGameType.LISTEN_CHOOSE -> listenChooses.size
                    ActiveGameType.PRONUNCIATION_BATTLE -> pronunciationBattles.size
                    ActiveGameType.PICTURE_VOCAB -> pictureVocabs.size
                    ActiveGameType.GRAMMAR_CHALLENGE -> grammarQuestions.size
                    ActiveGameType.FAST_VOCABULARY -> fastVocabs.size
                    else -> null
                }
                val xpBadge = when (config.gameType) {
                    ActiveGameType.MISSING_LETTERS -> missingLetters.firstOrNull()?.xpReward ?: 40
                    ActiveGameType.LISTEN_CHOOSE -> listenChooses.firstOrNull()?.xpReward ?: 40
                    ActiveGameType.PRONUNCIATION_BATTLE -> pronunciationBattles.firstOrNull()?.xpReward ?: 60
                    ActiveGameType.PICTURE_VOCAB -> pictureVocabs.firstOrNull()?.xpReward ?: 40
                    else -> 40
                }
                ArcadeGameCard(
                    config = config,
                    challengeCount = count,
                    xpBadgeAmount = xpBadge,
                    onClick = { viewModel.launchGame(config.gameType) }
                )
            }
        }
    }
}

/**
 * Top Hero Banner Card matching screenshot:
 * 🌿 🎮 🌿 English Learning Arcade, stack of books, golden trophy, and controller.
 */
@Composable
fun ArcadeHeroCard(
    onStartPlaying: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val bannerShape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(184.dp)
            .clip(bannerShape)
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFFFDFBFF), Color(0xFFEEDDFF))
                )
            )
            .border(
                width = 2.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.96f), Color(0xFFDDC3FF))
                ),
                shape = bannerShape
            )
            .testTag("arcade_hero_card")
    ) {
        // Full-bleed edge-to-edge 16:9 boy gaming banner anchored right
        Image(
            painter = painterResource(id = R.drawable.games_banner_boy_1797765851815),
            contentDescription = "Boy playing English games",
            contentScale = ContentScale.Crop,
            alignment = Alignment.CenterEnd,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle left-side white-lavender veil so title & button pop cleanly over open canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xFFFAF6FF).copy(alpha = 0.80f),
                        0.46f to Color(0xFFF5EBFF).copy(alpha = 0.56f),
                        0.66f to Color.Transparent
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.58f)
                .padding(start = 18.dp, top = 16.dp, bottom = 16.dp, end = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "English Learning\nGames 🎮",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 21.sp,
                lineHeight = 25.sp,
                color = PastelTokens.DeepIndigoText
            )
            Text(
                text = "Play, Learn and Level Up!\nMake your English stronger with fun games.",
                fontFamily = BodyFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF422C75),
                lineHeight = 15.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFA95EFF), Color(0xFF6B21E8))
                        )
                    )
                    .border(1.4.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(50))
                    .clickable { onStartPlaying() }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Start Playing",
                        fontFamily = DisplayFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1
                    )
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

/**
 * Ambient glowing wave streaks across the background (matches screenshot aesthetic).
 */
@Composable
fun ArcadeBackgroundWaves(modifier: Modifier = Modifier) {
    GamePastelBackdrop(modifier = modifier)
}

/**
 * Data specification for each Arcade Game Card matching exact screenshot colors
 */
data class ArcadeGameCardConfig(
    val gameType: ActiveGameType,
    val title: String,
    val desc: String,
    val borderColor: Color,
    val accentColor: Color,
    val glowColor: Color,
    val bgGradients: List<Color>,
    val pillBgColor: Color,
    val iconType: ArcadeIconType
)

enum class ArcadeIconType {
    PUZZLE_MATCH,
    LETTER_BLOCKS,
    NOTEPAD_PENCIL,
    HEADPHONES_SOUND,
    SWORDS_SHIELD,
    PICTURE_FRAME,
    LIGHTNING_BOLT,
    STOPWATCH_TIMER
}

/**
 * Catalog list representing all 8 cards with exact radiant colors from the screenshot.
 */
val arcadeGameCatalog = listOf(
    // Row 1 Left: Sentence Builder (Warm Peach)
    ArcadeGameCardConfig(
        gameType = ActiveGameType.SENTENCE_BUILDER,
        title = "Sentence Builder",
        desc = "Arrange words into sentences",
        borderColor = Color(0xFFF97316),
        accentColor = Color(0xFFEA580C),
        glowColor = Color(0xFFFB923C),
        bgGradients = listOf(
            Color(0xFF633223),
            Color(0xFF421E14),
            Color(0xFF280F08)
        ),
        pillBgColor = Color(0xFF4A1D0B).copy(alpha = 0.85f),
        iconType = ArcadeIconType.NOTEPAD_PENCIL
    ),
    // Row 1 Right: Missing Letters (Periwinkle Lavender)
    ArcadeGameCardConfig(
        gameType = ActiveGameType.MISSING_LETTERS,
        title = "Missing Letters",
        desc = "Complete word spelling",
        borderColor = Color(0xFFA855F7),
        accentColor = Color(0xFF9333EA),
        glowColor = Color(0xFFD946EF),
        bgGradients = listOf(
            Color(0xFF4A1A94),
            Color(0xFF2E136E),
            Color(0xFF1E0C4A)
        ),
        pillBgColor = Color(0xFF381072).copy(alpha = 0.85f),
        iconType = ArcadeIconType.LETTER_BLOCKS
    ),
    // Row 2 Left: Grammar Challenge (Mint Green)
    ArcadeGameCardConfig(
        gameType = ActiveGameType.GRAMMAR_CHALLENGE,
        title = "Grammar Challenge",
        desc = "Choose the right answer",
        borderColor = Color(0xFF8B5CF6),
        accentColor = Color(0xFF7C3AED),
        glowColor = Color(0xFFA855F7),
        bgGradients = listOf(
            Color(0xFF320D79),
            Color(0xFF22085A),
            Color(0xFF13043D)
        ),
        pillBgColor = Color(0xFF260960).copy(alpha = 0.85f),
        iconType = ArcadeIconType.LIGHTNING_BOLT
    ),
    // Row 2 Right: Picture Vocabulary (Butter Gold)
    ArcadeGameCardConfig(
        gameType = ActiveGameType.PICTURE_VOCAB,
        title = "Picture Vocabulary",
        desc = "Identify objects & actions",
        borderColor = Color(0xFF0084FF),
        accentColor = Color(0xFF2563EB),
        glowColor = Color(0xFF38BDF8),
        bgGradients = listOf(
            Color(0xFF00348A),
            Color(0xFF002268),
            Color(0xFF001242)
        ),
        pillBgColor = Color(0xFF002568).copy(alpha = 0.85f),
        iconType = ArcadeIconType.PICTURE_FRAME
    ),
    // Row 3 Left: Vocabulary Challenge (Sky Blue)
    ArcadeGameCardConfig(
        gameType = ActiveGameType.WORD_MATCH,
        title = "Vocabulary Challenge",
        desc = "Match the correct words",
        borderColor = Color(0xFF0084FF),
        accentColor = Color(0xFF0070F3),
        glowColor = Color(0xFF00D2FF),
        bgGradients = listOf(
            Color(0xFF003896),
            Color(0xFF002266),
            Color(0xFF00123D)
        ),
        pillBgColor = Color(0xFF002266).copy(alpha = 0.85f),
        iconType = ArcadeIconType.PUZZLE_MATCH
    ),
    // Row 3 Right: Pronunciation Battle (Rose Pink)
    ArcadeGameCardConfig(
        gameType = ActiveGameType.PRONUNCIATION_BATTLE,
        title = "Pronunciation Battle",
        desc = "Speak with clear accuracy",
        borderColor = Color(0xFFEC4899),
        accentColor = Color(0xFFD946EF),
        glowColor = Color(0xFFF43F5E),
        bgGradients = listOf(
            Color(0xFF5A155D),
            Color(0xFF3D0E44),
            Color(0xFF260528)
        ),
        pillBgColor = Color(0xFF450D47).copy(alpha = 0.85f),
        iconType = ArcadeIconType.SWORDS_SHIELD
    ),
    // Row 4 Left: Fast Vocabulary (Candy Pink)
    ArcadeGameCardConfig(
        gameType = ActiveGameType.FAST_VOCABULARY,
        title = "Fast Vocabulary",
        desc = "Complete words quickly",
        borderColor = Color(0xFF10B981),
        accentColor = Color(0xFF059669),
        glowColor = Color(0xFF34D399),
        bgGradients = listOf(
            Color(0xFF004430),
            Color(0xFF002E20),
            Color(0xFF001A12)
        ),
        pillBgColor = Color(0xFF003324).copy(alpha = 0.85f),
        iconType = ArcadeIconType.STOPWATCH_TIMER
    ),
    // Row 4 Right: Listen & Choose (Aqua Cyan)
    ArcadeGameCardConfig(
        gameType = ActiveGameType.LISTEN_CHOOSE,
        title = "Listen & Choose",
        desc = "Listen and select answer",
        borderColor = Color(0xFF06B6D4),
        accentColor = Color(0xFF0D9488),
        glowColor = Color(0xFF22D3EE),
        bgGradients = listOf(
            Color(0xFF014665),
            Color(0xFF002F44),
            Color(0xFF001A29)
        ),
        pillBgColor = Color(0xFF003046).copy(alpha = 0.85f),
        iconType = ArcadeIconType.HEADPHONES_SOUND
    )
)

/**
 * Individual Arcade Game Card:
 * Features the radiant gradient fill, glowing border, bottom fluid neon wave, and action button.
 */
@Composable
fun ArcadeGameCard(
    config: ArcadeGameCardConfig,
    challengeCount: Int? = null,
    xpBadgeAmount: Int = 40,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bgTop, bgBottom, rimBorder) = when (config.gameType) {
        ActiveGameType.WORD_MATCH -> Triple(Color(0xFFC1E2FF), Color(0xFFF2F7FF), Color(0xFFA7CFFF))
        ActiveGameType.MISSING_LETTERS -> Triple(Color(0xFFD0CCFF), Color(0xFFF4F3FF), Color(0xFFB5AEFF))
        ActiveGameType.SENTENCE_BUILDER -> Triple(Color(0xFFFFD8B0), Color(0xFFFFF6EA), Color(0xFFF8BF87))
        ActiveGameType.LISTEN_CHOOSE -> Triple(Color(0xFFAEF0F6), Color(0xFFEEFCFF), Color(0xFF88DEE9))
        ActiveGameType.PRONUNCIATION_BATTLE -> Triple(Color(0xFFFFD1E7), Color(0xFFFFF2F8), Color(0xFFF9A8CE))
        ActiveGameType.PICTURE_VOCAB -> Triple(Color(0xFFFFEBA8), Color(0xFFFFFAED), Color(0xFFF6D072))
        ActiveGameType.GRAMMAR_CHALLENGE -> Triple(Color(0xFFA8F1CF), Color(0xFFEDFFF6), Color(0xFF7FDDAE))
        ActiveGameType.FAST_VOCABULARY -> Triple(Color(0xFFFFC9E0), Color(0xFFFFF1F7), Color(0xFFF7A2C6))
        else -> Triple(Color(0xFFE7DAFF), Color(0xFFF9F6FF), Color(0xFFCBB2FF))
    }

    val cardShape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(cardShape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(width = 2.dp, color = rimBorder, shape = cardShape)
            .clickable { onClick() }
            .testTag("game_card_${config.gameType.name.lowercase()}")
    ) {
        // Soft curved white wave separating illustration area & title area
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val wave = Path().apply {
                moveTo(0f, h * 0.56f)
                cubicTo(w * 0.30f, h * 0.44f, w * 0.65f, h * 0.66f, w, h * 0.48f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path = wave, color = Color.White.copy(alpha = 0.66f))
        }

        // Top-left custom rich 3D-style game illustration
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = 8.dp)
        ) {
            GameCardIllustration(gameType = config.gameType)
        }

        // Top-right glossy purple "+40 XP" star pill
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 9.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFA252FF), Color(0xFF6B21E8))
                    )
                )
                .border(1.2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = Color(0xFFFFD53D),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    "+$xpBadgeAmount XP",
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Bottom Row: Title + Short Subtitle | Glossy Circular Purple Play Button
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 10.dp, bottom = 11.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = config.title,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.5.sp,
                    lineHeight = 17.sp,
                    color = PastelTokens.DeepIndigoText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (challengeCount != null && challengeCount > 0) {
                        "$challengeCount drills • ${config.desc}"
                    } else {
                        config.desc
                    },
                    fontFamily = BodyFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF4B377B),
                    lineHeight = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFB366FF), Color(0xFF6B21E8))
                        )
                    )
                    .border(2.dp, Color.White.copy(alpha = 0.92f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play ${config.title}",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun GameCardIllustration(gameType: ActiveGameType) {
    when (gameType) {
        ActiveGameType.WORD_MATCH -> {
            // Two tilted flashcards ("Apple" + "Book") matching screenshot Card 1
            Box(modifier = Modifier.size(width = 96.dp, height = 74.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color(0xFFBFDBFE)),
                    shadowElevation = 5.dp,
                    modifier = Modifier
                        .size(width = 44.dp, height = 54.dp)
                        .offset(x = 2.dp, y = 10.dp)
                        .rotate(-12f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(2.dp)
                    ) {
                        Text("Apple", fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1E3A8A))
                        Text("🍎", fontSize = 20.sp)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color(0xFFDDD6FE)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(width = 44.dp, height = 54.dp)
                        .offset(x = 42.dp, y = 6.dp)
                        .rotate(10f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(2.dp)
                    ) {
                        Text("Book", fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4C1D95))
                        Text("📖", fontSize = 20.sp)
                    }
                }
                Text("✨", fontSize = 13.sp, modifier = Modifier.offset(x = 78.dp, y = 44.dp))
            }
        }
        ActiveGameType.GRAMMAR_CHALLENGE -> {
            // Cute purple owl mascot matching screenshot Card 2
            Box(modifier = Modifier.size(width = 88.dp, height = 74.dp)) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .offset(x = 4.dp, y = 4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.85f))
                        .border(2.2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.owl_brand_mascot_1797765877696),
                        contentDescription = "Grammar Owl",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text("⭐", fontSize = 15.sp, modifier = Modifier.offset(x = 66.dp, y = 36.dp))
            }
        }
        ActiveGameType.SENTENCE_BUILDER -> {
            // Stacked 3D glossy A / B / C blocks matching screenshot Card 3
            Box(modifier = Modifier.size(width = 92.dp, height = 74.dp)) {
                // Bottom-left B (orange)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .offset(x = 12.dp, y = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFB046), Color(0xFFF26D0D))))
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("B", fontFamily = DisplayFontFamily, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
                // Bottom-right C (green)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .offset(x = 43.dp, y = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF42E082), Color(0xFF10A84F))))
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("C", fontFamily = DisplayFontFamily, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
                // Top A (sky blue)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .offset(x = 27.dp, y = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF44B8FF), Color(0xFF0B7AE6))))
                        .border(1.5.dp, Color.White.copy(alpha = 0.75f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("A", fontFamily = DisplayFontFamily, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
                Text("✨", fontSize = 13.sp, modifier = Modifier.offset(x = 0.dp, y = 16.dp))
                Text("⭐", fontSize = 14.sp, modifier = Modifier.offset(x = 68.dp, y = 18.dp))
            }
        }
        ActiveGameType.FAST_VOCABULARY -> {
            // Glossy blue stopwatch with speed lines matching screenshot Card 4
            Box(modifier = Modifier.size(width = 88.dp, height = 74.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Speed lines on left
                    val lineColor = Color(0xFFEC4899)
                    drawLine(lineColor, Offset(4f, 34.dp.toPx()), Offset(20.dp.toPx(), 34.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(lineColor.copy(alpha = 0.7f), Offset(0f, 44.dp.toPx()), Offset(18.dp.toPx(), 44.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(Color(0xFF7C3AED).copy(alpha = 0.6f), Offset(7.dp.toPx(), 54.dp.toPx()), Offset(22.dp.toPx(), 54.dp.toPx()), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                }
                // Crown knob
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 8.dp)
                        .offset(x = 40.dp, y = 4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF2563EB))
                )
                // Outer blue ring
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .offset(x = 20.dp, y = 10.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFF60A5FA), Color(0xFF1D4ED8))))
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        drawLine(Color(0xFF1E3A8A), c, Offset(c.x, c.y - 14.dp.toPx()), strokeWidth = 2.8.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(Color(0xFF4F46E5), c, Offset(c.x + 10.dp.toPx(), c.y - 6.dp.toPx()), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(Color(0xFF2563EB), radius = 3.dp.toPx(), center = c)
                    }
                }
            }
        }
        ActiveGameType.LISTEN_CHOOSE -> {
            // Golden trophy laurel artwork matching screenshot Card 5
            Box(modifier = Modifier.size(width = 86.dp, height = 74.dp)) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .offset(x = 6.dp, y = 4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.85f))
                        .border(2.2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.trophy_laurel_3d_1797765877626),
                        contentDescription = "Quiz Trophy",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        ActiveGameType.MISSING_LETTERS -> {
            // Cute tilted purple 3D game controller matching screenshot Card 6
            Box(modifier = Modifier.size(width = 92.dp, height = 74.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 76.dp, height = 46.dp)
                        .offset(x = 4.dp, y = 16.dp)
                        .rotate(-10f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF6B5CE7), Color(0xFF3E2D9C))))
                        .border(2.dp, Color(0xFFA78BFA), RoundedCornerShape(22.dp))
                ) {
                    // D-pad left
                    Box(modifier = Modifier.size(width = 16.dp, height = 6.dp).offset(x = 12.dp, y = 18.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF1F1654)))
                    Box(modifier = Modifier.size(width = 6.dp, height = 16.dp).offset(x = 17.dp, y = 13.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF1F1654)))
                    // Action buttons right
                    Box(modifier = Modifier.size(8.dp).offset(x = 50.dp, y = 12.dp).clip(CircleShape).background(Color(0xFFFACC15)))
                    Box(modifier = Modifier.size(8.dp).offset(x = 58.dp, y = 20.dp).clip(CircleShape).background(Color(0xFFFB7185)))
                    Box(modifier = Modifier.size(8.dp).offset(x = 42.dp, y = 20.dp).clip(CircleShape).background(Color(0xFF38BDF8)))
                    Box(modifier = Modifier.size(8.dp).offset(x = 50.dp, y = 28.dp).clip(CircleShape).background(Color(0xFF4ADE80)))
                }
                Text("✨", fontSize = 13.sp, modifier = Modifier.offset(x = 70.dp, y = 44.dp))
            }
        }
        ActiveGameType.PRONUNCIATION_BATTLE -> {
            // Glossy purple microphone badge
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .offset(x = 6.dp, y = 6.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFFF472B6), Color(0xFF9333EA))))
                    .border(2.2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Pronunciation", tint = Color.White, modifier = Modifier.size(34.dp))
            }
        }
        else -> {
            // Glossy colorful picture vocabulary cards
            Box(modifier = Modifier.size(width = 88.dp, height = 74.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color(0xFFFCD34D)),
                    shadowElevation = 5.dp,
                    modifier = Modifier
                        .size(width = 48.dp, height = 52.dp)
                        .offset(x = 4.dp, y = 10.dp)
                        .rotate(-8f)
                ) {
                    Box(contentAlignment = Alignment.Center) { Text("🖼️", fontSize = 26.sp) }
                }
                Text("⭐", fontSize = 15.sp, modifier = Modifier.offset(x = 56.dp, y = 26.dp))
            }
        }
    }
}

/**
 * Custom graphical icons for each of the 8 arcade game cards matching screenshot graphics.
 */
@Composable
fun ArcadeGameIcon(type: ArcadeIconType, modifier: Modifier = Modifier) {
    when (type) {
        ArcadeIconType.PUZZLE_MATCH -> {
            // Two interlocking puzzle pieces (Orange & Cyan)
            Box(modifier = modifier.size(38.dp)) {
                Surface(
                    shape = RoundedCornerShape(topStart = 7.dp, bottomStart = 7.dp, bottomEnd = 7.dp),
                    color = Color(0xFFF59E0B),
                    border = BorderStroke(0.6.dp, Color(0xFFFBBF24)),
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.BottomStart)
                ) {}
                Surface(
                    shape = RoundedCornerShape(topEnd = 7.dp, topStart = 7.dp, bottomEnd = 7.dp),
                    color = Color(0xFF0284C7),
                    border = BorderStroke(0.6.dp, Color(0xFF38BDF8)),
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.TopEnd)
                ) {}
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B))
                        .align(Alignment.Center)
                )
            }
        }

        ArcadeIconType.LETTER_BLOCKS -> {
            // 3 Colorful Letter Cubes: A (Magenta), B (Yellow), C (Cyan)
            Box(modifier = modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color(0xFFD946EF),
                    border = BorderStroke(0.8.dp, Color(0xFFF0ABFC)),
                    modifier = Modifier
                        .size(17.dp)
                        .align(Alignment.TopCenter)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("A", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color(0xFFFBBF24),
                    border = BorderStroke(0.8.dp, Color(0xFFFDE68A)),
                    modifier = Modifier
                        .size(17.dp)
                        .align(Alignment.BottomStart)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("B", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color(0xFF06B6D4),
                    border = BorderStroke(0.8.dp, Color(0xFF67E8F9)),
                    modifier = Modifier
                        .size(17.dp)
                        .align(Alignment.BottomEnd)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("C", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
            }
        }

        ArcadeIconType.NOTEPAD_PENCIL -> {
            // Notepad sheet with angled pencil
            Box(modifier = modifier.size(38.dp)) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.CenterStart)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(4) {
                                Box(
                                    modifier = Modifier
                                        .size(3.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF64748B))
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(Color(0xFF94A3B8).copy(alpha = 0.5f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(2.dp)
                                .background(Color(0xFF94A3B8).copy(alpha = 0.5f))
                        )
                    }
                }
                Text(
                    "✏️",
                    fontSize = 18.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                )
            }
        }

        ArcadeIconType.HEADPHONES_SOUND -> {
            // Purple/Cyan headphones with central sound waves
            Box(modifier = modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = Color(0xFFC084FC),
                    modifier = Modifier.size(34.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(2.dp).height(8.dp).background(Color(0xFF38BDF8), RoundedCornerShape(1.dp)))
                    Box(modifier = Modifier.width(2.dp).height(14.dp).background(Color(0xFF67E8F9), RoundedCornerShape(1.dp)))
                    Box(modifier = Modifier.width(2.dp).height(9.dp).background(Color(0xFF38BDF8), RoundedCornerShape(1.dp)))
                }
            }
        }

        ArcadeIconType.SWORDS_SHIELD -> {
            // Crossed swords with golden crest shield
            Box(modifier = modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Text("⚔️", fontSize = 28.sp)
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color(0xFFF59E0B),
                    border = BorderStroke(0.8.dp, Color(0xFFFDE68A)),
                    modifier = Modifier
                        .size(16.dp)
                        .offset(x = 6.dp, y = 4.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("🛡️", fontSize = 11.sp)
                    }
                }
            }
        }

        ArcadeIconType.PICTURE_FRAME -> {
            // Landscape picture frame (sky, sun, green hill)
            Surface(
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.2.dp, Color(0xFF38BDF8)),
                modifier = modifier.size(34.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0284C7), Color(0xFF38BDF8))
                            )
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFBBF24))
                            .align(Alignment.TopEnd)
                            .offset(x = (-4).dp, y = 4.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 6.dp))
                            .background(Color(0xFF10B981))
                            .align(Alignment.BottomCenter)
                    )
                }
            }
        }

        ArcadeIconType.LIGHTNING_BOLT -> {
            // Glowing yellow lightning bolt
            Box(modifier = modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.ElectricBolt,
                    contentDescription = null,
                    tint = Color(0xFFFACC15),
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        ArcadeIconType.STOPWATCH_TIMER -> {
            // Cyan Stopwatch with top button & ticking hands
            Box(modifier = modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF042F2C),
                    border = BorderStroke(2.dp, Color(0xFF2DD4BF)),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = Color(0xFF5EEAD4),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(8.dp)
                        .height(3.dp)
                        .background(Color(0xFF2DD4BF), RoundedCornerShape(1.dp))
                        .align(Alignment.TopCenter)
                        .offset(y = 1.dp)
                )
            }
        }
    }
}

@Composable
fun ActiveGameRunner(
    gameType: ActiveGameType,
    viewModel: MainViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Intercept system Back button so student returns to catalog instead of exiting app
    // (Word Match/Vocabulary Challenge, SentenceBuilderGame, GrammarChallengeGame & FastVocabularyGame manage their own 2-level BackHandler internally)
    if (
        gameType != ActiveGameType.WORD_MATCH &&
        gameType != ActiveGameType.MISSING_LETTERS &&
        gameType != ActiveGameType.LISTEN_CHOOSE &&
        gameType != ActiveGameType.SENTENCE_BUILDER &&
        gameType != ActiveGameType.GRAMMAR_CHALLENGE &&
        gameType != ActiveGameType.FAST_VOCABULARY &&
        gameType != ActiveGameType.PICTURE_VOCAB
    ) {
        BackHandler {
            onClose()
        }
    }

    when (gameType) {
        ActiveGameType.WORD_MATCH -> {
            VocabularyChallengeGame(
                viewModel = viewModel,
                onClose = onClose,
                modifier = modifier
            )
        }
        ActiveGameType.MISSING_LETTERS -> {
            MissingLettersGame(
                viewModel = viewModel,
                onClose = onClose,
                modifier = modifier
            )
        }
        ActiveGameType.LISTEN_CHOOSE -> {
            ListenAndChooseGame(
                viewModel = viewModel,
                onClose = onClose,
                modifier = modifier
            )
        }
        ActiveGameType.SENTENCE_BUILDER -> {
            SentenceBuilderGame(
                viewModel = viewModel,
                onClose = onClose,
                modifier = modifier
            )
        }
        ActiveGameType.GRAMMAR_CHALLENGE -> {
            GrammarChallengeGame(
                viewModel = viewModel,
                onClose = onClose,
                modifier = modifier
            )
        }
        ActiveGameType.FAST_VOCABULARY -> {
            FastVocabularyGame(
                viewModel = viewModel,
                onClose = onClose,
                modifier = modifier
            )
        }
        ActiveGameType.PICTURE_VOCAB -> {
            PictureVocabGame(
                viewModel = viewModel,
                onClose = onClose,
                modifier = modifier
            )
        }
        else -> {
            val gamesScrollState = rememberScrollState()
            Box(modifier = modifier.fillMaxSize()) {
                GamePastelBackdrop()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(gamesScrollState)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Game Header Bar (Custom integrated hero banner is rendered inside PronunciationBattleGame)
                    if (gameType != ActiveGameType.PRONUNCIATION_BATTLE) {
                        GamePastelHeader(
                            title = gameType.title,
                            subtitle = "Interactive Learning Challenge",
                            leadingEmoji = gameType.emoji,
                            onBack = onClose,
                            backTestTag = "close_game_button"
                        )
                    }

                    // Dedicated games with real, validated logic
                    when (gameType) {
                        ActiveGameType.WORD_MATCH -> VocabularyChallengeGame(viewModel, onClose)
                        ActiveGameType.MISSING_LETTERS -> MissingLettersGame(viewModel, onClose)
                        ActiveGameType.SENTENCE_BUILDER -> SentenceBuilderGame(viewModel, onClose)
                        ActiveGameType.LISTEN_CHOOSE -> ListenAndChooseGame(viewModel, onClose)
                        ActiveGameType.PRONUNCIATION_BATTLE -> PronunciationBattleGame(viewModel, onClose, gamesScrollState)
                        ActiveGameType.FAST_VOCABULARY -> FastVocabularyGame(viewModel)
                        ActiveGameType.GRAMMAR_CHALLENGE -> GrammarChallengeGame(viewModel, onClose)
                        ActiveGameType.PICTURE_VOCAB -> PictureVocabGame(viewModel, onClose)
                        ActiveGameType.SPEAK_30_SECONDS -> Speak30SecondsGame(viewModel)
                        ActiveGameType.STORY_BUILDER -> StoryBuilderGame(viewModel)
                        ActiveGameType.CONVERSATION_CHALLENGE -> ConversationChallengeGame(viewModel)
                        ActiveGameType.SPELLING_CHALLENGE -> SpellingBeeGame(viewModel)
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. MISSING LETTERS GAME - Proper undoable letter slots and choice pool
// =========================================================================
private data class LetterChoice(val id: Int, val char: Char, var isUsed: Boolean = false)

private const val MISSING_LETTERS_ROUND_SIZE = 10

private fun pickNextMissingLettersRound(
    pool: List<MissingLettersChallenge>,
    seenIds: Set<String>,
    lastFirstId: String?,
    roundSize: Int = MISSING_LETTERS_ROUND_SIZE
): Pair<List<MissingLettersChallenge>, Set<String>> {
    if (pool.isEmpty()) return emptyList<MissingLettersChallenge>() to emptySet()
    val targetCount = minOf(roundSize, pool.size)
    val unseen = pool.filterNot { it.id in seenIds }.shuffled()
    val seen = pool.filter { it.id in seenIds }.shuffled()

    return if (unseen.size >= targetCount) {
        val round = unseen.take(targetCount)
        round to (seenIds + round.map { it.id })
    } else {
        val neededFromSeen = (targetCount - unseen.size).coerceAtLeast(0)
        val combined = (unseen + seen.take(neededFromSeen)).toMutableList()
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

@Composable
fun MissingLettersGame(
    viewModel: MainViewModel,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val challenges by viewModel.missingLettersChallenges.collectAsState()
    var selectedCategory by remember { mutableStateOf("All") }
    var seenIdsByCategory by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    var lastFirstIdByCategory by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var roundNumber by remember { mutableIntStateOf(0) }
    var sessionWordIds by remember { mutableStateOf<List<String>>(emptyList()) }

    fun filterForCategory(category: String): List<MissingLettersChallenge> {
        return if (category.equals("All", ignoreCase = true)) {
            challenges
        } else {
            challenges.filter { it.category.equals(category, ignoreCase = true) }
        }
    }

    fun startNewRound(category: String) {
        val catKey = category.lowercase()
        val pool = filterForCategory(category)
        val (round, updatedSeen) = pickNextMissingLettersRound(
            pool = pool,
            seenIds = seenIdsByCategory[catKey].orEmpty(),
            lastFirstId = lastFirstIdByCategory[catKey],
            roundSize = MISSING_LETTERS_ROUND_SIZE
        )
        seenIdsByCategory = seenIdsByCategory + (catKey to updatedSeen)
        round.firstOrNull()?.id?.let { firstId ->
            lastFirstIdByCategory = lastFirstIdByCategory + (catKey to firstId)
        }
        sessionWordIds = round.map { it.id }
        roundNumber += 1
        selectedCategory = category
    }

    BackHandler {
        onClose()
    }

    // Collect all available categories dynamically from existing challenges
    val allCategories = remember(challenges) {
        val cats = challenges.map { it.category.trim() }.filter { it.isNotBlank() }
        (listOf("All", "Animals", "Vegetables", "Fruits", "General") + cats).distinct()
    }

    val filteredChallenges = remember(challenges, selectedCategory) {
        filterForCategory(selectedCategory)
    }
    val challengeById = remember(filteredChallenges) {
        filteredChallenges.associateBy { it.id }
    }

    // Keep the active 10-word round stable during gameplay, while initializing on entry
    // or topping up if new cloud words arrive for a category with fewer than 10 words.
    LaunchedEffect(selectedCategory, filteredChallenges) {
        if (filteredChallenges.isEmpty()) {
            sessionWordIds = emptyList()
            return@LaunchedEffect
        }
        val validCurrentIds = sessionWordIds.filter { it in challengeById }
        val targetCount = minOf(MISSING_LETTERS_ROUND_SIZE, filteredChallenges.size)
        if (validCurrentIds.isEmpty()) {
            startNewRound(selectedCategory)
        } else if (validCurrentIds.size < targetCount) {
            val catKey = selectedCategory.lowercase()
            val existingSet = validCurrentIds.toSet()
            val seenSet = seenIdsByCategory[catKey].orEmpty()
            val extras = filteredChallenges
                .filterNot { it.id in existingSet }
                .sortedBy { if (it.id in seenSet) 1 else 0 }
                .take(targetCount - validCurrentIds.size)
                .map { it.id }
            if (extras.isNotEmpty()) {
                sessionWordIds = validCurrentIds + extras
                seenIdsByCategory = seenIdsByCategory + (catKey to (seenSet + extras))
            }
        }
    }

    val sessionChallenges = remember(sessionWordIds, challengeById, filteredChallenges) {
        val resolved = sessionWordIds.mapNotNull { challengeById[it] }
        if (resolved.isNotEmpty()) resolved else filteredChallenges.take(MISSING_LETTERS_ROUND_SIZE)
    }

    var challengeIndex by remember(selectedCategory, roundNumber) { mutableIntStateOf(0) }
    var completedWordIds by remember(selectedCategory, roundNumber) { mutableStateOf(setOf<String>()) }
    val safeIndex = if (sessionChallenges.isNotEmpty()) challengeIndex.coerceIn(0, sessionChallenges.lastIndex) else 0
    val current = sessionChallenges.getOrNull(safeIndex)
    val scrollState = rememberScrollState()

    LaunchedEffect(roundNumber, safeIndex) {
        scrollState.animateScrollTo(0)
    }

    Box(modifier = modifier.fillMaxSize()) {
        GamePastelBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GamePastelHeader(
                title = "Missing Letters",
                subtitle = "Interactive Learning Challenge",
                leadingEmoji = "🔤",
                onBack = onClose,
                backTestTag = "close_game_button",
                modifier = Modifier.testTag("missing_letters_header_card")
            )

            // Category Selector Chips Row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Select Word Category:",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.White.copy(alpha = 0.6f), Color.Transparent)
                                )
                            )
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("missing_letters_category_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allCategories.forEach { cat ->
                        val isSelected = selectedCategory.equals(cat, ignoreCase = true)
                        val count = if (cat == "All") {
                            challenges.size
                        } else {
                            challenges.count { it.category.equals(cat, ignoreCase = true) }
                        }
                        val (catIcon, catTint) = when (cat.lowercase()) {
                            "all" -> Icons.Rounded.Star to GamePastelColors.GoldStar
                            "animals" -> Icons.Rounded.Pets to if (isSelected) Color.White else Color(0xFF2563EB)
                            "vegetables" -> Icons.Rounded.Eco to if (isSelected) Color.White else Color(0xFF059669)
                            "fruits" -> Icons.Rounded.LocalFlorist to if (isSelected) Color.White else Color(0xFFE11D48)
                            "general" -> Icons.Rounded.MenuBook to if (isSelected) Color.White else Color(0xFFD97706)
                            "objects" -> Icons.Rounded.Inventory2 to if (isSelected) Color.White else Color(0xFFEA580C)
                            "grammar" -> Icons.Rounded.Bolt to if (isSelected) Color.White else Color(0xFF7C3AED)
                            else -> Icons.Rounded.Label to if (isSelected) Color.White else Color(0xFF6D28D9)
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Transparent,
                            shadowElevation = if (isSelected) 6.dp else 3.dp,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.2.dp,
                                color = if (isSelected) Color.White.copy(alpha = 0.85f) else Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { startNewRound(cat) }
                                .testTag("missing_letters_cat_${cat.lowercase().replace(" ", "_")}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(
                                        brush = if (isSelected) {
                                            GamePastelColors.PrimaryBtnBrush
                                        } else {
                                            Brush.verticalGradient(
                                                listOf(Color.White, Color(0xFFF3E8FF))
                                            )
                                        }
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = catIcon,
                                    contentDescription = null,
                                    tint = catTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$cat ($count)",
                                    fontFamily = BodyFontFamily,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = if (isSelected) Color.White else GamePastelColors.InkDark
                                )
                            }
                        }
                    }
                }
            }

            if (current == null || filteredChallenges.isEmpty()) {
                GamePastelCard(
                    contentPadding = PaddingValues(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Label,
                            contentDescription = null,
                            tint = Color(0xFF7C3AED),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "No words in category '$selectedCategory' yet",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = GamePastelColors.InkDark,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Teachers can add new words to this category from the Teacher Panel.",
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp,
                            color = GamePastelColors.InkMuted,
                            textAlign = TextAlign.Center
                        )
                        GamePastelPrimaryButton(
                            onClick = { startNewRound("All") },
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                "View All Categories",
                                fontFamily = DisplayFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                val targetWord = remember(roundNumber, current.id) { current.fullWord.trim().uppercase() }
                val missingIndices = remember(roundNumber, current.id) {
                    current.missingIndices.filter { it in targetWord.indices }.toSet()
                }

                // Letter choices: missing letters + distractors (normalized uppercase)
                val choices = remember(roundNumber, current.id) {
                    val missingChars = missingIndices.map { targetWord[it] }
                    val alphabetDistractors = listOf('A', 'E', 'I', 'O', 'U', 'R', 'S', 'T', 'L', 'N', 'D', 'C')
                        .filterNot { missingChars.contains(it) }
                        .shuffled()
                        .take(4)
                    val combined = (missingChars + alphabetDistractors).shuffled()
                    combined.mapIndexed { idx, ch -> LetterChoice(idx, ch, false) }
                }

                // Slots state: maps slotIndex -> LetterChoice? placed into it
                var placedSlots by remember(roundNumber, current.id) {
                    mutableStateOf(missingIndices.associateWith { null as LetterChoice? })
                }
                var choicePool by remember(roundNumber, current.id) { mutableStateOf(choices) }
                var isVerified by remember(roundNumber, current.id) { mutableStateOf<Boolean?>(null) }
                var hasAwarded by remember(roundNumber, current.id) { mutableStateOf(false) }

                GamePastelCard(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("missing_letters_challenge_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(15.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Header Row: Trophy + Complete Spelling + Word Count Badge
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
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Complete Spelling:",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.5.sp,
                                    color = GamePastelColors.InkDark
                                )
                            }

                            GamePastelBadge(
                                text = "Word ${safeIndex + 1}/${sessionChallenges.size}"
                            )
                        }

                        // Clue & Meaning Soft Lavender Box
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFFF3E8FF),
                            border = BorderStroke(1.3.dp, Color(0xFFD8B4FE)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = Color(0xFFD97706),
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Clue & Meaning:",
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF6D28D9)
                                    )
                                }
                                Text(
                                    text = current.hint,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 14.5.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = GamePastelColors.InkDark
                                )
                            }
                        }

                        // Word Letter Slots
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val count = maxOf(1, targetWord.length)
                            val spacing = if (count > 8) 3.dp else 5.dp
                            val safeMaxWidth = (maxWidth - 4.dp).coerceAtLeast(180.dp)
                            val computedSize = ((safeMaxWidth - (spacing * (count - 1))) / count)
                                .coerceIn(24.dp, 38.dp)
                            val slotFontSize = when {
                                computedSize < 28.dp -> 13.sp
                                computedSize < 34.dp -> 16.sp
                                else -> 18.sp
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                targetWord.forEachIndexed { idx, fixedChar ->
                                    val isMissing = missingIndices.contains(idx)
                                    val placedChoice = placedSlots[idx]

                                    val slotBrush = when {
                                        isVerified == true && isMissing -> Brush.verticalGradient(
                                            listOf(Color(0xFF10B981), Color(0xFF059669))
                                        )
                                        isVerified == false && isMissing && placedChoice != null -> Brush.verticalGradient(
                                            listOf(Color(0xFFEF4444), Color(0xFFDC2626))
                                        )
                                        isMissing && placedChoice != null -> Brush.verticalGradient(
                                            listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9))
                                        )
                                        isMissing -> Brush.verticalGradient(
                                            listOf(Color(0xFFF3E8FF), Color(0xFFE9D5FF))
                                        )
                                        else -> Brush.verticalGradient(
                                            listOf(Color.White, Color(0xFFF8F2FF))
                                        )
                                    }

                                    val borderColor = when {
                                        isVerified == true -> GamePastelColors.SuccessBorder
                                        isVerified == false && isMissing -> GamePastelColors.ErrorBorder
                                        isMissing && placedChoice != null -> Color.White
                                        isMissing -> Color(0xFF7C3AED)
                                        else -> Color(0xFFC4B5FD)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(computedSize)
                                            .clip(RoundedCornerShape(if (computedSize < 30.dp) 7.dp else 9.dp))
                                            .background(slotBrush)
                                            .border(
                                                width = if (isMissing) 1.7.dp else 1.2.dp,
                                                color = borderColor,
                                                shape = RoundedCornerShape(if (computedSize < 30.dp) 7.dp else 9.dp)
                                            )
                                            .clickable(enabled = isMissing && placedChoice != null) {
                                                if (placedChoice != null) {
                                                    val updatedSlots = placedSlots.toMutableMap()
                                                    updatedSlots[idx] = null
                                                    placedSlots = updatedSlots

                                                    choicePool = choicePool.map {
                                                        if (it.id == placedChoice.id) it.copy(isUsed = false) else it
                                                    }
                                                    isVerified = null
                                                }
                                            }
                                            .testTag("missing_letter_slot_$idx"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val charText = when {
                                            !isMissing -> fixedChar.toString()
                                            placedChoice != null -> placedChoice.char.toString()
                                            else -> "_"
                                        }
                                        Text(
                                            text = charText,
                                            fontFamily = DisplayFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = slotFontSize,
                                            color = when {
                                                isMissing && placedChoice != null -> Color.White
                                                isMissing && placedChoice == null -> Color(0xFF6D28D9)
                                                else -> GamePastelColors.InkDark
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Soft Lavender Panel for Tap Instruction + Letter Choice Bank
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFFF5EEFF),
                            border = BorderStroke(1.2.dp, Color(0xFFE9D5FF)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = Color(0xFF6D28D9),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Tap letters below to fill blanks (tap a placed letter to undo):",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 11.5.sp,
                                        color = GamePastelColors.InkMuted
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    choicePool.forEach { choice ->
                                        val isUsed = choice.isUsed
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .shadow(
                                                    elevation = if (isUsed) 0.dp else 4.dp,
                                                    shape = RoundedCornerShape(12.dp),
                                                    ambientColor = GamePastelColors.CardShadow,
                                                    spotColor = GamePastelColors.CardShadow
                                                )
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    brush = if (isUsed) {
                                                        Brush.verticalGradient(
                                                            listOf(Color(0xFFE9D5FF).copy(alpha = 0.55f), Color(0xFFDDD6FE).copy(alpha = 0.55f))
                                                        )
                                                    } else {
                                                        Brush.verticalGradient(
                                                            listOf(Color.White, Color(0xFFF3E8FF))
                                                        )
                                                    }
                                                )
                                                .border(
                                                    width = 1.4.dp,
                                                    color = if (isUsed) Color(0xFFD8B4FE).copy(alpha = 0.5f) else Color(0xFFA78BFA),
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable(enabled = !isUsed) {
                                                    val firstEmptySlot = missingIndices.sorted().firstOrNull { placedSlots[it] == null }
                                                    if (firstEmptySlot != null) {
                                                        val updatedSlots = placedSlots.toMutableMap()
                                                        updatedSlots[firstEmptySlot] = choice
                                                        placedSlots = updatedSlots

                                                        choicePool = choicePool.map {
                                                            if (it.id == choice.id) it.copy(isUsed = true) else it
                                                        }
                                                        isVerified = null
                                                    }
                                                }
                                                .testTag("missing_letter_choice_${choice.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = choice.char.toString(),
                                                fontFamily = DisplayFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 18.sp,
                                                color = if (isUsed) GamePastelColors.InkSoft.copy(alpha = 0.4f) else GamePastelColors.InkDark
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Action Buttons Row (Clear All + Verify Spelling Pill Buttons)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            GamePastelSecondaryButton(
                                onClick = {
                                    placedSlots = missingIndices.associateWith { null }
                                    choicePool = choicePool.map { it.copy(isUsed = false) }
                                    isVerified = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("missing_letters_clear_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Clear All",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            }

                            GamePastelPrimaryButton(
                                onClick = {
                                    val allFilled = missingIndices.all { placedSlots[it] != null }
                                    if (!allFilled) {
                                        isVerified = false
                                        return@GamePastelPrimaryButton
                                    }
                                    val assembled = targetWord.mapIndexed { idx, ch ->
                                        if (missingIndices.contains(idx)) {
                                            placedSlots[idx]?.char ?: ' '
                                        } else {
                                            ch
                                        }
                                    }.joinToString("")

                                    if (assembled.equals(targetWord, ignoreCase = true)) {
                                        isVerified = true
                                        completedWordIds = completedWordIds + current.id
                                        if (!hasAwarded) {
                                            hasAwarded = true
                                            viewModel.rewardGameWin(current.xpReward, current.coinReward)
                                        }
                                        viewModel.speakAudio(targetWord)
                                    } else {
                                        isVerified = false
                                    }
                                },
                                modifier = Modifier
                                    .weight(1.25f)
                                    .testTag("missing_letters_verify_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Verify Spelling",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            }
                        }

                        // Verification Feedback
                        isVerified?.let { correct ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (correct) GamePastelColors.SuccessBg else GamePastelColors.ErrorBg,
                                border = BorderStroke(
                                    1.2.dp,
                                    if (correct) GamePastelColors.SuccessBorder else GamePastelColors.ErrorBorder
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (correct) {
                                        "🎉 Correct! Perfect spelling. (+${current.xpReward} XP & +${current.coinReward} Coins)"
                                    } else {
                                        "❌ Incorrect letter placed. Tap any placed tile to remove and retry!"
                                    },
                                    color = if (correct) GamePastelColors.SuccessInk else GamePastelColors.ErrorInk,
                                    fontFamily = BodyFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }

                        if (isVerified == true) {
                            val isLastWord = safeIndex >= sessionChallenges.lastIndex
                            if (isLastWord && completedWordIds.size >= sessionChallenges.size) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xFFFFFBEB),
                                    border = BorderStroke(1.4.dp, Color(0xFFF59E0B)),
                                    modifier = Modifier.fillMaxWidth()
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
                                            fontSize = 15.5.sp,
                                            color = Color(0xFFB45309)
                                        )
                                        Text(
                                            text = if (filteredChallenges.size > sessionChallenges.size) {
                                                "Great job completing all ${sessionChallenges.size} words! Tap Play Again for a fresh set."
                                            } else {
                                                "Great job completing all ${sessionChallenges.size} words! Tap Play Again for a reshuffled round."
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
                                                onClick = { startNewRound(selectedCategory) },
                                                modifier = Modifier
                                                    .weight(1.25f)
                                                    .testTag("missing_letters_play_again_btn")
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
                                                    fontSize = 14.sp,
                                                    color = Color.White
                                                )
                                            }

                                            GamePastelSecondaryButton(
                                                onClick = {
                                                    if (selectedCategory != "All") {
                                                        startNewRound("All")
                                                    } else {
                                                        onClose()
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("missing_letters_secondary_finish_btn")
                                            ) {
                                                Text(
                                                    text = if (selectedCategory != "All") "All Words" else "Done",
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
                                GamePastelPrimaryButton(
                                    onClick = {
                                        challengeIndex = (safeIndex + 1) % sessionChallenges.size
                                        isVerified = null
                                        hasAwarded = false
                                    },
                                    brush = Brush.horizontalGradient(listOf(Color(0xFF10B981), Color(0xFF059669))),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("missing_letters_next_btn")
                                ) {
                                    Text(
                                        text = "Next Word Challenge",
                                        fontFamily = DisplayFontFamily,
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
    }
}


// =========================================================================
// 3. SENTENCE BUILDER GAME - Choose a Challenge Page + Pack-Scoped Gameplay
// =========================================================================
private const val SENTENCE_BUILDER_ROUND_SIZE = 10

private fun pickNextSentenceRound(
    pool: List<SentenceBuilderChallenge>,
    seenIds: Set<String>,
    lastFirstId: String?,
    roundSize: Int = SENTENCE_BUILDER_ROUND_SIZE
): Pair<List<SentenceBuilderChallenge>, Set<String>> {
    if (pool.isEmpty()) return emptyList<SentenceBuilderChallenge>() to emptySet()
    val targetCount = minOf(roundSize, pool.size)
    val unseen = pool.filterNot { it.id in seenIds }.shuffled()
    val seen = pool.filter { it.id in seenIds }.shuffled()

    return if (unseen.size >= targetCount) {
        val round = unseen.take(targetCount)
        round to (seenIds + round.map { it.id })
    } else {
        val neededFromSeen = (targetCount - unseen.size).coerceAtLeast(0)
        val combined = (unseen + seen.take(neededFromSeen)).toMutableList()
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


@Composable
fun SentenceBuilderGame(
    viewModel: MainViewModel,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val packs by viewModel.sentenceBuilderPacks.collectAsState()
    val allChallenges by viewModel.sentenceBuilderChallenges.collectAsState()
    val studentProfile by viewModel.studentProfile.collectAsState()

    var activePlayingPackId by remember { mutableStateOf<String?>(null) }
    var seenIdsByPack by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    var lastFirstIdByPack by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var roundNumber by remember { mutableIntStateOf(0) }
    var sessionSentenceIds by remember { mutableStateOf<List<String>>(emptyList()) }

    fun startNewRound(packId: String) {
        val pool = allChallenges.filter { it.packId == packId }
        val (round, updatedSeen) = pickNextSentenceRound(
            pool = pool,
            seenIds = seenIdsByPack[packId].orEmpty(),
            lastFirstId = lastFirstIdByPack[packId],
            roundSize = SENTENCE_BUILDER_ROUND_SIZE
        )
        seenIdsByPack = seenIdsByPack + (packId to updatedSeen)
        round.firstOrNull()?.id?.let { firstId ->
            lastFirstIdByPack = lastFirstIdByPack + (packId to firstId)
        }
        sessionSentenceIds = round.map { it.id }
        roundNumber += 1
        activePlayingPackId = packId
    }

    LaunchedEffect(packs) {
        if (activePlayingPackId != null && packs.none { it.id == activePlayingPackId }) {
            activePlayingPackId = null
        }
    }

    BackHandler {
        if (activePlayingPackId != null) {
            activePlayingPackId = null
        } else {
            onClose()
        }
    }

    val activePack = remember(packs, activePlayingPackId) {
        packs.firstOrNull { it.id == activePlayingPackId }
    }

    Box(modifier = modifier.fillMaxSize()) {
        GamePastelBackdrop()

        if (activePack == null) {
            SentenceBuilderChallengeSelector(
                packs = packs,
                allChallenges = allChallenges,
                xpPoints = studentProfile.xpPoints,
                onBack = onClose,
                onSelectPack = { pack -> startNewRound(pack.id) }
            )
        } else {
            // =========================================================
            // PAGE 2: PLAYING SENTENCES INSIDE SELECTED CHALLENGE
            // =========================================================
            val packChallenges = remember(allChallenges, activePack.id) {
                allChallenges.filter { it.packId == activePack.id }
            }
            val challengeById = remember(packChallenges) {
                packChallenges.associateBy { it.id }
            }

            // Keep the active 10-sentence round stable during gameplay, while gracefully
            // populating or topping up if cloud challenges arrive after opening the pack.
            LaunchedEffect(activePack.id, packChallenges) {
                if (packChallenges.isEmpty()) return@LaunchedEffect
                val validCurrentIds = sessionSentenceIds.filter { it in challengeById }
                val targetCount = minOf(SENTENCE_BUILDER_ROUND_SIZE, packChallenges.size)
                if (validCurrentIds.isEmpty()) {
                    startNewRound(activePack.id)
                } else if (validCurrentIds.size < targetCount) {
                    val existingSet = validCurrentIds.toSet()
                    val seenSet = seenIdsByPack[activePack.id].orEmpty()
                    val extras = packChallenges
                        .filterNot { it.id in existingSet }
                        .sortedBy { if (it.id in seenSet) 1 else 0 }
                        .take(targetCount - validCurrentIds.size)
                        .map { it.id }
                    if (extras.isNotEmpty()) {
                        val mergedIds = validCurrentIds + extras
                        sessionSentenceIds = mergedIds
                        seenIdsByPack = seenIdsByPack + (activePack.id to (seenSet + extras))
                    }
                }
            }

            val sessionChallenges = remember(sessionSentenceIds, challengeById, packChallenges) {
                val resolved = sessionSentenceIds.mapNotNull { challengeById[it] }
                if (resolved.isNotEmpty()) resolved else packChallenges.take(SENTENCE_BUILDER_ROUND_SIZE)
            }

            var challengeIndex by remember(activePack.id, roundNumber) { mutableIntStateOf(0) }
            var completedSentenceIds by remember(activePack.id, roundNumber) { mutableStateOf(setOf<String>()) }
            val safeIndex = if (sessionChallenges.isNotEmpty()) challengeIndex.coerceIn(0, sessionChallenges.lastIndex) else 0

            SentenceBuilderPlayScreen(
                activePack = activePack,
                packChallenges = packChallenges,
                sessionChallenges = sessionChallenges,
                safeIndex = safeIndex,
                roundNumber = roundNumber,
                completedSentenceIds = completedSentenceIds,
                onBackToChallenges = { activePlayingPackId = null },
                onSpeakAudio = { text -> viewModel.speakAudio(text) },
                onSentenceCompleted = { completed ->
                    completedSentenceIds = completedSentenceIds + completed.id
                },
                onRewardWin = { xp, coins -> viewModel.rewardGameWin(xp, coins) },
                onNextSentence = {
                    if (sessionChallenges.isNotEmpty()) {
                        challengeIndex = (safeIndex + 1) % sessionChallenges.size
                    }
                },
                onPlayAgain = { startNewRound(activePack.id) },
                onTranslateSentence = { sentence -> viewModel.translateToAssamese(sentence) }
            )
        }
    }
}

// =========================================================================
// 4. LISTEN & CHOOSE GAME - Guarded single-award with answer reveal
// =========================================================================
private const val LISTEN_CHOOSE_ROUND_SIZE = 10

private fun pickNextListenChooseRound(
    pool: List<ListenChooseChallenge>,
    seenIds: Set<String>,
    lastFirstId: String?,
    roundSize: Int = LISTEN_CHOOSE_ROUND_SIZE
): Pair<List<ListenChooseChallenge>, Set<String>> {
    if (pool.isEmpty()) return emptyList<ListenChooseChallenge>() to emptySet()
    val targetCount = minOf(roundSize, pool.size)
    val unseen = pool.filterNot { it.id in seenIds }.shuffled()
    val seen = pool.filter { it.id in seenIds }.shuffled()

    return if (unseen.size >= targetCount) {
        val round = unseen.take(targetCount)
        round to (seenIds + round.map { it.id })
    } else {
        val neededFromSeen = (targetCount - unseen.size).coerceAtLeast(0)
        val combined = (unseen + seen.take(neededFromSeen)).toMutableList()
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

@Composable
fun ListenAndChooseGame(
    viewModel: MainViewModel,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val challenges by viewModel.listenChooseChallenges.collectAsState()
    var seenIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastFirstId by remember { mutableStateOf<String?>(null) }
    var roundNumber by remember { mutableIntStateOf(0) }
    var sessionQuestionIds by remember { mutableStateOf<List<String>>(emptyList()) }

    fun startNewRound() {
        val (round, updatedSeen) = pickNextListenChooseRound(
            pool = challenges,
            seenIds = seenIds,
            lastFirstId = lastFirstId,
            roundSize = LISTEN_CHOOSE_ROUND_SIZE
        )
        seenIds = updatedSeen
        round.firstOrNull()?.id?.let { lastFirstId = it }
        sessionQuestionIds = round.map { it.id }
        roundNumber += 1
    }

    val challengeById = remember(challenges) { challenges.associateBy { it.id } }

    // Keep the active 10-question round stable during gameplay, while initializing on entry
    // or topping up if new cloud questions arrive when fewer than 10 were available.
    LaunchedEffect(challenges) {
        if (challenges.isEmpty()) {
            sessionQuestionIds = emptyList()
            return@LaunchedEffect
        }
        val validCurrentIds = sessionQuestionIds.filter { it in challengeById }
        val targetCount = minOf(LISTEN_CHOOSE_ROUND_SIZE, challenges.size)
        if (validCurrentIds.isEmpty()) {
            startNewRound()
        } else if (validCurrentIds.size < targetCount) {
            val existingSet = validCurrentIds.toSet()
            val extras = challenges
                .filterNot { it.id in existingSet }
                .sortedBy { if (it.id in seenIds) 1 else 0 }
                .take(targetCount - validCurrentIds.size)
                .map { it.id }
            if (extras.isNotEmpty()) {
                sessionQuestionIds = validCurrentIds + extras
                seenIds = seenIds + extras
            }
        }
    }

    val sessionChallenges = remember(sessionQuestionIds, challengeById, challenges) {
        val resolved = sessionQuestionIds.mapNotNull { challengeById[it] }
        if (resolved.isNotEmpty()) resolved else challenges.take(LISTEN_CHOOSE_ROUND_SIZE)
    }

    var challengeIndex by remember(roundNumber) { mutableIntStateOf(0) }
    var correctQuestionIds by remember(roundNumber) { mutableStateOf(setOf<String>()) }
    val safeIndex = if (sessionChallenges.isNotEmpty()) challengeIndex.coerceIn(0, sessionChallenges.lastIndex) else 0
    val current = sessionChallenges.getOrNull(safeIndex)
    val scrollState = rememberScrollState()

    LaunchedEffect(roundNumber, safeIndex) {
        scrollState.animateScrollTo(0)
    }

    BackHandler {
        onClose()
    }

    Box(modifier = modifier.fillMaxSize()) {
        GamePastelBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GamePastelHeader(
                title = "Listen & Choose",
                subtitle = "Interactive Learning Challenge",
                leadingEmoji = "🎧",
                onBack = onClose,
                backTestTag = "close_game_button",
                modifier = Modifier.testTag("listen_choose_header_card")
            )

            if (current == null || sessionChallenges.isEmpty()) {
                GamePastelCard(
                    contentPadding = PaddingValues(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = Color(0xFF7C3AED),
                            modifier = Modifier.size(42.dp)
                        )
                        Text(
                            text = "No listening drills available yet",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = GamePastelColors.InkDark
                        )
                        Text(
                            text = "Teachers can add Listen & Choose drills from the Teacher Panel.",
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp,
                            color = GamePastelColors.InkMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                val shuffledOptions = remember(roundNumber, current.id) {
                    current.options.mapIndexed { originalIndex, text -> originalIndex to text }.shuffled()
                }
                var selectedOption by remember(roundNumber, current.id) { mutableStateOf<Int?>(null) }
                var isVerified by remember(roundNumber, current.id) { mutableStateOf<Boolean?>(null) }
                var missingSelectionWarning by remember(roundNumber, current.id) { mutableStateOf(false) }
                var hasAwarded by remember(roundNumber, current.id) { mutableStateOf(false) }
                var isSlowSpeed by remember { mutableStateOf(true) }
                var showSpeedMenu by remember { mutableStateOf(false) }
                var isWaveformPlaying by remember(roundNumber, current.id) { mutableStateOf(false) }

                LaunchedEffect(isWaveformPlaying) {
                    if (isWaveformPlaying) {
                        delay(2600L)
                        isWaveformPlaying = false
                    }
                }

                GamePastelCard(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("listen_choose_main_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Drill Title Pill + Counter Pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GamePastelBadge(
                                text = "Listening Drill",
                                fontSize = 12.sp,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.TrackChanges,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            )

                            GamePastelBadge(
                                text = "${safeIndex + 1} / ${sessionChallenges.size}",
                                brush = GamePastelColors.SecondaryBtnBrush
                            )
                        }

                        // Soft Lavender Audio Waveform Player Strip
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFFF3E8FF),
                            border = BorderStroke(1.3.dp, Color(0xFFD8B4FE)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Glossy Circular Play Button
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .shadow(
                                            elevation = 6.dp,
                                            shape = CircleShape,
                                            ambientColor = Color(0xFF7C3AED).copy(alpha = 0.4f),
                                            spotColor = Color(0xFF7C3AED).copy(alpha = 0.4f)
                                        )
                                        .clip(CircleShape)
                                        .background(GamePastelColors.PrimaryBtnBrush)
                                        .border(1.6.dp, Color.White, CircleShape)
                                        .clickable {
                                            isWaveformPlaying = true
                                            viewModel.speakAudio(current.audioScript, slow = isSlowSpeed)
                                        }
                                        .testTag("listen_choose_play_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play Audio",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }

                                val barHeights = remember {
                                    listOf(
                                        0.28f, 0.45f, 0.35f, 0.68f, 0.50f,
                                        0.85f, 0.96f, 0.60f, 0.92f, 0.72f,
                                        0.84f, 0.52f, 0.75f, 0.42f, 0.56f,
                                        0.30f, 0.24f
                                    )
                                }
                                Canvas(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    val barCount = barHeights.size
                                    val barWidth = (size.width / (barCount * 1.9f)).coerceIn(2.dp.toPx(), 4.5.dp.toPx())
                                    val totalBarsWidth = barCount * barWidth
                                    val gap = ((size.width - totalBarsWidth) / maxOf(1, barCount - 1)).coerceAtLeast(2.dp.toPx())
                                    val brush = Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF8B5CF6),
                                            Color(0xFFD946EF),
                                            Color(0xFF6D28D9),
                                            Color(0xFF5B3AF5)
                                        )
                                    )
                                    barHeights.forEachIndexed { idx, factor ->
                                        val activeBoost = if (isWaveformPlaying && idx % 2 == 0) 1.0f else if (isWaveformPlaying) 0.85f else 1.0f
                                        val h = (size.height * factor * activeBoost).coerceIn(4.dp.toPx(), size.height)
                                        val x = idx * (barWidth + gap)
                                        val y = (size.height - h) / 2f
                                        drawRoundRect(
                                            brush = brush,
                                            topLeft = Offset(x, y),
                                            size = Size(barWidth, h),
                                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                                            alpha = if (idx >= barCount - 2) 0.45f else 0.95f
                                        )
                                    }
                                }

                                // Speed Selector Pill (0.75x / 1.0x)
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.White,
                                        border = BorderStroke(1.2.dp, Color(0xFFC4B5FD)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(50))
                                            .clickable { showSpeedMenu = true }
                                            .testTag("listen_choose_speed_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Speed,
                                                contentDescription = "Playback Speed",
                                                tint = Color(0xFF7C3AED),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = if (isSlowSpeed) "0.75x" else "1.0x",
                                                color = GamePastelColors.InkDark,
                                                fontFamily = BodyFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.5.sp
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = null,
                                                tint = GamePastelColors.InkMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showSpeedMenu,
                                        onDismissRequest = { showSpeedMenu = false },
                                        modifier = Modifier.background(Color.White)
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "0.75x (Slow)",
                                                    color = GamePastelColors.InkDark,
                                                    fontWeight = if (isSlowSpeed) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                isSlowSpeed = true
                                                showSpeedMenu = false
                                                isWaveformPlaying = true
                                                viewModel.speakAudio(current.audioScript, slow = true)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "1.0x (Normal)",
                                                    color = GamePastelColors.InkDark,
                                                    fontWeight = if (!isSlowSpeed) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                isSlowSpeed = false
                                                showSpeedMenu = false
                                                isWaveformPlaying = true
                                                viewModel.speakAudio(current.audioScript, slow = false)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Question Row with Purple "?" Badge
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GamePastelColors.PillPurpleBrush)
                                    .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Help,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Text(
                                text = current.question,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.5.sp,
                                lineHeight = 22.sp,
                                color = GamePastelColors.InkDark,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Multiple Choice Option Pills (detached light frosted cards)
                        shuffledOptions.forEachIndexed { displayIdx, (originalIndex, opt) ->
                            val isSelected = selectedOption == originalIndex
                            val isCorrectAnswer = originalIndex == current.correctIndex
                            val verifiedState = isVerified

                            val pillBgColor = when {
                                verifiedState != null && isCorrectAnswer -> GamePastelColors.SuccessBg
                                verifiedState == false && isSelected && !isCorrectAnswer -> GamePastelColors.ErrorBg
                                isSelected -> Color(0xFFEDE9FE)
                                else -> Color.White.copy(alpha = 0.92f)
                            }

                            val pillBorderColor = when {
                                verifiedState != null && isCorrectAnswer -> GamePastelColors.SuccessBorder
                                verifiedState == false && isSelected && !isCorrectAnswer -> GamePastelColors.ErrorBorder
                                isSelected -> Color(0xFF7C3AED)
                                else -> Color(0xFFD8B4FE)
                            }

                            val textColor = when {
                                verifiedState != null && isCorrectAnswer -> GamePastelColors.SuccessInk
                                verifiedState == false && isSelected && !isCorrectAnswer -> GamePastelColors.ErrorInk
                                else -> GamePastelColors.InkDark
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = pillBgColor,
                                shadowElevation = if (isSelected) 4.dp else 2.dp,
                                border = BorderStroke(if (isSelected || verifiedState != null) 1.7.dp else 1.2.dp, pillBorderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = verifiedState != true) {
                                        selectedOption = originalIndex
                                        missingSelectionWarning = false
                                        if (verifiedState == false) {
                                            isVerified = null
                                        }
                                    }
                                    .testTag("listen_choose_option_$displayIdx")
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
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    verifiedState != null && isCorrectAnswer -> GamePastelColors.SuccessBorder
                                                    verifiedState == false && isSelected -> GamePastelColors.ErrorBorder
                                                    isSelected -> Color(0xFF7C3AED)
                                                    else -> Color(0xFFF3E8FF)
                                                }
                                            )
                                            .border(
                                                width = 1.6.dp,
                                                color = when {
                                                    verifiedState != null && isCorrectAnswer -> GamePastelColors.SuccessBorder
                                                    verifiedState == false && isSelected -> GamePastelColors.ErrorBorder
                                                    isSelected -> Color(0xFF6D28D9)
                                                    else -> Color(0xFFA78BFA)
                                                },
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected || (verifiedState != null && isCorrectAnswer)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                            )
                                        }
                                    }

                                    Text(
                                        text = opt,
                                        fontFamily = BodyFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = textColor,
                                        modifier = Modifier.weight(1f)
                                    )

                                    when {
                                        verifiedState != null && isCorrectAnswer -> {
                                            Text(
                                                text = "✓ Correct",
                                                color = GamePastelColors.SuccessInk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                        verifiedState == false && isSelected && !isCorrectAnswer -> {
                                            Text(
                                                text = "✗ Retry",
                                                color = GamePastelColors.ErrorInk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                        else -> {
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = Color(0xFF7C3AED),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Action Buttons Row (Clear All + Verify Answer)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            GamePastelSecondaryButton(
                                onClick = {
                                    selectedOption = null
                                    isVerified = null
                                    missingSelectionWarning = false
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("listen_choose_clear_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Clear All",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            }

                            GamePastelPrimaryButton(
                                onClick = {
                                    val picked = selectedOption
                                    if (picked == null) {
                                        missingSelectionWarning = true
                                        return@GamePastelPrimaryButton
                                    }
                                    missingSelectionWarning = false
                                    val correct = picked == current.correctIndex
                                    isVerified = correct
                                    if (correct) {
                                        correctQuestionIds = correctQuestionIds + current.id
                                        if (!hasAwarded) {
                                            hasAwarded = true
                                            viewModel.rewardGameWin(current.xpReward, current.coinReward)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1.25f)
                                    .testTag("listen_choose_verify_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Verify Answer",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            }
                        }

                        if (missingSelectionWarning) {
                            Text(
                                text = "Select one answer option above before verifying.",
                                color = Color(0xFFB45309),
                                fontFamily = BodyFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        isVerified?.let { correct ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (correct) GamePastelColors.SuccessBg else GamePastelColors.ErrorBg,
                                border = BorderStroke(
                                    1.2.dp,
                                    if (correct) GamePastelColors.SuccessBorder else GamePastelColors.ErrorBorder
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (correct) {
                                        "🎉 Great listening! You earned +${current.xpReward} XP & +${current.coinReward} Coins."
                                    } else {
                                        "❌ Not quite right. Tap another option or Clear All to try again!"
                                    },
                                    color = if (correct) GamePastelColors.SuccessInk else GamePastelColors.ErrorInk,
                                    fontFamily = BodyFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }

                        if (isVerified != null) {
                            val isLastQuestion = safeIndex >= sessionChallenges.lastIndex
                            if (isLastQuestion) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xFFFFFBEB),
                                    border = BorderStroke(1.4.dp, Color(0xFFF59E0B)),
                                    modifier = Modifier.fillMaxWidth()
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
                                            fontSize = 15.5.sp,
                                            color = Color(0xFFB45309)
                                        )
                                        Text(
                                            text = if (challenges.size > sessionChallenges.size) {
                                                "Score: ${correctQuestionIds.size}/${sessionChallenges.size} correct! Tap Play Again for a fresh set."
                                            } else {
                                                "Score: ${correctQuestionIds.size}/${sessionChallenges.size} correct! Tap Play Again for a reshuffled round."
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
                                                    .weight(1.25f)
                                                    .testTag("listen_choose_play_again_btn")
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
                                                    fontSize = 14.sp,
                                                    color = Color.White
                                                )
                                            }

                                            GamePastelSecondaryButton(
                                                onClick = { onClose() },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("listen_choose_done_btn")
                                            ) {
                                                Text(
                                                    text = "Done",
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
                                GamePastelPrimaryButton(
                                    onClick = {
                                        challengeIndex = (safeIndex + 1) % sessionChallenges.size
                                        selectedOption = null
                                        isVerified = null
                                        missingSelectionWarning = false
                                        hasAwarded = false
                                    },
                                    brush = Brush.horizontalGradient(listOf(Color(0xFF10B981), Color(0xFF059669))),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("listen_choose_next_btn")
                                ) {
                                    Text(
                                        text = "Next Question",
                                        fontFamily = DisplayFontFamily,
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
    }
}

// =========================================================================
// 5. PRONUNCIATION BATTLE GAME - Evaluates & rewards speech with score reset
// =========================================================================
private const val PRONUNCIATION_BATTLE_ROUND_SIZE = 10

private object PronunciationBattleRoundHistory {
    private var seenIds: Set<String> = emptySet()
    private var lastRoundIds: List<String> = emptyList()

    fun nextRoundIds(
        pool: List<PronunciationBattleChallenge>,
        roundSize: Int = PRONUNCIATION_BATTLE_ROUND_SIZE
    ): List<String> {
        if (pool.isEmpty()) return emptyList()
        val targetCount = minOf(roundSize, pool.size)
        val lastRoundSet = lastRoundIds.toSet()
        val lastFirstId = lastRoundIds.firstOrNull()

        val unseen = pool.filterNot { it.id in seenIds }.shuffled()
        val selected = if (unseen.size >= targetCount) {
            val picked = unseen.take(targetCount)
            seenIds = seenIds + picked.map { it.id }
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
            seenIds = combined.map { it.id }.toSet()
            combined.toList()
        }

        val ids = selected.map { it.id }
        lastRoundIds = ids
        return ids
    }
}

@Composable
fun PronunciationBattleGame(
    viewModel: MainViewModel,
    onClose: () -> Unit = {},
    parentScrollState: ScrollState? = null
) {
    val allChallenges by viewModel.pronunciationBattleChallenges.collectAsState()
    val challengeById = remember(allChallenges) { allChallenges.associateBy { it.id } }

    var roundNumber by remember { mutableIntStateOf(0) }
    var sessionIds by remember(roundNumber) {
        mutableStateOf(
            PronunciationBattleRoundHistory.nextRoundIds(
                pool = allChallenges,
                roundSize = PRONUNCIATION_BATTLE_ROUND_SIZE
            )
        )
    }

    LaunchedEffect(roundNumber, allChallenges) {
        if (allChallenges.isEmpty()) return@LaunchedEffect
        val validIds = sessionIds.filter { it in challengeById }
        val targetCount = minOf(PRONUNCIATION_BATTLE_ROUND_SIZE, allChallenges.size)
        if (validIds.isEmpty()) {
            sessionIds = PronunciationBattleRoundHistory.nextRoundIds(
                pool = allChallenges,
                roundSize = PRONUNCIATION_BATTLE_ROUND_SIZE
            )
        } else if (validIds.size < targetCount) {
            val existingSet = validIds.toSet()
            val extras = allChallenges
                .filterNot { it.id in existingSet }
                .shuffled()
                .take(targetCount - validIds.size)
                .map { it.id }
            if (extras.isNotEmpty()) {
                sessionIds = validIds + extras
            }
        }
    }

    val sessionChallenges = remember(sessionIds, challengeById, allChallenges) {
        val resolved = sessionIds.mapNotNull { challengeById[it] }
        if (resolved.isNotEmpty()) resolved else allChallenges.take(PRONUNCIATION_BATTLE_ROUND_SIZE)
    }

    var challengeIndex by remember(roundNumber) { mutableIntStateOf(0) }
    var isRoundCompleted by remember(roundNumber) { mutableStateOf(false) }
    var wonBattleIds by remember(roundNumber) { mutableStateOf(setOf<String>()) }
    var earnedXpTotal by remember(roundNumber) { mutableIntStateOf(0) }
    var earnedCoinsTotal by remember(roundNumber) { mutableIntStateOf(0) }
    var roundBonusAwarded by remember(roundNumber) { mutableStateOf(false) }

    val safeIndex = if (sessionChallenges.isNotEmpty()) challengeIndex.coerceIn(0, sessionChallenges.lastIndex) else 0
    val current = sessionChallenges.getOrNull(safeIndex) ?: return

    val context = LocalContext.current
    val speechState by viewModel.speechManager.speechState.collectAsState()
    val partialText by viewModel.speechManager.partialText.collectAsState()
    val isListening = speechState is com.example.service.SpeechState.Listening
    val isAiEvaluating by viewModel.isAiEvaluating.collectAsState()
    val isProcessing = speechState is com.example.service.SpeechState.Processing || isAiEvaluating
    val evaluation by viewModel.lastEvaluation.collectAsState()
    var hasAwarded by remember(roundNumber, current.id) { mutableStateOf(false) }
    val resultBringIntoViewRequester = remember { BringIntoViewRequester() }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startSpeakingPractice()
        } else {
            Toast.makeText(context, "Microphone permission is required to speak", Toast.LENGTH_SHORT).show()
        }
    }

    // Keep ViewModel aligned with the active battle challenge sentence
    LaunchedEffect(current.id, isRoundCompleted) {
        if (!isRoundCompleted) {
            viewModel.setActivePronunciationBattleTarget(current.challengeSentence)
        } else {
            viewModel.setActivePronunciationBattleTarget(null)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.setActivePronunciationBattleTarget(null)
            viewModel.speechManager.cancel()
        }
    }

    // Award per-battle reward when evaluation meets passing score
    LaunchedEffect(evaluation, roundNumber, current.id, isRoundCompleted) {
        val eval = evaluation
        if (eval != null &&
            eval.expectedText == current.challengeSentence &&
            eval.pronunciationScore >= current.passingScore &&
            !hasAwarded &&
            !isRoundCompleted
        ) {
            hasAwarded = true
            wonBattleIds = wonBattleIds + current.id
            earnedXpTotal += current.xpReward
            earnedCoinsTotal += current.coinReward
            viewModel.rewardGameWin(current.xpReward, current.coinReward)
        }
    }

    // Award round completion bonus when finishing the round with at least 1 win
    LaunchedEffect(isRoundCompleted) {
        if (isRoundCompleted && wonBattleIds.isNotEmpty() && !roundBonusAwarded) {
            roundBonusAwarded = true
            earnedXpTotal += 50
            earnedCoinsTotal += 15
            viewModel.rewardGameWin(50, 15)
        }
    }

    // Auto-scroll evaluation / error card into view so student never misses the result below the fold
    LaunchedEffect(evaluation, speechState, isAiEvaluating) {
        if (evaluation != null || speechState is com.example.service.SpeechState.Error || isProcessing) {
            kotlinx.coroutines.delay(90)
            resultBringIntoViewRequester.bringIntoView()
            parentScrollState?.let { sc ->
                if (sc.maxValue > 0 && evaluation != null) {
                    sc.animateScrollTo(sc.maxValue)
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // -------------------------------------------------------------
        // TOP HERO BANNER CARD (Frosted Pastel Glass with Speakly Mascot & Back/Close)
        // -------------------------------------------------------------
        GamePastelCard(
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Top Right Circular Close Button (48.dp touch target)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(GamePastelColors.SecondaryBtnBrush)
                            .border(1.3.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Game",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 36.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Column: Crest, Title, Pill
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // Shield Crest & Soundwave Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(GamePastelColors.PrimaryBtnBrush)
                                    .border(1.2.dp, Color.White, RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("⚔️", fontSize = 16.sp)
                            }

                            GamePastelBadge(
                                text = "Voice Duel",
                                fontSize = 10.5.sp,
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = GamePastelColors.GoldStar,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            )
                        }

                        // Title
                        Text(
                            text = "Pronunciation",
                            fontFamily = DisplayFontFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = GamePastelColors.InkDark
                        )

                        // Radiant Purple-Magenta "Battle"
                        Text(
                            text = "Battle Arena",
                            fontFamily = DisplayFontFamily,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF9333EA)
                        )

                        // Capsule Badge
                        GamePastelBadge(
                            text = "Interactive Learning Challenge",
                            fontSize = 10.5.sp
                        )
                    }

                    // Right Mascot (Speakly Owl)
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White)
                            .border(2.dp, Color.White, RoundedCornerShape(20.dp))
                            .shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(20.dp),
                                ambientColor = GamePastelColors.CardShadow,
                                spotColor = GamePastelColors.CardShadow
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.app_logo),
                            contentDescription = "Speakly Mascot",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(18.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // MAIN ARENA CARD (Frosted Glass + Concentric Radiant Mic Orb)
        // -------------------------------------------------------------
        GamePastelCard(
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Arena Header Row: Shield + Title + Step Counter Pill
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
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFF3E8FF))
                                .border(1.3.dp, Color(0xFFD8B4FE), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("⚔️", fontSize = 16.sp)
                        }
                        Text(
                            text = "Battle Progress",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = GamePastelColors.InkDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    GamePastelBadge(
                        text = if (isRoundCompleted) {
                            "${sessionChallenges.size} / ${sessionChallenges.size}"
                        } else {
                            "${safeIndex + 1} / ${sessionChallenges.size}"
                        },
                        fontSize = 12.sp
                    )
                }

                // Live Battle Score & Reward Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = GamePastelColors.SuccessBg,
                        border = BorderStroke(1.2.dp, GamePastelColors.SuccessBorder)
                    ) {
                        Text(
                            text = "🏆 ${wonBattleIds.size} Won",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = GamePastelColors.SuccessInk,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.2.dp, Color(0xFFF59E0B)),
                        modifier = Modifier.testTag("pb_reward_counter")
                    ) {
                        Text(
                            text = "✨ +$earnedXpTotal XP • 🪙 +$earnedCoinsTotal Coins",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                if (isRoundCompleted) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.8.dp, Color(0xFFF59E0B)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pb_round_completed_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("🏆", fontSize = 50.sp)
                            Text(
                                text = "Battle Round Completed!",
                                fontFamily = DisplayFontFamily,
                                color = GamePastelColors.InkDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${wonBattleIds.size} of ${sessionChallenges.size} Battles Won",
                                fontFamily = BodyFontFamily,
                                color = GamePastelColors.SuccessInk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = GamePastelColors.SuccessBg,
                                border = BorderStroke(1.2.dp, GamePastelColors.SuccessBorder)
                            ) {
                                Text(
                                    text = if (wonBattleIds.isNotEmpty()) {
                                        "🎁 Total Earned: +$earnedXpTotal XP • +$earnedCoinsTotal Coins (incl. +50 XP Bonus!)"
                                    } else {
                                        "Speak at least ${current.passingScore}%+ on battles to earn +${current.xpReward} XP & +${current.coinReward} Coins per win!"
                                    },
                                    fontFamily = BodyFontFamily,
                                    color = GamePastelColors.SuccessInk,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                            Text(
                                text = if (allChallenges.size > sessionChallenges.size) {
                                    "You finished all ${sessionChallenges.size} pronunciation battles! Tap Play Again for a brand-new set."
                                } else {
                                    "You finished all ${sessionChallenges.size} pronunciation battles! Tap Play Again for a reshuffled round."
                                },
                                fontFamily = BodyFontFamily,
                                color = GamePastelColors.InkMuted,
                                fontSize = 12.5.sp,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GamePastelSecondaryButton(
                                    onClick = {
                                        viewModel.clearEvaluation()
                                        onClose()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pb_exit_arena_btn")
                                ) {
                                    Text(
                                        text = "Exit Arena",
                                        fontFamily = DisplayFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    )
                                }

                                GamePastelPrimaryButton(
                                    onClick = {
                                        viewModel.clearEvaluation()
                                        roundNumber += 1
                                    },
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .testTag("pb_play_again_btn")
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
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Phoneme Focus & Passing Target Bar
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFFF3E8FF),
                        border = BorderStroke(1.2.dp, Color(0xFFD8B4FE)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left: Phoneme Focus
                            Row(
                                modifier = Modifier.weight(1.3f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = Color(0xFF7C3AED),
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "Phoneme Focus",
                                        fontFamily = BodyFontFamily,
                                        color = GamePastelColors.InkDark,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = current.targetPhonemeFocus,
                                        fontFamily = BodyFontFamily,
                                        color = GamePastelColors.InkMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Divider
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(32.dp)
                                    .background(Color(0xFFD8B4FE))
                            )

                            // Right: Passing Target
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.TrackChanges,
                                    contentDescription = null,
                                    tint = Color(0xFF9333EA),
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "Passing Target",
                                        fontFamily = BodyFontFamily,
                                        color = GamePastelColors.InkSoft,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = "${current.passingScore}%",
                                        fontFamily = DisplayFontFamily,
                                        color = GamePastelColors.SuccessInk,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        }
                    }

                    // Sentence Quote Box
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(
                            1.5.dp,
                            Brush.horizontalGradient(
                                listOf(Color(0xFFA855F7), Color(0xFFFF62D7))
                            )
                        ),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp)
                        ) {
                            Text(
                                text = "“",
                                color = Color(0xFFA855F7),
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset(x = 0.dp, y = (-12).dp)
                            )

                            Text(
                                text = "\"${current.challengeSentence}\"",
                                fontFamily = DisplayFontFamily,
                                color = GamePastelColors.InkDark,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                lineHeight = 25.sp,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 18.dp, vertical = 8.dp)
                            )

                            Text(
                                text = "”",
                                color = Color(0xFFA855F7),
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 0.dp, y = 12.dp)
                            )
                        }
                    }

                    // Listen to Native Guide (Flanked by violet soundwave bars)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Canvas(modifier = Modifier.width(34.dp).height(20.dp)) {
                            val barWidth = 2.5.dp.toPx()
                            val spacing = 3.dp.toPx()
                            val heights = listOf(0.4f, 0.75f, 1f, 0.6f, 0.9f, 0.45f)
                            heights.forEachIndexed { i, h ->
                                val x = i * (barWidth + spacing)
                                val barH = size.height * h
                                drawLine(
                                    color = Color(0xFF9333EA).copy(alpha = 0.65f),
                                    start = Offset(x, (size.height - barH) / 2f),
                                    end = Offset(x, (size.height + barH) / 2f),
                                    strokeWidth = barWidth,
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        GamePastelPrimaryButton(
                            onClick = { viewModel.speakAudio(current.challengeSentence) },
                            height = 48.dp,
                            contentPadding = PaddingValues(horizontal = 18.dp)
                        ) {
                            Icon(
                                Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Listen to Native Guide",
                                fontFamily = DisplayFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        Canvas(modifier = Modifier.width(34.dp).height(20.dp)) {
                            val barWidth = 2.5.dp.toPx()
                            val spacing = 3.dp.toPx()
                            val heights = listOf(0.45f, 0.9f, 0.6f, 1f, 0.75f, 0.4f)
                            heights.forEachIndexed { i, h ->
                                val x = i * (barWidth + spacing)
                                val barH = size.height * h
                                drawLine(
                                    color = Color(0xFF9333EA).copy(alpha = 0.65f),
                                    start = Offset(x, (size.height - barH) / 2f),
                                    end = Offset(x, (size.height + barH) / 2f),
                                    strokeWidth = barWidth,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Concentric Radiant Microphone Orb
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            // Left sound ripples
                            Canvas(modifier = Modifier.width(28.dp).height(50.dp)) {
                                drawArc(
                                    color = Color(0xFFB337F2).copy(alpha = 0.55f),
                                    startAngle = 120f,
                                    sweepAngle = 120f,
                                    useCenter = false,
                                    style = Stroke(width = 2.2.dp.toPx())
                                )
                                drawArc(
                                    color = Color(0xFFFF62D7).copy(alpha = 0.45f),
                                    startAngle = 130f,
                                    sweepAngle = 100f,
                                    useCenter = false,
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                            }

                            Spacer(Modifier.width(10.dp))

                            // 3-Tier Concentric Circle Orb
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF3E8FF),
                                border = BorderStroke(
                                    3.dp,
                                    Brush.sweepGradient(
                                        listOf(
                                            Color(0xFFFF62D7),
                                            Color(0xFFB337F2),
                                            Color(0xFF5B3AF5),
                                            Color(0xFFA855F7),
                                            Color(0xFFFF62D7)
                                        )
                                    )
                                ),
                                shadowElevation = 8.dp,
                                modifier = Modifier.size(110.dp)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Middle Circle
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White,
                                        border = BorderStroke(1.2.dp, Color(0xFFD8B4FE)),
                                        modifier = Modifier.size(86.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            // Inner Clickable Orb
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.Transparent,
                                                shadowElevation = 6.dp,
                                                modifier = Modifier
                                                    .size(66.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.verticalGradient(
                                                            if (isListening) {
                                                                listOf(
                                                                    Color(0xFFFF416C),
                                                                    Color(0xFFEF4444),
                                                                    Color(0xFFB91C1C)
                                                                )
                                                            } else {
                                                                GamePastelColors.PrimaryBtnColors
                                                            }
                                                        ),
                                                        CircleShape
                                                    )
                                                    .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                                                    .clickable {
                                                        if (isListening) {
                                                            viewModel.stopSpeakingPractice()
                                                        } else {
                                                            val hasPerm = ContextCompat.checkSelfPermission(
                                                                context,
                                                                Manifest.permission.RECORD_AUDIO
                                                            ) == PackageManager.PERMISSION_GRANTED
                                                            if (hasPerm) {
                                                                viewModel.startSpeakingPractice()
                                                            } else {
                                                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                            }
                                                        }
                                                    }
                                                    .testTag("pb_mic_button")
                                            ) {
                                                Box(
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                                        contentDescription = "Microphone",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(30.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.width(10.dp))

                            // Right sound ripples
                            Canvas(modifier = Modifier.width(28.dp).height(50.dp)) {
                                drawArc(
                                    color = Color(0xFFB337F2).copy(alpha = 0.55f),
                                    startAngle = -60f,
                                    sweepAngle = 120f,
                                    useCenter = false,
                                    style = Stroke(width = 2.2.dp.toPx())
                                )
                                drawArc(
                                    color = Color(0xFFFF62D7).copy(alpha = 0.45f),
                                    startAngle = -50f,
                                    sweepAngle = 100f,
                                    useCenter = false,
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                            }
                        }

                        // Text prompt below orb
                        Text(
                            text = when {
                                isListening -> "Listening... Tap to Stop"
                                isProcessing -> "Analyzing Your Speech..."
                                speechState is com.example.service.SpeechState.Error -> "Tap to Retry Speaking"
                                evaluation != null -> "Tap to Speak Again"
                                else -> "Tap to Speak"
                            },
                            fontFamily = DisplayFontFamily,
                            color = if (isListening) GamePastelColors.ErrorInk else GamePastelColors.InkDark,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp
                        )

                        if (isListening && partialText.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFF3E8FF),
                                border = BorderStroke(1.2.dp, Color(0xFFA855F7))
                            ) {
                                Text(
                                    text = "🎙️ \"$partialText\"",
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.5.sp,
                                    color = GamePastelColors.InkDark,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Live Processing / Error / Diagnostic Result immediately below Tap to Speak
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(resultBringIntoViewRequester),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isProcessing) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFFF3E8FF),
                                    border = BorderStroke(1.2.dp, Color(0xFF9333EA)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pb_processing_card")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = Color(0xFF9333EA),
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Scoring battle pronunciation...",
                                            fontFamily = BodyFontFamily,
                                            color = GamePastelColors.InkDark,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            if (speechState is com.example.service.SpeechState.Error) {
                                val errMsg = (speechState as com.example.service.SpeechState.Error).message
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = GamePastelColors.ErrorBg,
                                    border = BorderStroke(1.2.dp, GamePastelColors.ErrorBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pb_error_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = GamePastelColors.ErrorInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = errMsg,
                                            fontFamily = BodyFontFamily,
                                            color = GamePastelColors.ErrorInk,
                                            fontSize = 12.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            evaluation?.let { eval ->
                                val passed = eval.pronunciationScore >= current.passingScore
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (passed) GamePastelColors.SuccessBg else Color(0xFFFFFBEB),
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (passed) GamePastelColors.SuccessBorder else Color(0xFFF59E0B)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pb_evaluation_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (passed) "🏆 Battle Won! Accuracy: ${eval.pronunciationScore}%" else "⚡ Score: ${eval.pronunciationScore}% (Need ${current.passingScore}%)",
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (passed) GamePastelColors.SuccessInk else Color(0xFF92400E),
                                            textAlign = TextAlign.Center
                                        )
                                        if (passed) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = Color(0xFFFFFBEB),
                                                border = BorderStroke(1.1.dp, Color(0xFFF59E0B))
                                            ) {
                                                Text(
                                                    text = "🎉 +${current.xpReward} XP • +${current.coinReward} Coins Earned!",
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF92400E),
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (eval.spokenText.isNotBlank()) {
                                            Text(
                                                text = "🎙️ You said: \"${eval.spokenText}\"",
                                                fontFamily = BodyFontFamily,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = GamePastelColors.InkDark,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        if (eval.phonemeAccuracy.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                eval.phonemeAccuracy.forEach { (word, matched) ->
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = if (matched) GamePastelColors.SuccessBg else GamePastelColors.ErrorBg,
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (matched) GamePastelColors.SuccessBorder else GamePastelColors.ErrorBorder
                                                        )
                                                    ) {
                                                        Text(
                                                            text = if (matched) "✓ $word" else "✕ $word",
                                                            fontFamily = BodyFontFamily,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (matched) GamePastelColors.SuccessInk else GamePastelColors.ErrorInk,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = eval.feedback,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 12.sp,
                                            color = GamePastelColors.InkMuted,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        // Test with Sample Voice pill (48.dp touch target)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    viewModel.simulateVoiceInput(current.challengeSentence)
                                }
                                .testTag("pb_sample_voice_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White,
                                border = BorderStroke(1.3.dp, Color(0xFFA855F7))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.VolumeUp,
                                        contentDescription = null,
                                        tint = Color(0xFF7C3AED),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Test with Sample Voice",
                                        fontFamily = BodyFontFamily,
                                        color = GamePastelColors.InkDark,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Next Battle Phrase / Finish Round Button
                    val isLastBattle = safeIndex >= sessionChallenges.lastIndex
                    val ctaBrush = if (isLastBattle) {
                        Brush.horizontalGradient(
                            listOf(Color(0xFF10B981), Color(0xFF059669), Color(0xFF0D9488))
                        )
                    } else {
                        GamePastelColors.PrimaryBtnBrush
                    }
                    GamePastelPrimaryButton(
                        onClick = {
                            viewModel.clearEvaluation()
                            hasAwarded = false
                            if (isLastBattle) {
                                isRoundCompleted = true
                            } else {
                                challengeIndex = safeIndex + 1
                            }
                        },
                        brush = ctaBrush,
                        height = 52.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pb_next_battle_btn")
                    ) {
                        Text(
                            text = if (isLastBattle) "Complete Battle Round" else "Next Battle Phrase",
                            fontFamily = DisplayFontFamily,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                        Spacer(Modifier.width(12.dp))
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isLastBattle) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = if (isLastBattle) Color(0xFF059669) else Color(0xFF7C3AED),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        VocabularyFooterAccent(modifier = Modifier.padding(top = 2.dp))
    }
}

// =========================================================================
// 6. FAST VOCABULARY GAME - Cosmic Challenge Selection + Timed Word Blitz
// =========================================================================
private data class FastVocabCardStyle(
    val gradientColors: List<Color>,
    val borderColor: Color,
    val pillGradient: List<Color>,
    val buttonGradient: List<Color>,
    val buttonBorderColor: Color,
    val themeKey: String
)

private fun resolveFastVocabCardStyle(pack: FastVocabularyPack, index: Int): FastVocabCardStyle {
    return when (pack.themeStyle.lowercase().trim()) {
        "easy" -> FastVocabCardStyle(
            gradientColors = listOf(Color(0xFF22C55E), Color(0xFF047857)),
            borderColor = Color(0xFF86EFAC),
            pillGradient = listOf(Color(0xFF16A34A), Color(0xFF065F46)),
            buttonGradient = listOf(Color(0xFF4ADE80), Color(0xFF15803D)),
            buttonBorderColor = Color(0xFFDCFCE7),
            themeKey = "easy"
        )
        "medium" -> FastVocabCardStyle(
            gradientColors = listOf(Color(0xFF2563EB), Color(0xFF1E3A8A)),
            borderColor = Color(0xFF93C5FD),
            pillGradient = listOf(Color(0xFF2563EB), Color(0xFF1E40AF)),
            buttonGradient = listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8)),
            buttonBorderColor = Color(0xFFDBEAFE),
            themeKey = "medium"
        )
        "hard" -> FastVocabCardStyle(
            gradientColors = listOf(Color(0xFFA855F7), Color(0xFF6B21A8)),
            borderColor = Color(0xFFE9D5FF),
            pillGradient = listOf(Color(0xFF9333EA), Color(0xFF581C87)),
            buttonGradient = listOf(Color(0xFFE879F9), Color(0xFF7E22CE)),
            buttonBorderColor = Color(0xFFFAE8FF),
            themeKey = "hard"
        )
        "mixed" -> FastVocabCardStyle(
            gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFC2410C)),
            borderColor = Color(0xFFFDE68A),
            pillGradient = listOf(Color(0xFFD97706), Color(0xFF9A3412)),
            buttonGradient = listOf(Color(0xFFFBBF24), Color(0xFFEA580C)),
            buttonBorderColor = Color(0xFFFEF3C7),
            themeKey = "mixed"
        )
        else -> when (index % 4) {
            0 -> FastVocabCardStyle(
                gradientColors = listOf(Color(0xFF22C55E), Color(0xFF047857)),
                borderColor = Color(0xFF86EFAC),
                pillGradient = listOf(Color(0xFF16A34A), Color(0xFF065F46)),
                buttonGradient = listOf(Color(0xFF4ADE80), Color(0xFF15803D)),
                buttonBorderColor = Color(0xFFDCFCE7),
                themeKey = "easy"
            )
            1 -> FastVocabCardStyle(
                gradientColors = listOf(Color(0xFF2563EB), Color(0xFF1E3A8A)),
                borderColor = Color(0xFF93C5FD),
                pillGradient = listOf(Color(0xFF2563EB), Color(0xFF1E40AF)),
                buttonGradient = listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8)),
                buttonBorderColor = Color(0xFFDBEAFE),
                themeKey = "medium"
            )
            2 -> FastVocabCardStyle(
                gradientColors = listOf(Color(0xFFA855F7), Color(0xFF6B21A8)),
                borderColor = Color(0xFFE9D5FF),
                pillGradient = listOf(Color(0xFF9333EA), Color(0xFF581C87)),
                buttonGradient = listOf(Color(0xFFE879F9), Color(0xFF7E22CE)),
                buttonBorderColor = Color(0xFFFAE8FF),
                themeKey = "hard"
            )
            else -> FastVocabCardStyle(
                gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFC2410C)),
                borderColor = Color(0xFFFDE68A),
                pillGradient = listOf(Color(0xFFD97706), Color(0xFF9A3412)),
                buttonGradient = listOf(Color(0xFFFBBF24), Color(0xFFEA580C)),
                buttonBorderColor = Color(0xFFFEF3C7),
                themeKey = "mixed"
            )
        }
    }
}

@Composable
private fun FastVocabThemeIllustration(themeKey: String, modifier: Modifier = Modifier) {
    when (themeKey) {
        "easy" -> {
            // Glossy Red Apple with Green Leaf
            Canvas(modifier = modifier) {
                val w = size.width
                val h = size.height

                // Stem
                drawLine(
                    color = Color(0xFF78350F),
                    start = Offset(w * 0.50f, h * 0.28f),
                    end = Offset(w * 0.56f, h * 0.12f),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Green leaf
                val leaf = Path().apply {
                    moveTo(w * 0.52f, h * 0.24f)
                    cubicTo(w * 0.62f, h * 0.08f, w * 0.84f, h * 0.14f, w * 0.78f, h * 0.28f)
                    cubicTo(w * 0.70f, h * 0.34f, w * 0.58f, h * 0.30f, w * 0.52f, h * 0.24f)
                    close()
                }
                drawPath(leaf, Brush.linearGradient(listOf(Color(0xFF86EFAC), Color(0xFF16A34A))))

                // Apple left & right lobes
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFF6B6B), Color(0xFFDC2626), Color(0xFF991B1B)),
                        center = Offset(w * 0.38f, h * 0.45f),
                        radius = w * 0.42f
                    ),
                    radius = w * 0.26f,
                    center = Offset(w * 0.37f, h * 0.54f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFEF4444), Color(0xFFB91C1C)),
                        center = Offset(w * 0.58f, h * 0.48f),
                        radius = w * 0.40f
                    ),
                    radius = w * 0.26f,
                    center = Offset(w * 0.63f, h * 0.54f)
                )
                drawOval(
                    brush = Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFF991B1B))),
                    topLeft = Offset(w * 0.20f, h * 0.36f),
                    size = Size(w * 0.60f, h * 0.52f)
                )
                // Specular highlight
                drawOval(
                    color = Color.White.copy(alpha = 0.55f),
                    topLeft = Offset(w * 0.24f, h * 0.40f),
                    size = Size(w * 0.14f, h * 0.22f)
                )
            }
        }
        "medium" -> {
            // Open Book with "ABC"
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Gold cover
                    drawRoundRect(
                        color = Color(0xFFF59E0B),
                        topLeft = Offset(w * 0.06f, h * 0.28f),
                        size = Size(w * 0.88f, h * 0.54f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )

                    val leftPage = Path().apply {
                        moveTo(w * 0.11f, h * 0.24f)
                        cubicTo(w * 0.24f, h * 0.18f, w * 0.40f, h * 0.20f, w * 0.50f, h * 0.29f)
                        lineTo(w * 0.50f, h * 0.76f)
                        cubicTo(w * 0.36f, h * 0.69f, w * 0.22f, h * 0.68f, w * 0.11f, h * 0.73f)
                        close()
                    }
                    drawPath(leftPage, Color(0xFFF8FAFC))

                    val rightPage = Path().apply {
                        moveTo(w * 0.50f, h * 0.29f)
                        cubicTo(w * 0.60f, h * 0.20f, w * 0.76f, h * 0.18f, w * 0.89f, h * 0.24f)
                        lineTo(w * 0.89f, h * 0.73f)
                        cubicTo(w * 0.78f, h * 0.68f, w * 0.64f, h * 0.69f, w * 0.50f, h * 0.76f)
                        close()
                    }
                    drawPath(rightPage, Color(0xFFE2E8F0))
                }
                Text(
                    text = "ABC",
                    color = Color(0xFF0284C7),
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    modifier = Modifier.offset(y = (-2).dp)
                )
            }
        }
        "hard" -> {
            // Golden Star Trophy with Laurel Wreath
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Laurel arcs
                    drawArc(
                        color = Color(0xFFFDE047),
                        startAngle = 125f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(w * 0.08f, h * 0.22f),
                        size = Size(w * 0.34f, h * 0.62f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFFFDE047),
                        startAngle = -55f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(w * 0.58f, h * 0.22f),
                        size = Size(w * 0.34f, h * 0.62f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Trophy pedestal
                    drawRoundRect(
                        color = Color(0xFFD97706),
                        topLeft = Offset(w * 0.34f, h * 0.78f),
                        size = Size(w * 0.32f, h * 0.12f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRect(
                        color = Color(0xFFF59E0B),
                        topLeft = Offset(w * 0.45f, h * 0.65f),
                        size = Size(w * 0.10f, h * 0.14f)
                    )
                    // Trophy cup
                    val cup = Path().apply {
                        moveTo(w * 0.26f, h * 0.22f)
                        lineTo(w * 0.74f, h * 0.22f)
                        cubicTo(w * 0.72f, h * 0.54f, w * 0.58f, h * 0.67f, w * 0.50f, h * 0.67f)
                        cubicTo(w * 0.42f, h * 0.67f, w * 0.28f, h * 0.54f, w * 0.26f, h * 0.22f)
                        close()
                    }
                    drawPath(cup, Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFF59E0B))))
                }
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = Color(0xFFB45309),
                    modifier = Modifier
                        .size(16.dp)
                        .offset(y = (-6).dp)
                )
            }
        }
        else -> {
            // Tilted A / B / C colored blocks
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFEF4444),
                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                    modifier = Modifier
                        .size(22.dp)
                        .offset(x = (-2).dp, y = (-11).dp)
                        .rotate(-6f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("A", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF2563EB),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier
                        .size(22.dp)
                        .offset(x = (-12).dp, y = 9.dp)
                        .rotate(8f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("B", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF16A34A),
                    border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                    modifier = Modifier
                        .size(22.dp)
                        .offset(x = 12.dp, y = 9.dp)
                        .rotate(-7f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("C", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun FastVocabBottomHorizonBook(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Glowing aura behind book
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFACC15).copy(alpha = 0.55f), Color(0xFF9333EA).copy(alpha = 0.25f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.62f),
                radius = w * 0.35f
            ),
            center = Offset(w * 0.5f, h * 0.62f),
            radius = w * 0.35f
        )

        // Purple decorative clouds/hills along horizon
        val hillLeft = Path().apply {
            moveTo(0f, h)
            cubicTo(w * 0.14f, h * 0.30f, w * 0.32f, h * 0.52f, w * 0.44f, h)
            close()
        }
        drawPath(hillLeft, Color(0xFF4C1D95).copy(alpha = 0.72f))

        val hillRight = Path().apply {
            moveTo(w * 0.56f, h)
            cubicTo(w * 0.68f, h * 0.52f, w * 0.86f, h * 0.30f, w, h)
            close()
        }
        drawPath(hillRight, Color(0xFF4C1D95).copy(alpha = 0.72f))

        // Left & right stylized purple leaves
        val leafLeft = Path().apply {
            moveTo(w * 0.03f, h * 0.96f)
            cubicTo(w * 0.01f, h * 0.42f, w * 0.12f, h * 0.18f, w * 0.15f, h * 0.52f)
            cubicTo(w * 0.15f, h * 0.78f, w * 0.09f, h * 0.92f, w * 0.03f, h * 0.96f)
            close()
        }
        drawPath(leafLeft, Color(0xFFA855F7).copy(alpha = 0.78f))

        val leafRight = Path().apply {
            moveTo(w * 0.97f, h * 0.96f)
            cubicTo(w * 0.99f, h * 0.42f, w * 0.88f, h * 0.18f, w * 0.85f, h * 0.52f)
            cubicTo(w * 0.85f, h * 0.78f, w * 0.91f, h * 0.92f, w * 0.97f, h * 0.96f)
            close()
        }
        drawPath(leafRight, Color(0xFFA855F7).copy(alpha = 0.78f))

        // Open Glowing Book in Center
        val cover = Path().apply {
            moveTo(w * 0.29f, h * 0.80f)
            lineTo(w * 0.50f, h * 0.94f)
            lineTo(w * 0.71f, h * 0.80f)
            lineTo(w * 0.68f, h * 0.64f)
            lineTo(w * 0.50f, h * 0.76f)
            lineTo(w * 0.32f, h * 0.64f)
            close()
        }
        drawPath(cover, Color(0xFF2563EB))

        val leftOpen = Path().apply {
            moveTo(w * 0.32f, h * 0.62f)
            cubicTo(w * 0.39f, h * 0.52f, w * 0.45f, h * 0.55f, w * 0.50f, h * 0.69f)
            lineTo(w * 0.50f, h * 0.88f)
            cubicTo(w * 0.43f, h * 0.78f, w * 0.37f, h * 0.76f, w * 0.30f, h * 0.78f)
            close()
        }
        drawPath(leftOpen, Color(0xFFF8FAFC))

        val rightOpen = Path().apply {
            moveTo(w * 0.50f, h * 0.69f)
            cubicTo(w * 0.55f, h * 0.55f, w * 0.61f, h * 0.52f, w * 0.68f, h * 0.62f)
            lineTo(w * 0.70f, h * 0.78f)
            cubicTo(w * 0.63f, h * 0.76f, w * 0.57f, h * 0.78f, w * 0.50f, h * 0.88f)
            close()
        }
        drawPath(rightOpen, Color(0xFFE2E8F0))
    }
}

@Composable
fun FastVocabularyGame(
    viewModel: MainViewModel,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val packs by viewModel.fastVocabularyPacks.collectAsState()
    val allChallenges by viewModel.fastVocabularyChallenges.collectAsState()
    val progress by viewModel.fastVocabularyProgress.collectAsState()
    val studentProfile by viewModel.studentProfile.collectAsState()

    var activePlayingPackId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(packs) {
        if (activePlayingPackId != null && packs.none { it.id == activePlayingPackId }) {
            activePlayingPackId = null
        }
    }

    BackHandler {
        if (activePlayingPackId != null) {
            activePlayingPackId = null
        } else {
            onClose()
        }
    }

    val activePack = remember(packs, activePlayingPackId) {
        packs.firstOrNull { it.id == activePlayingPackId }
    }

    Box(modifier = modifier.fillMaxSize()) {
        GamePastelBackdrop()

        if (activePack == null) {
            // =========================================================================
            // PAGE 1: FAST VOCABULARY CHALLENGE SELECTION
            // =========================================================================
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GamePastelHeader(
                    title = "Fast Vocabulary",
                    subtitle = "Think fast & boost your score",
                    leadingEmoji = "⚡",
                    onBack = onClose,
                    backTestTag = "fv_back_button",
                    trailing = {
                        GamePastelXpPill(xpText = "${studentProfile.xpPoints} XP")
                    }
                )

                // My Progress Summary Card
                val packIdsSet = remember(packs) { packs.map { it.id }.toSet() }
                val playedCount = progress.playedPackIds.count { it in packIdsSet }

                GamePastelCard(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fv_my_progress_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(Color(0xFFD8B4FE))
                            )
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "My Progress",
                                fontFamily = DisplayFontFamily,
                                color = GamePastelColors.InkDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(Color(0xFFD8B4FE))
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1.1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BarChart,
                                    contentDescription = "Challenges Played",
                                    tint = Color(0xFF2563EB),
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(
                                        text = "Played",
                                        fontFamily = BodyFontFamily,
                                        color = GamePastelColors.InkSoft,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$playedCount / ${packs.size}",
                                        fontFamily = DisplayFontFamily,
                                        color = GamePastelColors.InkDark,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 4.dp)
                                    .background(Color(0xFFD8B4FE))
                            )

                            Row(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "Total XP",
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(
                                        text = "Total XP",
                                        fontFamily = BodyFontFamily,
                                        color = GamePastelColors.InkSoft,
                                        fontSize = 10.5.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${progress.totalXpEarned}",
                                        fontFamily = DisplayFontFamily,
                                        color = GamePastelColors.InkDark,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 4.dp)
                                    .background(Color(0xFFD8B4FE))
                            )

                            Row(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .padding(start = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MilitaryTech,
                                    contentDescription = "Best Score",
                                    tint = Color(0xFF7C3AED),
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(
                                        text = "Best Score",
                                        fontFamily = BodyFontFamily,
                                        color = GamePastelColors.InkSoft,
                                        fontSize = 10.5.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${progress.bestScorePercent}%",
                                        fontFamily = DisplayFontFamily,
                                        color = GamePastelColors.InkDark,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Hero Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(26.dp),
                            ambientColor = GamePastelColors.CardShadow,
                            spotColor = GamePastelColors.CardShadow
                        )
                        .clip(RoundedCornerShape(26.dp))
                        .background(GamePastelColors.CardBgBrush)
                        .border(1.8.dp, Color.White, RoundedCornerShape(26.dp))
                        .testTag("fv_hero_banner")
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_grammar_challenge_hero),
                        contentDescription = "Fast Vocabulary Challenge Banner",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(0.58f)
                            .align(Alignment.CenterStart)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color.Transparent,
                                    0.34f to Color.Transparent,
                                    0.55f to Color(0xFFF3E8FF).copy(alpha = 0.94f),
                                    1.0f to Color(0xFFE9D3FF)
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(0.62f)
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp, top = 12.dp, bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .rotate(-2f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(GamePastelColors.PrimaryBtnBrush)
                                .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Fast Vocabulary",
                                    fontFamily = DisplayFontFamily,
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Challenge",
                                    fontFamily = DisplayFontFamily,
                                    color = GamePastelColors.GoldXp,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = "Think fast & test your\nvocabulary skills!",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GamePastelColors.InkDark,
                            textAlign = TextAlign.Center,
                            lineHeight = 15.sp
                        )
                    }
                }

                // 2-Column Grid of Challenge Packs
                if (packs.isEmpty()) {
                    GamePastelCard(
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("⚡", fontSize = 36.sp)
                            Text(
                                "No Fast Vocabulary Challenges Yet",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = GamePastelColors.InkDark
                            )
                            Text(
                                "Teachers can add vocabulary challenges and questions from the Teacher Panel.",
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                color = GamePastelColors.InkMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val rows = remember(packs) { packs.chunked(2) }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fv_challenge_packs_grid")
                    ) {
                        rows.forEachIndexed { rowIdx, rowPacks ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowPacks.forEachIndexed { colIdx, pack ->
                                    val absoluteIdx = rowIdx * 2 + colIdx
                                    val questionCount = allChallenges.count { it.packId == pack.id }
                                    val style = resolveFastVocabCardStyle(pack, absoluteIdx)

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(top = 12.dp)
                                            .testTag("fv_pack_card_${pack.id}")
                                    ) {
                                        GamePastelCard(
                                            cornerRadius = 24.dp,
                                            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 22.dp, bottom = 12.dp),
                                            onClick = { activePlayingPackId = pack.id },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    FastVocabThemeIllustration(
                                                        themeKey = style.themeKey,
                                                        modifier = Modifier.size(52.dp)
                                                    )
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Text(
                                                            text = "$questionCount ${if (questionCount == 1) "Q" else "Qs"}",
                                                            fontFamily = DisplayFontFamily,
                                                            color = GamePastelColors.InkDark,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontSize = 13.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Schedule,
                                                                contentDescription = null,
                                                                tint = Color(0xFF6D28D9),
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                            Text(
                                                                text = "${pack.durationSeconds}s",
                                                                fontFamily = BodyFontFamily,
                                                                color = GamePastelColors.InkMuted,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 11.5.sp
                                                            )
                                                        }
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Star,
                                                                contentDescription = null,
                                                                tint = Color(0xFFD97706),
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                            Text(
                                                                text = "+${pack.xpReward} XP",
                                                                fontFamily = BodyFontFamily,
                                                                color = Color(0xFFB45309),
                                                                fontWeight = FontWeight.ExtraBold,
                                                                fontSize = 11.5.sp
                                                            )
                                                        }
                                                    }
                                                }

                                                GamePastelPrimaryButton(
                                                    onClick = { activePlayingPackId = pack.id },
                                                    height = 48.dp,
                                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("fv_start_btn_${pack.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PlayArrow,
                                                        contentDescription = "Start ${pack.title}",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = "Start",
                                                        fontFamily = DisplayFontFamily,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 14.sp
                                                    )
                                                }
                                            }
                                        }

                                        // Overlapping Top Pill Header Tab
                                        GamePastelBadge(
                                            text = pack.title,
                                            fontSize = 12.5.sp,
                                            brush = Brush.verticalGradient(style.pillGradient),
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .offset(y = (-11).dp)
                                                .widthIn(max = 136.dp)
                                        )
                                    }
                                }
                                if (rowPacks.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                VocabularyFooterAccent(modifier = Modifier.fillMaxWidth())
            }
        } else {
            // =========================================================================
            // PAGE 2: TIMED BLITZ GAMEPLAY SCOPED TO SELECTED CHALLENGE PACK
            // =========================================================================
            val packQuestions = remember(allChallenges, activePack.id) {
                allChallenges.filter { it.packId == activePack.id }
            }
            val totalSeconds = activePack.durationSeconds.coerceAtLeast(15)

            var sessionRunId by remember(activePack.id) { mutableIntStateOf(0) }
            var timeLeft by remember(activePack.id, sessionRunId) { mutableIntStateOf(totalSeconds) }
            var currentIdx by remember(activePack.id, sessionRunId) { mutableIntStateOf(0) }
            var correctCount by remember(activePack.id, sessionRunId) { mutableIntStateOf(0) }
            var answeredCount by remember(activePack.id, sessionRunId) { mutableIntStateOf(0) }
            var streak by remember(activePack.id, sessionRunId) { mutableIntStateOf(0) }
            var maxStreak by remember(activePack.id, sessionRunId) { mutableIntStateOf(0) }
            var selectedOption by remember(activePack.id, sessionRunId) { mutableStateOf<Int?>(null) }
            var isFinished by remember(activePack.id, sessionRunId) { mutableStateOf(false) }
            var hasRecordedResult by remember(activePack.id, sessionRunId) { mutableStateOf(false) }

            LaunchedEffect(activePack.id, sessionRunId, isFinished, packQuestions.size) {
                if (packQuestions.isNotEmpty() && !isFinished) {
                    while (timeLeft > 0 && !isFinished) {
                        delay(1000)
                        if (!isFinished && timeLeft > 0) {
                            timeLeft--
                        }
                    }
                    if (timeLeft == 0 && !isFinished) {
                        isFinished = true
                    }
                }
            }

            LaunchedEffect(isFinished, activePack.id, sessionRunId) {
                if (isFinished && !hasRecordedResult && packQuestions.isNotEmpty()) {
                    hasRecordedResult = true
                    val accuracyPercent = (correctCount * 100) / packQuestions.size.coerceAtLeast(1)
                    val earnedXp = if (correctCount == 0) 0 else maxOf(10, (activePack.xpReward * accuracyPercent) / 100) + (maxStreak * 2)
                    val earnedCoins = maxOf(5, earnedXp / 4)
                    viewModel.recordFastVocabularyResult(
                        packId = activePack.id,
                        correctCount = correctCount,
                        totalCount = packQuestions.size,
                        xpAwarded = earnedXp
                    )
                    if (earnedXp > 0) {
                        viewModel.rewardGameWin(earnedXp, earnedCoins)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GamePastelHeader(
                    title = "${activePack.title} Blitz",
                    subtitle = "${packQuestions.size} ${if (packQuestions.size == 1) "Question" else "Questions"} • +${activePack.xpReward} XP",
                    leadingEmoji = "⚡",
                    onBack = { activePlayingPackId = null },
                    backTestTag = "fv_back_to_challenges_btn",
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (timeLeft <= 10 && !isFinished) Color(0xFFDC2626) else Color(0xFF4C1D95),
                            border = BorderStroke(1.3.dp, Color.White.copy(alpha = 0.8f)),
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = if (timeLeft <= 10 && !isFinished) Color.White else GamePastelColors.GoldStar,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${timeLeft}s",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                )

                if (packQuestions.isEmpty()) {
                    GamePastelCard(
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "⚡ No Questions in This Challenge",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = GamePastelColors.InkDark
                            )
                            Text(
                                "Ask your teacher to add questions to '${activePack.title}', or select another challenge.",
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                color = GamePastelColors.InkMuted,
                                textAlign = TextAlign.Center
                            )
                            GamePastelPrimaryButton(
                                onClick = { activePlayingPackId = null }
                            ) {
                                Text(
                                    "Choose Another Challenge",
                                    fontFamily = DisplayFontFamily,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else if (isFinished) {
                    val accuracy = (correctCount * 100) / packQuestions.size.coerceAtLeast(1)
                    val earnedXp = if (correctCount == 0) 0 else maxOf(10, (activePack.xpReward * accuracy) / 100) + (maxStreak * 2)

                    GamePastelCard(
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fv_challenge_completed_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("🏆", fontSize = 48.sp)
                            Text(
                                text = "${activePack.title} Challenge Complete!",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp,
                                color = GamePastelColors.InkDark,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "$correctCount / ${packQuestions.size} Correct ($accuracy% Accuracy) • Best Combo ${maxStreak}x",
                                fontFamily = BodyFontFamily,
                                fontSize = 13.sp,
                                color = GamePastelColors.InkMuted,
                                textAlign = TextAlign.Center
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = GamePastelColors.SuccessBg,
                                border = BorderStroke(1.2.dp, GamePastelColors.SuccessBorder)
                            ) {
                                Text(
                                    text = "⚡ Reward Earned: +$earnedXp XP",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GamePastelColors.SuccessInk,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            ) {
                                GamePastelPrimaryButton(
                                    onClick = { sessionRunId++ },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        "Play Again",
                                        fontFamily = DisplayFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                GamePastelSecondaryButton(
                                    onClick = { activePlayingPackId = null },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        "Other Challenges",
                                        fontFamily = DisplayFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val safeIdx = currentIdx.coerceIn(0, packQuestions.lastIndex)
                    val current = packQuestions[safeIdx]

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(GamePastelColors.TrackBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((timeLeft.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (timeLeft <= 10) {
                                        Brush.horizontalGradient(listOf(Color(0xFFEF4444), Color(0xFFF97316)))
                                    } else {
                                        Brush.horizontalGradient(GamePastelColors.TrackFillColors)
                                    }
                                )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Question ${safeIdx + 1} of ${packQuestions.size} • Score: $correctCount",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                        if (streak > 1) {
                            GamePastelBadge(
                                text = "🔥 ${streak}x Combo!",
                                brush = Brush.horizontalGradient(listOf(Color(0xFFF59E0B), Color(0xFFD97706)))
                            )
                        }
                    }

                    GamePastelCard(
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fv_question_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFFF3E8FF),
                                border = BorderStroke(1.3.dp, Color(0xFFD8B4FE)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "TARGET WORD",
                                            fontFamily = BodyFontFamily,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF6D28D9)
                                        )
                                        Text(
                                            text = current.word,
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 21.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = GamePastelColors.InkDark
                                        )
                                        Text(
                                            text = current.prompt,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 13.sp,
                                            color = GamePastelColors.InkMuted
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(GamePastelColors.PillPurpleBrush)
                                            .border(1.3.dp, Color.White, CircleShape)
                                            .clickable { viewModel.speakAudio(current.word) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VolumeUp,
                                            contentDescription = "Pronounce ${current.word}",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            val optionLetters = listOf("A", "B", "C", "D", "E")
                            current.options.forEachIndexed { idx, opt ->
                                val isSelected = selectedOption == idx
                                val isCorrect = idx == current.correctIndex
                                val hasAnswered = selectedOption != null

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = when {
                                        hasAnswered && isCorrect -> GamePastelColors.SuccessBg
                                        isSelected && !isCorrect -> GamePastelColors.ErrorBg
                                        else -> Color.White.copy(alpha = 0.92f)
                                    },
                                    shadowElevation = 2.dp,
                                    border = BorderStroke(
                                        1.3.dp,
                                        when {
                                            hasAnswered && isCorrect -> GamePastelColors.SuccessBorder
                                            isSelected && !isCorrect -> GamePastelColors.ErrorBorder
                                            else -> Color(0xFFD8B4FE)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(enabled = selectedOption == null) {
                                            selectedOption = idx
                                            answeredCount++
                                            if (isCorrect) {
                                                correctCount++
                                                streak++
                                                if (streak > maxStreak) maxStreak = streak
                                                viewModel.speakAudio(current.word)
                                            } else {
                                                streak = 0
                                            }
                                        }
                                        .testTag("fv_option_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = when {
                                                hasAnswered && isCorrect -> GamePastelColors.SuccessBorder
                                                isSelected && !isCorrect -> GamePastelColors.ErrorBorder
                                                else -> Color(0xFF6D28D9)
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = optionLetters.getOrElse(idx) { "${idx + 1}" },
                                                    fontFamily = DisplayFontFamily,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                        Text(
                                            text = opt,
                                            fontFamily = BodyFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = when {
                                                hasAnswered && isCorrect -> GamePastelColors.SuccessInk
                                                isSelected && !isCorrect -> GamePastelColors.ErrorInk
                                                else -> GamePastelColors.InkDark
                                            }
                                        )
                                    }
                                }
                            }

                            LaunchedEffect(selectedOption, currentIdx, activePack.id, sessionRunId) {
                                if (selectedOption != null) {
                                    delay(500)
                                    selectedOption = null
                                    if (currentIdx + 1 >= packQuestions.size) {
                                        isFinished = true
                                    } else {
                                        currentIdx++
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

// =========================================================================
// 7. GRAMMAR CHALLENGE GAME - Cosmic Challenge Selection + Pack Quiz
// =========================================================================
private data class GrammarChallengeCardStyle(
    val gradientColors: List<Color>,
    val borderColor: Color,
    val iconBoxColor: Color,
    val buttonGradient: List<Color>,
    val buttonBorderColor: Color,
    val themeKey: String
)

private fun resolveGrammarCardStyle(pack: GrammarChallengePack, index: Int): GrammarChallengeCardStyle {
    return when (pack.themeStyle.lowercase().trim()) {
        "tenses" -> GrammarChallengeCardStyle(
            gradientColors = listOf(Color(0xFF1E88F5), Color(0xFF064DA8)),
            borderColor = Color(0xFF60A5FA),
            iconBoxColor = Color(0xFF0A397A),
            buttonGradient = listOf(Color(0xFF38BDF8), Color(0xFF0284C7)),
            buttonBorderColor = Color(0xFFBAE6FD),
            themeKey = "tenses"
        )
        "narration" -> GrammarChallengeCardStyle(
            gradientColors = listOf(Color(0xFF9B3DF5), Color(0xFF5B16B8)),
            borderColor = Color(0xFFD8B4FE),
            iconBoxColor = Color(0xFF3E0F7D),
            buttonGradient = listOf(Color(0xFFC084FC), Color(0xFF7E22CE)),
            buttonBorderColor = Color(0xFFF3E8FF),
            themeKey = "narration"
        )
        "determiners" -> GrammarChallengeCardStyle(
            gradientColors = listOf(Color(0xFF14C469), Color(0xFF047842)),
            borderColor = Color(0xFF6EE7B7),
            iconBoxColor = Color(0xFF04512D),
            buttonGradient = listOf(Color(0xFF4ADE80), Color(0xFF15803D)),
            buttonBorderColor = Color(0xFFDCFCE7),
            themeKey = "determiners"
        )
        "prepositions" -> GrammarChallengeCardStyle(
            gradientColors = listOf(Color(0xFFF97316), Color(0xFFC2410C)),
            borderColor = Color(0xFFFDBA74),
            iconBoxColor = Color(0xFF7C2D12),
            buttonGradient = listOf(Color(0xFFFBBF24), Color(0xFFEA580C)),
            buttonBorderColor = Color(0xFFFEF3C7),
            themeKey = "prepositions"
        )
        else -> when (index % 4) {
            0 -> GrammarChallengeCardStyle(
                gradientColors = listOf(Color(0xFF1E88F5), Color(0xFF064DA8)),
                borderColor = Color(0xFF60A5FA),
                iconBoxColor = Color(0xFF0A397A),
                buttonGradient = listOf(Color(0xFF38BDF8), Color(0xFF0284C7)),
                buttonBorderColor = Color(0xFFBAE6FD),
                themeKey = "tenses"
            )
            1 -> GrammarChallengeCardStyle(
                gradientColors = listOf(Color(0xFF9B3DF5), Color(0xFF5B16B8)),
                borderColor = Color(0xFFD8B4FE),
                iconBoxColor = Color(0xFF3E0F7D),
                buttonGradient = listOf(Color(0xFFC084FC), Color(0xFF7E22CE)),
                buttonBorderColor = Color(0xFFF3E8FF),
                themeKey = "narration"
            )
            2 -> GrammarChallengeCardStyle(
                gradientColors = listOf(Color(0xFF14C469), Color(0xFF047842)),
                borderColor = Color(0xFF6EE7B7),
                iconBoxColor = Color(0xFF04512D),
                buttonGradient = listOf(Color(0xFF4ADE80), Color(0xFF15803D)),
                buttonBorderColor = Color(0xFFDCFCE7),
                themeKey = "determiners"
            )
            else -> GrammarChallengeCardStyle(
                gradientColors = listOf(Color(0xFFF97316), Color(0xFFC2410C)),
                borderColor = Color(0xFFFDBA74),
                iconBoxColor = Color(0xFF7C2D12),
                buttonGradient = listOf(Color(0xFFFBBF24), Color(0xFFEA580C)),
                buttonBorderColor = Color(0xFFFEF3C7),
                themeKey = "prepositions"
            )
        }
    }
}

@Composable
private fun GrammarThemeBadgeIllustration(themeKey: String, modifier: Modifier = Modifier) {
    when (themeKey) {
        "tenses" -> {
            // Open white book + blue/gold pen illustration
            Canvas(modifier = modifier) {
                val w = size.width
                val h = size.height

                // Blue book cover underneath
                drawRoundRect(
                    color = Color(0xFF1D4ED8),
                    topLeft = Offset(w * 0.08f, h * 0.34f),
                    size = Size(w * 0.78f, h * 0.50f),
                    cornerRadius = CornerRadius(8f, 8f)
                )

                // Left open white page
                val leftPage = Path().apply {
                    moveTo(w * 0.12f, h * 0.30f)
                    cubicTo(w * 0.25f, h * 0.24f, w * 0.38f, h * 0.26f, w * 0.47f, h * 0.35f)
                    lineTo(w * 0.47f, h * 0.78f)
                    cubicTo(w * 0.35f, h * 0.72f, w * 0.22f, h * 0.70f, w * 0.12f, h * 0.76f)
                    close()
                }
                drawPath(leftPage, Color(0xFFF8FAFC))

                // Right open white page
                val rightPage = Path().apply {
                    moveTo(w * 0.47f, h * 0.35f)
                    cubicTo(w * 0.56f, h * 0.26f, w * 0.70f, h * 0.24f, w * 0.82f, h * 0.30f)
                    lineTo(w * 0.82f, h * 0.76f)
                    cubicTo(w * 0.70f, h * 0.70f, w * 0.58f, h * 0.72f, w * 0.47f, h * 0.78f)
                    close()
                }
                drawPath(rightPage, Color(0xFFE2E8F0))

                // Subtle page text lines on left page
                listOf(0.42f, 0.52f, 0.62f).forEach { yFrac ->
                    drawLine(
                        color = Color(0xFF93C5FD),
                        start = Offset(w * 0.18f, h * yFrac),
                        end = Offset(w * 0.40f, h * yFrac),
                        strokeWidth = 2.5f,
                        cap = StrokeCap.Round
                    )
                }

                // Fountain / ballpoint pen angled on the right page
                drawLine(
                    color = Color(0xFF2563EB),
                    start = Offset(w * 0.88f, h * 0.12f),
                    end = Offset(w * 0.60f, h * 0.56f),
                    strokeWidth = 8.5f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF93C5FD),
                    start = Offset(w * 0.86f, h * 0.15f),
                    end = Offset(w * 0.65f, h * 0.48f),
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFFACC15),
                    start = Offset(w * 0.60f, h * 0.56f),
                    end = Offset(w * 0.53f, h * 0.67f),
                    strokeWidth = 4.5f,
                    cap = StrokeCap.Round
                )
            }
        }
        "narration" -> {
            // Dual quotation speech bubbles (blue "" + pink ,)
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF38BDF8),
                    border = BorderStroke(1.2.dp, Color(0xFFBAE6FD)),
                    modifier = Modifier
                        .size(width = 34.dp, height = 26.dp)
                        .offset(x = (-10).dp, y = (-8).dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "““",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEC4899),
                    border = BorderStroke(1.2.dp, Color(0xFFFBCFE8)),
                    modifier = Modifier
                        .size(width = 32.dp, height = 24.dp)
                        .offset(x = 11.dp, y = 9.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "’",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
        "determiners" -> {
            // Tilted A / An / The blocks
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color(0xFFEC4899),
                    border = BorderStroke(1.dp, Color(0xFFFBCFE8)),
                    modifier = Modifier
                        .size(24.dp)
                        .offset(x = (-2).dp, y = (-12).dp)
                        .rotate(-8f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("A", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color(0xFFF59E0B),
                    border = BorderStroke(1.dp, Color(0xFFFEF08A)),
                    modifier = Modifier
                        .size(width = 28.dp, height = 24.dp)
                        .offset(x = (-14).dp, y = 8.dp)
                        .rotate(8f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("An", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color(0xFF2563EB),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier
                        .size(width = 30.dp, height = 24.dp)
                        .offset(x = 13.dp, y = 10.dp)
                        .rotate(-6f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("The", color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    }
                }
            }
        }
        else -> {
            // Interlocking cyan + yellow puzzle pieces
            Canvas(modifier = modifier) {
                val w = size.width
                val h = size.height

                // Left cyan piece
                drawRoundRect(
                    color = Color(0xFF0EA5E9),
                    topLeft = Offset(w * 0.10f, h * 0.28f),
                    size = Size(w * 0.36f, h * 0.44f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawCircle(
                    color = Color(0xFF0EA5E9),
                    radius = w * 0.09f,
                    center = Offset(w * 0.28f, h * 0.24f)
                )
                drawCircle(
                    color = Color(0xFF0EA5E9),
                    radius = w * 0.09f,
                    center = Offset(w * 0.48f, h * 0.50f)
                )

                // Right golden yellow piece
                drawRoundRect(
                    color = Color(0xFFFACC15),
                    topLeft = Offset(w * 0.52f, h * 0.32f),
                    size = Size(w * 0.36f, h * 0.44f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawCircle(
                    color = Color(0xFFFACC15),
                    radius = w * 0.09f,
                    center = Offset(w * 0.70f, h * 0.28f)
                )
                drawCircle(
                    color = Color(0xFFFDE047),
                    radius = w * 0.08f,
                    center = Offset(w * 0.90f, h * 0.54f)
                )
            }
        }
    }
}

@Composable
private fun GrammarGrowthChartIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Three rising golden bars
        drawRoundRect(
            color = Color(0xFFF59E0B),
            topLeft = Offset(w * 0.14f, h * 0.64f),
            size = Size(w * 0.16f, h * 0.24f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = Color(0xFFFBBF24),
            topLeft = Offset(w * 0.39f, h * 0.48f),
            size = Size(w * 0.16f, h * 0.40f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = Color(0xFFFDE047),
            topLeft = Offset(w * 0.64f, h * 0.32f),
            size = Size(w * 0.16f, h * 0.56f),
            cornerRadius = CornerRadius(4f, 4f)
        )

        // Upward curved arrow
        val arrowShaft = Path().apply {
            moveTo(w * 0.10f, h * 0.54f)
            quadraticTo(w * 0.48f, h * 0.42f, w * 0.84f, h * 0.14f)
        }
        drawPath(
            path = arrowShaft,
            color = Color(0xFFFEF08A),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val arrowHead = Path().apply {
            moveTo(w * 0.68f, h * 0.13f)
            lineTo(w * 0.87f, h * 0.12f)
            lineTo(w * 0.84f, h * 0.30f)
        }
        drawPath(
            path = arrowHead,
            color = Color(0xFFFEF08A),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private const val GRAMMAR_CHALLENGE_ROUND_SIZE = 10

private object GrammarChallengeRoundHistory {
    private val seenIdsByPack = mutableMapOf<String, Set<String>>()
    private val lastRoundIdsByPack = mutableMapOf<String, List<String>>()

    fun nextRoundIds(
        packId: String,
        pool: List<GrammarChallengeQuestion>,
        roundSize: Int = GRAMMAR_CHALLENGE_ROUND_SIZE
    ): List<String> {
        if (pool.isEmpty()) return emptyList()
        val targetCount = minOf(roundSize, pool.size)
        val seenIds = seenIdsByPack[packId].orEmpty()
        val lastRoundIds = lastRoundIdsByPack[packId].orEmpty()
        val lastRoundSet = lastRoundIds.toSet()
        val lastFirstId = lastRoundIds.firstOrNull()

        val unseen = pool.filterNot { it.id in seenIds }.shuffled()
        val selected = if (unseen.size >= targetCount) {
            val picked = unseen.take(targetCount)
            seenIdsByPack[packId] = seenIds + picked.map { it.id }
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
            seenIdsByPack[packId] = combined.map { it.id }.toSet()
            combined.toList()
        }

        val ids = selected.map { it.id }
        lastRoundIdsByPack[packId] = ids
        return ids
    }
}

@Composable
fun GrammarChallengeGame(
    viewModel: MainViewModel,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val packs by viewModel.grammarChallengePacks.collectAsState()
    val allQuestions by viewModel.grammarChallenges.collectAsState()
    val studentProfile by viewModel.studentProfile.collectAsState()

    var activePlayingPackId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(packs) {
        if (activePlayingPackId != null && packs.none { it.id == activePlayingPackId }) {
            activePlayingPackId = null
        }
    }

    BackHandler {
        if (activePlayingPackId != null) {
            activePlayingPackId = null
        } else {
            onClose()
        }
    }

    val activePack = remember(packs, activePlayingPackId) {
        packs.firstOrNull { it.id == activePlayingPackId }
    }

    Box(modifier = modifier.fillMaxSize()) {
        GamePastelBackdrop()

        if (activePack == null) {
            // =========================================================
            // PAGE 1: GRAMMAR CHALLENGE SELECTION SCREEN
            // =========================================================
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GamePastelHeader(
                    title = "Grammar Challenge",
                    subtitle = "Master rules with interactive quizzes",
                    leadingEmoji = "🧩",
                    onBack = onClose,
                    backTestTag = "gc_back_button",
                    trailing = {
                        GamePastelXpPill(xpText = "${studentProfile.xpPoints} XP")
                    }
                )

                // Hero Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(26.dp),
                            ambientColor = GamePastelColors.CardShadow,
                            spotColor = GamePastelColors.CardShadow
                        )
                        .clip(RoundedCornerShape(26.dp))
                        .border(1.8.dp, Color.White, RoundedCornerShape(26.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_grammar_challenge_hero),
                        contentDescription = "Grammar Challenge Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(166.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(166.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF7C3AED).copy(alpha = 0.14f),
                                        Color.Transparent,
                                        Color(0xFF5B21B6).copy(alpha = 0.72f)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(GamePastelColors.PrimaryBtnBrush)
                                .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(50))
                                .padding(horizontal = 24.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Grammar Challenge",
                                fontFamily = DisplayFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 19.sp
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = GamePastelColors.GoldStar,
                            border = BorderStroke(1.4.dp, Color.White),
                            modifier = Modifier
                                .offset(y = (-5).dp)
                                .testTag("gc_choose_challenge_badge")
                        ) {
                            Text(
                                text = "Choose a Challenge",
                                fontFamily = DisplayFontFamily,
                                color = GamePastelColors.InkDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Subtitle divider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.55f))
                    )
                    Text(
                        text = "Test your grammar skills with fun quizzes!",
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.55f))
                    )
                }

                // Challenge Cards List
                if (packs.isEmpty()) {
                    GamePastelCard(
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("⚡", fontSize = 36.sp)
                            Text(
                                "No Grammar Challenges Created Yet",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = GamePastelColors.InkDark
                            )
                            Text(
                                "Teachers can add challenges and questions from the Teacher Panel.",
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                color = GamePastelColors.InkMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gc_challenge_packs_list")
                    ) {
                        packs.forEachIndexed { index, pack ->
                            val questionCount = allQuestions.count { it.packId == pack.id }
                            val roundDisplayCount = minOf(GRAMMAR_CHALLENGE_ROUND_SIZE, questionCount)
                            val style = resolveGrammarCardStyle(pack, index)

                            GamePastelCard(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                                onClick = { activePlayingPackId = pack.id },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gc_pack_card_${pack.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color.Transparent,
                                        border = BorderStroke(1.3.dp, Color.White),
                                        shadowElevation = 4.dp,
                                        modifier = Modifier.size(width = 68.dp, height = 64.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Brush.verticalGradient(style.gradientColors))
                                                .padding(6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            GrammarThemeBadgeIllustration(
                                                themeKey = style.themeKey,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = pack.title,
                                            fontFamily = DisplayFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 16.sp,
                                            color = GamePastelColors.InkDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = pack.description,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 11.5.sp,
                                            color = GamePastelColors.InkMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 15.sp
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            GamePastelBadge(
                                                text = "$roundDisplayCount Qs",
                                                fontSize = 10.5.sp
                                            )
                                            GamePastelBadge(
                                                text = "⚡ +${pack.xpReward} XP",
                                                textColor = GamePastelColors.GoldXp,
                                                fontSize = 10.5.sp,
                                                brush = GamePastelColors.SecondaryBtnBrush
                                            )
                                        }
                                    }

                                    GamePastelPrimaryButton(
                                        onClick = { activePlayingPackId = pack.id },
                                        height = 48.dp,
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        modifier = Modifier.testTag("gc_start_btn_${pack.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Start ${pack.title}",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Start",
                                            fontFamily = DisplayFontFamily,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Motivational Capsule Footer
                GamePastelCard(
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Grammar Expert Trophy",
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "Complete challenges, earn XP\nand become a Grammar Expert!",
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = GamePastelColors.InkDark,
                            textAlign = TextAlign.Center,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        GrammarGrowthChartIcon(
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
        } else {
            // =========================================================
            // PAGE 2: PLAYING QUESTIONS INSIDE SELECTED GRAMMAR CHALLENGE
            // =========================================================
            val packQuestions = remember(allQuestions, activePack.id) {
                allQuestions.filter { it.packId == activePack.id }
            }
            val questionById = remember(packQuestions) {
                packQuestions.associateBy { it.id }
            }
            val playScrollState = rememberScrollState()
            var roundNumber by remember(activePack.id) { mutableIntStateOf(0) }
            var sessionIds by remember(activePack.id, roundNumber) {
                mutableStateOf(
                    GrammarChallengeRoundHistory.nextRoundIds(
                        packId = activePack.id,
                        pool = packQuestions,
                        roundSize = GRAMMAR_CHALLENGE_ROUND_SIZE
                    )
                )
            }

            LaunchedEffect(activePack.id, roundNumber, packQuestions) {
                if (packQuestions.isEmpty()) return@LaunchedEffect
                val validIds = sessionIds.filter { it in questionById }
                val targetCount = minOf(GRAMMAR_CHALLENGE_ROUND_SIZE, packQuestions.size)
                if (validIds.isEmpty()) {
                    sessionIds = GrammarChallengeRoundHistory.nextRoundIds(
                        packId = activePack.id,
                        pool = packQuestions,
                        roundSize = GRAMMAR_CHALLENGE_ROUND_SIZE
                    )
                } else if (validIds.size < targetCount) {
                    val existingSet = validIds.toSet()
                    val extras = packQuestions
                        .filterNot { it.id in existingSet }
                        .shuffled()
                        .take(targetCount - validIds.size)
                        .map { it.id }
                    if (extras.isNotEmpty()) {
                        sessionIds = validIds + extras
                    }
                }
            }

            val sessionQuestions = remember(sessionIds, questionById, packQuestions) {
                val resolved = sessionIds.mapNotNull { questionById[it] }
                if (resolved.isNotEmpty()) resolved else packQuestions.take(GRAMMAR_CHALLENGE_ROUND_SIZE)
            }

            var challengeIndex by remember(activePack.id, roundNumber) { mutableIntStateOf(0) }
            var correctCount by remember(activePack.id, roundNumber) { mutableIntStateOf(0) }
            var answeredCount by remember(activePack.id, roundNumber) { mutableIntStateOf(0) }
            var isChallengeCompleted by remember(activePack.id, roundNumber) { mutableStateOf(false) }

            val safeIndex = if (sessionQuestions.isNotEmpty()) challengeIndex.coerceIn(0, sessionQuestions.lastIndex) else 0
            val current = sessionQuestions.getOrNull(safeIndex)

            LaunchedEffect(roundNumber, safeIndex, isChallengeCompleted) {
                playScrollState.animateScrollTo(0)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(playScrollState)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GamePastelHeader(
                    title = activePack.title,
                    subtitle = "${sessionQuestions.size} ${if (sessionQuestions.size == 1) "Question" else "Questions"} • ${activePack.themeStyle}",
                    leadingEmoji = "🧩",
                    onBack = { activePlayingPackId = null },
                    backTestTag = "gc_back_to_challenges_btn",
                    trailing = {
                        GamePastelXpPill(xpText = "+${activePack.xpReward} XP")
                    }
                )

                if (current == null) {
                    GamePastelCard(
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "⚡ No Questions in This Challenge",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = GamePastelColors.InkDark
                            )
                            Text(
                                "Ask your teacher to add questions to '${activePack.title}', or select another challenge.",
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                color = GamePastelColors.InkMuted,
                                textAlign = TextAlign.Center
                            )
                            GamePastelPrimaryButton(onClick = { activePlayingPackId = null }) {
                                Text(
                                    "Choose Another Challenge",
                                    fontFamily = DisplayFontFamily,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else if (isChallengeCompleted) {
                    val accuracy = if (sessionQuestions.isNotEmpty()) {
                        (correctCount * 100) / sessionQuestions.size
                    } else 0
                    GamePastelCard(
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gc_challenge_completed_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("🏆", fontSize = 48.sp)
                            Text(
                                text = "${activePack.title} Completed!",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp,
                                color = GamePastelColors.InkDark,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "You answered $correctCount out of ${sessionQuestions.size} correctly ($accuracy% accuracy).",
                                fontFamily = BodyFontFamily,
                                fontSize = 13.5.sp,
                                color = GamePastelColors.InkMuted,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (packQuestions.size > sessionQuestions.size) {
                                    "Finished all ${sessionQuestions.size} questions! Tap Play Again for a brand-new set."
                                } else {
                                    "Finished all ${sessionQuestions.size} questions! Tap Play Again for a reshuffled round."
                                },
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                color = GamePastelColors.InkSoft,
                                textAlign = TextAlign.Center
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = GamePastelColors.SuccessBg,
                                border = BorderStroke(1.2.dp, GamePastelColors.SuccessBorder)
                            ) {
                                Text(
                                    text = "⚡ Bonus Reward: +${activePack.xpReward} XP",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GamePastelColors.SuccessInk,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            ) {
                                GamePastelPrimaryButton(
                                    onClick = { roundNumber += 1 },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("gc_play_again_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play Again", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                GamePastelSecondaryButton(
                                    onClick = { activePlayingPackId = null },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("gc_other_challenges_btn")
                                ) {
                                    Text("Other Challenges", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                } else {
                    var selectedIndex by remember(activePack.id, roundNumber, current.id) { mutableStateOf<Int?>(null) }
                    var hasAwarded by remember(activePack.id, roundNumber, current.id) { mutableStateOf(false) }
                    val shuffledOptions = remember(activePack.id, roundNumber, current.id) {
                        current.options.mapIndexed { originalIdx, text -> originalIdx to text }.shuffled()
                    }

                    val progress = ((safeIndex + 1).toFloat() / sessionQuestions.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(GamePastelColors.TrackBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .clip(RoundedCornerShape(50))
                                .background(Brush.horizontalGradient(GamePastelColors.TrackFillColors))
                        )
                    }

                    GamePastelCard(
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gc_question_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Question ${safeIndex + 1} of ${sessionQuestions.size}",
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        color = GamePastelColors.InkDark
                                    )
                                    if (current.createdBy.isNotBlank() && current.createdBy != "System") {
                                        Text(
                                            text = "By ${current.createdBy}",
                                            fontFamily = BodyFontFamily,
                                            fontSize = 10.5.sp,
                                            color = Color(0xFF7C3AED),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                GamePastelBadge(text = current.category)
                            }

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFFF3E8FF),
                                border = BorderStroke(1.3.dp, Color(0xFFD8B4FE)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = current.question,
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.5.sp,
                                    color = GamePastelColors.InkDark,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }

                            val optionLetters = listOf("A", "B", "C", "D", "E")
                            shuffledOptions.forEachIndexed { idx, (originalIdx, opt) ->
                                val isSelected = selectedIndex == idx
                                val isCorrect = originalIdx == current.correctIndex
                                val hasGuessed = selectedIndex != null

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = when {
                                        hasGuessed && isCorrect -> GamePastelColors.SuccessBg
                                        isSelected && !isCorrect -> GamePastelColors.ErrorBg
                                        else -> Color.White.copy(alpha = 0.92f)
                                    },
                                    shadowElevation = 2.dp,
                                    border = BorderStroke(
                                        1.3.dp,
                                        when {
                                            hasGuessed && isCorrect -> GamePastelColors.SuccessBorder
                                            isSelected && !isCorrect -> GamePastelColors.ErrorBorder
                                            else -> Color(0xFFD8B4FE)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(enabled = selectedIndex == null) {
                                            selectedIndex = idx
                                            answeredCount++
                                            if (isCorrect) {
                                                correctCount++
                                                if (!hasAwarded) {
                                                    hasAwarded = true
                                                    viewModel.rewardGameWin(15, 5)
                                                }
                                            }
                                        }
                                        .testTag("gc_option_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = when {
                                                hasGuessed && isCorrect -> GamePastelColors.SuccessBorder
                                                isSelected && !isCorrect -> GamePastelColors.ErrorBorder
                                                else -> Color(0xFF6D28D9)
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = optionLetters.getOrElse(idx) { "${idx + 1}" },
                                                    fontFamily = DisplayFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 12.sp,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                        Text(
                                            text = opt,
                                            fontFamily = BodyFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = when {
                                                hasGuessed && isCorrect -> GamePastelColors.SuccessInk
                                                isSelected && !isCorrect -> GamePastelColors.ErrorInk
                                                else -> GamePastelColors.InkDark
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (hasGuessed && isCorrect) {
                                            Text("✓ Correct", color = GamePastelColors.SuccessInk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        } else if (isSelected && !isCorrect) {
                                            Text("✗", color = GamePastelColors.ErrorInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }

                            selectedIndex?.let {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color(0xFFF3E8FF),
                                    border = BorderStroke(1.3.dp, Color(0xFFA78BFA)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "📖 Grammar Explanation:",
                                            fontFamily = DisplayFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.5.sp,
                                            color = Color(0xFF6D28D9)
                                        )
                                        Text(
                                            text = current.explanation,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = GamePastelColors.InkDark
                                        )
                                    }
                                }

                                val isLastQuestion = safeIndex >= sessionQuestions.lastIndex
                                GamePastelPrimaryButton(
                                    onClick = {
                                        if (isLastQuestion) {
                                            viewModel.rewardGameWin(activePack.xpReward, 20)
                                            isChallengeCompleted = true
                                        } else {
                                            challengeIndex = safeIndex + 1
                                            selectedIndex = null
                                            hasAwarded = false
                                        }
                                    },
                                    brush = if (isLastQuestion) {
                                        Brush.horizontalGradient(listOf(Color(0xFF10B981), Color(0xFF059669)))
                                    } else {
                                        GamePastelColors.PrimaryBtnBrush
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("gc_next_question_btn")
                                ) {
                                    Text(
                                        text = if (isLastQuestion) "Finish Challenge 🏆" else "Next Grammar Question ➡️",
                                        fontFamily = DisplayFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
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

// PictureVocabGame has been modularized into PictureVocabularyGameScreen.kt


// =========================================================================
// 9. SPEAK 30 SECONDS GAME - Impromptu speaking with countdown & evaluation
// =========================================================================
@Composable
fun Speak30SecondsGame(viewModel: MainViewModel) {
    val prompts by viewModel.speakingPrompts.collectAsState()
    var promptIndex by remember { mutableIntStateOf(0) }
    val currentPrompt = prompts.getOrNull(promptIndex % maxOf(1, prompts.size))

    val speechState by viewModel.speechManager.speechState.collectAsState()
    val evaluation by viewModel.lastEvaluation.collectAsState()
    var hasAwarded by remember(promptIndex) { mutableStateOf(false) }

    LaunchedEffect(evaluation) {
        val eval = evaluation
        if (eval != null && eval.pronunciationScore >= 70 && !hasAwarded) {
            hasAwarded = true
            viewModel.rewardGameWin(70, 25)
        }
    }

    GamePastelCard(
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "🗣️ Speak 30s Challenge",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = GamePastelColors.InkDark
                )
                GamePastelBadge(text = currentPrompt?.category ?: "Impromptu")
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFF3E8FF),
                border = BorderStroke(1.3.dp, Color(0xFFD8B4FE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Your Surprise Topic:",
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6D28D9)
                    )
                    Text(
                        text = currentPrompt?.question ?: "Describe your favorite hobby and why you enjoy spending time doing it.",
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = GamePastelColors.InkDark
                    )
                    Text(
                        "Try speaking smoothly for 30 seconds. Focus on rhythm and complete sentences.",
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        color = GamePastelColors.InkMuted
                    )
                }
            }

            MicrophoneButton(
                speechState = speechState,
                onStart = { viewModel.startSpeakingPractice() },
                onStop = { viewModel.stopSpeakingPractice() },
                onSimulate = { viewModel.simulateVoiceInput(it) },
                samplePrompt = currentPrompt?.question ?: "I really enjoy practicing English because it connects me with the entire world."
            )

            evaluation?.let { eval ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GamePastelColors.SuccessBg,
                    border = BorderStroke(1.2.dp, GamePastelColors.SuccessBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Accuracy: ${eval.pronunciationScore}% • Fluency: ${eval.fluencyScore}%",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = GamePastelColors.SuccessInk
                        )
                        Text(
                            eval.feedback,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp,
                            color = GamePastelColors.SuccessInk,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            GamePastelPrimaryButton(
                onClick = {
                    promptIndex++
                    viewModel.clearEvaluation()
                    hasAwarded = false
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Next Surprise Topic ➡️",
                    fontFamily = DisplayFontFamily,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// =========================================================================
// 10. STORY BUILDER GAME - Interactive narrative completion with target keywords
// =========================================================================
@Composable
fun StoryBuilderGame(viewModel: MainViewModel) {
    var step by remember { mutableIntStateOf(1) }
    var selectedSentence1 by remember { mutableStateOf<String?>(null) }
    var selectedSentence2 by remember { mutableStateOf<String?>(null) }
    var selectedSentence3 by remember { mutableStateOf<String?>(null) }
    var hasAwarded by remember { mutableStateOf(false) }

    GamePastelCard(
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "📖 Story Narrative Builder",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = GamePastelColors.InkDark
                )
                GamePastelBadge(text = "Step $step/3")
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF3E8FF),
                border = BorderStroke(1.3.dp, Color(0xFFD8B4FE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Target Vocabulary Keywords:",
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6D28D9)
                    )
                    Text(
                        "1. Mysterious  •  2. Discovered  •  3. Courageous",
                        fontFamily = DisplayFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = GamePastelColors.InkDark
                    )
                }
            }

            when (step) {
                1 -> {
                    Text(
                        "Choose the best beginning sentence using 'Mysterious':",
                        fontFamily = BodyFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = GamePastelColors.InkDark
                    )
                    listOf(
                        "On a chilly autumn morning, Sarah noticed a mysterious locked wooden chest in the attic.",
                        "Sarah woke up and bought some groceries from the supermarket.",
                        "It is good to have nice weather outside during springtime."
                    ).forEach { sentence ->
                        val isSel = selectedSentence1 == sentence
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSel) GamePastelColors.SuccessBg else Color.White.copy(alpha = 0.92f),
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.3.dp, if (isSel) GamePastelColors.SuccessBorder else Color(0xFFD8B4FE)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedSentence1 = sentence }
                        ) {
                            Text(
                                sentence,
                                fontFamily = BodyFontFamily,
                                fontSize = 13.sp,
                                color = if (isSel) GamePastelColors.SuccessInk else GamePastelColors.InkDark,
                                modifier = Modifier.padding(12.dp),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (selectedSentence1 != null) {
                        GamePastelPrimaryButton(
                            onClick = { step = 2 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Continue Story (Step 2) ➡️", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                2 -> {
                    Text(
                        "Choose the middle climax using 'Discovered':",
                        fontFamily = BodyFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = GamePastelColors.InkDark
                    )
                    listOf(
                        "Carefully turning the golden key, she discovered an ancient map marking a lost city.",
                        "She opened the chest and found ordinary dust and old newspapers.",
                        "She decided to close the window and drink a glass of water."
                    ).forEach { sentence ->
                        val isSel = selectedSentence2 == sentence
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSel) GamePastelColors.SuccessBg else Color.White.copy(alpha = 0.92f),
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.3.dp, if (isSel) GamePastelColors.SuccessBorder else Color(0xFFD8B4FE)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedSentence2 = sentence }
                        ) {
                            Text(
                                sentence,
                                fontFamily = BodyFontFamily,
                                fontSize = 13.sp,
                                color = if (isSel) GamePastelColors.SuccessInk else GamePastelColors.InkDark,
                                modifier = Modifier.padding(12.dp),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (selectedSentence2 != null) {
                        GamePastelPrimaryButton(
                            onClick = { step = 3 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Finish Story (Step 3) ➡️", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                3 -> {
                    Text(
                        "Choose the triumphant resolution using 'Courageous':",
                        fontFamily = BodyFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = GamePastelColors.InkDark
                    )
                    listOf(
                        "With a courageous heart, she embarked on the great journey that changed her life forever.",
                        "She packed her school bag and went to bed early.",
                        "The chest was heavy, so she left it in the corner."
                    ).forEach { sentence ->
                        val isSel = selectedSentence3 == sentence
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSel) GamePastelColors.SuccessBg else Color.White.copy(alpha = 0.92f),
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.3.dp, if (isSel) GamePastelColors.SuccessBorder else Color(0xFFD8B4FE)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    selectedSentence3 = sentence
                                    if (!hasAwarded) {
                                        hasAwarded = true
                                        viewModel.rewardGameWin(80, 25)
                                    }
                                }
                        ) {
                            Text(
                                sentence,
                                fontFamily = BodyFontFamily,
                                fontSize = 13.sp,
                                color = if (isSel) GamePastelColors.SuccessInk else GamePastelColors.InkDark,
                                modifier = Modifier.padding(12.dp),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (selectedSentence3 != null) {
                        val fullStory = "${selectedSentence1 ?: ""} ${selectedSentence2 ?: ""} ${selectedSentence3 ?: ""}"
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = GamePastelColors.SuccessBg,
                            border = BorderStroke(1.2.dp, GamePastelColors.SuccessBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "🎉 Full Story Completed! (+80 XP)",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = GamePastelColors.SuccessInk
                                )
                                Text(fullStory, fontFamily = BodyFontFamily, fontSize = 13.sp, color = GamePastelColors.SuccessInk)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            GamePastelPrimaryButton(
                                onClick = { viewModel.speakAudio(fullStory) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Listen 🔊", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            GamePastelSecondaryButton(
                                onClick = {
                                    step = 1
                                    selectedSentence1 = null
                                    selectedSentence2 = null
                                    selectedSentence3 = null
                                    hasAwarded = false
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("New Story 🔄", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 11. CONVERSATION CHALLENGE GAME - Contextual natural dialogue responses
// =========================================================================
private data class ConversationScenario(
    val id: String,
    val situation: String,
    val partnerLine: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

@Composable
fun ConversationChallengeGame(viewModel: MainViewModel) {
    val scenarios = remember {
        listOf(
            ConversationScenario(
                id = "cs_1",
                situation = "At Airport Check-in Counter",
                partnerLine = "Good morning! May I please see your passport and flight confirmation number?",
                options = listOf(
                    "Here they are. Could you please check if my luggage goes straight to London?",
                    "Give me my ticket quickly, I am in a hurry.",
                    "Why do you need my passport? I bought the ticket."
                ),
                correctIndex = 0,
                explanation = "Politely providing documents and asking a courteous question matches formal airport etiquette."
            ),
            ConversationScenario(
                id = "cs_2",
                situation = "Ordering Coffee at a Cafe",
                partnerLine = "Hi there! What can I get started for you today?",
                options = listOf(
                    "Coffee now.",
                    "Could I please get a medium oat latte with no sugar?",
                    "I want what the other customer had."
                ),
                correctIndex = 1,
                explanation = "Starting with 'Could I please get...' is natural, polite, and clearly communicates your custom order."
            ),
            ConversationScenario(
                id = "cs_3",
                situation = "Job Interview Discussion",
                partnerLine = "Could you tell me how you handle constructive feedback from your team lead?",
                options = listOf(
                    "I don't like feedback because I rarely make mistakes.",
                    "I welcome feedback as a learning opportunity to improve and deliver better results.",
                    "I just ignore it if I disagree."
                ),
                correctIndex = 1,
                explanation = "Emphasizing growth mindset, receptivity, and teamwork creates a professional impression."
            )
        )
    }

    var scenarioIndex by remember { mutableIntStateOf(0) }
    val current = scenarios[scenarioIndex % scenarios.size]
    var selectedIndex by remember(current.id) { mutableStateOf<Int?>(null) }
    var hasAwarded by remember(current.id) { mutableStateOf(false) }

    GamePastelCard(
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "💬 Dialogue Master Challenge",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = GamePastelColors.InkDark
                )
                GamePastelBadge(text = current.situation)
            }

            // Partner Speech Bubble
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFF3E8FF),
                border = BorderStroke(1.3.dp, Color(0xFFD8B4FE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("👤", fontSize = 24.sp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Partner says:",
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.sp,
                            color = Color(0xFF6D28D9),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            current.partnerLine,
                            fontFamily = BodyFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = GamePastelColors.InkDark
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(GamePastelColors.PillPurpleBrush)
                            .border(1.2.dp, Color.White, CircleShape)
                            .clickable { viewModel.speakAudio(current.partnerLine) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Listen", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }

            Text(
                "Choose the most polite and natural conversational reply:",
                fontFamily = BodyFontFamily,
                fontSize = 12.5.sp,
                color = GamePastelColors.InkMuted
            )

            current.options.forEachIndexed { idx, opt ->
                val isSelected = selectedIndex == idx
                val isCorrect = idx == current.correctIndex
                val hasGuessed = selectedIndex != null

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        hasGuessed && isCorrect -> GamePastelColors.SuccessBg
                        isSelected && !isCorrect -> GamePastelColors.ErrorBg
                        else -> Color.White.copy(alpha = 0.92f)
                    },
                    shadowElevation = 2.dp,
                    border = BorderStroke(
                        1.3.dp,
                        when {
                            hasGuessed && isCorrect -> GamePastelColors.SuccessBorder
                            isSelected && !isCorrect -> GamePastelColors.ErrorBorder
                            else -> Color(0xFFD8B4FE)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = selectedIndex == null) {
                            selectedIndex = idx
                            if (isCorrect && !hasAwarded) {
                                hasAwarded = true
                                viewModel.rewardGameWin(50, 15)
                                viewModel.speakAudio(opt)
                            }
                        }
                ) {
                    Text(
                        text = opt,
                        fontFamily = BodyFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = when {
                            hasGuessed && isCorrect -> GamePastelColors.SuccessInk
                            isSelected && !isCorrect -> GamePastelColors.ErrorInk
                            else -> GamePastelColors.InkDark
                        },
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            selectedIndex?.let {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF3E8FF),
                    border = BorderStroke(1.2.dp, Color(0xFFA78BFA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "💡 Etiquette Note:",
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF6D28D9)
                        )
                        Text(current.explanation, fontFamily = BodyFontFamily, fontSize = 12.5.sp, color = GamePastelColors.InkDark)
                    }
                }

                GamePastelPrimaryButton(
                    onClick = {
                        scenarioIndex = (scenarioIndex + 1) % scenarios.size
                        selectedIndex = null
                        hasAwarded = false
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Next Dialogue Scenario ➡️", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// =========================================================================
// 12. SPELLING BEE GAME - Audio listening and letter-by-letter spelling check
// =========================================================================
@Composable
fun SpellingBeeGame(viewModel: MainViewModel) {
    val words = remember {
        listOf(
            Triple("FLUENCY", "Ability to speak and write a language easily and smoothly", "/ˈfluː.ən.si/"),
            Triple("PERSISTENCE", "Continuing firmly in a course of action despite difficulty", "/pəˈsɪs.təns/"),
            Triple("CONFIDENCE", "Belief in oneself and one's powers or abilities", "/ˈkɒn.fɪ.dəns/"),
            Triple("EXPRESSION", "The action of making known one's thoughts or feelings", "/ɪkˈspreʃ.ən/"),
            Triple("APPRECIATE", "Recognize the full worth of something", "/əˈpriː.ʃi.eɪt/")
        )
    }

    var wordIndex by remember { mutableIntStateOf(0) }
    val (targetWord, definition, phonetic) = words[wordIndex % words.size]
    var enteredText by remember(wordIndex) { mutableStateOf("") }
    var isSubmitted by remember(wordIndex) { mutableStateOf(false) }
    var hasAwarded by remember(wordIndex) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    GamePastelCard(
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "✍️ Audio Spelling Bee",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = GamePastelColors.InkDark
                )
                GamePastelBadge(text = "Word ${wordIndex + 1}/${words.size}")
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFF3E8FF),
                border = BorderStroke(1.3.dp, Color(0xFFD8B4FE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Listen carefully and spell the word:",
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF6D28D9)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GamePastelPrimaryButton(
                            onClick = { viewModel.speakAudio(targetWord, slow = false) },
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play Audio", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        GamePastelSecondaryButton(
                            onClick = { viewModel.speakAudio(targetWord, slow = true) },
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            Text("🐢 Slow", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    Text(
                        "Clue: $definition",
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        color = GamePastelColors.InkDark,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "Phonetic: $phonetic",
                        fontFamily = BodyFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF6D28D9)
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val count = targetWord.length
                val spacing = if (count > 9) 3.dp else 4.dp
                val computedSize = ((maxWidth - (spacing * (count - 1))) / count).coerceIn(24.dp, 34.dp)
                val fontSize = if (computedSize < 28.dp) 13.sp else 15.sp

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    targetWord.forEachIndexed { idx, _ ->
                        val enteredChar = enteredText.getOrNull(idx)
                        Surface(
                            shape = RoundedCornerShape(if (computedSize < 28.dp) 6.dp else 8.dp),
                            color = when {
                                isSubmitted && enteredText.equals(targetWord, ignoreCase = true) -> GamePastelColors.SuccessBg
                                isSubmitted -> GamePastelColors.ErrorBg
                                enteredChar != null -> Color(0xFF6D28D9)
                                else -> Color.White
                            },
                            border = BorderStroke(
                                1.2.dp,
                                when {
                                    isSubmitted && enteredText.equals(targetWord, ignoreCase = true) -> GamePastelColors.SuccessBorder
                                    isSubmitted -> GamePastelColors.ErrorBorder
                                    enteredChar != null -> Color.White
                                    else -> Color(0xFFA78BFA)
                                }
                            ),
                            modifier = Modifier.size(computedSize)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = enteredChar?.uppercase() ?: "_",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = fontSize,
                                    color = when {
                                        isSubmitted && enteredText.equals(targetWord, ignoreCase = true) -> GamePastelColors.SuccessInk
                                        isSubmitted -> GamePastelColors.ErrorInk
                                        enteredChar != null -> Color.White
                                        else -> Color(0xFF6D28D9)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = enteredText,
                onValueChange = {
                    if (it.length <= targetWord.length) {
                        enteredText = it.uppercase()
                        isSubmitted = false
                    }
                },
                label = { Text("Type spelling here", color = GamePastelColors.InkMuted) },
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = BodyFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GamePastelColors.InkDark
                ),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White.copy(alpha = 0.92f),
                    focusedBorderColor = Color(0xFF7C3AED),
                    unfocusedBorderColor = Color(0xFFC4B5FD),
                    focusedTextColor = GamePastelColors.InkDark,
                    unfocusedTextColor = GamePastelColors.InkDark
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth()
            )

            GamePastelPrimaryButton(
                onClick = {
                    focusManager.clearFocus()
                    isSubmitted = true
                    if (enteredText.trim().equals(targetWord, ignoreCase = true)) {
                        if (!hasAwarded) {
                            hasAwarded = true
                            viewModel.rewardGameWin(50, 15)
                        }
                        viewModel.speakAudio(targetWord)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Check Spelling", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.ExtraBold)
            }

            if (isSubmitted) {
                val isCorrect = enteredText.trim().equals(targetWord, ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCorrect) GamePastelColors.SuccessBg else GamePastelColors.ErrorBg,
                    border = BorderStroke(1.2.dp, if (isCorrect) GamePastelColors.SuccessBorder else GamePastelColors.ErrorBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isCorrect) "🎉 Correct! Perfect spelling: $targetWord" else "❌ Not quite right. Correct spelling is: $targetWord",
                        fontFamily = BodyFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (isCorrect) GamePastelColors.SuccessInk else GamePastelColors.ErrorInk,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                GamePastelPrimaryButton(
                    onClick = {
                        wordIndex++
                        enteredText = ""
                        isSubmitted = false
                        hasAwarded = false
                    },
                    brush = Brush.horizontalGradient(listOf(Color(0xFF10B981), Color(0xFF059669))),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Next Spelling Word ➡️", fontFamily = DisplayFontFamily, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

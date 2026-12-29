package com.example.ui.screens.student

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.MainViewModel
import com.example.ui.SpeakingSubTab
import com.example.ui.StudentTab
import com.example.ui.theme.*

@Composable
fun StudentHomeScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsState()
    val profile by viewModel.studentProfile.collectAsState()
    val exams by viewModel.exams.collectAsState()
    val examSubmissions by viewModel.examSubmissions.collectAsState()
    val selectedAvatarId by viewModel.selectedStudentAvatarId.collectAsState()
    val dailyMissionState by viewModel.dailyMissionState.collectAsState()
    val streakFreezes by viewModel.streakFreezes.collectAsState()
    val wordOfDayClaimedToday by viewModel.wordOfDayClaimedToday.collectAsState()
    val activeKudos by viewModel.activeKudos.collectAsState()
    val adminStudents by viewModel.adminStudents.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val todayWord = remember { viewModel.getTodayWordOfTheDay() }

    LaunchedEffect(Unit) {
        viewModel.refreshOwnStudentXpIfNeeded(force = false)
        viewModel.refreshOwnKudosIfNeeded(force = false)
        viewModel.triggerCloudSync()
    }

    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(5_000L)
            currentTimeMillis = System.currentTimeMillis()
        }
    }

    val studentClass = user.studentClass
    val pendingExams = remember(exams, examSubmissions, user, studentClass, currentTimeMillis) {
        getPendingStudentExams(
            exams = exams,
            examSubmissions = examSubmissions,
            studentId = user.id,
            studentName = user.name,
            studentClass = studentClass,
            currentTimeMillis = currentTimeMillis
        )
    }

    val firstName = remember(user.name) {
        user.name.trim().substringBefore(" ").ifBlank { "Student" }
    }

    val levelNumber = remember(profile.xpPoints) {
        (profile.xpPoints / 500).coerceAtLeast(0) + 1
    }
    val xpInLevel = remember(profile.xpPoints) { profile.xpPoints % 500 }
    val levelGoalXp = 500
    val progressFraction = (xpInLevel.toFloat() / levelGoalXp.toFloat()).coerceIn(0.08f, 1f)

    val starStudent = remember(adminStudents, studentClass, user.id, profile.xpPoints) {
        val classmates = if (studentClass.isNotBlank()) {
            adminStudents.filter { it.batch.trim().equals(studentClass.trim(), ignoreCase = true) }
        } else {
            emptyList()
        }
        val pool = if (classmates.isNotEmpty()) classmates else adminStudents
        pool.maxByOrNull { it.xpPoints }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("student_home_screen"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Brand Header (Profile Avatar + Speakly + XP Pill)
        item {
            StudentBrandHeader(
                xpPoints = profile.xpPoints,
                avatarRes = resolveStudentAvatarDrawable(selectedAvatarId),
                lightTextOnDarkHeader = true,
                onAvatarClick = { viewModel.selectStudentTab(StudentTab.PROFILE) }
            )
        }

        // 1b. Celebratory Teacher/Admin Kudos Banner (dismissible)
        activeKudos?.let { kudos ->
            item {
                TeacherKudosBannerCard(
                    kudos = kudos,
                    onDismiss = { viewModel.dismissActiveKudos() }
                )
            }
        }

        // 2. Hero Welcome Banner with Cute Student Boy & Big Ben Speech Bubble
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color.Transparent,
                border = BorderStroke(1.8.dp, Color.White.copy(alpha = 0.85f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(158.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = PastelTokens.ShadowViolet,
                        spotColor = PastelTokens.ShadowViolet
                    )
                    .testTag("hero_mascot_card")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.student_hero_boy_1797765822956),
                        contentDescription = "Welcome Student",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Speech bubble greeting on left half
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(0.58f)
                            .padding(start = 12.dp, top = 16.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 20.dp,
                                topEnd = 20.dp,
                                bottomEnd = 20.dp,
                                bottomStart = 6.dp
                            ),
                            color = Color.White.copy(alpha = 0.90f),
                            border = BorderStroke(1.4.dp, Color.White),
                            shadowElevation = 4.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Hello, $firstName! 👋",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    letterSpacing = (-0.3).sp,
                                    color = PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Let's improve your\nEnglish together!",
                                    fontFamily = BodyFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = PastelTokens.MidVioletText
                                )
                            }
                        }

                        Text(
                            text = "You Can Do It! 💖",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = 13.5.sp,
                            color = PastelTokens.RoyalPurple,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
            }
        }

        // 3. Pending Exam Notice (placed prominently above the feature grid when exams are pending)
        if (pendingExams.isNotEmpty()) {
            item {
                val nextExam = pendingExams.first()
                PastelGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    backgroundBrush = Brush.horizontalGradient(
                        listOf(PastelTokens.TintBlueBg, PastelTokens.TintLavenderBg)
                    ),
                    borderColor = Color(0xFF93C5FD),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.selectStudentTab(StudentTab.EXAMS) }
                        .testTag("home_exams_portal_card")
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
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PastelTokens.PrimaryPurpleGrad),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.AssignmentTurnedIn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pendingExams.size} Pending Exam${if (pendingExams.size == 1) "" else "s"}",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = PastelTokens.DeepIndigoText
                            )
                            Text(
                                text = nextExam.title,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                color = PastelTokens.MidVioletText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = PastelTokens.RoyalPurple
                        ) {
                            Text(
                                text = "View →",
                                fontFamily = BodyFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Vibrant 2x2 Illustrated Feature Cards Grid (Matches Screenshot 1)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IllustratedFeatureCard(
                        title = "AI Speaking",
                        subtitle = "Talk with AI Coach\nand boost fluency",
                        badgeText = "Speak Better",
                        badgeColor = Color(0xFF0A6BE6),
                        imageRes = R.drawable.home_card_speaking_1797765821256,
                        bottomOverlayBrush = Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xFF096BE6).copy(alpha = 0.85f))
                        ),
                        borderColor = Color(0xFF93D5FF),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_ai_speaking_card"),
                        onClick = { viewModel.selectSpeakingSubTab(SpeakingSubTab.TOPICS_ROADMAP) }
                    )

                    IllustratedFeatureCard(
                        title = "English Adventure",
                        subtitle = "Learn, Explore &\nComplete Challenges",
                        badgeText = "Explore & Learn",
                        badgeColor = Color(0xFF9320C9),
                        imageRes = R.drawable.home_card_adventure_1797765823019,
                        bottomOverlayBrush = Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xFFD62598).copy(alpha = 0.85f))
                        ),
                        borderColor = Color(0xFFFFB2DF),
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.selectSpeakingSubTab(SpeakingSubTab.ENGLISH_ADVENTURE) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IllustratedFeatureCard(
                        title = "Phonetics",
                        subtitle = "Learn English\nSounds & Pronunciation",
                        badgeText = "Perfect Pronunciation",
                        badgeColor = Color(0xFF047857),
                        imageRes = R.drawable.home_card_phonetics_1797765823384,
                        bottomOverlayBrush = Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xFF059669).copy(alpha = 0.85f))
                        ),
                        borderColor = Color(0xFF86F5CF),
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.selectSpeakingSubTab(SpeakingSubTab.PRONUNCIATION_COACH) }
                    )

                    IllustratedFeatureCard(
                        title = "Mini Games",
                        subtitle = "Play Fun Games &\nBoost Your Skills",
                        badgeText = "Play & Enjoy",
                        badgeColor = Color(0xFFEA580C),
                        imageRes = R.drawable.home_card_games_1797765850031,
                        bottomOverlayBrush = Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xFFEA580C).copy(alpha = 0.85f))
                        ),
                        borderColor = Color(0xFFFFD085),
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.selectStudentTab(StudentTab.GAMES) }
                    )
                }
            }
        }

        // 4. My Progress Card (Selected Avatar + Level Progress Bar + Golden Trophy)
        item {
            PastelGlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.selectStudentTab(StudentTab.PROFILE) }
                    .testTag("home_progress_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Student Avatar in Pink-Gold Ring
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(PastelTokens.CandyPink, PastelTokens.SunnyGold)
                                )
                            )
                            .padding(2.5.dp)
                    ) {
                        Image(
                            painter = painterResource(id = resolveStudentAvatarDrawable(selectedAvatarId)),
                            contentDescription = "Your avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }

                    // Progress Details
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "My Progress",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            text = "Keep going! You're doing great!",
                            fontFamily = BodyFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = PastelTokens.MidVioletText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = PastelTokens.SunnyGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Level $levelNumber",
                                    fontFamily = BodyFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = PastelTokens.DeepIndigoText
                                )
                            }
                            Text(
                                text = "$xpInLevel / $levelGoalXp XP",
                                fontFamily = BodyFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFFE4D5FF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(PastelTokens.PrimaryPurpleGrad)
                            )
                        }
                    }

                    // Trophy Artwork
                    Image(
                        painter = painterResource(id = R.drawable.trophy_laurel_3d_1797765877626),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }
        }

        // 5. Aim Higher! CTA Banner
        item {
            PastelGlassCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.selectStudentTab(StudentTab.PRACTICE) }
                    .testTag("home_aim_higher_card")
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
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(PastelTokens.CandyPink, PastelTokens.SoftCoral)
                                )
                            )
                            .border(2.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrackChanges,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "Aim Higher!",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = 18.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            text = "Practice more. Speak better.",
                            fontFamily = BodyFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = PastelTokens.MidVioletText
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(PastelTokens.PrimaryPurpleGrad)
                            .clickable { viewModel.selectStudentTab(StudentTab.PRACTICE) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Start Now",
                                fontFamily = BodyFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5b. Daily Missions + Bonus Chest (0 extra egress)
        item {
            DailyMissionsCard(
                missionState = dailyMissionState,
                streakFreezes = streakFreezes,
                onClaimMission = { missionId ->
                    if (viewModel.claimDailyMission(missionId)) {
                        val spec = com.example.data.model.EngagementCatalog.DAILY_MISSION_SPECS.firstOrNull { it.id == missionId }
                        android.widget.Toast.makeText(
                            context,
                            "Mission Reward Claimed! +${spec?.xpReward ?: 0} XP & +${spec?.coinReward ?: 0} Coins",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onClaimChest = {
                    if (viewModel.claimDailyMissionChest()) {
                        android.widget.Toast.makeText(
                            context,
                            "🎁 Daily Bonus Chest Opened! +${com.example.data.model.EngagementCatalog.DAILY_CHEST_XP} XP & +${com.example.data.model.EngagementCatalog.DAILY_CHEST_COINS} Coins",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onOpenGames = { viewModel.selectStudentTab(StudentTab.GAMES) },
                onOpenPractice = { viewModel.selectStudentTab(StudentTab.PRACTICE) }
            )
        }

        // 5c. Word of the Day with Real Audio Playback
        item {
            WordOfTheDayCard(
                word = todayWord,
                claimedToday = wordOfDayClaimedToday,
                onListen = {
                    viewModel.speakAudio("${todayWord.word}. ${todayWord.exampleSentence}")
                },
                onClaimBonus = {
                    if (viewModel.claimWordOfTheDayBonus()) {
                        android.widget.Toast.makeText(
                            context,
                            "Word Learned! +${com.example.data.model.EngagementCatalog.WORD_OF_DAY_XP} XP & +${com.example.data.model.EngagementCatalog.WORD_OF_DAY_COINS} Coins",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )
        }

        // 5d. Student of the Week Spotlight (computed from synced classmates)
        starStudent?.let { star ->
            item {
                val isSelf = star.id == user.id || star.email.equals(user.email, ignoreCase = true)
                StudentOfTheWeekCard(
                    starStudent = star,
                    studentClass = studentClass,
                    isCurrentUser = isSelf,
                    onOpenLeaderboard = { viewModel.selectStudentTab(StudentTab.LEADERBOARD) }
                )
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
private fun IllustratedFeatureCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    @DrawableRes imageRes: Int,
    bottomOverlayBrush: Brush,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(2.dp, Color.White.copy(alpha = 0.88f)),
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp)
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = borderColor.copy(alpha = 0.55f),
                spotColor = borderColor.copy(alpha = 0.55f)
            )
            .clip(RoundedCornerShape(24.dp))
            .clickable { onClick() }
            .testTag("screenshot_card_${title.lowercase().replace(" ", "_")}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Bottom gradient scrim for crisp white text legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.55f)
                    .align(Alignment.BottomCenter)
                    .background(bottomOverlayBrush)
            )

            // Top-right category pill badge
            Surface(
                shape = RoundedCornerShape(50),
                color = badgeColor.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 8.dp)
            ) {
                Text(
                    text = badgeText,
                    fontFamily = BodyFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            // Bottom title + subtitle + white circular chevron button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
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
                        text = title,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (title.length > 13) 14.5.sp else 16.5.sp,
                        letterSpacing = (-0.2).sp,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontFamily = BodyFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        lineHeight = 12.5.sp,
                        color = Color.White.copy(alpha = 0.94f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open $title",
                            tint = badgeColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

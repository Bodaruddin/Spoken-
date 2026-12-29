package com.example.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import android.widget.Toast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AchievementBadge
import com.example.ui.MainViewModel
import com.example.ui.StudentTab
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentProfileScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsState()
    val profile by viewModel.studentProfile.collectAsState()
    val badges by viewModel.badges.collectAsState()
    val isStreakBonusClaimedToday by viewModel.dailyStreakBonusClaimedToday.collectAsState()
    val selectedAvatarId by viewModel.selectedStudentAvatarId.collectAsState()
    val unlockedAvatarIds by viewModel.unlockedStudentAvatarIds.collectAsState()
    val avatarPurchaseEvent by viewModel.avatarPurchaseEvent.collectAsState()
    val lastClassRecap by viewModel.lastClassRecap.collectAsState()
    val streakFreezes by viewModel.streakFreezes.collectAsState()
    val totalKudosReceived by viewModel.totalKudosReceived.collectAsState()

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var trophyFilter by remember { mutableStateOf("ALL") }
    var selectedBadge by remember { mutableStateOf<AchievementBadge?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var draftName by remember(user.name) { mutableStateOf(user.name) }
    var showAvatarPicker by remember { mutableStateOf(false) }

    val leaderboard by viewModel.leaderboard.collectAsState()
    val myRank = remember(leaderboard) {
        val idx = leaderboard.indexOfFirst { it.isCurrentUser }
        if (idx >= 0) idx + 1 else null
    }
    var showBadgesSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshOwnStudentXpIfNeeded(force = false)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("student_profile_screen"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        // 1. Open Pastel Hero Profile Header (matches Profile screenshot)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("executive_profile_header")
            ) {
                // Top-right round purple Settings/Edit shortcut
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.4.dp, Color.White.copy(alpha = 0.8f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PastelTokens.PrimaryPurpleVerticalGrad)
                        .clickable {
                            draftName = user.name
                            showEditNameDialog = true
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Edit Profile",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Glowing Avatar Ring + Edit Pencil Button
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clickable { showAvatarPicker = true }
                            .testTag("student_profile_avatar_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(PastelTokens.CandyPink, PastelTokens.VibrantViolet, PastelTokens.SkyBlue)
                                    )
                                )
                                .padding(3.5.dp)
                        ) {
                            Image(
                                painter = painterResource(id = resolveStudentAvatarDrawable(selectedAvatarId)),
                                contentDescription = "Change ${user.name} avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = (-2).dp, y = (-4).dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(PastelTokens.PrimaryPurpleVerticalGrad)
                                .border(2.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Change Avatar",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    // Name, Email, Class/Roll Pills & Motto
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .padding(end = 42.dp)
                                .clickable {
                                    draftName = user.name
                                    showEditNameDialog = true
                                }
                                .testTag("student_profile_edit_name_btn")
                        ) {
                            Text(
                                text = user.name,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified Student",
                                tint = Color(0xFF1D9BF0),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = null,
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = user.email,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                color = PastelTokens.MidVioletText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, PastelTokens.CardBorder),
                                modifier = Modifier.testTag("student_profile_class_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = PastelTokens.RoyalPurple,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = user.studentClass.ifBlank { "Class A" },
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, PastelTokens.CardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Badge,
                                        contentDescription = null,
                                        tint = PastelTokens.RoyalPurple,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "ID: ${user.id.takeLast(4).uppercase()}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // League / Motto Pill
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = PastelTokens.TintLavenderBg,
                            border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                            modifier = Modifier
                                .clickable { viewModel.selectStudentTab(StudentTab.LEADERBOARD) }
                                .testTag("student_profile_league_badge")
                        ) {
                            Text(
                                text = "“Dream Big, Learn More!” • ${profile.league}",
                                fontFamily = BodyFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. 4-Stat Frosted White Card (Total XP | Your Rank | Accuracy | Day Streak)
        item {
            PastelGlassCard(
                shape = RoundedCornerShape(22.dp),
                backgroundBrush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF6EEFF).copy(alpha = 0.94f))
                ),
                borderColor = PastelTokens.CardBorderStrong,
                elevation = 7.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_profile_streaks_metrics")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileMiniStat(
                        icon = "⭐",
                        value = "${profile.xpPoints}",
                        label = "Total XP",
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(modifier = Modifier.height(38.dp), color = PastelTokens.CardBorder)
                    ProfileMiniStat(
                        icon = "🏆",
                        value = if (myRank != null) "#$myRank" else "--",
                        label = "Your Rank",
                        modifier = Modifier
                            .weight(1f)
                            .clickable { viewModel.selectStudentTab(StudentTab.LEADERBOARD) }
                    )
                    VerticalDivider(modifier = Modifier.height(38.dp), color = PastelTokens.CardBorder)
                    ProfileMiniStat(
                        icon = "✅",
                        value = "${profile.overallScore}%",
                        label = "Accuracy",
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(modifier = Modifier.height(38.dp), color = PastelTokens.CardBorder)
                    ProfileMiniStat(
                        icon = "🔥",
                        value = "${profile.streakDays}",
                        label = "Day Streak",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2b. Streak Shield, Freeze Purchase & Milestones
        item {
            StreakProtectionCard(
                streakDays = profile.streakDays,
                streakFreezes = streakFreezes,
                coins = profile.coins,
                totalKudos = totalKudosReceived,
                onBuyFreeze = {
                    if (viewModel.buyStreakFreeze()) {
                        Toast.makeText(
                            context,
                            "🧊 Streak Freeze added! Your streak is protected if you miss a day.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(
                            context,
                            "Need ${com.example.data.model.EngagementCatalog.STREAK_FREEZE_COST_COINS} Coins to buy a Streak Freeze.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )
        }

        // 3. My Badges Showcase Card matching screenshot
        item {
            PastelGlassCard(
                shape = RoundedCornerShape(24.dp),
                backgroundBrush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF5ECFF).copy(alpha = 0.95f))
                ),
                borderColor = PastelTokens.CardBorderStrong,
                elevation = 7.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Transparent,
                            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.8f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(PastelTokens.PrimaryPurpleGrad)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text("⭐", fontSize = 13.sp)
                                Text(
                                    text = "My Badges",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = PastelTokens.TintLavenderBg,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    showBadgesSheet = true
                                    coroutineScope.launch { listState.animateScrollToItem(5) }
                                }
                                .testTag("student_profile_view_details_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "View All",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.DeepIndigoText
                                )
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = PastelTokens.RoyalPurple,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val showcase = listOf(
                            Triple("Top\nLearner", "🏆", PastelTokens.TintPeachBg to Color(0xFFF59E0B)),
                            Triple("Speaking\nStar", "💬", PastelTokens.TintLavenderBg to Color(0xFF9333EA)),
                            Triple("Grammar\nPro", "📖", PastelTokens.TintGreenBg to Color(0xFF10B981)),
                            Triple("Quiz\nChampion", "🚀", PastelTokens.TintBlueBg to Color(0xFF0EA5E9)),
                            Triple("Game\nMaster", "🎮", PastelTokens.TintPinkBg to Color(0xFFEC4899))
                        )
                        showcase.forEach { (title, icon, palette) ->
                            val (bg, accent) = palette
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(bg)
                                    .border(1.5.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                                    .padding(vertical = 8.dp, horizontal = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(icon, fontSize = 20.sp)
                                Text(
                                    text = title,
                                    fontSize = 8.8.sp,
                                    lineHeight = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PastelTokens.DeepIndigoText,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Action Menu List Rows (matching screenshot)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfileMenuActionRow(
                    icon = Icons.Rounded.TrendingUp,
                    iconTint = PastelTokens.RoyalPurple,
                    title = "My Progress",
                    subtitle = "View your learning progress and statistics",
                    onClick = { coroutineScope.launch { listState.animateScrollToItem(5) } }
                )
                ProfileMenuActionRow(
                    icon = Icons.Rounded.WorkspacePremium,
                    iconTint = Color(0xFFF59E0B),
                    title = "My Certificates",
                    subtitle = "Download your achievement certificates",
                    onClick = { viewModel.selectStudentTab(StudentTab.EXAMS) }
                )
                ProfileMenuActionRow(
                    icon = Icons.Rounded.Description,
                    iconTint = Color(0xFF7C3AED),
                    title = "My Results",
                    subtitle = "Check your exam results",
                    onClick = { viewModel.selectStudentTab(StudentTab.EXAMS) }
                )
                lastClassRecap?.let { recap ->
                    ProfileMenuActionRow(
                        icon = Icons.Rounded.HistoryEdu,
                        iconTint = Color(0xFFD97706),
                        title = "Previous Class Recap",
                        subtitle = "Review your ${recap.previousClass} achievements & stats",
                        onClick = { viewModel.openSavedClassRecap() },
                        modifier = Modifier.testTag("student_profile_previous_class_recap_row")
                    )
                }
                ProfileMenuActionRow(
                    icon = Icons.Rounded.Settings,
                    iconTint = PastelTokens.VibrantViolet,
                    title = "Settings",
                    subtitle = "Edit your display name & avatar",
                    onClick = { showAvatarPicker = true }
                )
                ProfileMenuActionRow(
                    icon = Icons.Rounded.HeadsetMic,
                    iconTint = Color(0xFF6366F1),
                    title = "Help & Support",
                    subtitle = "Ask Nova AI anytime for study help",
                    onClick = { viewModel.selectStudentTab(StudentTab.NOVA_AI) }
                )
            }
        }

        // 5. Soft Pink Gradient Log Out Button
        item {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                border = BorderStroke(1.4.dp, PastelTokens.SoftCoral.copy(alpha = 0.65f)),
                shadowElevation = 5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(50))
                    .background(PastelTokens.LogoutPinkGrad)
                    .clickable { viewModel.logout() }
                    .testTag("student_profile_logout_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Log Out",
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Log Out",
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFB91C1C)
                    )
                }
            }
        }

        // 3. Today's Missions Glassmorphic Feature Card with 3D Trophy Artwork
        item {
            val isSpokenDone = profile.speakingPracticeMinutes > 0
            val isPronunciationDone = profile.pronunciationScore >= 80
            val isGrammarDone = profile.grammarScore >= 80
            val completedCount = (if (isSpokenDone) 1 else 0) + (if (isPronunciationDone) 1 else 0) + (if (isGrammarDone) 1 else 0)

            PastelGlassCard(
                shape = RoundedCornerShape(24.dp),
                backgroundBrush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.96f), PastelTokens.TintLavenderBg.copy(alpha = 0.94f))
                ),
                borderColor = PastelTokens.CardBorderStrong,
                elevation = 7.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_profile_today_missions")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PastelTokens.TintLavenderBg,
                            border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_profile_missions_trophy_1797657722491),
                                contentDescription = "Daily missions trophy",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🎯", fontSize = 16.sp)
                                Text(
                                    "Today's Missions",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.5.sp,
                                    color = PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.selectStudentTab(StudentTab.GAMES) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "$completedCount / 3 Done",
                                    fontSize = 11.5.sp,
                                    color = if (completedCount == 3) PastelTokens.MintGreenDeep else PastelTokens.RoyalPurple,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Open Games",
                                    tint = PastelTokens.RoyalPurple,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    MissionItem("Complete 1 English Adventure Mission", "50 XP", if (isSpokenDone) 1f else 0.5f, isSpokenDone)
                    MissionItem("Score >80% on Pronunciation Drill", "40 XP", (profile.pronunciationScore / 100f).coerceIn(0f, 1f), isPronunciationDone)
                    MissionItem("Vocabulary & Grammar Precision Challenge", "60 XP", (profile.grammarScore / 100f).coerceIn(0f, 1f), isGrammarDone)

                    Button(
                        onClick = {
                            if (completedCount == 0) {
                                Toast.makeText(
                                    context,
                                    "Complete at least 1 daily mission today to claim your +30 XP Streak Bonus!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else if (viewModel.incrementDailyPracticeStreak()) {
                                Toast.makeText(
                                    context,
                                    "🔥 Daily Streak Bonus Claimed! +30 XP & +10 Coins",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        enabled = !isStreakBonusClaimedToday,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("claim_daily_streak_bonus_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (completedCount > 0) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                            contentColor = if (completedCount > 0) Color.White else PastelTokens.MidVioletText,
                            disabledContainerColor = PastelTokens.TintGreenBg,
                            disabledContentColor = PastelTokens.MintGreenDeep
                        ),
                        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 12.dp)
                    ) {
                        Text(
                            text = when {
                                isStreakBonusClaimedToday -> "✅ Daily Streak Bonus Claimed Today (+30 XP)"
                                completedCount > 0 -> "🔥 Claim Daily Practice Streak Bonus (+30 XP)"
                                else -> "🔒 Complete 1 Mission to Unlock (+30 XP)"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isStreakBonusClaimedToday -> PastelTokens.MintGreenDeep
                                completedCount > 0 -> Color.White
                                else -> PastelTokens.MidVioletText
                            }
                        )
                    }
                }
            }
        }


        // 4. Comprehensive CEFR Spoken Proficiency Matrix
        item {
            PastelGlassCard(
                shape = RoundedCornerShape(24.dp),
                backgroundBrush = PastelTokens.LavenderCardGrad,
                borderColor = PastelTokens.CardBorder,
                elevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = "Activity & Proficiency",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Unlimited Levels • Level ${profile.activityLevel} • ${profile.xpPoints} XP",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PastelTokens.TintLavenderBg,
                            border = BorderStroke(1.dp, PastelTokens.CardBorderStrong)
                        ) {
                            Text(
                                text = "${profile.overallScore}% • Level ${profile.activityLevel}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = PastelTokens.RoyalPurple,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Unlimited Scrollable Level Roadmap (dynamically extends ahead of current level with no cap)
                    val levelListState = rememberLazyListState()
                    val visibleMaxLevel = remember(profile.activityLevel) {
                        maxOf(profile.activityLevel + 8, 15)
                    }
                    val levelNumbers = remember(visibleMaxLevel) {
                        (1..visibleMaxLevel).toList()
                    }
                    LaunchedEffect(profile.activityLevel) {
                        val targetIndex = (profile.activityLevel - 2).coerceAtLeast(0)
                        levelListState.animateScrollToItem(targetIndex)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(PastelTokens.BgSoftLavender)
                            .padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LazyRow(
                            state = levelListState,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("unlimited_levels_roadmap_row")
                        ) {
                            items(levelNumbers, key = { it }) { lvl ->
                                val isActive = profile.activityLevel == lvl
                                val isCompleted = lvl < profile.activityLevel
                                val thresholdLabel = com.example.data.model.StudentProfile.formatXpThreshold(
                                    com.example.data.model.StudentProfile.xpThresholdForLevel(lvl)
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = when {
                                        isActive -> PastelTokens.RoyalPurple
                                        isCompleted -> PastelTokens.TintGreenBg
                                        else -> Color.White
                                    },
                                    border = when {
                                        isActive -> BorderStroke(1.2.dp, PastelTokens.VibrantViolet)
                                        isCompleted -> BorderStroke(1.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.45f))
                                        else -> BorderStroke(1.dp, PastelTokens.CardBorder)
                                    },
                                    modifier = Modifier.widthIn(min = 64.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = if (isCompleted) "✓ Lvl $lvl" else "Lvl $lvl",
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = when {
                                                isActive -> Color.White
                                                isCompleted -> PastelTokens.MintGreenDeep
                                                else -> PastelTokens.DeepIndigoText
                                            },
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = thresholdLabel,
                                            fontSize = 9.sp,
                                            color = when {
                                                isActive -> Color.White.copy(alpha = 0.85f)
                                                isCompleted -> PastelTokens.MintGreenDeep.copy(alpha = 0.8f)
                                                else -> PastelTokens.MutedLavenderText
                                            },
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            item(key = "unlimited_infinity_tail") {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PastelTokens.TintPinkBg,
                                    border = BorderStroke(1.dp, PastelTokens.CandyPink.copy(alpha = 0.55f)),
                                    modifier = Modifier.widthIn(min = 76.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Lvl ${visibleMaxLevel + 1}+ ∞",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PastelTokens.CandyPinkDeep,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = "Unlimited",
                                            fontSize = 9.sp,
                                            color = PastelTokens.MidVioletText,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        // Next Level XP Progress Bar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Level ${profile.activityLevel} → Level ${profile.activityLevel + 1}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.DeepIndigoText
                                )
                                Text(
                                    text = if (profile.xpNeededForNextLevel > 0) {
                                        "${profile.xpNeededForNextLevel} XP to Level ${profile.activityLevel + 1}"
                                    } else {
                                        "Ready for Level ${profile.activityLevel + 1}!"
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PastelTokens.RoyalPurple
                                )
                            }
                            LinearProgressIndicator(
                                progress = { profile.levelProgressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = PastelTokens.RoyalPurple,
                                trackColor = Color.White
                            )
                        }
                    }

                    SkillBar("🎙️ Spoken Fluency", profile.fluencyScore, PastelTokens.SkyBlueDeep)
                    SkillBar("🎯 Pronunciation Accuracy", profile.pronunciationScore, PastelTokens.MintGreenDeep)
                    SkillBar("📖 Vocabulary Breadth", profile.vocabularyScore, PastelTokens.RoyalPurple)
                    SkillBar("⚡ Grammar Precision", profile.grammarScore, PastelTokens.SunnyOrange)
                    SkillBar("🎧 Listening Comprehension", profile.listeningScore, Color(0xFF0891B2))
                    SkillBar("📚 Reading Comprehension", profile.readingScore, PastelTokens.CandyPinkDeep)
                }
            }
        }

        // 5. Prestige Trophy & Honors Cabinet (Dynamic Progress & Cosmic Glass UI)
        item {
            val unlockedCount = badges.count { it.isUnlocked }
            val inProgressCount = badges.size - unlockedCount
            val filteredBadges = remember(badges, trophyFilter) {
                when (trophyFilter) {
                    "UNLOCKED" -> badges.filter { it.isUnlocked }
                    "IN_PROGRESS" -> badges.filter { !it.isUnlocked }
                    else -> badges.sortedByDescending { it.isUnlocked }
                }
            }

            PastelGlassCard(
                shape = RoundedCornerShape(24.dp),
                backgroundBrush = PastelTokens.LavenderCardGrad,
                borderColor = PastelTokens.CardBorder,
                elevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_trophy_honors_section")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("🎖️", fontSize = 20.sp)
                            Column {
                                Text(
                                    text = "Trophy & Honors",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Tap any honor to inspect milestone progress",
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PastelTokens.TintPeachBg,
                            border = BorderStroke(1.dp, PastelTokens.SunnyGold.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = "$unlockedCount / ${badges.size} Unlocked",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFB45309),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Filter Tabs: All / Unlocked / In Progress
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val filters = listOf(
                            Triple("ALL", "All (${badges.size})", PastelTokens.RoyalPurple),
                            Triple("UNLOCKED", "Unlocked ($unlockedCount)", PastelTokens.MintGreenDeep),
                            Triple("IN_PROGRESS", "In Progress ($inProgressCount)", PastelTokens.SunnyOrange)
                        )
                        filters.forEach { (key, label, accent) ->
                            val isSelected = trophyFilter == key
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) accent else Color.White,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) accent else PastelTokens.CardBorderStrong
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { trophyFilter = key }
                                    .testTag("trophy_filter_${key.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSelected) Color.White else PastelTokens.MidVioletText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (filteredBadges.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PastelTokens.BgSoftLavender,
                            border = BorderStroke(1.dp, PastelTokens.CardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("🏆", fontSize = 28.sp)
                                Text(
                                    text = if (trophyFilter == "UNLOCKED") "No honors unlocked yet" else "All honors unlocked!",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = PastelTokens.DeepIndigoText
                                )
                                Text(
                                    text = if (trophyFilter == "UNLOCKED") {
                                        "Keep building your speaking streak, vocabulary, and stage progress to claim your first honor."
                                    } else {
                                        "Incredible work! You have mastered every milestone in your Trophy Cabinet."
                                    },
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            filteredBadges.forEach { badge ->
                                val pct = (badge.progress * 100).toInt().coerceIn(0, 100)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (badge.isUnlocked) PastelTokens.TintPeachBg.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.85f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (badge.isUnlocked) PastelTokens.SunnyGold.copy(alpha = 0.7f) else PastelTokens.CardBorder
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { selectedBadge = badge }
                                        .testTag("trophy_badge_${badge.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (badge.isUnlocked) {
                                                        Brush.linearGradient(
                                                            listOf(Color(0xFFFDE68A), Color(0xFFF59E0B))
                                                        )
                                                    } else {
                                                        Brush.linearGradient(
                                                            listOf(PastelTokens.TintLavenderBg, PastelTokens.TintLavenderEnd)
                                                        )
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(badge.iconEmoji, fontSize = 22.sp)
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = badge.title,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = PastelTokens.DeepIndigoText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                                                )

                                                if (badge.isUnlocked) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = PastelTokens.TintGreenBg,
                                                        border = BorderStroke(0.8.dp, PastelTokens.MintGreenDeep.copy(alpha = 0.5f))
                                                    ) {
                                                        Text(
                                                            "UNLOCKED",
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontSize = 9.sp,
                                                            color = PastelTokens.MintGreenDeep,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                } else {
                                                    Text(
                                                        text = "$pct%",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = PastelTokens.RoyalPurple
                                                    )
                                                }
                                            }

                                            Text(
                                                text = badge.description,
                                                fontSize = 11.sp,
                                                color = PastelTokens.MidVioletText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            if (!badge.isUnlocked) {
                                                LinearProgressIndicator(
                                                    progress = { badge.progress.coerceIn(0f, 1f) },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(5.dp)
                                                        .clip(RoundedCornerShape(3.dp)),
                                                    color = PastelTokens.RoyalPurple,
                                                    trackColor = PastelTokens.BgSoftLavender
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

    // Trophy & Honor Milestone Detail Dialog
    selectedBadge?.let { badge ->
        val pct = (badge.progress * 100).toInt().coerceIn(0, 100)
        AlertDialog(
            onDismissRequest = { selectedBadge = null },
            containerColor = Color.White,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (badge.isUnlocked) {
                                    Brush.linearGradient(listOf(Color(0xFFFDE68A), Color(0xFFF59E0B)))
                                } else {
                                    Brush.linearGradient(listOf(PastelTokens.TintLavenderBg, PastelTokens.TintLavenderEnd))
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(badge.iconEmoji, fontSize = 24.sp)
                    }
                    Column {
                        Text(
                            text = badge.title,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            text = if (badge.isUnlocked) "Honor Unlocked" else "$pct% Progress Complete",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (badge.isUnlocked) PastelTokens.MintGreenDeep else PastelTokens.RoyalPurple
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = badge.description,
                        fontSize = 13.sp,
                        color = PastelTokens.MidVioletText
                    )
                    LinearProgressIndicator(
                        progress = { badge.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (badge.isUnlocked) PastelTokens.MintGreenDeep else PastelTokens.RoyalPurple,
                        trackColor = PastelTokens.BgSoftLavender
                    )
                    Text(
                        text = if (badge.isUnlocked) {
                            "Congratulations! This honor is permanently displayed in your Scholar Cabinet."
                        } else {
                            "Complete AI Speaking drills, daily missions, and stages to push this honor to 100%."
                        },
                        fontSize = 12.sp,
                        color = PastelTokens.MutedLavenderText
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedBadge = null }) {
                    Text("Got it", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Edit Display Name Dialog
    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    "Edit Display Name",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = PastelTokens.DeepIndigoText
                )
            },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = BodyFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = PastelTokens.DeepIndigoText
                    ),
                    label = { Text("Your Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PastelTokens.DeepIndigoText,
                        unfocusedTextColor = PastelTokens.DeepIndigoText,
                        focusedBorderColor = PastelTokens.RoyalPurple,
                        unfocusedBorderColor = PastelTokens.CardBorderStrong,
                        focusedLabelColor = PastelTokens.RoyalPurple,
                        unfocusedLabelColor = PastelTokens.MidVioletText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.updateOwnStudentName(draftName)) {
                            showEditNameDialog = false
                            Toast.makeText(context, "Profile name updated", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Please enter at least 2 characters", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PastelTokens.RoyalPurple)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = PastelTokens.MidVioletText)
                }
            }
        )
    }

    // Student Avatar Picker Dialog (with Free Claim & Points Shop)
    if (showAvatarPicker) {
        StudentAvatarPickerDialog(
            currentAvatarId = selectedAvatarId,
            unlockedAvatarIds = unlockedAvatarIds,
            studentPoints = profile.xpPoints,
            onDismiss = { showAvatarPicker = false },
            onEquip = { chosenId ->
                viewModel.updateOwnStudentAvatar(chosenId)
                showAvatarPicker = false
                Toast.makeText(context, "Avatar equipped!", Toast.LENGTH_SHORT).show()
            },
            onClaimFree = { chosenId ->
                viewModel.claimFreeStudentAvatar(chosenId)
                showAvatarPicker = false
                Toast.makeText(context, "Free avatar claimed!", Toast.LENGTH_SHORT).show()
            },
            onBuy = { option ->
                val result = viewModel.buyStudentAvatar(option.id, option.pricePoints)
                if (result is MainViewModel.AvatarBuyResult.Success) {
                    showAvatarPicker = false
                }
                result
            }
        )
    }

    // Premium Avatar Purchase Animation Popup
    avatarPurchaseEvent?.let { purchaseEvent ->
        AvatarPurchaseSuccessDialog(
            event = purchaseEvent,
            onDismiss = { viewModel.dismissAvatarPurchaseEvent() }
        )
    }
}

@Composable
private fun ProfileMiniStat(
    icon: String,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(icon, fontSize = 18.sp)
        Text(
            text = value,
            fontFamily = DisplayFontFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = PastelTokens.DeepIndigoText,
            maxLines = 1
        )
        Text(
            text = label,
            fontFamily = BodyFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = PastelTokens.MidVioletText,
            maxLines = 1
        )
    }
}

@Composable
private fun ProfileMenuActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PastelGlassCard(
        shape = RoundedCornerShape(22.dp),
        backgroundBrush = Brush.horizontalGradient(
            listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF7F0FF).copy(alpha = 0.95f))
        ),
        borderColor = PastelTokens.CardBorder,
        elevation = 5.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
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
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(23.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = PastelTokens.DeepIndigoText
                )
                Text(
                    text = subtitle,
                    fontFamily = BodyFontFamily,
                    fontSize = 11.5.sp,
                    color = PastelTokens.MidVioletText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = PastelTokens.RoyalPurple,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun SkillBar(label: String, score: Int, color: Color) {
    val cefrBadge = when {
        score >= 92 -> "C2"
        score >= 85 -> "C1"
        score >= 75 -> "B2"
        score >= 60 -> "B1"
        score >= 45 -> "A2"
        else -> "A1"
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PastelTokens.DeepIndigoText)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = color.copy(alpha = 0.14f),
                    border = BorderStroke(0.6.dp, color.copy(alpha = 0.45f))
                ) {
                    Text(cefrBadge, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                }
                Text("$score%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
            }
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = PastelTokens.BgSoftLavender
        )
    }
}

@Composable
fun MissionItem(title: String, reward: String, progress: Float, isDone: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f).padding(end = 6.dp)
            ) {
                Icon(
                    imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isDone) PastelTokens.MintGreenDeep else PastelTokens.SoftViolet,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PastelTokens.DeepIndigoText,
                    maxLines = 2,
                    lineHeight = 15.sp,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                reward,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDone) PastelTokens.MintGreenDeep else PastelTokens.RoyalPurple,
                maxLines = 1,
                softWrap = false
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0.05f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (isDone) {
                            Brush.horizontalGradient(listOf(PastelTokens.MintGreenDeep, PastelTokens.MintGreen))
                        } else {
                            PastelTokens.PrimaryPurpleGrad
                        }
                    )
            )
        }
    }
}

@Composable
private fun SecondaryMetricGlassPill(
    label: String,
    value: String,
    valueColor: Color,
    bgBrush: Brush,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = Color(0xFFE2E8F0),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StudentStatTile(
    title: String,
    value: String,
    emoji: String,
    gradient: Brush,
    modifier: Modifier = Modifier,
    cardBg: Color = CyberCardBg,
    borderColor: Color = NeonBlueBorder
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.2.dp, borderColor.copy(alpha = 0.75f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(vertical = 11.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(emoji, fontSize = 24.sp)
            Text(
                text = value,
                fontSize = if (value.length > 5) 14.5.sp else 17.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1
            )
        }
    }
}

package com.example.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
    val isAdminSession by viewModel.isAdminSession.collectAsState()
    val isStreakBonusClaimedToday by viewModel.dailyStreakBonusClaimedToday.collectAsState()

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var trophyFilter by remember { mutableStateOf("ALL") }
    var selectedBadge by remember { mutableStateOf<AchievementBadge?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var draftName by remember(user.name) { mutableStateOf(user.name) }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("student_profile_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 0. Glassmorphic Top App Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("student_profile_back_button")
                        .clip(CircleShape)
                        .clickable { viewModel.selectStudentTab(StudentTab.HOME) }
                ) {
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Text(
                    text = "Profile",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = 0.3.sp
                )

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("student_profile_settings_button")
                        .clip(CircleShape)
                        .clickable { showSettingsDialog = true }
                ) {
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Profile settings",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // 1. Vibrant Glassmorphic Student Hero Card
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(
                    width = 1.4.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.65f),
                            Color(0xFFC084FC).copy(alpha = 0.55f),
                            Color(0xFF60A5FA).copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.55f)
                        )
                    )
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("executive_profile_header")
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Ambient purple-indigo wave & faint campus silhouette background
                    Image(
                        painter = painterResource(id = R.drawable.bg_profile_hero_campus_1797657722368),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF4C1D95).copy(alpha = 0.62f),
                                        Color(0xFF312E81).copy(alpha = 0.48f),
                                        Color(0xFF6D28D9).copy(alpha = 0.42f)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top Action Row: optional Admin Return chip on left + Logout pill on right (never crowds student name)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isAdminSession) Arrangement.SpaceBetween else Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isAdminSession) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFF59E0B),
                                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("student_profile_back_to_admin_button")
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewModel.returnToAdminPanel() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text("🛡️", fontSize = 12.sp)
                                        Text(
                                            "Back to Admin",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Transparent,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("student_profile_logout_button")
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFFEC4899), Color(0xFFD946EF))
                                        )
                                    )
                                    .clickable { viewModel.logout() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = "Logout",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        "Logout",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Main Identity Showcase
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Glowing Student Portrait Avatar Ring + Cap Badge + Online Dot
                            Box(modifier = Modifier.size(104.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(98.dp)
                                        .align(Alignment.Center)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.sweepGradient(
                                                listOf(
                                                    Color(0xFFF472B6),
                                                    Color(0xFFFFFFFF),
                                                    Color(0xFF60A5FA),
                                                    Color(0xFFA78BFA),
                                                    Color(0xFFF472B6)
                                                )
                                            )
                                        )
                                        .padding(3.5.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_profile_student_avatar_1797657722148),
                                        contentDescription = "${user.name} avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                }

                                // Top-left golden scholar cap medallion
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .align(Alignment.TopStart)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFFFEF08A), Color(0xFFD97706))
                                            )
                                        )
                                        .padding(1.5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(Color(0xFF1E1B4B)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("🎓", fontSize = 14.sp)
                                    }
                                }

                                // Bottom-right online indicator
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .align(Alignment.BottomEnd)
                                        .offset(x = (-4).dp, y = (-4).dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .padding(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(Color(0xFF22C55E))
                                    )
                                }
                            }

                            // Identity details column
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = user.name,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    IconButton(
                                        onClick = {
                                            draftName = user.name
                                            showEditNameDialog = true
                                        },
                                        modifier = Modifier.testTag("student_profile_edit_name_btn")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(0xFF8B5CF6), Color(0xFF6366F1))
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit display name",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Email,
                                        contentDescription = null,
                                        tint = Color(0xFFE2E8F0),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = user.email,
                                        fontSize = 12.sp,
                                        color = Color(0xFFE2E8F0),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(Modifier.height(2.dp))

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFF3730A3).copy(alpha = 0.85f),
                                        border = BorderStroke(1.dp, Color(0xFF93C5FD).copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = "⭐ ${profile.activityLevelName}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFF0F766E).copy(alpha = 0.85f),
                                        border = BorderStroke(1.dp, Color(0xFF5EEAD4).copy(alpha = 0.6f)),
                                        modifier = Modifier.testTag("student_profile_class_badge")
                                    ) {
                                        Text(
                                            text = "👑 ${user.studentClass.ifBlank { "Batch Alpha" }}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                // Amber glowing Silver League Pill -> opens Leaderboard
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.Transparent,
                                    border = BorderStroke(1.dp, Color(0xFFFDE68A).copy(alpha = 0.85f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("student_profile_league_badge")
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFFF59E0B), Color(0xFFEA580C))
                                            )
                                        )
                                        .clickable { viewModel.selectStudentTab(StudentTab.LEADERBOARD) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text("👑", fontSize = 12.sp)
                                        Text(
                                            text = profile.league,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "View Leaderboard",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Daily Practice Streaks & Metrics Section
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_profile_streaks_metrics"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                        Icon(
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = null,
                            tint = Color(0xFFC084FC),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Daily Practice Streaks & Metrics",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("student_profile_view_details_btn")
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                coroutineScope.launch {
                                    listState.animateScrollToItem(4)
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                "View Details",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // 4 Vibrant Full-Gradient Metric Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudentStatTile(
                        title = "Streak",
                        value = "${profile.streakDays}d",
                        emoji = "🔥",
                        borderColor = Color(0xFFFDE68A),
                        gradient = Brush.verticalGradient(
                            listOf(Color(0xFFF59E0B), Color(0xFFEA580C), Color(0xFF9A3412))
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    StudentStatTile(
                        title = "XP Earned",
                        value = "${profile.xpPoints}",
                        emoji = "⚡",
                        borderColor = Color(0xFF93C5FD),
                        gradient = Brush.verticalGradient(
                            listOf(Color(0xFF38BDF8), Color(0xFF2563EB), Color(0xFF1D4ED8))
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    StudentStatTile(
                        title = "Speaking",
                        value = "${profile.speakingScore}%",
                        emoji = "🎙️",
                        borderColor = Color(0xFF6EE7B7),
                        gradient = Brush.verticalGradient(
                            listOf(Color(0xFF2DD4BF), Color(0xFF0D9488), Color(0xFF065F46))
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    StudentStatTile(
                        title = "Level",
                        value = "Level ${profile.activityLevel}",
                        emoji = "⭐",
                        borderColor = Color(0xFFF0ABFC),
                        gradient = Brush.verticalGradient(
                            listOf(Color(0xFFA855F7), Color(0xFF7C3AED), Color(0xFF6D28D9))
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // 3 Glassmorphic Secondary Metric Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryMetricGlassPill(
                        label = "⏱️ Practice Time",
                        value = "${profile.speakingPracticeMinutes} mins",
                        valueColor = Color(0xFF38BDF8),
                        bgBrush = Brush.verticalGradient(
                            listOf(Color(0xFF312E81).copy(alpha = 0.85f), Color(0xFF1E1B4B).copy(alpha = 0.9f))
                        ),
                        borderColor = Color(0xFF818CF8).copy(alpha = 0.6f),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    SecondaryMetricGlassPill(
                        label = "🏆 Lessons Cleared",
                        value = "${profile.completedStagesCount} stages",
                        valueColor = Color(0xFF4ADE80),
                        bgBrush = Brush.verticalGradient(
                            listOf(Color(0xFF064E3B).copy(alpha = 0.72f), Color(0xFF0F2F38).copy(alpha = 0.88f))
                        ),
                        borderColor = Color(0xFF34D399).copy(alpha = 0.55f),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    SecondaryMetricGlassPill(
                        label = "🏆 Overall Avg",
                        value = "${profile.overallScore}%",
                        valueColor = Color(0xFFFCD34D),
                        bgBrush = Brush.verticalGradient(
                            listOf(Color(0xFF78350F).copy(alpha = 0.65f), Color(0xFF3B1F2E).copy(alpha = 0.88f))
                        ),
                        borderColor = Color(0xFFFBBF24).copy(alpha = 0.55f),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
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

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(
                    1.2.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.55f),
                            Color(0xFFC084FC).copy(alpha = 0.5f),
                            Color(0xFF60A5FA).copy(alpha = 0.45f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_profile_today_missions")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF5B21B6).copy(alpha = 0.82f),
                                    Color(0xFF312E81).copy(alpha = 0.88f),
                                    Color(0xFF4C1D95).copy(alpha = 0.84f)
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Glossy 3D trophy pedestal thumbnail
                        Image(
                            painter = painterResource(id = R.drawable.img_profile_missions_trophy_1797657722491),
                            contentDescription = "Daily missions trophy",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("🎯", fontSize = 17.sp)
                                    Text(
                                        "Today's Missions",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.5.sp,
                                        color = Color.White,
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
                                        color = if (completedCount == 3) Color(0xFF6EE7B7) else Color(0xFF7DD3FC),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Open Games",
                                        tint = Color(0xFFE2E8F0),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            MissionItem("Complete 1 English Adventure Mission", "50 XP", if (isSpokenDone) 1f else 0.5f, isSpokenDone)
                        }
                    }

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
                            containerColor = if (completedCount > 0) EmeraldSuccess else Color(0xFF1E293B),
                            disabledContainerColor = Color(0xFF064E3B),
                            disabledContentColor = Color(0xFFA7F3D0)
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
                            color = if (isStreakBonusClaimedToday) Color(0xFFA7F3D0) else Color.White
                        )
                    }
                }
            }
        }


        // 4. Comprehensive CEFR Spoken Proficiency Matrix
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = CyberCardBg),
                border = BorderStroke(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.4f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Unlimited Levels • Level ${profile.activityLevel} • ${profile.xpPoints} XP",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1E293B),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8))
                        ) {
                            Text(
                                text = "${profile.overallScore}% • Level ${profile.activityLevel}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = Color(0xFF38BDF8),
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0F172A))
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
                                        isActive -> Color(0xFF2563EB)
                                        isCompleted -> Color(0xFF064E3B).copy(alpha = 0.5f)
                                        else -> Color(0xFF1E293B).copy(alpha = 0.75f)
                                    },
                                    border = when {
                                        isActive -> BorderStroke(1.2.dp, Color(0xFF60A5FA))
                                        isCompleted -> BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.55f))
                                        else -> BorderStroke(1.dp, Color(0xFF334155))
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
                                                isCompleted -> Color(0xFF6EE7B7)
                                                else -> Color(0xFFCBD5E1)
                                            },
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = thresholdLabel,
                                            fontSize = 9.sp,
                                            color = when {
                                                isActive -> Color(0xFFBFDBFE)
                                                isCompleted -> Color(0xFFA7F3D0).copy(alpha = 0.85f)
                                                else -> Color(0xFF94A3B8)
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
                                    color = Color(0xFF312E81).copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, Color(0xFF818CF8).copy(alpha = 0.7f)),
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
                                            color = Color(0xFFC4B5FD),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = "Unlimited",
                                            fontSize = 9.sp,
                                            color = Color(0xFFA5B4FC),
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
                                    color = Color(0xFFE2E8F0)
                                )
                                Text(
                                    text = if (profile.xpNeededForNextLevel > 0) {
                                        "${profile.xpNeededForNextLevel} XP to Level ${profile.activityLevel + 1}"
                                    } else {
                                        "Ready for Level ${profile.activityLevel + 1}!"
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF38BDF8)
                                )
                            }
                            LinearProgressIndicator(
                                progress = { profile.levelProgressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = Color(0xFF38BDF8),
                                trackColor = Color(0xFF1E293B)
                            )
                        }
                    }

                    SkillBar("🎙️ Spoken Fluency", profile.fluencyScore, RoyalBlue)
                    SkillBar("🎯 Pronunciation Accuracy", profile.pronunciationScore, EmeraldSuccess)
                    SkillBar("📖 Vocabulary Breadth", profile.vocabularyScore, PurpleAccent)
                    SkillBar("⚡ Grammar Precision", profile.grammarScore, OrangeVibrant)
                    SkillBar("🎧 Listening Comprehension", profile.listeningScore, CyanAccent)
                    SkillBar("📚 Reading Comprehension", profile.readingScore, SoftPink)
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

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = CyberCardBg),
                border = BorderStroke(1.2.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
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
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Tap any honor to inspect milestone progress",
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "$unlockedCount / ${badges.size} Unlocked",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFCD34D),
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
                            Triple("ALL", "All (${badges.size})", Color(0xFF38BDF8)),
                            Triple("UNLOCKED", "Unlocked ($unlockedCount)", EmeraldSuccess),
                            Triple("IN_PROGRESS", "In Progress ($inProgressCount)", AmberGold)
                        )
                        filters.forEach { (key, label, accent) ->
                            val isSelected = trophyFilter == key
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) accent.copy(alpha = 0.22f) else Color(0xFF0F172A),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) accent else Color(0xFF334155)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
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
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else Color(0xFF94A3B8),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (filteredBadges.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF0F172A),
                            border = BorderStroke(1.dp, Color(0xFF334155)),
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
                                    color = Color.White
                                )
                                Text(
                                    text = if (trophyFilter == "UNLOCKED") {
                                        "Keep building your speaking streak, vocabulary, and stage progress to claim your first honor."
                                    } else {
                                        "Incredible work! You have mastered every milestone in your Trophy Cabinet."
                                    },
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8),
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
                                    color = if (badge.isUnlocked) Color(0xFF1E1B4B) else Color(0xFF0F172A),
                                    border = BorderStroke(
                                        1.dp,
                                        if (badge.isUnlocked) Color(0xFFF59E0B).copy(alpha = 0.55f) else Color(0xFF334155)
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
                                                            listOf(Color(0xFF1E293B), Color(0xFF334155))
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
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                                                )

                                                if (badge.isUnlocked) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = EmeraldSuccess.copy(alpha = 0.2f),
                                                        border = BorderStroke(0.8.dp, EmeraldSuccess.copy(alpha = 0.6f))
                                                    ) {
                                                        Text(
                                                            "UNLOCKED",
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontSize = 9.sp,
                                                            color = Color(0xFF6EE7B7),
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                } else {
                                                    Text(
                                                        text = "$pct%",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFFCD34D)
                                                    )
                                                }
                                            }

                                            Text(
                                                text = badge.description,
                                                fontSize = 11.sp,
                                                color = Color(0xFF94A3B8),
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
                                                    color = AmberGold,
                                                    trackColor = Color(0xFF1E293B)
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
            containerColor = Color(0xFF0F172A),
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
                                    Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF334155)))
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(badge.iconEmoji, fontSize = 24.sp)
                    }
                    Column {
                        Text(
                            text = badge.title,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                        Text(
                            text = if (badge.isUnlocked) "Honor Unlocked" else "$pct% Progress Complete",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (badge.isUnlocked) Color(0xFF6EE7B7) else Color(0xFFFCD34D)
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = badge.description,
                        fontSize = 13.sp,
                        color = Color(0xFFCBD5E1)
                    )
                    LinearProgressIndicator(
                        progress = { badge.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (badge.isUnlocked) EmeraldSuccess else AmberGold,
                        trackColor = Color(0xFF1E293B)
                    )
                    Text(
                        text = if (badge.isUnlocked) {
                            "Congratulations! This honor is permanently displayed in your Scholar Cabinet."
                        } else {
                            "Complete AI Speaking drills, daily missions, and stages to push this honor to 100%."
                        },
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedBadge = null }) {
                    Text("Got it", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Edit Display Name Dialog
    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = Color(0xFF1E1B4B),
            title = {
                Text("Edit Display Name", fontWeight = FontWeight.ExtraBold, color = Color.White)
            },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    label = { Text("Your Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFA78BFA),
                        unfocusedBorderColor = Color(0xFF64748B),
                        focusedLabelColor = Color(0xFFC4B5FD),
                        unfocusedLabelColor = Color(0xFF94A3B8)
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
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = Color(0xFFCBD5E1))
                }
            }
        )
    }

    // Profile Quick Settings Dialog
    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = Color(0xFF1E1B4B),
            title = {
                Text("Profile Settings", fontWeight = FontWeight.ExtraBold, color = Color.White)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${user.name} • ${user.studentClass.ifBlank { "Batch Alpha" }}",
                        fontSize = 13.sp,
                        color = Color(0xFFCBD5E1)
                    )
                    Button(
                        onClick = {
                            showSettingsDialog = false
                            draftName = user.name
                            showEditNameDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Display Name")
                    }
                    OutlinedButton(
                        onClick = {
                            showSettingsDialog = false
                            viewModel.triggerCloudSync(force = true)
                            Toast.makeText(context, "Syncing latest progress...", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, Color(0xFF93C5FD).copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color(0xFF93C5FD), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync Cloud Progress", color = Color(0xFFE0F2FE))
                    }
                    Button(
                        onClick = {
                            showSettingsDialog = false
                            viewModel.logout()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Logout", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text("Close", color = Color(0xFFCBD5E1))
                }
            }
        )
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
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color.White)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = color.copy(alpha = 0.2f),
                    border = BorderStroke(0.5.dp, color.copy(alpha = 0.5f))
                ) {
                    Text(cefrBadge, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                }
                Text("$score%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
            }
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = Color(0xFF1E293B)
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
                    tint = if (isDone) Color(0xFF4ADE80) else Color(0xFFCBD5E1),
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    lineHeight = 15.sp,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                reward,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDone) Color(0xFF86EFAC) else Color(0xFF93C5FD),
                maxLines = 1,
                softWrap = false
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF1E1B4B).copy(alpha = 0.85f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0.05f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (isDone) {
                            Brush.horizontalGradient(listOf(Color(0xFF22C55E), Color(0xFF4ADE80), Color(0xFF86EFAC)))
                        } else {
                            Brush.horizontalGradient(listOf(Color(0xFF2563EB), Color(0xFF38BDF8), Color(0xFF7DD3FC)))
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
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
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
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.2.dp, borderColor.copy(alpha = 0.75f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(emoji, fontSize = 26.sp)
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

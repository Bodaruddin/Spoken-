package com.example.ui.screens.student

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DailyMissionState
import com.example.data.model.EngagementCatalog
import com.example.data.model.StudentManagementInfo
import com.example.data.model.TeacherKudos
import com.example.data.model.WordOfTheDay
import com.example.ui.theme.*

@Composable
fun TeacherKudosBannerCard(
    kudos: TeacherKudos,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(200)),
        modifier = modifier
    ) {
        PastelGlassCard(
            shape = RoundedCornerShape(24.dp),
            backgroundBrush = Brush.horizontalGradient(
                listOf(Color(0xFFFFF7D6), Color(0xFFFFE7F3), Color(0xFFEDE9FE))
            ),
            borderColor = Color(0xFFF59E0B).copy(alpha = 0.72f),
            elevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_teacher_kudos_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.dp, Color(0xFFF59E0B), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(kudos.emoji.ifBlank { "🌟" }, fontSize = 24.sp)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFD97706)
                    ) {
                        Text(
                            text = "SHOUTOUT FROM ${kudos.senderName.uppercase()}",
                            fontFamily = BodyFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = kudos.sticker,
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PastelTokens.DeepIndigoText
                    )
                    if (kudos.message.isNotBlank()) {
                        Text(
                            text = kudos.message,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF4B377B),
                            lineHeight = 16.sp
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_kudos_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss shoutout",
                        tint = PastelTokens.MidVioletText
                    )
                }
            }
        }
    }
}

@Composable
fun DailyMissionsCard(
    missionState: DailyMissionState,
    streakFreezes: Int,
    onClaimMission: (String) -> Unit,
    onClaimChest: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenPractice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val specs = EngagementCatalog.DAILY_MISSION_SPECS
    val completedCount = specs.count { missionState.progressFor(it.id) >= it.target }
    val allClaimed = specs.all { it.id in missionState.claimedMissionIds }

    PastelGlassCard(
        shape = RoundedCornerShape(24.dp),
        backgroundBrush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF4ECFF).copy(alpha = 0.94f))
        ),
        borderColor = PastelTokens.CardBorderStrong,
        elevation = 7.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_daily_missions_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PastelTokens.PrimaryPurpleGrad),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🎯", fontSize = 18.sp)
                    }
                    Column {
                        Text(
                            text = "Daily Missions",
                            fontFamily = DisplayFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            text = "$completedCount / ${specs.size} completed today",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PastelTokens.MidVioletText
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFFE0F2FE),
                    border = BorderStroke(1.dp, Color(0xFF7DD3FC))
                ) {
                    Text(
                        text = "🧊 $streakFreezes Freeze",
                        fontFamily = BodyFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0369A1),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            specs.forEach { spec ->
                val progress = missionState.progressFor(spec.id).coerceAtMost(spec.target)
                val isDone = progress >= spec.target
                val isClaimed = spec.id in missionState.claimedMissionIds
                val fraction by animateFloatAsState(
                    targetValue = (progress.toFloat() / spec.target.toFloat()).coerceIn(0f, 1f),
                    animationSpec = tween(420),
                    label = "mission_progress_${spec.id}"
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        isClaimed -> Color(0xFFECFDF5)
                        isDone -> Color(0xFFFFFBEB)
                        else -> Color(0xFFF9F6FF)
                    },
                    border = BorderStroke(
                        1.1.dp,
                        when {
                            isClaimed -> Color(0xFF6EE7B7)
                            isDone -> Color(0xFFFCD34D)
                            else -> PastelTokens.CardBorder
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(spec.emoji, fontSize = 20.sp)

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = spec.title,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "+${spec.xpReward} XP • +${spec.coinReward} Coins  ($progress/${spec.target})",
                                fontFamily = BodyFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PastelTokens.MidVioletText
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFFE5D9FA))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (isClaimed) Brush.horizontalGradient(
                                                listOf(Color(0xFF10B981), Color(0xFF059669))
                                            ) else PastelTokens.PrimaryPurpleGrad
                                        )
                                )
                            }
                        }

                        when {
                            isClaimed -> {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFFD1FAE5)
                                ) {
                                    Text(
                                        text = "✓ Done",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF047857),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            isDone -> {
                                Button(
                                    onClick = { onClaimMission(spec.id) },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFD97706),
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("claim_mission_${spec.id}")
                                ) {
                                    Text("Claim", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                }
                            }
                            else -> {
                                OutlinedButton(
                                    onClick = {
                                        if (spec.id == "speaking_turns") onOpenPractice() else onOpenGames()
                                    },
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, PastelTokens.RoyalPurple.copy(alpha = 0.55f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("go_mission_${spec.id}")
                                ) {
                                    Text("Go", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PastelTokens.RoyalPurple)
                                }
                            }
                        }
                    }
                }
            }

            // Daily Bonus Chest
            Button(
                onClick = onClaimChest,
                enabled = allClaimed && !missionState.chestClaimed,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF7C3AED),
                    contentColor = Color.White,
                    disabledContainerColor = if (missionState.chestClaimed) Color(0xFFD1FAE5) else Color(0xFFEDE9FE),
                    disabledContentColor = if (missionState.chestClaimed) Color(0xFF047857) else PastelTokens.MidVioletText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("claim_daily_chest_btn")
            ) {
                Text(
                    text = when {
                        missionState.chestClaimed -> "🎁 Daily Bonus Chest Claimed!"
                        allClaimed -> "🎁 Open Daily Bonus Chest (+${EngagementCatalog.DAILY_CHEST_XP} XP • +${EngagementCatalog.DAILY_CHEST_COINS} Coins)"
                        else -> "🔒 Finish & Claim All 3 for Bonus Chest (+${EngagementCatalog.DAILY_CHEST_XP} XP)"
                    },
                    fontFamily = DisplayFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = when {
                        missionState.chestClaimed -> Color(0xFF047857)
                        allClaimed -> Color.White
                        else -> PastelTokens.MidVioletText
                    }
                )
            }
        }
    }
}

@Composable
fun WordOfTheDayCard(
    word: WordOfTheDay,
    claimedToday: Boolean,
    onListen: () -> Unit,
    onClaimBonus: () -> Unit,
    modifier: Modifier = Modifier
) {
    PastelGlassCard(
        shape = RoundedCornerShape(24.dp),
        backgroundBrush = Brush.verticalGradient(
            listOf(Color(0xFFEFF6FF), Color(0xFFF5F3FF))
        ),
        borderColor = Color(0xFF93C5FD),
        elevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_word_of_day_card")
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
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF1D4ED8)
                ) {
                    Text(
                        text = "✨ WORD OF THE DAY",
                        fontFamily = BodyFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = word.partOfSpeech,
                    fontFamily = BodyFontFamily,
                    fontSize = 11.sp,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1E40AF)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = word.word,
                        fontFamily = DisplayFontFamily,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PastelTokens.DeepIndigoText
                    )
                    Text(
                        text = word.phonetic,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF3730A3)
                    )
                }
                FilledTonalIconButton(
                    onClick = onListen,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color(0xFFDBEAFE),
                        contentColor = Color(0xFF1D4ED8)
                    ),
                    modifier = Modifier.testTag("word_of_day_listen_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Listen to ${word.word}"
                    )
                }
            }

            Text(
                text = word.meaning,
                fontFamily = BodyFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = PastelTokens.DeepIndigoText
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, Color(0xFFBFDBFE))
            ) {
                Text(
                    text = "“${word.exampleSentence}”",
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    fontStyle = FontStyle.Italic,
                    color = Color(0xFF334155),
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                )
            }

            Button(
                onClick = onClaimBonus,
                enabled = !claimedToday,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2563EB),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFFD1FAE5),
                    disabledContentColor = Color(0xFF047857)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("word_of_day_claim_btn")
            ) {
                Text(
                    text = if (claimedToday) {
                        "✓ Daily Word Learned Today"
                    } else {
                        "Mark Learned & Claim +${EngagementCatalog.WORD_OF_DAY_XP} XP • +${EngagementCatalog.WORD_OF_DAY_COINS} Coins"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (claimedToday) Color(0xFF047857) else Color.White
                )
            }
        }
    }
}

@Composable
fun StudentOfTheWeekCard(
    starStudent: StudentManagementInfo,
    studentClass: String,
    isCurrentUser: Boolean,
    onOpenLeaderboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    PastelGlassCard(
        shape = RoundedCornerShape(22.dp),
        backgroundBrush = Brush.horizontalGradient(
            listOf(Color(0xFFFFFBEB), Color(0xFFFEF3C7))
        ),
        borderColor = Color(0xFFF59E0B).copy(alpha = 0.7f),
        elevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onOpenLeaderboard() }
            .testTag("home_student_of_week_card")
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
                    .background(Color.White)
                    .border(2.dp, Color(0xFFF59E0B), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(starStudent.avatarEmoji.ifBlank { "🎓" }, fontSize = 24.sp)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (studentClass.isNotBlank()) "🏆 Star of $studentClass" else "🏆 Student of the Week",
                    fontFamily = BodyFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF92400E)
                )
                Text(
                    text = if (isCurrentUser) "${starStudent.name} (You!)" else starStudent.name,
                    fontFamily = DisplayFontFamily,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF78350F),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "⭐ ${formatAvatarPointsFull(starStudent.xpPoints)} XP • 🔥 ${starStudent.streakDays}d streak",
                    fontFamily = BodyFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF92400E)
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "View Leaderboard",
                tint = Color(0xFFB45309),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun StreakProtectionCard(
    streakDays: Int,
    streakFreezes: Int,
    coins: Int,
    totalKudos: Int,
    onBuyFreeze: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cost = EngagementCatalog.STREAK_FREEZE_COST_COINS
    val canAfford = coins >= cost

    PastelGlassCard(
        shape = RoundedCornerShape(24.dp),
        backgroundBrush = Brush.verticalGradient(
            listOf(Color(0xFFE0F2FE), Color(0xFFF5F3FF))
        ),
        borderColor = Color(0xFF7DD3FC),
        elevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_streak_protection_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🧊 Streak Shield & Milestones",
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PastelTokens.DeepIndigoText
                    )
                    Text(
                        text = "Freezes protect your streak if you miss a day • $totalKudos Kudos earned",
                        fontFamily = BodyFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF334155)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White,
                    border = BorderStroke(1.2.dp, Color(0xFF38BDF8))
                ) {
                    Text(
                        text = "🧊 $streakFreezes",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0369A1),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EngagementCatalog.STREAK_MILESTONES.forEach { target ->
                    val unlocked = streakDays >= target
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (unlocked) Color(0xFFFEF3C7) else Color.White.copy(alpha = 0.72f),
                        border = BorderStroke(
                            1.2.dp,
                            if (unlocked) Color(0xFFF59E0B) else Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(if (unlocked) "🔥" else "🔒", fontSize = 15.sp)
                            Text(
                                text = "${target}d",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (unlocked) Color(0xFF92400E) else Color(0xFF64748B)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onBuyFreeze,
                enabled = canAfford,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0284C7),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFFE2E8F0),
                    disabledContentColor = Color(0xFF475569)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("buy_streak_freeze_btn")
            ) {
                Text(
                    text = if (canAfford) {
                        "🧊 Buy Streak Freeze ($cost Coins • You have $coins)"
                    } else {
                        "Need $cost Coins for Streak Freeze (Have $coins)"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (canAfford) Color.White else Color(0xFF475569)
                )
            }
        }
    }
}

@Composable
fun SendKudosDialog(
    student: StudentManagementInfo,
    isSending: Boolean,
    onDismiss: () -> Unit,
    onSend: (emoji: String, sticker: String, message: String) -> Unit
) {
    var selectedPresetIdx by remember { mutableIntStateOf(0) }
    val selectedPreset = EngagementCatalog.KUDOS_PRESETS[selectedPresetIdx]
    var note by remember { mutableStateOf(selectedPreset.third) }

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "🌟 Send Kudos to ${student.name}",
                    fontFamily = DisplayFontFamily,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PastelTokens.DeepIndigoText
                )
                Text(
                    text = "Appears as a celebratory shoutout on their Home screen",
                    fontFamily = BodyFontFamily,
                    fontSize = 11.5.sp,
                    color = PastelTokens.MidVioletText
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(EngagementCatalog.KUDOS_PRESETS.indices.toList()) { idx ->
                            val (emoji, title, defaultMsg) = EngagementCatalog.KUDOS_PRESETS[idx]
                            val isSelected = idx == selectedPresetIdx
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedPresetIdx = idx
                                    note = defaultMsg
                                },
                                label = {
                                    Text(
                                        text = "$emoji $title",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else PastelTokens.DeepIndigoText
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = PastelTokens.BgSoftLavender,
                                    selectedContainerColor = PastelTokens.RoyalPurple
                                ),
                                modifier = Modifier.testTag("kudos_preset_$idx")
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(180) },
                        label = { Text("Encouraging Message", color = PastelTokens.MidVioletText) },
                        minLines = 2,
                        maxLines = 4,
                        textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kudos_message_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(selectedPreset.first, selectedPreset.second, note) },
                enabled = !isSending,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFD97706),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("send_kudos_confirm_btn")
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text("Send Shoutout", fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSending
            ) {
                Text("Cancel", color = PastelTokens.MidVioletText, fontWeight = FontWeight.Bold)
            }
        }
    )
}

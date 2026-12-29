package com.example.ui.screens.student

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.LeaderboardUser
import com.example.ui.MainViewModel
import com.example.ui.StudentTab
import com.example.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StudentLeaderboardScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val profile by viewModel.studentProfile.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val leaderboard by viewModel.leaderboard.collectAsState()
    val academicClasses by viewModel.academicClasses.collectAsState()
    val selectedStudentAvatarId by viewModel.selectedStudentAvatarId.collectAsState()
    val studentAvatarsById by viewModel.studentAvatarsById.collectAsState()
    var selectedCohort by remember { mutableStateOf("All Classes") }
    var searchQuery by remember { mutableStateOf("") }

    fun resolveLeaderboardAvatar(entry: LeaderboardUser): Int? {
        val chosenId = if (entry.isCurrentUser) {
            selectedStudentAvatarId ?: studentAvatarsById[entry.studentId]
        } else {
            studentAvatarsById[entry.studentId]
        }
        return findStudentAvatarDrawable(chosenId)
    }

    val cohortTabs = remember(academicClasses) {
        listOf("All Classes") + academicClasses
    }

    val filteredLeaderboard = remember(leaderboard, selectedCohort, searchQuery) {
        val cohortFiltered = if (selectedCohort == "All Classes") {
            leaderboard
        } else {
            leaderboard.filter {
                it.studentClass.equals(selectedCohort, ignoreCase = true) ||
                it.studentClass.contains(selectedCohort, ignoreCase = true)
            }
        }.mapIndexed { idx, user ->
            user.copy(rank = idx + 1)
        }

        if (searchQuery.isBlank()) cohortFiltered
        else cohortFiltered.filter {
            it.name.contains(searchQuery.trim(), ignoreCase = true) ||
            it.studentClass.contains(searchQuery.trim(), ignoreCase = true)
        }
    }

    val top1 = filteredLeaderboard.getOrNull(0)
    val top2 = filteredLeaderboard.getOrNull(1)
    val top3 = filteredLeaderboard.getOrNull(2)

    val myIndex = filteredLeaderboard.indexOfFirst { it.isCurrentUser }
    val myRank = if (myIndex >= 0) myIndex + 1 else null

    LaunchedEffect(Unit) {
        viewModel.refreshOwnStudentXpIfNeeded(force = false)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
            .testTag("student_leaderboard_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Shared Brand Header
        item {
            StudentBrandHeader(
                xpPoints = profile.xpPoints,
                avatarRes = resolveStudentAvatarDrawable(selectedStudentAvatarId),
                lightTextOnDarkHeader = false,
                onAvatarClick = { viewModel.selectStudentTab(StudentTab.PROFILE) }
            )
        }

        // 1. Pastel Trophy Hero Banner Card
        item {
            PastelGlassCard(
                shape = RoundedCornerShape(26.dp),
                backgroundBrush = Brush.horizontalGradient(
                    listOf(Color(0xFFFFFFFF).copy(alpha = 0.96f), Color(0xFFF3E7FF).copy(alpha = 0.96f))
                ),
                borderColor = PastelTokens.CardBorderStrong,
                elevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("leaderboard_hero_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.trophy_laurel_3d_1797765877626),
                        contentDescription = "Championship Trophy",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(64.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Leaderboard",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 21.sp,
                            color = PastelTokens.DeepIndigoText,
                            maxLines = 1
                        )
                        Text(
                            text = "Compete • Improve • Be the Best!",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PastelTokens.MidVioletText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Glossy Purple "Your Rank #X" Pill
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.4.dp, Color.White.copy(alpha = 0.78f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(PastelTokens.PrimaryPurpleVerticalGrad)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text("👑", fontSize = 10.sp)
                                Text(
                                    text = "Your Rank",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.92f)
                                )
                            }
                            Text(
                                text = if (myRank != null) "#$myRank" else "--",
                                fontFamily = DisplayFontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // 2. 3D Stepped Glossy Purple Champions Podium with Sunburst Rays & Selected Avatars
        if (filteredLeaderboard.isNotEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    // Soft pastel sunburst rays behind top 3
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .align(Alignment.BottomCenter)
                    ) {
                        val center = Offset(size.width / 2f, size.height * 0.45f)
                        val radius = size.width * 0.75f
                        val rayCount = 14
                        for (i in 0 until rayCount) {
                            val angle1 = (i * (360f / rayCount)) * (Math.PI / 180.0)
                            val angle2 = angle1 + (12.0 * Math.PI / 180.0)
                            val path = Path().apply {
                                moveTo(center.x, center.y)
                                lineTo(
                                    (center.x + radius * cos(angle1)).toFloat(),
                                    (center.y + radius * sin(angle1)).toFloat()
                                )
                                lineTo(
                                    (center.x + radius * cos(angle2)).toFloat(),
                                    (center.y + radius * sin(angle2)).toFloat()
                                )
                                close()
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFFFFFFFF).copy(alpha = 0.36f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // 2nd Place (Left, Silver)
                        if (top2 != null) {
                            LeaderboardPodiumPillar(
                                rank = 2,
                                name = top2.name,
                                emoji = top2.avatarEmoji,
                                avatarRes = resolveLeaderboardAvatar(top2),
                                xp = "${top2.xp} XP",
                                streak = "${top2.streak}d",
                                medal = "2nd",
                                league = top2.league,
                                badgeColor = Color(0xFF94A3B8),
                                containerColor = Color(0xFFA064FF),
                                borderColor = Color(0xFFCBD5E1),
                                isCurrentUser = top2.isCurrentUser,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }

                        // 1st Place (Center, Elevated Gold + Crown)
                        if (top1 != null) {
                            LeaderboardPodiumPillar(
                                rank = 1,
                                name = top1.name,
                                emoji = top1.avatarEmoji,
                                avatarRes = resolveLeaderboardAvatar(top1),
                                xp = "${top1.xp} XP",
                                streak = "${top1.streak}d",
                                medal = "1st",
                                league = top1.league,
                                badgeColor = PastelTokens.SunnyGold,
                                containerColor = PastelTokens.VibrantViolet,
                                borderColor = PastelTokens.SunnyGold,
                                isFirst = true,
                                isCurrentUser = top1.isCurrentUser,
                                modifier = Modifier.weight(1.18f)
                            )
                        }

                        // 3rd Place (Right, Bronze)
                        if (top3 != null) {
                            LeaderboardPodiumPillar(
                                rank = 3,
                                name = top3.name,
                                emoji = top3.avatarEmoji,
                                avatarRes = resolveLeaderboardAvatar(top3),
                                xp = "${top3.xp} XP",
                                streak = "${top3.streak}d",
                                medal = "3rd",
                                league = top3.league,
                                badgeColor = Color(0xFFEA8B4F),
                                containerColor = Color(0xFFA064FF),
                                borderColor = Color(0xFFEA8B4F),
                                isCurrentUser = top3.isCurrentUser,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 3. Filter Pills Row (Top Players / Dynamic Classes)
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(cohortTabs) { cohort ->
                    val isSelected = selectedCohort == cohort
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) Color.Transparent else Color.White.copy(alpha = 0.94f),
                        border = BorderStroke(
                            1.2.dp,
                            if (isSelected) Color.White.copy(alpha = 0.78f) else PastelTokens.CardBorder
                        ),
                        shadowElevation = if (isSelected) 6.dp else 2.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .then(
                                if (isSelected) Modifier.background(PastelTokens.PrimaryPurpleGrad)
                                else Modifier
                            )
                            .clickable { selectedCohort = cohort }
                            .testTag("cohort_tab_${cohort.lowercase().replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (cohort == "All Classes") Icons.Rounded.EmojiEvents else Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = if (isSelected) Color.White else PastelTokens.RoyalPurple,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (cohort == "All Classes") "Top Players" else cohort,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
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

        // 4. Compact Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = BodyFontFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = PastelTokens.DeepIndigoText
                ),
                placeholder = {
                    Text(
                        "Search classmates by name or class...",
                        fontSize = 12.5.sp,
                        color = PastelTokens.MutedLavenderText
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = PastelTokens.RoyalPurple,
                        modifier = Modifier.size(19.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Clear",
                                tint = PastelTokens.MidVioletText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White.copy(alpha = 0.94f),
                    focusedBorderColor = PastelTokens.VibrantViolet,
                    unfocusedBorderColor = PastelTokens.CardBorder,
                    focusedTextColor = PastelTokens.DeepIndigoText,
                    unfocusedTextColor = PastelTokens.DeepIndigoText,
                    cursorColor = PastelTokens.RoyalPurple
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("leaderboard_search_input")
            )
        }

        // 5. Rank List Rows (showing every student's selected portrait avatar!)
        items(filteredLeaderboard) { student ->
            val isUser = student.isCurrentUser
            val cleanName = student.name.replace(" (You)", "").replace("(You)", "").trim()
            val studentAvatarRes = resolveLeaderboardAvatar(student)

            PastelGlassCard(
                shape = RoundedCornerShape(50),
                backgroundBrush = if (isUser) {
                    Brush.horizontalGradient(listOf(Color(0xFFFCDDF5), Color(0xFFF3D0FE)))
                } else {
                    Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF6EEFF).copy(alpha = 0.95f)))
                },
                borderColor = if (isUser) PastelTokens.CandyPink else PastelTokens.CardBorder,
                borderWidth = if (isUser) 1.6.dp else 1.2.dp,
                elevation = if (isUser) 6.dp else 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_rank_${student.rank}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Circular Lavender Rank Badge
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isUser) PastelTokens.PrimaryPurpleVerticalGrad
                                    else Brush.verticalGradient(listOf(PastelTokens.TintLavenderBg, Color(0xFFDFD1FF)))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${student.rank}",
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isUser) Color.White else PastelTokens.DeepIndigoText
                            )
                        }

                        // Student Selected Portrait Avatar (with emoji fallback)
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(PastelTokens.TintLavenderBg)
                                .border(
                                    width = if (isUser) 2.dp else 1.5.dp,
                                    color = if (isUser) PastelTokens.CandyPinkDeep else Color.White,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (studentAvatarRes != null) {
                                Image(
                                    painter = painterResource(id = studentAvatarRes),
                                    contentDescription = "$cleanName avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            } else {
                                Text(student.avatarEmoji, fontSize = 22.sp)
                            }
                        }

                        // Name & Subtitle
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isUser) "You ($cleanName)" else cleanName,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${student.studentClass} • 🔥 ${student.streak}d",
                                fontFamily = BodyFontFamily,
                                fontSize = 10.5.sp,
                                color = PastelTokens.MidVioletText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Golden Star + XP
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = PastelTokens.SunnyGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "${student.xp} XP",
                            fontFamily = DisplayFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PastelTokens.DeepIndigoText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (filteredLeaderboard.isEmpty()) {
            item {
                PastelGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("🏆", fontSize = 32.sp)
                        Text(
                            text = "No matching students",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = PastelTokens.DeepIndigoText
                        )
                        Text(
                            text = "Try switching cohort to ${currentUser.studentClass} or All Classes.",
                            fontSize = 12.sp,
                            color = PastelTokens.MidVioletText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LeaderboardPodiumPillar(
    rank: Int,
    name: String,
    emoji: String,
    xp: String,
    streak: String,
    medal: String,
    league: String,
    badgeColor: Color,
    containerColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    @DrawableRes avatarRes: Int? = null,
    isFirst: Boolean = false,
    isCurrentUser: Boolean = false
) {
    val cleanName = name.replace(" (You)", "").replace("(You)", "").trim()
    val avatarSize = if (isFirst) 80.dp else 64.dp
    val blockHeight = if (isFirst) 84.dp else 64.dp
    val ribbonBg = when (rank) {
        1 -> Brush.horizontalGradient(listOf(Color(0xFFFFD94A), Color(0xFFFFA51F)))
        2 -> Brush.horizontalGradient(listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8)))
        else -> Brush.horizontalGradient(listOf(Color(0xFFF5A362), Color(0xFFD96E26)))
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        if (isFirst) {
            Text(
                text = "👑",
                fontSize = 26.sp,
                modifier = Modifier.offset(y = 8.dp)
            )
        } else {
            Spacer(Modifier.height(14.dp))
        }

        // Circular Avatar + Metallic Ring + Ribbon Label
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.padding(bottom = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = 10.dp)
                    .size(avatarSize)
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = borderColor.copy(alpha = 0.55f),
                        spotColor = borderColor.copy(alpha = 0.55f)
                    )
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(3.5.dp, borderColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (avatarRes != null) {
                    Image(
                        painter = painterResource(id = avatarRes),
                        contentDescription = "$cleanName avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                } else {
                    Text(emoji, fontSize = if (isFirst) 34.sp else 28.sp)
                }
            }

            // Rank Ribbon Pill ("1st", "2nd", "3rd")
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.9f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(ribbonBg)
            ) {
                Text(
                    text = medal,
                    fontFamily = DisplayFontFamily,
                    fontSize = if (isFirst) 12.sp else 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (rank == 1) Color(0xFF4B2800) else Color.White,
                    modifier = Modifier.padding(horizontal = if (isFirst) 14.dp else 11.dp, vertical = 2.dp)
                )
            }
        }

        // 3D Stepped Glossy Violet Podium Block
        Surface(
            shape = RoundedCornerShape(
                topStart = if (rank == 1) 16.dp else 12.dp,
                topEnd = if (rank == 1) 16.dp else 12.dp,
                bottomStart = 6.dp,
                bottomEnd = 6.dp
            ),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
            shadowElevation = if (isFirst) 10.dp else 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(blockHeight)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isFirst) PastelTokens.PodiumPurpleGrad else PastelTokens.PodiumSideGrad)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = cleanName,
                    fontFamily = DisplayFontFamily,
                    fontSize = if (isFirst) 12.5.sp else 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = PastelTokens.SunnyGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = xp,
                        fontFamily = BodyFontFamily,
                        fontSize = if (isFirst) 11.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.96f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}


@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens.student

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.*
import com.example.data.repository.AdventureDataDefaults
import com.example.ui.MainViewModel
import com.example.ui.SpeakingSubTab
import com.example.ui.theme.*
import com.example.util.AdventureMissionHelper

@Composable
fun EnglishAdventureScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val worlds by viewModel.adventureWorlds.collectAsState()
    val progress by viewModel.adventureProgress.collectAsState()
    val badges by viewModel.adventureBadges.collectAsState()
    val leaderboard by viewModel.adventureLeaderboard.collectAsState()

    val selectedWorld by viewModel.selectedAdventureWorld.collectAsState()
    val activeLevel by viewModel.activeAdventureLevel.collectAsState()
    val activeMission by viewModel.activeAdventureMission.collectAsState()

    val mainVocabWorld = worlds.find { it.id == "world_vocab" }
        ?: worlds.firstOrNull()
        ?: AdventureDataDefaults.createDefaultWorlds().first()

    // The student adventure screen defaults to the primary realm containing all existing games and teacher additions
    val currentWorld = if (selectedWorld != null && worlds.any { it.id == selectedWorld?.id }) {
        val matched = worlds.first { it.id == selectedWorld?.id }
        if (matched.levels.isNotEmpty()) matched else mainVocabWorld
    } else {
        mainVocabWorld
    }

    // Modal dialog controls
    var showWorldMapDialog by remember { mutableStateOf(false) }
    var showLeaderboardDialog by remember { mutableStateOf(false) }
    var showBadgesDialog by remember { mutableStateOf(false) }
    var showChestRewardDialog by remember { mutableStateOf(false) }
    var activeChestWorld by remember { mutableStateOf<AdventureWorld?>(null) }
    var lockedSnackbarMsg by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (activeMission != null) {
            viewModel.exitAdventureMission()
        } else if (showWorldMapDialog || showLeaderboardDialog || showBadgesDialog || showChestRewardDialog) {
            showWorldMapDialog = false
            showLeaderboardDialog = false
            showBadgesDialog = false
            showChestRewardDialog = false
        } else {
            viewModel.selectSpeakingSubTab(SpeakingSubTab.TOPICS_ROADMAP)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("english_adventure_screen")
    ) {
        GamePastelBackdrop()

        // If an active quest is running, show the Interactive Mission Player with live-resolved state
        val resolvedWorld = worlds.firstOrNull { it.id == selectedWorld?.id }
            ?: selectedWorld
            ?: currentWorld
        val resolvedLevel = activeLevel?.let { lvl ->
            resolvedWorld.levels.firstOrNull { it.id == lvl.id } ?: lvl
        }
        val resolvedMission = activeMission?.let { m ->
            resolvedLevel?.missions?.firstOrNull { it.id == m.id } ?: m
        }
        if (resolvedMission != null && resolvedLevel != null) {
            AdventureMissionPlayer(
                world = resolvedWorld,
                level = resolvedLevel,
                mission = resolvedMission,
                viewModel = viewModel,
                onClose = { viewModel.exitAdventureMission() },
                onNextMission = {
                    val missions = resolvedLevel.missions
                    val currentIndex = missions.indexOfFirst { it.id == resolvedMission.id }
                    val nextM = if (currentIndex >= 0) missions.getOrNull(currentIndex + 1) else null
                    if (nextM != null) {
                        viewModel.startAdventureMission(nextM)
                    } else {
                        viewModel.exitAdventureMission()
                    }
                }
            )
        } else {
            // MAIN SCREEN MATCHING SCREENSHOT EXACTLY (All challenges placed below one by one)
            AdventureMainView(
                currentWorld = currentWorld,
                worlds = worlds,
                progress = progress,
                onBack = { viewModel.selectSpeakingSubTab(SpeakingSubTab.TOPICS_ROADMAP) },
                onOpenWorldMap = { showWorldMapDialog = true },
                onOpenLeaderboard = { showLeaderboardDialog = true },
                onOpenBadges = { showBadgesDialog = true },
                onOpenChest = { world ->
                    activeChestWorld = world
                    showChestRewardDialog = true
                },
                onSelectWorld = { world -> viewModel.selectAdventureWorld(world) },
                onLaunchLevel = { world, level ->
                    val sortedWorlds = if (worlds.isNotEmpty()) worlds.sortedBy { it.order } else AdventureDataDefaults.createDefaultWorlds()
                    val worldIndex = sortedWorlds.indexOfFirst { it.id == world.id }
                    val prevWorld = if (worldIndex > 0) sortedWorlds.getOrNull(worldIndex - 1) else null
                    val isPrevWorldCompleted = prevWorld == null || prevWorld.levels.all { lvl ->
                        lvl.isCompleted || (progress.levelStars[lvl.id] ?: 0) > 0 || progress.completedLevelIds.contains(lvl.id)
                    }
                    val isWorldUnlocked = world.isUnlocked || worldIndex == 0 || progress.unlockedWorldIds.contains(world.id) || progress.totalStars >= world.requiredTotalStars || isPrevWorldCompleted

                    val index = world.levels.indexOfFirst { it.id == level.id }
                    val prevLevel = if (index > 0) world.levels.getOrNull(index - 1) else null
                    val isPrevCompleted = prevLevel == null || prevLevel.isCompleted || (progress.levelStars[prevLevel.id] ?: 0) > 0 || progress.completedLevelIds.contains(prevLevel.id)
                    val isUnlocked = isWorldUnlocked && (level.isUnlocked || level.levelNumber == 1 || index == 0 || isPrevCompleted)

                    if (isUnlocked) {
                        viewModel.selectAdventureWorld(world)
                        viewModel.selectAdventureLevel(level)
                        val missions = if (level.missions.isNotEmpty()) level.missions else {
                            viewModel.ensureLevelHasMissions(world.id, level.id, level.title)
                        }
                        val missionToStart = missions.firstOrNull { it.id !in progress.completedMissionIds }
                            ?: missions.firstOrNull()
                        if (missionToStart != null) {
                            viewModel.startAdventureMission(missionToStart)
                        } else {
                            missions.firstOrNull()?.let { viewModel.startAdventureMission(it) }
                        }
                    } else {
                        if (!isWorldUnlocked) {
                            lockedSnackbarMsg = "Unlock ${world.name} by earning ${world.requiredTotalStars} stars!"
                        } else {
                            lockedSnackbarMsg = "Complete Level ${level.levelNumber - 1} to unlock ${level.title}!"
                        }
                    }
                }
            )
        }

        // World Map Selection Dialog
        if (showWorldMapDialog) {
            Dialog(
                onDismissRequest = { showWorldMapDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFFFAF5FF),
                    border = BorderStroke(2.dp, Color.White),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .fillMaxHeight(0.85f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(GamePastelColors.CardBgBrush)
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🗺️", fontSize = 24.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "English Adventure Worlds",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = GamePastelColors.InkDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { showWorldMapDialog = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(GamePastelColors.PillPurpleBrush)
                                        .border(1.2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Close",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(worlds.sortedBy { it.order }) { world ->
                                WorldCardItem(
                                    world = world,
                                    totalProgressStars = progress.totalStars,
                                    onClick = {
                                        viewModel.selectAdventureWorld(world)
                                        showWorldMapDialog = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Leaderboard Dialog
        if (showLeaderboardDialog) {
            Dialog(
                onDismissRequest = { showLeaderboardDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFFFAF5FF),
                    border = BorderStroke(2.dp, Color.White),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .fillMaxHeight(0.85f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(GamePastelColors.CardBgBrush)
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🏆", fontSize = 24.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Adventure Leaderboard",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = GamePastelColors.InkDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { showLeaderboardDialog = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(GamePastelColors.PillPurpleBrush)
                                        .border(1.2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Close",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            AdventureLeaderboardView(leaderboard = leaderboard)
                        }
                    }
                }
            }
        }

        // Badges & Rewards Dialog
        if (showBadgesDialog) {
            Dialog(
                onDismissRequest = { showBadgesDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFFFAF5FF),
                    border = BorderStroke(2.dp, Color.White),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .fillMaxHeight(0.85f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(GamePastelColors.CardBgBrush)
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🎖️", fontSize = 24.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Badges & Trophies",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = GamePastelColors.InkDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { showBadgesDialog = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(GamePastelColors.PillPurpleBrush)
                                        .border(1.2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Close",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            AdventureBadgesView(badges = badges, totalStars = progress.totalStars)
                        }
                    }
                }
            }
        }

        // Chest Loot Reward Dialog
        if (showChestRewardDialog) {
            val targetChestWorld = activeChestWorld ?: currentWorld
            val isChestClaimed = progress.claimedChestWorldIds.contains(targetChestWorld.id)
            val completedTasksCount = targetChestWorld.levels.count { lvl ->
                lvl.isCompleted ||
                    (progress.levelStars[lvl.id] ?: 0) > 0 ||
                    progress.completedLevelIds.contains(lvl.id)
            }
            val totalTasksCount = targetChestWorld.levels.size
            val isAllTasksCompleted = totalTasksCount > 0 && completedTasksCount >= totalTasksCount

            AlertDialog(
                onDismissRequest = { showChestRewardDialog = false },
                icon = {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_adventure_chest),
                            contentDescription = "Chest",
                            modifier = Modifier
                                .size(82.dp)
                                .graphicsLayer {
                                    alpha = if (!isAllTasksCompleted && !isChestClaimed) 0.55f else 1f
                                }
                        )
                        if (!isAllTasksCompleted && !isChestClaimed) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.92f),
                                border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                                shadowElevation = 4.dp
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Treasure Locked",
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(22.dp)
                                )
                            }
                        }
                    }
                },
                title = {
                    Text(
                        when {
                            isChestClaimed -> "🎁 Treasure Already Claimed!"
                            !isAllTasksCompleted -> "🔒 Treasure Chest Locked!"
                            else -> "🌴 Island Treasure Unlocked!"
                        },
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (!isAllTasksCompleted && !isChestClaimed) Color(0xFFB45309) else GamePastelColors.InkDark,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center
                    )
                },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            when {
                                isChestClaimed ->
                                    "You have already collected this realm's treasure chest! Explore more challenges to discover more loot."
                                !isAllTasksCompleted ->
                                    "Complete all $totalTasksCount tasks in ${targetChestWorld.name} ($completedTasksCount/$totalTasksCount completed) to unlock and claim this treasure chest!"
                                else ->
                                    "Awesome work completing all $totalTasksCount tasks in ${targetChestWorld.name}! Claim your hidden captain's loot!"
                            },
                            fontFamily = BodyFontFamily,
                            color = GamePastelColors.InkMuted,
                            textAlign = TextAlign.Center,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                        if (!isAllTasksCompleted && !isChestClaimed) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFF3E8FF),
                                border = BorderStroke(1.dp, Color(0xFFD8B4FE))
                            ) {
                                Text(
                                    text = "Tasks Completed: $completedTasksCount / $totalTasksCount",
                                    color = Color(0xFF6D28D9),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFFFFBEB),
                                border = BorderStroke(1.2.dp, Color(0xFFF59E0B))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("🪙 +25 Coins", fontWeight = FontWeight.Bold, color = Color(0xFF92400E), fontSize = 12.5.sp)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFEFF6FF),
                                border = BorderStroke(1.2.dp, Color(0xFF38BDF8))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("⚡ +50 XP", fontWeight = FontWeight.Bold, color = Color(0xFF0369A1), fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    when {
                        isChestClaimed -> {
                            GamePastelPrimaryButton(
                                onClick = { showChestRewardDialog = false },
                                height = 48.dp
                            ) {
                                Text("Got It! 👍", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        !isAllTasksCompleted -> {
                            GamePastelSecondaryButton(
                                onClick = { showChestRewardDialog = false },
                                height = 48.dp,
                                modifier = Modifier.testTag("adventure_chest_locked_ok_btn")
                            ) {
                                Text("Complete Tasks First", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        else -> {
                            GamePastelPrimaryButton(
                                onClick = {
                                    viewModel.claimChestAdventureReward(targetChestWorld.id, 50, 25)
                                    showChestRewardDialog = false
                                },
                                height = 48.dp,
                                brush = Brush.horizontalGradient(
                                    listOf(Color(0xFF10B981), Color(0xFF059669))
                                ),
                                modifier = Modifier.testTag("adventure_claim_loot_btn")
                            ) {
                                Text("Claim Loot!", color = Color.White, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                },
                containerColor = Color(0xFFFAF5FF),
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.testTag("adventure_chest_dialog")
            )
        }

        // Locked Level Toast Snackbar
        lockedSnackbarMsg?.let { msg ->
            LaunchedEffect(msg) {
                kotlinx.coroutines.delay(2600)
                lockedSnackbarMsg = null
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GamePastelColors.ErrorBg,
                border = BorderStroke(1.5.dp, GamePastelColors.ErrorBorder),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 78.dp, start = 20.dp, end = 20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔒", fontSize = 16.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        msg,
                        color = GamePastelColors.ErrorInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
            }
        }
    }
}

/**
 * Main 3D Adventure Screen matching file_0000000088b48208b8c63b7a5b0feb87_cf80ca8f.png exactly
 */
@Composable
private fun AdventureMainView(
    currentWorld: AdventureWorld,
    worlds: List<AdventureWorld>,
    progress: AdventureProgress,
    onBack: () -> Unit,
    onOpenWorldMap: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenBadges: () -> Unit,
    onOpenChest: (AdventureWorld) -> Unit,
    onSelectWorld: (AdventureWorld) -> Unit,
    onLaunchLevel: (AdventureWorld, AdventureLevel) -> Unit
) {
    val listState = rememberLazyListState()
    val sortedWorlds = remember(worlds) {
        if (worlds.isNotEmpty()) worlds.sortedBy { it.order }
        else AdventureDataDefaults.createDefaultWorlds()
    }

    LaunchedEffect(currentWorld.id) {
        val worldIndex = sortedWorlds.indexOfFirst { it.id == currentWorld.id }
        if (worldIndex > 0) {
            var targetIndex = 3
            for (i in 0 until worldIndex) {
                targetIndex += 1 + sortedWorlds[i].levels.size + 1
            }
            listState.animateScrollToItem(targetIndex.coerceAtLeast(0))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Bright silky pastel purple-lavender wave backdrop
        GamePastelBackdrop()

        // 2. Scrollable adventure content
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("adventure_island_list"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // A. Glossy Pastel Header Bar
            item {
                GamePastelHeader(
                    title = "English Adventure",
                    subtitle = "Explore • Learn • Play • Win",
                    onBack = onBack,
                    leadingEmoji = "🧭",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    trailing = {
                        GamePastelXpPill(xpText = "${progress.totalXp} XP")
                    }
                )
            }

            // B. Hero Signboard Card framing the vibrant adventure banner
            item {
                GamePastelCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    cornerRadius = 26.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_adventure_banner),
                            contentDescription = "English Adventure - Explore Learn Play Win",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(122.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    // Resource Stat Capsules inside hero card footer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdventureStatCapsule(
                                icon = "⭐",
                                value = "${progress.totalStars}",
                                iconColor = Color(0xFFF59E0B)
                            )
                            AdventureStatCapsule(
                                icon = "🪙",
                                value = "${progress.totalCoins}",
                                iconColor = Color(0xFFD97706)
                            )
                            AdventureStatCapsule(
                                icon = "⚡",
                                value = "${progress.totalXp}",
                                iconColor = Color(0xFF0284C7)
                            )
                        }
                    }
                }
            }

            // C. Three Pastel Glass Action Buttons: World Map | Leaderboard | Badges & Rewards
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // World Map Button
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.94f),
                        border = BorderStroke(1.5.dp, Color(0xFFD8B4FE)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { onOpenWorldMap() }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("🗺️", fontSize = 14.sp)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "World Map",
                                fontFamily = DisplayFontFamily,
                                color = GamePastelColors.InkDark,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Leaderboard Button (Highlighted primary pink-violet gradient pill)
                    Box(
                        modifier = Modifier
                            .weight(1.12f)
                            .height(48.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(18.dp),
                                ambientColor = Color(0xFFB337F2).copy(alpha = 0.45f),
                                spotColor = Color(0xFF5B3AF5).copy(alpha = 0.45f)
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .background(GamePastelColors.PrimaryBtnBrush)
                            .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                            .clickable { onOpenLeaderboard() },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("🏆", fontSize = 14.sp)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Leaderboard",
                                fontFamily = DisplayFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Badges & Rewards Button
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.94f),
                        border = BorderStroke(1.5.dp, Color(0xFFD8B4FE)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .weight(1.16f)
                            .height(48.dp)
                            .clickable { onOpenBadges() }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("🎖️", fontSize = 14.sp)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Badges",
                                fontFamily = DisplayFontFamily,
                                color = GamePastelColors.InkDark,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // D. All realms and every challenge placed below one by one
            sortedWorlds.forEachIndexed { worldIndex, world ->
                val prevWorld = if (worldIndex > 0) sortedWorlds[worldIndex - 1] else null
                val isPrevWorldCompleted = prevWorld == null || prevWorld.levels.all { lvl ->
                    lvl.isCompleted || (progress.levelStars[lvl.id] ?: 0) > 0 || progress.completedLevelIds.contains(lvl.id)
                }
                val isWorldUnlocked = world.isUnlocked ||
                        worldIndex == 0 ||
                        progress.unlockedWorldIds.contains(world.id) ||
                        progress.totalStars >= world.requiredTotalStars ||
                        isPrevWorldCompleted

                // D1. Frosted Pastel Realm Banner Card
                item(key = "realm_banner_${world.id}") {
                    GamePastelCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                        cornerRadius = 22.dp,
                        borderColor = if (isWorldUnlocked) Color.White else Color(0xFFFCD34D),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isWorldUnlocked) {
                                            Brush.linearGradient(
                                                listOf(
                                                    Color(world.gradientStartHex),
                                                    Color(world.gradientEndHex)
                                                )
                                            )
                                        } else {
                                            Brush.linearGradient(
                                                listOf(Color(0xFFDDD6FE), Color(0xFFC4B5FD))
                                            )
                                        }
                                    )
                                    .border(1.5.dp, Color.White, RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isWorldUnlocked) world.emoji else "🔒",
                                    fontSize = 24.sp
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = world.name,
                                    fontFamily = DisplayFontFamily,
                                    color = GamePastelColors.InkDark,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                GamePastelBadge(
                                    text = "Realm ${worldIndex + 1} of ${sortedWorlds.size} • ${world.levels.size} Challenges",
                                    fontSize = 10.5.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isWorldUnlocked) Color(0xFFF3E8FF) else Color(0xFFFFFBEB),
                            border = BorderStroke(
                                1.dp,
                                if (isWorldUnlocked) Color(0xFFD8B4FE) else Color(0xFFF59E0B)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isWorldUnlocked) {
                                    world.tagline.ifBlank { "Complete missions to earn stars and unlock next realm" }
                                } else {
                                    "Earn ${world.requiredTotalStars} stars to unlock this realm"
                                },
                                fontFamily = BodyFontFamily,
                                color = if (isWorldUnlocked) GamePastelColors.InkMuted else Color(0xFF92400E),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // D2. Every challenge placed below one by one
                val levelsList = if (world.levels.isNotEmpty()) world.levels
                else AdventureDataDefaults.createDefaultWorlds().find { it.id == world.id }?.levels ?: emptyList()

                itemsIndexed(levelsList, key = { _, lvl -> "level_${world.id}_${lvl.id}" }) { index, level ->
                    val levelNumber = level.levelNumber
                    val prevLevel = levelsList.getOrNull(index - 1)
                    val isPrevCompleted = prevLevel == null ||
                            prevLevel.isCompleted ||
                            (progress.levelStars[prevLevel.id] ?: 0) > 0 ||
                            progress.completedLevelIds.contains(prevLevel.id)
                    val isUnlocked = isWorldUnlocked && (level.isUnlocked || levelNumber == 1 || index == 0 || isPrevCompleted)
                    val isCompleted = level.isCompleted || (progress.levelStars[level.id] ?: 0) > 0 || progress.completedLevelIds.contains(level.id)
                    val stars = maxOf(level.starsEarned, progress.levelStars[level.id] ?: 0)

                    val drawableRes = when (index % 4) {
                        0 -> R.drawable.img_level1_market_clean
                        1 -> R.drawable.img_level2_reef_clean
                        2 -> R.drawable.img_level3_pirate_clean
                        else -> R.drawable.img_level4_temple_clean
                    }

                    AdventureLevelCardExact(
                        levelNumber = levelNumber,
                        title = if (level.title.startsWith("Level", ignoreCase = true)) level.title else "Level $levelNumber: ${level.title}",
                        description = level.description,
                        drawableRes = drawableRes,
                        hasCheckmark = isCompleted,
                        isLocked = !isUnlocked,
                        starsEarned = stars,
                        xp = level.xpReward,
                        coins = level.coinsReward,
                        isGlowingBorder = isUnlocked && !isCompleted,
                        onClick = { onLaunchLevel(world, level) }
                    )
                }

                // D3. Bottom Treasure Chest for this Realm
                item(key = "realm_chest_${world.id}") {
                    val isChestClaimed = progress.claimedChestWorldIds.contains(world.id)
                    val completedLevelsCount = levelsList.count { lvl ->
                        lvl.isCompleted ||
                            (progress.levelStars[lvl.id] ?: 0) > 0 ||
                            progress.completedLevelIds.contains(lvl.id)
                    }
                    val totalLevelsCount = levelsList.size
                    val isChestUnlocked = totalLevelsCount > 0 && completedLevelsCount >= totalLevelsCount

                    GamePastelCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("adventure_chest_card_${world.id}"),
                        cornerRadius = 24.dp,
                        borderColor = when {
                            isChestClaimed -> GamePastelColors.SuccessBorder
                            isChestUnlocked -> Color(0xFFF59E0B)
                            else -> Color.White
                        },
                        borderWidth = if (isChestUnlocked || isChestClaimed) 2.dp else 1.6.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        onClick = { onOpenChest(world) }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_adventure_chest),
                                    contentDescription = if (isChestUnlocked || isChestClaimed) {
                                        "Golden Treasure Chest with Gems"
                                    } else {
                                        "Locked Treasure Chest"
                                    },
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(width = 148.dp, height = 96.dp)
                                        .graphicsLayer {
                                            alpha = if (!isChestUnlocked && !isChestClaimed) 0.58f else 1f
                                        }
                                )
                                if (!isChestUnlocked && !isChestClaimed) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.92f),
                                        border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                                        shadowElevation = 6.dp
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = "Locked",
                                            tint = Color(0xFFD97706),
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .size(20.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = when {
                                    isChestClaimed -> GamePastelColors.SuccessBg
                                    isChestUnlocked -> Color(0xFFFFFBEB)
                                    else -> Color(0xFFF3E8FF)
                                },
                                border = BorderStroke(
                                    1.2.dp,
                                    when {
                                        isChestClaimed -> GamePastelColors.SuccessBorder
                                        isChestUnlocked -> Color(0xFFF59E0B)
                                        else -> Color(0xFFD8B4FE)
                                    }
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isChestClaimed -> "✅"
                                            isChestUnlocked -> "✨"
                                            else -> "🔒"
                                        },
                                        fontSize = 12.sp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            isChestClaimed -> "${world.name} Treasure Claimed"
                                            isChestUnlocked -> "Tap to Claim ${world.name} Loot"
                                            else -> "Complete All Tasks ($completedLevelsCount/$totalLevelsCount) to Unlock Loot"
                                        },
                                        color = when {
                                            isChestClaimed -> GamePastelColors.SuccessInk
                                            isChestUnlocked -> Color(0xFF92400E)
                                            else -> GamePastelColors.InkMuted
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        textAlign = TextAlign.Center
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

/**
 * Capsule Pill for Star, Coin, Energy / XP counter
 */
@Composable
private fun AdventureStatCapsule(
    icon: String,
    value: String,
    iconColor: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.96f),
        border = BorderStroke(1.3.dp, Color(0xFFD8B4FE)),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(icon, fontSize = 15.sp)
            Text(
                text = value,
                fontFamily = DisplayFontFamily,
                color = GamePastelColors.InkDark,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
        }
    }
}

/**
 * Level Card matching file_0000000088b48208b8c63b7a5b0feb87_cf80ca8f.png exactly:
 * - Rounded dark navy surface
 * - Glowing cyan/emerald border on active level 1
 * - Thumbnail with checkmark badge or padlock
 * - XP and Coin capsules
 * - Glossy green 3D play button or slate metallic lock button
 */
@Composable
private fun AdventureLevelCardExact(
    levelNumber: Int,
    title: String,
    description: String,
    drawableRes: Int,
    hasCheckmark: Boolean,
    isLocked: Boolean,
    starsEarned: Int,
    xp: Int,
    coins: Int,
    isGlowingBorder: Boolean,
    onClick: () -> Unit
) {
    GamePastelCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        cornerRadius = 22.dp,
        borderColor = when {
            isGlowingBorder -> GamePastelColors.SuccessBorder
            hasCheckmark -> Color(0xFF86EFAC)
            else -> Color.White
        },
        borderWidth = if (isGlowingBorder) 2.2.dp else 1.8.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT THUMBNAIL
            Box(
                modifier = Modifier
                    .size(width = 84.dp, height = 66.dp)
            ) {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.5.dp, Color.White, RoundedCornerShape(16.dp))
                )

                if (hasCheckmark) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF10B981),
                        border = BorderStroke(1.5.dp, Color.White),
                        modifier = Modifier
                            .size(22.dp)
                            .align(Alignment.TopEnd)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = "Completed",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                if (isLocked) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.88f),
                        border = BorderStroke(1.2.dp, Color(0xFFC4B5FD)),
                        modifier = Modifier
                            .size(28.dp)
                            .align(Alignment.Center)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = "Locked",
                                tint = Color(0xFF6D28D9),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            // CENTER TEXT DETAILS
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.5.sp,
                    color = GamePastelColors.InkDark,
                    maxLines = 2,
                    lineHeight = 16.sp,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = description,
                    fontFamily = BodyFontFamily,
                    fontSize = 11.sp,
                    color = GamePastelColors.InkMuted,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(3.dp))

                // Bottom row: Stars + XP pill + Coins pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (i in 1..3) {
                            val filled = i <= starsEarned
                            Text(
                                text = if (filled) "⭐" else "☆",
                                fontSize = 11.sp,
                                color = if (filled) Color(0xFFF59E0B) else Color(0xFF94A3B8)
                            )
                        }
                    }

                    // XP Pill
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFEFF6FF),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("⚡", fontSize = 9.sp)
                            Spacer(Modifier.width(2.dp))
                            Text(
                                "+$xp XP",
                                color = Color(0xFF0369A1),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }

                    // Coins Pill
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🪙", fontSize = 9.sp)
                            Spacer(Modifier.width(2.dp))
                            Text(
                                "+$coins",
                                color = Color(0xFF92400E),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            // RIGHT ACTION BUTTON (48.dp min touch target)
            if (!isLocked) {
                Box(
                    modifier = Modifier
                        .size(width = 50.dp, height = 48.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = RoundedCornerShape(16.dp),
                            ambientColor = Color(0xFF10B981).copy(alpha = 0.45f),
                            spotColor = Color(0xFF059669).copy(alpha = 0.45f)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF34D399), Color(0xFF10B981), Color(0xFF059669))
                            )
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Play Level",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 50.dp, height = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFEDE9FE))
                        .border(1.4.dp, Color(0xFFC4B5FD), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = "Locked",
                        tint = Color(0xFF6D28D9),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 2. WORLD MAP VIEW (The 5 3D Islands / Kingdoms)
// -------------------------------------------------------------
@Composable
private fun AdventureWorldMapView(
    worlds: List<AdventureWorld>,
    progress: AdventureProgress,
    onSelectWorld: (AdventureWorld) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            GamePastelCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "⚔️ Your English Odyssey",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = GamePastelColors.InkDark
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Conquer quizzes, decipher listening audio, solve word puzzles, and speak to advance to the Fluent English Castle!",
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp,
                            color = GamePastelColors.InkMuted,
                            lineHeight = 17.sp
                        )
                    }
                    Text("🏰", fontSize = 42.sp)
                }
            }
        }

        items(worlds.sortedBy { it.order }) { world ->
            WorldCardItem(
                world = world,
                totalProgressStars = progress.totalStars,
                onClick = { onSelectWorld(world) }
            )
        }

        item {
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun WorldCardItem(
    world: AdventureWorld,
    totalProgressStars: Int,
    onClick: () -> Unit
) {
    val isUnlocked = world.isUnlocked || totalProgressStars >= world.requiredTotalStars
    val completedLevelsCount = world.levels.count { it.isCompleted }
    val totalLevelsCount = world.levels.size
    val worldStars = world.levels.sumOf { it.starsEarned }
    val maxWorldStars = world.levels.size * 3

    val gradientBrush = Brush.linearGradient(
        listOf(
            Color(world.gradientStartHex),
            Color(world.gradientEndHex)
        )
    )

    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        border = BorderStroke(
            1.8.dp,
            if (isUnlocked) Color.White else Color(0xFFE9D5FF)
        ),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (isUnlocked) {
                    onClick()
                } else {
                    Toast.makeText(context, "Earn ${world.requiredTotalStars} stars to unlock ${world.name}!", Toast.LENGTH_SHORT).show()
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GamePastelColors.CardBgBrush)
        ) {
            // Header Color Strip with World Emoji & Stars
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isUnlocked) gradientBrush
                        else Brush.linearGradient(listOf(Color(0xFFC4B5FD), Color(0xFFDDD6FE)))
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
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
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.30f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(world.emoji, fontSize = 24.sp)
                            }
                        }
                        Column {
                            Text(
                                text = "World ${world.order}: ${world.name}",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.5.sp,
                                color = if (isUnlocked) Color.White else GamePastelColors.InkDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = world.tagline,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.sp,
                                color = if (isUnlocked) Color.White.copy(alpha = 0.90f) else GamePastelColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    if (isUnlocked) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A))
                        ) {
                            Text(
                                text = "⭐ $worldStars / $maxWorldStars",
                                color = Color(0xFF92400E),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, Color(0xFFC4B5FD))
                        ) {
                            Text(
                                text = "🔒 ${world.requiredTotalStars} ⭐",
                                color = GamePastelColors.InkDark,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Description and Progress bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = world.description,
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    color = GamePastelColors.InkMuted,
                    lineHeight = 17.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUnlocked) "Levels: $completedLevelsCount / $totalLevelsCount Completed" else "Locked Territory",
                        fontSize = 11.5.sp,
                        color = GamePastelColors.InkDark,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${world.levels.size} Interactive Missions",
                        fontSize = 11.sp,
                        color = Color(0xFF6D28D9),
                        fontWeight = FontWeight.Bold
                    )
                }

                val progressFraction = if (totalLevelsCount > 0) completedLevelsCount.toFloat() / totalLevelsCount else 0f
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Color(0xFF8B5CF6),
                    trackColor = Color(0xFFEDE9FE)
                )

                if (isUnlocked) {
                    GamePastelPrimaryButton(
                        onClick = onClick,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Enter ${world.name}",
                            fontFamily = DisplayFontFamily,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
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

// -------------------------------------------------------------
// 3. LEVEL MAP VIEW (Winding 3D Level Nodes inside World)
// -------------------------------------------------------------
@Composable
private fun AdventureLevelMapView(
    world: AdventureWorld,
    progress: AdventureProgress,
    onBack: () -> Unit,
    onSelectLevel: (AdventureLevel) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GamePastelHeader(
                title = world.name,
                subtitle = "Complete missions to earn stars and unlock next realm",
                onBack = onBack,
                leadingEmoji = world.emoji
            )
        }

        items(world.levels) { level ->
            val isUnlocked = level.isUnlocked || level.levelNumber == 1
            val isCompleted = level.isCompleted

            GamePastelCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                borderColor = when {
                    isCompleted -> GamePastelColors.SuccessBorder
                    isUnlocked -> Color(world.themeColorHex)
                    else -> Color(0xFFE9D5FF)
                },
                borderWidth = if (isCompleted || isUnlocked) 2.dp else 1.5.dp,
                contentPadding = PaddingValues(16.dp),
                onClick = if (isUnlocked) ({ onSelectLevel(level) }) else null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isCompleted) Color(0xFF10B981) else if (isUnlocked) Color(world.themeColorHex) else Color(0xFFEDE9FE),
                        border = BorderStroke(1.5.dp, Color.White),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isCompleted) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White)
                            } else if (isUnlocked) {
                                Text(level.iconEmoji, fontSize = 24.sp)
                            } else {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFF6D28D9))
                            }
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Level ${level.levelNumber}: ${level.title}",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = GamePastelColors.InkDark
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = level.description,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            color = GamePastelColors.InkMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (i in 1..3) {
                                val filled = i <= level.starsEarned
                                Text(
                                    text = if (filled) "⭐" else "☆",
                                    fontSize = 14.sp,
                                    color = if (filled) Color(0xFFF59E0B) else Color(0xFF94A3B8)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "+${level.xpReward} XP • +${level.coinsReward} 🪙",
                                fontSize = 11.sp,
                                color = Color(0xFF0369A1),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (isUnlocked) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Start Level",
                            tint = Color(0xFF6D28D9),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 4. ADVENTURE MISSION PLAYER (Interactive Quests)
// -------------------------------------------------------------
private data class AdventurePuzzleChip(val id: Int, val text: String)

@Composable
private fun AdventureMissionPlayer(
    world: AdventureWorld,
    level: AdventureLevel,
    mission: AdventureMission,
    viewModel: MainViewModel,
    onClose: () -> Unit,
    onNextMission: () -> Unit
) {
    val context = LocalContext.current
    val speechState by viewModel.speechManager.speechState.collectAsState()
    val isListening = speechState is com.example.service.SpeechState.Listening
    val lastEval by viewModel.lastEvaluation.collectAsState()
    val missionTypes by viewModel.adventureMissionTypes.collectAsState()
    val resolvedTypeName = mission.resolvedTypeDisplayName(missionTypes)
    val resolvedTypeEmoji = mission.resolvedTypeEmoji(missionTypes)

    DisposableEffect(mission.id) {
        onDispose {
            viewModel.clearEvaluation()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startSpeakingPractice()
        } else {
            Toast.makeText(context, "Microphone permission is required to speak", Toast.LENGTH_SHORT).show()
        }
    }

    val missionStateKey = remember(
        mission.id,
        mission.type,
        mission.options,
        mission.correctAnswer,
        mission.targetSentence,
        mission.scrambledWords
    ) {
        "${mission.id}_${mission.type.name}_${mission.options.hashCode()}_${mission.correctAnswer}_${mission.targetSentence}_${mission.scrambledWords.hashCode()}"
    }

    val cleanQuizOptions = remember(missionStateKey) {
        AdventureMissionHelper.sanitizeOptions(mission.options, mission.correctAnswer)
    }
    val effectivePrompt = remember(mission.id, mission.description, mission.targetSentence, mission.title) {
        AdventureMissionHelper.effectivePrompt(mission)
    }
    val effectiveAudioPrompt = remember(mission.id, mission.audioPrompt, mission.targetSentence, mission.correctAnswer, mission.description) {
        AdventureMissionHelper.effectiveAudioPrompt(mission)
    }
    val effectiveSpeakingTarget = remember(mission.id, mission.targetSentence, mission.correctAnswer, mission.description) {
        AdventureMissionHelper.effectiveSpeakingTarget(mission)
    }

    var selectedQuizOption by remember(missionStateKey) { mutableStateOf<String?>(null) }
    var quizSubmitted by remember(missionStateKey) { mutableStateOf(false) }
    var quizFeedback by remember(missionStateKey) { mutableStateOf<String?>(null) }

    // Word puzzle & sentence builder states with clean chip generation and unique IDs
    val initialChips = remember(missionStateKey) {
        val rawPieces = AdventureMissionHelper.buildPuzzlePieces(mission)
        val indexed = rawPieces.mapIndexed { index, text -> AdventurePuzzleChip(id = index, text = text) }
        var shuffled = indexed.shuffled()
        if (shuffled.size > 1 && shuffled.map { it.text } == rawPieces) {
            shuffled = shuffled.reversed()
        }
        shuffled
    }
    var selectedChips by remember(missionStateKey) { mutableStateOf<List<AdventurePuzzleChip>>(emptyList()) }
    var availableChips by remember(missionStateKey) { mutableStateOf(initialChips) }
    var puzzleFeedback by remember(missionStateKey) { mutableStateOf<String?>(null) }

    var missionCompletedSuccess by remember(missionStateKey) { mutableStateOf(false) }
    var earnedStars by remember(missionStateKey) { mutableIntStateOf(0) }
    val isLastMissionInLevel = remember(level.missions, mission.id) {
        level.missions.lastOrNull()?.id == mission.id
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mission Top Navigation Bar
        item {
            GamePastelCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF3E8FF))
                                .border(1.dp, Color(0xFFD8B4FE), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(world.emoji, fontSize = 20.sp)
                        }
                        Column {
                            Text(
                                "Level ${level.levelNumber} • $resolvedTypeName",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp,
                                color = GamePastelColors.InkDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                mission.title,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                color = GamePastelColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClose)
                            .testTag("adventure_mission_close_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(GamePastelColors.PillPurpleBrush)
                                .border(1.2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Mission Prompt Card
        item {
            GamePastelCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GamePastelBadge(
                        text = "$resolvedTypeEmoji $resolvedTypeName",
                        fontSize = 11.5.sp
                    )

                    Text(
                        text = effectivePrompt,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.5.sp,
                        color = GamePastelColors.InkDark,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )

                    if (mission.clue.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFFFBEB),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "💡 Clue: ${mission.clue}",
                                color = Color(0xFF92400E),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // INTERACTIVE ENGINE PER TYPE
        when (mission.type) {
            // -------------------------------------------------------------
            // TYPE 1: QUIZ (also powers custom quiz types like Synonyms, Antonyms, Opposite Words)
            // -------------------------------------------------------------
            AdventureMissionType.QUIZ -> {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (cleanQuizOptions.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFFFFBEB),
                                border = BorderStroke(1.2.dp, Color(0xFFF59E0B)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No answer options have been added for this mission yet. Please ask your teacher to edit this question.",
                                    color = Color(0xFF92400E),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            cleanQuizOptions.forEachIndexed { idx, option ->
                                val letter = ('A' + idx).toString()
                                val isSelected = selectedQuizOption == option
                                val isCorrect = AdventureMissionHelper.isOptionCorrect(
                                    selectedOption = option,
                                    rawCorrectAnswer = mission.correctAnswer,
                                    cleanOptions = cleanQuizOptions
                                )

                                val useGradient = !quizSubmitted && isSelected
                                val containerColor = when {
                                    quizSubmitted && isCorrect -> GamePastelColors.SuccessBg
                                    quizSubmitted && isSelected && !isCorrect -> GamePastelColors.ErrorBg
                                    isSelected -> Color.Transparent
                                    else -> Color.White.copy(alpha = 0.96f)
                                }
                                val optionTextColor = when {
                                    quizSubmitted && isCorrect -> GamePastelColors.SuccessInk
                                    quizSubmitted && isSelected && !isCorrect -> GamePastelColors.ErrorInk
                                    useGradient -> Color.White
                                    else -> GamePastelColors.InkDark
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = containerColor,
                                    border = BorderStroke(
                                        1.5.dp,
                                        when {
                                            quizSubmitted && isCorrect -> GamePastelColors.SuccessBorder
                                            quizSubmitted && isSelected && !isCorrect -> GamePastelColors.ErrorBorder
                                            isSelected -> Color.White
                                            else -> Color(0xFFD8B4FE)
                                        }
                                    ),
                                    shadowElevation = if (isSelected) 6.dp else 3.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .then(
                                            if (useGradient) Modifier.background(
                                                GamePastelColors.PillPurpleBrush,
                                                RoundedCornerShape(16.dp)
                                            ) else Modifier
                                        )
                                        .clickable(enabled = !quizSubmitted) {
                                            selectedQuizOption = option
                                        }
                                        .testTag("adventure_quiz_option_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = when {
                                                quizSubmitted && isCorrect -> Color(0xFF10B981)
                                                quizSubmitted && isSelected && !isCorrect -> Color(0xFFEF4444)
                                                useGradient -> Color.White.copy(alpha = 0.25f)
                                                else -> Color(0xFFF3E8FF)
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = letter,
                                                    color = when {
                                                        (quizSubmitted && (isCorrect || isSelected)) || useGradient -> Color.White
                                                        else -> Color(0xFF6D28D9)
                                                    },
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                        Text(
                                            text = option,
                                            color = optionTextColor,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.5.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (quizSubmitted && isCorrect) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = "Correct option", tint = Color(0xFF10B981))
                                        } else if (quizSubmitted && isSelected && !isCorrect) {
                                            Icon(Icons.Filled.Cancel, contentDescription = "Incorrect option", tint = Color(0xFFEF4444))
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            if (!quizSubmitted) {
                                GamePastelPrimaryButton(
                                    onClick = {
                                        quizSubmitted = true
                                        val isRight = AdventureMissionHelper.isOptionCorrect(
                                            selectedOption = selectedQuizOption,
                                            rawCorrectAnswer = mission.correctAnswer,
                                            cleanOptions = cleanQuizOptions
                                        )
                                        if (isRight) {
                                            val result = viewModel.completeAdventureMission(world.id, level.id, mission.id, 100)
                                            earnedStars = result.first
                                            quizFeedback = null
                                            missionCompletedSuccess = true
                                        } else {
                                            quizFeedback = "Not quite right! Review the highlighted correct answer and try again."
                                        }
                                    },
                                    enabled = selectedQuizOption != null,
                                    height = 50.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("adventure_quiz_submit_btn")
                                ) {
                                    Text(
                                        "Submit Answer",
                                        fontFamily = DisplayFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.5.sp
                                    )
                                }
                            } else {
                                quizFeedback?.let { errMsg ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = GamePastelColors.ErrorBg,
                                        border = BorderStroke(1.2.dp, GamePastelColors.ErrorBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "❌ $errMsg",
                                            color = GamePastelColors.ErrorInk,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                if (mission.explanation.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0xFFF3E8FF),
                                        border = BorderStroke(1.dp, Color(0xFFD8B4FE)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "📖 Explanation: ${mission.explanation}",
                                            color = GamePastelColors.InkDark,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                if (!missionCompletedSuccess) {
                                    Spacer(Modifier.height(4.dp))
                                    GamePastelPrimaryButton(
                                        onClick = {
                                            quizSubmitted = false
                                            selectedQuizOption = null
                                            quizFeedback = null
                                        },
                                        height = 48.dp,
                                        brush = Brush.horizontalGradient(
                                            listOf(Color(0xFFF59E0B), Color(0xFFD97706))
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("adventure_quiz_retry_btn")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Try Again 🔄", color = Color.White, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // -------------------------------------------------------------
            // TYPE 2: WORD PUZZLE & TYPE 3: SENTENCE BUILDER
            // -------------------------------------------------------------
            AdventureMissionType.WORD_PUZZLE,
            AdventureMissionType.SENTENCE_BUILDER -> {
                item {
                    val isWordPuzzle = mission.type == AdventureMissionType.WORD_PUZZLE
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (initialChips.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFFFFBEB),
                                border = BorderStroke(1.2.dp, Color(0xFFF59E0B)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No puzzle pieces configured yet. Please edit this mission and add a target ${if (isWordPuzzle) "word" else "sentence"}.",
                                    color = Color(0xFF92400E),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            // Word / Sentence Target Tray
                            GamePastelCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp),
                                cornerRadius = 20.dp,
                                borderColor = Color(0xFFC4B5FD),
                                contentPadding = PaddingValues(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        if (isWordPuzzle) "Tap letter tiles below to spell the word:"
                                        else "Tap word chips below to build the sentence:",
                                        fontSize = 12.sp,
                                        color = GamePastelColors.InkMuted,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFFF3E8FF))
                                            .border(1.2.dp, Color(0xFFD8B4FE), RoundedCornerShape(14.dp))
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selectedChips.isEmpty()) {
                                            Text(
                                                "Tap items below to place here",
                                                color = GamePastelColors.InkSoft,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            )
                                        } else {
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                selectedChips.forEachIndexed { idx, chip ->
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(4.dp)
                                                            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(GamePastelColors.PillPurpleBrush)
                                                            .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                                            .clickable(enabled = !missionCompletedSuccess) {
                                                                selectedChips = selectedChips.filterIndexed { i, _ -> i != idx }
                                                                availableChips = availableChips + chip
                                                                puzzleFeedback = null
                                                            }
                                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = chip.text,
                                                            color = Color.White,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontSize = 14.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Available Pieces
                            Text(
                                text = if (isWordPuzzle) "Available Letters:" else "Available Word Pieces:",
                                fontSize = 12.5.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                availableChips.forEachIndexed { idx, chip ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.4.dp, Color(0xFFD8B4FE)),
                                        shadowElevation = 4.dp,
                                        modifier = Modifier
                                            .padding(4.dp)
                                            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                            .clickable(enabled = !missionCompletedSuccess) {
                                                selectedChips = selectedChips + chip
                                                availableChips = availableChips.filterIndexed { i, _ -> i != idx }
                                                puzzleFeedback = null
                                            }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = chip.text,
                                                color = GamePastelColors.InkDark,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }
                            }

                            // Actions: Reset & Verify
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        selectedChips = emptyList()
                                        availableChips = initialChips
                                        puzzleFeedback = null
                                    },
                                    enabled = !missionCompletedSuccess,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White.copy(alpha = 0.94f),
                                        contentColor = GamePastelColors.InkDark
                                    ),
                                    border = BorderStroke(1.4.dp, Color(0xFFC4B5FD)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("adventure_puzzle_reset_btn")
                                ) {
                                    Text("Reset", color = GamePastelColors.InkDark, fontWeight = FontWeight.Bold)
                                }

                                GamePastelPrimaryButton(
                                    onClick = {
                                        val constructed = if (isWordPuzzle) {
                                            selectedChips.joinToString("") { it.text }
                                        } else {
                                            selectedChips.joinToString(" ") { it.text }
                                        }

                                        val isMatch = AdventureMissionHelper.isPuzzleAnswerCorrect(constructed, mission)
                                        if (isMatch) {
                                            val result = viewModel.completeAdventureMission(world.id, level.id, mission.id, 100)
                                            earnedStars = result.first
                                            puzzleFeedback = null
                                            missionCompletedSuccess = true
                                        } else {
                                            puzzleFeedback = "Not quite! You formed: \"$constructed\". Rearrange or tap Reset to try again!"
                                        }
                                    },
                                    enabled = selectedChips.isNotEmpty() && !missionCompletedSuccess,
                                    height = 48.dp,
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .testTag("adventure_puzzle_verify_btn")
                                ) {
                                    Text(
                                        "Verify & Claim",
                                        fontFamily = DisplayFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            puzzleFeedback?.let { feedback ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = GamePastelColors.ErrorBg,
                                    border = BorderStroke(1.2.dp, GamePastelColors.ErrorBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("💡", fontSize = 16.sp)
                                        Text(
                                            text = feedback,
                                            color = GamePastelColors.ErrorInk,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // -------------------------------------------------------------
            // TYPE 4: LISTENING CHALLENGE
            // -------------------------------------------------------------
            AdventureMissionType.LISTENING_CHALLENGE -> {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        GamePastelCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp,
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE0F2FE))
                                        .border(1.5.dp, Color(0xFF38BDF8), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.VolumeUp,
                                        contentDescription = null,
                                        tint = Color(0xFF0284C7),
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Text(
                                    "Listen to Native Speaker Audio",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = GamePastelColors.InkDark,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GamePastelPrimaryButton(
                                        onClick = { viewModel.speakAudio(effectiveAudioPrompt, slow = false) },
                                        enabled = effectiveAudioPrompt.isNotBlank(),
                                        height = 48.dp,
                                        brush = Brush.horizontalGradient(
                                            listOf(Color(0xFF38BDF8), Color(0xFF0284C7))
                                        ),
                                        modifier = Modifier.testTag("adventure_listening_play_btn")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Play Audio", color = Color.White, fontWeight = FontWeight.ExtraBold)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.speakAudio(effectiveAudioPrompt, slow = true) },
                                        enabled = effectiveAudioPrompt.isNotBlank(),
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.White,
                                            contentColor = Color(0xFF0369A1)
                                        ),
                                        border = BorderStroke(1.4.dp, Color(0xFF38BDF8)),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("adventure_listening_slow_btn")
                                    ) {
                                        Text("🐢 Slow", color = Color(0xFF0369A1), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (cleanQuizOptions.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFFFFBEB),
                                border = BorderStroke(1.2.dp, Color(0xFFF59E0B)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No answer options have been added for this listening challenge yet.",
                                    color = Color(0xFF92400E),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            cleanQuizOptions.forEachIndexed { idx, option ->
                                val letter = ('A' + idx).toString()
                                val isSelected = selectedQuizOption == option
                                val isCorrect = AdventureMissionHelper.isOptionCorrect(
                                    selectedOption = option,
                                    rawCorrectAnswer = mission.correctAnswer,
                                    cleanOptions = cleanQuizOptions
                                )

                                val useGradient = !quizSubmitted && isSelected
                                val bg = when {
                                    quizSubmitted && isCorrect -> GamePastelColors.SuccessBg
                                    quizSubmitted && isSelected && !isCorrect -> GamePastelColors.ErrorBg
                                    useGradient -> Color.Transparent
                                    else -> Color.White.copy(alpha = 0.96f)
                                }
                                val optionInk = when {
                                    quizSubmitted && isCorrect -> GamePastelColors.SuccessInk
                                    quizSubmitted && isSelected && !isCorrect -> GamePastelColors.ErrorInk
                                    useGradient -> Color.White
                                    else -> GamePastelColors.InkDark
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = bg,
                                    border = BorderStroke(
                                        1.5.dp,
                                        when {
                                            quizSubmitted && isCorrect -> GamePastelColors.SuccessBorder
                                            quizSubmitted && isSelected && !isCorrect -> GamePastelColors.ErrorBorder
                                            isSelected -> Color.White
                                            else -> Color(0xFFD8B4FE)
                                        }
                                    ),
                                    shadowElevation = if (isSelected) 6.dp else 3.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .then(
                                            if (useGradient) Modifier.background(
                                                Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF0284C7))),
                                                RoundedCornerShape(16.dp)
                                            ) else Modifier
                                        )
                                        .clickable(enabled = !quizSubmitted) {
                                            selectedQuizOption = option
                                        }
                                        .testTag("adventure_listening_option_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = when {
                                                quizSubmitted && isCorrect -> Color(0xFF10B981)
                                                quizSubmitted && isSelected && !isCorrect -> Color(0xFFEF4444)
                                                useGradient -> Color.White.copy(alpha = 0.25f)
                                                else -> Color(0xFFE0F2FE)
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = letter,
                                                    color = when {
                                                        (quizSubmitted && (isCorrect || isSelected)) || useGradient -> Color.White
                                                        else -> Color(0xFF0369A1)
                                                    },
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                        Text(
                                            option,
                                            color = optionInk,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (quizSubmitted && isCorrect) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = "Correct option", tint = Color(0xFF10B981))
                                        } else if (quizSubmitted && isSelected && !isCorrect) {
                                            Icon(Icons.Filled.Cancel, contentDescription = "Incorrect option", tint = Color(0xFFEF4444))
                                        }
                                    }
                                }
                            }

                            if (!quizSubmitted) {
                                GamePastelPrimaryButton(
                                    onClick = {
                                        quizSubmitted = true
                                        val isRight = AdventureMissionHelper.isOptionCorrect(
                                            selectedOption = selectedQuizOption,
                                            rawCorrectAnswer = mission.correctAnswer,
                                            cleanOptions = cleanQuizOptions
                                        )
                                        if (isRight) {
                                            val result = viewModel.completeAdventureMission(world.id, level.id, mission.id, 100)
                                            earnedStars = result.first
                                            quizFeedback = null
                                            missionCompletedSuccess = true
                                        } else {
                                            quizFeedback = "Incorrect option! Listen carefully to the audio and try again."
                                        }
                                    },
                                    enabled = selectedQuizOption != null,
                                    height = 50.dp,
                                    brush = Brush.horizontalGradient(
                                        listOf(Color(0xFF38BDF8), Color(0xFF0284C7))
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("adventure_listening_confirm_btn")
                                ) {
                                    Text(
                                        "Confirm Answer",
                                        fontFamily = DisplayFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            } else {
                                if (!missionCompletedSuccess) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = GamePastelColors.ErrorBg,
                                        border = BorderStroke(1.2.dp, GamePastelColors.ErrorBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = quizFeedback ?: "Try listening again!",
                                            color = GamePastelColors.ErrorInk,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(12.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }

                                    Spacer(Modifier.height(4.dp))
                                    GamePastelPrimaryButton(
                                        onClick = {
                                            quizSubmitted = false
                                            selectedQuizOption = null
                                            quizFeedback = null
                                        },
                                        height = 48.dp,
                                        brush = Brush.horizontalGradient(
                                            listOf(Color(0xFF38BDF8), Color(0xFF0284C7))
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("adventure_listening_retry_btn")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Listen & Try Again 🔄", color = Color.White, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // -------------------------------------------------------------
            // TYPE 5: AI-POWERED SPEAKING CHALLENGE
            // -------------------------------------------------------------
            AdventureMissionType.SPEAKING_CHALLENGE -> {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        GamePastelCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp,
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Speak This Sentence Loud & Clear:",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GamePastelColors.InkMuted
                                )
                                Text(
                                    text = "\"$effectiveSpeakingTarget\"",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = GamePastelColors.InkDark,
                                    textAlign = TextAlign.Center
                                )

                                OutlinedButton(
                                    onClick = { viewModel.speakAudio(effectiveAudioPrompt) },
                                    enabled = effectiveAudioPrompt.isNotBlank(),
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF6D28D9)
                                    ),
                                    border = BorderStroke(1.3.dp, Color(0xFFC4B5FD)),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.VolumeUp,
                                        contentDescription = null,
                                        tint = Color(0xFF6D28D9),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Listen to Native Pronunciation",
                                        color = Color(0xFF6D28D9),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        // Concentric pastel purple-pink Microphone Orb
                        Box(
                            modifier = Modifier.size(116.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(116.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (isListening) 0.40f else 0.24f))
                            )
                            Box(
                                modifier = Modifier
                                    .size(94.dp)
                                    .shadow(
                                        elevation = 12.dp,
                                        shape = CircleShape,
                                        ambientColor = Color(0xFFB337F2).copy(alpha = 0.5f),
                                        spotColor = Color(0xFF5B3AF5).copy(alpha = 0.5f)
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        if (isListening) {
                                            Brush.linearGradient(listOf(Color(0xFFEC4899), Color(0xFFEF4444)))
                                        } else {
                                            GamePastelColors.PrimaryBtnBrush
                                        }
                                    )
                                    .border(2.5.dp, Color.White, CircleShape)
                                    .clickable {
                                        if (isListening) {
                                            viewModel.stopSpeakingPractice()
                                        } else {
                                            val hasMicPermission = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED

                                            if (hasMicPermission) {
                                                viewModel.startSpeakingPractice()
                                            } else {
                                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    }
                                    .testTag("adventure_speaking_mic_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                    contentDescription = "Mic",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        Text(
                            text = if (isListening) "Listening... Speak Now!" else "Tap Mic to Speak",
                            color = Color.White,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )

                        // Sample voice button
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.94f),
                            border = BorderStroke(1.3.dp, Color(0xFFD8B4FE)),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable(enabled = effectiveSpeakingTarget.isNotBlank()) {
                                    viewModel.simulateVoiceInput(effectiveSpeakingTarget)
                                }
                                .testTag("adventure_speaking_sample_btn")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    "🔊 Test with Sample Voice",
                                    color = GamePastelColors.InkDark,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp
                                )
                            }
                        }

                        // Speech Evaluation Feedback
                        lastEval?.let { eval ->
                            val isGreat = eval.pronunciationScore >= 75
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isGreat) GamePastelColors.SuccessBg else Color(0xFFFFFBEB),
                                border = BorderStroke(
                                    1.4.dp,
                                    if (isGreat) GamePastelColors.SuccessBorder else Color(0xFFF59E0B)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        "Pronunciation Score: ${eval.pronunciationScore}%",
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        color = if (isGreat) GamePastelColors.SuccessInk else Color(0xFF92400E)
                                    )
                                    Text(
                                        eval.feedback,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = GamePastelColors.InkDark,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            if (!missionCompletedSuccess) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.clearEvaluation() },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.White,
                                            contentColor = GamePastelColors.InkDark
                                        ),
                                        border = BorderStroke(1.3.dp, Color(0xFFC4B5FD)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Refresh,
                                            contentDescription = null,
                                            tint = GamePastelColors.InkDark,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "Re-try 🎤",
                                            color = GamePastelColors.InkDark,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    GamePastelPrimaryButton(
                                        onClick = {
                                            val result = viewModel.completeAdventureMission(world.id, level.id, mission.id, eval.pronunciationScore)
                                            earnedStars = result.first
                                            missionCompletedSuccess = true
                                        },
                                        height = 48.dp,
                                        modifier = Modifier.weight(1.5f)
                                    ) {
                                        Text(
                                            "Claim Reward ⭐",
                                            fontFamily = DisplayFontFamily,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // VICTORY CELEBRATION BOX
        if (missionCompletedSuccess) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = GamePastelColors.SuccessBg,
                    border = BorderStroke(2.dp, GamePastelColors.SuccessBorder),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "🎉 Mission Conquered!",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp,
                            color = GamePastelColors.SuccessInk
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 1..earnedStars) {
                                Text("⭐", fontSize = 24.sp)
                            }
                        }
                        Text(
                            "+${mission.xp} XP • +${mission.coins} Coins Credited!",
                            color = GamePastelColors.InkDark,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )

                        Spacer(Modifier.height(4.dp))

                        GamePastelPrimaryButton(
                            onClick = onNextMission,
                            height = 50.dp,
                            brush = Brush.horizontalGradient(
                                listOf(Color(0xFF10B981), Color(0xFF059669))
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (isLastMissionInLevel) "🏆 Level ${level.levelNumber} Completed! Return to Map"
                                else "Next Quest ➡️",
                                fontFamily = DisplayFontFamily,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 5. LEADERBOARD VIEW
// -------------------------------------------------------------
@Composable
private fun AdventureLeaderboardView(
    leaderboard: List<AdventureLeaderboardEntry>
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFF3E8FF),
                border = BorderStroke(1.2.dp, Color(0xFFD8B4FE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🏆", fontSize = 30.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "Adventure Hall of Fame",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            color = GamePastelColors.InkDark
                        )
                        Text(
                            "Top adventurers ranked by stars, coins and XP",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            color = GamePastelColors.InkMuted
                        )
                    }
                }
            }
        }

        items(leaderboard) { entry ->
            val rankIcon = when (entry.rank) {
                1 -> "🥇"
                2 -> "🥈"
                3 -> "🥉"
                else -> "#${entry.rank}"
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (entry.isCurrentUser) Color(0xFFF3E8FF) else Color.White,
                border = BorderStroke(
                    if (entry.isCurrentUser) 1.8.dp else 1.2.dp,
                    if (entry.isCurrentUser) Color(0xFF9333EA) else Color(0xFFE9D5FF)
                ),
                shadowElevation = if (entry.isCurrentUser) 5.dp else 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = rankIcon,
                        fontSize = if (entry.rank <= 3) 22.sp else 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = GamePastelColors.InkDark,
                        modifier = Modifier.width(36.dp)
                    )

                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFEDE9FE),
                        border = BorderStroke(1.dp, Color(0xFFD8B4FE)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(entry.avatar, fontSize = 20.sp)
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val cleanName = entry.studentName.replace(" (You)", "").replace("(You)", "").trim()
                            Text(
                                text = cleanName,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = GamePastelColors.InkDark,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (entry.isCurrentUser) {
                                GamePastelBadge(
                                    text = "YOU",
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                        Text(
                            text = "${entry.className} • ${entry.currentWorld}",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.sp,
                            color = GamePastelColors.InkMuted
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "⭐ ${entry.totalStars}",
                            color = Color(0xFFB45309),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${entry.xp} XP",
                            color = Color(0xFF0369A1),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 6. BADGES & REWARDS VIEW
// -------------------------------------------------------------
@Composable
private fun AdventureBadgesView(
    badges: List<AdventureBadge>,
    totalStars: Int
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFF3E8FF),
                border = BorderStroke(1.2.dp, Color(0xFFD8B4FE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🎖️", fontSize = 30.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "Adventure Trophy Cabinet",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            color = GamePastelColors.InkDark
                        )
                        Text(
                            "Earn badges by conquering all 5 worlds and collecting stars",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            color = GamePastelColors.InkMuted
                        )
                    }
                }
            }
        }

        items(badges) { badge ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (badge.isUnlocked) Color(0xFFFFFBEB) else Color.White,
                border = BorderStroke(
                    if (badge.isUnlocked) 1.6.dp else 1.2.dp,
                    if (badge.isUnlocked) Color(0xFFF59E0B) else Color(0xFFE9D5FF)
                ),
                shadowElevation = if (badge.isUnlocked) 5.dp else 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (badge.isUnlocked) Color(0xFFFEF3C7) else Color(0xFFF3E8FF),
                        border = BorderStroke(
                            1.4.dp,
                            if (badge.isUnlocked) Color(0xFFF59E0B) else Color(0xFFD8B4FE)
                        ),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = badge.emoji,
                                fontSize = 26.sp,
                                modifier = Modifier.graphicsLayer {
                                    alpha = if (badge.isUnlocked) 1f else 0.55f
                                }
                            )
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = badge.name,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = GamePastelColors.InkDark
                            )
                            if (badge.isUnlocked) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = GamePastelColors.SuccessBg,
                                    border = BorderStroke(1.dp, GamePastelColors.SuccessBorder)
                                ) {
                                    Text(
                                        "UNLOCKED",
                                        color = GamePastelColors.SuccessInk,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = badge.worldName,
                            fontSize = 11.sp,
                            color = Color(0xFF6D28D9),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = badge.description,
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            color = GamePastelColors.InkMuted
                        )
                    }
                }
            }
        }
    }
}

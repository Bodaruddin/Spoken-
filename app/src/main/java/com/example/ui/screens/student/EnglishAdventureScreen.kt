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
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF0F172A),
                    border = BorderStroke(2.dp, Color(0xFFD97706)),
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .fillMaxHeight(0.85f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("🗺️", fontSize = 24.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "English Adventure Worlds",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp,
                                    color = Color.White
                                )
                            }
                            IconButton(onClick = { showWorldMapDialog = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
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
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF0F172A),
                    border = BorderStroke(2.dp, Color(0xFFA855F7)),
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .fillMaxHeight(0.85f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("🏆", fontSize = 24.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Adventure Leaderboard",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp,
                                    color = Color.White
                                )
                            }
                            IconButton(onClick = { showLeaderboardDialog = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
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
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF0F172A),
                    border = BorderStroke(2.dp, Color(0xFFF59E0B)),
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .fillMaxHeight(0.85f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("🎖️", fontSize = 24.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Badges & Trophies",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp,
                                    color = Color.White
                                )
                            }
                            IconButton(onClick = { showBadgesDialog = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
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
                                .size(80.dp)
                                .graphicsLayer {
                                    alpha = if (!isAllTasksCompleted && !isChestClaimed) 0.55f else 1f
                                }
                        )
                        if (!isAllTasksCompleted && !isChestClaimed) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xCC0F172A),
                                border = BorderStroke(1.5.dp, Color(0xFFF59E0B))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Treasure Locked",
                                    tint = Color(0xFFFBBF24),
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
                        fontWeight = FontWeight.Black,
                        color = if (!isAllTasksCompleted && !isChestClaimed) Color(0xFFFBBF24) else Color(0xFFFACC15),
                        fontSize = 18.sp
                    )
                },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            fontSize = 13.sp
                        )
                        if (!isAllTasksCompleted && !isChestClaimed) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF1E293B),
                                border = BorderStroke(1.dp, Color(0xFF475569))
                            ) {
                                Text(
                                    text = "Tasks Completed: $completedTasksCount / $totalTasksCount",
                                    color = Color(0xFFFDE047),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF0F172A),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("🪙 +25 Coins", fontWeight = FontWeight.Bold, color = Color(0xFFFACC15), fontSize = 13.sp)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF0F172A),
                                border = BorderStroke(1.dp, Color(0xFF38BDF8))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("⚡ +50 XP", fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8), fontSize = 13.sp)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    when {
                        isChestClaimed -> {
                            Button(
                                onClick = { showChestRewardDialog = false },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                            ) {
                                Text("Got It! 👍")
                            }
                        }
                        !isAllTasksCompleted -> {
                            Button(
                                onClick = { showChestRewardDialog = false },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF475569)),
                                modifier = Modifier.testTag("adventure_chest_locked_ok_btn")
                            ) {
                                Text("Complete Tasks First")
                            }
                        }
                        else -> {
                            Button(
                                onClick = {
                                    viewModel.claimChestAdventureReward(targetChestWorld.id, 50, 25)
                                    showChestRewardDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                modifier = Modifier.testTag("adventure_claim_loot_btn")
                            ) {
                                Text("Claim Loot!")
                            }
                        }
                    }
                },
                containerColor = Color(0xFF0F172A),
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
                shape = RoundedCornerShape(14.dp),
                color = Color(0xEE1E293B),
                border = BorderStroke(1.dp, Color(0xFFE11D48)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 70.dp, start = 20.dp, end = 20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔒", fontSize = 16.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(msg, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
        // 1. FULL BACKGROUND IMAGE (Tropical Island, Lagoon, Palms, Beach)
        Image(
            painter = painterResource(id = R.drawable.bg_adventure_beach_full),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // 2. BACK BUTTON (Top-Left)
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .padding(start = 12.dp, top = 8.dp)
                .size(40.dp)
                .background(Color(0xAA0A1128), CircleShape)
                .border(1.2.dp, Color(0x66FFFFFF), CircleShape)
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        // 3. SCROLLABLE ADVENTURE CONTENT
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("adventure_island_list"),
            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // A. HERO SIGNBOARD (English Adventure with Parrot, Compasses, Wood banner)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_adventure_banner),
                        contentDescription = "English Adventure - Explore Learn Play Win",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(0.95f)
                            .height(125.dp)
                    )
                }
            }

            // B. RESOURCE STAT CAPSULES: ⭐ 3 | 🪙 60 | ⚡ 120
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Stars Capsule
                        AdventureStatCapsule(
                            icon = "⭐",
                            value = "${progress.totalStars}",
                            iconColor = Color(0xFFFACC15)
                        )
                        // Coins Capsule
                        AdventureStatCapsule(
                            icon = "🪙",
                            value = "${progress.totalCoins}",
                            iconColor = Color(0xFFF59E0B)
                        )
                        // Energy / XP Capsule
                        AdventureStatCapsule(
                            icon = "⚡",
                            value = "${progress.totalXp}",
                            iconColor = Color(0xFF38BDF8)
                        )
                    }
                }
            }

            // C. THREE WOOD / BAMBOO ACTION BUTTONS: [ 🗺️ World Map ] [ 🏆 Leaderboard ] [ 🎖️ Badges & Rewards ]
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // World Map Button
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0C1736),
                        border = BorderStroke(
                            2.dp,
                            Brush.linearGradient(
                                listOf(Color(0xFFD97706), Color(0xFF78350F), Color(0xFFD97706))
                            )
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clickable { onOpenWorldMap() }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("🗺️", fontSize = 14.sp)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "World Map",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    // Leaderboard Button (Selected style with rich purple gradient & golden frame)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            2.dp,
                            Brush.linearGradient(
                                listOf(Color(0xFFFDE047), Color(0xFFCA8A04), Color(0xFFFDE047))
                            )
                        ),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(44.dp)
                            .shadow(6.dp, RoundedCornerShape(16.dp), spotColor = Color(0xFFA855F7))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF6D28D9), Color(0xFF9333EA), Color(0xFFA855F7))
                                ),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { onOpenLeaderboard() }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("🏆", fontSize = 14.sp)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Leaderboard",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Badges & Rewards Button
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0C1736),
                        border = BorderStroke(
                            2.dp,
                            Brush.linearGradient(
                                listOf(Color(0xFFD97706), Color(0xFF78350F), Color(0xFFD97706))
                            )
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(44.dp)
                            .clickable { onOpenBadges() }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("🎖️", fontSize = 14.sp)
                            Spacer(Modifier.width(3.dp))
                            Text(
                                "Badges & Rewards",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // D. ALL REALMS AND EVERY CHALLENGE PLACED BELOW ONE BY ONE (Arrow buttons removed!)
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

                // D1. Realm Parchment Scroll Banner (ARROW BUTTONS REMOVED)
                item(key = "realm_banner_${world.id}") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            // Parchment Scroll Box
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_parchment_scroll),
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = world.emoji,
                                        fontSize = 20.sp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = world.name,
                                            color = Color(0xFF381403),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily(Font(R.font.cinzel, FontWeight.Bold)),
                                            fontSize = 15.sp,
                                            letterSpacing = 0.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Realm ${worldIndex + 1} of ${sortedWorlds.size} • ${world.levels.size} Challenges",
                                            color = Color(0xFF78350F),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0x77000000),
                            border = BorderStroke(0.8.dp, Color(0x33FFFFFF)),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = if (isWorldUnlocked) world.tagline.ifBlank { "Complete missions to earn stars and unlock next realm" }
                                else "Earn ${world.requiredTotalStars} stars to unlock this realm",
                                color = if (isWorldUnlocked) Color(0xFFE2E8F0) else Color(0xFFFBBF24),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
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

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { onOpenChest(world) }
                                .padding(8.dp)
                                .testTag("adventure_chest_card_${world.id}")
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
                                        .size(width = 160.dp, height = 105.dp)
                                        .graphicsLayer {
                                            alpha = if (!isChestUnlocked && !isChestClaimed) 0.58f else 1f
                                        }
                                )
                                if (!isChestUnlocked && !isChestClaimed) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xDD0F172A),
                                        border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                                        shadowElevation = 6.dp
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = "Locked",
                                            tint = Color(0xFFFBBF24),
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .size(22.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xB3000000),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isChestClaimed -> Color(0xFF10B981)
                                        isChestUnlocked -> Color(0xFFFBBF24)
                                        else -> Color(0xFF64748B)
                                    }
                                ),
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isChestClaimed -> "✅"
                                            isChestUnlocked -> "✨"
                                            else -> "🔒"
                                        },
                                        fontSize = 12.sp
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = when {
                                            isChestClaimed -> "${world.name} Treasure Claimed"
                                            isChestUnlocked -> "Tap to Claim ${world.name} Loot"
                                            else -> "Complete All Tasks ($completedLevelsCount/$totalLevelsCount) to Unlock Loot"
                                        },
                                        color = when {
                                            isChestClaimed -> Color(0xFF4ADE80)
                                            isChestUnlocked -> Color(0xFFFDE047)
                                            else -> Color(0xFFCBD5E1)
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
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
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF081433),
        border = BorderStroke(1.5.dp, Color(0xFF1E3A8A)),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(icon, fontSize = 15.sp)
            Text(
                text = value,
                color = Color.White,
                fontWeight = FontWeight.Black,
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
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF07112C),
        border = BorderStroke(
            if (isGlowingBorder) 2.dp else 1.5.dp,
            if (isGlowingBorder) Brush.linearGradient(listOf(Color(0xFF06B6D4), Color(0xFF10B981)))
            else Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF172554)))
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .then(
                if (isGlowingBorder) Modifier.shadow(8.dp, RoundedCornerShape(22.dp), spotColor = Color(0xFF06B6D4))
                else Modifier
            )
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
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
                )

                if (hasCheckmark) {
                    // Green checkmark badge overlapping right edge
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF22C55E),
                        border = BorderStroke(1.5.dp, Color.White),
                        modifier = Modifier
                            .size(20.dp)
                            .align(Alignment.CenterEnd)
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
                    // Center padlock on thumbnail
                    Surface(
                        shape = CircleShape,
                        color = Color(0x990A1128),
                        border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                        modifier = Modifier
                            .size(26.dp)
                            .align(Alignment.Center)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = "Locked",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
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
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White,
                    maxLines = 2,
                    lineHeight = 16.sp,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = description,
                    fontSize = 10.5.sp,
                    color = Color(0xFF94A3B8),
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
                    // Stars
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (i in 1..3) {
                            val filled = i <= starsEarned
                            Text(
                                text = if (filled) "⭐" else "☆",
                                fontSize = 11.sp,
                                color = if (filled) Color(0xFFFACC15) else Color(0xFF64748B)
                            )
                        }
                    }

                    // XP Pill
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0C223E),
                        border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("⚡", fontSize = 9.sp)
                            Spacer(Modifier.width(2.dp))
                            Text(
                                "+$xp XP",
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }

                    // Coins Pill
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF261D0B),
                        border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🪙", fontSize = 9.sp)
                            Spacer(Modifier.width(2.dp))
                            Text(
                                "+$coins",
                                color = Color(0xFFFACC15),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            // RIGHT ACTION BUTTON
            if (!isLocked) {
                // Bright 3D glossy neon green play button
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, Color(0xFF86EFAC)),
                    modifier = Modifier
                        .size(width = 52.dp, height = 46.dp)
                        .shadow(6.dp, RoundedCornerShape(16.dp), spotColor = Color(0xFF22C55E))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF4ADE80), Color(0xFF16A34A), Color(0xFF15803D))
                            ),
                            RoundedCornerShape(16.dp)
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = "Play Level",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            } else {
                // Slate metallic lock button
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.5.dp, Color(0xFF475569)),
                    modifier = Modifier
                        .size(width = 52.dp, height = 46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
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
            // Hero Intro Banner
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF13173B),
                border = BorderStroke(
                    1.5.dp,
                    Brush.linearGradient(
                        listOf(Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF06B6D4))
                    )
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "⚔️ Your English Odyssey",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = Color(0xFFFACC15)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Conquer quizzes, decipher listening audio, solve word puzzles, and speak to advance to the Fluent English Castle!",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f),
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
        color = Color(0xFF101435),
        border = BorderStroke(
            1.5.dp,
            if (isUnlocked) Brush.linearGradient(listOf(Color(world.themeColorHex), Color(0xFF38BDF8)))
            else Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
        ),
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
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Color Strip with World Emoji & Stars
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isUnlocked) gradientBrush else Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0x33000000),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(world.emoji, fontSize = 24.sp)
                            }
                        }
                        Column {
                            Text(
                                text = "World ${world.order}: ${world.name}",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            Text(
                                text = world.tagline,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }

                    // Unlock Badge or Star Count
                    if (isUnlocked) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0x33000000),
                            border = BorderStroke(1.dp, Color(0x55FFFFFF))
                        ) {
                            Text(
                                text = "⭐ $worldStars / $maxWorldStars",
                                color = Color(0xFFFACC15),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0x55000000),
                            border = BorderStroke(1.dp, Color(0xFF64748B))
                        ) {
                            Text(
                                text = "🔒 Need ${world.requiredTotalStars} ⭐",
                                color = Color(0xFFCBD5E1),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8),
                    lineHeight = 17.sp
                )

                // Level Progress
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUnlocked) "Levels: $completedLevelsCount / $totalLevelsCount Completed" else "Locked Territory",
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${world.levels.size} Interactive Missions",
                        fontSize = 11.sp,
                        color = Color(world.themeColorHex),
                        fontWeight = FontWeight.Bold
                    )
                }

                // Progress Indicator
                val progressFraction = if (totalLevelsCount > 0) completedLevelsCount.toFloat() / totalLevelsCount else 0f
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = Color(world.themeColorHex),
                    trackColor = Color(0xFF1E293B)
                )

                // Action Button
                if (isUnlocked) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(gradientBrush, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Enter ${world.name}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Return & World Hero
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFF1E244D), CircleShape)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "${world.emoji} ${world.name}",
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Complete missions to earn stars and unlock next realm",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }

        // Level Nodes List
        items(world.levels) { level ->
            val isUnlocked = level.isUnlocked || level.levelNumber == 1
            val isCompleted = level.isCompleted

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF11163A),
                border = BorderStroke(
                    1.dp,
                    if (isCompleted) Color(0xFF4ADE80)
                    else if (isUnlocked) Color(world.themeColorHex)
                    else Color(0xFF334155)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = isUnlocked) { onSelectLevel(level) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Level Number Circle with 3D feel
                    Surface(
                        shape = CircleShape,
                        color = if (isCompleted) Color(0xFF166534) else if (isUnlocked) Color(world.themeColorHex) else Color(0xFF1E293B),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isCompleted) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White)
                            } else if (isUnlocked) {
                                Text(level.iconEmoji, fontSize = 24.sp)
                            } else {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFF94A3B8))
                            }
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "Level ${level.levelNumber}: ${level.title}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = level.description,
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        // Stars Rating
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (i in 1..3) {
                                val filled = i <= level.starsEarned
                                Text(
                                    text = if (filled) "⭐" else "☆",
                                    fontSize = 14.sp,
                                    color = if (filled) Color(0xFFFACC15) else Color(0xFF64748B)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "+${level.xpReward} XP • +${level.coinsReward} 🪙",
                                fontSize = 11.sp,
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Arrow
                    if (isUnlocked) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Start Level",
                            tint = Color(world.themeColorHex),
                            modifier = Modifier.size(20.dp)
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
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF13173D),
                border = BorderStroke(1.dp, Color(0xFF2B3466)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(world.emoji, fontSize = 20.sp)
                        Column {
                            Text(
                                "Level ${level.levelNumber} • $resolvedTypeName",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                mission.title,
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xFF212850), CircleShape)
                            .testTag("adventure_mission_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Mission Prompt Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0F1335),
                border = BorderStroke(1.5.dp, Color(world.themeColorHex)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(world.themeColorHex).copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, Color(world.themeColorHex))
                    ) {
                        Text(
                            text = "$resolvedTypeEmoji $resolvedTypeName",
                            color = Color(world.themeColorHex),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    Text(
                        text = effectivePrompt,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )

                    if (mission.clue.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1E2652),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "💡 Clue: ${mission.clue}",
                                color = Color(0xFFFBBF24),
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
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF1E2652),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No answer options have been added for this mission yet. Please ask your teacher to edit this question.",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 13.sp,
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

                                val containerColor = when {
                                    quizSubmitted && isCorrect -> Color(0xFF166534)
                                    quizSubmitted && isSelected && !isCorrect -> Color(0xFF991B1B)
                                    isSelected -> Color(0xFF7C3AED)
                                    else -> Color(0xFF13173D)
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = containerColor,
                                    border = BorderStroke(
                                        1.2.dp,
                                        when {
                                            quizSubmitted && isCorrect -> Color(0xFF4ADE80)
                                            quizSubmitted && isSelected && !isCorrect -> Color(0xFFF87171)
                                            isSelected -> Color.White
                                            else -> Color(0xFF2C3565)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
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
                                                quizSubmitted && isCorrect -> Color(0xFF22C55E)
                                                quizSubmitted && isSelected && !isCorrect -> Color(0xFFEF4444)
                                                isSelected -> Color.White.copy(alpha = 0.25f)
                                                else -> Color(0xFF222A5A)
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = letter,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                        Text(
                                            text = option,
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 14.5.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (quizSubmitted && isCorrect) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = "Correct option", tint = Color(0xFF4ADE80))
                                        } else if (quizSubmitted && isSelected && !isCorrect) {
                                            Icon(Icons.Filled.Cancel, contentDescription = "Incorrect option", tint = Color(0xFFF87171))
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            if (!quizSubmitted) {
                                Button(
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("adventure_quiz_submit_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED))
                                ) {
                                    Text("Submit Answer", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            } else {
                                quizFeedback?.let { errMsg ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF3B1515),
                                        border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "❌ $errMsg",
                                            color = Color(0xFFFECACA),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                if (mission.explanation.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF141A40),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "📖 Explanation: ${mission.explanation}",
                                            color = Color(0xFFCBD5E1),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                if (!missionCompletedSuccess) {
                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = {
                                            quizSubmitted = false
                                            selectedQuizOption = null
                                            quizFeedback = null
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("adventure_quiz_retry_btn"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Try Again 🔄", fontWeight = FontWeight.Bold)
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
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF1E2652),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No puzzle pieces configured yet. Please edit this mission and add a target ${if (isWordPuzzle) "word" else "sentence"}.",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            // Word / Sentence Target Tray
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF0B0E2A),
                                border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        if (isWordPuzzle) "Tap letter tiles below to spell the word:"
                                        else "Tap word chips below to build the sentence:",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFF94A3B8)
                                    )

                                    if (selectedChips.isEmpty()) {
                                        Text(
                                            "--- [ Tap items below to place here ] ---",
                                            color = Color(0xFF64748B),
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(vertical = 12.dp)
                                        )
                                    } else {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            selectedChips.forEachIndexed { idx, chip ->
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = Color(0xFF7C3AED),
                                                    modifier = Modifier
                                                        .padding(4.dp)
                                                        .clickable(enabled = !missionCompletedSuccess) {
                                                            selectedChips = selectedChips.filterIndexed { i, _ -> i != idx }
                                                            availableChips = availableChips + chip
                                                            puzzleFeedback = null
                                                        }
                                                ) {
                                                    Text(
                                                        text = chip.text,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Available Pieces
                            Text(
                                text = if (isWordPuzzle) "Available Letters:" else "Available Word Pieces:",
                                fontSize = 12.sp,
                                color = Color(0xFFCBD5E1),
                                fontWeight = FontWeight.Bold
                            )

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                availableChips.forEachIndexed { idx, chip ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF1E2652),
                                        border = BorderStroke(1.dp, Color(0xFF3B487A)),
                                        modifier = Modifier
                                            .padding(4.dp)
                                            .clickable(enabled = !missionCompletedSuccess) {
                                                selectedChips = selectedChips + chip
                                                availableChips = availableChips.filterIndexed { i, _ -> i != idx }
                                                puzzleFeedback = null
                                            }
                                    ) {
                                        Text(
                                            text = chip.text,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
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
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("adventure_puzzle_reset_btn")
                                ) {
                                    Text("Reset")
                                }

                                Button(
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
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .height(48.dp)
                                        .testTag("adventure_puzzle_verify_btn")
                                ) {
                                    Text("Verify & Claim", fontWeight = FontWeight.Bold)
                                }
                            }

                            // Puzzle Feedback Warning Card
                            puzzleFeedback?.let { feedback ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF3B1515),
                                    border = BorderStroke(1.dp, Color(0xFFEF4444)),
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
                                            color = Color(0xFFFECACA),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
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
                        // Native Audio Speaker Trigger
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF151B44),
                            border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(36.dp))
                                Text("Listen to Native Speaker Audio", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { viewModel.speakAudio(effectiveAudioPrompt, slow = false) },
                                        enabled = effectiveAudioPrompt.isNotBlank(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("adventure_listening_play_btn")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Play Audio", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.speakAudio(effectiveAudioPrompt, slow = true) },
                                        enabled = effectiveAudioPrompt.isNotBlank(),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("adventure_listening_slow_btn")
                                    ) {
                                        Text("🐢 Slow", color = Color(0xFF7DD3FC), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (cleanQuizOptions.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF1E2652),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No answer options have been added for this listening challenge yet.",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            // Answer Options
                            cleanQuizOptions.forEachIndexed { idx, option ->
                                val letter = ('A' + idx).toString()
                                val isSelected = selectedQuizOption == option
                                val isCorrect = AdventureMissionHelper.isOptionCorrect(
                                    selectedOption = option,
                                    rawCorrectAnswer = mission.correctAnswer,
                                    cleanOptions = cleanQuizOptions
                                )

                                val bg = when {
                                    quizSubmitted && isCorrect -> Color(0xFF166534)
                                    quizSubmitted && isSelected && !isCorrect -> Color(0xFF991B1B)
                                    isSelected -> Color(0xFF0284C7)
                                    else -> Color(0xFF13173D)
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = bg,
                                    border = BorderStroke(
                                        1.2.dp,
                                        when {
                                            quizSubmitted && isCorrect -> Color(0xFF4ADE80)
                                            quizSubmitted && isSelected && !isCorrect -> Color(0xFFF87171)
                                            isSelected -> Color.White
                                            else -> Color(0xFF2A3462)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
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
                                                quizSubmitted && isCorrect -> Color(0xFF22C55E)
                                                quizSubmitted && isSelected && !isCorrect -> Color(0xFFEF4444)
                                                isSelected -> Color.White.copy(alpha = 0.25f)
                                                else -> Color(0xFF222A5A)
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = letter,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                        Text(option, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                        if (quizSubmitted && isCorrect) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = "Correct option", tint = Color(0xFF4ADE80))
                                        } else if (quizSubmitted && isSelected && !isCorrect) {
                                            Icon(Icons.Filled.Cancel, contentDescription = "Incorrect option", tint = Color(0xFFF87171))
                                        }
                                    }
                                }
                            }

                            if (!quizSubmitted) {
                                Button(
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("adventure_listening_confirm_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                                ) {
                                    Text("Confirm Answer", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                if (!missionCompletedSuccess) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF3B1515),
                                        border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = quizFeedback ?: "Try listening again!",
                                            color = Color(0xFFFECACA),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(12.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }

                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = {
                                            quizSubmitted = false
                                            selectedQuizOption = null
                                            quizFeedback = null
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("adventure_listening_retry_btn"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Listen & Try Again 🔄", fontWeight = FontWeight.Bold)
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
                        // Spoken Target Sentence
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF11173F),
                            border = BorderStroke(1.5.dp, Color(0xFFA855F7)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Speak This Sentence Loud & Clear:", fontSize = 12.sp, color = Color(0xFF94A3B8))
                                Text(
                                    text = "\"$effectiveSpeakingTarget\"",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(Modifier.height(4.dp))

                                OutlinedButton(
                                    onClick = { viewModel.speakAudio(effectiveAudioPrompt) },
                                    enabled = effectiveAudioPrompt.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                ) {
                                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Listen to Native Pronunciation", fontSize = 12.sp)
                                }
                            }
                        }

                        // Microphone Orb
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0C1033),
                            border = BorderStroke(
                                3.dp,
                                Brush.sweepGradient(listOf(Color(0xFF00E5FF), Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFF00E5FF)))
                            ),
                            modifier = Modifier
                                .size(100.dp)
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
                                .testTag("adventure_speaking_mic_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                    contentDescription = "Mic",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        Text(
                            text = if (isListening) "Listening... Speak Now!" else "Tap Mic to Speak",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )

                        // Sample voice button
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF1A1F45),
                            border = BorderStroke(1.dp, Color(0xFF3B487A)),
                            modifier = Modifier
                                .clickable(enabled = effectiveSpeakingTarget.isNotBlank()) {
                                    viewModel.simulateVoiceInput(effectiveSpeakingTarget)
                                }
                                .testTag("adventure_speaking_sample_btn")
                        ) {
                            Text(
                                "🔊 Test with Sample Voice",
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }

                        // Speech Evaluation Feedback
                        lastEval?.let { eval ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (eval.pronunciationScore >= 75) Color(0xFF14532D) else Color(0xFF78350F),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        "Pronunciation Score: ${eval.pronunciationScore}%",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        eval.feedback,
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.9f),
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
                                        onClick = {
                                            viewModel.clearEvaluation()
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Re-try 🎤", fontWeight = FontWeight.SemiBold)
                                    }

                                    Button(
                                        onClick = {
                                            val result = viewModel.completeAdventureMission(world.id, level.id, mission.id, eval.pronunciationScore)
                                            earnedStars = result.first
                                            missionCompletedSuccess = true
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                                        modifier = Modifier.weight(1.5f).height(48.dp)
                                    ) {
                                        Text("Claim Reward ⭐", fontWeight = FontWeight.Bold)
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
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0F2E1E),
                    border = BorderStroke(1.5.dp, Color(0xFF4ADE80)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("🎉 Mission Conquered!", fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color(0xFF4ADE80))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 1..earnedStars) {
                                Text("⭐", fontSize = 24.sp)
                            }
                        }
                        Text("+${mission.xp} XP • +${mission.coins} Coins Credited!", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)

                        Spacer(Modifier.height(4.dp))

                        Button(
                            onClick = onNextMission,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (isLastMissionInLevel) "🏆 Level ${level.levelNumber} Completed! Return to Island Map 🗺️"
                                else "Next Quest ➡️",
                                fontWeight = FontWeight.Bold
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
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF141944),
                border = BorderStroke(1.dp, Color(0xFF3B487A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🏆", fontSize = 32.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "Adventure Hall of Fame",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                        Text(
                            "Top adventurers ranked by stars, coins and XP",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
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
                shape = RoundedCornerShape(16.dp),
                color = if (entry.isCurrentUser) Color(0xFF261858) else Color(0xFF111538),
                border = BorderStroke(
                    1.dp,
                    if (entry.isCurrentUser) Color(0xFFA855F7) else Color(0xFF242C5B)
                ),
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
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.width(36.dp)
                    )

                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1E2652),
                        modifier = Modifier.size(38.dp)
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
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (entry.isCurrentUser) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF7C3AED)
                                ) {
                                    Text(
                                        "YOU",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        softWrap = false,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${entry.className} • ${entry.currentWorld}",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "⭐ ${entry.totalStars}",
                            color = Color(0xFFFACC15),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${entry.xp} XP",
                            color = Color(0xFF38BDF8),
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
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF141A40),
                border = BorderStroke(1.dp, Color(0xFF3B487A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🎖️", fontSize = 32.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "Adventure Trophy Cabinet",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                        Text(
                            "Earn badges by conquering all 5 worlds and collecting stars",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }

        items(badges) { badge ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (badge.isUnlocked) Color(0xFF121B40) else Color(0xFF0F1228),
                border = BorderStroke(
                    1.dp,
                    if (badge.isUnlocked) Color(0xFFFACC15) else Color(0xFF283058)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (badge.isUnlocked) Color(0xFF261D52) else Color(0xFF181C38),
                        border = BorderStroke(
                            1.dp,
                            if (badge.isUnlocked) Color(0xFFFACC15) else Color(0xFF3B487A)
                        ),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = badge.emoji,
                                fontSize = 26.sp,
                                modifier = Modifier.then(if (!badge.isUnlocked) Modifier else Modifier)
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
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                            if (badge.isUnlocked) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF166534)
                                ) {
                                    Text(
                                        "UNLOCKED",
                                        color = Color(0xFF4ADE80),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = badge.worldName,
                            fontSize = 11.sp,
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = badge.description,
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }
    }
}

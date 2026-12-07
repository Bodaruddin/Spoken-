@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.MainViewModel
import com.example.ui.theme.*
import com.example.util.AdventureMissionHelper

// -------------------------------------------------------------
// ADMIN WORLD & MISSION MANAGEMENT LIST
// -------------------------------------------------------------
@Composable
fun AdventureWorldsManagementList(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(14.dp)
) {
    val worlds by viewModel.adventureWorlds.collectAsState()
    val missionTypes by viewModel.adventureMissionTypes.collectAsState()

    var showCreateWorldDialog by remember { mutableStateOf(false) }
    var worldToEdit by remember { mutableStateOf<AdventureWorld?>(null) }
    var worldForNewLevel by remember { mutableStateOf<AdventureWorld?>(null) }
    var levelToEdit by remember { mutableStateOf<Pair<String, AdventureLevel>?>(null) }
    var levelForNewMission by remember { mutableStateOf<Pair<String, AdventureLevel>?>(null) } // Pair(worldId, level)
    var missionToEdit by remember { mutableStateOf<Triple<String, String, AdventureMission>?>(null) } // worldId, levelId, mission
    var worldToDelete by remember { mutableStateOf<AdventureWorld?>(null) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    var showAddMissionTypeDialog by remember { mutableStateOf(false) }
    var missionTypeToEdit by remember { mutableStateOf<AdventureMissionTypeConfig?>(null) }
    var missionTypeToDelete by remember { mutableStateOf<AdventureMissionTypeConfig?>(null) }
    var onMissionTypeCreated by remember { mutableStateOf<((AdventureMissionTypeConfig) -> Unit)?>(null) }
    var missionTypesExpanded by remember { mutableStateOf(false) }

    var expandedWorldId by remember { mutableStateOf<String?>(worlds.firstOrNull()?.id) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            // Header Action Banner
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF131842),
                border = BorderStroke(1.dp, Color(0xFF38437D)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "English Adventure Worlds (${worlds.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                        Text(
                            "Manage worlds, levels, questions & interactive missions",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { showResetConfirmDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF64748B)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFCBD5E1)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Reset Defaults", modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset", fontSize = 11.sp)
                        }

                        Button(
                            onClick = { showCreateWorldDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                            modifier = Modifier.testTag("admin_add_world_btn"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add World", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            // Manage Mission Types Collapsible Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF10153A),
                border = BorderStroke(1.dp, Color(0xFF6366F1).copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("adventure_mission_types_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { missionTypesExpanded = !missionTypesExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF312E81),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("🏷️", fontSize = 18.sp)
                                }
                            }
                            Column {
                                Text(
                                    text = "Mission Types (${missionTypes.size})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "Add, edit, or delete mission types for Adventure levels",
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    onMissionTypeCreated = null
                                    showAddMissionTypeDialog = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 36.dp)
                                    .testTag("adventure_card_add_mission_type_btn")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Add Type", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Icon(
                                imageVector = if (missionTypesExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (missionTypesExpanded) "Collapse mission types" else "Expand mission types",
                                tint = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    AnimatedVisibility(visible = missionTypesExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            missionTypes.forEach { typeConfig ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF171D4B),
                                    border = BorderStroke(1.dp, Color(0xFF313D75)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("adventure_mission_type_row_${typeConfig.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(typeConfig.emoji, fontSize = 20.sp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = typeConfig.displayName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Format: ${typeConfig.baseType.displayName}",
                                                fontSize = 11.sp,
                                                color = Color(0xFF93C5FD)
                                            )
                                        }
                                        IconButton(
                                            onClick = { missionTypeToEdit = typeConfig },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("adventure_card_edit_type_${typeConfig.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.Edit,
                                                contentDescription = "Edit ${typeConfig.displayName}",
                                                tint = Color(0xFFFBBF24),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { missionTypeToDelete = typeConfig },
                                            enabled = missionTypes.size > 1,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("adventure_card_delete_type_${typeConfig.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete ${typeConfig.displayName}",
                                                tint = if (missionTypes.size > 1) Color(0xFFF87171) else Color(0xFF475569),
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

        items(worlds.sortedBy { it.order }) { world ->
            val isExpanded = expandedWorldId == world.id

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF101438),
                border = BorderStroke(1.2.dp, Color(world.themeColorHex).copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // World Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedWorldId = if (isExpanded) null else world.id
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(world.themeColorHex).copy(alpha = 0.2f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(world.emoji, fontSize = 22.sp)
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "World ${world.order}: ${world.name}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "(${world.levels.size})",
                                    fontSize = 11.sp,
                                    color = Color(world.themeColorHex)
                                )
                            }
                            Text(
                                text = "Unlocks at ${world.requiredTotalStars} ⭐ • ${world.tagline}",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { worldForNewLevel = world },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Filled.AddCircle, contentDescription = "Add Level", tint = Color(0xFF38BDF8), modifier = Modifier.size(19.dp))
                        }

                        IconButton(
                            onClick = { worldToEdit = world },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit World", tint = Color(0xFFFBBF24), modifier = Modifier.size(17.dp))
                        }

                        IconButton(
                            onClick = { worldToDelete = world },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete World", tint = Color(0xFFF87171), modifier = Modifier.size(17.dp))
                        }

                        Icon(
                            imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Expanded Levels Section
                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0C0F2B))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Levels inside ${world.name}:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFFCBD5E1)
                            )

                            if (world.levels.isEmpty()) {
                                Text(
                                    "No levels created yet. Click '+' to add the first level.",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B),
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                world.levels.forEach { level ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF141940),
                                        border = BorderStroke(1.dp, Color(0xFF283262)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(level.iconEmoji, fontSize = 15.sp)
                                                    Text(
                                                        "Level ${level.levelNumber}: ${level.title}",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.5.sp,
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                }

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = Color(0xFF0369A1).copy(alpha = 0.35f),
                                                        modifier = Modifier.padding(end = 2.dp)
                                                    ) {
                                                        Text(
                                                            "+${level.xpReward} XP",
                                                            fontSize = 10.sp,
                                                            color = Color(0xFF38BDF8),
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { levelForNewMission = Pair(world.id, level) },
                                                        modifier = Modifier.size(26.dp)
                                                    ) {
                                                        Icon(Icons.Filled.Add, contentDescription = "Add Question", tint = Color(0xFF4ADE80), modifier = Modifier.size(15.dp))
                                                    }
                                                    IconButton(
                                                        onClick = { levelToEdit = Pair(world.id, level) },
                                                        modifier = Modifier.size(26.dp)
                                                    ) {
                                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Level", tint = Color(0xFFFBBF24), modifier = Modifier.size(14.dp))
                                                    }
                                                    IconButton(
                                                        onClick = { viewModel.deleteAdventureLevel(world.id, level.id) },
                                                        modifier = Modifier.size(26.dp)
                                                    ) {
                                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Level", tint = Color(0xFFF87171), modifier = Modifier.size(15.dp))
                                                    }
                                                }
                                            }

                                            // Missions list
                                            level.missions.forEach { mission ->
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = Color(0xFF1C2250),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .padding(end = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                        ) {
                                                            Text(mission.resolvedTypeEmoji(missionTypes), fontSize = 13.sp)
                                                            Text(
                                                                mission.title,
                                                                color = Color.White,
                                                                fontSize = 11.5.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f, fill = false)
                                                            )
                                                            Text(
                                                                "(${mission.resolvedTypeDisplayName(missionTypes)})",
                                                                color = Color(0xFF94A3B8),
                                                                fontSize = 10.sp,
                                                                maxLines = 1
                                                            )
                                                        }

                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            IconButton(
                                                                onClick = { missionToEdit = Triple(world.id, level.id, mission) },
                                                                modifier = Modifier.size(24.dp)
                                                            ) {
                                                                Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = Color(0xFFFBBF24), modifier = Modifier.size(13.dp))
                                                            }
                                                            IconButton(
                                                                onClick = { viewModel.deleteAdventureMission(world.id, level.id, mission.id) },
                                                                modifier = Modifier.size(24.dp)
                                                            ) {
                                                                Icon(Icons.Filled.Close, contentDescription = "Delete", tint = Color(0xFFF87171), modifier = Modifier.size(14.dp))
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
                }
            }
        }
    }

    // -------------------------------------------------------------
    // DIALOGS: ADD WORLD, LEVEL, MISSION
    // -------------------------------------------------------------
    if (showCreateWorldDialog) {
        var name by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var tagline by remember { mutableStateOf("") }
        var emoji by remember { mutableStateOf("🏝️") }
        var reqStars by remember { mutableStateOf("0") }

        AlertDialog(
            onDismissRequest = { showCreateWorldDialog = false },
            title = { Text("Create Adventure World", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("World Name") },
                        placeholder = { Text("e.g. Vocabulary Island") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tagline,
                        onValueChange = { tagline = it },
                        label = { Text("Tagline") },
                        placeholder = { Text("e.g. Realm of Lexical Discovery") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = emoji,
                            onValueChange = { emoji = it },
                            label = { Text("Emoji") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = reqStars,
                            onValueChange = { reqStars = it },
                            label = { Text("Required Stars") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            viewModel.addAdventureWorld(
                                name = name,
                                description = description,
                                tagline = tagline,
                                emoji = emoji,
                                requiredStars = reqStars.toIntOrNull() ?: 0
                            )
                            showCreateWorldDialog = false
                        }
                    }
                ) {
                    Text("Create World")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateWorldDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    worldForNewLevel?.let { world ->
        var title by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var emoji by remember { mutableStateOf("⭐") }
        var xp by remember { mutableStateOf("70") }
        var coins by remember { mutableStateOf("30") }

        AlertDialog(
            onDismissRequest = { worldForNewLevel = null },
            title = { Text("Add Level to ${world.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Level Title") },
                        placeholder = { Text("e.g. Coral Reef Sanctuary") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = emoji,
                            onValueChange = { emoji = it },
                            label = { Text("Emoji") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = xp,
                            onValueChange = { xp = it },
                            label = { Text("XP Reward") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = coins,
                        onValueChange = { coins = it },
                        label = { Text("Coins Reward") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            viewModel.addAdventureLevel(
                                worldId = world.id,
                                title = title,
                                description = description,
                                emoji = emoji,
                                xp = xp.toIntOrNull() ?: 70,
                                coins = coins.toIntOrNull() ?: 30
                            )
                            worldForNewLevel = null
                        }
                    }
                ) {
                    Text("Add Level")
                }
            },
            dismissButton = {
                TextButton(onClick = { worldForNewLevel = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    levelForNewMission?.let { (worldId, level) ->
        AdventureMissionEditorDialog(
            isEdit = false,
            initialMission = null,
            missionTypes = missionTypes,
            onDismiss = { levelForNewMission = null },
            onAddMissionType = { onCreated ->
                onMissionTypeCreated = onCreated
                showAddMissionTypeDialog = true
            },
            onEditMissionType = { missionTypeToEdit = it },
            onDeleteMissionType = { missionTypeToDelete = it },
            onSave = { result ->
                viewModel.addAdventureMission(
                    worldId = worldId,
                    levelId = level.id,
                    title = result.title,
                    description = result.description,
                    type = result.baseType,
                    targetSentence = result.targetSentence,
                    options = result.options,
                    correctAnswer = result.correctAnswer,
                    clue = result.clue,
                    xp = 40,
                    coins = 20,
                    missionTypeId = result.missionTypeId,
                    customTypeName = result.customTypeName,
                    customTypeEmoji = result.customTypeEmoji
                )
                levelForNewMission = null
            }
        )
    }

    worldToDelete?.let { world ->
        AlertDialog(
            onDismissRequest = { worldToDelete = null },
            title = { Text("Delete World ${world.name}?") },
            text = { Text("This will permanently remove this adventure world and all its missions.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAdventureWorld(world.id)
                        worldToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { worldToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    worldToEdit?.let { world ->
        var name by remember(world.id) { mutableStateOf(world.name) }
        var description by remember(world.id) { mutableStateOf(world.description) }
        var tagline by remember(world.id) { mutableStateOf(world.tagline) }
        var emoji by remember(world.id) { mutableStateOf(world.emoji) }
        var reqStars by remember(world.id) { mutableStateOf(world.requiredTotalStars.toString()) }

        AlertDialog(
            onDismissRequest = { worldToEdit = null },
            title = { Text("Edit Adventure World", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("World Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tagline,
                        onValueChange = { tagline = it },
                        label = { Text("Tagline") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = emoji,
                            onValueChange = { emoji = it },
                            label = { Text("Emoji") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = reqStars,
                            onValueChange = { reqStars = it },
                            label = { Text("Required Stars") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            viewModel.updateAdventureWorld(
                                world.copy(
                                    name = name.trim(),
                                    tagline = tagline.trim(),
                                    description = description.trim(),
                                    emoji = emoji.ifBlank { "🗺️" },
                                    requiredTotalStars = reqStars.toIntOrNull() ?: 0
                                )
                            )
                            worldToEdit = null
                        }
                    }
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { worldToEdit = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    levelToEdit?.let { (worldId, level) ->
        var title by remember(level.id) { mutableStateOf(level.title) }
        var description by remember(level.id) { mutableStateOf(level.description) }
        var emoji by remember(level.id) { mutableStateOf(level.iconEmoji) }
        var xp by remember(level.id) { mutableStateOf(level.xpReward.toString()) }
        var coins by remember(level.id) { mutableStateOf(level.coinsReward.toString()) }

        AlertDialog(
            onDismissRequest = { levelToEdit = null },
            title = { Text("Edit Level: ${level.title}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Level Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = emoji,
                            onValueChange = { emoji = it },
                            label = { Text("Emoji") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = xp,
                            onValueChange = { xp = it },
                            label = { Text("XP Reward") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = coins,
                        onValueChange = { coins = it },
                        label = { Text("Coins Reward") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            viewModel.updateAdventureLevel(
                                worldId = worldId,
                                levelId = level.id,
                                title = title,
                                description = description,
                                emoji = emoji,
                                xp = xp.toIntOrNull() ?: 70,
                                coins = coins.toIntOrNull() ?: 30
                            )
                            levelToEdit = null
                        }
                    }
                ) {
                    Text("Save Level")
                }
            },
            dismissButton = {
                TextButton(onClick = { levelToEdit = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    missionToEdit?.let { (worldId, levelId, mission) ->
        AdventureMissionEditorDialog(
            isEdit = true,
            initialMission = mission,
            missionTypes = missionTypes,
            onDismiss = { missionToEdit = null },
            onAddMissionType = { onCreated ->
                onMissionTypeCreated = onCreated
                showAddMissionTypeDialog = true
            },
            onEditMissionType = { missionTypeToEdit = it },
            onDeleteMissionType = { missionTypeToDelete = it },
            onSave = { result ->
                viewModel.updateAdventureMission(
                    worldId = worldId,
                    levelId = levelId,
                    missionId = mission.id,
                    title = result.title,
                    description = result.description,
                    type = result.baseType,
                    targetSentence = result.targetSentence,
                    options = result.options,
                    correctAnswer = result.correctAnswer,
                    clue = result.clue,
                    xp = mission.xp,
                    coins = mission.coins,
                    missionTypeId = result.missionTypeId,
                    customTypeName = result.customTypeName,
                    customTypeEmoji = result.customTypeEmoji
                )
                missionToEdit = null
            }
        )
    }

    if (showAddMissionTypeDialog) {
        AdventureMissionTypeEditorDialog(
            initial = null,
            onDismiss = {
                showAddMissionTypeDialog = false
                onMissionTypeCreated = null
            },
            onSave = { displayName, emoji, baseType ->
                val created = viewModel.addAdventureMissionType(
                    displayName = displayName,
                    emoji = emoji,
                    baseType = baseType
                )
                onMissionTypeCreated?.invoke(created)
                onMissionTypeCreated = null
                showAddMissionTypeDialog = false
            }
        )
    }

    missionTypeToEdit?.let { editingType ->
        AdventureMissionTypeEditorDialog(
            initial = editingType,
            onDismiss = { missionTypeToEdit = null },
            onSave = { displayName, emoji, baseType ->
                viewModel.updateAdventureMissionType(
                    id = editingType.id,
                    displayName = displayName,
                    emoji = emoji,
                    baseType = baseType
                )
                missionTypeToEdit = null
            }
        )
    }

    missionTypeToDelete?.let { deletingType ->
        AlertDialog(
            onDismissRequest = { missionTypeToDelete = null },
            title = { Text("Delete Mission Type?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Remove \"${deletingType.emoji} ${deletingType.displayName}\" from selectable mission types? Existing missions will continue to work cleanly.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAdventureMissionType(deletingType.id)
                        missionTypeToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("adventure_confirm_delete_mission_type_btn")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { missionTypeToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Restore Official Adventure Worlds?", fontWeight = FontWeight.Bold) },
            text = { Text("This will reset the English Adventure worlds, levels, and missions back to the official default curriculum (Vocabulary Island, Ocean Reef, Pirate Harbor, Dragon Mountains, Castle of Wisdom).") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetAdventureWorldsToDefault()
                        showResetConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED))
                ) {
                    Text("Restore Defaults")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private data class AdventureMissionFormSubmission(
    val title: String,
    val description: String,
    val baseType: AdventureMissionType,
    val targetSentence: String,
    val options: List<String>,
    val correctAnswer: String,
    val clue: String,
    val missionTypeId: String,
    val customTypeName: String,
    val customTypeEmoji: String
)

@Composable
private fun AdventureMissionEditorDialog(
    isEdit: Boolean,
    initialMission: AdventureMission?,
    missionTypes: List<AdventureMissionTypeConfig>,
    onDismiss: () -> Unit,
    onAddMissionType: ((AdventureMissionTypeConfig) -> Unit) -> Unit,
    onEditMissionType: (AdventureMissionTypeConfig) -> Unit,
    onDeleteMissionType: (AdventureMissionTypeConfig) -> Unit,
    onSave: (AdventureMissionFormSubmission) -> Unit
) {
    val formKey = initialMission?.id ?: "new_mission"

    var selectedTypeId by remember(formKey) {
        val initialId = if (initialMission != null) {
            missionTypes.firstOrNull { it.id == initialMission.missionTypeId }?.id
                ?: missionTypes.firstOrNull { it.baseType == initialMission.type }?.id
                ?: missionTypes.firstOrNull()?.id
                ?: initialMission.type.name
        } else {
            missionTypes.firstOrNull()?.id ?: AdventureMissionType.QUIZ.name
        }
        mutableStateOf(initialId)
    }

    val selectedTypeConfig = missionTypes.firstOrNull { it.id == selectedTypeId }
        ?: missionTypes.firstOrNull()
        ?: AdventureMissionTypeConfig(
            id = initialMission?.missionTypeId?.ifBlank { initialMission.type.name } ?: AdventureMissionType.QUIZ.name,
            displayName = initialMission?.resolvedTypeDisplayName(missionTypes) ?: AdventureMissionType.QUIZ.displayName,
            emoji = initialMission?.resolvedTypeEmoji(missionTypes) ?: AdventureMissionType.QUIZ.emoji,
            baseType = initialMission?.type ?: AdventureMissionType.QUIZ,
            isDefault = false
        )

    LaunchedEffect(missionTypes) {
        if (missionTypes.none { it.id == selectedTypeId } && missionTypes.isNotEmpty()) {
            selectedTypeId = missionTypes.first().id
        }
    }

    val initialCleanOptions = remember(formKey) {
        val cleaned = if (initialMission != null) {
            AdventureMissionHelper.sanitizeOptions(initialMission.options, initialMission.correctAnswer)
        } else {
            emptyList()
        }
        when {
            cleaned.size >= 4 -> cleaned.take(6)
            cleaned.isNotEmpty() -> cleaned + List((4 - cleaned.size).coerceAtLeast(0)) { "" }
            else -> listOf("", "", "", "")
        }
    }

    val initialCorrectIndex = remember(formKey) {
        if (initialMission == null) {
            0
        } else {
            val resolved = AdventureMissionHelper.resolveCorrectAnswer(initialMission.correctAnswer, initialCleanOptions)
            val idx = initialCleanOptions.indexOfFirst {
                it.isNotBlank() && it.trim().equals(resolved.trim(), ignoreCase = true)
            }
            if (idx >= 0) idx else 0
        }
    }

    var title by remember(formKey) { mutableStateOf(initialMission?.title ?: "") }
    var description by remember(formKey) { mutableStateOf(initialMission?.description ?: "") }
    var targetSentence by remember(formKey) {
        mutableStateOf(
            initialMission?.let { m ->
                m.targetSentence.ifBlank { m.audioPrompt.ifBlank { m.correctAnswer } }
            } ?: ""
        )
    }
    var targetWord by remember(formKey) {
        mutableStateOf(
            initialMission?.let { m ->
                m.correctAnswer.ifBlank { m.targetSentence }
            } ?: ""
        )
    }
    var optionFields by remember(formKey) { mutableStateOf(initialCleanOptions) }
    var correctOptionIndex by remember(formKey) { mutableIntStateOf(initialCorrectIndex) }
    var clue by remember(formKey) { mutableStateOf(initialMission?.clue ?: "") }
    var validationError by remember(formKey) { mutableStateOf<String?>(null) }

    val activeEngine = selectedTypeConfig.baseType
    val needsOptions = activeEngine == AdventureMissionType.QUIZ ||
        activeEngine == AdventureMissionType.LISTENING_CHALLENGE

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Mission / Question" else "Add Mission / Question",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdventureMissionTypeSelectorSection(
                    missionTypes = missionTypes,
                    selectedType = selectedTypeConfig,
                    onSelectType = {
                        selectedTypeId = it.id
                        validationError = null
                    },
                    onAddType = {
                        onAddMissionType { created ->
                            selectedTypeId = created.id
                            validationError = null
                        }
                    },
                    onEditSelectedType = onEditMissionType,
                    onDeleteSelectedType = onDeleteMissionType
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        validationError = null
                    },
                    label = { Text("Mission Title *") },
                    placeholder = { Text("e.g. ${selectedTypeConfig.displayName} Challenge") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adventure_mission_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        validationError = null
                    },
                    label = { Text("Question / Instructions") },
                    placeholder = {
                        Text(
                            when (activeEngine) {
                                AdventureMissionType.QUIZ -> "e.g. Choose the correct synonym of Happy"
                                AdventureMissionType.WORD_PUZZLE -> "e.g. Unscramble the letters to form the word"
                                AdventureMissionType.SENTENCE_BUILDER -> "e.g. Arrange the words into a correct sentence"
                                AdventureMissionType.LISTENING_CHALLENGE -> "e.g. Listen to the audio and select the right answer"
                                AdventureMissionType.SPEAKING_CHALLENGE -> "e.g. Speak the sentence clearly into the microphone"
                            }
                        )
                    },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adventure_mission_description_input")
                )

                when (activeEngine) {
                    AdventureMissionType.QUIZ,
                    AdventureMissionType.LISTENING_CHALLENGE -> {
                        if (activeEngine == AdventureMissionType.LISTENING_CHALLENGE) {
                            OutlinedTextField(
                                value = targetSentence,
                                onValueChange = {
                                    targetSentence = it
                                    validationError = null
                                },
                                label = { Text("Audio Text (Spoken to Student) *") },
                                placeholder = { Text("e.g. The library opens at nine o'clock every morning.") },
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("adventure_mission_audio_input")
                            )
                        }

                        // Dedicated Individual Option Fields with Tap-to-Mark Correct Answer
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Answer Options *",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    )
                                    Text(
                                        text = "Tap A/B/C/D circle to mark the correct answer",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (optionFields.size < 6) {
                                    TextButton(
                                        onClick = { optionFields = optionFields + "" },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("adventure_add_option_field_btn")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("Add Option", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            optionFields.forEachIndexed { idx, optVal ->
                                val letter = ('A' + idx).toString()
                                val isMarkedCorrect = correctOptionIndex == idx

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isMarkedCorrect) Color(0xFF16A34A) else MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(
                                            1.5.dp,
                                            if (isMarkedCorrect) Color(0xFF4ADE80) else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clickable {
                                                correctOptionIndex = idx
                                                validationError = null
                                            }
                                            .testTag("adventure_option_correct_$idx")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isMarkedCorrect) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = "Marked as correct answer",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            } else {
                                                Text(
                                                    text = letter,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = optVal,
                                        onValueChange = { typed ->
                                            validationError = null
                                            // Auto-split if teacher pastes a full A/B/C/D or multiline list into any box
                                            val looksMultiOption = typed.contains("\n") ||
                                                typed.contains(";") ||
                                                typed.contains("|") ||
                                                Regex("""[A-Fa-f][)\].:]\s+\S.*[B-Fb-f][)\].:]\s+\S""").containsMatchIn(typed)
                                            if (looksMultiOption) {
                                                val parsed = AdventureMissionHelper.parseRawOptionsText(typed)
                                                if (parsed.size >= 2) {
                                                    val nextList = parsed.take(6).toMutableList()
                                                    while (nextList.size < 4) nextList.add("")
                                                    optionFields = nextList
                                                    if (correctOptionIndex !in nextList.indices || nextList[correctOptionIndex].isBlank()) {
                                                        correctOptionIndex = 0
                                                    }
                                                    return@OutlinedTextField
                                                }
                                            }
                                            optionFields = optionFields.toMutableList().also { list ->
                                                list[idx] = typed.replace("\n", " ")
                                            }
                                        },
                                        label = {
                                            Text(if (isMarkedCorrect) "Option $letter (Correct ✓)" else "Option $letter")
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("adventure_option_input_$idx")
                                    )

                                    if (optionFields.size > 2) {
                                        IconButton(
                                            onClick = {
                                                val updated = optionFields.filterIndexed { i, _ -> i != idx }
                                                optionFields = updated
                                                if (correctOptionIndex == idx) {
                                                    correctOptionIndex = 0
                                                } else if (correctOptionIndex > idx) {
                                                    correctOptionIndex -= 1
                                                }
                                            },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .testTag("adventure_option_remove_$idx")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove Option $letter",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            val previewCorrect = optionFields.getOrNull(correctOptionIndex)?.trim().orEmpty()
                            if (previewCorrect.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF14532D).copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "✓ Correct Answer: $previewCorrect",
                                        color = Color(0xFF86EFAC),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    AdventureMissionType.WORD_PUZZLE -> {
                        OutlinedTextField(
                            value = targetWord,
                            onValueChange = {
                                targetWord = it
                                validationError = null
                            },
                            label = { Text("Target Word to Unscramble *") },
                            placeholder = { Text("e.g. COMPASS or HAPPINESS") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("adventure_mission_word_input")
                        )
                        val cleanLetters = targetWord.trim().filter { !it.isWhitespace() }
                        if (cleanLetters.isNotEmpty()) {
                            Text(
                                text = "Letter tiles (${cleanLetters.length}): ${cleanLetters.toList().joinToString(" • ")}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    AdventureMissionType.SENTENCE_BUILDER -> {
                        OutlinedTextField(
                            value = targetSentence,
                            onValueChange = {
                                targetSentence = it
                                validationError = null
                            },
                            label = { Text("Correct Sentence to Build *") },
                            placeholder = { Text("e.g. I enjoy learning new English words every day.") },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("adventure_mission_sentence_input")
                        )
                        val words = targetSentence.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                        if (words.isNotEmpty()) {
                            Text(
                                text = "Word chips (${words.size}): ${words.joinToString(" | ")}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    AdventureMissionType.SPEAKING_CHALLENGE -> {
                        OutlinedTextField(
                            value = targetSentence,
                            onValueChange = {
                                targetSentence = it
                                validationError = null
                            },
                            label = { Text("Sentence for Student to Speak *") },
                            placeholder = { Text("e.g. Good morning, how are you feeling today?") },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("adventure_mission_speaking_input")
                        )
                        Text(
                            text = "Students can listen to native pronunciation and get scored word-by-word.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = clue,
                    onValueChange = { clue = it },
                    label = { Text("Clue / Hint (Optional)") },
                    placeholder = { Text("e.g. Feeling pleased, cheerful, and full of joy.") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adventure_mission_clue_input")
                )

                validationError?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isBlank()) {
                        validationError = "Please enter a mission title."
                        return@Button
                    }

                    when (activeEngine) {
                        AdventureMissionType.QUIZ -> {
                            val rawNonBlank = optionFields.map { AdventureMissionHelper.stripLeadingOptionPrefix(it).trim() }
                            val chosenRaw = rawNonBlank.getOrNull(correctOptionIndex).orEmpty()
                            val cleanOpts = AdventureMissionHelper.sanitizeOptions(rawNonBlank.filter { it.isNotBlank() })
                            if (cleanOpts.size < 2) {
                                validationError = "Please enter at least 2 distinct answer options."
                                return@Button
                            }
                            if (chosenRaw.isBlank()) {
                                validationError = "Please tap the circle next to a filled option to mark the correct answer."
                                return@Button
                            }
                            val resolvedCorrect = AdventureMissionHelper.resolveCorrectAnswer(chosenRaw, cleanOpts)
                            onSave(
                                AdventureMissionFormSubmission(
                                    title = cleanTitle,
                                    description = description.trim().ifBlank { cleanTitle },
                                    baseType = activeEngine,
                                    targetSentence = targetSentence.trim(),
                                    options = cleanOpts,
                                    correctAnswer = resolvedCorrect,
                                    clue = clue.trim(),
                                    missionTypeId = selectedTypeConfig.id,
                                    customTypeName = selectedTypeConfig.displayName,
                                    customTypeEmoji = selectedTypeConfig.emoji
                                )
                            )
                        }

                        AdventureMissionType.LISTENING_CHALLENGE -> {
                            val cleanAudio = targetSentence.trim()
                            if (cleanAudio.isBlank()) {
                                validationError = "Please enter the audio text that students will listen to."
                                return@Button
                            }
                            val rawNonBlank = optionFields.map { AdventureMissionHelper.stripLeadingOptionPrefix(it).trim() }
                            val chosenRaw = rawNonBlank.getOrNull(correctOptionIndex).orEmpty()
                            val cleanOpts = AdventureMissionHelper.sanitizeOptions(rawNonBlank.filter { it.isNotBlank() })
                            if (cleanOpts.size < 2) {
                                validationError = "Please enter at least 2 answer options for this listening question."
                                return@Button
                            }
                            if (chosenRaw.isBlank()) {
                                validationError = "Please mark a filled option as the correct answer."
                                return@Button
                            }
                            val resolvedCorrect = AdventureMissionHelper.resolveCorrectAnswer(chosenRaw, cleanOpts)
                            onSave(
                                AdventureMissionFormSubmission(
                                    title = cleanTitle,
                                    description = description.trim().ifBlank { "Listen carefully and choose the right answer." },
                                    baseType = activeEngine,
                                    targetSentence = cleanAudio,
                                    options = cleanOpts,
                                    correctAnswer = resolvedCorrect,
                                    clue = clue.trim(),
                                    missionTypeId = selectedTypeConfig.id,
                                    customTypeName = selectedTypeConfig.displayName,
                                    customTypeEmoji = selectedTypeConfig.emoji
                                )
                            )
                        }

                        AdventureMissionType.WORD_PUZZLE -> {
                            val cleanWord = targetWord.trim()
                            if (cleanWord.filter { !it.isWhitespace() }.length < 2) {
                                validationError = "Please enter a target word with at least 2 letters."
                                return@Button
                            }
                            onSave(
                                AdventureMissionFormSubmission(
                                    title = cleanTitle,
                                    description = description.trim().ifBlank { "Unscramble the letters to build the correct word." },
                                    baseType = activeEngine,
                                    targetSentence = cleanWord,
                                    options = emptyList(),
                                    correctAnswer = cleanWord,
                                    clue = clue.trim(),
                                    missionTypeId = selectedTypeConfig.id,
                                    customTypeName = selectedTypeConfig.displayName,
                                    customTypeEmoji = selectedTypeConfig.emoji
                                )
                            )
                        }

                        AdventureMissionType.SENTENCE_BUILDER -> {
                            val cleanSentence = targetSentence.trim()
                            val words = cleanSentence.split(Regex("\\s+")).filter { it.isNotBlank() }
                            if (words.size < 2) {
                                validationError = "Please enter a sentence with at least 2 words."
                                return@Button
                            }
                            onSave(
                                AdventureMissionFormSubmission(
                                    title = cleanTitle,
                                    description = description.trim().ifBlank { "Tap the word pieces in order to build the sentence." },
                                    baseType = activeEngine,
                                    targetSentence = cleanSentence,
                                    options = emptyList(),
                                    correctAnswer = cleanSentence,
                                    clue = clue.trim(),
                                    missionTypeId = selectedTypeConfig.id,
                                    customTypeName = selectedTypeConfig.displayName,
                                    customTypeEmoji = selectedTypeConfig.emoji
                                )
                            )
                        }

                        AdventureMissionType.SPEAKING_CHALLENGE -> {
                            val cleanSpeak = targetSentence.trim()
                            if (cleanSpeak.isBlank()) {
                                validationError = "Please enter the sentence for students to speak."
                                return@Button
                            }
                            onSave(
                                AdventureMissionFormSubmission(
                                    title = cleanTitle,
                                    description = description.trim().ifBlank { "Speak this sentence loud and clear." },
                                    baseType = activeEngine,
                                    targetSentence = cleanSpeak,
                                    options = emptyList(),
                                    correctAnswer = cleanSpeak,
                                    clue = clue.trim(),
                                    missionTypeId = selectedTypeConfig.id,
                                    customTypeName = selectedTypeConfig.displayName,
                                    customTypeEmoji = selectedTypeConfig.emoji
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag(if (isEdit) "adventure_confirm_edit_mission_btn" else "adventure_confirm_add_mission_btn")
            ) {
                Text(if (isEdit) "Save Mission" else "Add Mission", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AdventureMissionTypeSelectorSection(
    missionTypes: List<AdventureMissionTypeConfig>,
    selectedType: AdventureMissionTypeConfig,
    onSelectType: (AdventureMissionTypeConfig) -> Unit,
    onAddType: () -> Unit,
    onEditSelectedType: (AdventureMissionTypeConfig) -> Unit,
    onDeleteSelectedType: (AdventureMissionTypeConfig) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Select Mission Type:",
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp
            )
            FilledTonalButton(
                onClick = onAddType,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .testTag("adventure_add_mission_type_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Type", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            missionTypes.forEach { typeConfig ->
                val isSelected = selectedType.id == typeConfig.id
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectType(typeConfig) },
                    label = {
                        Text(
                            text = "${typeConfig.emoji} ${typeConfig.displayName}",
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("adventure_mission_type_chip_${typeConfig.id}")
                )
            }
        }

        // Edit & Delete bar for currently selected Mission Type
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                    Text(
                        text = "${selectedType.emoji} ${selectedType.displayName}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Gameplay: ${selectedType.baseType.displayName}",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onEditSelectedType(selectedType) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("adventure_edit_mission_type_btn")
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Edit Mission Type",
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { onDeleteSelectedType(selectedType) },
                        enabled = missionTypes.size > 1,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("adventure_delete_mission_type_btn")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Delete Mission Type",
                            tint = if (missionTypes.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdventureMissionTypeEditorDialog(
    initial: AdventureMissionTypeConfig?,
    onDismiss: () -> Unit,
    onSave: (displayName: String, emoji: String, baseType: AdventureMissionType) -> Unit
) {
    var displayName by remember(initial) { mutableStateOf(initial?.displayName ?: "") }
    var emoji by remember(initial) { mutableStateOf(initial?.emoji ?: "🎯") }
    var baseType by remember(initial) { mutableStateOf(initial?.baseType ?: AdventureMissionType.QUIZ) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val quickEmojis = listOf("❓", "🧩", "🏗️", "🎧", "🗣️", "🆚", "📖", "✍️", "🎯", "🧠", "⚡", "🌟")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Add Mission Type" else "Edit Mission Type",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        errorMsg = null
                    },
                    label = { Text("Mission Type Name *") },
                    placeholder = { Text("e.g. Antonyms Quiz, Grammar Trial") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adventure_mission_type_name_input")
                )

                OutlinedTextField(
                    value = emoji,
                    onValueChange = { emoji = it },
                    label = { Text("Icon Emoji") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adventure_mission_type_emoji_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickEmojis) { em ->
                        Surface(
                            shape = CircleShape,
                            color = if (emoji == em) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (emoji == em) MaterialTheme.colorScheme.primary else Color.Transparent
                            ),
                            modifier = Modifier
                                .size(40.dp)
                                .clickable { emoji = em }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(em, fontSize = 18.sp)
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Gameplay Format",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Choose how students play missions of this type:",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AdventureMissionType.values().forEach { engine ->
                            FilterChip(
                                selected = baseType == engine,
                                onClick = { baseType = engine },
                                label = {
                                    Text(
                                        text = "${engine.emoji} ${engine.displayName}",
                                        fontSize = 11.sp
                                    )
                                },
                                modifier = Modifier.testTag("adventure_mission_base_type_${engine.name.lowercase()}")
                            )
                        }
                    }
                }

                errorMsg?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = displayName.trim()
                    if (clean.isBlank()) {
                        errorMsg = "Please enter a mission type name."
                    } else {
                        onSave(clean, emoji.trim().ifBlank { baseType.emoji }, baseType)
                    }
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("adventure_mission_type_save_btn")
            ) {
                Text(if (initial == null) "Add Type" else "Save Type", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

// -------------------------------------------------------------
// TEACHER PROGRESS MONITORING TRACKER
// -------------------------------------------------------------
@Composable
fun TeacherAdventureProgressTracker(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    var trackerTab by remember { mutableStateOf("PROGRESS") } // "PROGRESS" or "MANAGE"
    val reports = remember { viewModel.getTeacherAdventureReports() }
    val worlds by viewModel.adventureWorlds.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilterClass by remember { mutableStateOf("All") }

    val filtered = reports.filter { report ->
        (selectedFilterClass == "All" || report.className.equals(selectedFilterClass, ignoreCase = true)) &&
                (searchQuery.isBlank() || report.studentName.contains(searchQuery, ignoreCase = true))
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Mode Selector: Student Progress vs Manage Worlds & Games
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0F1538),
            border = BorderStroke(1.dp, Color(0xFF2B3466)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (trackerTab == "PROGRESS") Color(0xFF7C3AED) else Color.Transparent,
                    modifier = Modifier.weight(1f).clickable { trackerTab = "PROGRESS" }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📊", fontSize = 14.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Student Progress",
                            fontWeight = if (trackerTab == "PROGRESS") FontWeight.Bold else FontWeight.Medium,
                            color = if (trackerTab == "PROGRESS") Color.White else Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (trackerTab == "MANAGE") Color(0xFF7C3AED) else Color.Transparent,
                    modifier = Modifier.weight(1f).clickable { trackerTab = "MANAGE" }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🗺️", fontSize = 14.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Manage Games & Worlds",
                            fontWeight = if (trackerTab == "MANAGE") FontWeight.Bold else FontWeight.Medium,
                            color = if (trackerTab == "MANAGE") Color.White else Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        if (trackerTab == "MANAGE") {
            AdventureWorldsManagementList(
                viewModel = viewModel,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
        item {
            // Summary Hero Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF131A44),
                border = BorderStroke(1.dp, Color(0xFF38437D)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("🗺️", fontSize = 24.sp)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "English Adventure Student Tracker",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Live Supabase sync across 5 Adventure Worlds",
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF166534),
                            border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "SUPABASE SYNCED",
                                color = Color(0xFF4ADE80),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Stat summary pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1B2252),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Total Students", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                Text("${reports.size}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color.White)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1B2252),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Worlds Active", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                Text("${worlds.size} Worlds", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color(0xFF38BDF8))
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1B2252),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Top World", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                Text("Castle", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color(0xFFFACC15))
                            }
                        }
                    }
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search student name...", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Student Progress Cards
        items(filtered) { report ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF101538),
                border = BorderStroke(1.dp, Color(0xFF283262)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF1E2652),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(report.avatar, fontSize = 20.sp)
                                }
                            }

                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = report.studentName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${report.className} • Current: ${report.currentWorld}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF38BDF8),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1E2652),
                            border = BorderStroke(1.dp, Color(0xFFFACC15).copy(alpha = 0.5f))
                        ) {
                            Text(
                                "⭐ ${report.totalStars} Stars",
                                color = Color(0xFFFACC15),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                maxLines = 1
                            )
                        }
                    }

                    // Progress bar
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Levels Cleared: ${report.completedLevelsCount} / ${report.totalLevelsCount}",
                                fontSize = 11.sp,
                                color = Color(0xFFCBD5E1)
                            )
                            Text(
                                "${(report.completionPercent * 100).toInt()}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4ADE80)
                            )
                        }

                        LinearProgressIndicator(
                            progress = { report.completionPercent },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = Color(0xFF7C3AED),
                            trackColor = Color(0xFF1E293B)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "XP: ${report.xpEarned} • Coins: ${report.coinsEarned}",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                        Text(
                            report.lastActiveMission,
                            fontSize = 11.sp,
                            color = Color(0xFF4ADE80),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
}
}



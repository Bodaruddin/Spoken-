package com.example.ui.screens.student

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R

data class StudentAvatarOption(
    val id: String,
    @DrawableRes val drawableRes: Int,
    val label: String,
    val isGirl: Boolean
)

val StudentAvatarCatalog: List<StudentAvatarOption> = listOf(
    StudentAvatarOption("avatar_01", R.drawable.avatar_student_01, "Girl avatar with pink bow", true),
    StudentAvatarOption("avatar_02", R.drawable.avatar_student_02, "Girl avatar in black hijab", true),
    StudentAvatarOption("avatar_03", R.drawable.avatar_student_03, "Girl avatar with headphones", true),
    StudentAvatarOption("avatar_04", R.drawable.avatar_student_04, "Girl avatar in pink hijab", true),
    StudentAvatarOption("avatar_05", R.drawable.avatar_student_05, "Girl avatar with glasses and bun", true),
    StudentAvatarOption("avatar_06", R.drawable.avatar_student_06, "Girl avatar in lavender hijab", true),
    StudentAvatarOption("avatar_07", R.drawable.avatar_student_07, "Girl avatar with butterfly clip", true),
    StudentAvatarOption("avatar_08", R.drawable.avatar_student_08, "Girl avatar in black niqab", true),
    StudentAvatarOption("avatar_09", R.drawable.avatar_student_09, "Girl avatar in navy hijab", true),
    StudentAvatarOption("avatar_10", R.drawable.avatar_student_10, "Girl avatar with sunglasses", true),
    StudentAvatarOption("avatar_11", R.drawable.avatar_student_11, "Boy avatar in white hoodie", false),
    StudentAvatarOption("avatar_12", R.drawable.avatar_student_12, "Boy avatar with glasses", false),
    StudentAvatarOption("avatar_13", R.drawable.avatar_student_13, "Boy avatar with headphones", false),
    StudentAvatarOption("avatar_14", R.drawable.avatar_student_14, "Boy avatar in green hoodie", false),
    StudentAvatarOption("avatar_15", R.drawable.avatar_student_15, "Boy avatar with sunglasses", false),
    StudentAvatarOption("avatar_16", R.drawable.avatar_student_16, "Boy avatar in school uniform", false),
    StudentAvatarOption("avatar_17", R.drawable.avatar_student_17, "Boy avatar in black hoodie", false),
    StudentAvatarOption("avatar_18", R.drawable.avatar_student_18, "Boy avatar in denim jacket", false),
    StudentAvatarOption("avatar_19", R.drawable.avatar_student_19, "Boy avatar with glasses waving", false),
    StudentAvatarOption("avatar_20", R.drawable.avatar_student_20, "Boy avatar looking up", false)
)

@DrawableRes
fun resolveStudentAvatarDrawable(avatarId: String?): Int {
    if (avatarId.isNullOrBlank()) return R.drawable.img_profile_student_avatar_1797657722148
    return StudentAvatarCatalog.firstOrNull { it.id == avatarId }?.drawableRes
        ?: R.drawable.img_profile_student_avatar_1797657722148
}

@DrawableRes
fun findStudentAvatarDrawable(avatarId: String?): Int? {
    val cleanId = avatarId?.trim()
    if (cleanId.isNullOrEmpty()) return null
    return StudentAvatarCatalog.firstOrNull { it.id == cleanId }?.drawableRes
}

private enum class AvatarFilter(val label: String) {
    ALL("All"),
    GIRLS("Girls"),
    BOYS("Boys")
}

@Composable
fun StudentAvatarPickerDialog(
    currentAvatarId: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var selectedId by remember(currentAvatarId) {
        mutableStateOf(currentAvatarId?.takeIf { id -> StudentAvatarCatalog.any { it.id == id } } ?: "avatar_01")
    }
    var filter by remember { mutableStateOf(AvatarFilter.ALL) }

    val filteredAvatars = remember(filter) {
        when (filter) {
            AvatarFilter.ALL -> StudentAvatarCatalog
            AvatarFilter.GIRLS -> StudentAvatarCatalog.filter { it.isGirl }
            AvatarFilter.BOYS -> StudentAvatarCatalog.filter { !it.isGirl }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(
                1.4.dp,
                Brush.linearGradient(
                    listOf(
                        Color(0xFFC084FC).copy(alpha = 0.75f),
                        Color(0xFF60A5FA).copy(alpha = 0.55f),
                        Color(0xFFF472B6).copy(alpha = 0.65f)
                    )
                )
            ),
            tonalElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 480.dp)
                .testTag("student_avatar_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF2E1065).copy(alpha = 0.92f),
                                Color(0xFF1E1B4B).copy(alpha = 0.96f),
                                Color(0xFF0F172A)
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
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
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.sweepGradient(
                                        listOf(
                                            Color(0xFFF472B6),
                                            Color(0xFF60A5FA),
                                            Color(0xFFA78BFA),
                                            Color(0xFFF472B6)
                                        )
                                    )
                                )
                                .padding(2.dp)
                        ) {
                            Image(
                                painter = painterResource(id = resolveStudentAvatarDrawable(selectedId)),
                                contentDescription = "Selected avatar preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Choose Avatar",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Tap a portrait for your profile",
                                fontSize = 12.sp,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("student_avatar_picker_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close avatar picker",
                            tint = Color(0xFFE2E8F0)
                        )
                    }
                }

                // Category filter row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvatarFilter.entries.forEach { option ->
                        val active = filter == option
                        val count = when (option) {
                            AvatarFilter.ALL -> StudentAvatarCatalog.size
                            AvatarFilter.GIRLS -> StudentAvatarCatalog.count { it.isGirl }
                            AvatarFilter.BOYS -> StudentAvatarCatalog.count { !it.isGirl }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (active) Color(0xFF7C3AED) else Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(
                                1.dp,
                                if (active) Color(0xFFE9D5FF) else Color.White.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable { filter = option }
                                .testTag("student_avatar_filter_${option.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                            ) {
                                Text(
                                    text = "${option.label} ($count)",
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Scrollable avatar grid (4 columns for generous circular sizing)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 380.dp)
                        .testTag("student_avatar_grid")
                ) {
                    items(filteredAvatars, key = { it.id }) { item ->
                        val isSelected = item.id == selectedId
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { selectedId = item.id }
                                .testTag("student_avatar_option_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) {
                                            Brush.sweepGradient(
                                                listOf(
                                                    Color(0xFF38BDF8),
                                                    Color(0xFFF472B6),
                                                    Color(0xFFFDE047),
                                                    Color(0xFF38BDF8)
                                                )
                                            )
                                        } else {
                                            Brush.linearGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.25f),
                                                    Color.White.copy(alpha = 0.10f)
                                                )
                                            )
                                        }
                                    )
                                    .padding(if (isSelected) 3.dp else 1.5.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = item.drawableRes),
                                    contentDescription = item.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            }

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E))
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Cancel",
                            color = Color(0xFFE2E8F0),
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = { onConfirm(selectedId) },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("student_avatar_save_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF8B5CF6), Color(0xFFEC4899))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Save Avatar",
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

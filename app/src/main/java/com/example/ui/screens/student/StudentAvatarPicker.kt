package com.example.ui.screens.student

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.MainViewModel
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class AvatarTier(val label: String, val accent: Color, val badgeBg: Color) {
    FREE("FREE", Color(0xFF10B981), Color(0xFF065F46)),
    CLASSIC("CLASSIC", Color(0xFF38BDF8), Color(0xFF0C4A6E)),
    RARE("RARE", Color(0xFFA78BFA), Color(0xFF4C1D95)),
    EPIC("EPIC", Color(0xFFF472B6), Color(0xFF831843)),
    LEGENDARY("LEGENDARY", Color(0xFFFBBF24), Color(0xFF78350F)),
    ROYAL("ROYAL", Color(0xFFFDE047), Color(0xFF713F12))
}

data class StudentAvatarOption(
    val id: String,
    @DrawableRes val drawableRes: Int,
    val label: String,
    val isGirl: Boolean,
    val pricePoints: Int = 0
) {
    val isFree: Boolean get() = pricePoints <= 0
    val tier: AvatarTier
        get() = when {
            pricePoints <= 0 -> AvatarTier.FREE
            pricePoints < 50_000 -> AvatarTier.CLASSIC
            pricePoints < 130_000 -> AvatarTier.RARE
            pricePoints < 250_000 -> AvatarTier.EPIC
            pricePoints < 410_000 -> AvatarTier.LEGENDARY
            else -> AvatarTier.ROYAL
        }
}

// 33 smooth price steps from 10,000 points up to 500,000 points (applied identically to girls & boys)
private val PaidAvatarPriceTiers: List<Int> = listOf(
    10_000, 12_000, 15_000, 18_000, 20_000, 25_000, 30_000, 35_000,
    40_000, 45_000, 50_000, 60_000, 70_000, 80_000, 90_000, 100_000,
    115_000, 130_000, 145_000, 160_000, 180_000, 200_000, 225_000, 250_000,
    275_000, 300_000, 325_000, 350_000, 380_000, 410_000, 440_000, 470_000,
    500_000
)

fun formatAvatarPointsFull(points: Int): String =
    NumberFormat.getNumberInstance(Locale.US).format(points.coerceAtLeast(0))

fun formatAvatarPointsShort(points: Int): String {
    val safe = points.coerceAtLeast(0)
    return if (safe >= 1000 && safe % 1000 == 0) {
        "${safe / 1000}K"
    } else if (safe >= 1000) {
        String.format(Locale.US, "%.1fK", safe / 1000f)
    } else {
        "$safe"
    }
}

// Preserve all 20 existing avatars + add all 50 new portraits (25 girls + 25 boys = 70 total).
// Only 2 girls (avatar_01, avatar_02) and 2 boys (avatar_11, avatar_12) are Free Claim (0 pts).
val StudentAvatarCatalog: List<StudentAvatarOption> = listOf(
    // === GIRLS (35 total: 2 Free + 33 Priced 10,000 → 500,000 pts) ===
    StudentAvatarOption("avatar_01", R.drawable.avatar_student_01, "Girl avatar with pink bow", true, 0),
    StudentAvatarOption("avatar_02", R.drawable.avatar_student_02, "Girl avatar in black hijab", true, 0),
    StudentAvatarOption("avatar_03", R.drawable.avatar_student_03, "Girl avatar with headphones", true, PaidAvatarPriceTiers[0]),
    StudentAvatarOption("avatar_04", R.drawable.avatar_student_04, "Girl avatar in pink hijab", true, PaidAvatarPriceTiers[1]),
    StudentAvatarOption("avatar_05", R.drawable.avatar_student_05, "Girl avatar with glasses and bun", true, PaidAvatarPriceTiers[2]),
    StudentAvatarOption("avatar_06", R.drawable.avatar_student_06, "Girl avatar in lavender hijab", true, PaidAvatarPriceTiers[3]),
    StudentAvatarOption("avatar_07", R.drawable.avatar_student_07, "Girl avatar with butterfly clip", true, PaidAvatarPriceTiers[4]),
    StudentAvatarOption("avatar_08", R.drawable.avatar_student_08, "Girl avatar in black niqab", true, PaidAvatarPriceTiers[5]),
    StudentAvatarOption("avatar_09", R.drawable.avatar_student_09, "Girl avatar in navy hijab", true, PaidAvatarPriceTiers[6]),
    StudentAvatarOption("avatar_10", R.drawable.avatar_student_10, "Girl avatar with sunglasses", true, PaidAvatarPriceTiers[7]),
    StudentAvatarOption("avatar_21", R.drawable.avatar_student_21, "Uniform girl smiling pink", true, PaidAvatarPriceTiers[8]),
    StudentAvatarOption("avatar_22", R.drawable.avatar_student_22, "Uniform girl white hijab blue", true, PaidAvatarPriceTiers[9]),
    StudentAvatarOption("avatar_23", R.drawable.avatar_student_23, "Uniform girl thoughtful violet", true, PaidAvatarPriceTiers[10]),
    StudentAvatarOption("avatar_24", R.drawable.avatar_student_24, "Uniform girl long hair green", true, PaidAvatarPriceTiers[11]),
    StudentAvatarOption("avatar_25", R.drawable.avatar_student_25, "Uniform girl braids gold", true, PaidAvatarPriceTiers[12]),
    StudentAvatarOption("avatar_26", R.drawable.avatar_student_26, "Uniform girl white hijab sky", true, PaidAvatarPriceTiers[13]),
    StudentAvatarOption("avatar_27", R.drawable.avatar_student_27, "Uniform girl top bun pink", true, PaidAvatarPriceTiers[14]),
    StudentAvatarOption("avatar_28", R.drawable.avatar_student_28, "Uniform girl headband green", true, PaidAvatarPriceTiers[15]),
    StudentAvatarOption("avatar_29", R.drawable.avatar_student_29, "Uniform girl glasses violet", true, PaidAvatarPriceTiers[16]),
    StudentAvatarOption("avatar_30", R.drawable.avatar_student_30, "Uniform girl flower clip blue", true, PaidAvatarPriceTiers[17]),
    StudentAvatarOption("avatar_31", R.drawable.avatar_student_31, "Uniform girl peace sign green", true, PaidAvatarPriceTiers[18]),
    StudentAvatarOption("avatar_32", R.drawable.avatar_student_32, "Uniform girl white hijab violet", true, PaidAvatarPriceTiers[19]),
    StudentAvatarOption("avatar_33", R.drawable.avatar_student_33, "Uniform girl bright smile blue", true, PaidAvatarPriceTiers[20]),
    StudentAvatarOption("avatar_34", R.drawable.avatar_student_34, "Uniform girl twin tails gold", true, PaidAvatarPriceTiers[21]),
    StudentAvatarOption("avatar_35", R.drawable.avatar_student_35, "Uniform girl glasses pink", true, PaidAvatarPriceTiers[22]),
    StudentAvatarOption("avatar_36", R.drawable.avatar_student_36, "Uniform girl white hijab green", true, PaidAvatarPriceTiers[23]),
    StudentAvatarOption("avatar_37", R.drawable.avatar_student_37, "Uniform girl classic blue", true, PaidAvatarPriceTiers[24]),
    StudentAvatarOption("avatar_38", R.drawable.avatar_student_38, "Uniform girl hair clip violet", true, PaidAvatarPriceTiers[25]),
    StudentAvatarOption("avatar_39", R.drawable.avatar_student_39, "Uniform girl white hijab azure", true, PaidAvatarPriceTiers[26]),
    StudentAvatarOption("avatar_40", R.drawable.avatar_student_40, "Uniform girl side braid green", true, PaidAvatarPriceTiers[27]),
    StudentAvatarOption("avatar_41", R.drawable.avatar_student_41, "Uniform girl round glasses blue", true, PaidAvatarPriceTiers[28]),
    StudentAvatarOption("avatar_42", R.drawable.avatar_student_42, "Uniform girl flower hair green", true, PaidAvatarPriceTiers[29]),
    StudentAvatarOption("avatar_43", R.drawable.avatar_student_43, "Uniform girl white hijab royal", true, PaidAvatarPriceTiers[30]),
    StudentAvatarOption("avatar_44", R.drawable.avatar_student_44, "Uniform girl ponytail gold", true, PaidAvatarPriceTiers[31]),
    StudentAvatarOption("avatar_45", R.drawable.avatar_student_45, "Royal scholar girl with books", true, PaidAvatarPriceTiers[32]),

    // === BOYS (35 total: 2 Free + 33 Priced 10,000 → 500,000 pts) ===
    StudentAvatarOption("avatar_11", R.drawable.avatar_student_11, "Boy avatar in white hoodie", false, 0),
    StudentAvatarOption("avatar_12", R.drawable.avatar_student_12, "Boy avatar with glasses", false, 0),
    StudentAvatarOption("avatar_13", R.drawable.avatar_student_13, "Boy avatar with headphones", false, PaidAvatarPriceTiers[0]),
    StudentAvatarOption("avatar_14", R.drawable.avatar_student_14, "Boy avatar in green hoodie", false, PaidAvatarPriceTiers[1]),
    StudentAvatarOption("avatar_15", R.drawable.avatar_student_15, "Boy avatar with sunglasses", false, PaidAvatarPriceTiers[2]),
    StudentAvatarOption("avatar_16", R.drawable.avatar_student_16, "Boy avatar in school uniform", false, PaidAvatarPriceTiers[3]),
    StudentAvatarOption("avatar_17", R.drawable.avatar_student_17, "Boy avatar in black hoodie", false, PaidAvatarPriceTiers[4]),
    StudentAvatarOption("avatar_18", R.drawable.avatar_student_18, "Boy avatar in denim jacket", false, PaidAvatarPriceTiers[5]),
    StudentAvatarOption("avatar_19", R.drawable.avatar_student_19, "Boy avatar with glasses waving", false, PaidAvatarPriceTiers[6]),
    StudentAvatarOption("avatar_20", R.drawable.avatar_student_20, "Boy avatar looking up", false, PaidAvatarPriceTiers[7]),
    StudentAvatarOption("avatar_46", R.drawable.avatar_student_46, "Uniform boy sky blue", false, PaidAvatarPriceTiers[8]),
    StudentAvatarOption("avatar_47", R.drawable.avatar_student_47, "Uniform boy glasses green", false, PaidAvatarPriceTiers[9]),
    StudentAvatarOption("avatar_48", R.drawable.avatar_student_48, "Uniform boy confident violet", false, PaidAvatarPriceTiers[10]),
    StudentAvatarOption("avatar_49", R.drawable.avatar_student_49, "Uniform boy sunny smile gold", false, PaidAvatarPriceTiers[11]),
    StudentAvatarOption("avatar_50", R.drawable.avatar_student_50, "Uniform boy calm blue", false, PaidAvatarPriceTiers[12]),
    StudentAvatarOption("avatar_51", R.drawable.avatar_student_51, "Uniform boy thumbs up green", false, PaidAvatarPriceTiers[13]),
    StudentAvatarOption("avatar_52", R.drawable.avatar_student_52, "Uniform boy bright violet", false, PaidAvatarPriceTiers[14]),
    StudentAvatarOption("avatar_53", R.drawable.avatar_student_53, "Uniform boy gentle smile pink", false, PaidAvatarPriceTiers[15]),
    StudentAvatarOption("avatar_54", R.drawable.avatar_student_54, "Uniform boy cheerful green", false, PaidAvatarPriceTiers[16]),
    StudentAvatarOption("avatar_55", R.drawable.avatar_student_55, "Uniform boy peace sign gold", false, PaidAvatarPriceTiers[17]),
    StudentAvatarOption("avatar_56", R.drawable.avatar_student_56, "Uniform boy cool pose violet", false, PaidAvatarPriceTiers[18]),
    StudentAvatarOption("avatar_57", R.drawable.avatar_student_57, "Uniform boy thinking glasses green", false, PaidAvatarPriceTiers[19]),
    StudentAvatarOption("avatar_58", R.drawable.avatar_student_58, "Uniform boy smiling sky", false, PaidAvatarPriceTiers[20]),
    StudentAvatarOption("avatar_59", R.drawable.avatar_student_59, "Uniform boy laughing gold", false, PaidAvatarPriceTiers[21]),
    StudentAvatarOption("avatar_60", R.drawable.avatar_student_60, "Uniform boy portrait pink", false, PaidAvatarPriceTiers[22]),
    StudentAvatarOption("avatar_61", R.drawable.avatar_student_61, "Uniform boy friendly green", false, PaidAvatarPriceTiers[23]),
    StudentAvatarOption("avatar_62", R.drawable.avatar_student_62, "Uniform boy adjusting glasses blue", false, PaidAvatarPriceTiers[24]),
    StudentAvatarOption("avatar_63", R.drawable.avatar_student_63, "Uniform boy joyful violet", false, PaidAvatarPriceTiers[25]),
    StudentAvatarOption("avatar_64", R.drawable.avatar_student_64, "Uniform boy peace pose green", false, PaidAvatarPriceTiers[26]),
    StudentAvatarOption("avatar_65", R.drawable.avatar_student_65, "Uniform boy thumbs up azure", false, PaidAvatarPriceTiers[27]),
    StudentAvatarOption("avatar_66", R.drawable.avatar_student_66, "Uniform boy glasses emerald", false, PaidAvatarPriceTiers[28]),
    StudentAvatarOption("avatar_67", R.drawable.avatar_student_67, "Uniform boy grinning gold", false, PaidAvatarPriceTiers[29]),
    StudentAvatarOption("avatar_68", R.drawable.avatar_student_68, "Uniform boy thoughtful purple", false, PaidAvatarPriceTiers[30]),
    StudentAvatarOption("avatar_69", R.drawable.avatar_student_69, "Uniform boy beaming blue", false, PaidAvatarPriceTiers[31]),
    StudentAvatarOption("avatar_70", R.drawable.avatar_student_70, "Royal scholar boy pink", false, PaidAvatarPriceTiers[32])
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

fun findStudentAvatarOption(avatarId: String?): StudentAvatarOption? {
    val cleanId = avatarId?.trim()
    if (cleanId.isNullOrEmpty()) return null
    return StudentAvatarCatalog.firstOrNull { it.id == cleanId }
}

private enum class AvatarFilter(val label: String) {
    ALL("All"),
    GIRLS("Girls"),
    BOYS("Boys"),
    FREE("Free")
}

@Composable
fun StudentAvatarPickerDialog(
    currentAvatarId: String?,
    unlockedAvatarIds: Set<String> = emptySet(),
    studentPoints: Int = 0,
    onDismiss: () -> Unit,
    onEquip: (String) -> Unit,
    onClaimFree: (String) -> Unit = onEquip,
    onBuy: (StudentAvatarOption) -> MainViewModel.AvatarBuyResult = {
        onEquip(it.id)
        MainViewModel.AvatarBuyResult.Success(studentPoints)
    }
) {
    val initialId = remember(currentAvatarId) {
        currentAvatarId?.takeIf { id -> StudentAvatarCatalog.any { it.id == id } } ?: "avatar_01"
    }
    var selectedId by remember(initialId) { mutableStateOf(initialId) }
    var filter by remember { mutableStateOf(AvatarFilter.ALL) }
    var inlineWarning by remember { mutableStateOf<String?>(null) }

    val selectedOption = remember(selectedId) {
        StudentAvatarCatalog.firstOrNull { it.id == selectedId } ?: StudentAvatarCatalog.first()
    }
    val effectiveUnlocked = remember(unlockedAvatarIds, currentAvatarId) {
        val copy = unlockedAvatarIds.toMutableSet()
        if (!currentAvatarId.isNullOrBlank()) copy.add(currentAvatarId.trim())
        copy
    }
    val isSelectedOwned = selectedOption.id in effectiveUnlocked
    val isSelectedEquipped = selectedOption.id == currentAvatarId
    val canAffordSelected = studentPoints >= selectedOption.pricePoints

    val filteredAvatars = remember(filter) {
        when (filter) {
            AvatarFilter.ALL -> StudentAvatarCatalog
            AvatarFilter.GIRLS -> StudentAvatarCatalog.filter { it.isGirl }
            AvatarFilter.BOYS -> StudentAvatarCatalog.filter { !it.isGirl }
            AvatarFilter.FREE -> StudentAvatarCatalog.filter { it.isFree }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(
                1.5.dp,
                Brush.linearGradient(
                    listOf(
                        Color(0xFFC084FC).copy(alpha = 0.85f),
                        Color(0xFF60A5FA).copy(alpha = 0.65f),
                        Color(0xFFFDE047).copy(alpha = 0.70f)
                    )
                )
            ),
            tonalElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 500.dp)
                .testTag("student_avatar_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF2E1065).copy(alpha = 0.96f),
                                Color(0xFF1E1B4B).copy(alpha = 0.98f),
                                Color(0xFF0F172A)
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                // Header: Selected avatar preview + title + close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.sweepGradient(
                                    listOf(
                                        selectedOption.tier.accent,
                                        Color(0xFFF472B6),
                                        Color(0xFF60A5FA),
                                        selectedOption.tier.accent
                                    )
                                )
                            )
                            .padding(2.5.dp)
                    ) {
                        Image(
                            painter = painterResource(id = selectedOption.drawableRes),
                            contentDescription = "Selected avatar preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Avatar Gallery",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = Color.White,
                                maxLines = 1
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = selectedOption.tier.badgeBg,
                                border = BorderStroke(1.dp, selectedOption.tier.accent.copy(alpha = 0.7f))
                            ) {
                                Text(
                                    text = selectedOption.tier.label,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = selectedOption.tier.accent,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // Live points balance pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFF59E0B).copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, Color(0xFFFDE047).copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE047),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "${formatAvatarPointsFull(studentPoints)} pts",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFEF08A)
                                    )
                                }
                            }
                            Text(
                                text = if (selectedOption.isFree) {
                                    "Free Claim"
                                } else if (isSelectedOwned) {
                                    "Owned"
                                } else {
                                    "${formatAvatarPointsFull(selectedOption.pricePoints)} pts"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("student_avatar_picker_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close avatar picker",
                            tint = Color(0xFFE2E8F0)
                        )
                    }
                }

                // Category filter row (All 70 | Girls 35 | Boys 35 | Free 4)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AvatarFilter.entries.forEach { option ->
                        val active = filter == option
                        val count = when (option) {
                            AvatarFilter.ALL -> StudentAvatarCatalog.size
                            AvatarFilter.GIRLS -> StudentAvatarCatalog.count { it.isGirl }
                            AvatarFilter.BOYS -> StudentAvatarCatalog.count { !it.isGirl }
                            AvatarFilter.FREE -> StudentAvatarCatalog.count { it.isFree }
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
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    filter = option
                                    inlineWarning = null
                                }
                                .testTag("student_avatar_filter_${option.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "${option.label} ($count)",
                                    fontSize = 10.5.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Scrollable 3-column avatar grid with price / free / owned badges
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 210.dp, max = 385.dp)
                        .testTag("student_avatar_grid")
                ) {
                    items(filteredAvatars, key = { it.id }) { item ->
                        val isSelected = item.id == selectedId
                        val isOwned = item.id in effectiveUnlocked
                        val isEquipped = item.id == currentAvatarId
                        val ringColors = when {
                            isSelected -> listOf(Color(0xFFFDE047), Color(0xFFF472B6), Color(0xFF38BDF8), Color(0xFFFDE047))
                            isEquipped -> listOf(Color(0xFF34D399), Color(0xFF10B981))
                            item.isFree -> listOf(Color(0xFF6EE7B7), Color(0xFF10B981))
                            else -> listOf(item.tier.accent.copy(alpha = 0.85f), item.tier.accent.copy(alpha = 0.30f))
                        }

                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isSelected) Color.White.copy(alpha = 0.14f)
                                    else Color.White.copy(alpha = 0.05f)
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) Color(0xFFFDE047) else Color.White.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    selectedId = item.id
                                    inlineWarning = null
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                                .testTag("student_avatar_option_${item.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(68.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(Brush.sweepGradient(ringColors))
                                        .padding(if (isSelected) 3.dp else 2.dp)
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

                                if (isEquipped) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .align(Alignment.BottomEnd)
                                            .clip(CircleShape)
                                            .background(Color(0xFF22C55E))
                                            .border(1.5.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Equipped",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                } else if (!isOwned && !item.isFree) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .align(Alignment.BottomEnd)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0F172A).copy(alpha = 0.90f))
                                            .border(1.2.dp, item.tier.accent, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (item.tier == AvatarTier.ROYAL || item.tier == AvatarTier.LEGENDARY) {
                                                Icons.Rounded.WorkspacePremium
                                            } else {
                                                Icons.Rounded.Lock
                                            },
                                            contentDescription = "Locked avatar",
                                            tint = item.tier.accent,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }

                            // Status / Price Pill
                            val pillBg: Color
                            val pillInk: Color
                            val pillText: String
                            when {
                                isEquipped -> {
                                    pillBg = Color(0xFF065F46)
                                    pillInk = Color(0xFF6EE7B7)
                                    pillText = "EQUIPPED"
                                }
                                isOwned -> {
                                    pillBg = Color(0xFF1E3A8A)
                                    pillInk = Color(0xFF93C5FD)
                                    pillText = "OWNED"
                                }
                                item.isFree -> {
                                    pillBg = Color(0xFF065F46)
                                    pillInk = Color(0xFF6EE7B7)
                                    pillText = "FREE"
                                }
                                else -> {
                                    pillBg = item.tier.badgeBg
                                    pillInk = item.tier.accent
                                    pillText = "${formatAvatarPointsShort(item.pricePoints)} pts"
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = pillBg,
                                border = BorderStroke(0.8.dp, pillInk.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = pillText,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = pillInk,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Inline insufficient points notice
                AnimatedVisibility(visible = inlineWarning != null) {
                    inlineWarning?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF78350F).copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                color = Color(0xFFFEF3C7),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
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
                            .weight(0.85f)
                            .heightIn(min = 50.dp)
                    ) {
                        Text(
                            text = "Cancel",
                            color = Color(0xFFE2E8F0),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    val ctaGradient = when {
                        isSelectedEquipped -> listOf(Color(0xFF475569), Color(0xFF334155))
                        isSelectedOwned -> listOf(Color(0xFF6366F1), Color(0xFF8B5CF6))
                        selectedOption.isFree -> listOf(Color(0xFF10B981), Color(0xFF059669))
                        canAffordSelected -> listOf(Color(0xFFF59E0B), Color(0xFFEC4899))
                        else -> listOf(Color(0xFF64748B), Color(0xFF475569))
                    }
                    val ctaLabel = when {
                        isSelectedEquipped -> "Equipped ✓"
                        isSelectedOwned -> "Equip Avatar"
                        selectedOption.isFree -> "Claim Free"
                        canAffordSelected -> "Buy • ${formatAvatarPointsFull(selectedOption.pricePoints)} pts"
                        else -> "Need ${formatAvatarPointsShort(selectedOption.pricePoints - studentPoints)} more pts"
                    }

                    Button(
                        onClick = {
                            when {
                                isSelectedEquipped -> onDismiss()
                                isSelectedOwned -> onEquip(selectedOption.id)
                                selectedOption.isFree -> onClaimFree(selectedOption.id)
                                else -> {
                                    when (val res = onBuy(selectedOption)) {
                                        is MainViewModel.AvatarBuyResult.Success -> {
                                            inlineWarning = null
                                        }
                                        is MainViewModel.AvatarBuyResult.AlreadyOwned -> {
                                            onEquip(selectedOption.id)
                                        }
                                        is MainViewModel.AvatarBuyResult.InsufficientPoints -> {
                                            inlineWarning = "Earn ${formatAvatarPointsFull(res.neededMore)} more XP points to unlock this avatar!"
                                        }
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .weight(1.55f)
                            .heightIn(min = 50.dp)
                            .testTag("student_avatar_save_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .background(Brush.horizontalGradient(ctaGradient)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ctaLabel,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class AvatarConfettiPiece(
    val angleRad: Float,
    val radiusStart: Float,
    val radiusSpan: Float,
    val sizeDp: Float,
    val color: Color,
    val isCircle: Boolean
)

@Composable
fun AvatarPurchaseSuccessDialog(
    event: MainViewModel.AvatarPurchaseEvent,
    onDismiss: () -> Unit
) {
    val option = remember(event.avatarId) {
        findStudentAvatarOption(event.avatarId) ?: StudentAvatarCatalog.first()
    }
    BackHandler(onBack = onDismiss)

    var visible by remember(event.timestampMillis) { mutableStateOf(false) }
    LaunchedEffect(event.timestampMillis) {
        visible = true
    }

    val infiniteTransition = rememberInfiniteTransition(label = "avatar_purchase_fx")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_spin"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )
    val burstPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confetti_burst"
    )

    val confetti = remember {
        val colors = listOf(
            Color(0xFFFDE047),
            Color(0xFFF472B6),
            Color(0xFF38BDF8),
            Color(0xFF86EFAC),
            Color(0xFFC4B5FD),
            Color.White
        )
        List(26) { i ->
            AvatarConfettiPiece(
                angleRad = (i * (2f * PI.toFloat() / 26f)),
                radiusStart = 55f + (i % 3) * 14f,
                radiusSpan = 65f + (i % 4) * 18f,
                sizeDp = 5f + (i % 3) * 2.5f,
                color = colors[i % colors.size],
                isCircle = i % 2 == 0
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCC0B0620))
                .clickable(enabled = false) {}
                .testTag("avatar_purchase_success_dialog"),
            contentAlignment = Alignment.Center
        ) {
            // Bursting confetti behind card
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.43f)
                confetti.forEachIndexed { idx, piece ->
                    val phase = (burstPhase + (idx % 5) * 0.14f) % 1f
                    val dist = (piece.radiusStart + phase * piece.radiusSpan).dp.toPx()
                    val x = center.x + cos(piece.angleRad.toDouble()).toFloat() * dist
                    val y = center.y + sin(piece.angleRad.toDouble()).toFloat() * dist
                    val alpha = (1f - phase).coerceIn(0f, 1f) * 0.85f
                    val s = piece.sizeDp.dp.toPx()
                    if (piece.isCircle) {
                        drawCircle(piece.color.copy(alpha = alpha), radius = s * 0.5f, center = Offset(x, y))
                    } else {
                        rotate(degrees = (spinAngle + idx * 17f) % 360f, pivot = Offset(x, y)) {
                            drawRoundRect(
                                color = piece.color.copy(alpha = alpha),
                                topLeft = Offset(x - s * 0.5f, y - s * 0.3f),
                                size = Size(s, s * 0.6f),
                                cornerRadius = CornerRadius(s * 0.2f, s * 0.2f)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(320)) + scaleIn(
                    initialScale = 0.65f,
                    animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow)
                ) + slideInVertically(initialOffsetY = { it / 4 })
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = Color.Transparent,
                    border = BorderStroke(
                        2.dp,
                        Brush.linearGradient(
                            listOf(Color(0xFFFDE047), Color(0xFFF472B6), Color(0xFF38BDF8), Color(0xFFFDE047))
                        )
                    ),
                    shadowElevation = 20.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 400.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF3B1578),
                                        Color(0xFF231157),
                                        Color(0xFF140B33)
                                    )
                                )
                            )
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(48.dp)
                                .testTag("avatar_purchase_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Tier Pill
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = option.tier.badgeBg,
                                border = BorderStroke(1.2.dp, option.tier.accent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = option.tier.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (event.isFreeClaim) "FREE CLAIM" else "${option.tier.label} AVATAR",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.9.sp,
                                        color = option.tier.accent
                                    )
                                }
                            }

                            // Glowing rotating halo + avatar portrait
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(150.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(144.dp)
                                        .scale(pulse)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                listOf(
                                                    option.tier.accent.copy(alpha = 0.48f),
                                                    Color(0xFFF472B6).copy(alpha = 0.16f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                                Canvas(modifier = Modifier.size(126.dp)) {
                                    rotate(spinAngle) {
                                        drawCircle(
                                            brush = Brush.sweepGradient(
                                                listOf(
                                                    Color(0xFFFDE047),
                                                    Color(0xFFF472B6),
                                                    Color(0xFF38BDF8),
                                                    Color(0xFF86EFAC),
                                                    Color(0xFFFDE047)
                                                )
                                            ),
                                            radius = size.minDimension / 2f
                                        )
                                    }
                                }
                                Image(
                                    painter = painterResource(id = option.drawableRes),
                                    contentDescription = option.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(114.dp)
                                        .clip(CircleShape)
                                        .border(3.dp, Color.White, CircleShape)
                                )
                            }

                            Text(
                                text = if (event.isFreeClaim) "Avatar Claimed!" else "Avatar Unlocked!",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "Congratulations! Your new avatar is now equipped on your profile and leaderboard.",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = Color.White.copy(alpha = 0.82f),
                                textAlign = TextAlign.Center
                            )

                            // Spent / Balance pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "COST",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White.copy(alpha = 0.7f)
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = if (event.isFreeClaim) "FREE" else "-${formatAvatarPointsFull(event.pricePaid)}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (event.isFreeClaim) Color(0xFF6EE7B7) else Color(0xFFFDE047),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "BALANCE",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White.copy(alpha = 0.7f)
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${formatAvatarPointsFull(event.remainingPoints)} pts",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF93C5FD),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(2.dp))

                            Button(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .shadow(
                                        elevation = 12.dp,
                                        shape = RoundedCornerShape(50),
                                        ambientColor = Color(0xFFFDE047).copy(alpha = 0.45f),
                                        spotColor = Color(0xFFF472B6).copy(alpha = 0.45f)
                                    )
                                    .testTag("avatar_purchase_awesome_btn")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFFFDE047), Color(0xFFF59E0B), Color(0xFFEC4899))
                                            )
                                        )
                                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(50)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Awesome! ✨",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF1E103D)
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

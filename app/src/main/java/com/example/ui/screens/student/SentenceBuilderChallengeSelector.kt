package com.example.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SentenceBuilderChallenge
import com.example.data.model.SentenceBuilderPack
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily

private data class SentenceTierVisualStyle(
    val accentPrimary: Color,
    val accentSecondary: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val tierLabel: String,
    val icon: ImageVector,
    val starCount: Int
)

private fun resolveSentenceTierVisualStyle(
    pack: SentenceBuilderPack,
    index: Int
): SentenceTierVisualStyle {
    return when (pack.difficulty.trim().lowercase()) {
        "easy" -> SentenceTierVisualStyle(
            accentPrimary = Color(0xFF10B981),
            accentSecondary = Color(0xFF047857),
            badgeBg = Color(0xFFD1FAE5),
            badgeText = Color(0xFF065F46),
            tierLabel = "EASY",
            icon = Icons.Rounded.AutoAwesome,
            starCount = 1
        )
        "medium" -> SentenceTierVisualStyle(
            accentPrimary = Color(0xFF3B82F6),
            accentSecondary = Color(0xFF1D4ED8),
            badgeBg = Color(0xFFDBEAFE),
            badgeText = Color(0xFF1E40AF),
            tierLabel = "MEDIUM",
            icon = Icons.Rounded.Bolt,
            starCount = 2
        )
        "hard" -> SentenceTierVisualStyle(
            accentPrimary = Color(0xFF9333EA),
            accentSecondary = Color(0xFF5B21B6),
            badgeBg = Color(0xFFF3E8FF),
            badgeText = Color(0xFF6B21A8),
            tierLabel = "HARD",
            icon = Icons.Rounded.WorkspacePremium,
            starCount = 3
        )
        else -> when (index % 3) {
            0 -> SentenceTierVisualStyle(
                accentPrimary = Color(0xFF14B8A6),
                accentSecondary = Color(0xFF0F766E),
                badgeBg = Color(0xFFCCFBF1),
                badgeText = Color(0xFF115E59),
                tierLabel = pack.difficulty.ifBlank { "CUSTOM" }.uppercase(),
                icon = Icons.Rounded.AutoAwesome,
                starCount = 1
            )
            1 -> SentenceTierVisualStyle(
                accentPrimary = Color(0xFFF59E0B),
                accentSecondary = Color(0xFFD97706),
                badgeBg = Color(0xFFFEF3C7),
                badgeText = Color(0xFF92400E),
                tierLabel = pack.difficulty.ifBlank { "SPECIAL" }.uppercase(),
                icon = Icons.Rounded.Bolt,
                starCount = 2
            )
            else -> SentenceTierVisualStyle(
                accentPrimary = Color(0xFFEC4899),
                accentSecondary = Color(0xFFBE185D),
                badgeBg = Color(0xFFFCE7F3),
                badgeText = Color(0xFF9D174D),
                tierLabel = pack.difficulty.ifBlank { "MASTER" }.uppercase(),
                icon = Icons.Rounded.WorkspacePremium,
                starCount = 3
            )
        }
    }
}

@Composable
fun SentenceBuilderChallengeSelector(
    packs: List<SentenceBuilderPack>,
    allChallenges: List<SentenceBuilderChallenge>,
    xpPoints: Int,
    onBack: () -> Unit,
    onSelectPack: (SentenceBuilderPack) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        GamePastelBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Glossy Pastel Top Header
                GamePastelHeader(
                    title = "Sentence Builder",
                    subtitle = "Grammar & Word Order",
                    onBack = onBack,
                    backTestTag = "sb_back_button",
                    trailing = {
                        GamePastelXpPill(xpText = "$xpPoints XP")
                    }
                )

                // 2. Frosted Pearl-White Hero Card
                GamePastelCard(
                    cornerRadius = 26.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .shadow(8.dp, RoundedCornerShape(18.dp), ambientColor = Color(0xFF6D28D9).copy(alpha = 0.35f))
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFFFF62D7), Color(0xFF8B4CF6), Color(0xFF4F46E5))
                                    )
                                )
                                .border(1.5.dp, Color.White, RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = "Sentence Builder Puzzle",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(54.dp)
                                .background(Color(0xFF9333EA).copy(alpha = 0.35f))
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GamePastelBadge(
                                    text = "Choose a Challenge",
                                    fontSize = 10.5.sp,
                                    modifier = Modifier.testTag("sb_choose_challenge_badge")
                                )
                                Text(
                                    text = "${packs.size} ${if (packs.size == 1) "Tier" else "Tiers"}",
                                    fontFamily = BodyFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = GamePastelColors.InkSoft,
                                    maxLines = 1
                                )
                            }

                            Text(
                                text = "Build Perfect Sentences",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                color = GamePastelColors.InkDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = "Arrange scrambled words into natural English to earn XP.",
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                color = GamePastelColors.InkMuted,
                                lineHeight = 16.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 3. Section Header
                if (packs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CHALLENGE TIERS",
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                        Text(
                            text = "${allChallenges.size} Sentences Available",
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GamePastelColors.HeaderSubtitle
                        )
                    }
                }

                // 4. Challenge Cards or Empty State
                if (packs.isEmpty()) {
                    GamePastelCard(
                        cornerRadius = 26.dp,
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(GamePastelColors.PillPurpleBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Extension,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = "No Sentence Challenges Created Yet",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = GamePastelColors.InkDark,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Teachers can add challenges and sentences from the Teacher Panel.",
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                color = GamePastelColors.InkMuted,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sb_challenge_packs_list")
                    ) {
                        packs.forEachIndexed { index, pack ->
                            val sentencesCount = allChallenges.count { it.packId == pack.id }
                            val style = resolveSentenceTierVisualStyle(pack, index)

                            SentenceChallengeTierCard(
                                pack = pack,
                                sentencesCount = sentencesCount,
                                style = style,
                                onClick = { onSelectPack(pack) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            VocabularyFooterAccent(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SentenceChallengeTierCard(
    pack: SentenceBuilderPack,
    sentencesCount: Int,
    style: SentenceTierVisualStyle,
    onClick: () -> Unit
) {
    GamePastelCard(
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 104.dp)
            .testTag("sb_pack_card_${pack.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Glossy 3D-style Tier Icon Pod
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(8.dp, RoundedCornerShape(18.dp), ambientColor = style.accentPrimary.copy(alpha = 0.4f))
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(style.accentPrimary, style.accentSecondary)
                        )
                    )
                    .border(1.5.dp, Color.White, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Center Details
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = style.badgeBg,
                        border = BorderStroke(0.9.dp, style.accentPrimary.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = style.tierLabel,
                            fontFamily = DisplayFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            color = style.badgeText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                        for (starIdx in 0 until 3) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (starIdx < style.starCount) {
                                    Color(0xFFF59E0B)
                                } else {
                                    Color(0xFF9333EA).copy(alpha = 0.2f)
                                },
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                Text(
                    text = pack.title,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = GamePastelColors.InkDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = pack.description,
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    color = GamePastelColors.InkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    GamePastelBadge(
                        text = if (sentencesCount > 10) "10 / Round" else "$sentencesCount ${if (sentencesCount == 1) "Sentence" else "Sentences"}",
                        fontSize = 10.5.sp,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.FormatListBulleted,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    )
                    GamePastelBadge(
                        text = "+${pack.xpReward} XP",
                        textColor = GamePastelColors.GoldXp,
                        fontSize = 10.5.sp,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = GamePastelColors.GoldStar,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    )
                }
            }

            // Right Radiant Play Pill
            GamePastelPrimaryButton(
                onClick = onClick,
                height = 44.dp,
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Start ${pack.title}",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "Play",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = Color.White
                )
            }
        }
    }
}

package com.example.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily

/**
 * Shared design tokens for the bright pastel purple-lavender frosted glass game theme.
 */
object GamePastelColors {
    val InkDark = Color(0xFF1F1147)
    val InkMuted = Color(0xFF3E2D73)
    val InkSoft = Color(0xFF5B4791)
    val HeaderSubtitle = Color(0xFFF3EBFF)

    val GoldStar = Color(0xFFFFD84D)
    val GoldXp = Color(0xFFFFE57F)

    val CardShadow = Color(0xFF4A18A8).copy(alpha = 0.24f)
    val CardBorder = Color.White
    val CardBgStops = listOf(Color(0xFFFFFFFF), Color(0xFFF6ECFF), Color(0xFFE9D3FF))
    val CardBgBrush: Brush
        get() = Brush.verticalGradient(CardBgStops)

    val PrimaryBtnColors = listOf(Color(0xFFFF62D7), Color(0xFFB337F2), Color(0xFF5B3AF5))
    val PrimaryBtnBrush: Brush
        get() = Brush.horizontalGradient(PrimaryBtnColors)

    val SecondaryBtnColors = listOf(Color(0xFF5D21B6), Color(0xFF311170))
    val SecondaryBtnBrush: Brush
        get() = Brush.verticalGradient(SecondaryBtnColors)

    val PillPurpleColors = listOf(Color(0xFF8B4CF6), Color(0xFF6328DB))
    val PillPurpleBrush: Brush
        get() = Brush.horizontalGradient(PillPurpleColors)

    val SuccessBg = Color(0xFFE6FBF2)
    val SuccessBorder = Color(0xFF10B981)
    val SuccessInk = Color(0xFF065F46)

    val ErrorBg = Color(0xFFFFECEF)
    val ErrorBorder = Color(0xFFEF4444)
    val ErrorInk = Color(0xFF991B1B)

    val TrackBg = Color(0xFF4C1D95).copy(alpha = 0.26f)
    val TrackFillColors = listOf(Color(0xFFFF62D7), Color(0xFFFFD84D))
}

@Composable
fun GamePastelBackdrop(modifier: Modifier = Modifier) {
    VocabularyChallengeBackdrop(modifier = modifier.fillMaxSize())
}

@Composable
fun GamePastelCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    borderColor: Color = GamePastelColors.CardBorder,
    borderWidth: Dp = 1.8.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Box(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = GamePastelColors.CardShadow,
                spotColor = GamePastelColors.CardShadow
            )
            .clip(shape)
            .background(GamePastelColors.CardBgBrush)
            .border(borderWidth, borderColor, shape)
            .then(clickMod)
    ) {
        // Subtle glossy upper-right lavender wave sheen
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val sheen = Path().apply {
                moveTo(w * 0.42f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.62f)
                cubicTo(w * 0.78f, h * 0.50f, w * 0.60f, h * 0.16f, w * 0.42f, 0f)
                close()
            }
            drawPath(
                path = sheen,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.52f),
                        Color(0xFFE9D3FF).copy(alpha = 0.22f)
                    )
                )
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun GamePastelBackButton(
    onClick: () -> Unit,
    contentDescription: String = "Back",
    testTag: String = "",
    modifier: Modifier = Modifier
) {
    val tagMod = if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .then(tagMod),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFF4A18A8).copy(alpha = 0.35f),
                    spotColor = Color(0xFF4A18A8).copy(alpha = 0.35f)
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF8C3CFF), Color(0xFF5316C4))
                    )
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun GamePastelXpPill(
    xpText: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        border = BorderStroke(1.3.dp, Color.White.copy(alpha = 0.72f)),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .background(GamePastelColors.SecondaryBtnBrush)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = GamePastelColors.GoldStar,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = xpText,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = GamePastelColors.GoldXp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun GamePastelHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backTestTag: String = "",
    leadingEmoji: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            GamePastelBackButton(
                onClick = onBack,
                contentDescription = "Back",
                testTag = backTestTag
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!leadingEmoji.isNullOrBlank()) {
                        Text(leadingEmoji, fontSize = 18.sp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = GamePastelColors.GoldStar,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = title,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = subtitle,
                    fontFamily = BodyFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    color = GamePastelColors.HeaderSubtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Box(modifier = Modifier.padding(start = 8.dp)) {
                trailing()
            }
        }
    }
}

@Composable
fun GamePastelPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp),
    brush: Brush = GamePastelColors.PrimaryBtnBrush,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.52f)
            .shadow(
                elevation = if (enabled) 8.dp else 0.dp,
                shape = shape,
                ambientColor = Color(0xFFB337F2).copy(alpha = 0.45f),
                spotColor = Color(0xFF5B3AF5).copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(brush)
            .border(1.4.dp, Color.White.copy(alpha = 0.78f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

@Composable
fun GamePastelSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp),
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.52f)
            .clip(shape)
            .background(GamePastelColors.SecondaryBtnBrush)
            .border(1.3.dp, Color.White.copy(alpha = 0.65f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

@Composable
fun GamePastelBadge(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = Color.White,
    fontSize: TextUnit = 11.5.sp,
    brush: Brush = GamePastelColors.PillPurpleBrush,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(brush)
            .border(0.9.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            leadingIcon?.invoke()
            Text(
                text = text,
                fontFamily = BodyFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

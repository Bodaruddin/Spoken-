package com.example.ui.screens.student

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.PastelTokens

/**
 * Shared Student Panel Brand Header:
 * Student profile avatar • Speakly ✨ • "Speak • Learn • Grow" • purple XP pill.
 */
@Composable
fun StudentBrandHeader(
    xpPoints: Int,
    @DrawableRes avatarRes: Int = R.drawable.img_profile_student_avatar_1797657722148,
    lightTextOnDarkHeader: Boolean = false,
    onAvatarClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val titleColor = if (lightTextOnDarkHeader) Color.White else PastelTokens.DeepIndigoText
    val subtitleColor = if (lightTextOnDarkHeader) Color.White.copy(alpha = 0.90f) else PastelTokens.MidVioletText

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Student Profile Avatar + Brand Title
        Row(
            modifier = Modifier
                .weight(1f)
                .then(if (onAvatarClick != null) Modifier.clickable { onAvatarClick() } else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = PastelTokens.ShadowViolet,
                        spotColor = PastelTokens.ShadowViolet
                    )
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.2.dp, Color.White.copy(alpha = 0.95f), CircleShape)
            ) {
                Image(
                    painter = painterResource(id = avatarRes),
                    contentDescription = "Profile Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Speakly",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        letterSpacing = (-0.3).sp,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("✨", fontSize = 15.sp)
                }
                Text(
                    text = "Speak • Learn • Grow",
                    fontFamily = BodyFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right: XP Pill
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.65f)),
            modifier = Modifier
                .shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(50),
                    ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                    spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                )
                .clip(RoundedCornerShape(50))
                .background(PastelTokens.GoldXpBadgeGrad)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = PastelTokens.SunnyGold,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$xpPoints XP",
                    fontFamily = BodyFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.5.sp,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

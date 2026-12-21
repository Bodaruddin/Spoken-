package com.example.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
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
 * Shared Student Panel Brand Header matching all user screenshots:
 * Cute purple owl mascot avatar • Speakly ✨ • "Speak • Learn • Grow" • purple XP pill • bell badge.
 */
@Composable
fun StudentBrandHeader(
    xpPoints: Int,
    notificationCount: Int = 0,
    lightTextOnDarkHeader: Boolean = false,
    onAvatarClick: (() -> Unit)? = null,
    onBellClick: (() -> Unit)? = null,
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
        // Left: Mascot + Brand Title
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
                    painter = painterResource(id = R.drawable.owl_brand_mascot_1797765877696),
                    contentDescription = "Speakly Mascot",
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

        // Right: XP Pill + Bell Notification Button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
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

            Box(
                modifier = Modifier.size(44.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (lightTextOnDarkHeader) Color(0xFF7B3DF5) else Color(0xFF8B3BFF),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(6.dp, CircleShape, ambientColor = PastelTokens.ShadowViolet, spotColor = PastelTokens.ShadowViolet)
                        .clip(CircleShape)
                        .clickable { onBellClick?.invoke() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = "Notifications",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (notificationCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-1).dp, y = 1.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(PastelTokens.SoftRed)
                            .border(1.5.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (notificationCount > 9) "9+" else "$notificationCount",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

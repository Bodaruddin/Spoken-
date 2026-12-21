package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// =============================================================================
// Student Panel Pastel Lavender & Royal Violet Design System
// Matches the exact dreamy illustrated student panel screenshots
// =============================================================================

object PastelTokens {
    // Core Brand Purples
    val RoyalPurple = Color(0xFF6B21E8)
    val VibrantViolet = Color(0xFF8B3BFF)
    val SoftViolet = Color(0xFFA78BFA)
    val DeepIndigoText = Color(0xFF230B57)
    val MidVioletText = Color(0xFF5D468A)
    val MutedLavenderText = Color(0xFF8572AA)

    // Backgrounds & Glass Surfaces
    val BgTop = Color(0xFFE7D6FF)
    val BgMid = Color(0xFFF6F0FF)
    val BgBottom = Color(0xFFFFFFFF)
    val BgSoftLavender = Color(0xFFF1E8FF)

    val CardSurface = Color(0xFFFFFFFF).copy(alpha = 0.90f)
    val CardSurfaceSolid = Color(0xFFFFFFFF)
    val CardBorder = Color(0xFFE0D2FF)
    val CardBorderStrong = Color(0xFFCBB2FF)
    val ShadowViolet = Color(0xFF7C3AED).copy(alpha = 0.16f)

    // Category / Feature Vivid Colors
    val SkyBlue = Color(0xFF29A9FF)
    val SkyBlueDeep = Color(0xFF0A6BE6)
    val CandyPink = Color(0xFFF46BBF)
    val CandyPinkDeep = Color(0xFFDC2690)
    val MintGreen = Color(0xFF34E2A7)
    val MintGreenDeep = Color(0xFF07A57A)
    val SunnyGold = Color(0xFFFFC83D)
    val SunnyOrange = Color(0xFFFF7A18)
    val SoftCoral = Color(0xFFFF6B81)
    val SoftRed = Color(0xFFEF4444)

    // Pastel Tinted Card Fills (Exams stats, Games grid, Badges)
    val TintBlueBg = Color(0xFFDCEEFF)
    val TintBlueEnd = Color(0xFFAED4FF)
    val TintGreenBg = Color(0xFFD6F9E8)
    val TintGreenEnd = Color(0xFF9DECC5)
    val TintPeachBg = Color(0xFFFFECDC)
    val TintPeachEnd = Color(0xFFFFCEAC)
    val TintPinkBg = Color(0xFFFFE1EE)
    val TintPinkEnd = Color(0xFFFFB8D6)
    val TintCyanBg = Color(0xFFD8F7FA)
    val TintCyanEnd = Color(0xFF9CE7F0)
    val TintLavenderBg = Color(0xFFECE3FF)
    val TintLavenderEnd = Color(0xFFD3C0FF)

    // Gradients
    val PrimaryPurpleGrad = Brush.horizontalGradient(
        listOf(Color(0xFF9333EA), Color(0xFF6D28D9))
    )
    val PrimaryPurpleVerticalGrad = Brush.verticalGradient(
        listOf(Color(0xFFA855F7), Color(0xFF6B21E8))
    )
    val HeroPurpleHeaderGrad = Brush.verticalGradient(
        listOf(Color(0xFF7B3DF5), Color(0xFF9B68FF), Color(0xFFE7D6FF))
    )
    val LavenderCardGrad = Brush.verticalGradient(
        listOf(Color(0xFFFFFFFF).copy(alpha = 0.96f), Color(0xFFF3EBFF).copy(alpha = 0.94f))
    )
    val GoldXpBadgeGrad = Brush.horizontalGradient(
        listOf(Color(0xFF8B3BFF), Color(0xFF661AE3))
    )
    val LogoutPinkGrad = Brush.horizontalGradient(
        listOf(Color(0xFFFFE4EC), Color(0xFFFFD1DF))
    )
    val PodiumPurpleGrad = Brush.verticalGradient(
        listOf(Color(0xFF9A55FF), Color(0xFF742CEB))
    )
    val PodiumSideGrad = Brush.verticalGradient(
        listOf(Color(0xFFA66EFF), Color(0xFF843CF0))
    )
}

val StudentPastelLightColorScheme = lightColorScheme(
    primary = PastelTokens.RoyalPurple,
    onPrimary = Color.White,
    primaryContainer = PastelTokens.TintLavenderBg,
    onPrimaryContainer = PastelTokens.DeepIndigoText,
    secondary = PastelTokens.VibrantViolet,
    onSecondary = Color.White,
    secondaryContainer = PastelTokens.TintPinkBg,
    onSecondaryContainer = PastelTokens.DeepIndigoText,
    tertiary = PastelTokens.SunnyGold,
    onTertiary = PastelTokens.DeepIndigoText,
    background = Color.Transparent,
    onBackground = PastelTokens.DeepIndigoText,
    surface = Color.White,
    onSurface = PastelTokens.DeepIndigoText,
    surfaceVariant = PastelTokens.BgSoftLavender,
    onSurfaceVariant = PastelTokens.MidVioletText,
    outline = PastelTokens.CardBorderStrong,
    outlineVariant = PastelTokens.CardBorder
)

@Composable
fun StudentPastelScope(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudentPastelLightColorScheme,
        typography = Typography
    ) {
        CompositionLocalProvider(
            LocalContentColor provides PastelTokens.DeepIndigoText,
            content = content
        )
    }
}

/**
 * Dreamy bright pastel lavender-to-white background with sweeping translucent light waves
 * matching every Student Panel screenshot.
 */
@Composable
fun Modifier.studentPastelBackground(
    strongTopPurple: Boolean = false
): Modifier = this.drawBehind {
    val w = size.width
    val h = size.height

    drawRect(
        brush = Brush.verticalGradient(
            colors = if (strongTopPurple) {
                listOf(
                    Color(0xFF7D3DF5),
                    Color(0xFF9E6DFF),
                    Color(0xFFEDE2FF),
                    Color(0xFFFBF8FF),
                    Color(0xFFF1E7FF)
                )
            } else {
                listOf(
                    Color(0xFFDFC7FF),
                    Color(0xFFEEE3FF),
                    Color(0xFFF9F6FF),
                    Color(0xFFFFFFFF),
                    Color(0xFFEDE2FF)
                )
            }
        )
    )

    // Soft top-right dreamy pink-lavender glow orb
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFF8B4EE).copy(alpha = if (strongTopPurple) 0.25f else 0.34f),
                Color.Transparent
            ),
            center = Offset(w * 0.92f, h * 0.14f),
            radius = w * 0.80f
        )
    )

    // Soft mid-left pastel sky-lavender glow
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFC4B5FD).copy(alpha = 0.28f),
                Color.Transparent
            ),
            center = Offset(w * 0.08f, h * 0.45f),
            radius = w * 0.78f
        )
    )

    // Translucent diagonal pastel ribbon across lower screen
    val ribbon = Path().apply {
        moveTo(0f, h * 0.62f)
        cubicTo(w * 0.35f, h * 0.54f, w * 0.65f, h * 0.72f, w, h * 0.60f)
        lineTo(w, h * 0.80f)
        cubicTo(w * 0.62f, h * 0.90f, w * 0.30f, h * 0.74f, 0f, h * 0.84f)
        close()
    }
    drawPath(
        path = ribbon,
        brush = Brush.horizontalGradient(
            listOf(
                Color(0xFFE9D5FF).copy(alpha = 0.45f),
                Color(0xFFFCE7F3).copy(alpha = 0.42f),
                Color(0xFFFFFFFF).copy(alpha = 0.35f)
            )
        )
    )
}

@Composable
fun PastelGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    backgroundBrush: Brush = PastelTokens.LavenderCardGrad,
    borderColor: Color = PastelTokens.CardBorder,
    borderWidth: Dp = 1.4.dp,
    elevation: Dp = 8.dp,
    content: @Composable () -> Unit
) {
    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = PastelTokens.ShadowViolet,
            spotColor = PastelTokens.ShadowViolet
        )
    ) {
        Box(
            modifier = Modifier.background(backgroundBrush)
        ) {
            content()
        }
    }
}

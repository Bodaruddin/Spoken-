package com.example.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

private val EditorialObsidianColorScheme = darkColorScheme(
    primary = AccentCobalt,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1C2742),
    onPrimaryContainer = Color(0xFFDCE7FF),
    secondary = AccentMint,
    onSecondary = Color(0xFF062018),
    secondaryContainer = Color(0xFF132C26),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = AccentAmber,
    onTertiary = Color(0xFF241802),
    tertiaryContainer = Color(0xFF2C2312),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color.Transparent,
    onBackground = TextPrimaryColor,
    surface = ObsidianSurface,
    onSurface = TextPrimaryColor,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryColor,
    outline = Color(0xFFFFFFFF).copy(alpha = 0.12f),
    outlineVariant = Color(0xFFFFFFFF).copy(alpha = 0.06f)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EditorialObsidianColorScheme,
        typography = Typography
    ) {
        CompositionLocalProvider(
            LocalContentColor provides TextPrimaryColor
        ) {
            Surface(
                color = Color.Transparent,
                contentColor = TextPrimaryColor,
                content = content
            )
        }
    }
}

/**
 * Editorial Obsidian ambient canvas.
 * Deep matte graphite base with ultra-restrained, softly diffused atmospheric light
 * in cool cobalt and faint champagne-slate so hairline glass cards pop cleanly
 * without noisy neon gradients.
 */
@Composable
fun Modifier.premiumAppBackground(): Modifier = this.drawBehind {
    val w = size.width
    val h = size.height

    // 1. Matte deep obsidian gradient
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0A0D14),
                Color(0xFF090B10),
                Color(0xFF07090D)
            )
        )
    )

    // 2. Whisper-soft upper zenith cobalt glow
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                AccentCobalt.copy(alpha = 0.11f),
                AccentIndigo.copy(alpha = 0.05f),
                Color.Transparent
            ),
            center = Offset(w * 0.5f, -h * 0.04f),
            radius = w * 1.15f
        )
    )

    // 3. Faint side rim ambient mint warmth
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                AccentMint.copy(alpha = 0.06f),
                Color.Transparent
            ),
            center = Offset(w * 0.95f, h * 0.42f),
            radius = w * 0.72f
        )
    )

    // 4. Subtle bottom vignette depth
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                AccentIndigo.copy(alpha = 0.07f),
                Color.Transparent
            ),
            center = Offset(w * 0.12f, h * 0.92f),
            radius = w * 0.85f
        )
    )
}

fun Modifier.premiumAppBackground(isDark: Boolean): Modifier = this

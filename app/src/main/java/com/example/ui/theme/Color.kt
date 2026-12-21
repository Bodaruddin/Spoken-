package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =============================================================================
// Editorial Obsidian Glass Palette
// Calm matte graphite-obsidian surfaces • crisp hairline borders • restrained flagship accents
// =============================================================================

// Core Obsidian Glass Surfaces
val ObsidianCanvas = Color(0xFF090B10)
val ObsidianElevated = Color(0xFF10131C)
val ObsidianSurface = Color(0xFF151924)
val ObsidianSurfaceHigh = Color(0xFF1C2130)
val HairlineBorder = Color(0xFFFFFFFF).copy(alpha = 0.08f)
val HairlineBorderStrong = Color(0xFFFFFFFF).copy(alpha = 0.14f)
val TextPrimaryColor = Color(0xFFF8FAFC)
val TextSecondaryColor = Color(0xFF9CA6B8)
val TextTertiaryColor = Color(0xFF6B7487)

// Signature Flagship Accent Trio
val AccentCobalt = Color(0xFF5B8DEF)      // Primary crisp sapphire-cobalt
val AccentCobaltDeep = Color(0xFF3B6BE0)
val AccentIndigo = Color(0xFF7B7EF8)      // Soft electric iris
val AccentMint = Color(0xFF34D399)        // Calm luminous mint (streaks, active, success)
val AccentMintDeep = Color(0xFF059669)
val AccentAmber = Color(0xFFF4BE4F)       // Warm champagne gold (XP, medals, tips)
val AccentCoral = Color(0xFFFF7262)       // Soft warm coral (phonetics, alerts)
val AccentSky = Color(0xFF56CCF2)         // Airy glacier blue

// Backwards-compatible Liquid Glass token aliases (used across updated screens)
val LiquidObsidian = ObsidianCanvas
val LiquidDeepOcean = ObsidianElevated
val LiquidGlassBase = ObsidianSurface
val LiquidGlassSurface = Color(0xFF151924).copy(alpha = 0.78f)
val LiquidGlassSurfaceStrong = Color(0xFF11141E).copy(alpha = 0.90f)
val LiquidGlassSurfaceSoft = Color(0xFF1C2130).copy(alpha = 0.60f)
val LiquidGlassTint = Color(0xFFFFFFFF).copy(alpha = 0.06f)
val LiquidGlassBorderBright = Color(0xFFFFFFFF).copy(alpha = 0.18f)
val LiquidGlassBorderSoft = Color(0xFFFFFFFF).copy(alpha = 0.08f)

val LiquidSky = AccentCobalt
val LiquidAqua = AccentSky
val LiquidTeal = AccentMint
val LiquidMint = AccentMint
val LiquidIndigo = AccentIndigo
val LiquidCoral = AccentCoral
val LiquidPeach = Color(0xFFF59E56)
val LiquidGold = AccentAmber
val LiquidPearl = Color(0xFFE5EAF3)

// Refined Hairline Specular Glass Brushes (NO garish neon rainbow borders)
val LiquidGlassBorderBrush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.18f),
        Color.White.copy(alpha = 0.07f),
        Color.White.copy(alpha = 0.04f),
        Color.White.copy(alpha = 0.11f)
    )
)

val LiquidGlassBorderSubtle = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.12f),
        Color.White.copy(alpha = 0.05f),
        Color.White.copy(alpha = 0.08f)
    )
)

val LiquidGlassCardBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF1A1E2B).copy(alpha = 0.88f),
        Color(0xFF12151F).copy(alpha = 0.94f)
    )
)

val LiquidGlassPillBrush = Brush.horizontalGradient(
    colors = listOf(
        AccentCobalt.copy(alpha = 0.16f),
        AccentIndigo.copy(alpha = 0.14f)
    )
)

val LiquidGlassActiveTabBrush = Brush.horizontalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.13f),
        Color.White.copy(alpha = 0.08f)
    )
)

// Semantic App Palette (unified across Student, Teacher, Admin)
val RoyalBlue = AccentCobalt
val RoyalBlueDark = AccentCobaltDeep
val ElectricIndigo = AccentIndigo
val DeepNavy = ObsidianCanvas
val NavySurface = ObsidianSurface
val NavyLight = ObsidianSurfaceHigh

val CoralAccent = AccentCoral
val RoseDark = Color(0xFFD94A4A)
val OrangeVibrant = Color(0xFFF59E56)
val AmberGold = AccentAmber
val AmberDark = Color(0xFFD49724)
val EmeraldSuccess = AccentMint
val EmeraldDark = AccentMintDeep
val MintLight = Color(0xFFD1FAE5)
val MintContainer = Color(0xFFECFDF5)
val PurpleAccent = AccentIndigo
val PurpleDark = Color(0xFF5659D6)
val VioletContainer = Color(0xFFEEF2FF)
val SoftPink = Color(0xFFF48FB1)
val CyanAccent = AccentSky
val CyanContainer = Color(0xFFE0F2FE)

val SoftCream = Color(0xFFF8FAFC)
val SoftCreamSurface = Color(0xFFFFFFFF)
val MutedGray = TextSecondaryColor
val LightBorder = Color(0xFF262C3D)
val DarkBorder = Color(0xFF262C3D)

// Gamification League Colors (refined metallic)
val LeagueBronze = Color(0xFFD08C60)
val LeagueSilver = Color(0xFFC5CDD8)
val LeagueGold = AccentAmber
val LeagueEmerald = AccentMint
val LeagueDiamond = AccentSky

// Refined Modern Gradients
val PrimaryGrad = Brush.linearGradient(listOf(AccentCobalt, AccentIndigo))
val RoyalSkyGrad = Brush.linearGradient(listOf(AccentCobalt, AccentSky))
val PurpleIrisGrad = Brush.linearGradient(listOf(AccentIndigo, AccentCobalt))
val EmeraldTealGrad = Brush.linearGradient(listOf(AccentMint, Color(0xFF10B981)))
val AmberSunsetGrad = Brush.linearGradient(listOf(AccentAmber, Color(0xFFF59E56)))
val RoseCoralGrad = Brush.linearGradient(listOf(AccentCoral, Color(0xFFE85D5D)))
val CyanGrad = Brush.linearGradient(listOf(AccentSky, AccentCobalt))
val SlateCardGrad = Brush.linearGradient(
    listOf(Color(0xFF181C28), Color(0xFF11141E))
)
val WarmGlowGrad = Brush.linearGradient(listOf(Color(0xFFFEF3C7), Color(0xFFFDE68A)))

// Remapped Surface Tokens (every existing screen inherits calm Obsidian Glass)
val CyberMidnightBg = ObsidianCanvas
val CyberNavySurface = ObsidianSurface
val CyberCardBg = Color(0xFF161A26)
val CyberCardBorder = Color(0xFFFFFFFF).copy(alpha = 0.08f)
val CyberCardBorderBright = AccentCobalt

// Home 4-Quadrant Bento Subtle Tinted Surfaces
val AISpeakingCardGrad = Brush.linearGradient(
    colors = listOf(Color(0xFF162036), Color(0xFF121622))
)
val RoleplaysCardGrad = Brush.linearGradient(
    colors = listOf(Color(0xFF1B1B33), Color(0xFF121521))
)
val PhoneticsCardGrad = Brush.linearGradient(
    colors = listOf(Color(0xFF281A1D), Color(0xFF15151E))
)
val MiniGamesCardGrad = Brush.linearGradient(
    colors = listOf(Color(0xFF122624), Color(0xFF11171F))
)

// Hero & Container Glass Surfaces
val HeroBannerGrad = Brush.linearGradient(
    colors = listOf(Color(0xFF171C2B), Color(0xFF121621))
)
val HeroBannerBorder = Color.White.copy(alpha = 0.10f)

val TasksContainerGrad = Brush.linearGradient(
    colors = listOf(Color(0xFF161C2B), Color(0xFF121621))
)
val TasksContainerBorder = Color.White.copy(alpha = 0.09f)

val BottomBarGrad = Brush.verticalGradient(
    listOf(Color(0xFF151925).copy(alpha = 0.94f), Color(0xFF0E111A).copy(alpha = 0.98f))
)
val BottomBarBorder = Color.White.copy(alpha = 0.10f)

// Subtle Tinted Glass Accent Cards
val NeonBlueCardBg = Color(0xFF131D30)
val NeonBlueBorder = AccentCobalt.copy(alpha = 0.45f)
val NeonBlueGrad = Brush.linearGradient(listOf(AccentCobalt, AccentCobaltDeep))

val NeonPurpleCardBg = Color(0xFF17182E)
val NeonPurpleBorder = AccentIndigo.copy(alpha = 0.45f)
val NeonPurpleGrad = Brush.linearGradient(listOf(AccentIndigo, PurpleDark))

val NeonGreenCardBg = Color(0xFF102421)
val NeonGreenBorder = AccentMint.copy(alpha = 0.45f)
val NeonGreenGrad = Brush.linearGradient(listOf(AccentMint, AccentMintDeep))

val NeonAmberCardBg = Color(0xFF251E12)
val NeonAmberBorder = AccentAmber.copy(alpha = 0.45f)
val NeonAmberGrad = Brush.linearGradient(listOf(AccentAmber, AmberDark))

val NeonCyanCardBg = Color(0xFF10212D)
val NeonCyanBorder = AccentSky.copy(alpha = 0.45f)
val NeonCyanGrad = Brush.linearGradient(listOf(AccentSky, AccentCobaltDeep))

val NeonPinkCardBg = Color(0xFF26161C)
val NeonPinkBorder = AccentCoral.copy(alpha = 0.45f)
val NeonPinkGrad = Brush.linearGradient(listOf(AccentCoral, RoseDark))

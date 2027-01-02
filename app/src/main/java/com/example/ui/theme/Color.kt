package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Curated pure-OLED luxury accent palettes for KRAS TV.
 * Switching the active palette updates every screen, button, icon, bottom nav tab,
 * player timeline, badge, switch, splash K, and KRAS TV wordmark instantaneously.
 */
@Immutable
data class KrasAccentPalette(
    val index: Int,
    val nameEn: String,
    val nameAr: String,
    val accent: Color,
    val accentLight: Color,
    val accentDeep: Color,
    val accentDark: Color,
    val accentMuted: Color,
    val badgeBg: Color,
    val accentText: Color,
    val onAccent: Color,
    val glow: Color,
    val borderActive: Color,
    // Folded-ribbon logo & splash gradient stops matching the sleek K ribbon style
    val logoBright: Color,
    val logoMid: Color,
    val logoDeep: Color,
    val logoLegDark: Color,
    val logoLegMid: Color,
    val logoCreaseDark: Color,
    val logoCreaseMid: Color,
    val logoSweepCore: Color
)

object KrasAccentPalettes {
    val LuxuryGoldPalette = KrasAccentPalette(
        index = 0,
        nameEn = "Luxury Gold",
        nameAr = "أصفر ذهبي",
        accent = Color(0xFFFFD000),
        accentLight = Color(0xFFFFE34D),
        accentDeep = Color(0xFFE5A900),
        accentDark = Color(0xFFB38200),
        accentMuted = Color(0xFF9E8332),
        badgeBg = Color(0xFF282007),
        accentText = Color(0xFFE8B93A),
        onAccent = Color(0xFF0A0A0A),
        glow = Color(0x66FFD000),
        borderActive = Color(0xB3FFD000),
        logoBright = Color(0xFFFFE600),
        logoMid = Color(0xFFFFD400),
        logoDeep = Color(0xFFF4BA00),
        logoLegDark = Color(0xFFA66B00),
        logoLegMid = Color(0xFFD69700),
        logoCreaseDark = Color(0xAA854E00),
        logoCreaseMid = Color(0x3CC28200),
        logoSweepCore = Color(0xFFFFFBE0)
    )

    val CinemaRedPalette = KrasAccentPalette(
        index = 1,
        nameEn = "Cinema Red",
        nameAr = "أحمر سينمائي",
        accent = Color(0xFFE50914),
        accentLight = Color(0xFFFF3B45),
        accentDeep = Color(0xFFB20710),
        accentDark = Color(0xFF8A050B),
        accentMuted = Color(0xFF9E4449),
        badgeBg = Color(0xFF2B080A),
        accentText = Color(0xFFFF525C),
        onAccent = Color(0xFFFFFFFF),
        glow = Color(0x66E50914),
        borderActive = Color(0xB3E50914),
        logoBright = Color(0xFFFF2E38),
        logoMid = Color(0xFFE50914),
        logoDeep = Color(0xFFB80710),
        logoLegDark = Color(0xFF6E0308),
        logoLegMid = Color(0xFFB20710),
        logoCreaseDark = Color(0xAA590206),
        logoCreaseMid = Color(0x4094050C),
        logoSweepCore = Color(0xFFFFE0E2)
    )

    val CrimsonVelvetPalette = KrasAccentPalette(
        index = 2,
        nameEn = "Crimson Velvet",
        nameAr = "أحمر ياقوتي",
        accent = Color(0xFFD90429),
        accentLight = Color(0xFFFF3355),
        accentDeep = Color(0xFF9E001C),
        accentDark = Color(0xFF730014),
        accentMuted = Color(0xFF9C4252),
        badgeBg = Color(0xFF29060E),
        accentText = Color(0xFFFF4D6D),
        onAccent = Color(0xFFFFFFFF),
        glow = Color(0x66D90429),
        borderActive = Color(0xB3D90429),
        logoBright = Color(0xFFFF2E54),
        logoMid = Color(0xFFD90429),
        logoDeep = Color(0xFFA6001E),
        logoLegDark = Color(0xFF630012),
        logoLegMid = Color(0xFFA1001C),
        logoCreaseDark = Color(0xAA52000E),
        logoCreaseMid = Color(0x408C0019),
        logoSweepCore = Color(0xFFFFDCE3)
    )

    val ElectricCyanPalette = KrasAccentPalette(
        index = 3,
        nameEn = "Electric Cyan",
        nameAr = "سماوي سينمائي",
        accent = Color(0xFF00D2FF),
        accentLight = Color(0xFF5CE3FF),
        accentDeep = Color(0xFF0099CC),
        accentDark = Color(0xFF006D94),
        accentMuted = Color(0xFF4A8C9E),
        badgeBg = Color(0xFF07222B),
        accentText = Color(0xFF38E0FF),
        onAccent = Color(0xFF05131A),
        glow = Color(0x6600D2FF),
        borderActive = Color(0xB300D2FF),
        logoBright = Color(0xFF5CE3FF),
        logoMid = Color(0xFF00D2FF),
        logoDeep = Color(0xFF0094C6),
        logoLegDark = Color(0xFF005575),
        logoLegMid = Color(0xFF008AB8),
        logoCreaseDark = Color(0xAA004661),
        logoCreaseMid = Color(0x40007DA6),
        logoSweepCore = Color(0xFFE0FAFF)
    )

    val RoyalVioletPalette = KrasAccentPalette(
        index = 4,
        nameEn = "Royal Violet",
        nameAr = "بنفسجي ملكي",
        accent = Color(0xFF9D4EDD),
        accentLight = Color(0xFFC77DFF),
        accentDeep = Color(0xFF7B2CBF),
        accentDark = Color(0xFF5A189A),
        accentMuted = Color(0xFF7F5B9E),
        badgeBg = Color(0xFF1F0E2E),
        accentText = Color(0xFFC77DFF),
        onAccent = Color(0xFFFFFFFF),
        glow = Color(0x669D4EDD),
        borderActive = Color(0xB39D4EDD),
        logoBright = Color(0xFFC77DFF),
        logoMid = Color(0xFF9D4EDD),
        logoDeep = Color(0xFF7B2CBF),
        logoLegDark = Color(0xFF48127A),
        logoLegMid = Color(0xFF7326B5),
        logoCreaseDark = Color(0xAA3A0C66),
        logoCreaseMid = Color(0x40651FA1),
        logoSweepCore = Color(0xFFF3E5FF)
    )

    val all: List<KrasAccentPalette> = listOf(
        LuxuryGoldPalette,
        CinemaRedPalette,
        CrimsonVelvetPalette,
        ElectricCyanPalette,
        RoyalVioletPalette
    )

    fun byIndex(index: Int): KrasAccentPalette =
        all.firstOrNull { it.index == index } ?: LuxuryGoldPalette
}

/**
 * Snapshot-state backed theme palette holder so every Composable reading
 * LuxuryGold / GoldGradientBrush / KrasOnGold / KrasRed recomposes immediately
 * when the user switches the app color in Settings.
 */
object KrasThemePaletteState {
    var current by mutableStateOf(KrasAccentPalettes.LuxuryGoldPalette)
        private set

    fun selectByIndex(index: Int) {
        val target = KrasAccentPalettes.byIndex(index)
        if (current != target) {
            current = target
        }
    }
}

// Reactive KRAS TV Global Design System Accent Tokens
val LuxuryGold: Color get() = KrasThemePaletteState.current.accent
val LuxuryGoldLight: Color get() = KrasThemePaletteState.current.accentLight
val LuxuryGoldDeep: Color get() = KrasThemePaletteState.current.accentDeep
val LuxuryGoldDark: Color get() = KrasThemePaletteState.current.accentDark
val LuxuryGoldMuted: Color get() = KrasThemePaletteState.current.accentMuted
val LuxuryGoldBadgeBg: Color get() = KrasThemePaletteState.current.badgeBg
val LuxuryGoldText: Color get() = KrasThemePaletteState.current.accentText
val KrasOnGold: Color get() = KrasThemePaletteState.current.onAccent

val OledBlack = Color(0xFF000000)          // Pure AMOLED Black Background (#000000)
val OledSurface = Color(0xFF121216)        // Primary Dark Gray Card & Surface
val OledSurfaceElevated = Color(0xFF1B1B20)// Elevated Sheet / Dialog Surface
val OledHairline = Color(0xFF222228)       // Crisp Subtle Hairline Divider / Border

val GoldGradientBrush: Brush
    get() = Brush.horizontalGradient(
        colors = listOf(LuxuryGold, LuxuryGoldDeep)
    )

val GoldSheenGradientBrush: Brush
    get() = Brush.horizontalGradient(
        colors = listOf(LuxuryGoldLight, LuxuryGold, LuxuryGoldDeep)
    )

// Semantic Status Colors
val KrasErrorRed = Color(0xFFE53935)

// Unified Legacy Token Aliases (track the active user-selected color palette seamlessly)
val KrasRed: Color get() = LuxuryGold
val KrasRedDark: Color get() = LuxuryGoldDark
val KrasRedBright: Color get() = LuxuryGoldLight
val KrasRedGlow: Color get() = KrasThemePaletteState.current.glow

val CinemaBlack = OledBlack
val CinemaDark = Color(0xFF0A0A0D)
val CinemaCard = OledSurface
val CinemaCardElevated = OledSurfaceElevated

// Static Reference Swatch Colors
val AccentCyan = Color(0xFF00D2FF)
val AccentGold = Color(0xFFFFD000)
val AccentEmerald = Color(0xFF00E676)
val AccentPurple = Color(0xFF9D4EDD)

// Quality & Broadcast Badges
val Badge8K: Color get() = LuxuryGold
val Badge4K: Color get() = LuxuryGoldDeep
val BadgeFHD = Color(0xFF2A2B32)
val BadgeHD = Color(0xFF24262C)
val BadgeSD = Color(0xFF3A3B42)
val BadgeLive = Color(0xFFE53935)
val RatingYellow = Color(0xFFFFD000)

// Dark Cinematic Surface & Specular Overlays
val GlassBackground = Color(0xE60B0B0E)
val GlassCard = Color(0x1FFFFFFF)
val GlassBorder = Color(0x24FFFFFF)
val GlassBorderActive: Color get() = KrasThemePaletteState.current.borderActive
val GlassSurfaceLight = Color(0x1FFFFFFF)
val GlassSurfaceMedium = Color(0x14FFFFFF)
val GlassSurfaceSubtle = Color(0x0DFFFFFF)
val GlassSpecularHighlight = Color(0x4DFFFFFF)
val GlassSpecularMid = Color(0x1FFFFFFF)
val GlassSpecularShadow = Color(0x08FFFFFF)
val GlassInnerReflection = Color(0x2EFFFFFF)

val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFB5B7BE)
val TextMuted = Color(0xFF7A7D85)

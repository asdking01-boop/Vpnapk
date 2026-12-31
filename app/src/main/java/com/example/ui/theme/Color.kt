package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// KRAS TV Global Design System — Pure Black & Luxury Gold Palette
val LuxuryGold = Color(0xFFFFD000)         // Main Accent (#FFD000)
val LuxuryGoldLight = Color(0xFFFFE34D)    // Highlight Gold
val LuxuryGoldDeep = Color(0xFFE5A900)     // Secondary Accent (#E5A900)
val LuxuryGoldDark = Color(0xFFB38200)     // Deep Pressed/Container Gold
val LuxuryGoldMuted = Color(0xFF9E8332)    // Unselected Nav & Subtle Gold Icons
val LuxuryGoldBadgeBg = Color(0xFF282007)  // Warm Dark Gold Pill/Badge Surface
val LuxuryGoldText = Color(0xFFE8B93A)     // Warm Gold Metadata & Section Labels

val OledBlack = Color(0xFF000000)          // Pure AMOLED Black Background (#000000)
val OledSurface = Color(0xFF121216)        // Primary Dark Gray Card & Surface
val OledSurfaceElevated = Color(0xFF1B1B20)// Elevated Sheet / Dialog Surface
val OledHairline = Color(0xFF222228)       // Crisp Subtle Hairline Divider / Border

val GoldGradientBrush = Brush.horizontalGradient(
    colors = listOf(LuxuryGold, LuxuryGoldDeep)
)

val GoldSheenGradientBrush = Brush.horizontalGradient(
    colors = listOf(LuxuryGoldLight, LuxuryGold, LuxuryGoldDeep)
)

// Semantic Status Colors
val KrasErrorRed = Color(0xFFE53935)
val KrasOnGold = Color(0xFF0A0A0A)

// Unified Legacy Token Aliases (mapped seamlessly to the Black & Gold Design System
// so zero legacy red/blue-tinted chrome leaks into any screen or dialog)
val KrasRed = LuxuryGold
val KrasRedDark = LuxuryGoldDark
val KrasRedBright = LuxuryGoldLight
val KrasRedGlow = Color(0x66FFD000)

val CinemaBlack = OledBlack
val CinemaDark = Color(0xFF0A0A0D)
val CinemaCard = OledSurface
val CinemaCardElevated = OledSurfaceElevated

// Accent Colors for Settings customization
val AccentCyan = Color(0xFF00E5FF)
val AccentGold = LuxuryGold
val AccentEmerald = Color(0xFF00E676)
val AccentPurple = Color(0xFFD500F9)

// Quality & Broadcast Badges
val Badge8K = LuxuryGold
val Badge4K = LuxuryGoldDeep
val BadgeFHD = Color(0xFF2A2B32)
val BadgeHD = Color(0xFF24262C)
val BadgeSD = Color(0xFF3A3B42)
val BadgeLive = Color(0xFFE53935)
val RatingYellow = LuxuryGold

// Dark Cinematic Surface & Specular Overlays
val GlassBackground = Color(0xE60B0B0E)
val GlassCard = Color(0x1FFFFFFF)
val GlassBorder = Color(0x24FFFFFF)
val GlassBorderActive = Color(0xB3FFD000)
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

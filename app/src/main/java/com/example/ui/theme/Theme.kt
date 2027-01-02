package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.data.model.KrasPremiumTheme

@Composable
fun KrasTvTheme(
    accentColorIndex: Int = KrasThemePaletteState.current.index,
    accentColor: Color = LuxuryGold,
    isPremiumStyle: Boolean = false,
    premiumTheme: KrasPremiumTheme = KrasPremiumTheme.ROYAL_GOLD,
    content: @Composable () -> Unit
) {
    KrasThemePaletteState.selectByIndex(accentColorIndex)
    val palette = KrasThemePaletteState.current

    val dynamicScheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        primaryContainer = palette.badgeBg,
        onPrimaryContainer = palette.accent,
        secondary = palette.accentDeep,
        onSecondary = palette.onAccent,
        secondaryContainer = OledSurfaceElevated,
        onSecondaryContainer = palette.accentText,
        tertiary = palette.accentLight,
        onTertiary = palette.onAccent,
        background = OledBlack,
        onBackground = TextPrimary,
        surface = OledSurface,
        onSurface = TextPrimary,
        surfaceVariant = OledSurfaceElevated,
        onSurfaceVariant = TextSecondary,
        outline = OledHairline,
        outlineVariant = GlassBorder,
        error = KrasErrorRed,
        onError = Color.White
    )

    MaterialTheme(
        colorScheme = dynamicScheme,
        typography = Typography,
        content = content
    )
}

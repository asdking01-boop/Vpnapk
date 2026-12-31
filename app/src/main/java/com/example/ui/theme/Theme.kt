package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.data.model.KrasPremiumTheme
import com.example.ui.premium.KrasPremiumPalettes

private val KrasDarkColorScheme = darkColorScheme(
    primary = LuxuryGold,
    onPrimary = KrasOnGold,
    primaryContainer = LuxuryGoldBadgeBg,
    onPrimaryContainer = LuxuryGold,
    secondary = LuxuryGoldDeep,
    onSecondary = KrasOnGold,
    secondaryContainer = OledSurfaceElevated,
    onSecondaryContainer = LuxuryGoldText,
    tertiary = LuxuryGoldLight,
    onTertiary = KrasOnGold,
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

@Composable
fun KrasTvTheme(
    accentColor: Color = LuxuryGold,
    isPremiumStyle: Boolean = false,
    premiumTheme: KrasPremiumTheme = KrasPremiumTheme.ROYAL_GOLD,
    content: @Composable () -> Unit
) {
    val dynamicScheme = if (!isPremiumStyle) {
        val primaryCol = if (accentColor == LuxuryGold || accentColor == AccentGold) LuxuryGold else accentColor
        val onPrimaryCol = if (primaryCol == AccentPurple) Color.White else KrasOnGold
        KrasDarkColorScheme.copy(
            primary = primaryCol,
            onPrimary = onPrimaryCol,
            secondary = if (primaryCol == LuxuryGold) LuxuryGoldDeep else primaryCol
        )
    } else {
        val palette = KrasPremiumPalettes.forTheme(premiumTheme)
        KrasDarkColorScheme.copy(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = LuxuryGoldBadgeBg,
            onPrimaryContainer = palette.primaryBright,
            secondary = palette.primaryBright,
            onSecondary = palette.onPrimary,
            background = OledBlack,
            surface = OledSurface,
            surfaceVariant = OledSurfaceElevated,
            outline = OledHairline
        )
    }

    MaterialTheme(
        colorScheme = dynamicScheme,
        typography = Typography,
        content = content
    )
}

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.premium.LocalPremiumExperienceState

/**
 * Kras TV Canonical Unified Bright Yellow 3D Folded-Ribbon Wordmark "KRAS TV"
 *
 * Every letter ('K', 'R', 'A', 'S', 'T', 'V') shares the exact same bright yellow-gold folded-ribbon
 * shape, proportions, warm golden-amber fold shadows, and subtle concave bottom arch as the app icon 'K'.
 * Always rendered left-to-right even inside Arabic RTL layouts so "KRAS TV" never reverses.
 */
@Composable
fun KrasLogo(
    height: Dp = 28.dp,
    modifier: Modifier = Modifier,
    kModifier: Modifier = Modifier,
    letterAlphaProvider: ((Char) -> Float)? = null,
    letterOffsetProvider: ((Char) -> Float)? = null,
    wordSweepProgress: Float = 0f,
    onKPositioned: ((LayoutCoordinates) -> Unit)? = null,
    usePremium3DLogo: Boolean = LocalPremiumExperienceState.current.usePremium3DLogo
) {
    // Exact aspect ratio of the folded-ribbon yellow K glyph in ic_kras_k is 39 / 72 ≈ 0.542
    val kWidth = height * (39f / 72f)
    val spacerLetter = height * 0.11f
    val spacerWord = height * 0.32f

    // Always force LTR so "KRAS TV" renders in proper character order in Arabic RTL UI
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = modifier
                .width(IntrinsicSize.Max)
                .testTag("kras_tv_logo")
        ) {
            // 1. BRIGHT YELLOW FOLDED-RIBBON LETTER 'K'
            Box(
                modifier = Modifier
                    .size(width = kWidth, height = height)
                    .then(
                        if (onKPositioned != null) {
                            Modifier.onGloballyPositioned { coords -> onKPositioned(coords) }
                        } else Modifier
                    )
                    .then(kModifier)
            ) {
                SharedGlassK(modifier = Modifier.fillMaxSize())
            }

            Spacer(modifier = Modifier.width(spacerLetter))

            // 2. "RAS TV" — Exact matching Bright Yellow Folded-Ribbon Letters
            if (letterAlphaProvider != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(height * 0.11f),
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                        if (wordSweepProgress > 0.01f && wordSweepProgress < 0.99f) {
                            val palette = com.example.ui.theme.KrasThemePaletteState.current
                            val w = size.width
                            val h = size.height
                            val beamWidth = w * 0.38f
                            val startX = (wordSweepProgress * (w + beamWidth * 2f)) - beamWidth
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        palette.accentLight.copy(alpha = 0.38f),
                                        palette.logoSweepCore.copy(alpha = 0.90f),
                                        palette.accent.copy(alpha = 0.55f),
                                        Color.Transparent
                                    ),
                                    start = Offset(startX, 0f),
                                    end = Offset(startX + beamWidth, h)
                                ),
                                blendMode = BlendMode.SrcAtop
                            )
                        }
                        }
                ) {
                    listOf('R', 'A', 'S').forEach { ch ->
                        Premium3DLogoGlyph(
                            char = ch,
                            height = height,
                            alpha = letterAlphaProvider(ch),
                            offsetY = letterOffsetProvider?.invoke(ch) ?: 0f
                        )
                    }
                    Spacer(modifier = Modifier.width(spacerWord - height * 0.11f))
                    listOf('T', 'V').forEach { ch ->
                        Premium3DLogoGlyph(
                            char = ch,
                            height = height,
                            alpha = letterAlphaProvider(ch),
                            offsetY = letterOffsetProvider?.invoke(ch) ?: 0f
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.width(IntrinsicSize.Max)
                ) {
                    Premium3DLogoSegment(text = "RAS", height = height)
                    Spacer(modifier = Modifier.width(spacerWord))
                    Premium3DLogoSegment(text = "TV", height = height)
                }
            }
        }
    }
}

/**
 * Renders the canonical folded-ribbon 'K' dynamically using the active KRAS TV color theme
 * (Luxury Gold, Cinema Red, Crimson Velvet, Electric Cyan, or Royal Violet), matching
 * the exact geometry of ic_kras_k.xml (X: 34.5..73.5, Y: 18..90) with zero clipping.
 */
@Composable
fun SharedGlassK(
    modifier: Modifier = Modifier
) {
    val palette = com.example.ui.theme.KrasThemePaletteState.current

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Map ic_kras_k.xml glyph viewport (X: 34.5..73.5 -> 39, Y: 18..90 -> 72) cleanly to bounds
        fun x(v: Float) = w * ((v - 34.5f) / 39f)
        fun y(v: Float) = h * ((v - 18f) / 72f)
        fun pt(vx: Float, vy: Float) = Offset(x(vx), y(vy))

        // 1. Lower-right diagonal leg
        val lowerLeg = androidx.compose.ui.graphics.Path().apply {
            moveTo(x(47.8f), y(50.5f))
            lineTo(x(57.4f), y(47.0f))
            lineTo(x(73.5f), y(90.0f))
            quadraticTo(x(66.1f), y(88.6f), x(59.2f), y(89.0f))
            lineTo(x(47.2f), y(59.5f))
            close()
        }
        drawPath(
            path = lowerLeg,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to palette.logoLegDark,
                    0.24f to palette.logoLegMid,
                    0.52f to palette.accent,
                    1.00f to palette.logoBright
                ),
                start = pt(52.0f, 48.5f),
                end = pt(67.8f, 89.8f)
            )
        )

        // 2. Upper-right diagonal ribbon
        val upperRibbon = androidx.compose.ui.graphics.Path().apply {
            moveTo(x(59.4f), y(18.0f))
            lineTo(x(73.5f), y(18.0f))
            lineTo(x(48.2f), y(67.5f))
            lineTo(x(48.2f), y(44.8f))
            close()
        }
        drawPath(
            path = upperRibbon,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to palette.logoLegMid,
                    0.20f to palette.accentDeep,
                    0.48f to palette.logoMid,
                    1.00f to palette.logoBright
                ),
                start = pt(48.2f, 67.5f),
                end = pt(72.0f, 18.0f)
            )
        )

        // Fold crease shadow inside upper ribbon
        val foldCrease = androidx.compose.ui.graphics.Path().apply {
            moveTo(x(48.2f), y(44.8f))
            lineTo(x(55.0f), y(31.2f))
            lineTo(x(55.0f), y(54.0f))
            lineTo(x(48.2f), y(67.5f))
            close()
        }
        drawPath(
            path = foldCrease,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to palette.logoCreaseDark,
                    0.55f to palette.logoCreaseMid,
                    1.00f to Color.Transparent
                ),
                start = pt(48.2f, 56.0f),
                end = pt(55.0f, 51.6f)
            )
        )

        // 3. Left vertical pillar
        val leftPillar = androidx.compose.ui.graphics.Path().apply {
            moveTo(x(34.5f), y(18.0f))
            lineTo(x(48.2f), y(18.0f))
            lineTo(x(48.2f), y(89.0f))
            quadraticTo(x(41.3f), y(88.6f), x(34.5f), y(90.0f))
            close()
        }
        drawPath(
            path = leftPillar,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to palette.logoBright,
                    0.52f to palette.logoMid,
                    0.86f to palette.accent,
                    1.00f to palette.logoDeep
                ),
                start = pt(34.5f, 18.0f),
                end = pt(48.2f, 90.0f)
            )
        )

        // Subtle vertical depth shading along right fold edge of left pillar
        val pillarFold = androidx.compose.ui.graphics.Path().apply {
            moveTo(x(45.6f), y(43.5f))
            lineTo(x(48.2f), y(43.5f))
            lineTo(x(48.2f), y(69.0f))
            lineTo(x(45.6f), y(69.0f))
            close()
        }
        drawPath(
            path = pillarFold,
            brush = Brush.linearGradient(
                colors = listOf(palette.logoCreaseMid, Color.Transparent),
                start = pt(48.2f, 56.0f),
                end = pt(45.6f, 56.0f)
            )
        )
    }
}

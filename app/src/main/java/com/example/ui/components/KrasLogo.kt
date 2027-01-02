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
                                val w = size.width
                                val h = size.height
                                val beamWidth = w * 0.38f
                                val startX = (wordSweepProgress * (w + beamWidth * 2f)) - beamWidth
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color(0x55FFF08A),
                                            Color(0xE6FFFFFF),
                                            Color(0x88FFD000),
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
 * Renders the vector drawable "ic_kras_k" via Android Native VectorDrawable.
 * Automatically fits the K glyph (viewport X: 34.5..73.5, Y: 18..90) to the canvas bounds
 * so there is zero clipping or empty padding around the letter, aligning seamlessly with "RAS TV".
 */
@Composable
fun SharedGlassK(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val kDrawable = remember(context) {
        ContextCompat.getDrawable(context, R.drawable.ic_kras_k)
    }

    Canvas(modifier = modifier) {
        kDrawable?.let { drawable ->
            val glyphLeft = 34.5f
            val glyphTop = 18f
            val glyphWidth = 39f
            val glyphHeight = 72f

            val scaleX = size.width / glyphWidth
            val scaleY = size.height / glyphHeight
            val scale = minOf(scaleX, scaleY)

            val drawnW = 108f * scale
            val drawnH = 108f * scale
            val offsetX = (size.width - glyphWidth * scale) / 2f - glyphLeft * scale
            val offsetY = (size.height - glyphHeight * scale) / 2f - glyphTop * scale

            drawable.setBounds(0, 0, drawnW.toInt(), drawnH.toInt())
            drawIntoCanvas { canvas ->
                canvas.save()
                canvas.translate(offsetX, offsetY)
                drawable.draw(canvas.nativeCanvas)
                canvas.restore()
            }
        }
    }
}

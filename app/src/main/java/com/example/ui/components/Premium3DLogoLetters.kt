package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.KrasThemePaletteState
import androidx.compose.ui.unit.Dp

/**
 * KRAS TV — Unified Folded-Ribbon Letterforms (R, A, S, T, V).
 *
 * Crafted to match the exact geometry, tall condensed proportions, subtle concave cinema bottom arch,
 * and ribbon fold crease shadows of the KRAS TV letter 'K', reacting instantaneously to the user's
 * active color theme (Luxury Gold, Cinema Red, Crimson Velvet, Electric Cyan, or Royal Violet).
 */
@Composable
fun Premium3DLogoSegment(
    text: String,
    height: Dp,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(height * 0.11f),
        modifier = modifier
    ) {
        text.forEach { ch ->
            Premium3DLogoGlyph(
                char = ch,
                height = height
            )
        }
    }
}

@Composable
fun Premium3DLogoGlyph(
    char: Char,
    height: Dp,
    alpha: Float = 1f,
    offsetY: Float = 0f,
    modifier: Modifier = Modifier
) {
    val palette = KrasThemePaletteState.current
    // Tall condensed aspect ratios harmonizing 1:1 with the folded-ribbon K (39/72 ≈ 0.542)
    val aspectRatio = when (char.uppercaseChar()) {
        'R' -> 0.58f
        'A' -> 0.62f
        'S' -> 0.56f
        'T' -> 0.58f
        'V' -> 0.60f
        else -> 0.56f
    }

    Box(
        modifier = modifier
            .size(width = height * aspectRatio, height = height)
            .graphicsLayer {
                this.alpha = alpha
                this.translationY = offsetY
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            // Read active palette inside draw scope so Snapshot state triggers live redraw
            val active = palette
            when (char.uppercaseChar()) {
                'R' -> drawFoldedYellowR(active)
                'A' -> drawFoldedYellowA(active)
                'S' -> drawFoldedYellowS(active)
                'T' -> drawFoldedYellowT(active)
                'V' -> drawFoldedYellowV(active)
            }
        }
    }
}

// =============================================================================
// SHARED FOLDED-RIBBON PALETTE (Matches active theme K 1:1)
// =============================================================================

private fun DrawScope.pt(x: Float, y: Float): Offset =
    Offset(size.width * (x / 100f), size.height * (y / 100f))

/** Bright luminous primary vertical/foreground ribbon matching K's left pillar. */
private fun DrawScope.yellowPrimaryBrush(
    palette: com.example.ui.theme.KrasAccentPalette,
    start: Offset,
    end: Offset
): Brush =
    Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to palette.logoBright,
            0.52f to palette.logoMid,
            0.86f to palette.accent,
            1.00f to palette.logoDeep
        ),
        start = start,
        end = end
    )

/** Secondary swept diagonal ribbon gradient matching K's upper-right ribbon. */
private fun DrawScope.yellowRibbonBrush(
    palette: com.example.ui.theme.KrasAccentPalette,
    start: Offset,
    end: Offset
): Brush =
    Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to palette.logoLegMid,
            0.22f to palette.accentDeep,
            0.50f to palette.logoMid,
            1.00f to palette.logoBright
        ),
        start = start,
        end = end
    )

/** Tucked rear leg gradient matching K's lower-right diagonal leg. */
private fun DrawScope.yellowBackLegBrush(
    palette: com.example.ui.theme.KrasAccentPalette,
    start: Offset,
    end: Offset
): Brush =
    Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to palette.logoLegDark,
            0.26f to palette.logoLegMid,
            0.56f to palette.accent,
            1.00f to palette.logoBright
        ),
        start = start,
        end = end
    )

/** Fold crease shadow cast where ribbons overlap. */
private fun DrawScope.yellowFoldCreaseBrush(
    palette: com.example.ui.theme.KrasAccentPalette,
    start: Offset,
    end: Offset
): Brush =
    Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to palette.logoCreaseDark,
            0.55f to palette.logoCreaseMid,
            1.00f to Color.Transparent
        ),
        start = start,
        end = end
    )

// =============================================================================
// 1. FOLDED-RIBBON 'R'
// =============================================================================
private fun DrawScope.drawFoldedYellowR(palette: com.example.ui.theme.KrasAccentPalette) {
    val w = size.width
    val h = size.height

    val lowerLeg = Path().apply {
        moveTo(w * 0.42f, h * 0.49f)
        lineTo(w * 0.68f, h * 0.49f)
        lineTo(w * 0.98f, h * 1.00f)
        quadraticTo(w * 0.85f, h * 0.985f, w * 0.71f, h * 0.99f)
        lineTo(w * 0.38f, h * 0.56f)
        close()
    }
    drawPath(lowerLeg, brush = yellowBackLegBrush(palette, pt(50f, 49f), pt(84f, 100f)))

    val bowlRibbon = Path().apply {
        moveTo(w * 0.32f, h * 0.00f)
        lineTo(w * 0.68f, h * 0.00f)
        cubicTo(w * 0.90f, h * 0.00f, w * 0.98f, h * 0.11f, w * 0.98f, h * 0.28f)
        cubicTo(w * 0.98f, h * 0.46f, w * 0.88f, h * 0.57f, w * 0.65f, h * 0.57f)
        lineTo(w * 0.32f, h * 0.57f)
        lineTo(w * 0.32f, h * 0.41f)
        lineTo(w * 0.61f, h * 0.41f)
        cubicTo(w * 0.70f, h * 0.41f, w * 0.74f, h * 0.36f, w * 0.74f, h * 0.28f)
        cubicTo(w * 0.74f, h * 0.20f, w * 0.70f, h * 0.16f, w * 0.61f, h * 0.16f)
        lineTo(w * 0.32f, h * 0.16f)
        close()
    }
    drawPath(bowlRibbon, brush = yellowRibbonBrush(palette, pt(32f, 56f), pt(94f, 4f)))

    val bowlFoldCrease = Path().apply {
        moveTo(w * 0.32f, h * 0.00f)
        lineTo(w * 0.44f, h * 0.00f)
        lineTo(w * 0.44f, h * 0.57f)
        lineTo(w * 0.32f, h * 0.57f)
        close()
    }
    drawPath(bowlFoldCrease, brush = yellowFoldCreaseBrush(palette, pt(32f, 28f), pt(44f, 28f)))

    val leftPillar = Path().apply {
        moveTo(w * 0.02f, h * 0.00f)
        lineTo(w * 0.34f, h * 0.00f)
        lineTo(w * 0.34f, h * 0.99f)
        quadraticTo(w * 0.18f, h * 0.985f, w * 0.02f, h * 1.00f)
        close()
    }
    drawPath(leftPillar, brush = yellowPrimaryBrush(palette, pt(2f, 0f), pt(34f, 100f)))
}

// =============================================================================
// 2. FOLDED-RIBBON 'A'
// =============================================================================
private fun DrawScope.drawFoldedYellowA(palette: com.example.ui.theme.KrasAccentPalette) {
    val w = size.width
    val h = size.height

    val crossbar = Path().apply {
        moveTo(w * 0.22f, h * 0.62f)
        lineTo(w * 0.78f, h * 0.62f)
        lineTo(w * 0.82f, h * 0.77f)
        lineTo(w * 0.18f, h * 0.77f)
        close()
    }
    drawPath(crossbar, brush = yellowBackLegBrush(palette, pt(22f, 69f), pt(78f, 69f)))

    val rightLeg = Path().apply {
        moveTo(w * 0.44f, h * 0.00f)
        lineTo(w * 0.66f, h * 0.00f)
        lineTo(w * 0.98f, h * 1.00f)
        quadraticTo(w * 0.86f, h * 0.985f, w * 0.73f, h * 0.99f)
        lineTo(w * 0.48f, h * 0.18f)
        close()
    }
    drawPath(rightLeg, brush = yellowBackLegBrush(palette, pt(52f, 6f), pt(86f, 98f)))

    val apexCrease = Path().apply {
        moveTo(w * 0.48f, h * 0.00f)
        lineTo(w * 0.64f, h * 0.00f)
        lineTo(w * 0.72f, h * 0.26f)
        lineTo(w * 0.52f, h * 0.30f)
        close()
    }
    drawPath(apexCrease, brush = yellowFoldCreaseBrush(palette, pt(50f, 16f), pt(68f, 18f)))

    val leftLeg = Path().apply {
        moveTo(w * 0.35f, h * 0.00f)
        lineTo(w * 0.58f, h * 0.00f)
        lineTo(w * 0.28f, h * 0.99f)
        quadraticTo(w * 0.15f, h * 0.985f, w * 0.02f, h * 1.00f)
        close()
    }
    drawPath(leftLeg, brush = yellowPrimaryBrush(palette, pt(46f, 0f), pt(14f, 100f)))
}

// =============================================================================
// 3. FOLDED-RIBBON 'S'
// =============================================================================
private fun DrawScope.drawFoldedYellowS(palette: com.example.ui.theme.KrasAccentPalette) {
    val w = size.width
    val h = size.height

    val topBar = Path().apply {
        moveTo(w * 0.04f, h * 0.00f)
        lineTo(w * 0.96f, h * 0.00f)
        lineTo(w * 0.96f, h * 0.16f)
        lineTo(w * 0.34f, h * 0.16f)
        lineTo(w * 0.34f, h * 0.39f)
        lineTo(w * 0.04f, h * 0.44f)
        close()
    }
    drawPath(topBar, brush = yellowPrimaryBrush(palette, pt(4f, 0f), pt(96f, 20f)))

    val bottomBar = Path().apply {
        moveTo(w * 0.66f, h * 0.56f)
        lineTo(w * 0.96f, h * 0.52f)
        lineTo(w * 0.96f, h * 1.00f)
        quadraticTo(w * 0.50f, h * 0.982f, w * 0.04f, h * 1.00f)
        lineTo(w * 0.04f, h * 0.84f)
        lineTo(w * 0.66f, h * 0.84f)
        close()
    }
    drawPath(bottomBar, brush = yellowBackLegBrush(palette, pt(80f, 54f), pt(12f, 96f)))

    val centerFold = Path().apply {
        moveTo(w * 0.04f, h * 0.38f)
        lineTo(w * 0.96f, h * 0.48f)
        lineTo(w * 0.96f, h * 0.64f)
        lineTo(w * 0.04f, h * 0.54f)
        close()
    }
    drawPath(centerFold, brush = yellowRibbonBrush(palette, pt(4f, 44f), pt(96f, 58f)))

    val upperCrease = Path().apply {
        moveTo(w * 0.04f, h * 0.34f)
        lineTo(w * 0.34f, h * 0.37f)
        lineTo(w * 0.34f, h * 0.45f)
        lineTo(w * 0.04f, h * 0.42f)
        close()
    }
    drawPath(upperCrease, brush = yellowFoldCreaseBrush(palette, pt(18f, 42f), pt(18f, 34f)))

    val lowerCrease = Path().apply {
        moveTo(w * 0.66f, h * 0.58f)
        lineTo(w * 0.96f, h * 0.62f)
        lineTo(w * 0.96f, h * 0.72f)
        lineTo(w * 0.66f, h * 0.68f)
        close()
    }
    drawPath(lowerCrease, brush = yellowFoldCreaseBrush(palette, pt(80f, 60f), pt(80f, 72f)))
}

// =============================================================================
// 4. FOLDED-RIBBON 'T'
// =============================================================================
private fun DrawScope.drawFoldedYellowT(palette: com.example.ui.theme.KrasAccentPalette) {
    val w = size.width
    val h = size.height

    val stem = Path().apply {
        moveTo(w * 0.33f, h * 0.14f)
        lineTo(w * 0.67f, h * 0.14f)
        lineTo(w * 0.67f, h * 0.99f)
        quadraticTo(w * 0.50f, h * 0.984f, w * 0.33f, h * 1.00f)
        close()
    }
    drawPath(stem, brush = yellowBackLegBrush(palette, pt(50f, 16f), pt(50f, 100f)))

    val underBarCrease = Path().apply {
        moveTo(w * 0.33f, h * 0.17f)
        lineTo(w * 0.67f, h * 0.17f)
        lineTo(w * 0.67f, h * 0.31f)
        lineTo(w * 0.33f, h * 0.31f)
        close()
    }
    drawPath(underBarCrease, brush = yellowFoldCreaseBrush(palette, pt(50f, 17f), pt(50f, 31f)))

    val topBar = Path().apply {
        moveTo(w * 0.02f, h * 0.00f)
        lineTo(w * 0.98f, h * 0.00f)
        lineTo(w * 0.98f, h * 0.17f)
        lineTo(w * 0.02f, h * 0.17f)
        close()
    }
    drawPath(topBar, brush = yellowPrimaryBrush(palette, pt(2f, 0f), pt(98f, 17f)))
}

// =============================================================================
// 5. FOLDED-RIBBON 'V'
// =============================================================================
private fun DrawScope.drawFoldedYellowV(palette: com.example.ui.theme.KrasAccentPalette) {
    val w = size.width
    val h = size.height

    val rightRibbon = Path().apply {
        moveTo(w * 0.70f, h * 0.00f)
        lineTo(w * 0.98f, h * 0.00f)
        lineTo(w * 0.62f, h * 0.99f)
        lineTo(w * 0.42f, h * 0.99f)
        close()
    }
    drawPath(rightRibbon, brush = yellowBackLegBrush(palette, pt(50f, 96f), pt(88f, 0f)))

    val vertexCrease = Path().apply {
        moveTo(w * 0.46f, h * 0.74f)
        lineTo(w * 0.66f, h * 0.56f)
        lineTo(w * 0.62f, h * 0.99f)
        lineTo(w * 0.44f, h * 0.99f)
        close()
    }
    drawPath(vertexCrease, brush = yellowFoldCreaseBrush(palette, pt(48f, 82f), pt(64f, 68f)))

    val leftRibbon = Path().apply {
        moveTo(w * 0.02f, h * 0.00f)
        lineTo(w * 0.30f, h * 0.00f)
        lineTo(w * 0.60f, h * 0.99f)
        quadraticTo(w * 0.50f, h * 0.985f, w * 0.38f, h * 1.00f)
        close()
    }
    drawPath(leftRibbon, brush = yellowPrimaryBrush(palette, pt(14f, 0f), pt(50f, 100f)))
}

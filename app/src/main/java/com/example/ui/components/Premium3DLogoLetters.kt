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
import androidx.compose.ui.unit.Dp

/**
 * KRAS TV — Unified Bright Yellow 3D Folded-Ribbon Letterforms (R, A, S, T, V).
 *
 * Crafted to match the exact geometry, tall condensed proportions, bright cinema yellow-gold
 * gradient (#FFE600 -> #FFD400 -> #F4BA00), subtle concave cinema bottom arch, and warm amber
 * ribbon fold crease shadows (#AA854E00 -> #3CC28200) of the KRAS TV launcher icon letter 'K'.
 *
 * Zero crimson/red colors and zero dark obsidian pillars: every letter of "KRAS TV" looks cut
 * from the exact same folded luminous yellow ribbon.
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
            when (char.uppercaseChar()) {
                'R' -> drawFoldedYellowR()
                'A' -> drawFoldedYellowA()
                'S' -> drawFoldedYellowS()
                'T' -> drawFoldedYellowT()
                'V' -> drawFoldedYellowV()
            }
        }
    }
}

// =============================================================================
// SHARED BRIGHT YELLOW FOLDED-RIBBON PALETTE (Matches ic_kras_k.xml 1:1)
// =============================================================================

private fun DrawScope.pt(x: Float, y: Float): Offset =
    Offset(size.width * (x / 100f), size.height * (y / 100f))

/** Bright luminous primary vertical/foreground yellow ribbon matching K's left pillar. */
private fun DrawScope.yellowPrimaryBrush(start: Offset, end: Offset): Brush =
    Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFFFFE600),
            0.52f to Color(0xFFFFD400),
            0.86f to Color(0xFFFFC900),
            1.00f to Color(0xFFF4BA00)
        ),
        start = start,
        end = end
    )

/** Secondary swept diagonal ribbon gradient matching K's upper-right ribbon. */
private fun DrawScope.yellowRibbonBrush(start: Offset, end: Offset): Brush =
    Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFFC98900),
            0.22f to Color(0xFFEEB600),
            0.50f to Color(0xFFFFD400),
            1.00f to Color(0xFFFFE600)
        ),
        start = start,
        end = end
    )

/** Tucked rear leg gradient matching K's lower-right diagonal leg. */
private fun DrawScope.yellowBackLegBrush(start: Offset, end: Offset): Brush =
    Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFFA66B00),
            0.26f to Color(0xFFD69700),
            0.56f to Color(0xFFFFD000),
            1.00f to Color(0xFFFFE400)
        ),
        start = start,
        end = end
    )

/** Warm golden-amber fold crease shadow cast where ribbons overlap. */
private fun DrawScope.yellowFoldCreaseBrush(start: Offset, end: Offset): Brush =
    Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color(0xAA854E00),
            0.55f to Color(0x3CC28200),
            1.00f to Color(0x00FFD000)
        ),
        start = start,
        end = end
    )

// =============================================================================
// 1. FOLDED-RIBBON BRIGHT YELLOW 'R'
// =============================================================================
private fun DrawScope.drawFoldedYellowR() {
    val w = size.width
    val h = size.height

    // 1. Lower-right diagonal leg (behind bowl, subtle concave bottom arch)
    val lowerLeg = Path().apply {
        moveTo(w * 0.42f, h * 0.49f)
        lineTo(w * 0.68f, h * 0.49f)
        lineTo(w * 0.98f, h * 1.00f)
        quadraticTo(w * 0.85f, h * 0.985f, w * 0.71f, h * 0.99f)
        lineTo(w * 0.38f, h * 0.56f)
        close()
    }
    drawPath(lowerLeg, brush = yellowBackLegBrush(pt(50f, 49f), pt(84f, 100f)))

    // 2. Folded upper bowl ribbon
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
    drawPath(bowlRibbon, brush = yellowRibbonBrush(pt(32f, 56f), pt(94f, 4f)))

    // Warm fold crease along the stem junction of the bowl
    val bowlFoldCrease = Path().apply {
        moveTo(w * 0.32f, h * 0.00f)
        lineTo(w * 0.44f, h * 0.00f)
        lineTo(w * 0.44f, h * 0.57f)
        lineTo(w * 0.32f, h * 0.57f)
        close()
    }
    drawPath(bowlFoldCrease, brush = yellowFoldCreaseBrush(pt(32f, 28f), pt(44f, 28f)))

    // 3. Left vertical pillar (bright luminous yellow with subtle cinema bottom arch)
    val leftPillar = Path().apply {
        moveTo(w * 0.02f, h * 0.00f)
        lineTo(w * 0.34f, h * 0.00f)
        lineTo(w * 0.34f, h * 0.99f)
        quadraticTo(w * 0.18f, h * 0.985f, w * 0.02f, h * 1.00f)
        close()
    }
    drawPath(leftPillar, brush = yellowPrimaryBrush(pt(2f, 0f), pt(34f, 100f)))
}

// =============================================================================
// 2. FOLDED-RIBBON BRIGHT YELLOW 'A'
// =============================================================================
private fun DrawScope.drawFoldedYellowA() {
    val w = size.width
    val h = size.height

    // 1. Horizontal crossbar (tucked behind legs with fold shadows)
    val crossbar = Path().apply {
        moveTo(w * 0.22f, h * 0.62f)
        lineTo(w * 0.78f, h * 0.62f)
        lineTo(w * 0.82f, h * 0.77f)
        lineTo(w * 0.18f, h * 0.77f)
        close()
    }
    drawPath(crossbar, brush = yellowBackLegBrush(pt(22f, 69f), pt(78f, 69f)))

    // 2. Right diagonal leg (behind left leg at apex)
    val rightLeg = Path().apply {
        moveTo(w * 0.44f, h * 0.00f)
        lineTo(w * 0.66f, h * 0.00f)
        lineTo(w * 0.98f, h * 1.00f)
        quadraticTo(w * 0.86f, h * 0.985f, w * 0.73f, h * 0.99f)
        lineTo(w * 0.48f, h * 0.18f)
        close()
    }
    drawPath(rightLeg, brush = yellowBackLegBrush(pt(52f, 6f), pt(86f, 98f)))

    // Warm fold crease near apex on right leg
    val apexCrease = Path().apply {
        moveTo(w * 0.48f, h * 0.00f)
        lineTo(w * 0.64f, h * 0.00f)
        lineTo(w * 0.72f, h * 0.26f)
        lineTo(w * 0.52f, h * 0.30f)
        close()
    }
    drawPath(apexCrease, brush = yellowFoldCreaseBrush(pt(50f, 16f), pt(68f, 18f)))

    // 3. Foreground left diagonal ribbon (bright luminous yellow)
    val leftLeg = Path().apply {
        moveTo(w * 0.35f, h * 0.00f)
        lineTo(w * 0.58f, h * 0.00f)
        lineTo(w * 0.28f, h * 0.99f)
        quadraticTo(w * 0.15f, h * 0.985f, w * 0.02f, h * 1.00f)
        close()
    }
    drawPath(leftLeg, brush = yellowPrimaryBrush(pt(46f, 0f), pt(14f, 100f)))
}

// =============================================================================
// 3. FOLDED-RIBBON BRIGHT YELLOW 'S'
// =============================================================================
private fun DrawScope.drawFoldedYellowS() {
    val w = size.width
    val h = size.height

    // 1. Upper-left & top hook ribbon
    val topBar = Path().apply {
        moveTo(w * 0.04f, h * 0.00f)
        lineTo(w * 0.96f, h * 0.00f)
        lineTo(w * 0.96f, h * 0.16f)
        lineTo(w * 0.34f, h * 0.16f)
        lineTo(w * 0.34f, h * 0.39f)
        lineTo(w * 0.04f, h * 0.44f)
        close()
    }
    drawPath(topBar, brush = yellowPrimaryBrush(pt(4f, 0f), pt(96f, 20f)))

    // 2. Lower-right & bottom base ribbon (with subtle cinema bottom arch)
    val bottomBar = Path().apply {
        moveTo(w * 0.66f, h * 0.56f)
        lineTo(w * 0.96f, h * 0.52f)
        lineTo(w * 0.96f, h * 1.00f)
        quadraticTo(w * 0.50f, h * 0.982f, w * 0.04f, h * 1.00f)
        lineTo(w * 0.04f, h * 0.84f)
        lineTo(w * 0.66f, h * 0.84f)
        close()
    }
    drawPath(bottomBar, brush = yellowBackLegBrush(pt(80f, 54f), pt(12f, 96f)))

    // 3. Foreground diagonal folded center ribbon bridging left-to-right cleanly
    val centerFold = Path().apply {
        moveTo(w * 0.04f, h * 0.38f)
        lineTo(w * 0.96f, h * 0.48f)
        lineTo(w * 0.96f, h * 0.64f)
        lineTo(w * 0.04f, h * 0.54f)
        close()
    }
    drawPath(centerFold, brush = yellowRibbonBrush(pt(4f, 44f), pt(96f, 58f)))

    // Subtle fold crease shadows on top & bottom junctions
    val upperCrease = Path().apply {
        moveTo(w * 0.04f, h * 0.34f)
        lineTo(w * 0.34f, h * 0.37f)
        lineTo(w * 0.34f, h * 0.45f)
        lineTo(w * 0.04f, h * 0.42f)
        close()
    }
    drawPath(upperCrease, brush = yellowFoldCreaseBrush(pt(18f, 42f), pt(18f, 34f)))

    val lowerCrease = Path().apply {
        moveTo(w * 0.66f, h * 0.58f)
        lineTo(w * 0.96f, h * 0.62f)
        lineTo(w * 0.96f, h * 0.72f)
        lineTo(w * 0.66f, h * 0.68f)
        close()
    }
    drawPath(lowerCrease, brush = yellowFoldCreaseBrush(pt(80f, 60f), pt(80f, 72f)))
}

// =============================================================================
// 4. FOLDED-RIBBON BRIGHT YELLOW 'T'
// =============================================================================
private fun DrawScope.drawFoldedYellowT() {
    val w = size.width
    val h = size.height

    // 1. Center vertical yellow pillar (subtle concave bottom arch)
    val stem = Path().apply {
        moveTo(w * 0.33f, h * 0.14f)
        lineTo(w * 0.67f, h * 0.14f)
        lineTo(w * 0.67f, h * 0.99f)
        quadraticTo(w * 0.50f, h * 0.984f, w * 0.33f, h * 1.00f)
        close()
    }
    drawPath(stem, brush = yellowBackLegBrush(pt(50f, 16f), pt(50f, 100f)))

    // Warm fold crease directly under overhanging top ribbon
    val underBarCrease = Path().apply {
        moveTo(w * 0.33f, h * 0.17f)
        lineTo(w * 0.67f, h * 0.17f)
        lineTo(w * 0.67f, h * 0.31f)
        lineTo(w * 0.33f, h * 0.31f)
        close()
    }
    drawPath(underBarCrease, brush = yellowFoldCreaseBrush(pt(50f, 17f), pt(50f, 31f)))

    // 2. Foreground bold flat horizontal top ribbon
    val topBar = Path().apply {
        moveTo(w * 0.02f, h * 0.00f)
        lineTo(w * 0.98f, h * 0.00f)
        lineTo(w * 0.98f, h * 0.17f)
        lineTo(w * 0.02f, h * 0.17f)
        close()
    }
    drawPath(topBar, brush = yellowPrimaryBrush(pt(2f, 0f), pt(98f, 17f)))
}

// =============================================================================
// 5. FOLDED-RIBBON BRIGHT YELLOW 'V'
// =============================================================================
private fun DrawScope.drawFoldedYellowV() {
    val w = size.width
    val h = size.height

    // 1. Right diagonal ribbon (tucked behind left ribbon at bottom vertex)
    val rightRibbon = Path().apply {
        moveTo(w * 0.70f, h * 0.00f)
        lineTo(w * 0.98f, h * 0.00f)
        lineTo(w * 0.62f, h * 0.99f)
        lineTo(w * 0.42f, h * 0.99f)
        close()
    }
    drawPath(rightRibbon, brush = yellowBackLegBrush(pt(50f, 96f), pt(88f, 0f)))

    // Warm fold crease shadow along bottom-right ribbon junction
    val vertexCrease = Path().apply {
        moveTo(w * 0.46f, h * 0.74f)
        lineTo(w * 0.66f, h * 0.56f)
        lineTo(w * 0.62f, h * 0.99f)
        lineTo(w * 0.44f, h * 0.99f)
        close()
    }
    drawPath(vertexCrease, brush = yellowFoldCreaseBrush(pt(48f, 82f), pt(64f, 68f)))

    // 2. Foreground left diagonal ribbon (bright luminous yellow)
    val leftRibbon = Path().apply {
        moveTo(w * 0.02f, h * 0.00f)
        lineTo(w * 0.30f, h * 0.00f)
        lineTo(w * 0.60f, h * 0.99f)
        quadraticTo(w * 0.50f, h * 0.985f, w * 0.38f, h * 1.00f)
        close()
    }
    drawPath(leftRibbon, brush = yellowPrimaryBrush(pt(14f, 0f), pt(50f, 100f)))
}

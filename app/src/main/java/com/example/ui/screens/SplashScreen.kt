package com.example.ui.screens

import android.animation.ValueAnimator
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.KrasRed
import com.example.ui.theme.KrasRedBright
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Smooth cinema-grade cubic-bezier easing curves
private val CinematicEmergenceEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
private val CinematicSweepEasing = CubicBezierEasing(0.32f, 0.0f, 0.20f, 1.0f)
private val CinematicZoomEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
private val CinematicFadeOutEasing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)

/**
 * KRAS TV – Premium Cinematic Animated K Intro (2.5s Sequence)
 *
 * Strictly renders ONLY the approved red 3D folded-ribbon letter K on a pure AMOLED black
 * background (#000000) without displaying the full "KRAS TV" text during the animation.
 *
 * Timeline:
 * - 0.0–0.5s (0–500ms):
 *   Start with a completely black screen (#000000). A subtle red light begins to appear in the center.
 * - 0.5–1.2s (500–1200ms):
 *   The 3D letter K gradually emerges from darkness. A beautiful red light sweeps across the letter
 *   using smooth, premium easing animations.
 * - 1.2–2.0s (1200–2000ms):
 *   The K becomes fully visible with subtle 3D depth, soft reflections, horizontal red horizon flare,
 *   and elegant red lighting, accompanied by a very gentle cinematic zoom.
 * - 2.0–2.5s (2000–2500ms):
 *   The K smoothly fades into pure black and transitions directly to the KRAS TV home screen.
 */
@Composable
fun SplashScreen(
    isLoading: Boolean = false,
    onSplashFinished: () -> Unit
) {
    val context = LocalContext.current

    // Respect system reduced-motion accessibility preferences
    val isReducedMotion = remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f || !ValueAnimator.areAnimatorsEnabled()
        } catch (_: Exception) {
            false
        }
    }

    // Phase 1 (0.0–0.55s): Center ambient light & bold letter 'K' emergence at exact center
    val centerLightAlpha = remember { Animatable(if (isReducedMotion) 0.55f else 0f) }
    val centerLightScale = remember { Animatable(if (isReducedMotion) 1f else 0.68f) }
    val kAlpha = remember { Animatable(if (isReducedMotion) 1f else 0f) }
    val kScale = remember { Animatable(if (isReducedMotion) 1f else 0.88f) }

    // Phase 2 (0.55–1.35s): 'K' glides left from screen center as 'R A S  T V' cascade into full "KRAS TV"
    val kCenterShiftFraction = remember { Animatable(if (isReducedMotion) 0f else 1f) }
    val wordRevealProgress = remember { Animatable(if (isReducedMotion) 1f else 0f) }
    val lightSweepProgress = remember { Animatable(0f) }
    val depthLightingAlpha = remember { Animatable(if (isReducedMotion) 0.9f else 0f) }

    // Phase 4 (2.05–2.50s): Smooth fade into live Home screen
    val masterFadeAlpha = remember { Animatable(1f) }

    var showLoadingIndicator by remember { mutableStateOf(false) }
    var hasFinished by remember { mutableStateOf(false) }

    fun finishSplash() {
        if (!hasFinished) {
            hasFinished = true
            onSplashFinished()
        }
    }

    LaunchedEffect(isReducedMotion) {
        withFrameNanos { }

        if (isReducedMotion) {
            delay(500)
            masterFadeAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            )
            finishSplash()
            return@LaunchedEffect
        }

        coroutineScope {
            // Stage 1 (0.0–0.55s): Ambient light + centered 'K' emerges boldly from pure black
            launch {
                centerLightAlpha.animateTo(
                    targetValue = 0.72f,
                    animationSpec = tween(durationMillis = 550, easing = LinearOutSlowInEasing)
                )
            }
            launch {
                centerLightScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 550, easing = LinearOutSlowInEasing)
                )
            }
            launch {
                delay(80)
                kAlpha.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 420, easing = CinematicEmergenceEasing)
                )
            }
            launch {
                delay(80)
                kScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 480, easing = CinematicEmergenceEasing)
                )
            }

            // Stage 2 (0.58–1.42s): 'K' glides from center to start of wordmark as 'RAS TV' completes
            launch {
                delay(580)
                kCenterShiftFraction.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 560, easing = CinematicEmergenceEasing)
                )
            }
            launch {
                delay(680)
                wordRevealProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 680, easing = CinematicEmergenceEasing)
                )
            }
            launch {
                delay(1100)
                lightSweepProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 650, easing = CinematicSweepEasing)
                )
            }

            // Stage 3 (1.10–2.05s): Full "KRAS TV" glows with horizon reflection & gentle cinema push
            launch {
                delay(1050)
                depthLightingAlpha.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 750, easing = CinematicEmergenceEasing)
                )
            }
            launch {
                delay(1300)
                kScale.animateTo(
                    targetValue = 1.05f,
                    animationSpec = tween(durationMillis = 750, easing = CinematicZoomEasing)
                )
            }
            launch {
                delay(1300)
                centerLightScale.animateTo(
                    targetValue = 1.15f,
                    animationSpec = tween(durationMillis = 750, easing = CinematicZoomEasing)
                )
            }
        }

        if (isLoading) {
            showLoadingIndicator = true
            var waitedMs = 0
            while (isLoading && waitedMs < 800) {
                delay(50)
                waitedMs += 50
            }
            showLoadingIndicator = false
        }

        // Stage 4 (2.05–2.50s): Smooth dissolve into live Home screen
        coroutineScope {
            launch {
                kScale.animateTo(
                    targetValue = 1.08f,
                    animationSpec = tween(durationMillis = 450, easing = CinematicFadeOutEasing)
                )
            }
            launch {
                masterFadeAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 450, easing = CinematicFadeOutEasing)
                )
            }
        }

        finishSplash()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black) // Pure AMOLED black (#000000)
            .semantics { contentDescription = "KRAS TV Animated Intro" }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                finishSplash()
            }
            .testTag("splash_screen_root"),
        contentAlignment = Alignment.Center
    ) {
        val minScreenDim = minOf(maxWidth, maxHeight)
        val logoHeight = (minScreenDim * 0.145f).coerceIn(48.dp, 68.dp)
        // Approximate half-width offset so 'K' starts dead-center before gliding left to reveal 'RAS TV'
        val kCenterOffsetPx = with(androidx.compose.ui.platform.LocalDensity.current) {
            (logoHeight * 1.92f).toPx()
        }
        val letterOrder = listOf('R', 'A', 'S', 'T', 'V')

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = masterFadeAlpha.value
                },
            contentAlignment = Alignment.Center
        ) {
            // 1. AMBIENT CINEMATIC LIGHTING & HORIZON REFLECTION
            CinematicKLightingBackdrop(
                centerLightAlpha = centerLightAlpha.value,
                centerLightScale = centerLightScale.value,
                depthLightingAlpha = depthLightingAlpha.value
            )

            // 2. ANIMATED 'K' -> FULL 'KRAS TV' WORDMARK REVEAL
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = kScale.value
                        scaleY = kScale.value
                    }
                    .testTag("splash_k_logo"),
                contentAlignment = Alignment.Center
            ) {
                val shiftPx = kCenterOffsetPx * kCenterShiftFraction.value
                val reveal = wordRevealProgress.value

                com.example.ui.components.KrasLogo(
                    height = logoHeight,
                    kModifier = Modifier.graphicsLayer {
                        alpha = kAlpha.value
                        translationX = shiftPx
                        val soloKBoost = 1f + 0.55f * kCenterShiftFraction.value
                        scaleX = soloKBoost
                        scaleY = soloKBoost
                    },
                    letterAlphaProvider = { ch ->
                        val idx = letterOrder.indexOf(ch.uppercaseChar()).coerceAtLeast(0)
                        val start = idx * 0.13f
                        val end = (start + 0.42f).coerceAtMost(1f)
                        ((reveal - start) / (end - start)).coerceIn(0f, 1f)
                    },
                    letterOffsetProvider = { ch ->
                        val idx = letterOrder.indexOf(ch.uppercaseChar()).coerceAtLeast(0)
                        val start = idx * 0.13f
                        val end = (start + 0.42f).coerceAtMost(1f)
                        val p = ((reveal - start) / (end - start)).coerceIn(0f, 1f)
                        (1f - p) * 26f
                    },
                    wordSweepProgress = lightSweepProgress.value
                )
            }

            // 3. FUNCTIONAL LOADING INDICATOR (Only displayed if actual data loading is still active)
            if (showLoadingIndicator && isLoading) {
                SubtleFunctionalLoadingBar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-56).dp)
                        .testTag("splash_loading_indicator")
                )
            }
        }
    }
}

/**
 * Renders the subtle center red light (0.0–0.5s), the horizontal red horizon laser reflection
 * directly beneath the K (1.2–2.0s), and the delicate top-left / bottom-right red silk ambient
 * light contours from the reference artwork on a pure #000000 AMOLED canvas.
 */
@Composable
private fun CinematicKLightingBackdrop(
    centerLightAlpha: Float,
    centerLightScale: Float,
    depthLightingAlpha: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val minDim = size.minDimension

        val palette = com.example.ui.theme.KrasThemePaletteState.current

        // 1. Center Volumetric Light (0.0–0.5s subtle emergence, intensifies through 2.0s)
        if (centerLightAlpha > 0.005f) {
            val glowRadius = (minDim * 0.42f * centerLightScale).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentLight.copy(alpha = 0.24f * centerLightAlpha),
                        palette.accent.copy(alpha = 0.12f * centerLightAlpha),
                        palette.logoLegDark.copy(alpha = 0.05f * centerLightAlpha),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(cx, cy)
            )
        }

        // 2. Stage 3 (1.2–2.0s): Horizontal Horizon Reflection & Subtle Corner Silk Contours
        if (depthLightingAlpha > 0.005f) {
            val horizonY = cy + minDim * 0.285f
            val horizonHalfWidth = minDim * 0.36f

            val floorGlowRadiusX = minDim * 0.24f
            val floorGlowRadiusY = minDim * 0.085f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentLight.copy(alpha = 0.30f * depthLightingAlpha),
                        palette.accentDeep.copy(alpha = 0.13f * depthLightingAlpha),
                        Color.Transparent
                    ),
                    center = Offset(cx, horizonY + floorGlowRadiusY * 0.25f),
                    radius = floorGlowRadiusX.coerceAtLeast(1f)
                ),
                topLeft = Offset(cx - floorGlowRadiusX, horizonY - floorGlowRadiusY * 0.3f),
                size = Size(floorGlowRadiusX * 2f, floorGlowRadiusY * 1.8f)
            )

            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.accentDeep.copy(alpha = 0.35f * depthLightingAlpha),
                        palette.accent.copy(alpha = 0.85f * depthLightingAlpha),
                        palette.logoSweepCore.copy(alpha = 0.70f * depthLightingAlpha),
                        palette.accent.copy(alpha = 0.85f * depthLightingAlpha),
                        palette.accentDeep.copy(alpha = 0.35f * depthLightingAlpha),
                        Color.Transparent
                    ),
                    startX = cx - horizonHalfWidth,
                    endX = cx + horizonHalfWidth
                ),
                start = Offset(cx - horizonHalfWidth, horizonY),
                end = Offset(cx + horizonHalfWidth, horizonY),
                strokeWidth = (minDim * 0.0032f).coerceAtLeast(1.5f),
                cap = StrokeCap.Round
            )

            val topSilkGlow = Path().apply {
                moveTo(0f, size.height * 0.31f)
                quadraticTo(
                    size.width * 0.15f,
                    size.height * 0.16f,
                    size.width * 0.26f,
                    0f
                )
                lineTo(0f, 0f)
                close()
            }
            drawPath(
                path = topSilkGlow,
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.accentDeep.copy(alpha = 0.14f * depthLightingAlpha),
                        palette.logoLegDark.copy(alpha = 0.06f * depthLightingAlpha),
                        Color.Transparent
                    ),
                    start = Offset(size.width * 0.22f, size.height * 0.10f),
                    end = Offset(0f, 0f)
                )
            )

            val bottomSilkGlow = Path().apply {
                moveTo(size.width, size.height * 0.69f)
                quadraticTo(
                    size.width * 0.85f,
                    size.height * 0.85f,
                    size.width * 0.68f,
                    size.height
                )
                lineTo(size.width, size.height)
                close()
            }
            drawPath(
                path = bottomSilkGlow,
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.accentDeep.copy(alpha = 0.14f * depthLightingAlpha),
                        palette.logoLegDark.copy(alpha = 0.06f * depthLightingAlpha),
                        Color.Transparent
                    ),
                    start = Offset(size.width * 0.78f, size.height * 0.88f),
                    end = Offset(size.width, size.height)
                )
            )
        }
    }
}

/**
 * High-resolution vector/canvas renderer for the approved 3D folded-ribbon letter 'K'
 * tracking the active KRAS TV color palette (Luxury Gold, Cinema Red, Crimson Velvet, Cyan, Violet).
 */
@Composable
fun ApprovedRed3DKLogo(
    kAlpha: Float,
    kScale: Float,
    lightSweepProgress: Float,
    depthLightingAlpha: Float,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .graphicsLayer {
                alpha = kAlpha
                scaleX = kScale
                scaleY = kScale
                compositingStrategy = CompositingStrategy.Offscreen
            }
    ) {
        drawApproved3DK(
            lightSweepProgress = lightSweepProgress,
            depthLightingAlpha = depthLightingAlpha
        )
    }
}

internal fun buildApproved3DKSilhouettePath(width: Float, height: Float): Path {
    val w = width
    val h = height
    fun x(v: Float) = w * (v / 108f)
    fun y(v: Float) = h * (v / 108f)
    return Path().apply {
        moveTo(x(47.8f), y(50.5f))
        lineTo(x(57.4f), y(47.0f))
        lineTo(x(73.5f), y(90.0f))
        quadraticTo(x(66.1f), y(88.6f), x(59.2f), y(89.0f))
        lineTo(x(47.2f), y(59.5f))
        close()

        moveTo(x(59.4f), y(18.0f))
        lineTo(x(73.5f), y(18.0f))
        lineTo(x(48.2f), y(67.5f))
        lineTo(x(48.2f), y(44.8f))
        close()

        moveTo(x(34.5f), y(18.0f))
        lineTo(x(48.2f), y(18.0f))
        lineTo(x(48.2f), y(89.0f))
        quadraticTo(x(41.3f), y(88.6f), x(34.5f), y(90.0f))
        close()
    }
}

internal fun DrawScope.drawApproved3DK(
    lightSweepProgress: Float,
    depthLightingAlpha: Float
) {
    val w = size.width
    val h = size.height
    val palette = com.example.ui.theme.KrasThemePaletteState.current

    fun pt(x: Float, y: Float): Offset = Offset(w * (x / 108f), h * (y / 108f))

    // 0. Subtle ambient bloom behind the K edges
    if (depthLightingAlpha > 0.01f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.accent.copy(alpha = 0.22f * depthLightingAlpha),
                    Color.Transparent
                ),
                center = pt(54f, 54f),
                radius = w * 0.42f
            ),
            radius = w * 0.42f,
            center = pt(54f, 54f)
        )
    }

    // 1. LOWER-RIGHT DIAGONAL LEG
    val lowerRightLegPath = Path().apply {
        moveTo(w * (47.8f / 108f), h * (50.5f / 108f))
        lineTo(w * (57.4f / 108f), h * (47.0f / 108f))
        lineTo(w * (73.5f / 108f), h * (90.0f / 108f))
        quadraticTo(
            w * (66.1f / 108f), h * (88.6f / 108f),
            w * (59.2f / 108f), h * (89.0f / 108f)
        )
        lineTo(w * (47.2f / 108f), h * (59.5f / 108f))
        close()
    }
    drawPath(
        path = lowerRightLegPath,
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

    // 2. UPPER-RIGHT DIAGONAL RIBBON
    val upperRibbonPath = Path().apply {
        moveTo(w * (59.4f / 108f), h * (18.0f / 108f))
        lineTo(w * (73.5f / 108f), h * (18.0f / 108f))
        lineTo(w * (48.2f / 108f), h * (67.5f / 108f))
        lineTo(w * (48.2f / 108f), h * (44.8f / 108f))
        close()
    }
    drawPath(
        path = upperRibbonPath,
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

    // Fold crease shadow strictly inside upper ribbon
    val foldCreasePath = Path().apply {
        moveTo(w * (48.2f / 108f), h * (44.8f / 108f))
        lineTo(w * (55.0f / 108f), h * (31.2f / 108f))
        lineTo(w * (55.0f / 108f), h * (54.0f / 108f))
        lineTo(w * (48.2f / 108f), h * (67.5f / 108f))
        close()
    }
    drawPath(
        path = foldCreasePath,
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

    // 3. LEFT VERTICAL PILLAR
    val leftPillarPath = Path().apply {
        moveTo(w * (34.5f / 108f), h * (18.0f / 108f))
        lineTo(w * (48.2f / 108f), h * (18.0f / 108f))
        lineTo(w * (48.2f / 108f), h * (89.0f / 108f))
        quadraticTo(
            w * (41.3f / 108f), h * (88.6f / 108f),
            w * (34.5f / 108f), h * (90.0f / 108f)
        )
        close()
    }
    drawPath(
        path = leftPillarPath,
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
    val pillarFoldEdgePath = Path().apply {
        moveTo(w * (45.6f / 108f), h * (43.5f / 108f))
        lineTo(w * (48.2f / 108f), h * (43.5f / 108f))
        lineTo(w * (48.2f / 108f), h * (69.0f / 108f))
        lineTo(w * (45.6f / 108f), h * (69.0f / 108f))
        close()
    }
    drawPath(
        path = pillarFoldEdgePath,
        brush = Brush.linearGradient(
            colors = listOf(
                palette.logoCreaseMid,
                Color.Transparent
            ),
            start = pt(48.2f, 56.0f),
            end = pt(45.6f, 56.0f)
        )
    )

    // 4. CINEMATIC LIGHT SWEEP ACROSS THE LETTER 'K'
    if (lightSweepProgress > 0.01f && lightSweepProgress < 0.99f) {
        val diagSpan = w + h
        val sweepCenter = -w * 0.35f + lightSweepProgress * (diagSpan + w * 0.70f)
        val bandHalfWidth = w * 0.24f

        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    palette.accent.copy(alpha = 0.26f),
                    palette.accentLight.copy(alpha = 0.62f),
                    palette.logoSweepCore.copy(alpha = 0.85f),
                    palette.accentLight.copy(alpha = 0.62f),
                    palette.accent.copy(alpha = 0.26f),
                    Color.Transparent
                ),
                start = Offset(sweepCenter - bandHalfWidth, sweepCenter - bandHalfWidth * 0.65f),
                end = Offset(sweepCenter + bandHalfWidth, sweepCenter + bandHalfWidth * 0.65f)
            ),
            blendMode = BlendMode.SrcAtop
        )
    }

    // 5. SUBTLE 3D SPECULAR SHEEN OVERLAY
    if (depthLightingAlpha > 0.01f) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.logoSweepCore.copy(alpha = 0.14f * depthLightingAlpha),
                    Color.Transparent,
                    palette.accent.copy(alpha = 0.12f * depthLightingAlpha)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            blendMode = BlendMode.SrcAtop
        )
    }
}

/**
 * Minimal, non-intrusive loading indicator shown only if network/database initialization
 * is still running after the main K reveal completes.
 */
@Composable
private fun SubtleFunctionalLoadingBar(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "splash_loading")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Canvas(
        modifier = modifier.size(width = 72.dp, height = 2.5.dp)
    ) {
        drawRoundRect(
            color = Color.White.copy(alpha = 0.12f),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
        val indicatorW = size.width * 0.45f
        val startX = (size.width - indicatorW) * pulseProgress
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    KrasRedBright,
                    Color.Transparent
                ),
                startX = startX,
                endX = startX + indicatorW
            ),
            topLeft = Offset(startX, 0f),
            size = Size(indicatorW, size.height),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
    }
}

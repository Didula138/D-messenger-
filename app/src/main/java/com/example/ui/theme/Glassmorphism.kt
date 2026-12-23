package com.example.ui.theme

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Apple-inspired Liquid Glass Design System Palette tokens
 */
object LiquidGlassColors {
    // Light Mode Liquid Substrate
    val SubstrateLight1 = Color(0xFFE4F1FE) // Soft iridescent cyan-azure
    val SubstrateLight2 = Color(0xFFF2E8FF) // Ethereal lavender mist
    val SubstrateLight3 = Color(0xFFE0F7F2) // Luminous seafoam mint
    val SubstrateLight4 = Color(0xFFF6ECF9) // Pearlescent blossom

    // Dark Mode Liquid Substrate
    val SubstrateDark1 = Color(0xFF070D17) // Deep cosmic obsidian
    val SubstrateDark2 = Color(0xFF0C1A2A) // Midnight sapphire
    val SubstrateDark3 = Color(0xFF0A2022) // Abyssal emerald
    val SubstrateDark4 = Color(0xFF151026) // Twilight amethyst

    // Liquid Glass Tint & Specular Rims
    val GlassFrostLight = Color(0xFFFFFFFF)
    val GlassFrostDark = Color(0xFF13222E)
    val SpecularEdgeHighlight = Color(0xFFFFFFFF)
    val EmeraldGlassStart = Color(0xFF00A884)
    val EmeraldGlassEnd = Color(0xFF00C896)
    val CyanGlassStart = Color(0xFF007AFF)
    val CyanGlassEnd = Color(0xFF00C6FF)

    // Semantic Text Tokens on Liquid Glass
    val TextPrimaryLight = Color(0xFF0F172A)
    val TextSecondaryLight = Color(0xFF475569)
    val TextPrimaryDark = Color(0xFFF8FAFC)
    val TextSecondaryDark = Color(0xFFCBD5E1)
}

/**
 * High-performance Apple-inspired Liquid Background.
 * Renders a rich, multi-layered ambient atmospheric mesh with bioluminescent orbs
 * cached once per viewport size via drawWithCache (zero per-frame shader allocations,
 * ensuring locked 60/120 FPS performance on Honor/MagicOS and all Android GPUs).
 */
@Composable
fun LiquidBackground(
    isDarkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height

                val substrateBrush = Brush.linearGradient(
                    colors = if (isDarkTheme) {
                        listOf(
                            LiquidGlassColors.SubstrateDark1,
                            LiquidGlassColors.SubstrateDark2,
                            LiquidGlassColors.SubstrateDark3,
                            LiquidGlassColors.SubstrateDark4
                        )
                    } else {
                        listOf(
                            LiquidGlassColors.SubstrateLight1,
                            LiquidGlassColors.SubstrateLight2,
                            LiquidGlassColors.SubstrateLight3,
                            LiquidGlassColors.SubstrateLight4
                        )
                    },
                    start = Offset.Zero,
                    end = Offset(w, h)
                )

                val orb1Center = Offset(w * 0.84f, h * 0.14f)
                val orb1Radius = (w * 0.62f).coerceAtLeast(1f)
                val orb1Brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isDarkTheme) Color(0xFF00C2CB) else Color(0xFF38BDF8))
                            .copy(alpha = if (isDarkTheme) 0.25f else 0.26f),
                        Color.Transparent
                    ),
                    center = orb1Center,
                    radius = orb1Radius
                )

                val orb2Center = Offset(w * 0.12f, h * 0.48f)
                val orb2Radius = (w * 0.68f).coerceAtLeast(1f)
                val orb2Brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isDarkTheme) Color(0xFF059669) else Color(0xFF34D399))
                            .copy(alpha = if (isDarkTheme) 0.22f else 0.22f),
                        Color.Transparent
                    ),
                    center = orb2Center,
                    radius = orb2Radius
                )

                val orb3Center = Offset(w * 0.78f, h * 0.82f)
                val orb3Radius = (w * 0.70f).coerceAtLeast(1f)
                val orb3Brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isDarkTheme) Color(0xFF7C3AED) else Color(0xFFA78BFA))
                            .copy(alpha = if (isDarkTheme) 0.21f else 0.22f),
                        Color.Transparent
                    ),
                    center = orb3Center,
                    radius = orb3Radius
                )

                onDrawBehind {
                    drawRect(brush = substrateBrush)
                    drawCircle(brush = orb1Brush, radius = orb1Radius, center = orb1Center)
                    drawCircle(brush = orb2Brush, radius = orb2Radius, center = orb2Center)
                    drawCircle(brush = orb3Brush, radius = orb3Radius, center = orb3Center)
                }
            }
    ) {
        content()
    }
}

/**
 * Pre-cached Brushes to eliminate object allocations during composition & scrolling.
 */
object GlassBrushCache {
    val SpecularHighlightBrush = Brush.horizontalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0f),
            Color.White.copy(alpha = 0.65f),
            Color.White.copy(alpha = 0f)
        )
    )

    val DefaultGlassBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.72f),
            Color.White.copy(alpha = 0.16f),
            Color.White.copy(alpha = 0.44f)
        ),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    val DefaultGlassBackgroundBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.86f),
            Color.White.copy(alpha = 0.72f),
            Color.White.copy(alpha = 0.58f)
        ),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    val EmeraldGlassAccentBackground = Brush.linearGradient(
        colors = listOf(
            LiquidGlassColors.EmeraldGlassStart.copy(alpha = 0.94f),
            LiquidGlassColors.EmeraldGlassEnd.copy(alpha = 0.86f)
        ),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    val AccentBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.60f),
            Color.White.copy(alpha = 0.18f),
            Color.White.copy(alpha = 0.40f)
        ),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
}

/**
 * Apple-inspired Liquid Motion timing & Bezier curves.
 * Runs cleanly on GPU RenderNode properties (scale/alpha/translation) for locked 60/120 FPS smoothness
 * with zero spring-solver frame jitter on Honor / MagicOS devices.
 */
/**
 * Apple-inspired Liquid Motion timing & Bezier curves.
 * Runs cleanly on GPU RenderNode properties (scale/alpha/translation) for locked 60/120 FPS smoothness
 * with zero spring-solver frame jitter on Honor / MagicOS devices.
 */
object LiquidMotion {
    val FluidOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val SheetCurve = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val MicroEase = CubicBezierEasing(0.25f, 0.8f, 0.25f, 1f)

    fun <T> fluidTween(durationMillis: Int = 260): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = FluidOut)

    fun <T> sheetTween(durationMillis: Int = 300): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = SheetCurve)

    fun <T> fluidSpring(
        dampingRatio: Float = 0.88f,
        stiffness: Float = 420f
    ): SpringSpec<T> = spring(dampingRatio = dampingRatio, stiffness = stiffness)

    fun <T> jellySpring(): SpringSpec<T> =
        spring(dampingRatio = 0.78f, stiffness = 460f)
}

/**
 * Triggered one-shot Apple Liquid Glass light sheen sweep.
 * Caches its Brush inside drawWithCache and translates via GPU transform with zero per-frame allocations.
 * Skips initial startup composition so only real user interactions trigger the gleam.
 */
@Composable
fun Modifier.liquidSheenSweep(
    trigger: Any?,
    shape: Shape = CircleShape,
    durationMillis: Int = 460,
    sheenAlpha: Float = 0.30f
): Modifier {
    val progress = remember { Animatable(-0.6f) }
    var hasInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(trigger) {
        if (!hasInitialized) {
            hasInitialized = true
        } else if (trigger != false && trigger != null) {
            progress.snapTo(-0.55f)
            progress.animateTo(
                targetValue = 1.55f,
                animationSpec = tween(durationMillis = durationMillis, easing = LiquidMotion.FluidOut)
            )
        }
    }
    return this
        .clip(shape)
        .drawWithCache {
            val bandWidth = (size.width * 0.42f).coerceAtLeast(1f)
            val sheenBrush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = sheenAlpha),
                    Color.Transparent
                ),
                start = Offset.Zero,
                end = Offset(bandWidth, size.height)
            )
            onDrawWithContent {
                drawContent()
                val p = progress.value
                if (p > -0.50f && p < 1.50f) {
                    val shiftX = (size.width + bandWidth) * p - bandWidth
                    withTransform({ translate(left = shiftX) }) {
                        drawRect(
                            brush = sheenBrush,
                            size = androidx.compose.ui.geometry.Size(bandWidth, size.height)
                        )
                    }
                }
            }
        }
}

/**
 * Apple-style physical press feedback for interactive liquid glass cards & buttons.
 * Uses asymmetric press (70ms crisp push) and liquid rebound (190ms FluidOut) evaluated strictly in RenderNode graphicsLayer.
 */
@Composable
fun Modifier.liquidPress(
    pressedScale: Float = 0.968f,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = tween(
            durationMillis = if (isPressed) 70 else 190,
            easing = LiquidMotion.FluidOut
        ),
        label = "liquid_press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * Apple-style physical click modifier. Combines silky liquid rebound scaling with click handling.
 * Evaluates scale strictly in the RenderNode graphicsLayer lambda for 120 FPS smoothness.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Modifier.liquidClickable(
    pressedScale: Float = 0.968f,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = tween(
            durationMillis = if (isPressed && enabled) 70 else 190,
            easing = LiquidMotion.FluidOut
        ),
        label = "liquid_click_scale"
    )
    val clickMod = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onLongClick = onLongClick,
            onClick = onClick
        )
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
    }
    return this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .then(clickMod)
}

/**
 * Breathing glowing aura modifier for active online indicators, status alerts, or live badges.
 * Evaluates alpha and scale strictly in the drawBehind draw phase with zero recompositions.
 */
@Composable
fun Modifier.pulsingGlow(
    color: Color = Color(0xFF25D366)
): Modifier {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_glow")
    val pulseAlpha = infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val pulseScale = infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    return this.drawBehind {
        drawCircle(
            color = color.copy(alpha = pulseAlpha.value),
            radius = (size.minDimension / 2f) * pulseScale.value
        )
    }
}

/**
 * Authentic Apple Liquid Glass Modifier backed by drawWithCache.
 * Features:
 * - Zero allocations during scrolling (all Brushes & Outlines cached per size)
 * - Translucent diagonal frosted refraction fill (supports both light & dark glass tints)
 * - Curved top-edge glossy specular sheen simulating physical light-catch
 * - Precision diagonal specular rim + subtle inner luminous glow for crisp iOS 26 depth
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    alpha: Float = 0.72f,
    borderAlpha: Float = 0.40f,
    tint: Color = Color.White,
    specularHighlight: Boolean = true
): Modifier = this
    .clip(shape)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val isLightTint = tint == Color.White

        val bgBrush = Brush.linearGradient(
            colors = listOf(
                tint.copy(alpha = (alpha + 0.14f).coerceAtMost(0.95f)),
                tint.copy(alpha = alpha),
                tint.copy(alpha = (alpha - 0.12f).coerceAtLeast(0.08f))
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )

        val borderBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (borderAlpha * 1.65f).coerceAtMost(0.92f)),
                Color.White.copy(alpha = (borderAlpha * 0.25f)),
                Color(0xFF80F4E2).copy(alpha = (borderAlpha * 0.55f).coerceAtMost(0.55f)),
                Color.White.copy(alpha = (borderAlpha * 0.90f))
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )

        val topSheenBrush = if (specularHighlight) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isLightTint) 0.28f else 0.15f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = (size.height * 0.40f).coerceAtLeast(1f)
            )
        } else null

        val rimStrokeWidth = 1.dp.toPx()
        val hairlineColor = if (isLightTint) {
            Color(0xFF0F172A).copy(alpha = 0.06f)
        } else {
            Color.White.copy(alpha = 0.10f)
        }

        onDrawBehind {
            drawOutline(outline = outline, brush = bgBrush)
            if (topSheenBrush != null) {
                drawOutline(outline = outline, brush = topSheenBrush)
            }
            drawOutline(
                outline = outline,
                color = hairlineColor,
                style = Stroke(width = rimStrokeWidth * 1.5f)
            )
            drawOutline(
                outline = outline,
                brush = borderBrush,
                style = Stroke(width = rimStrokeWidth)
            )
        }
    }

/**
 * Tinted Apple Liquid Glass modifier for vibrant accents (buttons, active pills, outgoing bubbles).
 * Uses zero-saveLayer drawOutline inside drawWithCache for locked 60/120 FPS scrolling.
 */
fun Modifier.liquidGlassAccent(
    shape: Shape = RoundedCornerShape(24.dp),
    startColor: Color = LiquidGlassColors.EmeraldGlassStart,
    endColor: Color = LiquidGlassColors.EmeraldGlassEnd,
    alpha: Float = 0.90f,
    borderAlpha: Float = 0.50f
): Modifier = this
    .clip(shape)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)

        val bgBrush = Brush.linearGradient(
            colors = listOf(
                startColor.copy(alpha = alpha),
                endColor.copy(alpha = (alpha * 0.92f))
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )

        val borderBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (borderAlpha * 1.25f).coerceAtMost(0.90f)),
                Color.White.copy(alpha = borderAlpha * 0.25f),
                Color.White.copy(alpha = borderAlpha * 0.75f)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )

        val topSheenBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                Color.Transparent
            ),
            startY = 0f,
            endY = (size.height * 0.36f).coerceAtLeast(1f)
        )

        val rimStrokeWidth = 1.dp.toPx()

        onDrawBehind {
            drawOutline(outline = outline, brush = bgBrush)
            drawOutline(outline = outline, brush = topSheenBrush)
            drawOutline(
                outline = outline,
                brush = borderBrush,
                style = Stroke(width = rimStrokeWidth)
            )
        }
    }

/**
 * Capsule pill liquid glass modifier for floating navigation, search bars, and tags.
 */
fun Modifier.liquidGlassPill(
    alpha: Float = 0.78f,
    borderAlpha: Float = 0.45f,
    tint: Color = Color.White
): Modifier = this.liquidGlass(
    shape = CircleShape,
    alpha = alpha,
    borderAlpha = borderAlpha,
    tint = tint,
    specularHighlight = true
)

/**
 * High-performance glassmorphic modifier updated to use Apple Liquid Glass styling.
 * Preserves backwards compatibility with existing codebase callers while elevating visuals.
 */
fun Modifier.glassmorphism(
    shape: Shape = RoundedCornerShape(16.dp),
    alpha: Float = 0.72f,
    blurRadius: Dp = 16.dp,
    borderAlpha: Float = 0.40f
): Modifier = this.liquidGlass(
    shape = shape,
    alpha = alpha,
    borderAlpha = borderAlpha,
    tint = Color.White,
    specularHighlight = true
)

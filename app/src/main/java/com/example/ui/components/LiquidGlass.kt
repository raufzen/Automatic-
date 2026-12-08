package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AuroraBlue
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.GlassHighlightBottom
import com.example.ui.theme.GlassHighlightTop
import com.example.ui.theme.ObsidianBg

/**
 * Full-bleed animated iOS 27 Liquid Glass aurora backdrop.
 * Softly drifting refractive light orbs give translucent glass panels rich depth and refraction.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "liquid_aurora")
    val driftA by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftA"
    )
    val driftB by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftB"
    )

    val schemeBackground = MaterialTheme.colorScheme.background
    val isDarkBackdrop = (0.299f * schemeBackground.red +
        0.587f * schemeBackground.green +
        0.114f * schemeBackground.blue) < 0.5f

    Box(modifier = modifier.fillMaxSize().background(schemeBackground)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Deep midnight indigo gradient in dark mode; soft pearl gradient in light mode.
            drawRect(
                brush = Brush.verticalGradient(
                    colors = if (isDarkBackdrop) {
                        listOf(
                            Color(0xFF060B1A),
                            Color(0xFF040712),
                            Color(0xFF070D1D)
                        )
                    } else {
                        listOf(
                            Color(0xFFEAF2FF),
                            Color(0xFFF6F8FB),
                            Color(0xFFE8F6F1)
                        )
                    }
                )
            )

            // Orb 1: Luminous top-left cyan-sapphire prism
            val c1 = Offset(w * (0.12f + 0.16f * driftA), h * (0.10f + 0.08f * driftB))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuroraCyan.copy(alpha = 0.24f),
                        AuroraBlue.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = c1,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = c1
            )

            // Orb 2: Iridescent emerald glow mid-right
            val c2 = Offset(w * (0.88f - 0.14f * driftB), h * (0.42f + 0.10f * driftA))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuroraEmerald.copy(alpha = 0.19f),
                        AuroraCyan.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = c2,
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = c2
            )

            // Orb 3: Soft pearl-violet refraction bottom-left
            val c3 = Offset(w * (0.22f + 0.18f * driftB), h * (0.86f - 0.06f * driftA))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuroraViolet.copy(alpha = 0.22f),
                        AuroraBlue.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = c3,
                    radius = w * 0.70f
                ),
                radius = w * 0.70f,
                center = c3
            )
        }
        content()
    }
}

/**
 * Translucent iOS 27 Liquid Glass panel with multi-stop diagonal frosted tint,
 * top specular sheen, and iridescent rim-light refraction border.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    accentTint: Color? = null,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val schemeSurface = MaterialTheme.colorScheme.surface
    val isDarkSurface = (0.299f * schemeSurface.red +
        0.587f * schemeSurface.green +
        0.114f * schemeSurface.blue) < 0.5f
    val baseFillTop = if (elevated) {
        Color.White.copy(alpha = if (isDarkSurface) 0.17f else 0.55f)
    } else {
        Color.White.copy(alpha = if (isDarkSurface) 0.11f else 0.38f)
    }
    val baseFillMid = if (isDarkSurface) {
        Color(0xFF0E1830).copy(alpha = if (elevated) 0.62f else 0.56f)
    } else {
        Color.White.copy(alpha = if (elevated) 0.72f else 0.58f)
    }
    val baseFillBottom = (accentTint ?: AuroraCyan).copy(alpha = if (elevated) 0.14f else 0.08f)

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (isDarkSurface) GlassHighlightTop else Color(0xFF64748B).copy(alpha = 0.40f),
            if (isDarkSurface) Color.White.copy(alpha = 0.12f) else Color(0xFF94A3B8).copy(alpha = 0.22f),
            (accentTint ?: GlassHighlightBottom).copy(alpha = 0.42f)
        )
    )

    val fillBrush = Brush.linearGradient(
        colors = listOf(baseFillTop, baseFillMid, baseFillBottom)
    )

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush, shape)
            .drawBehind {
                // Specular top glass catchlight curve
                val r = cornerRadius.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.28f
                    ),
                    topLeft = Offset(1f, 1f),
                    size = Size((size.width - 2f).coerceAtLeast(0f), (size.height * 0.35f).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(r, r)
                )
            }
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickableModifier),
        content = content
    )
}

/**
 * Compact pill-shaped Liquid Glass lens for status chips, switches, and floating actions.
 */
@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    accent: Color = AuroraCyan,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val schemeSurface = MaterialTheme.colorScheme.surface
    val isDarkPill = (0.299f * schemeSurface.red +
        0.587f * schemeSurface.green +
        0.114f * schemeSurface.blue) < 0.5f
    val shape = RoundedCornerShape(50)
    val bgBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(
                accent.copy(alpha = 0.34f),
                accent.copy(alpha = 0.16f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = if (isDarkPill) {
                listOf(
                    Color.White.copy(alpha = 0.12f),
                    Color(0xFF0E172A).copy(alpha = 0.52f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.60f),
                    accent.copy(alpha = 0.10f)
                )
            }
        )
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (selected) accent.copy(alpha = 0.85f)
            else if (isDarkPill) Color.White.copy(alpha = 0.38f)
            else Color(0xFF64748B).copy(alpha = 0.35f),
            if (selected) Color.White.copy(alpha = 0.45f)
            else if (isDarkPill) Color.White.copy(alpha = 0.10f)
            else Color(0xFF94A3B8).copy(alpha = 0.20f)
        )
    )

    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush, shape)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickMod),
        content = content
    )
}

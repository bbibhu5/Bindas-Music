package com.bindasb.music.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated Monet-tinted liquid aurora backdrop.
 * Smoothly orbits luminous blurred orbs behind borderless glass cards.
 * Responds to active music playback with an energized breathing glow.
 */
@Composable
fun LiquidGlassBackdrop(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "liquid_aurora")

    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase"
    )

    val pulse by animateFloatAsState(
        targetValue = if (isPlaying) 1.12f else 0.94f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "playback_glow"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .blur(95.dp)
        ) {
            val w = size.width
            val h = size.height

            val orb1 = Offset(
                x = w * (0.24f + 0.16f * cos(phase)),
                y = h * (0.18f + 0.08f * sin(phase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.primary.copy(alpha = 0.46f), Color.Transparent),
                    center = orb1,
                    radius = w * 0.78f * pulse
                ),
                radius = w * 0.78f * pulse,
                center = orb1
            )

            val orb2 = Offset(
                x = w * (0.82f + 0.14f * sin(phase * 0.8f)),
                y = h * (0.44f + 0.12f * cos(phase * 0.8f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.tertiary.copy(alpha = 0.40f), Color.Transparent),
                    center = orb2,
                    radius = w * 0.68f * pulse
                ),
                radius = w * 0.68f * pulse,
                center = orb2
            )

            val orb3 = Offset(
                x = w * (0.36f + 0.18f * sin(phase + 1.4f)),
                y = h * (0.84f + 0.08f * cos(phase + 1.4f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.secondary.copy(alpha = 0.36f), Color.Transparent),
                    center = orb3,
                    radius = w * 0.72f * pulse
                ),
                radius = w * 0.72f * pulse,
                center = orb3
            )
        }

        content()
    }
}

/**
 * Borderless, zero-stroke Liquid Glass surface with spring-press micro-interaction
 * and soft top-left specular sheen.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    tintAlpha: Float = 0.22f,
    highlightAlpha: Float = 0.15f,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.972f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glass_press_scale"
    )

    val glassBrush = Brush.linearGradient(
        colors = listOf(
            colors.surfaceVariant.copy(alpha = (tintAlpha + highlightAlpha).coerceAtMost(0.65f)),
            colors.surface.copy(alpha = tintAlpha),
            colors.primaryContainer.copy(alpha = tintAlpha * 0.58f)
        )
    )

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(glassBrush)
            .then(clickMod)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Smooth animated equalizer bars for live playing state.
 */
@Composable
fun LiquidAudioBars(
    isPlaying: Boolean,
    color: Color = MaterialTheme.colorScheme.primary,
    barCount: Int = 4,
    maxHeight: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "audio_bars")
    val barHeights = List(barCount) { index ->
        transition.animateFloat(
            initialValue = 0.22f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 360 + index * 115,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar_$index"
        )
    }

    Row(
        modifier = modifier.height(maxHeight),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        barHeights.forEach { anim ->
            val fraction = if (isPlaying) anim.value else 0.24f
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(maxHeight * fraction)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

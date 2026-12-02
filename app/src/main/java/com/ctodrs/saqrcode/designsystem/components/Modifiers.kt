package com.ctodrs.saqrcode.designsystem.components
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.ctodrs.saqrcode.designsystem.theme.Motion
import com.ctodrs.saqrcode.designsystem.theme.Saqr

/** Gentle press-down scale used by every tappable surface; [role] / [onClickLabel] feed TalkBack. */
fun Modifier.pressable(
    enabled: Boolean = true,
    role: androidx.compose.ui.semantics.Role? = null,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val haptics = com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics()
    val s by animateFloatAsState(if (pressed) 0.96f else 1f, tween(Motion.fast, easing = Motion.standard), label = "press")
    this.scale(s).clickable(
        interactionSource = src, indication = androidx.compose.material3.ripple(), enabled = enabled,
        onClickLabel = onClickLabel, role = role,
        onClick = { haptics.perform(com.ctodrs.saqrcode.designsystem.theme.HapticKind.TICK); onClick() },
    )
}

/** Moving highlight used while content is streaming / loading. */
fun Modifier.shimmer(active: Boolean = true): Modifier = composed {
    if (!active) return@composed this
    val c = Saqr.colors
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "x")
    this.graphicsLayer(alpha = 0.99f).drawWithContent {
        drawContent()
        val w = size.width
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, c.text1.copy(alpha = if (c.isDark) 0.55f else 0.7f), Color.Transparent),
                start = Offset(w * x - w * 0.4f, 0f), end = Offset(w * x + w * 0.4f, size.height),
            ),
            blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop,
        )
    }
}

// ---------------------------------------------------------------- surfaces

fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

/**
 * v0.1.98 · The modern Saqr surface: the fill, a soft sheen from the top edge (light falling on glass)
 * and a hairline that is brighter on top than below. Used by cards, pills, glass buttons and sheets so
 * every screen shares one material.
 */
fun Modifier.saqrSurface(shape: androidx.compose.ui.graphics.Shape, fill: Color, border: Color?, sheen: Boolean = true): Modifier = composed {
    val c = Saqr.colors
    val top = if (c.isDark) Color.White.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.55f)
    this.then(androidx.compose.ui.Modifier.background(fill, shape))
        .then(if (sheen) androidx.compose.ui.Modifier.background(Brush.verticalGradient(0f to top, 0.45f to Color.Transparent), shape) else androidx.compose.ui.Modifier)
        .then(
            if (border == null) androidx.compose.ui.Modifier
            else androidx.compose.ui.Modifier.border(
                1.dp,
                Brush.verticalGradient(listOf(lerpTo(border, if (c.isDark) Color.White else Color.White, if (c.isDark) 0.10f else 0.35f), border.copy(alpha = border.alpha * 0.75f))),
                shape,
            ),
        )
}

private fun lerpTo(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

package com.ctodrs.saqrcode.designsystem.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.theme.Motion
import com.ctodrs.saqrcode.designsystem.theme.Saqr

/**
 * The soft Saqr mascot for the sky design: the falcon mark floating in a luminous rounded halo,
 * gently bobbing in place. This is Saqr's own falcon identity softened for the sky canvas, not a
 * copy of any reference character. The static brand [FalconMark] stays for the app icon contexts.
 */
@Composable
fun SaqrMascot(size: Dp = 120.dp, animate: Boolean = true) {
    val c = Saqr.colors
    val bob by if (animate) {
        val t = rememberInfiniteTransition(label = "mascot")
        t.animateFloat(-6f, 6f, infiniteRepeatable(tween(2400, easing = Motion.standard), RepeatMode.Reverse), label = "bob")
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0f) }
    }
    Box(Modifier.size(size).offset(y = bob.dp), contentAlignment = Alignment.Center) {
        // Soft halo behind the mark.
        Canvas(Modifier.size(size * 1.6f)) {
            drawCircle(Brush.radialGradient(listOf(Color(0x66BFE6FB), Color.Transparent)))
        }
        Box(
            Modifier.size(size * 0.72f).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFEAF6FF), Color(0xFFA8D8F5)))),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_saqr_mark), contentDescription = null, modifier = Modifier.size(size * 0.5f))
        }
        // Quiet accent glow under the mascot to ground it on the sky.
        Canvas(Modifier.size(size).align(Alignment.BottomCenter)) {
            drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.10f), Color.Transparent)))
        }
    }
}

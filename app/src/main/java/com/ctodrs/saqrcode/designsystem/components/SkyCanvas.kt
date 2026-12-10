package com.ctodrs.saqrcode.designsystem.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.ctodrs.saqrcode.designsystem.theme.Saqr

/**
 * «سماء» — the sky canvas behind the chat screen: a soft sky-blue gradient fading into the app
 * background with a deterministic field of twinkling stars. In dark themes the sky deepens to a
 * night blue so the same canvas works in every theme. Drawn entirely in Compose; no assets.
 */
@Composable
fun SkyCanvas(modifier: Modifier = Modifier, starSeed: Int = 20261210, starCount: Int = 42, animate: Boolean = true) {
    val c = Saqr.colors
    val (top, mid) = if (c.isDark) {
        Color(0xFF122B4E) to Color(0xFF0C1B33)
    } else {
        Color(0xFF8ED0F7) to Color(0xFFCBE9FC)
    }
    val stars = androidx.compose.runtime.remember(starSeed, starCount) { generateStars(starSeed, starCount) }
    val twinkle by if (animate) {
        val t = rememberInfiniteTransition(label = "sky")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "twinkle")
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0.5f) }
    }
    Box(modifier.background(Brush.verticalGradient(listOf(top, mid, c.bg)))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val starColor = if (c.isDark) Color(0xFFBFD9F2) else Color.White
            stars.forEach { s ->
                // Each star's alpha breathes around its own phase so the field shimmers.
                val a = 0.25f + 0.75f * kotlin.math.abs(s.phase - twinkle) .let { 1f - kotlin.math.min(1f, it * 2f) }
                drawCircle(starColor.copy(alpha = a), radius = s.radius, center = Offset(s.x * w, s.y * h))
            }
        }
    }
}

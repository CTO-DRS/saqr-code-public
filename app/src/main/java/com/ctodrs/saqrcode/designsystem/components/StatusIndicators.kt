package com.ctodrs.saqrcode.designsystem.components
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.designsystem.theme.Motion
import com.ctodrs.saqrcode.designsystem.theme.Saqr

enum class Status { RUNNING, OK, ERROR, PENDING }

/** ✓ green / ! red / spinner — drawn, so it stays crisp at any density. */
@Composable
fun StatusIcon(status: Status, size: Dp = 20.dp) {
    val c = Saqr.colors
    when (status) {
        Status.RUNNING -> Spinner(size - 2.dp, c.accent)
        Status.PENDING -> Canvas(Modifier.size(size)) {
            drawCircle(c.accent, radius = this.size.minDimension / 2f - 1.dp.toPx(), style = Stroke(1.6.dp.toPx()))
            drawCircle(c.accent, radius = 2.dp.toPx())
        }
        Status.OK -> Canvas(Modifier.size(size)) {
            drawCircle(c.success)
            val w = this.size.width
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.29f, w * 0.52f); lineTo(w * 0.44f, w * 0.66f); lineTo(w * 0.72f, w * 0.37f)
            }
            drawPath(p, if (c.isDark) Color(0xFF0B1A12) else Color.White,
                style = Stroke(w * 0.12f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
        Status.ERROR -> Canvas(Modifier.size(size)) {
            drawCircle(c.danger)
            val w = this.size.width
            val ink = if (c.isDark) Color(0xFF240B0C) else Color.White
            drawLine(ink, Offset(w / 2, w * 0.27f), Offset(w / 2, w * 0.56f), w * 0.12f, StrokeCap.Round)
            drawCircle(ink, w * 0.07f, Offset(w / 2, w * 0.72f))
        }
    }
}

@Composable
fun Spinner(size: Dp = 18.dp, color: Color = Saqr.colors.accent, stroke: Dp = 2.dp) {
    val t = rememberInfiniteTransition(label = "spin")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "a")
    Canvas(Modifier.size(size)) {
        drawCircle(color.copy(alpha = 0.18f), style = Stroke(stroke.toPx()))
        drawArc(color, a, 100f, false, style = Stroke(stroke.toPx(), cap = StrokeCap.Round))
    }
}

/** Thin progress line with rounded ends. */
@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, color: Color = Saqr.colors.accent, track: Color = Saqr.colors.surface3) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(Motion.slow, easing = Motion.emphasized), label = "p")
    Canvas(modifier.height(3.dp)) {
        val y = size.height / 2
        drawLine(track, Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
        if (f > 0f) {
            val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
            val start = if (rtl) size.width else 0f
            val end = if (rtl) size.width * (1 - f) else size.width * f
            drawLine(color, Offset(start, y), Offset(end, y), size.height, StrokeCap.Round)
        }
    }
}

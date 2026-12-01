package com.ctodrs.saqrcode.designsystem.components
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.ctodrs.saqrcode.designsystem.theme.Saqr

/** The falcon mark on its graphite tile with a soft gold glow. */
@Composable
fun FalconMark(size: Dp = 40.dp, glow: Boolean = false) {
    val c = Saqr.colors
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (glow) Canvas(Modifier.size(size * 2.2f)) {
            drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.22f), Color.Transparent)))
        }
        Box(
            Modifier.size(size).clip(RoundedCornerShape(size * 0.28f))
                .background(Brush.linearGradient(listOf(Color(0xFF1C2027), Color(0xFF0C0E11))))
                .border(1.dp, Color(0x333FC7B8), RoundedCornerShape(size * 0.28f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_saqr_mark), null, Modifier.size(size))
        }
    }
}

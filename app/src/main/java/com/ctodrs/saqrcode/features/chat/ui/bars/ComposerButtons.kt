package com.ctodrs.saqrcode.features.chat.ui.bars
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.Spinner
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.features.chat.presentation.VoiceUi

/** Mic: tap to dictate / stop, long-press to switch Arabic ↔ English. Shows the language it will use. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MicButton(v: VoiceUi, onTap: () -> Unit, onLongPress: () -> Unit) {
    val c = Saqr.colors
    val ring by animateFloatAsState(if (v.listening) 1f + 0.15f * v.level else 1f, tween(120), label = "ring")
    val desc = stringResource(if (v.listening) R.string.voice_stop else R.string.voice_start)
    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
        if (v.listening) Box(Modifier.size(42.dp).scale(ring).clip(CircleShape).background(c.accent.copy(alpha = 0.22f)))
        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .background(if (v.listening) c.accent else c.surface2)
                .border(1.dp, if (v.listening) c.accent else c.border, CircleShape)
                .combinedClickable(onClick = onTap, onLongClick = onLongPress, onClickLabel = desc),
            contentAlignment = Alignment.Center,
        ) {
            if (v.listening) Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(c.onAccent))
            else SIcon(Lucide.Mic, size = 19.dp, tint = if (v.available) c.text1 else c.text3, contentDescription = desc)
        }
        // tiny language badge (ع / EN) in the corner
        Box(Modifier.align(Alignment.BottomEnd).clip(CircleShape).background(c.surface1)
            .border(1.dp, c.accent.copy(alpha = 0.6f), CircleShape).padding(horizontal = 4.dp, vertical = 1.dp)) {
            Text(if (v.lang.startsWith("ar")) "ع" else "EN",
                style = Saqr.type.micro.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 11.sp), color = c.accentText, maxLines = 1)
        }
    }
}

@Composable
internal fun SendButton(running: Boolean, enabled: Boolean, onSend: () -> Unit, onStop: () -> Unit) {
    val c = Saqr.colors
    if (running) {
        Box(Modifier.minimumInteractiveComponentSize().size(42.dp).pressable(onClick = onStop), contentAlignment = Alignment.Center) {
            Spinner(42.dp, c.accent, 2.dp)
            Box(Modifier.size(34.dp).clip(CircleShape).background(c.surface3), contentAlignment = Alignment.Center) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(c.text1))
            }
        }
    } else {
        Box(
            Modifier.minimumInteractiveComponentSize().size(42.dp).pressable(enabled, onClick = onSend).clip(CircleShape)
                .background(if (enabled) Brush.verticalGradient(listOf(c.accent, Color(0xFF2BA596))) else SolidColor(c.surface3)),
            contentAlignment = Alignment.Center,
        ) { SIcon(Lucide.ArrowUp, size = 20.dp, tint = if (enabled) c.onAccent else c.text3, contentDescription = stringResource(R.string.send)) }
    }
}

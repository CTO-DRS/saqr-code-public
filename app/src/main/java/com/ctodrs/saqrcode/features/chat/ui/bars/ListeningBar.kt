package com.ctodrs.saqrcode.features.chat.ui.bars
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.VoiceUi

/** "Listening… (العربية)" with a level meter, above the composer while dictating. */
@Composable
internal fun ListeningBar(v: VoiceUi) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.md)
    val pulse by animateFloatAsState(v.level, tween(120), label = "lvl")
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Sp.md, vertical = Sp.xs).clip(shape).background(c.accentSoft)
            .border(1.dp, c.accent.copy(alpha = 0.35f), shape).padding(horizontal = Sp.md, vertical = Sp.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(c.danger))
        Spacer(Modifier.width(Sp.sm))
        Text(stringResource(R.string.voice_listening), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
        Spacer(Modifier.width(6.dp))
        Text("· " + stringResource(if (v.lang.startsWith("ar")) R.string.lang_ar else R.string.lang_en), style = Saqr.type.caption, color = c.text2, maxLines = 1)
        Spacer(Modifier.weight(1f))
        // five bars that follow the microphone level
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(0.45f, 0.8f, 1f, 0.7f, 0.4f).forEach { k ->
                Box(Modifier.width(3.dp).height((6 + 16 * (0.15f + 0.85f * pulse) * k).dp).clip(RoundedCornerShape(2.dp)).background(c.accent))
            }
        }
        Spacer(Modifier.width(Sp.sm))
        Text(stringResource(R.string.voice_tap_stop), style = Saqr.type.caption, color = c.text3, maxLines = 1)
    }
}

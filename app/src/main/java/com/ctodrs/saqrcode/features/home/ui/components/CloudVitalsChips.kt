package com.ctodrs.saqrcode.features.home.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.cloud.CloudVitals
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr

/**
 * v0.2.13 · the link chip: a quality dot and the round trip ("0.6 s"); TalkBack reads the quality in words.
 * v0.2.14: [ms] is the true phone → machine round trip when measured, and [proxyMs] (phone → proxy) is read out too.
 */
@Composable
fun CloudLinkChip(quality: CloudVitals.Quality, ms: Long?, modifier: Modifier = Modifier, onDark: Boolean = false, proxyMs: Long? = null) {
    val c = Saqr.colors
    val dot = when (quality) {
        CloudVitals.Quality.GOOD -> c.success; CloudVitals.Quality.FAIR -> c.warning
        CloudVitals.Quality.POOR -> c.danger; CloudVitals.Quality.OFFLINE -> c.text3
    }
    val words = stringResource(when (quality) {
        CloudVitals.Quality.GOOD -> R.string.cw_q_good; CloudVitals.Quality.FAIR -> R.string.cw_q_fair
        CloudVitals.Quality.POOR -> R.string.cw_q_poor; CloudVitals.Quality.OFFLINE -> R.string.cw_q_offline
    })
    val label = if (quality == CloudVitals.Quality.OFFLINE || ms == null) "—"
        else stringResource(R.string.cw_latency, "%.1f".format(java.util.Locale.ROOT, ms / 1000f))
    val proxyNote = proxyMs?.let { " · " + stringResource(R.string.cw_latency_proxy, "%.2f".format(java.util.Locale.ROOT, it / 1000f)) }.orEmpty()
    Row(
        modifier.clip(RoundedCornerShape(50)).background(if (onDark) Color.Black.copy(alpha = 0.55f) else c.surface2)
            .padding(horizontal = 8.dp, vertical = 4.dp).semantics { contentDescription = "$words · $label" + proxyNote },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (quality == CloudVitals.Quality.OFFLINE) SIcon(Lucide.WifiOff, size = 12.dp, tint = dot)
        else Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(5.dp))
        Text(label, style = Saqr.type.micro.copy(fontWeight = FontWeight.SemiBold), color = if (onDark) Color.White else c.text1, maxLines = 1)
    }
}

/** v0.2.13 · minutes left today; amber from 80 % used, red when used up. */
@Composable
fun CloudTimeChip(usage: CloudVitals.Usage, modifier: Modifier = Modifier) {
    val c = Saqr.colors
    val tint = when (usage.level) { CloudVitals.Level.OK -> c.text1; CloudVitals.Level.WARN -> c.warning; CloudVitals.Level.OUT -> c.danger }
    Row(
        modifier.clip(RoundedCornerShape(50)).background(if (usage.level == CloudVitals.Level.OK) c.surface2 else c.warningBg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(Lucide.Timer, size = 12.dp, tint = tint)
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.cw_left_min, usage.leftMin), style = Saqr.type.micro.copy(fontWeight = FontWeight.SemiBold), color = tint, maxLines = 1)
    }
}

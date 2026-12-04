package com.ctodrs.saqrcode.features.home.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.cloud.CloudReplay
import com.ctodrs.saqrcode.core.agent.cloud.CloudTransfer
import com.ctodrs.saqrcode.designsystem.components.SaqrSheet
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonSize
import com.ctodrs.saqrcode.designsystem.components.buttons.IconButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrIconButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/*
 * v0.2.14 · «إعادة الجلسة» (session replay): every session's changed pictures and Saqr's step captions, kept on
 * the phone only (core/agent/cloud/CloudReplay). Pick a session, scrub the timeline or press play; each picture shows
 * its time and what was happening. Storage cap choices (off · 20 · 40 · 100 MB), delete one session, clear all.
 */

/** Whether the replay sheet is open (hosted once in SaqrNavHost); opened from ⋮, the tools row or the start card. */
internal object ReplayBus { var open by mutableStateOf(false) }

@Composable
fun ReplaySheet() {
    if (!ReplayBus.open) return
    val c = Saqr.colors
    var version by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<CloudReplay.Session?>(null) }
    val store = remember { LiveWindows.replayStore() }
    val sessions by produceState(emptyList<CloudReplay.Session>(), version) { value = withContext(Dispatchers.IO) { runCatching { store.sessions() }.getOrDefault(emptyList()) } }
    SaqrSheet({ ReplayBus.open = false }) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
            if (picked != null) SaqrIconButton(Lucide.ChevronLeft, stringResource(R.string.replay_back), { picked = null }, variant = IconButtonVariant.Ghost, size = ButtonSize.Small)
            SIcon(Lucide.History, size = 18.dp, tint = c.accentText)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.replay_title), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, modifier = Modifier.weight(1f))
            SaqrIconButton(Lucide.X, stringResource(R.string.window_close), { ReplayBus.open = false }, variant = IconButtonVariant.Ghost, size = ButtonSize.Small)
        }
        val p = picked
        if (p != null) ReplayPlayer(store, p) { store.delete(p.id); picked = null; version++ }
        else ReplayList(store, sessions, onPick = { picked = it }, onChanged = { version++ })
    }
}

@Composable
private fun ReplayList(store: CloudReplay, sessions: List<CloudReplay.Session>, onPick: (CloudReplay.Session) -> Unit, onChanged: () -> Unit) {
    val c = Saqr.colors
    val fmt = remember { java.text.SimpleDateFormat("d MMM · HH:mm", java.util.Locale.getDefault()) }
    var confirmClear by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
        Text(stringResource(R.string.replay_sub), style = Saqr.type.caption, color = c.text2)
        if (sessions.isEmpty()) Text(stringResource(R.string.replay_empty), style = Saqr.type.caption, color = c.text3, modifier = Modifier.padding(vertical = Sp.md))
        else LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(sessions, key = { it.id }) { s ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).clickable { onPick(s) }.padding(horizontal = Sp.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SIcon(Lucide.Image, size = 18.dp, tint = c.accentText)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(fmt.format(java.util.Date(s.startedAt)) + " · " + replayName(s.resource), style = Saqr.type.bodySmall, color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.replay_meta, s.frames, ((s.endedAt - s.startedAt).coerceAtLeast(0) / 60_000).toInt(), CloudTransfer.human(s.bytes)), style = Saqr.type.micro, color = c.text3)
                    }
                    SIcon(Lucide.Play, size = 16.dp, tint = c.text2)
                }
            }
        }
        // storage cap and clear
        Text(stringResource(R.string.replay_cap, CloudTransfer.human(store.totalBytes())), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text2)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CloudReplay.CAP_CHOICES_MB.forEach { mb ->
                val on = LiveWindows.replayCapMb == mb
                Box(
                    Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(if (on) c.accentSoft else c.surface1)
                        .border(1.dp, if (on) c.accent else c.border, RoundedCornerShape(50)).clickable { LiveWindows.chooseReplayCap(mb) }.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(if (mb == 0) stringResource(R.string.replay_off) else "$mb MB", style = Saqr.type.caption, color = if (on) c.accentText else c.text1) }
            }
        }
        if (sessions.isNotEmpty()) Text(
            stringResource(if (confirmClear) R.string.replay_clear_sure else R.string.replay_clear), style = Saqr.type.caption, color = c.danger,
            modifier = Modifier.clip(RoundedCornerShape(50)).clickable {
                if (confirmClear) { store.clear(); confirmClear = false; onChanged() } else confirmClear = true
            }.padding(horizontal = 12.dp, vertical = 10.dp),
        )
        Text(stringResource(R.string.replay_privacy), style = Saqr.type.micro, color = c.text3)
    }
}

@Composable
private fun replayName(resource: String): String = if (resource == com.ctodrs.saqrcode.service.MyComputer.NAME) stringResource(R.string.my_computer) else resource

/** The timeline: the picture, its time and caption, a scrubber and play / pause. */
@Composable
private fun ReplayPlayer(store: CloudReplay, s: CloudReplay.Session, onDelete: () -> Unit) {
    val c = Saqr.colors
    val shots by produceState(emptyList<CloudReplay.Shot>(), s.id) { value = withContext(Dispatchers.IO) { store.shots(s.id) } }
    var pos by remember(s.id) { mutableFloatStateOf(0f) }
    var playing by remember(s.id) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val shot = store.at(shots, pos)
    val bmp: ImageBitmap? by produceState<ImageBitmap?>(null, shot?.file) {
        value = shot?.file?.let { f -> withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull() } }
    }
    LaunchedEffect(playing, shots.size) {
        if (!playing || shots.size < 2) return@LaunchedEffect
        val step = 1f / (shots.size - 1)
        while (playing) {
            delay(700)
            if (pos >= 1f) { playing = false; break }
            pos = (pos + step).coerceAtMost(1f)
        }
    }
    val fmt = remember { java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()) }
    Column(verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(12.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
            bmp?.let { Image(it, stringResource(R.string.replay_title), contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
        }
        if (shot != null) {
            Text(fmt.format(java.util.Date(shot.at)) + if (shot.caption.isNotBlank()) " · " + shot.caption else "",
                style = Saqr.type.caption, color = c.text1, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SaqrIconButton(if (playing) Lucide.Pause else Lucide.Play, stringResource(if (playing) R.string.replay_pause else R.string.replay_play),
                { if (!playing && pos >= 1f) pos = 0f; playing = !playing }, variant = IconButtonVariant.Ghost)
            Slider(
                value = pos, onValueChange = { playing = false; pos = it }, modifier = Modifier.weight(1f),
                steps = (shots.size - 2).coerceIn(0, 200),
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
            )
        }
        Text(stringResource(R.string.replay_count, (shot?.let { shots.indexOf(it) } ?: -1) + 1, shots.size), style = Saqr.type.micro, color = c.text3)
        Text(
            stringResource(if (confirmDelete) R.string.replay_delete_sure else R.string.replay_delete), style = Saqr.type.caption, color = c.danger,
            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { if (confirmDelete) onDelete() else confirmDelete = true }.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

package com.ctodrs.saqrcode.features.git.ui.dialogs
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** v0.1.22: resolve each conflict hunk with Mine / Theirs / Both, then write and stage the file. */
@Composable
fun ConflictDialog(path: String, text: String, onDismiss: () -> Unit, onApply: (String) -> Unit) {
    val c = Saqr.colors
    val segments = remember(text) { com.ctodrs.saqrcode.services.git.ConflictResolver.parse(text) }
    val hunks = remember(segments) { com.ctodrs.saqrcode.services.git.ConflictResolver.hunks(segments) }
    val choices = remember(text) { androidx.compose.runtime.mutableStateListOf<com.ctodrs.saqrcode.services.git.ConflictResolver.Choice?>().apply { repeat(hunks.size) { add(null) } } }
    val ready = choices.none { it == null }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.GitMerge, size = 24.dp, tint = c.accentText) },
        title = { Text(path.substringAfterLast('/'), style = Saqr.type.title2, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    SaqrButton(stringResource(R.string.conflict_all_mine), { for (i in choices.indices) choices[i] = com.ctodrs.saqrcode.services.git.ConflictResolver.Choice.OURS }, variant = ButtonVariant.Text)
                    SaqrButton(stringResource(R.string.conflict_all_theirs), { for (i in choices.indices) choices[i] = com.ctodrs.saqrcode.services.git.ConflictResolver.Choice.THEIRS }, variant = ButtonVariant.Text)
                }
                hunks.forEachIndexed { i, h ->
                    val shape = RoundedCornerShape(Radius.md)
                    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, c.border, shape).padding(Sp.md), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                        Text(stringResource(R.string.conflict_hunk, (i + 1).toString(), hunks.size.toString()), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text2)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(h.ours.take(8).joinToString("\n").ifEmpty { " " }, style = Saqr.type.monoMicro, color = c.diffAdd,
                                modifier = Modifier.fillMaxWidth().background(c.diffAddBg).padding(6.dp))
                            Text(h.theirs.take(8).joinToString("\n").ifEmpty { " " }, style = Saqr.type.monoMicro, color = c.diffDel,
                                modifier = Modifier.fillMaxWidth().background(c.diffDelBg).padding(6.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                com.ctodrs.saqrcode.services.git.ConflictResolver.Choice.OURS to R.string.conflict_mine,
                                com.ctodrs.saqrcode.services.git.ConflictResolver.Choice.THEIRS to R.string.conflict_theirs,
                                com.ctodrs.saqrcode.services.git.ConflictResolver.Choice.BOTH to R.string.conflict_both,
                            ).forEach { (ch, label) ->
                                val on = choices[i] == ch
                                Box(
                                    Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(Radius.sm))
                                        .background(if (on) c.accent else c.surface3)
                                        .clickable(onClickLabel = stringResource(label), role = androidx.compose.ui.semantics.Role.RadioButton) { choices[i] = ch },
                                    contentAlignment = Alignment.Center,
                                ) { Text(stringResource(label), style = Saqr.type.label, color = if (on) c.onAccent else c.text1) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = ready, onClick = {
                com.ctodrs.saqrcode.services.git.ConflictResolver.resolve(segments, choices.toList())?.let(onApply)
            }) { Text(stringResource(R.string.conflict_apply), color = if (ready) c.accentText else c.text3) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}

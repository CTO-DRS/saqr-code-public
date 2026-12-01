package com.ctodrs.saqrcode.features.git.ui.dialogs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.DiffChip
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.git.domain.UnifiedDiff

/** Full-screen unified-diff viewer with old/new line numbers. */
@Composable
fun DiffViewerDialog(title: String, diff: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DiffViewerContent(title, diff, onDismiss)
    }
}

@Composable
fun DiffViewerContent(title: String, diff: String, onClose: () -> Unit) {
    val c = Saqr.colors
    val lines = remember(diff) { UnifiedDiff.parse(diff) }
    val (add, del) = remember(diff) { com.ctodrs.saqrcode.services.git.GitService.diffStats(diff) }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(Sp.md), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.minimumInteractiveComponentSize().size(40.dp).clip(CircleShape).background(c.surface2).clickable(role = Role.Button, onClick = onClose), contentAlignment = Alignment.Center) {
                SIcon(Lucide.X, size = 18.dp, tint = c.text1, contentDescription = stringResource(R.string.close))
            }
            Spacer(Modifier.width(Sp.md))
            FileTypeIcon(title.substringAfterLast('/'), 20.dp)
            Spacer(Modifier.width(Sp.sm))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(title, style = Saqr.type.mono.copy(fontWeight = FontWeight.Medium), color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
            }
            DiffChip(add, del)
        }
        if (lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.git_no_diff), style = Saqr.type.bodySmall, color = c.text3) }
            return@Column
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            SelectionContainer {
                LazyColumn(Modifier.fillMaxSize().background(c.codeBg)) {
                    items(lines.size) { i -> DiffLineRow(lines[i]) }
                }
            }
        }
    }
}

@Composable
internal fun DiffLineRow(l: UnifiedDiff.Line) {
    val c = Saqr.colors
    val numW: Dp = 34.dp
    when (l.kind) {
        UnifiedDiff.Kind.FILE -> Row(Modifier.fillMaxWidth().background(c.surface2).padding(horizontal = Sp.md, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            FileTypeIcon(l.text.substringAfterLast('/'), 16.dp); Spacer(Modifier.width(Sp.sm))
            Text(l.text, style = Saqr.type.monoSmall.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        UnifiedDiff.Kind.HUNK -> Text(l.text, Modifier.fillMaxWidth().background(c.info.copy(alpha = 0.08f)).padding(horizontal = Sp.md, vertical = 3.dp),
            style = Saqr.type.monoMicro, color = c.info, maxLines = 1)
        UnifiedDiff.Kind.META -> {}
        else -> {
            val (bg, fg, sign) = when (l.kind) {
                UnifiedDiff.Kind.ADD -> Triple(c.diffAddBg, c.diffAdd, "+")
                UnifiedDiff.Kind.DEL -> Triple(c.diffDelBg, c.diffDel, "−")
                else -> Triple(Color.Transparent, c.text3, " ")
            }
            Row(Modifier.fillMaxWidth().background(bg).horizontalScroll(rememberScrollState())) {
                Text(l.oldNo?.toString() ?: "", Modifier.width(numW).padding(end = 4.dp), style = Saqr.type.monoMicro.copy(textAlign = androidx.compose.ui.text.style.TextAlign.End), color = c.text3.copy(alpha = 0.7f))
                Text(l.newNo?.toString() ?: "", Modifier.width(numW).padding(end = 4.dp), style = Saqr.type.monoMicro.copy(textAlign = androidx.compose.ui.text.style.TextAlign.End), color = c.text3.copy(alpha = 0.7f))
                Text(sign, Modifier.width(14.dp), style = Saqr.type.monoSmall, color = fg)
                Text(l.text, style = Saqr.type.monoSmall, color = if (l.kind == UnifiedDiff.Kind.CONTEXT) c.text2 else c.text1, softWrap = false,
                    modifier = Modifier.padding(end = Sp.lg))
            }
        }
    }
}

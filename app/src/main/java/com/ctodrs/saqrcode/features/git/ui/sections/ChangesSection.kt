package com.ctodrs.saqrcode.features.git.ui.sections

import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.Chip
import com.ctodrs.saqrcode.designsystem.components.DiffChip
import com.ctodrs.saqrcode.designsystem.components.EmptyState
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.Spinner
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.components.latinDigits
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.git.presentation.ForgeHost
import com.ctodrs.saqrcode.features.git.presentation.GitActions
import com.ctodrs.saqrcode.features.git.presentation.GitTab
import com.ctodrs.saqrcode.features.git.presentation.GitToast
import com.ctodrs.saqrcode.features.git.presentation.GitUiState
import com.ctodrs.saqrcode.features.git.ui.components.PrsList
import com.ctodrs.saqrcode.features.git.ui.dialogs.ConflictDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.DiffViewerDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.PrDetailDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.PrMergeDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.PublishDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.PullRequestDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.RemoteDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.TextPromptDialog
import com.ctodrs.saqrcode.features.ide.presentation.Pane
import com.ctodrs.saqrcode.features.ide.presentation.Workspace
import com.ctodrs.saqrcode.services.git.ChangeKind
import com.ctodrs.saqrcode.services.git.GitBranch
import com.ctodrs.saqrcode.services.git.GitCommitInfo
import com.ctodrs.saqrcode.services.git.GitFileStatus
import com.ctodrs.saqrcode.services.git.GitStatus
import com.ctodrs.saqrcode.services.git.PrInfo
import com.ctodrs.saqrcode.shared.util.toast
import kotlinx.coroutines.launch

// ------------------------------------------------------------------ changes
@Composable
internal fun ChangesList(state: GitUiState, a: GitActions) {
    val c = Saqr.colors
    val s = state.status
    var message by remember { mutableStateOf("") }
    var amend by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        if (s.merging || s.conflicts.isNotEmpty()) ConflictBanner(s, a)
        if (s.clean && !s.merging) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyState(stringResource(R.string.git_clean_title), stringResource(R.string.git_clean_body), icon = Lucide.CheckCheck)
            }
        } else LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = Sp.sm)) {
            val staged = s.staged
            val unstaged = s.files.filter { it.isUnstaged || it.conflict }
            if (staged.isNotEmpty()) {
                item("hs") { SectionHeader(stringResource(R.string.git_staged), staged.size, stringResource(R.string.git_unstage_all), a.onUnstageAll) }
                items(staged, key = { "s:" + it.path }) { f -> FileRow(f, staged = true, a) }
            }
            if (unstaged.isNotEmpty()) {
                item("hu") { SectionHeader(stringResource(R.string.git_changes), unstaged.size, stringResource(R.string.git_stage_all), a.onStageAll) }
                items(unstaged, key = { "u:" + it.path }) { f -> FileRow(f, staged = false, a) }
            }
            item("gi") {
                Row(Modifier.fillMaxWidth().padding(top = Sp.sm), horizontalArrangement = Arrangement.End) {
                    SaqrButton(".gitignore", a.onEditGitignore, icon = Lucide.Filter, tint = c.text2, variant = ButtonVariant.Text)
                }
            }
        }
        CommitBox(
            message, { message = it }, amend, { amend = it }, s,
            onCommit = { push -> a.onCommit(message, amend, push); message = ""; amend = false },
            identity = state.identity, busy = state.busy != null, canPush = state.remotes.isNotEmpty(),
        )
    }
}
@Composable
private fun ConflictBanner(s: GitStatus, a: GitActions) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.md)
    Row(
        Modifier.fillMaxWidth().padding(bottom = Sp.sm).clip(shape).background(c.danger.copy(alpha = 0.08f)).border(1.dp, c.danger.copy(alpha = 0.4f), shape).padding(Sp.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(Lucide.GitMerge, size = 20.dp, tint = c.danger)
        Spacer(Modifier.width(Sp.md))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.git_conflicts_title, s.conflicts.size.toString()), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
            Text(stringResource(R.string.git_conflicts_body), style = Saqr.type.caption, color = c.text2)
        }
        if (s.merging) SaqrButton(stringResource(R.string.git_abort_merge), a.onAbortMerge, tint = c.danger, variant = ButtonVariant.Text)
    }
}
@Composable
private fun SectionHeader(title: String, n: Int, action: String, onAction: () -> Unit) {
    val c = Saqr.colors
    Row(Modifier.fillMaxWidth().padding(top = Sp.sm, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text2)
        Spacer(Modifier.width(6.dp))
        Box(Modifier.clip(CircleShape).background(c.surface3).padding(horizontal = 7.dp, vertical = 1.dp)) {
            Text(n.toString(), style = Saqr.type.monoMicro, color = c.text2)
        }
        Spacer(Modifier.weight(1f))
        SaqrButton(action, onAction, variant = ButtonVariant.Text)
    }
}
@Composable
fun KindBadge(kind: ChangeKind) {
    val c = Saqr.colors
    val (letter, color) = when (kind) {
        ChangeKind.ADDED -> "A" to c.success
        ChangeKind.UNTRACKED -> "U" to c.success
        ChangeKind.MODIFIED -> "M" to c.accentText
        ChangeKind.DELETED -> "D" to c.danger
        ChangeKind.CONFLICT -> "C" to c.danger
    }
    Box(Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        Text(letter, style = Saqr.type.monoMicro.copy(fontWeight = FontWeight.Bold), color = color)
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(f: GitFileStatus, staged: Boolean, a: GitActions) {
    val c = Saqr.colors
    var menu by remember { mutableStateOf(false) }
    val kind = if (f.conflict) ChangeKind.CONFLICT else if (staged) f.staged ?: ChangeKind.MODIFIED else f.unstaged ?: ChangeKind.MODIFIED
    val name = f.path.substringAfterLast('/')
    val parent = f.path.substringBeforeLast('/', "")
    Box {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(Radius.sm))
                    .combinedClickable(onClick = { if (f.conflict) a.onResolveConflict(f) else a.onOpenDiff(f) }, onLongClick = { menu = true }).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FileTypeIcon(name, 20.dp)
                Spacer(Modifier.width(Sp.md))
                Column(Modifier.weight(1f)) {
                    Text(name, style = Saqr.type.mono.copy(fontWeight = FontWeight.Medium), color = if (kind == ChangeKind.DELETED) c.text2 else c.text1,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (parent.isNotEmpty()) Text(parent, style = Saqr.type.monoMicro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(Sp.sm))
                DiffChip(f.added.takeIf { it > 0 }, f.removed.takeIf { it > 0 })
                Spacer(Modifier.width(Sp.sm))
                KindBadge(kind)
                Spacer(Modifier.width(Sp.xs))
                Box(Modifier.minimumInteractiveComponentSize().size(36.dp).clip(CircleShape).clickable(role = Role.Checkbox) { a.onToggle(f) }, contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(if (staged) c.accent else Color.Transparent)
                            .border(1.5.dp, if (staged) c.accent else c.borderStrong, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (staged) SIcon(Lucide.Check, size = 13.dp, tint = c.onAccent, contentDescription = stringResource(R.string.git_unstage))
                        else SIcon(Lucide.Plus, size = 13.dp, tint = c.text3, contentDescription = stringResource(R.string.git_stage))
                    }
                }
            }
        }
        DropdownMenu(menu, { menu = false }, Modifier.background(c.surface2)) {
            DropdownMenuItem(text = { Text(stringResource(R.string.git_view_diff), color = c.text1) }, leadingIcon = { SIcon(Lucide.FileDiff, size = 16.dp) },
                onClick = { menu = false; a.onOpenDiff(f) })
            DropdownMenuItem(text = { Text(stringResource(if (staged) R.string.git_unstage else R.string.git_stage), color = c.text1) },
                leadingIcon = { SIcon(if (staged) Lucide.Minus else Lucide.Plus, size = 16.dp) }, onClick = { menu = false; a.onToggle(f) })
            if (!staged) DropdownMenuItem(text = { Text(stringResource(R.string.git_discard), color = c.danger) }, leadingIcon = { SIcon(Lucide.Undo2, size = 16.dp, tint = c.danger) },
                onClick = { menu = false; a.onDiscard(f.path) })
        }
    }
}
@Composable
private fun CommitBox(
    message: String, onMessage: (String) -> Unit, amend: Boolean, onAmend: (Boolean) -> Unit, s: GitStatus,
    onCommit: (push: Boolean) -> Unit, identity: String, busy: Boolean, canPush: Boolean,
) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.lg)
    val count = if (s.staged.isNotEmpty()) s.staged.size else s.files.count { !it.conflict }
    val can = message.isNotBlank() && !busy && s.conflicts.isEmpty() && (count > 0 || amend || s.merging)
    Column(
        Modifier.fillMaxWidth().padding(bottom = Sp.sm).navigationBarsPadding().clip(shape).background(c.surface1).border(1.dp, c.border, shape).padding(Sp.md),
        verticalArrangement = Arrangement.spacedBy(Sp.sm),
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(Radius.sm)).background(c.surface3.copy(alpha = 0.6f))
            .border(1.dp, c.border, RoundedCornerShape(Radius.sm)).padding(horizontal = Sp.md, vertical = 10.dp)) {
            BasicTextField(
                message, onMessage, Modifier.fillMaxWidth(), textStyle = Saqr.type.body.copy(color = c.text1, textDirection = TextDirection.Content),
                cursorBrush = SolidColor(c.accent), maxLines = 5,
                decorationBox = { inner -> Box { if (message.isEmpty()) Text(stringResource(R.string.git_commit_hint), style = Saqr.type.bodySmall, color = c.text3); inner() } },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(Modifier.clip(RoundedCornerShape(6.dp)).clickable { onAmend(!amend) }.padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(if (amend) c.accent else Color.Transparent)
                        .border(1.5.dp, if (amend) c.accent else c.borderStrong, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                        if (amend) SIcon(Lucide.Check, size = 11.dp, tint = c.onAccent)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.git_amend), style = Saqr.type.caption, color = c.text2)
                }
                if (identity.isNotBlank()) Text(identity, style = Saqr.type.monoMicro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (canPush) {
                SaqrButton(stringResource(R.string.git_commit_push), { onCommit(true) }, enabled = can, icon = Lucide.ArrowUpFromLine, variant = ButtonVariant.Secondary)
                Spacer(Modifier.width(Sp.sm))
            }
            SaqrButton(stringResource(R.string.git_commit_n, count.toString()), { onCommit(false) }, enabled = can, icon = Lucide.GitCommitHorizontal)
        }
    }
}

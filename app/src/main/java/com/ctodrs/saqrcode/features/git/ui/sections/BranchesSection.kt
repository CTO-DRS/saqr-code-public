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

// ------------------------------------------------------------------ branches & remotes
@Composable
internal fun BranchesList(state: GitUiState, a: GitActions) {
    val c = Saqr.colors
    var newBranch by remember { mutableStateOf(false) }
    var addRemote by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    val local = state.branches.filter { !it.remote }
    val remote = state.branches.filter { it.remote }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Sp.xl)) {
        item("lh") {
            Row(Modifier.fillMaxWidth().padding(top = Sp.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.git_local_branches), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text2, modifier = Modifier.weight(1f))
                SaqrButton(stringResource(R.string.git_new_branch), { newBranch = true }, icon = Lucide.Plus, enabled = state.status.hasCommits, variant = ButtonVariant.Text)
            }
        }
        items(local, key = { it.name }) { b -> BranchRow(b, a) { confirmDelete = it } }
        if (remote.isNotEmpty()) {
            item("rh") { Text(stringResource(R.string.git_remote_branches), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text2,
                modifier = Modifier.padding(top = Sp.lg, bottom = Sp.xs)) }
            items(remote, key = { it.name }) { b -> BranchRow(b, a) {} }
        }
        item("remotes") {
            Row(Modifier.fillMaxWidth().padding(top = Sp.lg), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.git_remotes), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text2, modifier = Modifier.weight(1f))
                SaqrButton(stringResource(R.string.git_add_remote), { addRemote = true }, icon = Lucide.Plus, variant = ButtonVariant.Text)
            }
        }
        items(state.remotes, key = { "r:" + it.name }) { r ->
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SIcon(if (r.url.contains("github.com")) Lucide.Github else Lucide.Link, size = 17.dp, tint = c.text2)
                    Spacer(Modifier.width(Sp.md))
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = Saqr.type.mono.copy(fontWeight = FontWeight.Medium), color = c.text1)
                        Text(r.url, style = Saqr.type.monoMicro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.minimumInteractiveComponentSize().size(34.dp).clip(CircleShape).clickable(role = Role.Button) { a.onRemoveRemote(r.name) }, contentAlignment = Alignment.Center) {
                        SIcon(Lucide.Trash2, size = 15.dp, tint = c.text3, contentDescription = stringResource(R.string.delete))
                    }
                }
            }
        }
        item("gh") {
            Column(Modifier.fillMaxWidth().padding(top = Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                if (state.remotes.isEmpty()) SaqrButton(stringResource(R.string.git_publish_github), a.onPublish, Modifier.fillMaxWidth(), icon = Lucide.Github, variant = ButtonVariant.Secondary)
                else if (state.remotes.any { it.url.contains("github.com") })
                    SaqrButton(stringResource(R.string.git_open_pr), a.onPullRequest, Modifier.fillMaxWidth(), icon = Lucide.GitPullRequest,
                        enabled = state.status.hasCommits, variant = ButtonVariant.Secondary)
                if (state.githubLogin == null) SaqrButton(stringResource(R.string.git_link_github), a.onAccounts, icon = Lucide.Github, variant = ButtonVariant.Text)
            }
        }
    }
    if (newBranch) TextPromptDialog(stringResource(R.string.git_new_branch), stringResource(R.string.git_branch_name), "feature/login", Lucide.GitBranch,
        onDismiss = { newBranch = false }) { newBranch = false; a.onNewBranch(it) }
    if (addRemote) RemoteDialog(onDismiss = { addRemote = false }) { n, u -> addRemote = false; a.onAddRemote(n, u) }
    confirmDelete?.let { n ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null }, containerColor = c.surface1,
            icon = { SIcon(Lucide.Trash2, size = 24.dp, tint = c.danger) },
            text = { Text(stringResource(R.string.git_delete_branch_q, n), style = Saqr.type.body) },
            confirmButton = { TextButton(onClick = { confirmDelete = null; a.onDeleteBranch(n) }) { Text(stringResource(R.string.delete), color = c.danger) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.cancel), color = c.text2) } },
        )
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BranchRow(b: GitBranch, a: GitActions, onDelete: (String) -> Unit) {
    val c = Saqr.colors
    var menu by remember { mutableStateOf(false) }
    Box {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(Radius.sm))
                    .background(if (b.current) c.accentSoft else Color.Transparent)
                    .combinedClickable(onClick = { menu = true }, onLongClick = { menu = true }).padding(horizontal = Sp.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SIcon(if (b.current) Lucide.CircleDot else Lucide.GitBranch, size = 17.dp, tint = if (b.current) c.accentText else if (b.remote) c.info else c.text2)
                Spacer(Modifier.width(Sp.md))
                Text(b.shortName, style = Saqr.type.mono.copy(fontWeight = if (b.current) FontWeight.SemiBold else FontWeight.Normal),
                    color = c.text1, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(b.headShort, style = Saqr.type.monoMicro, color = c.text3)
            }
        }
        DropdownMenu(menu, { menu = false }, Modifier.background(c.surface2)) {
            if (!b.current) DropdownMenuItem(text = { Text(stringResource(R.string.git_switch), color = c.text1) }, leadingIcon = { SIcon(Lucide.Check, size = 16.dp) },
                onClick = { menu = false; a.onCheckout(b.shortName) })
            if (!b.current) DropdownMenuItem(text = { Text(stringResource(R.string.git_merge_into_current), color = c.text1) }, leadingIcon = { SIcon(Lucide.GitMerge, size = 16.dp) },
                onClick = { menu = false; a.onMerge(b.shortName) })
            if (!b.current) DropdownMenuItem(text = { Text(stringResource(R.string.git_cherry_pick_tip), color = c.text1) }, leadingIcon = { SIcon(Lucide.GitBranch, size = 16.dp) },
                onClick = { menu = false; a.onCherryPick(b.shortName) })
            if (!b.current && !b.remote) DropdownMenuItem(text = { Text(stringResource(R.string.delete), color = c.danger) }, leadingIcon = { SIcon(Lucide.Trash2, size = 16.dp, tint = c.danger) },
                onClick = { menu = false; onDelete(b.shortName) })
            if (b.current) DropdownMenuItem(text = { Text(stringResource(R.string.git_current_branch), color = c.text3) }, onClick = { menu = false })
        }
    }
}

// ------------------------------------------------------------------ dialogs

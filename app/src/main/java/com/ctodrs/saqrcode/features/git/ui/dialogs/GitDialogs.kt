package com.ctodrs.saqrcode.features.git.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.Spinner
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.git.domain.UnifiedDiff
import com.ctodrs.saqrcode.features.git.presentation.GitController
import com.ctodrs.saqrcode.services.git.PrInfo

@Composable
fun TextPromptDialog(title: String, label: String, placeholder: String, icon: ImageVector, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    val c = Saqr.colors
    var v by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(icon, size = 24.dp, tint = c.accentText) },
        title = { Text(title, style = Saqr.type.title2) },
        text = { SaqrField(v, { v = it }, label = label, placeholder = placeholder, mono = true) },
        confirmButton = { TextButton(enabled = v.isNotBlank(), onClick = { onOk(v.trim()) }) { Text(stringResource(R.string.create), color = c.accentText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}
@Composable
internal fun RemoteDialog(onDismiss: () -> Unit, onOk: (String, String) -> Unit) {
    val c = Saqr.colors
    var name by remember { mutableStateOf("origin") }
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.Link, size = 24.dp, tint = c.accentText) },
        title = { Text(stringResource(R.string.git_add_remote), style = Saqr.type.title2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                SaqrField(name, { name = it }, label = stringResource(R.string.git_remote_name), mono = true)
                SaqrField(url, { url = it }, label = "URL", placeholder = "https://github.com/owner/repo.git", mono = true,
                    supporting = stringResource(R.string.git_remote_hint))
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && url.isNotBlank(), onClick = { onOk(name.trim(), url.trim()) }) { Text(stringResource(R.string.save), color = c.accentText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}
@Composable
fun PublishDialog(
    projectName: String,
    accounts: com.ctodrs.saqrcode.data.AccountStore,
    onDismiss: () -> Unit,
    onOk: (String, String, Boolean, String?) -> Unit,
) {
    val c = Saqr.colors
    val forgeHosts = remember { accounts.hosts().map { it.host } }
    var host by remember { mutableStateOf(if (forgeHosts.isEmpty()) "github.com" else "github.com") }
    var name by remember { mutableStateOf(projectName.lowercase()) }
    var private by remember { mutableStateOf(true) }
    var desc by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(if (host == "github.com") Lucide.Github else Lucide.Globe, size = 24.dp, tint = c.accentText) },
        title = { Text(stringResource(R.string.git_publish_title), style = Saqr.type.title2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                // v0.10: pick GitHub or one of the linked forge hosts (GitLab / Gitea).
                Segmented(
                    listOf("GitHub") + forgeHosts,
                    if (host == "github.com") 0 else 1 + forgeHosts.indexOf(host),
                    onSelect = { i -> host = if (i == 0) "github.com" else forgeHosts[i - 1] },
                )
                SaqrField(name, { name = it }, label = stringResource(R.string.git_repo_name), mono = true)
                SaqrField(desc, { desc = it }, label = stringResource(R.string.git_repo_desc))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SIcon(Lucide.Lock, size = 16.dp, tint = c.text2)
                    Spacer(Modifier.width(Sp.sm))
                    Text(stringResource(R.string.git_private), style = Saqr.type.body, color = c.text1, modifier = Modifier.weight(1f))
                    SaqrSwitch(private) { private = it }
                }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onOk(host, name.trim(), private, desc.ifBlank { null }) }) { Text(stringResource(R.string.git_publish), color = c.accentText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}
@Composable
internal fun PullRequestDialog(
    branch: String,
    bases: List<String>,
    forgeHost: String?,
    onDismiss: () -> Unit,
    onOk: (String, String, String?) -> Unit,
) {
    val c = Saqr.colors
    var title by remember { mutableStateOf(branch.substringAfterLast('/').replace('-', ' ').replaceFirstChar { it.uppercase() }) }
    var base by remember { mutableStateOf(bases.firstOrNull { it == "main" } ?: bases.firstOrNull { it == "master" } ?: bases.firstOrNull { it != branch } ?: "main") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.GitPullRequest, size = 24.dp, tint = c.accentText) },
        title = { Text(stringResource(if (forgeHost == null) R.string.git_open_pr else R.string.git_open_mr), style = Saqr.type.title2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text("$branch  →  $base", style = Saqr.type.mono, color = c.text2)
                }
                SaqrField(title, { title = it }, label = stringResource(R.string.git_pr_title))
                SaqrField(base, { base = it }, label = stringResource(R.string.git_pr_base), mono = true)
                SaqrField(body, { body = it }, label = stringResource(R.string.git_pr_body), singleLine = false)
            }
        },
        confirmButton = { TextButton(enabled = title.isNotBlank() && base.isNotBlank() && base != branch, onClick = { onOk(title, base, body) }) { Text(stringResource(R.string.create), color = c.accentText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}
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
private fun DiffLineRow(l: UnifiedDiff.Line) {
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
/** PR sheet: counts, mergeable state, View changes / Merge / Open on GitHub. */
@Composable
fun PrDetailDialog(pr: PrInfo, ctl: GitController, onDismiss: () -> Unit, onMerge: () -> Unit, onViewDiff: () -> Unit, onOpenLink: () -> Unit) {
    val c = Saqr.colors
    var detail by remember(pr.number) { mutableStateOf<com.ctodrs.saqrcode.services.git.PrDetail?>(null) }
    var failed by remember(pr.number) { mutableStateOf(false) }
    LaunchedEffect(pr.number) {
        detail = runCatching { ctl.prDetail(pr) }.getOrElse { failed = true; null }
    }
    val d = detail
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.GitPullRequest, size = 24.dp, tint = c.accentText) },
        title = { Text("#${pr.number} · ${pr.title}", style = Saqr.type.title2, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text("${pr.headRef} → ${pr.baseRef}", style = Saqr.type.mono, color = c.text2)
                }
                when {
                    failed -> Text(stringResource(R.string.git_pr_undo_gone), style = Saqr.type.bodySmall, color = c.text3)
                    d == null -> Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm), verticalAlignment = Alignment.CenterVertically) { Spinner(16.dp) }
                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.git_pr_files, d.changedFiles.toString(), d.additions.toString(), d.deletions.toString()), style = Saqr.type.monoSmall, color = c.text2)
                        d.mergeable?.let {
                            Spacer(Modifier.width(Sp.sm))
                            Text(stringResource(if (it) R.string.git_pr_mergeable else R.string.git_pr_conflicts), style = Saqr.type.monoMicro,
                                color = if (it) c.diffAdd else c.diffDel,
                                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background((if (it) c.diffAddBg else c.diffDelBg)).padding(horizontal = 4.dp, vertical = 1.dp))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    SaqrButton(stringResource(R.string.git_pr_view_changes), onViewDiff, icon = Lucide.FileDiff, variant = ButtonVariant.Text)
                    SaqrButton(stringResource(R.string.git_pr_open_github), onOpenLink, icon = Lucide.ExternalLink, variant = ButtonVariant.Text)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !pr.draft && d?.mergeable != false, onClick = onMerge) { Text(stringResource(R.string.git_pr_merge), color = c.accentText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}
/** The merge method radio list + warning, shared by the dialog and the screenshot test. */
@Composable
fun PrMergeContent(method: String, onMethod: (String) -> Unit) {
    val c = Saqr.colors
    val methods = listOf(
        "merge" to stringResource(R.string.git_pr_merge_merge),
        "squash" to stringResource(R.string.git_pr_merge_squash),
        "rebase" to stringResource(R.string.git_pr_merge_rebase),
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        methods.forEach { (id, label) ->
            Row(
                Modifier.fillMaxWidth().minimumInteractiveComponentSize().clip(RoundedCornerShape(Radius.sm))
                    .background(if (method == id) c.accentSoft else Color.Transparent)
                    .clickable(role = Role.RadioButton, onClickLabel = label) { onMethod(id) }.padding(horizontal = Sp.sm, vertical = Sp.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SIcon(if (method == id) Lucide.CircleDot else Lucide.Circle, size = 16.dp, tint = if (method == id) c.accentText else c.text3)
                Spacer(Modifier.width(Sp.sm))
                Text(label, style = Saqr.type.bodySmall, color = c.text1)
            }
        }
        Spacer(Modifier.height(Sp.xs))
        Text(stringResource(R.string.git_pr_merge_warn), style = Saqr.type.caption, color = c.text3)
    }
}
/** Merge confirmation with the method choice; the actual merge runs on GitHub at once. */
@Composable
fun PrMergeDialog(pr: PrInfo, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    val c = Saqr.colors
    var method by remember { mutableStateOf("squash") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.GitMerge, size = 24.dp, tint = c.accentText) },
        title = { Text(stringResource(R.string.git_pr_merge_title, pr.number.toString()), style = Saqr.type.title2) },
        text = { PrMergeContent(method, { method = it }) },
        confirmButton = { TextButton(onClick = { onOk(method) }) { Text(stringResource(R.string.git_pr_merge), color = c.accentText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}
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

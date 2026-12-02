package com.ctodrs.saqrcode.features.git.ui.dialogs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.Spinner
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.git.presentation.GitController
import com.ctodrs.saqrcode.services.git.PrInfo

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

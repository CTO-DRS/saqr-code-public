package com.ctodrs.saqrcode.features.git.ui.screens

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
import com.ctodrs.saqrcode.designsystem.components.GhostButton
import com.ctodrs.saqrcode.designsystem.components.PrimaryButton
import com.ctodrs.saqrcode.designsystem.components.SecondaryButton
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.Spinner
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
import com.ctodrs.saqrcode.features.git.ui.bars.RepoHeader
import com.ctodrs.saqrcode.features.git.ui.bars.ToastBar
import com.ctodrs.saqrcode.features.git.ui.components.PrsList
import com.ctodrs.saqrcode.features.git.ui.dialogs.ConflictDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.DiffViewerDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.PrDetailDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.PrMergeDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.PublishDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.PullRequestDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.RemoteDialog
import com.ctodrs.saqrcode.features.git.ui.dialogs.TextPromptDialog
import com.ctodrs.saqrcode.features.git.ui.sections.BranchesList
import com.ctodrs.saqrcode.features.git.ui.sections.ChangesList
import com.ctodrs.saqrcode.features.git.ui.sections.HistoryList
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

@Composable
fun GitScreen(ws: Workspace, onAccounts: () -> Unit = {}) {
    val app = SaqrApp.instance
    val ctl = ws.git
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(ws.fsVersion) { ctl.refresh() }
    LaunchedEffect(ws.gitTab) { if (ws.gitTab == GitTab.PULLS) ctl.loadPrs() }
    var diff by remember { mutableStateOf<Pair<String, String>?>(null) }
    var publish by remember { mutableStateOf(false) }
    var pr by remember { mutableStateOf(false) }
    var resolving by remember { mutableStateOf<String?>(null) }
    var openPr by remember { mutableStateOf<PrInfo?>(null) }
    var mergeFor by remember { mutableStateOf<PrInfo?>(null) }
    val settings = app.settings
    val state = GitUiState(
        status = ctl.status, log = ctl.log, branches = ctl.branches, remotes = ctl.remotes, busy = ctl.busy, toast = ctl.toast,
        githubLogin = settings.accounts.github?.login, identity = listOf(settings.gitName, settings.gitEmail).filter { it.isNotBlank() }.joinToString(" · "),
        prs = ctl.prs, pendingMerge = ctl.pendingMerge, pendingMergeReady = ctl.pendingMergeReady,
    )
    GitScreenContent(
        state, ws.gitTab, { ws.gitTab = it },
        GitActions(
            onInit = { ctl.init() },
            onToggle = { ctl.toggleStage(it) }, onStageAll = { ctl.stageAll() }, onUnstageAll = { ctl.unstageAll() },
            onDiscard = { ctl.discard(it); ws.fsVersion++ },
            onOpenDiff = { f -> scope.launch { diff = f.path to ctl.diffOf(f.path, staged = f.isStaged && !f.isUnstaged) } },
            onCommit = { m, amend, push -> ctl.commit(m, amend, push) },
            onFetch = { ctl.fetch() }, onPull = { ctl.pull(); ws.fsVersion++ }, onPush = { ctl.push() },
            onCheckout = { ctl.checkout(it); ws.fsVersion++ }, onNewBranch = { ctl.createBranch(it) }, onDeleteBranch = { ctl.deleteBranch(it) },
            onStash = { ctl.stash(); ws.fsVersion++ }, onStashPop = { ctl.stashPop(); ws.fsVersion++ }, onCherryPick = { ctl.cherryPick(it); ws.fsVersion++ },
            onMerge = { ctl.merge(it); ws.fsVersion++ }, onAbortMerge = { ctl.abortMerge(); ws.fsVersion++ },
            onOpenCommit = { c -> scope.launch { diff = (c.shortId + " · " + c.message) to ctl.commitDiff(c.id) } },
            onAddRemote = { n, u -> ctl.setRemote(n, u) }, onRemoveRemote = { ctl.removeRemote(it) },
            onPublish = { publish = true }, onPullRequest = { pr = true },
            onEditGitignore = { ctl.git.ensureGitignore(ws.dir); ws.open(".gitignore"); ws.tab = Pane.FILES; ws.fsVersion++ },
            onAccounts = onAccounts, onDismissToast = { ctl.toast = null },
            onOpenLink = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) } },
            onOpenPr = { openPr = it }, onUndoMerge = { ctl.undoMerge() },
            onResolveConflict = { resolving = it.path },
        ),
    )
    resolving?.let { path ->
        val text = remember(path) { ctl.conflictText(path) }
        if (text == null || !com.ctodrs.saqrcode.services.git.ConflictResolver.hasConflicts(text)) {
            // already resolved or unreadable: nothing to merge, just stage it
            LaunchedEffect(path) { ctl.status.files.firstOrNull { it.path == path }?.let { ctl.toggleStage(it) }; resolving = null }
        } else ConflictDialog(path, text, onDismiss = { resolving = null }) { resolved ->
            resolving = null
            ctl.resolveConflict(path, resolved); ws.fsVersion++
        }
    }
    openPr?.let { p ->
        PrDetailDialog(p, ctl,
            onDismiss = { openPr = null },
            onMerge = { mergeFor = p },
            onViewDiff = { scope.launch { diff = ("PR #${p.number} · " + p.title) to ctl.prDiff(p) } },
            onOpenLink = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.htmlUrl))) } },
        )
    }
    mergeFor?.let { p ->
        PrMergeDialog(p, onDismiss = { mergeFor = null }) { method ->
            mergeFor = null; openPr = null
            ctl.mergePr(p, method)
        }
    }
    diff?.let { (title, text) -> DiffViewerDialog(title, text) { diff = null } }
    if (publish) PublishDialog(ws.name, settings.accounts, onDismiss = { publish = false }) { host, name, priv, desc ->
        publish = false
        if (host == "github.com") ctl.publishToGitHub(name, priv, desc) else ctl.publishToForge(host, name, priv, desc)
    }
    if (pr) PullRequestDialog(
        branch = ctl.status.branch ?: "", bases = ctl.branches.filter { !it.remote }.map { it.shortName },
        forgeHost = ForgeHost.of(ctl.originUrl, settings.accounts),
        onDismiss = { pr = false },
    ) { title, base, body ->
        pr = false
        val host = ForgeHost.of(ctl.originUrl, settings.accounts)
        if (host == null) ctl.openPullRequest(title, base, body) else ctl.openForgePullRequest(host, title, base, body)
    }
}
@Composable
fun GitScreenContent(state: GitUiState, tab: Int, onTab: (Int) -> Unit, a: GitActions) {
    val c = Saqr.colors
    val s = state.status
    if (!s.isRepo) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(stringResource(R.string.git_no_repo_title), stringResource(R.string.git_no_repo_body), icon = Lucide.GitBranch, action = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    PrimaryButton(stringResource(R.string.git_init), a.onInit, icon = Lucide.Plus)
                    if (state.githubLogin == null) GhostButton(stringResource(R.string.git_link_github), a.onAccounts, icon = Lucide.Github)
                }
            })
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(horizontal = Sp.lg)) {
        RepoHeader(state, a)
        Spacer(Modifier.height(Sp.md))
        // v0.1.11: the PR tab joins when origin is a GitHub repo
        val ghOrigin = com.ctodrs.saqrcode.services.git.GitService.githubSlug((state.remotes.firstOrNull { it.name == "origin" } ?: state.remotes.firstOrNull())?.url)
        val tabLabels = buildList {
            add(stringResource(R.string.git_tab_changes) + if (s.files.isNotEmpty()) "  ${s.files.size}" else "")
            add(stringResource(R.string.git_tab_history))
            add(stringResource(R.string.git_tab_branches))
            if (ghOrigin != null) add(stringResource(R.string.git_tab_prs))
        }
        val safeTab = tab.coerceAtMost(tabLabels.size - 1)
        Segmented(tabLabels, safeTab, onTab)
        Spacer(Modifier.height(Sp.sm))
        state.toast?.let { ToastBar(it, a) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (safeTab) {
                GitTab.HISTORY -> HistoryList(state.log, a)
                GitTab.BRANCHES -> BranchesList(state, a)
                GitTab.PULLS -> PrsList(state, a)
                else -> ChangesList(state, a)
            }
        }
    }
}

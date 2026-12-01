package com.ctodrs.saqrcode.features.git.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.ctodrs.saqrcode.services.git.Forge
import com.ctodrs.saqrcode.services.git.GitBranch
import com.ctodrs.saqrcode.services.git.GitCommitInfo
import com.ctodrs.saqrcode.services.git.GitFileStatus
import com.ctodrs.saqrcode.services.git.GitRemote
import com.ctodrs.saqrcode.services.git.GitStatus
import com.ctodrs.saqrcode.services.git.MergeRecord
import com.ctodrs.saqrcode.services.git.PrInfo
import com.ctodrs.saqrcode.shared.util.toast

/** Everything the Git screen renders; [GitScreen] fills it from a [GitController]. */
data class GitUiState(
    val status: GitStatus,
    val log: List<GitCommitInfo> = emptyList(),
    val branches: List<GitBranch> = emptyList(),
    val remotes: List<GitRemote> = emptyList(),
    val busy: String? = null,
    val toast: GitToast? = null,
    val githubLogin: String? = null,
    val identity: String = "",
    /** v0.1.11: open PRs of the GitHub origin (null = not loaded yet) and the merge that can still be undone. */
    val prs: List<PrInfo>? = null,
    val pendingMerge: MergeRecord? = null,
    val pendingMergeReady: Boolean = false,
)
class GitActions(
    val onInit: () -> Unit = {}, val onClone: () -> Unit = {},
    val onToggle: (GitFileStatus) -> Unit = {}, val onStageAll: () -> Unit = {}, val onUnstageAll: () -> Unit = {},
    val onDiscard: (String) -> Unit = {}, val onOpenDiff: (GitFileStatus) -> Unit = {},
    val onCommit: (String, Boolean, Boolean) -> Unit = { _, _, _ -> },
    val onFetch: () -> Unit = {}, val onPull: () -> Unit = {}, val onPush: () -> Unit = {},
    val onCheckout: (String) -> Unit = {}, val onNewBranch: (String) -> Unit = {}, val onDeleteBranch: (String) -> Unit = {},
    val onMerge: (String) -> Unit = {}, val onAbortMerge: () -> Unit = {},
    val onStash: () -> Unit = {}, val onStashPop: () -> Unit = {}, val onCherryPick: (String) -> Unit = {},
    val onOpenCommit: (GitCommitInfo) -> Unit = {}, val onAddRemote: (String, String) -> Unit = { _, _ -> },
    val onRemoveRemote: (String) -> Unit = {}, val onPublish: () -> Unit = {}, val onPullRequest: () -> Unit = {},
    val onEditGitignore: () -> Unit = {}, val onAccounts: () -> Unit = {}, val onDismissToast: () -> Unit = {},
    val onOpenLink: (String) -> Unit = {},
    /** v0.1.11: pull requests. */
    val onOpenPr: (PrInfo) -> Unit = {}, val onUndoMerge: () -> Unit = {},
    /** v0.1.22: open the conflict resolver for a conflicted file. */
    val onResolveConflict: (GitFileStatus) -> Unit = {},
)
object GitTab { const val CHANGES = 0; const val HISTORY = 1; const val BRANCHES = 2; const val PULLS = 3 }
/** v0.10: the forge host of origin, when it is not GitHub and has a token — null = GitHub. */
object ForgeHost {
    fun of(originUrl: String?, accounts: com.ctodrs.saqrcode.data.AccountStore): String? {
        if (originUrl == null) return null
        val h = com.ctodrs.saqrcode.data.AccountStore.normalizeHost(originUrl) ?: return null
        if (h == "github.com") return null
        val kind = Forge.detect(h, accounts.hostKind(h)) ?: return null
        if (accounts.forUrl("https://$h") == null) return null
        return h
    }
}

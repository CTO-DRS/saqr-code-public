package com.ctodrs.saqrcode.features.git.ui.bars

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

// ------------------------------------------------------------------ header
@Composable
internal fun RepoHeader(state: GitUiState, a: GitActions) {
    val c = Saqr.colors
    val s = state.status
    val shape = RoundedCornerShape(Radius.lg)
    val origin = state.remotes.firstOrNull { it.name == "origin" } ?: state.remotes.firstOrNull()
    val slug = com.ctodrs.saqrcode.services.git.GitService.githubSlug(origin?.url)
    Column(Modifier.fillMaxWidth().clip(shape).background(c.surface1).border(1.dp, c.border, shape).padding(Sp.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            var menu by remember { mutableStateOf(false) }
            Box {
                Row(
                    Modifier.heightIn(min = 40.dp).pressable { menu = true }.clip(RoundedCornerShape(Radius.sm)).background(c.accentSoft)
                        .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(Radius.sm)).padding(horizontal = Sp.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SIcon(Lucide.GitBranch, size = 16.dp, tint = c.accentText)
                    Spacer(Modifier.width(6.dp))
                    Text(s.branch ?: "—", style = Saqr.type.mono.copy(fontWeight = FontWeight.Medium), color = c.text1, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
                    Spacer(Modifier.width(4.dp))
                    SIcon(Lucide.ChevronsUpDown, size = 14.dp, tint = c.text3)
                }
                DropdownMenu(menu, { menu = false }, Modifier.background(c.surface2).heightIn(max = 380.dp)) {
                    state.branches.filter { !it.remote }.forEach { b ->
                        DropdownMenuItem(
                            text = { Text(b.shortName, style = Saqr.type.mono, color = if (b.current) c.accentText else c.text1) },
                            leadingIcon = { SIcon(if (b.current) Lucide.Check else Lucide.GitBranch, size = 16.dp, tint = if (b.current) c.accentText else c.text3) },
                            onClick = { menu = false; if (!b.current) a.onCheckout(b.shortName) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.git_stash), style = Saqr.type.body, color = c.text1) },
                        leadingIcon = { SIcon(Lucide.ArrowDownToLine, size = 16.dp, tint = c.text3) },
                        onClick = { menu = false; a.onStash() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.git_stash_pop), style = Saqr.type.body, color = c.text1) },
                        leadingIcon = { SIcon(Lucide.ArrowUpFromLine, size = 16.dp, tint = c.text3) },
                        onClick = { menu = false; a.onStashPop() },
                    )
                }
            }
            Spacer(Modifier.width(Sp.sm))
            if (s.ahead > 0 || s.behind > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (s.ahead > 0) SyncCount(Lucide.ArrowUp, s.ahead)
                    if (s.behind > 0) { Spacer(Modifier.width(4.dp)); SyncCount(Lucide.ArrowDown, s.behind) }
                }
            }
            Spacer(Modifier.weight(1f))
            if (state.busy != null) { Spinner(18.dp); Spacer(Modifier.width(Sp.sm)) }
            HeaderButton(Lucide.RefreshCw, stringResource(R.string.git_fetch), state.busy == null && origin != null, a.onFetch)
            HeaderButton(Lucide.ArrowDownToLine, stringResource(R.string.git_pull), state.busy == null && origin != null, a.onPull)
            HeaderButton(Lucide.ArrowUpFromLine, stringResource(R.string.git_push), state.busy == null && origin != null && s.hasCommits, a.onPush, accent = s.ahead > 0)
        }
        Spacer(Modifier.height(Sp.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(if (slug != null) Lucide.Github else Lucide.Link, size = 14.dp, tint = c.text3)
            Spacer(Modifier.width(6.dp))
            if (origin == null) {
                Text(stringResource(R.string.git_no_remote), style = Saqr.type.caption, color = c.text3, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.git_publish), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.accentText,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = a.onPublish).padding(horizontal = 6.dp, vertical = 2.dp))
            } else {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(slug?.let { "${it.first}/${it.second}" } ?: origin.url, style = Saqr.type.monoSmall, color = c.text2, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                s.upstream?.let { Text(it, style = Saqr.type.monoMicro, color = c.text3, maxLines = 1) }
            }
        }
    }
}
@Composable
private fun SyncCount(icon: ImageVector, n: Int) {
    val c = Saqr.colors
    Row(Modifier.clip(RoundedCornerShape(6.dp)).background(c.surface3).padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        SIcon(icon, size = 12.dp, tint = c.text2)
        Text(n.toString(), style = Saqr.type.monoMicro, color = c.text1)
    }
}
@Composable
private fun HeaderButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, accent: Boolean = false) {
    val c = Saqr.colors
    Box(
        Modifier.padding(start = 4.dp).minimumInteractiveComponentSize().size(38.dp).pressable(enabled, onClick).clip(CircleShape)
            .background(if (accent && enabled) c.accent else c.surface2)
            .border(1.dp, if (accent && enabled) c.accent else c.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) { SIcon(icon, size = 17.dp, tint = when { !enabled -> c.text3.copy(alpha = 0.5f); accent -> c.onAccent; else -> c.text1 }, contentDescription = label) }
}

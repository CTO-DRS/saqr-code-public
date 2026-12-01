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

// ------------------------------------------------------------------ history
@Composable
internal fun HistoryList(log: List<GitCommitInfo>, a: GitActions, now: Long = System.currentTimeMillis()) {
    val c = Saqr.colors
    if (log.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(stringResource(R.string.git_no_commits_title), stringResource(R.string.git_no_commits_body), icon = Lucide.GitCommitHorizontal)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = Sp.xs, bottom = Sp.xl)) {
        items(log.size, key = { log[it].id }) { i ->
            val cm = log[i]
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).clickable { a.onOpenCommit(cm) }.padding(end = Sp.xs)) {
                // timeline rail
                Box(Modifier.width(28.dp).heightIn(min = 64.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.padding(top = if (i == 0) 18.dp else 0.dp).width(2.dp).height(if (i == log.lastIndex) 18.dp else 72.dp)
                        .background(c.border))
                    Box(Modifier.padding(top = 12.dp).size(14.dp).clip(CircleShape).background(if (i == 0) c.accent else c.surface1)
                        .border(2.dp, if (i == 0) c.accent.copy(alpha = 0.5f) else c.borderStrong, CircleShape))
                }
                Spacer(Modifier.width(Sp.sm))
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(cm.message, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold, textDirection = TextDirection.Content), color = c.text1,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Chip(cm.shortId, c.text2, c.surface3)
                        Spacer(Modifier.width(6.dp))
                        Text(cm.author + " · " + DateUtils.getRelativeTimeSpanString(cm.time, now, DateUtils.MINUTE_IN_MILLIS).toString().latinDigits(),
                            style = Saqr.type.caption, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    }
                    if (cm.refs.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            cm.refs.forEach { r ->
                                val remote = r.contains('/')
                                Chip(r, if (remote) c.info else c.accentText, if (remote) c.info.copy(alpha = 0.12f) else c.accentSoft)
                            }
                        }
                    }
                }
            }
        }
    }
}

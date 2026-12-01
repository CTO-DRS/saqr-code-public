package com.ctodrs.saqrcode.features.git.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
import com.ctodrs.saqrcode.designsystem.components.EmptyState
import com.ctodrs.saqrcode.designsystem.components.Spinner
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.git.presentation.GitActions
import com.ctodrs.saqrcode.features.git.presentation.GitUiState
import com.ctodrs.saqrcode.services.git.PrInfo

@Composable
fun PrsList(state: GitUiState, a: GitActions) {
    val c = Saqr.colors
    val prs = state.prs
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Sp.sm), contentPadding = PaddingValues(vertical = Sp.sm)) {
        state.pendingMerge?.let { m ->
            item(key = "undo-banner") {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).background(c.accentSoft)
                        .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(Radius.md)).padding(horizontal = Sp.md, vertical = Sp.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SIcon(Lucide.GitMerge, size = 16.dp, tint = c.accentText)
                    Spacer(Modifier.width(Sp.sm))
                    Text(stringResource(R.string.git_pr_merged_banner, m.number.toString()), style = Saqr.type.bodySmall, color = c.text1, modifier = Modifier.weight(1f))
                    if (state.pendingMergeReady) {
                        Text(stringResource(R.string.git_pr_undo), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.accentText,
                            modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(6.dp))
                                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.git_pr_undo)) { a.onUndoMerge() }.padding(horizontal = 6.dp, vertical = 2.dp))
                    } else {
                        Text(stringResource(R.string.git_pr_undo_gone), style = Saqr.type.monoMicro, color = c.text3)
                    }
                }
            }
        }
        when {
            prs == null -> item(key = "loading") {
                Row(Modifier.fillMaxWidth().padding(Sp.xl), horizontalArrangement = Arrangement.Center) { Spinner(20.dp) }
            }
            prs.isEmpty() -> item(key = "empty") {
                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(stringResource(R.string.git_prs_empty_title), stringResource(R.string.git_prs_empty_body), icon = Lucide.GitPullRequest)
                }
            }
            else -> items(prs.size, key = { prs[it].number }) { PrRow(prs[it], a) }
        }
    }
}
@Composable
fun PrRow(pr: PrInfo, a: GitActions) {
    val c = Saqr.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).background(c.surface1).border(1.dp, c.border, RoundedCornerShape(Radius.md))
            .clickable(role = Role.Button, onClickLabel = "#${pr.number} ${pr.title}") { a.onOpenPr(pr) }.padding(Sp.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(Lucide.GitPullRequest, size = 18.dp, tint = c.accentText)
        Spacer(Modifier.width(Sp.sm))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text("#${pr.number}", style = Saqr.type.monoMicro, color = c.text3)
                }
                Spacer(Modifier.width(6.dp))
                Text(pr.title, style = Saqr.type.bodySmall.copy(fontWeight = FontWeight.Medium), color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                if (pr.draft) {
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.git_pr_draft), style = Saqr.type.monoMicro, color = c.text3,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(c.surface3).padding(horizontal = 4.dp, vertical = 1.dp))
                }
            }
            Spacer(Modifier.height(2.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text("${pr.headRef} → ${pr.baseRef}" + if (pr.author.isNotBlank()) " · ${pr.author}" else "",
                    style = Saqr.type.monoMicro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        SIcon(Lucide.ChevronRight, size = 16.dp, tint = c.text3)
    }
}

package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.AgentRoles
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.Diff
import com.ctodrs.saqrcode.core.agent.ErrorExplainer
import com.ctodrs.saqrcode.core.agent.FileChange
import com.ctodrs.saqrcode.core.agent.TeamCost
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.core.agent.TurnCaption
import com.ctodrs.saqrcode.designsystem.components.DiffChip
import com.ctodrs.saqrcode.designsystem.components.PrimaryButton
import com.ctodrs.saqrcode.designsystem.components.SecondaryButton
import com.ctodrs.saqrcode.designsystem.components.Spinner
import com.ctodrs.saqrcode.designsystem.components.Status
import com.ctodrs.saqrcode.designsystem.components.StatusIcon
import com.ctodrs.saqrcode.designsystem.components.shimmer
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.FolderIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Motion
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.domain.Deliverables
import com.ctodrs.saqrcode.features.chat.domain.SourceRef
import com.ctodrs.saqrcode.features.chat.presentation.formatDuration
import com.ctodrs.saqrcode.features.chat.presentation.ltr
import com.ctodrs.saqrcode.shared.components.errorExplanationRes

@Composable
fun ChatRow(
    item: ChatItem, onDecide: (ChatItem.Approval, Boolean) -> Unit, onAnswer: (ChatItem.AskUser, Boolean) -> Unit = { _, _ -> },
    onDecidePlan: (ChatItem.PlanReview, Boolean) -> Unit = { _, _ -> },
    onRestore: ((ChatItem.User) -> Unit)? = null,
    onSpeak: ((ChatItem.Assistant) -> Unit)? = null,
    speaking: Boolean = false,
    onResumeTask: (() -> Unit)? = null,
    workspaceDir: java.io.File? = null,
    showActions: Boolean = false,
    sources: List<SourceRef> = emptyList(),
    onRegenerate: (() -> Unit)? = null,
    onEditResend: ((ChatItem.User, String) -> Unit)? = null,
    onSwitchBranch: ((ChatItem.User, Int) -> Unit)? = null,
) {
    when (item) {
        is ChatItem.User -> Column(Modifier.fillMaxWidth()) {
            if (item.images.isNotEmpty()) UserImages(item.images)
            if (item.text.isNotBlank()) UserBubble(item.text)
            val br = item.branches
            if (br != null && br.count > 1 && onSwitchBranch != null) BranchSwitcher(br.active + 1, br.count, { onSwitchBranch(item, -1) }, { onSwitchBranch(item, 1) })
            if (onEditResend != null && item.text.isNotBlank()) EditResend(item.text) { onEditResend(item, it) }
            if (item.checkpointId != null && onRestore != null) RestoreHere { onRestore(item) }
        }
        is ChatItem.Assistant -> if (item.text.isBlank() && item.streaming) WorkingRow() else Column(Modifier.fillMaxWidth()) {
            MarkdownText(item.text, streaming = item.streaming)
            if (!item.streaming && workspaceDir != null) {
                val files = androidx.compose.runtime.remember(item.text, workspaceDir) { Deliverables.find(item.text, workspaceDir) }
                files.forEach { FileCard(it, Modifier.padding(top = Sp.sm)) }
            }
            val caption = if (item.streaming) null else TurnCaption.format(item.usage, item.costUsd)
            if (caption != null && item.text.isNotBlank()) {
                val captionDesc = stringResource(R.string.turn_caption_desc, caption)
                Text(ltr(caption), style = Saqr.type.caption, color = Saqr.colors.text3, maxLines = 1,
                    modifier = Modifier.padding(top = Sp.sm).semantics { contentDescription = captionDesc })
            }
            if (showActions && item.text.isNotBlank()) {
                if (sources.isNotEmpty()) SourcesRow(sources, Modifier.padding(top = Sp.sm))
                MessageActionBar(item.text, item.feedback, { item.feedback = it }, speaking, onSpeak?.let { s -> { s(item) } }, onRegenerate = onRegenerate)
            }
        }
        is ChatItem.Tool -> ToolRow(item)
        is ChatItem.Approval -> if (item.decision == null) ApprovalCard(item, onDecide)
            else if (item.action != null) ActionDecisionRow(item)
            else Column { item.changes.forEach { ChangeRow(it, item.decision == true, item.durationMs) } }
        is ChatItem.AskUser -> AskUserCard(item, onAnswer)
        is ChatItem.PlanReview -> PlanReviewCard(item, onDecidePlan)
        is ChatItem.Review -> ReviewCard(item)
        is ChatItem.Notice -> when (item.kind) {
            ChatItem.Notice.Kind.INTERRUPTED -> InterruptedCard(onResumeTask)
            ChatItem.Notice.Kind.RESUMED -> ResumedPill()
            else -> NoticeCard(item)
        }
    }
}
/** Small "🔊 Read aloud" / "■ Stop reading" action under a finished reply. */
@Composable
private fun ReadAloud(speaking: Boolean, onClick: () -> Unit) {
    val c = Saqr.colors
    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Row(
            Modifier.heightIn(min = 32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = Sp.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SIcon(if (speaking) Lucide.Square else Lucide.Volume2, size = 14.dp, tint = if (speaking) c.accentText else c.text3)
            Spacer(Modifier.width(5.dp))
            Text(stringResource(if (speaking) R.string.stop_reading else R.string.read_aloud), style = Saqr.type.caption.copy(fontWeight = FontWeight.Medium),
                color = if (speaking) c.accentText else c.text3, maxLines = 1)
        }
    }
}
/** A turn cut off by a restart / phone shutdown, with a Resume button. */
@Composable
private fun InterruptedCard(onResume: (() -> Unit)?) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(Modifier.fillMaxWidth().clip(shape).background(c.warningBg).border(1.dp, c.warningBorder, shape).padding(Sp.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.TriangleAlert, size = 20.dp, tint = c.warning)
            Spacer(Modifier.width(Sp.sm))
            Text(stringResource(R.string.interrupted_title), style = Saqr.type.title3.copy(fontWeight = FontWeight.SemiBold), color = c.warning)
        }
        Spacer(Modifier.height(Sp.xs))
        Text(stringResource(R.string.interrupted_body), style = Saqr.type.bodySmall, color = c.text1)
        if (onResume != null) {
            Spacer(Modifier.height(Sp.md))
            PrimaryButton(stringResource(R.string.resume_task), onResume, icon = Lucide.RotateCcw)
        }
    }
}
@Composable
private fun ResumedPill() {
    val c = Saqr.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Row(Modifier.clip(CircleShape).background(c.accentSoft).border(1.dp, c.accent.copy(alpha = 0.35f), CircleShape).padding(horizontal = Sp.md, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.RotateCcw, size = 12.dp, tint = c.accentText)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.resumed_after_interruption), style = Saqr.type.caption, color = c.accentText)
        }
    }
}
@Composable
private fun UserBubble(text: String) {
    val c = Saqr.colors
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val mw = this.maxWidth
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier.widthIn(max = mw * 0.86f)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                    .background(c.surface2)
                    .border(1.dp, c.border, RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                    .padding(horizontal = Sp.lg, vertical = Sp.md),
            ) {
                SelectionContainer { Text(text, style = Saqr.type.body.copy(color = c.text1, textDirection = TextDirection.Content)) }
            }
        }
    }
}
/** Small "↺ Restore to here" action under a user message that has a checkpoint. */
@Composable
private fun RestoreHere(onClick: () -> Unit) {
    val c = Saqr.colors
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.End) {
        Row(
            Modifier.heightIn(min = 32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = Sp.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SIcon(Lucide.RotateCcw, size = 13.dp, tint = c.accentText)
            Spacer(Modifier.width(5.dp))
            Text(stringResource(R.string.restore_to_here), style = Saqr.type.caption.copy(fontWeight = FontWeight.Medium), color = c.accentText, maxLines = 1)
        }
    }
}
@Composable
fun WorkingRow(modifier: Modifier = Modifier) {
    val c = Saqr.colors
    Row(modifier.padding(vertical = Sp.xs), verticalAlignment = Alignment.CenterVertically) {
        Spinner(14.dp, c.accent, 1.8.dp)
        Spacer(Modifier.width(Sp.sm + 2.dp))
        Text(stringResource(R.string.thinking), style = Saqr.type.bodySmall.copy(fontWeight = FontWeight.Medium), color = c.text2, modifier = Modifier.shimmer())
    }
}

// ---------------------------------------------------------------- tool rows
/** One compact, expandable row: icon · label · chips · duration · status · chevron. */
@Composable
private fun CompactRow(
    leading: @Composable () -> Unit,
    title: @Composable () -> Unit,
    durationMs: Long,
    status: Status,
    expandable: Boolean,
    details: @Composable () -> Unit,
) {
    val c = Saqr.colors
    var open by remember { mutableStateOf(false) }
    val rot by animateFloatAsState(if (open) 180f else 0f, tween(Motion.base, easing = Motion.emphasized), label = "chev")
    Column(Modifier.fillMaxWidth().animateContentSize(tween(Motion.base, easing = Motion.emphasized))) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(Radius.sm))
                .clickable(enabled = expandable) { open = !open }.padding(horizontal = 2.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { leading() }
            Spacer(Modifier.width(Sp.md))
            Box(Modifier.weight(1f)) { title() }
            Spacer(Modifier.width(Sp.sm))
            val d = formatDuration(durationMs)
            if (d.isNotEmpty() && status != Status.RUNNING) {
                Text(d, style = Saqr.type.caption, color = c.text3, maxLines = 1)
                Spacer(Modifier.width(Sp.sm))
            }
            StatusIcon(status, 20.dp)
            Spacer(Modifier.width(Sp.sm))
            SIcon(Lucide.ChevronDown, Modifier.rotate(rot), size = 18.dp, tint = if (expandable) c.text3 else Color.Transparent)
        }
        AnimatedVisibility(open, enter = expandVertically(tween(Motion.base)) + fadeIn(), exit = shrinkVertically(tween(Motion.base)) + fadeOut()) {
            Box(Modifier.padding(start = 34.dp, bottom = Sp.sm, top = 2.dp)) { details() }
        }
    }
}
/** "Tafqit.java (Edited) +5 −5" — filename stays LTR inside RTL rows. */
@Composable
private fun FileTitle(name: String, action: String, added: Int? = null, removed: Int? = null) {
    val c = Saqr.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            name, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold, textDirection = TextDirection.Ltr), color = c.text1,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(6.dp))
        Text("($action)", style = Saqr.type.caption, color = c.text3, maxLines = 1)
        if ((added ?: 0) > 0 || (removed ?: 0) > 0) { Spacer(Modifier.width(Sp.sm)); DiffChip(added, removed) }
    }
}
@Composable
private fun LabeledMono(label: String, value: String) {
    val c = Saqr.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(value, style = Saqr.type.monoSmall, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
@Composable
fun ToolRow(item: ChatItem.Tool) {
    val c = Saqr.colors
    val status = when { item.result == null -> Status.RUNNING; item.ok -> Status.OK; else -> Status.ERROR }
    val fileName = item.summary.substringAfterLast('/')
    CompactRow(
        leading = {
            when (item.name) {
                Tools.READ -> FileTypeIcon(fileName, 20.dp)
                Tools.LIST -> FolderIcon(open = false, size = 20.dp)
                Tools.RUN -> SIcon(Lucide.SquareTerminal, size = 20.dp, tint = c.info)
                Tools.SEARCH -> SIcon(Lucide.Search, size = 19.dp, tint = c.info)
                else -> SIcon(Lucide.Bot, size = 20.dp, tint = c.text2)
            }
        },
        title = {
            when (item.name) {
                Tools.READ -> FileTitle(fileName.ifBlank { item.summary }, stringResource(R.string.act_read))
                Tools.LIST -> FileTitle(item.summary.ifBlank { "." }, stringResource(R.string.act_listed))
                Tools.RUN -> LabeledMono(stringResource(R.string.tool_terminal), item.summary)
                Tools.SEARCH -> LabeledMono(stringResource(R.string.tool_search), item.summary)
                else -> LabeledMono(item.name, item.summary)
            }
        },
        durationMs = item.durationMs, status = status, expandable = item.result != null,
    ) {
        val r = item.result ?: ""
        if (item.name == Tools.RUN) OutputBox(r.removePrefix("[exit 0]\n"), command = item.summary)
        else OutputBox(r.lines().take(400).joinToString("\n"))
    }
}
@Composable
fun ChangeRow(ch: FileChange, applied: Boolean, durationMs: Long) {
    val diff = remember(ch) { Diff.lines(ch.before ?: "", ch.after ?: "") }
    val (add, del) = remember(diff) { Diff.stats(diff) }
    val action = stringResource(when { ch.isDelete -> R.string.act_deleted; ch.isNew -> R.string.act_wrote; else -> R.string.act_edited })
    CompactRow(
        leading = { FileTypeIcon(ch.path.substringAfterLast('/'), 20.dp) },
        title = { FileTitle(ch.path.substringAfterLast('/'), action, add, del) },
        durationMs = durationMs, status = if (applied) Status.OK else Status.ERROR, expandable = true,
    ) { DiffView(diff) }
}
@Composable
fun DiffView(diff: List<Diff.Line>) {
    val c = Saqr.colors
    val compact = remember(diff) { Diff.compact(diff).take(500) }
    val shape = RoundedCornerShape(Radius.sm)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxWidth().clip(shape).background(c.codeBg).border(1.dp, c.border, shape)) {
            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                compact.forEach { l ->
                    if (l == null) Text("   ⋯", style = Saqr.type.monoSmall, color = c.text3)
                    else {
                        val (prefix, bg, fg) = when (l.kind) {
                            Diff.Kind.ADD -> Triple("+ ", c.diffAddBg, c.diffAdd)
                            Diff.Kind.DEL -> Triple("− ", c.diffDelBg, c.diffDel)
                            Diff.Kind.SAME -> Triple("  ", Color.Transparent, c.text3)
                        }
                        Row(Modifier.background(bg).widthIn(min = 600.dp).padding(horizontal = Sp.sm)) {
                            Text(prefix, style = Saqr.type.monoSmall, color = fg)
                            Text(l.text, style = Saqr.type.monoSmall, color = if (l.kind == Diff.Kind.SAME) c.text2 else c.text1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun ApprovalCard(item: ChatItem.Approval, onDecide: (ChatItem.Approval, Boolean) -> Unit) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface1).border(1.dp, c.accent.copy(alpha = 0.35f), shape).padding(Sp.lg),
        verticalArrangement = Arrangement.spacedBy(Sp.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
                SIcon(Lucide.ListChecks, size = 17.dp, tint = c.accentText)
            }
            Spacer(Modifier.width(Sp.md))
            Column(Modifier.weight(1f)) {
                if (item.action != null) {
                    val (title, sub) = when (item.actionKind) {
                        ChatItem.Approval.ActionKind.COMMIT -> R.string.commit_review_title to R.string.commit_review_sub
                        ChatItem.Approval.ActionKind.COMMAND -> R.string.command_review_title to R.string.command_review_sub // v0.15
                        ChatItem.Approval.ActionKind.PUSH -> R.string.push_review_title to R.string.push_review_sub
                    }
                    Text(stringResource(title), style = Saqr.type.title3, color = c.text1)
                    Text(stringResource(sub), style = Saqr.type.caption, color = c.text2)
                } else {
                    Text(stringResource(R.string.plan_review_title), style = Saqr.type.title3, color = c.text1)
                    Text(stringResource(R.string.plan_title, item.changes.size.toString()), style = Saqr.type.caption, color = c.text2)
                }
            }
        }
        Spacer(Modifier.height(Sp.xs))
        item.action?.let { act ->
            Text(act, style = Saqr.type.monoSmall, color = c.text1,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2).padding(Sp.md))
        }
        item.changes.forEach { PendingChangeRow(it) }
        Spacer(Modifier.height(Sp.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
            PrimaryButton(stringResource(R.string.approve), { onDecide(item, true) }, Modifier.weight(1f), icon = Lucide.Check)
            SecondaryButton(stringResource(R.string.reject), { onDecide(item, false) }, Modifier.weight(1f), icon = Lucide.X)
        }
    }
}
@Composable
private fun ActionDecisionRow(item: ChatItem.Approval) {
    val c = Saqr.colors
    val ok = item.decision == true
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val icon = when (item.actionKind) {
            ChatItem.Approval.ActionKind.COMMIT -> Lucide.GitCommitHorizontal
            ChatItem.Approval.ActionKind.COMMAND -> Lucide.SquareTerminal
            ChatItem.Approval.ActionKind.PUSH -> Lucide.ArrowUpFromLine
        }
        SIcon(if (ok) icon else Lucide.X, size = 16.dp, tint = if (ok) c.success else c.danger)
        Spacer(Modifier.width(Sp.sm))
        Text(item.action!!.lineSequence().first(), style = Saqr.type.monoSmall, color = c.text2, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Sp.sm))
        Text(stringResource(if (ok) R.string.approved else R.string.rejected), style = Saqr.type.caption, color = if (ok) c.success else c.danger)
    }
}
@Composable
private fun PendingChangeRow(ch: FileChange) {
    val diff = remember(ch) { Diff.lines(ch.before ?: "", ch.after ?: "") }
    val (add, del) = remember(diff) { Diff.stats(diff) }
    val action = stringResource(when { ch.isDelete -> R.string.act_deleted; ch.isNew -> R.string.act_wrote; else -> R.string.act_edited })
    CompactRow(
        leading = { FileTypeIcon(ch.path.substringAfterLast('/'), 20.dp) },
        title = { FileTitle(ch.path, action, add, del) },
        durationMs = -1, status = Status.PENDING, expandable = true,
    ) { DiffView(diff) }
}
@Composable
private fun NoticeCard(item: ChatItem.Notice) {
    val c = Saqr.colors
    if (item.kind == ChatItem.Notice.Kind.STOPPED) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Row(Modifier.clip(CircleShape).background(c.surface2).border(1.dp, c.border, CircleShape).padding(horizontal = Sp.md, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically) {
                SIcon(Lucide.Square, size = 12.dp, tint = c.text2)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.stopped), style = Saqr.type.caption, color = c.text2)
            }
        }
        return
    }
    // v0.16 Chief mode: routine team events are a quiet pill; conflicts, failures and reassignments a warning card
    if (item.kind == ChatItem.Notice.Kind.TEAM && item.count in TEAM_PILLS) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Row(Modifier.clip(RoundedCornerShape(Radius.lg)).background(c.surface2).border(1.dp, c.border, RoundedCornerShape(Radius.lg))
                .padding(horizontal = Sp.md, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                SIcon(if (item.count == ChatItem.Notice.TEAM_STARTED) Lucide.User else Lucide.Users, size = 12.dp, tint = c.text2)
                Spacer(Modifier.width(6.dp))
                Text(teamNoticeText(item), style = Saqr.type.caption.copy(textDirection = TextDirection.Content), color = c.text2)
            }
        }
        return
    }
    // v0.17: router decisions and captured lessons are quiet pills (the audit log keeps the full line)
    // v0.18: an attached skill is a quiet pill too (the audit log keeps the full reason)
    if (item.kind == ChatItem.Notice.Kind.ROUTER || item.kind == ChatItem.Notice.Kind.LESSON || item.kind == ChatItem.Notice.Kind.SKILL) {
        val text = when (item.kind) {
            ChatItem.Notice.Kind.ROUTER -> {
                val p = item.text.split('|')
                stringResource(R.string.notice_router, p.getOrElse(0) { "" }, p.getOrElse(1) { "" }, p.getOrElse(2) { "" })
            }
            ChatItem.Notice.Kind.SKILL -> {
                val p = item.text.split('|')
                stringResource(if (item.count == 1) R.string.notice_skill_named else R.string.notice_skill_auto,
                    p.getOrElse(0) { "" }, p.getOrElse(1) { "" })
            }
            else -> stringResource(if (item.count == 1) R.string.notice_lesson_updated else R.string.notice_lesson_new, item.text)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Row(Modifier.clip(RoundedCornerShape(Radius.lg)).background(c.surface2).border(1.dp, c.border, RoundedCornerShape(Radius.lg))
                .padding(horizontal = Sp.md, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                SIcon(when (item.kind) {
                    ChatItem.Notice.Kind.ROUTER -> Lucide.Route
                    ChatItem.Notice.Kind.SKILL -> Lucide.Sparkles
                    else -> Lucide.BookMarked
                }, size = 12.dp, tint = c.text2)
                Spacer(Modifier.width(6.dp))
                Text(text, style = Saqr.type.caption.copy(textDirection = TextDirection.Content), color = c.text2)
            }
        }
        return
    }
    val error = item.kind == ChatItem.Notice.Kind.ERROR
    val fg = if (error) c.danger else c.warning
    val bg = if (error) c.danger.copy(alpha = if (c.isDark) 0.08f else 0.06f) else c.warningBg
    val border = if (error) c.danger.copy(alpha = 0.4f) else c.warningBorder
    val shape = RoundedCornerShape(Radius.lg)
    Column(Modifier.fillMaxWidth().clip(shape).background(bg).border(1.dp, border, shape).padding(Sp.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(if (error) Lucide.CircleAlert else Lucide.TriangleAlert, size = 20.dp, tint = fg)
            Spacer(Modifier.width(Sp.sm))
            Text(stringResource(if (error) R.string.notice_error else R.string.notice_system),
                style = Saqr.type.title3.copy(fontWeight = FontWeight.SemiBold), color = fg)
        }
        Spacer(Modifier.height(Sp.sm))
        val body = when (item.kind) {
            ChatItem.Notice.Kind.STEP_LIMIT -> stringResource(R.string.notice_step_limit)
            ChatItem.Notice.Kind.RESTORED -> if (item.count >= 0) stringResource(R.string.notice_checkpoint_restored, item.text, item.count.toString())
                else stringResource(R.string.notice_restored, item.text)
            ChatItem.Notice.Kind.COMPACTED -> stringResource(R.string.notice_compacted)
            ChatItem.Notice.Kind.LOOP -> stringResource(R.string.notice_loop)
            ChatItem.Notice.Kind.PLANNED -> stringResource(R.string.notice_planned, item.count.coerceAtLeast(0).toString())
            ChatItem.Notice.Kind.DESERT -> stringResource(R.string.notice_desert)
            // v0.15 autonomous core
            ChatItem.Notice.Kind.VERIFY -> stringResource(when (item.count) {
                ChatItem.Notice.VERIFY_RETRY -> R.string.notice_verify_retry
                0 -> R.string.notice_verify_passed
                1 -> R.string.notice_verify_failed
                else -> R.string.notice_verify_unverified
            })
            ChatItem.Notice.Kind.BUDGET -> stringResource(when (item.text) {
                "time" -> R.string.notice_budget_time
                "daily_cap" -> R.string.notice_spend_cap_daily
                "monthly_cap" -> R.string.notice_spend_cap_monthly
                else -> R.string.notice_budget_cost
            })
            ChatItem.Notice.Kind.FALLBACK -> stringResource(R.string.notice_fallback, item.text)
            ChatItem.Notice.Kind.TEAM -> teamNoticeText(item)
            ChatItem.Notice.Kind.ERROR -> ErrorExplainer.fromOrdinal(item.count)?.takeIf { it != ErrorExplainer.Kind.OTHER }?.let {
                stringResource(errorExplanationRes(it) ?: R.string.err_tls) + "\n\n" + item.text
            } ?: item.text
            else -> item.text
        }
        Text(body, style = Saqr.type.bodySmall.copy(color = c.text1, textDirection = TextDirection.Content))
    }
}
private val TEAM_PILLS = setOf(ChatItem.Notice.TEAM_SELECTED, ChatItem.Notice.TEAM_ESTIMATE, ChatItem.Notice.TEAM_COST, ChatItem.Notice.TEAM_STARTED)
/** v0.16: a team role's localized name. */
@Composable
internal fun roleName(role: AgentRole): String = stringResource(when (role) {
    AgentRole.CHIEF -> R.string.role_chief
    AgentRole.PLANNER -> R.string.role_planner
    AgentRole.RESEARCH -> R.string.role_research
    AgentRole.ARCHITECT -> R.string.role_architect
    AgentRole.DEVELOPER -> R.string.role_developer
    AgentRole.DEBUGGER -> R.string.role_debugger
    AgentRole.SECURITY -> R.string.role_security
    AgentRole.TESTER -> R.string.role_tester
    AgentRole.REVIEWER -> R.string.role_reviewer
    AgentRole.OPTIMIZER -> R.string.role_optimizer
    AgentRole.DOCUMENTATION -> R.string.role_documentation
    AgentRole.DEPLOYMENT -> R.string.role_deployment
})
@Composable
private fun roleNameOf(id: String): String = AgentRoles.byId(id)?.let { roleName(it) } ?: id
/** v0.16: the localized text of a Chief-mode notice (its data is in [ChatItem.Notice.text], see the TEAM_* subtypes). */
@Composable
private fun teamNoticeText(item: ChatItem.Notice): String {
    val p = item.text.split('|')
    fun at(i: Int) = p.getOrNull(i).orEmpty()
    return when (item.count) {
        ChatItem.Notice.TEAM_SELECTED -> if (item.text.isBlank()) stringResource(R.string.team_notice_no_team)
            else stringResource(R.string.team_notice_selected, item.text.split(',').map { roleNameOf(it) }.joinToString(stringResource(R.string.team_sep)))
        ChatItem.Notice.TEAM_ESTIMATE -> if (item.text.isBlank()) stringResource(R.string.team_notice_estimate_unpriced)
            else stringResource(R.string.team_notice_estimate, item.text)
        ChatItem.Notice.TEAM_COST -> {
            val names = AgentRoles.all.associateWith { roleName(it) }
            stringResource(R.string.team_notice_cost, TeamCost.line(TeamCost.decode(item.text)) { names[it] ?: it.nameEn })
        }
        ChatItem.Notice.TEAM_STARTED -> stringResource(R.string.team_notice_started, roleNameOf(at(0)), at(1))
        ChatItem.Notice.TEAM_REASSIGNED -> stringResource(R.string.team_notice_reassigned, at(1), roleNameOf(at(0)))
        ChatItem.Notice.TEAM_CONFLICT -> stringResource(R.string.team_notice_conflict, item.text)
        ChatItem.Notice.TEAM_FAILED -> stringResource(R.string.team_notice_failed, roleNameOf(at(0)), at(1), at(2))
        ChatItem.Notice.TEAM_GRAPH_FALLBACK -> stringResource(R.string.team_notice_graph_fallback)
        ChatItem.Notice.TEAM_REWORK -> stringResource(R.string.team_notice_rework, roleNameOf(at(0)), at(1))
        else -> item.text
    }
}
/** v0.7 team mode: the reviewer's verdict card (running → ok / issues / failed). */
@Composable
private fun ReviewCard(item: ChatItem.Review) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.lg)
    val (icon, fg, bg, border, titleRes) = when (item.status) {
        ChatItem.Review.ReviewStatus.RUNNING -> Quintet(Lucide.ShieldCheck, c.warning, c.warningBg, c.warningBorder, R.string.review_running)
        ChatItem.Review.ReviewStatus.OK -> Quintet(Lucide.CircleCheck, c.success, c.success.copy(alpha = if (c.isDark) 0.08f else 0.06f), c.success.copy(alpha = 0.4f), R.string.review_ok)
        ChatItem.Review.ReviewStatus.ISSUES -> Quintet(Lucide.TriangleAlert, c.warning, c.warningBg, c.warningBorder, R.string.review_issues)
        ChatItem.Review.ReviewStatus.FAILED -> Quintet(Lucide.CircleAlert, c.text3, c.surface1, c.border, R.string.review_failed)
    }
    Column(Modifier.fillMaxWidth().clip(shape).background(bg).border(1.dp, border, shape).padding(Sp.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(icon, size = 20.dp, tint = fg)
            Spacer(Modifier.width(Sp.sm))
            Text(stringResource(titleRes), style = Saqr.type.title3.copy(fontWeight = FontWeight.SemiBold), color = fg)
            Spacer(Modifier.weight(1f))
            Text(ltr(item.model), style = Saqr.type.micro, color = c.text3, maxLines = 1)
        }
        if (item.summary.isNotBlank()) {
            Spacer(Modifier.height(Sp.xs))
            Text(item.summary, style = Saqr.type.bodySmall.copy(color = c.text1, textDirection = TextDirection.Content))
        }
        if (item.issues.isNotEmpty()) {
            Spacer(Modifier.height(Sp.sm))
            item.issues.forEach { issue ->
                Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                    SIcon(Lucide.ChevronRight, size = 14.dp, tint = fg)
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text(ltr(issue.file + ":" + issue.line), style = Saqr.type.monoMicro, color = c.accentText)
                        Text(issue.comment, style = Saqr.type.bodySmall.copy(color = c.text1, textDirection = TextDirection.Content))
                    }
                }
            }
        }
    }
}
private data class Quintet(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val fg: Color, val bg: Color, val border: Color, val title: Int,
)
/** Majlis: "edit" under a user bubble; opens a dialog and resends from that message (the old branch is dropped). */
@Composable
private fun EditResend(original: String, onSubmit: (String) -> Unit) {
    val c = Saqr.colors
    var open by remember { mutableStateOf(false) }
    var draft by remember(original) { mutableStateOf(original) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Box(
            Modifier.size(48.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.msg_edit)) { draft = original; open = true },
            contentAlignment = Alignment.Center,
        ) { SIcon(Lucide.Pencil, size = 15.dp, tint = c.text3, contentDescription = stringResource(R.string.msg_edit)) }
    }
    if (open) androidx.compose.material3.AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.msg_edit_title)) },
        text = {
            androidx.compose.material3.OutlinedTextField(
                draft, { draft = it }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 8,
                textStyle = Saqr.type.body.copy(textDirection = TextDirection.Content),
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { open = false; onSubmit(draft) }, enabled = draft.isNotBlank()) { Text(stringResource(R.string.send)) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
/** "‹ 2/3 ›" under a user message that has more than one branch. 48dp targets, labelled, mirrors in RTL. */
@Composable
internal fun BranchSwitcher(current: Int, total: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    val c = Saqr.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = stringResource(R.string.branch_prev)) { onPrev() },
            contentAlignment = Alignment.Center,
        ) { SIcon(Lucide.ChevronLeft, size = 18.dp, tint = c.text2, contentDescription = stringResource(R.string.branch_prev)) }
        Text(
            stringResource(R.string.branch_position, current, total),
            style = Saqr.type.caption.copy(textDirection = TextDirection.Ltr), color = c.text2,
            modifier = Modifier.semantics { contentDescription = "$current / $total" },
        )
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = stringResource(R.string.branch_next)) { onNext() },
            contentAlignment = Alignment.Center,
        ) { SIcon(Lucide.ChevronRight, size = 18.dp, tint = c.text2, contentDescription = stringResource(R.string.branch_next)) }
    }
}

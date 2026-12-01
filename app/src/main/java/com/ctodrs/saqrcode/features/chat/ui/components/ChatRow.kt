package com.ctodrs.saqrcode.features.chat.ui.components
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.TurnCaption
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonSize
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.domain.Deliverables
import com.ctodrs.saqrcode.features.chat.domain.SourceRef
import com.ctodrs.saqrcode.features.chat.presentation.ltr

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
internal fun ReadAloud(speaking: Boolean, onClick: () -> Unit) {
    val c = Saqr.colors
    Row(Modifier.fillMaxWidth().padding(top = Sp.xxs)) {
        SaqrButton(
            stringResource(if (speaking) R.string.stop_reading else R.string.read_aloud), onClick,
            icon = if (speaking) Lucide.Square else Lucide.Volume2, variant = ButtonVariant.Text, size = ButtonSize.Small,
            tint = if (speaking) c.accentText else c.text3,
        )
    }
}

/** A turn cut off by a restart / phone shutdown, with a Resume button. */
@Composable
internal fun InterruptedCard(onResume: (() -> Unit)?) {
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
            SaqrButton(stringResource(R.string.resume_task), onResume, icon = Lucide.RotateCcw)
        }
    }
}

@Composable
internal fun ResumedPill() {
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
internal fun UserBubble(text: String) {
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
internal fun RestoreHere(onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = Sp.xxs), horizontalArrangement = Arrangement.End) {
        SaqrButton(stringResource(R.string.restore_to_here), onClick, icon = Lucide.RotateCcw, variant = ButtonVariant.Text, size = ButtonSize.Small)
    }
}

/** Majlis: "edit" under a user bubble; opens a dialog and resends from that message (the old branch is dropped). */
@Composable
internal fun EditResend(original: String, onSubmit: (String) -> Unit) {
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

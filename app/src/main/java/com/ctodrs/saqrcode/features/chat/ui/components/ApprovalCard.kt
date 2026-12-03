package com.ctodrs.saqrcode.features.chat.ui.components
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

@Composable
internal fun ApprovalCard(item: ChatItem.Approval, onDecide: (ChatItem.Approval, Boolean) -> Unit) {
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
                        ChatItem.Approval.ActionKind.APP -> R.string.app_review_title to R.string.app_review_sub // v0.1.96
                        // v0.2.12: phone, device and cloud cards speak the app's language
                        ChatItem.Approval.ActionKind.PHONE -> R.string.phone_review_title to R.string.phone_review_sub
                        ChatItem.Approval.ActionKind.DEVICE -> R.string.device_review_title to R.string.device_review_sub
                        ChatItem.Approval.ActionKind.CLOUD -> R.string.cloud_review_title to R.string.cloud_review_sub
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
            SaqrButton(stringResource(R.string.approve), { onDecide(item, true) }, Modifier.weight(1f), icon = Lucide.Check)
            SaqrButton(stringResource(R.string.reject), { onDecide(item, false) }, Modifier.weight(1f), icon = Lucide.X, variant = ButtonVariant.Secondary)
        }
    }
}

@Composable
internal fun ActionDecisionRow(item: ChatItem.Approval) {
    val c = Saqr.colors
    val ok = item.decision == true
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val icon = when (item.actionKind) {
            ChatItem.Approval.ActionKind.COMMIT -> Lucide.GitCommitHorizontal
            ChatItem.Approval.ActionKind.COMMAND, ChatItem.Approval.ActionKind.DEVICE -> Lucide.SquareTerminal
            ChatItem.Approval.ActionKind.PHONE -> Lucide.Smartphone
            ChatItem.Approval.ActionKind.CLOUD -> Lucide.CloudUpload
            ChatItem.Approval.ActionKind.PUSH -> Lucide.ArrowUpFromLine
            ChatItem.Approval.ActionKind.APP -> Lucide.Settings
        }
        SIcon(if (ok) icon else Lucide.X, size = 16.dp, tint = if (ok) c.success else c.danger)
        Spacer(Modifier.width(Sp.sm))
        Text(item.action!!.lineSequence().first(), style = Saqr.type.monoSmall, color = c.text2, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Sp.sm))
        Text(stringResource(if (ok) R.string.approved else R.string.rejected), style = Saqr.type.caption, color = if (ok) c.success else c.danger)
    }
}

package com.ctodrs.saqrcode.features.chat.ui.components
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.ltr

/** v0.7 team mode: the reviewer's verdict card (running → ok / issues / failed). */
@Composable
internal fun ReviewCard(item: ChatItem.Review) {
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

internal data class Quintet(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val fg: Color, val bg: Color, val border: Color, val title: Int,
)

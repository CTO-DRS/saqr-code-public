package com.ctodrs.saqrcode.features.coach.ui.components

import android.text.format.DateUtils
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.CoachSnapshot
import com.ctodrs.saqrcode.core.agent.SaqrCoach
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.SaqrSheet
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.coach.ui.sheets.coachStepHow
import com.ctodrs.saqrcode.features.coach.ui.sheets.coachStepIcon
import com.ctodrs.saqrcode.features.coach.ui.sheets.coachStepTitle

/** v0.13.3 مدرّب صقر · The home learning-path card: progress n/5 plus the current step. */
@Composable
fun CoachCard(snap: CoachSnapshot, progress: Map<String, Long>, onClick: () -> Unit) {
    val c = Saqr.colors
    val done = SaqrCoach.progress(snap)
    val total = SaqrCoach.STEPS.size
    val shape = RoundedCornerShape(Radius.lg)
    val cur = SaqrCoach.current(snap)
    SaqrCard(Modifier.fillMaxWidth(), onClick = onClick, padding = androidx.compose.foundation.layout.PaddingValues(Sp.lg)) {
        if (SaqrCoach.complete(snap)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) {
                    SIcon(Lucide.Rocket, size = 20.dp, tint = c.accentText)
                }
                Spacer(Modifier.width(Sp.md))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.coach_done_title), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                    progress[SaqrCoach.STEP_FIRST_BUILD]?.let { t ->
                        Text(
                            stringResource(R.string.coach_done_when, DateUtils.getRelativeTimeSpanString(t).toString()),
                            style = Saqr.type.caption, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                SIcon(Lucide.ChevronRight, size = 18.dp, tint = c.text3)
            }
        } else androidx.compose.foundation.layout.Column {
            // v0.1.96: SaqrCard is a Box — without this Column the title, bar and step stacked on top of each other
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) {
                    SIcon(Lucide.ListChecks, size = 20.dp, tint = c.accentText)
                }
                Spacer(Modifier.width(Sp.md))
                Text(stringResource(R.string.coach_card_title), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, modifier = Modifier.weight(1f))
                Tag("$done/$total", color = c.accentText, dot = false)
            }
            Spacer(Modifier.height(Sp.md))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(c.surface2)) {
                Box(Modifier.fillMaxWidth(done.toFloat() / total).height(4.dp).clip(CircleShape).background(c.accent))
            }
            cur?.let { id ->
                Spacer(Modifier.height(Sp.md))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SIcon(coachStepIcon(id), size = 15.dp, tint = c.accentText)
                    Spacer(Modifier.width(Sp.sm))
                    Text(stringResource(coachStepTitle(id)), style = Saqr.type.bodySmall.copy(fontWeight = FontWeight.Medium), color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(stringResource(coachStepHow(id)), style = Saqr.type.caption, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

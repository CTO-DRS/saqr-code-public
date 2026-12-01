package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.Budget
import com.ctodrs.saqrcode.core.agent.PlanItem
import com.ctodrs.saqrcode.designsystem.components.ProgressLine
import com.ctodrs.saqrcode.designsystem.components.Status
import com.ctodrs.saqrcode.designsystem.components.StatusIcon
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.components.shimmer
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.ChatUiState
import com.ctodrs.saqrcode.features.chat.presentation.formatTokens
import com.ctodrs.saqrcode.features.chat.presentation.formatUsd
import com.ctodrs.saqrcode.features.chat.presentation.ltr

/** Steps bar + context size + session tokens/cost. Tapping opens the usage sheet. */
@Composable
internal fun StepMeter(state: ChatUiState, onClick: () -> Unit) {
    val c = Saqr.colors
    val desc = stringResource(R.string.usage_title)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Sp.lg).clip(RoundedCornerShape(Radius.sm))
            .clickable(onClickLabel = desc, onClick = onClick).padding(horizontal = Sp.md, vertical = Sp.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProgressLine(state.step / state.maxSteps.toFloat(), Modifier.weight(1f))
        Spacer(Modifier.width(Sp.md))
        Text(stringResource(R.string.steps_n, state.step.toString()), style = Saqr.type.micro, color = c.text3, maxLines = 1)
        Spacer(Modifier.width(Sp.md))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${formatTokens(state.contextTokens)} / ${formatTokens(state.contextWindow)}", style = Saqr.type.monoMicro, color = c.text2, maxLines = 1)
                if (state.sessionTokens > 0) {
                    Text(" · " + (if (state.usageEstimated) "~" else "") + formatTokens(state.sessionTokens) +
                        (state.sessionCost?.let { " · " + formatUsd(it) } ?: ""),
                        style = Saqr.type.monoMicro, color = c.accentText, maxLines = 1)
                }
                if (state.reviewTokens > 0) {
                    Text(" · " + stringResource(R.string.meter_review) + " " + formatTokens(state.reviewTokens) +
                        (state.reviewCost?.let { " · " + formatUsd(it) } ?: ""),
                        style = Saqr.type.monoMicro, color = c.text2, maxLines = 1)
                }
            }
        }
    }
}
/**
 * v0.13.5 desert mode: a slim banner above the composer naming what still works offline.
 */
@Composable
internal fun DesertBanner() {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.md)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Sp.md, vertical = Sp.xs).clip(shape)
            .background(c.warningBg).border(1.dp, c.warningBorder, shape)
            .padding(horizontal = Sp.md, vertical = Sp.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(Lucide.WifiOff, size = 16.dp, tint = c.warning)
        Spacer(Modifier.width(Sp.sm))
        Text(stringResource(R.string.desert_banner), style = Saqr.type.caption, color = c.text1, modifier = Modifier.weight(1f))
    }
}
@Composable
internal fun BudgetBanner(state: ChatUiState, onClick: () -> Unit) {
    val c = Saqr.colors
    // v0.1.15: whichever cap is closer to its limit (or over it) shows
    val daily = state.dailyBudgetLevel
    val monthly = state.budgetLevel
    val showDaily = daily.ordinal > monthly.ordinal || (daily == monthly && daily != Budget.Level.NONE &&
        Budget.fraction(state.todaySpent, state.dailyBudget) > Budget.fraction(state.monthSpent, state.budget))
    val level = if (showDaily) daily else monthly
    val over = level == Budget.Level.OVER
    val fg = if (over) c.danger else c.warning
    val shape = RoundedCornerShape(Radius.md)
    val spent = if (showDaily) state.todaySpent else state.monthSpent
    val budget = (if (showDaily) state.dailyBudget else state.budget) ?: return
    val pct = ltr((spent / budget * 100).toInt().toString() + "%")
    val text = when {
        over && showDaily -> stringResource(R.string.budget_over_daily, ltr(formatUsd(spent)), ltr(formatUsd(budget)))
        over -> stringResource(R.string.budget_over, ltr(formatUsd(spent)), ltr(formatUsd(budget)))
        showDaily -> stringResource(R.string.budget_warn_daily, pct, ltr(formatUsd(spent)), ltr(formatUsd(budget)))
        else -> stringResource(R.string.budget_warn, pct, ltr(formatUsd(spent)), ltr(formatUsd(budget)))
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Sp.md, vertical = Sp.xs).clip(shape)
            .background(if (over) c.danger.copy(alpha = if (c.isDark) 0.10f else 0.07f) else c.warningBg)
            .border(1.dp, if (over) c.danger.copy(alpha = 0.4f) else c.warningBorder, shape)
            .clickable(onClick = onClick).padding(horizontal = Sp.md, vertical = Sp.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(if (over) Lucide.CircleAlert else Lucide.TriangleAlert, size = 16.dp, tint = fg)
        Spacer(Modifier.width(Sp.sm))
        Text(text, style = Saqr.type.caption, color = c.text1, modifier = Modifier.weight(1f))
    }
}
@Composable
fun PlanPillContent(plan: List<PlanItem>, running: Boolean, onPause: () -> Unit, title: String) {
    val c = Saqr.colors
    var open by remember { mutableStateOf(false) }
    Box {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (running) {
                Box(Modifier.minimumInteractiveComponentSize().size(32.dp).pressable(onClick = onPause).clip(CircleShape), contentAlignment = Alignment.Center) {
                    SIcon(Lucide.Pause, size = 18.dp, tint = c.text1, contentDescription = stringResource(R.string.stop))
                }
            } else Spacer(Modifier.width(Sp.sm))
            Row(
                Modifier.clip(CircleShape).clickable(role = Role.Button, enabled = plan.isNotEmpty()) { open = true }.padding(start = Sp.xs, end = Sp.sm, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (plan.isNotEmpty()) {
                    val cur = (plan.indexOfFirst { it.active }.takeIf { it >= 0 } ?: plan.count { it.done }.coerceAtMost(plan.size - 1)) + 1
                    Text(stringResource(R.string.plan_pill, cur.toString(), plan.size.toString()), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1)
                    Spacer(Modifier.width(6.dp))
                    SIcon(Lucide.ChevronDown, size = 16.dp, tint = c.text3)
                } else {
                    if (running) { Box(Modifier.size(7.dp).clip(CircleShape).background(c.accent)); Spacer(Modifier.width(Sp.sm)) }
                    Text(title, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp).then(if (running) Modifier.shimmer() else Modifier))
                }
            }
        }
        DropdownMenu(open, { open = false }, Modifier.widthIn(min = 260.dp).background(c.surface2)) {
            Text(stringResource(R.string.plan_header), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text3,
                modifier = Modifier.padding(horizontal = Sp.lg, vertical = Sp.xs))
            plan.forEach { p ->
                Row(Modifier.padding(horizontal = Sp.lg, vertical = Sp.sm), verticalAlignment = Alignment.CenterVertically) {
                    when {
                        p.done -> StatusIcon(Status.OK, 18.dp)
                        p.active && running -> StatusIcon(Status.RUNNING, 18.dp)
                        p.active -> StatusIcon(Status.PENDING, 18.dp)
                        else -> Box(Modifier.size(18.dp).clip(CircleShape).border(1.5.dp, c.borderStrong, CircleShape))
                    }
                    Spacer(Modifier.width(Sp.md))
                    Text(p.title, style = Saqr.type.bodySmall.copy(textDirection = TextDirection.Content),
                        color = if (p.done) c.text3 else c.text1, textDecoration = if (p.done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                }
            }
        }
    }
}

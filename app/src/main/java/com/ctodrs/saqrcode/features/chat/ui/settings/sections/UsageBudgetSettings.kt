package com.ctodrs.saqrcode.features.chat.ui.settings.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.FalconRouter
import com.ctodrs.saqrcode.core.agent.ModelPrice
import com.ctodrs.saqrcode.core.agent.SavingsLedger
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi
import com.ctodrs.saqrcode.features.chat.presentation.formatUsd
import com.ctodrs.saqrcode.features.chat.presentation.ltr
import java.io.File
import java.util.Locale

private fun fmtNum(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else v.toBigDecimal().stripTrailingZeros().toPlainString()
/**
 * v0.13.2 Falcon Router: the published savings number — what the routed planner / review /
 * compaction calls cost this month versus running them on the coder's model. Hidden until
 * the first routed call lands in the ledger (and unreadable rows are ignored, never guessed).
 */
@Composable
internal fun FalconSavingsRow() {
    val c = Saqr.colors
    val m = remember {
        runCatching {
            com.ctodrs.saqrcode.core.agent.SavingsLedger(java.io.File(SaqrApp.instance.filesDir, "usage/falcon.json")).month()
        }.getOrNull()
    } ?: return
    val (actual, baseline) = m
    if (baseline <= 0.0) return
    val pct = com.ctodrs.saqrcode.core.agent.FalconRouter.savingsPct(actual, baseline) ?: return
    val saved = baseline - actual
    ListRow(
        title = stringResource(R.string.falcon_savings),
        subtitle = stringResource(R.string.falcon_savings_desc,
            com.ctodrs.saqrcode.features.chat.presentation.ltr(com.ctodrs.saqrcode.features.chat.presentation.formatUsd(saved)),
            com.ctodrs.saqrcode.features.chat.presentation.ltr(com.ctodrs.saqrcode.features.chat.presentation.formatUsd(baseline))),
        icon = Lucide.TrendingDown,
        iconTint = c.success,
        trailing = { Tag(ltr(String.format(Locale.US, "%.0f%%", pct * 100)), color = c.success, dot = false) },
    )
}
@Composable
internal fun MonthlyBudgetEditor(ui: AgentSettingsUi) {
    val c = Saqr.colors
    var text by remember(ui.monthlyBudget) { mutableStateOf(ui.monthlyBudget?.let { fmtNum(it) } ?: "") }
    val savedText = stringResource(R.string.saved)
    var status by remember { mutableStateOf<String?>(null) }
    Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
        LabeledIcon(Lucide.Zap, stringResource(R.string.monthly_budget))
        Text(stringResource(R.string.monthly_budget_desc), style = Saqr.type.caption, color = c.text2)
        Row(verticalAlignment = Alignment.CenterVertically) {
            SaqrField(text, { text = it.filter { ch -> ch.isDigit() || ch == '.' }; status = null }, Modifier.weight(1f), placeholder = "10", mono = true,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(Modifier.width(Sp.sm))
            SaqrButton(stringResource(R.string.save), { ui.onBudget(text.toDoubleOrNull()?.takeIf { it > 0 }); status = savedText }, icon = Lucide.Save, variant = ButtonVariant.Text)
        }
        status?.let { Text(it, style = Saqr.type.caption, color = c.text2) }

        Spacer(Modifier.height(Sp.md))
        var dayText by remember(ui.dailyBudget) { mutableStateOf(ui.dailyBudget?.let { fmtNum(it) } ?: "") }
        LabeledIcon(Lucide.Sun, stringResource(R.string.daily_budget))
        Text(stringResource(R.string.daily_budget_desc), style = Saqr.type.caption, color = c.text2)
        Row(verticalAlignment = Alignment.CenterVertically) {
            SaqrField(dayText, { dayText = it.filter { ch -> ch.isDigit() || ch == '.' }; status = null }, Modifier.weight(1f), placeholder = "2", mono = true,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(Modifier.width(Sp.sm))
            SaqrButton(stringResource(R.string.save), { ui.onDailyBudget(dayText.toDoubleOrNull()?.takeIf { it > 0 }); status = savedText }, icon = Lucide.Save, variant = ButtonVariant.Text)
        }
    }
}
@Composable
internal fun PricesEditor(ui: AgentSettingsUi) {
    val c = Saqr.colors
    var editing by remember { mutableStateOf<ModelPrice?>(null) }
    Column(Modifier.padding(vertical = Sp.md)) {
        LabeledIcon(Lucide.Tag, stringResource(R.string.prices_title), Modifier.padding(horizontal = Sp.lg))
        Text(stringResource(R.string.prices_desc), style = Saqr.type.caption, color = c.text2, modifier = Modifier.padding(horizontal = Sp.lg, vertical = Sp.xs))
        ui.prices.forEach { p ->
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { editing = p }.padding(horizontal = Sp.lg),
                verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.model, style = Saqr.type.monoSmall, color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("$" + fmtNum(p.inputPerM) + " / $" + fmtNum(p.outputPerM), style = Saqr.type.monoSmall, color = c.text2, maxLines = 1)
                    }
                }
                Spacer(Modifier.width(Sp.sm))
                SIcon(Lucide.Pencil, size = 15.dp, tint = c.text3)
            }
        }
        SaqrButton(stringResource(R.string.add_price), { editing = ModelPrice("", 0.0, 0.0) }, Modifier.padding(horizontal = Sp.sm), icon = Lucide.Plus, variant = ButtonVariant.Text)
    }
    editing?.let { p ->
        var model by remember(p) { mutableStateOf(p.model) }
        var inp by remember(p) { mutableStateOf(fmtNum(p.inputPerM)) }
        var out by remember(p) { mutableStateOf(fmtNum(p.outputPerM)) }
        val num = { v: String -> v.filter { it.isDigit() || it == '.' } }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = c.surface1,
            title = { Text(stringResource(R.string.prices_title), style = Saqr.type.title3) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    SaqrField(model, { model = it }, label = stringResource(R.string.price_model), mono = true)
                    SaqrField(inp, { inp = num(it) }, label = stringResource(R.string.price_in), mono = true, keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    SaqrField(out, { out = num(it) }, label = stringResource(R.string.price_out), mono = true, keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    if (model.isNotBlank()) ui.onPrice(ModelPrice(model.trim(), inp.toDoubleOrNull() ?: 0.0, out.toDoubleOrNull() ?: 0.0))
                    editing = null
                }) { Text(stringResource(R.string.save), color = c.accentText) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { editing = null }) { Text(stringResource(R.string.cancel), color = c.text2) } },
        )
    }
}

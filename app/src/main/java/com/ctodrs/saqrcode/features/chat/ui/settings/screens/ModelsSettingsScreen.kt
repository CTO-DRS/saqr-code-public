package com.ctodrs.saqrcode.features.chat.ui.settings.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.RowDivider
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.rememberAgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.FalconSavingsRow
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.MonthlyBudgetEditor
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.PricesEditor
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.ProviderItem

/** Models & usage (route `settings:ai/models`): providers and keys, then usage, budget and prices. */
@Composable
fun ModelsSettingsScreen(onBack: () -> Unit) {
    ModelsSettingsContent(rememberAgentSettingsUi(onGate = {}), onBack)
}

@Composable
fun ModelsSettingsContent(ui: AgentSettingsUi, onBack: () -> Unit, initiallyExpanded: String? = null) {
    val c = Saqr.colors
    SettingsPage(stringResource(R.string.cat_models), onBack) {
        // ---- providers
        SectionLabel(stringResource(R.string.providers), Modifier.padding(top = Sp.xs))
        Group {
            Column {
                ui.providers.forEachIndexed { i, (def, cfg) ->
                    if (i > 0) RowDivider()
                    ProviderItem(def, cfg, active = ui.activeProvider == def.id, ui = ui, startOpen = initiallyExpanded == def.id)
                }
            }
        }
        Row(Modifier.padding(horizontal = Sp.xs), verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.ShieldCheck, size = 14.dp, tint = c.success)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.keys_secure_note), style = Saqr.type.caption, color = c.text3)
        }
        // ---- usage & budget
        SectionLabel(stringResource(R.string.usage_section), Modifier.padding(top = Sp.md))
        Group { MonthlyBudgetEditor(ui) }
        Group { FalconSavingsRow() }
        Group { PricesEditor(ui) }
    }
}

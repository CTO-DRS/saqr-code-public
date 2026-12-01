package com.ctodrs.saqrcode.features.chat.ui.settings.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.rememberAgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.CloudSection
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.DeviceControlSection

/**
 * Cloud & device (route `settings:ai/cloud`): the agent's cloud computer and on-phone device control.
 * The IDE drawer's «Cloud computer» opens this screen directly.
 */
@Composable
fun CloudDeviceSettingsScreen(onBack: () -> Unit) {
    CloudDeviceSettingsContent(rememberAgentSettingsUi(onGate = {}), onBack)
}

@Composable
fun CloudDeviceSettingsContent(ui: AgentSettingsUi, onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.settings_cloud_device), onBack) {
        SectionLabel(stringResource(R.string.cat_cloud), Modifier.padding(top = Sp.xs))
        CloudSection(ui.autonomy)
        SectionLabel(stringResource(R.string.cat_device), Modifier.padding(top = Sp.md))
        DeviceControlSection()
    }
}

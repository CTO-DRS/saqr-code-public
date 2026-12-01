package com.ctodrs.saqrcode.features.chat.ui.settings.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.SettingsLink
import com.ctodrs.saqrcode.designsystem.components.SettingsLinkGroup
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.shared.settings.SettingsKeys

/**
 * The AI & agent settings hub (route `settings:ai`), opened from the chat's top bar or from
 * Settings. Each row opens one of the chat feature's own settings screens.
 */
@Composable
fun AiSettingsScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    SettingsPage(stringResource(R.string.settings_ai_title), onBack) {
        SettingsLinkGroup(null, listOf(
            SettingsLink(Lucide.Cpu, stringResource(R.string.cat_models), stringResource(R.string.cat_models_d), { onOpen(SettingsKeys.AI_MODELS) }),
            SettingsLink(Lucide.Bot, stringResource(R.string.cat_agent), stringResource(R.string.cat_agent_d), { onOpen(SettingsKeys.AI_AGENT) }),
            SettingsLink(Lucide.Plug, stringResource(R.string.cat_tools), stringResource(R.string.cat_tools_d), { onOpen(SettingsKeys.AI_TOOLS) }),
            SettingsLink(Lucide.Mic, stringResource(R.string.voice_section), stringResource(R.string.settings_voice_desc), { onOpen(SettingsKeys.AI_VOICE) }),
            SettingsLink(Lucide.CloudUpload, stringResource(R.string.settings_cloud_device), stringResource(R.string.settings_cloud_device_desc), { onOpen(SettingsKeys.AI_CLOUD) }),
        ))
    }
}

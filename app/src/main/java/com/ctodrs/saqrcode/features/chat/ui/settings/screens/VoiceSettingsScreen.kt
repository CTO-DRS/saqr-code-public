package com.ctodrs.saqrcode.features.chat.ui.settings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.RowDivider
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.rememberAgentSettingsUi

/** Voice (route `settings:ai/voice`): hands-free dictation, auto-send and the recognition language. */
@Composable
fun VoiceSettingsScreen(onBack: () -> Unit) {
    VoiceSettingsContent(rememberAgentSettingsUi(onGate = {}), onBack)
}

@Composable
fun VoiceSettingsContent(ui: AgentSettingsUi, onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.voice_section), onBack) {
        Group {
            Column {
                Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                    LabeledIcon(Lucide.AudioLines, stringResource(R.string.hands_free))
                    val modes = com.ctodrs.saqrcode.core.agent.Dictation.Mode.entries
                    val cur = modes.indexOfFirst { it.key == ui.dictation }.coerceAtLeast(0)
                    Segmented(listOf(stringResource(R.string.hands_free_off), stringResource(R.string.hands_free_typing), stringResource(R.string.hands_free_wake)),
                        cur, { ui.onDictation(modes[it].key) })
                    Text(stringResource(R.string.hands_free_hint), style = Saqr.type.caption, color = Saqr.colors.text3)
                }
                RowDivider()
                ListRow(
                    title = stringResource(R.string.voice_auto_send), subtitle = stringResource(R.string.voice_auto_send_desc), icon = Lucide.Mic,
                    trailing = { SaqrSwitch(ui.voiceAutoSend, ui.onVoiceAutoSend) },
                )
                RowDivider()
                Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                    LabeledIcon(Lucide.Languages, stringResource(R.string.voice_language))
                    val tags = listOf("", com.ctodrs.saqrcode.core.agent.VoiceLocale.AR, com.ctodrs.saqrcode.core.agent.VoiceLocale.EN)
                    val cur = when { ui.voiceLang.startsWith("ar") -> 1; ui.voiceLang.startsWith("en") -> 2; else -> 0 }
                    Segmented(listOf(stringResource(R.string.voice_follow_app), stringResource(R.string.lang_ar), stringResource(R.string.lang_en)), cur, { ui.onVoiceLang(tags[it]) })
                    Text(stringResource(R.string.voice_language_hint), style = Saqr.type.caption, color = Saqr.colors.text3)
                }
            }
        }
    }
}

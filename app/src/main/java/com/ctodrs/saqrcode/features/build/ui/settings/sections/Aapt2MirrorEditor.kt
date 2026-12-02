package com.ctodrs.saqrcode.features.build.ui.settings.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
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
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.build.presentation.BuildSettingsUi

/** v0.8/v0.9: the arm64-aapt2 source — curated presets (Auto lookup / ReVanced) or a direct URL. */
@Composable
internal fun Aapt2MirrorEditor(ui: BuildSettingsUi) {
    val c = Saqr.colors
    val savedText = stringResource(R.string.saved)
    var status by remember { mutableStateOf<String?>(null) }
    val M = com.ctodrs.saqrcode.services.ondevice.Aapt2Mirrors
    val preset = remember(ui.aapt2Mirror) { M.resolve(ui.aapt2Mirror) }
    val options = listOf(M.AUTO.id, M.REVANCED.id, "custom")
    val selected = when (preset.id) {
        M.AUTO.id -> 0; M.REVANCED.id -> 1; else -> 2
    }
    var customUrl by remember(ui.aapt2Mirror) {
        mutableStateOf(if (preset.id == "custom") ui.aapt2Mirror else "")
    }
    Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
        LabeledIcon(Lucide.CloudDownload, stringResource(R.string.aapt2_mirror))
        Text(stringResource(R.string.aapt2_mirror_desc), style = Saqr.type.caption, color = c.text3)
        Segmented(
            listOf(stringResource(R.string.aapt2_preset_auto), M.REVANCED.label, stringResource(R.string.aapt2_preset_custom)),
            selected,
            { i ->
                when (options[i]) {
                    M.AUTO.id -> ui.onAapt2Mirror("")
                    M.REVANCED.id -> ui.onAapt2Mirror(M.REVANCED.id)
                    else -> if (customUrl.isNotBlank()) ui.onAapt2Mirror(customUrl)
                }
                status = savedText
            },
        )
        if (selected == 2) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SaqrField(customUrl, { customUrl = it; status = null }, Modifier.weight(1f), label = "URL",
                    placeholder = "https://…/aapt2", mono = true,
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri))
                Spacer(Modifier.width(Sp.sm))
                SaqrButton(stringResource(R.string.save), { ui.onAapt2Mirror(customUrl); status = savedText }, icon = Lucide.Save, variant = ButtonVariant.Text)
            }
        }
        status?.let { Text(it, style = Saqr.type.caption, color = c.text2) }
    }
}

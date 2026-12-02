package com.ctodrs.saqrcode.features.chat.ui.settings.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** v0.1.69: the cloud computer gets its own page (it used to hide inside the autonomy list). */
@Composable
internal fun CloudSection(ui: AutonomyUi) {
    Group {
        Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.xs)) {
            val ready = ui.cloudEnabled && ui.cloudTokenSet
            Text(stringResource(if (ready) R.string.cloud_status_ready else if (ui.cloudTokenSet) R.string.cloud_status_off else R.string.cloud_status_needs_token),
                style = Saqr.type.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Saqr.colors.text1)
            Text(stringResource(R.string.cloud_computer_about), style = Saqr.type.caption, color = Saqr.colors.text2)
        }
    }
    Group {
        Column {
            var cloudToken by remember { mutableStateOf("") }
            ListRow(stringResource(R.string.cloud_workspace), stringResource(R.string.cloud_workspace_desc), icon = Lucide.CloudUpload,
                trailing = { SaqrSwitch(ui.cloudEnabled, ui.onCloudEnabled) })
            if (ui.cloudEnabled) {
                Column(Modifier.padding(horizontal = Sp.lg, vertical = Sp.sm), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    SaqrField(cloudToken, { cloudToken = it.trim() }, label = stringResource(R.string.cloud_token),
                        placeholder = if (ui.cloudTokenSet) stringResource(R.string.cloud_token_saved) else null, mono = true,
                        supporting = stringResource(R.string.cloud_token_hint))
                    SaqrButton(stringResource(R.string.save), { ui.onCloudToken(cloudToken); cloudToken = "" })
                }
            }
        }
    }
    CloudSecretsGroup()
}
@Composable
private fun CloudSecretsGroup() {
    val store = remember { com.ctodrs.saqrcode.services.cloud.ProjectSecretStore(com.ctodrs.saqrcode.SaqrApp.instance.secure) }
    var names by remember { mutableStateOf(store.list()) }
    var name by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    val nameOk = name.isEmpty() || com.ctodrs.saqrcode.services.cloud.ProjectSecrets.validName(name)
    Group {
        Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            Text(stringResource(R.string.cloud_secrets), style = Saqr.type.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Saqr.colors.text1)
            Text(stringResource(R.string.cloud_secrets_desc), style = Saqr.type.caption, color = Saqr.colors.text2)
            names.forEach { n ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    Text(n, style = Saqr.type.body, color = Saqr.colors.text1, modifier = Modifier.weight(1f))
                    SaqrButton(stringResource(R.string.delete), { store.remove(n); names = store.list() }, variant = ButtonVariant.Secondary)
                }
            }
            SaqrField(name, { name = it.uppercase().trim() }, label = stringResource(R.string.cloud_secret_name), placeholder = "NPM_TOKEN", mono = true, isError = !nameOk)
            SaqrField(value, { value = it.trim() }, label = stringResource(R.string.cloud_secret_value), mono = true,
                visual = androidx.compose.ui.text.input.PasswordVisualTransformation())
            SaqrButton(stringResource(R.string.save), {
                if (store.put(name, value)) { name = ""; value = ""; names = store.list() }
            })
        }
    }
}

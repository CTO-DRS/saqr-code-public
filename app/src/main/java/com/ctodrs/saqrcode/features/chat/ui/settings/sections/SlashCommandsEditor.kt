package com.ctodrs.saqrcode.features.chat.ui.settings.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi

@Composable
internal fun SlashCommandsEditor(ui: AgentSettingsUi) {
    val c = Saqr.colors
    var name by remember { mutableStateOf("") }
    var template by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
        Text(stringResource(R.string.slash_desc), style = Saqr.type.caption, color = c.text2)
        ui.customCommands.forEach { cmd ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2).padding(start = Sp.md, top = Sp.xs, bottom = Sp.xs),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("/" + cmd.name, style = Saqr.type.mono.copy(fontWeight = FontWeight.SemiBold, textDirection = androidx.compose.ui.text.style.TextDirection.Ltr),
                        color = c.accentText, maxLines = 1)
                    Text(cmd.template, style = Saqr.type.caption.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content),
                        color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.minimumInteractiveComponentSize().size(44.dp).clip(CircleShape).clickable(role = Role.Button) { ui.onDeleteCommand(cmd.name) }, contentAlignment = Alignment.Center) {
                    SIcon(Lucide.Trash2, size = 17.dp, tint = c.danger, contentDescription = stringResource(R.string.delete))
                }
            }
        }
        SaqrField(name, { name = it; error = null }, label = stringResource(R.string.slash_name), placeholder = "deploy", mono = true)
        SaqrField(template, { template = it; error = null }, label = stringResource(R.string.slash_template),
            placeholder = "Build {file} and deploy it to staging. {args}", singleLine = false)
        error?.let { Text(stringResource(when (it) {
            "builtin" -> R.string.slash_err_builtin
            "duplicate" -> R.string.slash_err_duplicate
            "template" -> R.string.slash_err_template
            else -> R.string.slash_err_name
        }), style = Saqr.type.caption, color = c.danger) }
        SaqrButton(stringResource(R.string.slash_add), {
            val err = ui.onAddCommand(name, template)
            if (err == null) { name = ""; template = "" } else error = err
        }, icon = Lucide.Plus, variant = ButtonVariant.Text)
    }
}

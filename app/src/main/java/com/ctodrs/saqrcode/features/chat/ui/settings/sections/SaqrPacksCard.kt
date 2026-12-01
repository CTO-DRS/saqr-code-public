package com.ctodrs.saqrcode.features.chat.ui.settings.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalContext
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
import com.ctodrs.saqrcode.shared.util.toast

/** v0.14 skill packs: one-tap install of a .saqrpack (template + commands + rules + tools). */
@Composable
internal fun SaqrPacksCard(ui: AgentSettingsUi) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    var importJson by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<Int?>(null) }
    // v0.18: the same pipeline as the gallery — refusal reasons or an update dialog when needed
    val installer = rememberSkillInstaller(ui.skills)

    Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
        Text(stringResource(R.string.pack_hint), style = Saqr.type.caption, color = c.text2)
        ui.packs.forEach { p ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2)
                    .border(1.dp, c.border, RoundedCornerShape(Radius.sm))
                    .padding(horizontal = Sp.md, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1)
                    Text(
                        p.description.ifBlank { p.nameAr },
                        style = Saqr.type.micro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.pack_commands_n, p.commands.size) +
                            if (p.templateRef.isNotBlank()) "  ·  " + stringResource(R.string.pack_template_of, p.templateRef) else "",
                        style = Saqr.type.micro, color = c.text3, maxLines = 1,
                    )
                }
                Box(Modifier.minimumInteractiveComponentSize().size(30.dp).clip(CircleShape).clickable(role = Role.Button) { ui.onRemovePack(p.id); err = null }, contentAlignment = Alignment.Center) {
                    SIcon(Lucide.Trash2, size = 14.dp, tint = c.danger, contentDescription = stringResource(R.string.delete))
                }
            }
        }
        SaqrButton(stringResource(R.string.pack_flask_button), {
            ui.onInstallFlask(); err = null
            toast(ctx, R.string.pack_flask_toast)
        }, icon = Lucide.Package, variant = ButtonVariant.Text)
        SaqrField(importJson, { importJson = it; err = null }, label = stringResource(R.string.pack_import), placeholder = "{\"saqrpack\":1,…}", mono = true)
        SaqrButton(stringResource(R.string.pack_install), {
            installer.install(importJson, com.ctodrs.saqrcode.core.agent.skills.SkillSource.PASTE, onRefused = { err = R.string.pack_bad_json }) { ok ->
                if (ok) {
                    importJson = ""; err = null
                    toast(ctx, R.string.pack_installed)
                }
            }
        }, icon = Lucide.Upload, variant = ButtonVariant.Text)
        err?.let { Text(stringResource(it), style = Saqr.type.caption, color = c.danger) }
    }
}

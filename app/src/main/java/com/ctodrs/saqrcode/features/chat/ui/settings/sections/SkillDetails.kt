package com.ctodrs.saqrcode.features.chat.ui.settings.sections
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.AgentRoles
import com.ctodrs.saqrcode.core.agent.Risk
import com.ctodrs.saqrcode.core.agent.ToolRegistry
import com.ctodrs.saqrcode.core.agent.skills.InstalledSkill
import com.ctodrs.saqrcode.core.agent.skills.SkillManager
import com.ctodrs.saqrcode.core.agent.skills.SkillSource
import com.ctodrs.saqrcode.data.GalleryEntry
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.ui.components.roleName

@Composable
internal fun SkillDetails(
    s: InstalledSkill, arabic: Boolean, newer: GalleryEntry?, ui: SkillsUi, installer: SkillInstaller,
    onSave: (json: String, fileName: String) -> Unit, onDismiss: () -> Unit,
) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    // a private skill's export waits for an explicit yes: "share" or "save"
    var privateExport by remember { mutableStateOf<String?>(null) }
    val k = s.skill

    fun doExport(kind: String, includePrivate: Boolean) {
        val ex = SkillManager.exportOne(s, includePrivate) ?: run { privateExport = kind; return }
        if (kind == "share") shareText(ctx, "${k.id}.saqrpack", ex.json) else onSave(ex.json, "${k.id}.saqrpack")
    }

    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.Sparkles, size = 24.dp, tint = c.accentText) },
        title = { Text(k.displayName(arabic), style = Saqr.type.title2) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                if (k.description.isNotBlank()) Text(k.description, style = Saqr.type.body.copy(textDirection = TextDirection.Content), color = c.text2)
                Text(
                    listOfNotNull(
                        stringResource(R.string.skills_version, k.version),
                        k.author.takeIf { it.isNotBlank() }?.let { stringResource(R.string.skills_by, it) },
                        stringResource(sourceLabel(s.source)),
                        "$" + k.id,
                    ).joinToString("  ·  "),
                    style = Saqr.type.micro.copy(textDirection = TextDirection.Content), color = c.text3,
                )
                Text(AgentRoles.byId(k.role)?.let { stringResource(R.string.skills_role, roleName(it)) } ?: stringResource(R.string.skills_any_role),
                    style = Saqr.type.caption, color = c.text2)
                if (k.tags.isNotEmpty()) Text(k.tags.joinToString(" · "), style = Saqr.type.micro, color = c.text3)

                // permissions with their real risk tier
                Text(stringResource(R.string.skills_permissions, k.risk), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                if (k.permissions.isEmpty()) Text(stringResource(R.string.skills_no_permissions), style = Saqr.type.micro, color = c.text3)
                k.permissions.forEach { p ->
                    val risk = ToolRegistry.get(p)?.risk
                    Text("• $p — " + stringResource(if (risk == Risk.SAFE) R.string.skills_risk_safe else R.string.skills_risk_medium),
                        style = Saqr.type.micro.copy(textDirection = TextDirection.Content), color = c.text2)
                }

                if (k.changelog.isNotEmpty()) {
                    Text(stringResource(R.string.skills_changelog), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                    k.changelog.take(8).forEach { ch ->
                        Text("• ${ch.version} — ${ch.notes}", style = Saqr.type.micro.copy(textDirection = TextDirection.Content), color = c.text2)
                    }
                }

                Text(stringResource(R.string.skills_checksum), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.sha256.take(16) + "…" + s.sha256.takeLast(8), style = Saqr.type.mono, color = c.text2, modifier = Modifier.weight(1f))
                    Box(Modifier.minimumInteractiveComponentSize().size(30.dp).clip(RoundedCornerShape(Radius.sm)).clickable(role = Role.Button) {
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("sha256", s.sha256))
                        toastOf(ctx, R.string.skills_checksum_copied)
                    }, contentAlignment = Alignment.Center) { SIcon(Lucide.Copy, size = 14.dp, tint = c.text2, contentDescription = stringResource(R.string.skills_checksum)) }
                }

                Text(stringResource(R.string.skills_rating), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { n ->
                        val rateLabel = stringResource(R.string.skills_rate_n, n)
                        Box(Modifier.minimumInteractiveComponentSize().size(34.dp).clip(RoundedCornerShape(Radius.sm)).clickable(role = Role.RadioButton) { ui.onRate(k.id, if (s.rating == n) 0 else n) },
                            contentAlignment = Alignment.Center) {
                            Text(if (n <= s.rating) "★" else "☆", modifier = Modifier.semantics { contentDescription = rateLabel }, style = Saqr.type.title3, color = if (n <= s.rating) c.warning else c.text3)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.skills_enable), style = Saqr.type.body, color = c.text1, modifier = Modifier.weight(1f))
                    SaqrSwitch(s.enabled) { ui.onEnabled(k.id, it) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.skills_private), style = Saqr.type.body, color = c.text1)
                        Text(stringResource(R.string.skills_private_desc), style = Saqr.type.micro, color = c.text3)
                    }
                    SaqrSwitch(s.private) { ui.onPrivate(k.id, it) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    if (newer != null) SaqrButton(stringResource(R.string.skills_update), {
                        installer.install(newer.packJson, SkillSource.GALLERY, newer.sha256)
                    }, icon = Lucide.RefreshCw, variant = ButtonVariant.Text)
                    SaqrButton(stringResource(R.string.skills_share), { doExport("share", false) }, icon = Lucide.ArrowUpFromLine, variant = ButtonVariant.Text)
                    SaqrButton(stringResource(R.string.skills_save_file), { doExport("save", false) }, icon = Lucide.Save, variant = ButtonVariant.Text)
                    SaqrButton(stringResource(R.string.delete), { confirmDelete = true }, icon = Lucide.Trash2, variant = ButtonVariant.Text)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok), color = c.accentText) } },
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false }, containerColor = c.surface1,
        icon = { SIcon(Lucide.Trash2, size = 24.dp, tint = c.danger) },
        text = { Text(stringResource(R.string.skills_delete_q), style = Saqr.type.body) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; ui.onUninstall(k.id); onDismiss() }) { Text(stringResource(R.string.delete), color = c.danger) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
    privateExport?.let { kind ->
        AlertDialog(
            onDismissRequest = { privateExport = null }, containerColor = c.surface1,
            icon = { SIcon(Lucide.Lock, size = 24.dp, tint = c.warning) },
            text = { Text(stringResource(R.string.skills_export_private_q), style = Saqr.type.body) },
            confirmButton = { TextButton(onClick = { privateExport = null; doExport(kind, true) }) { Text(stringResource(R.string.skills_export_private_yes), color = c.accentText) } },
            dismissButton = { TextButton(onClick = { privateExport = null }) { Text(stringResource(R.string.cancel), color = c.text2) } },
        )
    }
}

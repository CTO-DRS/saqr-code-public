package com.ctodrs.saqrcode.features.chat.ui.settings.sections
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.skills.InstallPlan
import com.ctodrs.saqrcode.core.agent.skills.SkillIssue
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

@Composable
internal fun issueLabel(code: String): String = stringResource(when (code) {
    "json" -> R.string.skill_err_json
    "size" -> R.string.skill_err_size
    "empty" -> R.string.skill_err_empty
    "template" -> R.string.skill_err_template
    "path" -> R.string.skill_err_path
    "command" -> R.string.skill_err_command
    "duplicate" -> R.string.skill_err_duplicate
    "version" -> R.string.skill_err_version
    "checksum" -> R.string.skill_err_checksum
    "conflict" -> R.string.skill_err_conflict
    "tampered" -> R.string.skill_err_tampered
    "same_version_changed" -> R.string.skill_err_same_version_changed
    "downgrade" -> R.string.skill_err_downgrade
    "id" -> R.string.skill_err_id
    "name" -> R.string.skill_err_name
    "category" -> R.string.skill_err_category
    "tags" -> R.string.skill_err_tags
    "role" -> R.string.skill_err_role
    "risk" -> R.string.skill_err_risk
    "permission_unknown" -> R.string.skill_err_permission_unknown
    "permission_high" -> R.string.skill_err_permission_high
    "permission_ceiling" -> R.string.skill_err_permission_ceiling
    "injection" -> R.string.skill_err_injection
    "secret" -> R.string.skill_err_secret
    "internal_url" -> R.string.skill_err_internal_url
    "hidden_unicode" -> R.string.skill_err_hidden_unicode
    "changelog" -> R.string.skill_err_changelog
    else -> R.string.skill_err_skill
})

@Composable
internal fun IssueList(issues: List<SkillIssue>) {
    val c = Saqr.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        issues.take(12).forEach { i ->
            Row(verticalAlignment = Alignment.Top) {
                SIcon(Lucide.CircleAlert, size = 14.dp, tint = c.danger)
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(issueLabel(i.code), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                    Text(i.detail, style = Saqr.type.micro.copy(textDirection = TextDirection.Content), color = c.text3)
                }
            }
        }
    }
}

@Composable
internal fun SkillInstallDialogs(inst: SkillInstaller) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    when (val p = inst.pending) {
        is InstallPlan.Refused -> AlertDialog(
            onDismissRequest = { inst.dismiss() }, containerColor = c.surface1,
            icon = { SIcon(Lucide.ShieldCheck, size = 24.dp, tint = c.danger) },
            title = { Text(stringResource(R.string.skills_refused_title), style = Saqr.type.title2) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    Text(stringResource(R.string.skills_refused_body), style = Saqr.type.body)
                    IssueList(p.reasons.ifEmpty { listOf(SkillIssue("json", "—")) })
                }
            },
            confirmButton = { TextButton(onClick = { inst.dismiss() }) { Text(stringResource(android.R.string.ok), color = c.accentText) } },
        )
        is InstallPlan.Ready -> AlertDialog(
            onDismissRequest = { inst.dismiss() }, containerColor = c.surface1,
            icon = { SIcon(Lucide.RefreshCw, size = 24.dp, tint = c.accentText) },
            title = { Text(stringResource(R.string.skills_update_title), style = Saqr.type.title2) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                    p.updates.forEach { u ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.skills_update_body, u.skill.name, u.old.skill.version, u.skill.version),
                                style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold, textDirection = TextDirection.Content), color = c.text1)
                            if (u.changes.isEmpty()) Text(stringResource(R.string.skills_update_no_notes), style = Saqr.type.caption, color = c.text3)
                            u.changes.forEach { ch ->
                                Text("• ${ch.version} — ${ch.notes}", style = Saqr.type.caption.copy(textDirection = TextDirection.Content), color = c.text2)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    inst.confirm()
                    android.widget.Toast.makeText(ctx, R.string.skills_updated_toast, android.widget.Toast.LENGTH_SHORT).show()
                }) { Text(stringResource(R.string.skills_update_confirm), color = c.accentText) }
            },
            dismissButton = { TextButton(onClick = { inst.dismiss() }) { Text(stringResource(R.string.cancel), color = c.text2) } },
        )
        null -> Unit
    }
}

// ---------------------------------------------------------------- settings section

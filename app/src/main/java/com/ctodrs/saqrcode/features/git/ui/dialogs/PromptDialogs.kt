package com.ctodrs.saqrcode.features.git.ui.dialogs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

@Composable
fun TextPromptDialog(title: String, label: String, placeholder: String, icon: ImageVector, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    val c = Saqr.colors
    var v by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(icon, size = 24.dp, tint = c.accentText) },
        title = { Text(title, style = Saqr.type.title2) },
        text = { SaqrField(v, { v = it }, label = label, placeholder = placeholder, mono = true) },
        confirmButton = { TextButton(enabled = v.isNotBlank(), onClick = { onOk(v.trim()) }) { Text(stringResource(R.string.create), color = c.accentText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}

@Composable
internal fun RemoteDialog(onDismiss: () -> Unit, onOk: (String, String) -> Unit) {
    val c = Saqr.colors
    var name by remember { mutableStateOf("origin") }
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.Link, size = 24.dp, tint = c.accentText) },
        title = { Text(stringResource(R.string.git_add_remote), style = Saqr.type.title2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                SaqrField(name, { name = it }, label = stringResource(R.string.git_remote_name), mono = true)
                SaqrField(url, { url = it }, label = "URL", placeholder = "https://github.com/owner/repo.git", mono = true,
                    supporting = stringResource(R.string.git_remote_hint))
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && url.isNotBlank(), onClick = { onOk(name.trim(), url.trim()) }) { Text(stringResource(R.string.save), color = c.accentText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}

@Composable
fun PublishDialog(
    projectName: String,
    accounts: com.ctodrs.saqrcode.data.AccountStore,
    onDismiss: () -> Unit,
    onOk: (String, String, Boolean, String?) -> Unit,
) {
    val c = Saqr.colors
    val forgeHosts = remember { accounts.hosts().map { it.host } }
    var host by remember { mutableStateOf(if (forgeHosts.isEmpty()) "github.com" else "github.com") }
    var name by remember { mutableStateOf(projectName.lowercase()) }
    var private by remember { mutableStateOf(true) }
    var desc by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(if (host == "github.com") Lucide.Github else Lucide.Globe, size = 24.dp, tint = c.accentText) },
        title = { Text(stringResource(R.string.git_publish_title), style = Saqr.type.title2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                // v0.10: pick GitHub or one of the linked forge hosts (GitLab / Gitea).
                Segmented(
                    listOf("GitHub") + forgeHosts,
                    if (host == "github.com") 0 else 1 + forgeHosts.indexOf(host),
                    onSelect = { i -> host = if (i == 0) "github.com" else forgeHosts[i - 1] },
                )
                SaqrField(name, { name = it }, label = stringResource(R.string.git_repo_name), mono = true)
                SaqrField(desc, { desc = it }, label = stringResource(R.string.git_repo_desc))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SIcon(Lucide.Lock, size = 16.dp, tint = c.text2)
                    Spacer(Modifier.width(Sp.sm))
                    Text(stringResource(R.string.git_private), style = Saqr.type.body, color = c.text1, modifier = Modifier.weight(1f))
                    SaqrSwitch(private) { private = it }
                }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onOk(host, name.trim(), private, desc.ifBlank { null }) }) { Text(stringResource(R.string.git_publish), color = c.accentText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}

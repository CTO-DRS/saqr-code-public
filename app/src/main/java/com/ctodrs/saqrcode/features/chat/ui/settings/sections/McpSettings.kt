package com.ctodrs.saqrcode.features.chat.ui.settings.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.PrimaryButton
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi

/** v0.11: stdio MCP servers — name + one-line command (+ optional K=V env lines). */
object McpStdioSettings {
    fun validate(
        name: String, command: String,
        existing: List<com.ctodrs.saqrcode.services.mcp.McpStdio.StdioServer>,
    ): String? = when {
        name.isBlank() -> "The server needs a name."
        com.ctodrs.saqrcode.services.mcp.McpStdio.validateCommand(command) != null -> "The command must be one non-empty shell line."
        existing.any { it.name.equals(name.trim(), ignoreCase = true) } -> "A server with this name already exists."
        else -> null
    }

    @Composable
    operator fun invoke(ui: AgentSettingsUi) {
        val c = Saqr.colors
        var name by remember { mutableStateOf("") }
        var command by remember { mutableStateOf("") }
        var env by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
            LabeledIcon(Lucide.SquareTerminal, stringResource(R.string.mcp_stdio_add))
            Text(stringResource(R.string.mcp_stdio_desc), style = Saqr.type.caption, color = Saqr.colors.text3)
            SaqrField(value = name, onChange = { name = it }, label = stringResource(R.string.mcp_name))
            SaqrField(value = command, onChange = { command = it }, label = stringResource(R.string.mcp_stdio_command), mono = true)
            SaqrField(value = env, onChange = { env = it }, label = stringResource(R.string.mcp_stdio_env), mono = true, singleLine = false)
            err?.let { Text(it, style = Saqr.type.caption, color = Saqr.colors.danger) }
            PrimaryButton(stringResource(R.string.add), {
                err = ui.onMcpStdioAdd(name, command, env)
                if (err == null) { name = ""; command = ""; env = "" }
            })
        }
    }
}
object McpSettings {
    fun validate(name: String, url: String, existing: List<com.ctodrs.saqrcode.services.mcp.Mcp.Server>): String? = when {
        name.isBlank() -> "The server needs a name."
        url.isBlank() -> "The server needs a URL."
        !url.trim().startsWith("https://") -> "The URL must start with https://"
        existing.any { it.name.equals(name.trim(), ignoreCase = true) } -> "A server with this name already exists."
        else -> null
    }

    @Composable
    operator fun invoke(ui: AgentSettingsUi) {
        val c = Saqr.colors
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var auth by remember { mutableStateOf("") }
        var status by remember { mutableStateOf<String?>(null) }
        val addedText = stringResource(R.string.mcp_added)
        Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            LabeledIcon(Lucide.Plug, stringResource(R.string.mcp_add))
            Text(stringResource(R.string.mcp_add_desc), style = Saqr.type.caption, color = c.text3)
            SaqrField(name, { name = it; status = null }, label = stringResource(R.string.mcp_name), placeholder = "context7")
            SaqrField(url, { url = it; status = null }, label = "URL", placeholder = "https://mcp.example.com/mcp", mono = true,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri))
            SaqrField(auth, { auth = it; status = null }, label = stringResource(R.string.mcp_auth),
                placeholder = "Bearer … (optional)", mono = true, visual = PasswordVisualTransformation(),
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton(stringResource(R.string.mcp_add_btn), {
                    val err = ui.onMcpAdd(name, url, auth)
                    if (err == null) {
                        name = ""; url = ""; auth = ""; status = addedText
                    } else status = err
                }, icon = Lucide.Plus)
            }
            status?.let { Text(it, style = Saqr.type.caption, color = c.text2) }
        }
    }
}

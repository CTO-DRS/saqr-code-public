package com.ctodrs.saqrcode.features.chat.ui.settings.sections
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v0.9 · مستعرض أدوات MCP · MCP tools browser: lists a server's tools and lets the user run
 * one manually with hand-edited JSON arguments. Purely a Settings-side helper — the agent's own
 * tool wiring is untouched.
 */
@Composable
internal fun McpToolsBrowser(
    server: com.ctodrs.saqrcode.services.mcp.Mcp.Server,
    auth: String?,
    disabledFor: (String) -> Boolean = { false },
    onToggleTool: (String, Boolean) -> Unit = { _, _ -> },
    oauthCfg: com.ctodrs.saqrcode.services.mcp.McpOAuth.Config? = null,
    oauthTokens: com.ctodrs.saqrcode.services.mcp.McpOAuth.Tokens? = null,
    onSaveOAuth: (com.ctodrs.saqrcode.services.mcp.McpOAuth.Config) -> Unit = {},
    onRemoveOAuth: () -> Unit = {},
    onStartOAuth: (com.ctodrs.saqrcode.services.mcp.McpOAuth.Pending) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val c = Saqr.colors
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var tools by remember { mutableStateOf<List<com.ctodrs.saqrcode.services.mcp.Mcp.Tool>>(emptyList()) }
    var openTool by remember { mutableStateOf<String?>(null) }
    var argsText by remember { mutableStateOf("{}") }
    var runResult by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }

    fun load() {
        loading = true; error = null; tools = emptyList()
        scope.launch {
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val client = com.ctodrs.saqrcode.services.mcp.McpClient(server.copy(authHeader = auth))
                client.listTools() to client.endpointError
            }
            val (list, err) = result
            if (list == null) error = err ?: "server unreachable"
            else tools = list
            loading = false
        }
    }
    androidx.compose.runtime.LaunchedEffect(server.name) { load() }

    fun run(toolName: String) {
        running = true; runResult = null
        val parsed = runCatching { org.json.JSONObject(argsText) }.getOrElse { e ->
            running = false; runResult = "Error: invalid JSON — " + e.message; return
        }
        scope.launch {
            val out = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val client = com.ctodrs.saqrcode.services.mcp.McpClient(server.copy(authHeader = auth))
                client.callTool(com.ctodrs.saqrcode.services.mcp.Mcp.splitToolName(toolName)?.second ?: toolName, parsed)
            }
            runResult = out
            running = false
        }
    }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface1,
        title = { Text(stringResource(R.string.mcp_tools_title, server.name), style = Saqr.type.title3) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                Text(server.url, style = Saqr.type.monoSmall, color = c.text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                // v0.14.1: OAuth (PKCE) sign-in for protected servers, right above the tool list.
                McpOAuthSection(
                    server = server,
                    cfg = oauthCfg,
                    tokens = oauthTokens,
                    onSave = onSaveOAuth,
                    onRemove = onRemoveOAuth,
                    onStart = onStartOAuth,
                )
                when {
                    loading -> Text("…", style = Saqr.type.caption, color = c.text3)
                    error != null -> Column {
                        Text(error!!, style = Saqr.type.caption, color = c.danger)
                        SaqrButton(stringResource(R.string.mcp_tools_retry), { load() }, icon = Lucide.RefreshCw, variant = ButtonVariant.Text)
                    }
                    tools.isEmpty() -> Text(stringResource(R.string.mcp_tools_empty), style = Saqr.type.caption, color = c.text3)
                    else -> tools.forEach { t ->
                        val raw = com.ctodrs.saqrcode.services.mcp.Mcp.splitToolName(t.name)?.second ?: t.name
                        val disabled = disabledFor(raw)
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2)
                                .padding(horizontal = Sp.md, vertical = Sp.xs),
                        ) {
                            Row(Modifier.fillMaxWidth().clickable {
                                openTool = if (openTool == t.name) null else t.name
                                argsText = com.ctodrs.saqrcode.services.mcp.Mcp.sampleArgs(t.inputSchema).toString()
                                runResult = null
                            }, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    t.name,
                                    style = Saqr.type.monoSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (disabled) c.text3 else c.accentText,
                                    modifier = Modifier.weight(1f),
                                )
                                // v0.10: hide/show this tool for the agent (allow/deny per server).
                                Box(Modifier.minimumInteractiveComponentSize().size(34.dp).clip(CircleShape).clickable(role = Role.Button) { onToggleTool(raw, !disabled) }, contentAlignment = Alignment.Center) {
                                    SIcon(if (disabled) Lucide.EyeOff else Lucide.Eye, size = 15.dp, tint = if (disabled) c.text3 else c.text2)
                                }
                                Spacer(Modifier.width(Sp.xs))
                                SIcon(Lucide.ChevronDown, size = 14.dp, tint = c.text3)
                            }
                            if (disabled) {
                                Text(stringResource(R.string.mcp_tool_hidden), style = Saqr.type.caption, color = c.text3)
                            }
                            Text(t.description, style = Saqr.type.caption, color = c.text2, maxLines = if (openTool == t.name) 6 else 2, overflow = TextOverflow.Ellipsis)
                            if (openTool == t.name) {
                                Text(com.ctodrs.saqrcode.services.mcp.Mcp.describeSchema(t.inputSchema), style = Saqr.type.caption, color = c.text3)
                                SaqrField(argsText, { argsText = it; runResult = null }, label = stringResource(R.string.mcp_args),
                                    placeholder = "{}", mono = true, singleLine = false)
                                Row(horizontalArrangement = Arrangement.spacedBy(Sp.xs), verticalAlignment = Alignment.CenterVertically) {
                                    SaqrButton(stringResource(R.string.mcp_run), { run(t.name) }, icon = Lucide.Play, enabled = !running, variant = ButtonVariant.Text)
                                    if (running) Text("…", style = Saqr.type.caption, color = c.text3)
                                }
                                runResult?.let {
                                    Text(it, style = Saqr.type.monoSmall, color = if (it.startsWith("Error:")) c.danger else c.text2, maxLines = 10, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.close), color = c.accentText) }
        },
    )
}

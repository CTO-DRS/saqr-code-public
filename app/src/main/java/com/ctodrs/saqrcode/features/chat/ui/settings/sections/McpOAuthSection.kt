package com.ctodrs.saqrcode.features.chat.ui.settings.sections
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
 * v0.14.1 · قسم OAuth داخل مستعرض الخادم · OAuth (PKCE) section of the MCP tools browser:
 * paste a client id (and optionally scopes / manual endpoints), tap sign in — Saqr discovers
 * the endpoints from the server's metadata, persists the config, saves the pending PKCE flow
 * and opens the system browser; the redirect lands on [com.ctodrs.saqrcode.OAuthCallbackActivity]
 * which exchanges the code and stores the tokens. A connected server shows a status line with
 * «sign in again» and «disconnect».
 */
@Composable
internal fun McpOAuthSection(
    server: com.ctodrs.saqrcode.services.mcp.Mcp.Server,
    cfg: com.ctodrs.saqrcode.services.mcp.McpOAuth.Config?,
    tokens: com.ctodrs.saqrcode.services.mcp.McpOAuth.Tokens?,
    onSave: (com.ctodrs.saqrcode.services.mcp.McpOAuth.Config) -> Unit,
    onRemove: () -> Unit,
    onStart: (com.ctodrs.saqrcode.services.mcp.McpOAuth.Pending) -> Unit,
) {
    val c = Saqr.colors
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var clientId by remember(server.name) { mutableStateOf(cfg?.clientId ?: "") }
    var scopes by remember(server.name) { mutableStateOf(cfg?.scopes?.joinToString(" ") ?: "") }
    var authUrl by remember(server.name) { mutableStateOf(cfg?.authUrl ?: "") }
    var tokenUrl by remember(server.name) { mutableStateOf(cfg?.tokenUrl ?: "") }
    var status by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    val discoveringText = stringResource(R.string.mcp_oauth_discovering)
    val discoverFailText = stringResource(R.string.mcp_oauth_discover_fail)
    val openingText = stringResource(R.string.mcp_oauth_opening)
    val needClientText = stringResource(R.string.mcp_oauth_need_client)
    val oauth = com.ctodrs.saqrcode.services.mcp.McpOAuth

    fun signIn() {
        val id = clientId.trim()
        if (id.isEmpty()) { status = needClientText; return }
        working = true; status = discoveringText
        scope.launch {
            // v0.14.1: endpoints come from the server's metadata; pasted overrides win.
            val discovered = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.ctodrs.saqrcode.services.mcp.McpOAuthHttp.discoverEndpoints(server.url) }.getOrNull()
            }
            val au = authUrl.trim().ifEmpty { discovered?.authorizationEndpoint }
            val tu = tokenUrl.trim().ifEmpty { discovered?.tokenEndpoint }
            if (au == null || tu == null) {
                working = false
                status = discoverFailText
                return@launch
            }
            val sc = (scopes.trim().ifEmpty { discovered?.scopes?.joinToString(" ") }).orEmpty()
            val config = com.ctodrs.saqrcode.services.mcp.McpOAuth.Config(id, sc.split(Regex("[\\s,]+")).filter { it.isNotBlank() }, au, tu, server.url)
            val state = oauth.newState()
            val verifier = oauth.codeVerifier()
            onStart(com.ctodrs.saqrcode.services.mcp.McpOAuth.Pending(server.name, state, verifier, id, oauth.REDIRECT_URI, tu, server.url))
            onSave(config)
            val url = oauth.authorizeUrl(au, id, oauth.REDIRECT_URI, oauth.codeChallenge(verifier), state, config.scopes, server.url)
            status = openingText
            runCatching {
                ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            working = false
        }
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2).padding(Sp.md),
        verticalArrangement = Arrangement.spacedBy(Sp.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.KeyRound, size = 15.dp, tint = c.accentText)
            Spacer(Modifier.width(Sp.xs))
            Text(stringResource(R.string.mcp_oauth_title), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
        }
        Text(stringResource(R.string.mcp_oauth_hint), style = Saqr.type.caption, color = c.text3)
        tokens?.let {
            val expired = oauth.needsRefresh(it, System.currentTimeMillis())
            Text(
                stringResource(if (expired) R.string.mcp_oauth_status_expired else R.string.mcp_oauth_status_valid),
                style = Saqr.type.caption,
                color = if (expired) c.danger else c.success,
            )
        }
        SaqrField(clientId, { clientId = it; status = null }, label = stringResource(R.string.mcp_oauth_client_id), mono = true)
        SaqrField(scopes, { scopes = it; status = null }, label = stringResource(R.string.mcp_oauth_scopes), mono = true)
        SaqrField(authUrl, { authUrl = it; status = null }, label = stringResource(R.string.mcp_oauth_endpoint_auth),
            placeholder = "https://…/authorize", mono = true,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri))
        SaqrField(tokenUrl, { tokenUrl = it; status = null }, label = stringResource(R.string.mcp_oauth_endpoint_token),
            placeholder = "https://…/token", mono = true,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri))
        Row(horizontalArrangement = Arrangement.spacedBy(Sp.xs), verticalAlignment = Alignment.CenterVertically) {
            SaqrButton(
                stringResource(if (cfg == null) R.string.mcp_oauth_connect else R.string.mcp_oauth_reconnect),
                { signIn() },
                icon = Lucide.KeyRound,
                enabled = !working, variant = ButtonVariant.Text,
            )
            if (cfg != null) {
                SaqrButton(stringResource(R.string.mcp_oauth_disconnect), onRemove, icon = Lucide.Trash2, variant = ButtonVariant.Text)
            }
        }
        if (working) Text("…", style = Saqr.type.caption, color = c.text3)
        status?.let { Text(it, style = Saqr.type.caption, color = c.text2) }
    }
}

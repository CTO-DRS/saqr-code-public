package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences
import com.ctodrs.saqrcode.data.SecureStore

/** MCP servers (HTTP + stdio), auth headers, OAuth and hidden tools. Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface McpPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private val secure: SecureStore get() = handle.secure
    private fun bump() = handle.bump()

    /** v0.8: MCP servers (name + URL); their auth headers live in [SecureStore]. */
    var mcpServers: List<com.ctodrs.saqrcode.services.mcp.Mcp.Server>
        get() = com.ctodrs.saqrcode.services.mcp.Mcp.decodeConfig(prefs.getString("mcp_servers", null))
        set(v) { prefs.edit().putString("mcp_servers", com.ctodrs.saqrcode.services.mcp.Mcp.encodeConfig(v)).apply(); bump() }

    /** v0.8: auth header value for an MCP server ("Bearer …" or any header text), encrypted. */
    fun mcpAuth(serverName: String): String? = secure.get("mcp_auth_" + com.ctodrs.saqrcode.services.mcp.Mcp.slugify(serverName))

    fun setMcpAuth(serverName: String, value: String?) {
        secure.put("mcp_auth_" + com.ctodrs.saqrcode.services.mcp.Mcp.slugify(serverName), value)
    }

    /** v0.14.1: per-server OAuth config (client id, scopes, endpoints) keyed by slug — non-secret. */
    var mcpOAuthJson: String
        get() = prefs.getString("mcp_oauth_configs", "") ?: ""
        set(v) { prefs.edit().putString("mcp_oauth_configs", v).apply(); bump() }

    fun mcpOAuthConfig(serverName: String): com.ctodrs.saqrcode.services.mcp.McpOAuth.Config? =
        com.ctodrs.saqrcode.services.mcp.McpOAuth.decodeConfigs(mcpOAuthJson)[com.ctodrs.saqrcode.services.mcp.Mcp.slugify(serverName)]

    fun setMcpOAuthConfig(serverName: String, cfg: com.ctodrs.saqrcode.services.mcp.McpOAuth.Config?) {
        val slug = com.ctodrs.saqrcode.services.mcp.Mcp.slugify(serverName)
        val cur = com.ctodrs.saqrcode.services.mcp.McpOAuth.decodeConfigs(mcpOAuthJson)
        mcpOAuthJson = com.ctodrs.saqrcode.services.mcp.McpOAuth.encodeConfigs(if (cfg == null) cur - slug else cur + (slug to cfg))
    }

    /** v0.14.1: the OAuth token set of a server — lives encrypted in [SecureStore]. */
    fun mcpTokens(serverName: String): com.ctodrs.saqrcode.services.mcp.McpOAuth.Tokens? =
        com.ctodrs.saqrcode.services.mcp.McpOAuth.decodeTokens(secure.get("mcp_oauth_" + com.ctodrs.saqrcode.services.mcp.Mcp.slugify(serverName)))

    fun setMcpTokens(serverName: String, tokens: com.ctodrs.saqrcode.services.mcp.McpOAuth.Tokens?) {
        secure.put("mcp_oauth_" + com.ctodrs.saqrcode.services.mcp.Mcp.slugify(serverName), tokens?.let { com.ctodrs.saqrcode.services.mcp.McpOAuth.encodeTokens(it) })
    }

    /** v0.14.1: in-flight PKCE flows persisted by state so the callback activity finds them. */
    var mcpOAuthPendingJson: String
        get() = prefs.getString("mcp_oauth_pending", "") ?: ""
        set(v) { prefs.edit().putString("mcp_oauth_pending", v).apply(); bump() }

    fun setMcpOAuthPending(pending: com.ctodrs.saqrcode.services.mcp.McpOAuth.Pending) {
        mcpOAuthPendingJson = com.ctodrs.saqrcode.services.mcp.McpOAuth.encodePending(
            com.ctodrs.saqrcode.services.mcp.McpOAuth.decodePending(mcpOAuthPendingJson) + (pending.state to pending))
    }

    fun mcpOAuthPending(state: String): com.ctodrs.saqrcode.services.mcp.McpOAuth.Pending? =
        com.ctodrs.saqrcode.services.mcp.McpOAuth.decodePending(mcpOAuthPendingJson)[state]

    fun clearMcpOAuthPending(state: String) {
        mcpOAuthPendingJson = com.ctodrs.saqrcode.services.mcp.McpOAuth.encodePending(
            com.ctodrs.saqrcode.services.mcp.McpOAuth.decodePending(mcpOAuthPendingJson) - state)
    }

    /**
     * v0.14.1: the Authorization header for a server — live OAuth tokens first, the
     * manual auth header second (also the fallback while tokens are expired).
     */
    fun mcpAuthHeader(serverName: String): String? {
        if (mcpOAuthConfig(serverName) != null) {
            mcpTokens(serverName)?.let { t ->
                if (!com.ctodrs.saqrcode.services.mcp.McpOAuth.needsRefresh(t, System.currentTimeMillis())) {
                    return com.ctodrs.saqrcode.services.mcp.McpOAuth.bearerOf(t)
                }
            }
        }
        return mcpAuth(serverName)
    }

    /** v0.10: MCP tools hidden from the agent, keyed by server slug → raw tool names. */
    var mcpDisabledTools: Map<String, Set<String>>
        get() = com.ctodrs.saqrcode.services.mcp.Mcp.decodeDisabled(prefs.getString("mcp_disabled", null))
        set(v) { prefs.edit().putString("mcp_disabled", com.ctodrs.saqrcode.services.mcp.Mcp.encodeDisabled(v)).apply(); bump() }

    fun setMcpToolDisabled(serverName: String, rawTool: String, disabled: Boolean) {
        val slug = com.ctodrs.saqrcode.services.mcp.Mcp.slugify(serverName)
        val cur = mcpDisabledTools
        val forServer = cur[slug].orEmpty().toMutableSet()
        if (disabled) forServer.add(rawTool) else forServer.remove(rawTool)
        mcpDisabledTools = if (forServer.isEmpty()) cur - slug else cur + (slug to forServer)
    }

    fun mcpToolDisabled(serverName: String, rawTool: String): Boolean =
        mcpDisabledTools[com.ctodrs.saqrcode.services.mcp.Mcp.slugify(serverName)]?.contains(rawTool) == true

    /** v0.11: MCP servers speaking stdio, run inside the terminal env (proot or /system/bin/sh). */
    var mcpStdioServers: List<com.ctodrs.saqrcode.services.mcp.McpStdio.StdioServer>
        get() = com.ctodrs.saqrcode.services.mcp.McpStdio.decodeConfig(prefs.getString("mcp_stdio_servers", null))
        set(v) { prefs.edit().putString("mcp_stdio_servers", com.ctodrs.saqrcode.services.mcp.McpStdio.encodeConfig(v)).apply(); bump() }
}

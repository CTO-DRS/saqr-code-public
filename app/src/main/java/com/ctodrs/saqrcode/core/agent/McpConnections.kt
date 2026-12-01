package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.core.agent.AgentSession.Companion.MAX_MCP_SERVERS
import com.ctodrs.saqrcode.data.SettingsStore
import com.ctodrs.saqrcode.services.ai.ToolSpec
import com.ctodrs.saqrcode.services.mcp.Mcp
import com.ctodrs.saqrcode.services.mcp.McpClient
import com.ctodrs.saqrcode.services.mcp.McpOAuthRuntime
import com.ctodrs.saqrcode.services.mcp.McpStdio
import com.ctodrs.saqrcode.services.mcp.McpStdioClient
import com.ctodrs.saqrcode.services.terminal.LinuxEnv
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * v0.8 / v0.11: the MCP connections of one [AgentSession] turn — HTTP servers and stdio child
 * processes — and the tools they expose. Connected once per turn ([refresh]), closed on [reset].
 */
internal class McpConnections(
    private val settings: SettingsStore,
    private val linux: LinuxEnv,
    private val projectDir: File,
) {
    /** MCP tools discovered for the current turn (empty in single mode or when no server). */
    var specs: List<ToolSpec> = emptyList()
        private set
    private var clients: List<Pair<Mcp.Server, McpClient>> = emptyList()

    /** v0.11: stdio MCP servers, one child process each (created per turn, closed on reset). */
    private var stdioClients: List<Pair<McpStdio.StdioServer, McpStdioClient>> = emptyList()

    /** Forget this turn's tools and close the stdio child processes. */
    fun reset() {
        specs = emptyList(); clients = emptyList()
        stdioClients.forEach { runCatching { it.second.close() } }; stdioClients = emptyList()
    }

    /** v0.8: connects to the user's MCP servers once per turn and collects their tools.
     *  v0.11: HTTP servers first, then stdio servers, sharing the same [MAX_MCP_SERVERS] budget.
     *  Problems are reported through [notice]; returns true when any server contributed tools. */
    suspend fun refresh(notice: (String) -> Unit): Boolean {
        reset()
        val servers = settings.mcpServers.take(MAX_MCP_SERVERS)
        var budget = MAX_MCP_SERVERS - servers.size
        if (servers.isEmpty() && settings.mcpStdioServers.isEmpty()) return false
        var anyOk = false
        for (s in servers) {
            // v0.13.5 desert mode: remote servers are skipped (with a notice) instead of timing out one by one.
            if (DesertState.active) {
                notice(
                    "MCP \u201c${s.name}\u201d: desert mode is active (no network) — its tools are skipped this turn.",
                )
                continue
            }
            // v0.14.1 OAuth: refresh a token that is about to expire (best effort) before connecting.
            if (settings.mcpOAuthConfig(s.name) != null) McpOAuthRuntime.maybeRefresh(settings, s.name)
            val cl = McpClient(Mcp.Server(s.name, s.url, settings.mcpAuthHeader(s.name)))
            val tools = withContext(Dispatchers.IO) { runCatching { cl.listTools() }.getOrNull() }
            if (tools == null || tools.isEmpty()) {
                notice(
                    // v0.14.1: an unauthorized server names the way out instead of a bare HTTP error.
                    if (cl.unauthorized) "MCP “${s.name}”: ${cl.endpointError} — sign in again from Settings → MCP servers."
                    else "MCP “${s.name}”: ${cl.endpointError ?: "no tools found"} — its tools are skipped this turn.",
                )
                continue
            }
            // v0.10: the user may hide specific tools of this server from the agent.
            val visible = Mcp.filterTools(tools, settings.mcpDisabledTools[s.slug].orEmpty())
            val hidden = tools.size - visible.size
            if (hidden > 0) {
                notice(
                    "MCP “${s.name}”: $hidden tool(s) hidden by you (Settings → MCP).",
                )
            }
            if (visible.isEmpty()) continue
            clients += s to cl
            specs = specs + visible.map { ToolSpec(it.name, it.description, it.inputSchema) }
            anyOk = true
        }
        // v0.11: stdio servers through the terminal env (proot Linux when installed)
        for (s in settings.mcpStdioServers.take(budget)) {
            val cl = McpStdioClient(s, linux, projectDir)
            val started = withContext(Dispatchers.IO) { runCatching { cl.start() }.getOrDefault(false) }
            val tools = if (started) withContext(Dispatchers.IO) { runCatching { cl.listTools() }.getOrNull() } else null
            if (tools == null || tools.isEmpty()) {
                runCatching { cl.close() }
                notice(
                    "MCP “${s.name}” (stdio): ${cl.endpointError ?: "no tools found"} — its tools are skipped this turn.",
                )
                continue
            }
            val visible = Mcp.filterTools(tools, settings.mcpDisabledTools[s.slug].orEmpty())
            if (visible.isEmpty()) { runCatching { cl.close() }; continue }
            stdioClients += s to cl
            specs = specs + visible.map { ToolSpec(it.name, it.description, it.inputSchema) }
            anyOk = true
        }
        return anyOk
    }

    /** Executes one `mcp_<server>_<tool>` call against the matching client (HTTP or stdio). */
    suspend fun run(full: String, a: JSONObject): String = withContext(Dispatchers.IO) {
        val (slug, tool) = Mcp.splitToolName(full)
            ?: return@withContext "Error: malformed MCP tool name '$full' (expected mcp_<server>_<tool>)"
        val http = clients.firstOrNull { it.first.slug == slug }?.second
        val stdio = if (http == null) stdioClients.firstOrNull { it.first.slug == slug }?.second else null
        // v0.13.5 desert mode: remote (HTTP) servers are cloud-bound; local stdio servers keep working.
        if (http != null && DesertState.active) return@withContext DesertMode.toolMessage(DesertMode.Feature.MCP_REMOTE)
        if (http == null && stdio == null) {
            return@withContext "Error: MCP server '$slug' is not connected this turn. Tell the user to check Settings → MCP servers."
        }
        // v0.10 defense in depth: a tool hidden by the user is refused even if the model calls it.
        if (tool in settings.mcpDisabledTools[slug].orEmpty()) {
            return@withContext "Error: tool '$tool' is disabled by the user for this MCP server. Do not retry it."
        }
        return@withContext if (http != null) http.callTool(tool, a) else stdio!!.callTool(tool, a)
    }
}

/** v0.8: connects to the user's MCP servers once per turn and collects their tools (notices land in the chat). */
internal suspend fun AgentSession.refreshMcpTools() {
    if (mcp.refresh { items += ChatItem.Notice(it, isError = false, kind = ChatItem.Notice.Kind.MCP) }) markDirty()
}

/** Executes one `mcp_<server>_<tool>` call against the matching client (HTTP or stdio). */
internal suspend fun AgentSession.runMcpTool(full: String, a: JSONObject): String = mcp.run(full, a)

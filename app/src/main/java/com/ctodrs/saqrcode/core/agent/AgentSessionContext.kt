package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.core.agent.AgentSession.Companion.IMAGE_CHARS
import com.ctodrs.saqrcode.core.agent.AgentSession.Companion.MAX_CONTEXT_CHARS
import com.ctodrs.saqrcode.core.agent.memory.SessionMemory
import com.ctodrs.saqrcode.services.ai.ModelClient
import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.StreamListener

// Model context: history rebuild, trimming, size estimates and compaction.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/** The model's history from the items: with `sessionSummary` on, the rolling summary replaces the old turns. */
internal fun AgentSession.rebuildHistory(): List<Msg> =
    if (settings.sessionSummary) SessionMemory.rebuild(items, sessionSummary) else HistoryRebuilder.rebuild(items)

/** Keep the context bounded: shrink old tool outputs first. */
internal fun AgentSession.trimHistory() {
    var total = history.sumOf { size(it) }
    var i = 0
    while (total > MAX_CONTEXT_CHARS && i < history.size - 6) {
        val m = history[i]
        if (m is Msg.ToolResult && m.content.length > 300) {
            total -= m.content.length - 60
            history[i] = m.copy(content = m.content.take(60) + "…[old output trimmed]")
        }
        i++
    }
}

internal fun AgentSession.size(m: Msg) = when (m) {
    is Msg.User -> m.text.length + m.images.size * IMAGE_CHARS
    is Msg.Assistant -> m.text.length + m.toolCalls.sumOf { it.argsJson.length }
    is Msg.ToolResult -> m.content.length
}

/**
 * v0.13.2: the compaction client — the coder's own unless Falcon Router found a cheaper
 * capable model for summarising (compaction has no explicit per-stage pick).
 */
internal fun AgentSession.compactClient(coderLlm: ModelClient, coderModel: String): Triple<ModelClient, String, Boolean> {
    val (model, routed) = stageModel(FalconRouter.Stage.COMPACTOR, "")
    if (model == coderModel) return Triple(coderLlm, coderModel, false)
    return Triple(clientFor(model), model, routed)
}

/** v0.7: summarise the oldest context into one note once it passes the threshold. */
internal suspend fun AgentSession.maybeCompact(llm: ModelClient, model: String, routed: Boolean = false) {
    if (!settings.autoCompact) return
    val chars = history.sumOf { size(it) }.toLong()
    if (!ContextCompactor.needsCompact(chars, history.size)) return
    val cut = ContextCompactor.cutIndex(history) ?: return
    hooks.onActivity(projectName, step, RunActivity.forTool("compact", ""))
    val rendered = ContextCompactor.renderForSummary(history.subList(0, cut))
    val out = runCatching {
        llm.complete(ContextCompactor.SUMMARY_SYSTEM, listOf(Msg.User(rendered)), emptyList(), object : StreamListener {
            override fun onText(delta: String) {}
        })
    }.getOrNull() ?: return
    val used = out.usage ?: UsageParser.estimate(rendered.length, out.text.length)
    recordUsage(model, used)
    if (routed) recordSavings(model, used)
    val summary = out.text.trim()
    if (summary.length < 60) return
    val compacted = ContextCompactor.apply(history, cut, summary)
    history.clear(); history.addAll(compacted)
    items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.COMPACTED)
    markDirty()
}

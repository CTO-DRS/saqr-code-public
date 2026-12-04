package com.ctodrs.saqrcode.core.agent

// Session save/restore: applying a saved session, snapshotting it, resetting state.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

internal fun AgentSession.applySession(d: SessionData) {
    sessionId = d.meta.id; sessionTitle = d.meta.title; titleAuto = d.meta.autoTitle; sessionCreated = d.meta.createdAt
    items.clear(); items.addAll(d.items)
    plan.clear(); plan.addAll(d.plan)
    touched.clear(); touched.addAll(d.touched)
    sessionUsage.clear(); sessionUsage.putAll(d.usage)
    sessionSummary = d.summary
    step = 0; contextTokens = 0; currentUser = null; pendingNote = null; usageVersion++
    pendingReview = null; reviewRounds = 0; loopPrints.clear(); loopNudged = false
    reviewUsage.clear(); plannerUsage.clear(); mcp.reset()
    knownFiles.clear() // v0.2.12: files on disk may have changed since; read them again before editing
    // checkpoints that no longer exist lose their "Restore to here"
    val cps = runCatching { checkpoints.list().map { it.id }.toSet() }.getOrDefault(emptySet())
    items.filterIsInstance<ChatItem.User>().forEach { if (it.checkpointId != null && it.checkpointId !in cps) it.checkpointId = null }
    SessionRepair.repair(items, keepAskPending = true)
    history.clear(); history.addAll(HistoryRebuilder.rebuild(items))
    interrupted = d.active && SessionRepair.pendingAsk(items) == null
    if (interrupted && items.lastOrNull().let { it !is ChatItem.Notice || it.kind != ChatItem.Notice.Kind.INTERRUPTED }) {
        items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.INTERRUPTED)
    }
}

internal fun AgentSession.snapshot(active: Boolean = running): SessionData {
    val msgs = items.count { it is ChatItem.User || (it is ChatItem.Assistant && it.text.isNotBlank()) }
    val preview = (items.lastOrNull { it is ChatItem.Assistant && it.text.isNotBlank() } as? ChatItem.Assistant)?.text
        ?.let { SessionTitles.auto(it.lineSequence().firstOrNull { l -> l.isNotBlank() }.orEmpty()) }.orEmpty()
    val meta = SessionMeta(sessionId, sessionTitle, titleAuto, sessionCreated, System.currentTimeMillis(), msgs, preview)
    return SessionData(meta, items.toList(), plan.toList(), touched.toList(), sessionUsage.toMap(), active, sessionSummary)
}

internal fun AgentSession.resetState() {
    pendingAsk.clear(); items.clear(); history.clear(); touched.clear(); plan.clear(); step = 0; contextTokens = 0
    sessionUsage.clear(); currentUser = null; pendingNote = null; usageVersion++; interrupted = false
    sessionSummary = null
    pendingReview = null; reviewRounds = 0; loopPrints.clear(); loopNudged = false
    reviewUsage.clear(); plannerUsage.clear(); mcp.reset()
    knownFiles.clear() // v0.2.12: files on disk may have changed since; read them again before editing
}

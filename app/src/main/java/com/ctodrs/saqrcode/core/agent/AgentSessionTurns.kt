package com.ctodrs.saqrcode.core.agent

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Turn lifecycle: start/finish a run on the session scope, rewind-and-resend, the offline notice.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

internal fun AgentSession.rewindAndSend(idx: Int, prompt: String, display: String, images: List<ImagePart>, note: String): Boolean {
    val b = BranchOps.fork(items, idx)
    pendingAsk.clear(); plan.clear()
    knownFiles.clear() // v0.2.12: the rewind note asks the model to re-read files before editing them
    pendingNote = note
    markDirty()
    send(prompt, display, images)
    if (!BranchOps.attach(items, idx, b)) { BranchOps.undo(items, b); return false }
    return true
}

internal fun AgentSession.startTurn(resume: Boolean = false) {
    running = true
    step = 0
    beginTask(resume)
    hooks.onTurnStart(projectName)
    task?.let { hooks.onTask(projectName, it.id, it.goal, resume && it.startedAt < runStartedAt) } // SAQR AI phase 1
    saveNow(blocking = true) // "active" is on disk before any network call
    var outcome = RunOutcome(RunOutcome.Kind.DONE)
    job = scope.launch {
        try {
            outcome = loop()
            // v0.17: the turn is finished — a stop or failure while summarising must not relabel it
            try { rollSessionSummary() } catch (_: CancellationException) {} catch (_: Exception) {}
        }
        catch (e: CancellationException) { items += ChatItem.Notice("⏹", kind = ChatItem.Notice.Kind.STOPPED); outcome = RunOutcome(RunOutcome.Kind.STOPPED) }
        catch (e: Exception) {
            val msg = safeMsg(e.message ?: e.toString())
            items += ChatItem.Notice(msg, isError = true, count = ErrorExplainer.classify(e).ordinal); outcome = RunOutcome(RunOutcome.Kind.ERROR, msg)
        }
        finally {
            runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                // v0.1.65: no sandbox outlives a turn — SAQR AI phase 5: unless the user holds the shared machine
                hooks.cloudHub?.endTurn(projectName, projectName) ?: cloud?.close()
            } }
            endTask(outcome)
            items.filterIsInstance<ChatItem.Approval>().filter { it.decision == null }.forEach { it.deferred.cancel(); it.decision = false }
            items.filterIsInstance<ChatItem.AskUser>().filter { it.status == ChatItem.AskUser.Status.PENDING && !it.restored }.forEach {
                it.status = ChatItem.AskUser.Status.CANCELLED; it.deferred.cancel(); pendingAsk.clear()
            }
            items.filterIsInstance<ChatItem.Assistant>().forEach { it.streaming = false }
            items.filterIsInstance<ChatItem.Tool>().filter { it.result == null }.forEach {
                it.ok = false; it.result = "(stopped)"; it.durationMs = System.currentTimeMillis() - it.createdAt
            }
            running = false
            pendingReview = null
            saveNow()
            hooks.onTurnEnd(projectName, outcome.withStats(runStats()))
            // v0.1.83: queued follow-ups run only after a clean finish; anything else drops them
            val nextPrompt = if (outcome.kind == RunOutcome.Kind.DONE && !DesertState.active) promptQueue.next() else null
            if (nextPrompt == null) promptQueue.clear()
            queuedCount = promptQueue.size
            if (nextPrompt != null) send(nextPrompt)
        }
    }
}

/**
 * v0.13.5 desert mode: a send refused offline lands as one DESERT notice
 * (localized in the chat UI); repeated sends do not stack duplicate cards.
 */
internal fun AgentSession.desertNotice() {
    val last = items.lastOrNull() as? ChatItem.Notice
    if (last?.kind == ChatItem.Notice.Kind.DESERT) return
    items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.DESERT)
    markDirty()
}

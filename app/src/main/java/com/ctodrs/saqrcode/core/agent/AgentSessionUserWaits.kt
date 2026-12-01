package com.ctodrs.saqrcode.core.agent

import org.json.JSONObject

// Waiting on the user: ask_user cards and approval cards (wait time is excluded from active time).
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

internal suspend fun AgentSession.askUser(a: JSONObject?, callId: String): String {
    val req = AskUserTool.parse(a)
        ?: return "Error: ask_user needs a non-empty `questions` array; each question needs `id`, `prompt` and `kind`."
    val card = ChatItem.AskUser(req, a.toString(), callId = callId)
    items += card
    saveNow() // the open question survives the process
    hooks.onWaiting(projectName, RunWait.forAsk(req))
    persistTask(TaskState.Status.WAITING_APPROVAL)
    val t0 = System.currentTimeMillis()
    return card.deferred.await().also { waitMs += System.currentTimeMillis() - t0; persistTask(TaskState.Status.RUNNING) }
}

/** Wait on an approval card, telling the runtime (notification) while it is open. */
internal suspend fun AgentSession.awaitApproval(card: ChatItem.Approval, kind: RunWait.Kind, detail: String): Boolean {
    saveNow()
    hooks.onWaiting(projectName, RunWait(kind, detail.take(200)))
    persistTask(TaskState.Status.WAITING_APPROVAL)
    val t0 = System.currentTimeMillis()
    return card.deferred.await().also {
        card.durationMs = System.currentTimeMillis() - card.createdAt
        waitMs += System.currentTimeMillis() - t0
        persistTask(TaskState.Status.RUNNING)
    }
}

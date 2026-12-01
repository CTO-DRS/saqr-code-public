package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.core.agent.AgentSession.Companion.MAX_REVIEW_ROUNDS
import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.StreamListener

// Team-mode reviewer pass and its automatic checks.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/** v0.7 team mode: one reviewer call over the last applied batch (max [MAX_REVIEW_ROUNDS] per turn). */
internal suspend fun AgentSession.runReview() {
    val changes = pendingReview ?: return
    pendingReview = null
    if (reviewRounds >= MAX_REVIEW_ROUNDS) return
    reviewRounds++
    hooks.onActivity(projectName, step, RunActivity.forTool("review", "diff"))
    val (model, routed) = stageModel(FalconRouter.Stage.REVIEWER, settings.reviewModel)
    val card = ChatItem.Review(model)
    items += card
    markDirty()
    val diff = Reviewer.diffOf(changes)
    // v0.8: automatic checks (lint/tests) run before the reviewer and join its context
    val checks = if (settings.reviewAutoTests) collectChecks() else null
    val req = Reviewer.buildRequest(currentUser?.text ?: "", diff, checks)
    val out = runCatching {
        val rl = clientFor(model)
        rl.complete(Reviewer.SYSTEM, listOf(Msg.User(req)), emptyList(), object : StreamListener {
            override fun onText(delta: String) {}
        })
    }
    out.onSuccess { turn ->
        val used = turn.usage ?: UsageParser.estimate(req.length, turn.text.length)
        recordUsage(model, used)
        reviewUsage[model] = (reviewUsage[model] ?: Usage.ZERO) + used // v0.8: shown separately
        if (routed) recordSavings(model, used)
        val report = Reviewer.parse(turn.text)
        card.finish(report)
        history += Msg.User(
            when {
                report == null -> "[Reviewer] The review returned an unreadable answer; continue with your best judgement."
                report.ok -> "[Reviewer] OK — ${report.summary.ifBlank { "changes look correct" }}"
                else -> Reviewer.feedbackMessage(report)
            },
        )
    }
    out.onFailure { e ->
        card.finish(null)
        history += Msg.User("[Reviewer] The review call failed (${safeMsg(e.message ?: "error").take(120)}); continue with your best judgement.")
    }
    markDirty()
}

/**
 * v0.8: quick automatic checks for the reviewer — lint always (cheap), tests only when a
 * runner exists. Failures of the helper functions never block the review itself.
 */
internal suspend fun AgentSession.collectChecks(): String? {
    if (!linux.ready) return null
    val results = ArrayList<Pair<String, String>>()
    runCatching { lintProject().takeIf { it.isNotBlank() } }?.getOrNull()?.let { results += "lint" to it }
    runCatching { runProjectTests(timeoutSec = 120) }.getOrNull()
        ?.takeIf { it.isNotBlank() && !it.contains("No test runner detected") }?.let { results += "tests" to it }
    return Reviewer.checksSection(results)
}

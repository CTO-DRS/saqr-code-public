package com.ctodrs.saqrcode.core.agent.routing

import com.ctodrs.saqrcode.core.agent.Chief

/**
 * SAQR AI · phase 3 · the router's decision as one line for the parent chat's model, sent with the
 * user's message. The model stays the voice of the conversation; the router tells it where the work
 * belongs (delegate to a project, ask first, use app_control). Null = nothing to add (plain chat).
 */
object RouteHint {
    fun forParent(r: Route): String? {
        val confirm = when (r.approval) {
            ApprovalNeed.DESTRUCTIVE -> " It is destructive or outward: confirm with the user in words before anything else."
            ApprovalNeed.COST -> " It uses cloud minutes: confirm with the user first."
            else -> ""
        }
        val c = r.clarify
        return when {
            c != null -> "SAQR AI router: the request is unclear. Before acting, ask the user one question: \"${c.question}\" " +
                "(options: ${c.options.joinToString(" / ") { it.second }}). Do not start any work until they answer."
            r.delegates -> "SAQR AI router: ${r.capability.id} work for project '${r.project}' (intent ${r.intent.id}" +
                (if (r.roles.isNotEmpty()) ", team ${r.roles.joinToString(", ") { it.id }}" else "") + "). " +
                "Delegate it with app_control action=handoff project='${r.project}' and a clear, self-contained request " +
                "(goal, requirements, constraints); do not do the coding here. The project's progress and approvals show in this chat." + confirm
            r.intent == Chief.Intent.NEW_PROJECT -> "SAQR AI router: a new project. Create it with app_control new_project (pick the template), " +
                "then hand the work to it with app_control handoff." + confirm
            r.venue == Venue.PROJECT && r.project == null -> "SAQR AI router: project work, but there are no projects yet: offer to create one." + confirm
            r.capability == Capability.APP_CONTROL -> "SAQR AI router: a change to the Saqr app itself: use app_control (the user approves on its card)."
            r.capability == Capability.CLOUD -> "SAQR AI router: work for the cloud computer." + confirm
            confirm.isNotEmpty() -> "SAQR AI router:$confirm"
            else -> null
        }
    }
}

package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.services.ai.ModelClient
import com.ctodrs.saqrcode.services.ai.Providers

// Model routing: Falcon Router stage picks, the smart router, role models and their clients.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/**
 * v0.13.2 Falcon Router: the model for a light stage. The user's explicit pick wins;
 * otherwise the router picks the cheapest capable model when enabled (and provably
 * cheaper); otherwise the coder's model. Returns (model, routed).
 */
internal fun AgentSession.stageModel(stage: FalconRouter.Stage, explicit: String): Pair<String, Boolean> {
    if (explicit.isNotBlank()) return explicit to false
    if (settings.smartRouter) {
        val tier = if (stage == FalconRouter.Stage.REVIEWER) ModelTier.INDEPENDENT_REVIEW else ModelTier.CHEAP
        val d = smartRoute(tier, stage.name.lowercase(), needsTools = false)
        return d.target.model to d.routed
    }
    if (!settings.falconRouter) {
        val def = Providers.byId(settings.activeProvider)
        return settings.config(def.id).model to false
    }
    val def = Providers.byId(settings.activeProvider)
    val cfg = settings.config(def.id)
    val picked = FalconRouter.pick(stage, cfg.model, (def.suggestedModels + cfg.model).distinct(), settings.prices())
    return if (picked != null) picked to true else cfg.model to false
}

internal fun AgentSession.smartRoute(tier: ModelTier, label: String, needsVision: Boolean = false, contextTokens: Int = 0,
                       needsTools: Boolean = true, log: Boolean = true): RouteDecision {
    val primary = RouteTarget(settings.activeProvider, settings.config(settings.activeProvider).model)
    val req = RouteRequest(tier, primary, needsVision, needsTools, contextTokens,
        avoid = if (tier == ModelTier.INDEPENDENT_REVIEW) primary else null)
    val d = SmartRouter.route(req, settings.routableProviders(), settings.prices(), settings.visionOverrides, settings.fallbackModel)
    routeProviders[d.target.model] = d.target.provider
    if (log) logRoute(label, d)
    return d
}

/** Every decision goes to the audit log; a routed one (not the user's coder model) also gets one compact chat notice. */
internal fun AgentSession.logRoute(label: String, d: RouteDecision) {
    val line = SmartRouter.logLine(label, d)
    audit("router", Risk.SAFE, AuditEntry.Decision.AUTO, true, 0, line)
    if (d.routed && line != lastRouteNotice) {
        lastRouteNotice = line
        items += ChatItem.Notice("$label|${d.target.label}|${d.reason}", kind = ChatItem.Notice.Kind.ROUTER)
        markDirty()
    }
}

/** A client for [model] on the provider the router picked it from (the active provider otherwise). */
internal fun AgentSession.clientFor(model: String): ModelClient {
    val def = Providers.byId(routeProviders[model] ?: settings.activeProvider)
    val cfg = settings.config(def.id)
    return modelFactory.create(def, cfg.baseUrl, model, settings.apiKey(def.id))
}

/** (model, routed) for [role]: the tier's explicit pick, else Falcon Router, else the coder's model. */
internal fun AgentSession.roleModel(role: AgentRole, log: Boolean = true): Pair<String, Boolean> {
    if (settings.smartRouter) {
        val explicit = when {
            role.tier == ModelTier.INDEPENDENT_REVIEW -> settings.reviewModel
            role == AgentRole.PLANNER || role == AgentRole.CHIEF -> settings.plannerModel
            else -> ""
        }
        if (explicit.isNotBlank()) return explicit.trim() to false
        val d = smartRoute(role.tier, role.id, needsTools = role.kind == AgentRole.Kind.WORKER || role.kind == AgentRole.Kind.READER, log = log)
        return d.target.model to d.routed
    }
    val def = Providers.byId(settings.activeProvider)
    val cfg = settings.config(def.id)
    return AgentRoles.modelFor(role, cfg.model, settings.reviewModel, settings.plannerModel, settings.falconRouter,
        (def.suggestedModels + cfg.model).distinct(), settings.prices())
}

internal fun AgentSession.roleClient(role: AgentRole): Triple<ModelClient, String, Boolean> {
    val (m, routed) = roleModel(role)
    val coder = chiefCoderLlm
    if (coder != null && m == chiefCoderModel) return Triple(coder, chiefCoderModel, false)
    return Triple(clientFor(m), m, routed)
}

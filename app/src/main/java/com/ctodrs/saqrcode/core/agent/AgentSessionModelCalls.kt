package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.services.ai.ModelClient
import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.Providers
import com.ctodrs.saqrcode.services.ai.StreamListener
import com.ctodrs.saqrcode.services.ai.ToolSpec
import com.ctodrs.saqrcode.services.ai.Turn
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Model calls: the coder client and one streamed step with retry and failover.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

internal fun AgentSession.client(): Pair<ModelClient, String> {
    val id = settings.activeProvider
    val def = Providers.byId(id)
    val cfg = settings.config(id)
    require(cfg.model.isNotBlank()) { "No model selected for ${def.displayName}" }
    return modelFactory.create(def, cfg.baseUrl, cfg.model, settings.apiKey(id)) to cfg.model
}

/**
 * v0.15: one model step with resilience. A transient failure (429/5xx/timeout/network) is
 * retried once after a short backoff (`retryLlm`); if it fails again and the user picked a
 * fallback model on an already-configured provider, the step runs there with a notice.
 * Anything else — a bad key, a 400, a cancelled turn — surfaces exactly as before.
 */
internal suspend fun AgentSession.completeStep(
    llm: ModelClient, model: String, sys: String, msgs: List<Msg>, tools: List<ToolSpec>, bubble: ChatItem.Assistant,
): Pair<Turn, String> {
    val streamed = StringBuffer()
    val listener = object : StreamListener {
        override fun onText(delta: String) {
            streamed.append(delta)
            scope.launch { bubble.text = streamed.toString() }
        }
        override fun onModelSwitch(from: String, to: String) {
            items += ChatItem.Notice(to, kind = ChatItem.Notice.Kind.FALLBACK)
            audit("router", Risk.SAFE, AuditEntry.Decision.AUTO, true, 0, "crowllm ${from.take(40)} → ${to.take(40)}")
        }
    }
    fun reset() { streamed.setLength(0); bubble.text = "" }
    var last: Exception
    try {
        return llm.complete(sys, msgs, tools, listener) to model
    } catch (e: CancellationException) { throw e } catch (e: Exception) {
        if (!LlmRetry.isRetryable(e)) throw e
        last = e
    }
    if (settings.retryLlm) {
        delay(LlmRetry.backoffMs(0))
        reset()
        try {
            return llm.complete(sys, msgs, tools, listener) to model
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            if (!LlmRetry.isRetryable(e)) throw e
            last = e
        }
    }
    // v0.17 smart router: walk a failover chain (the user's fallback first, then capable alternatives on other providers)
    if (settings.smartRouter) {
        val failing = RouteTarget(routeProviders[model] ?: settings.activeProvider, model)
        val needsVision = (msgs.lastOrNull { it is Msg.User } as Msg.User?)?.images?.isNotEmpty() == true
        val req = RouteRequest(ModelTier.STRONG, failing, needsVision, tools.isNotEmpty(), ((sys.length + msgs.sumOf { size(it) }) / 3.6).toInt())
        val available = settings.routableProviders()
        val chain = SmartRouter.failoverChain(failing, req, SmartRouter.candidates(available, settings.prices(), settings.visionOverrides),
            settings.fallbackModel, available)
        if (chain.isEmpty()) throw last
        items += ChatItem.Notice(chain.first().label, kind = ChatItem.Notice.Kind.FALLBACK)
        audit("router", Risk.SAFE, AuditEntry.Decision.AUTO, true, 0, "failover ${failing.label} → ${chain.first().label} (${(last.message ?: "error").take(80)})")
        reset()
        val (turn, used) = Failover.run(chain, onSwitch = { from, to, e ->
            items += ChatItem.Notice(to.label, kind = ChatItem.Notice.Kind.FALLBACK)
            audit("router", Risk.SAFE, AuditEntry.Decision.AUTO, true, 0, "failover ${from.label} → ${to.label} (${safeMsg(e.message ?: "error").take(80)})")
            reset()
        }) { t ->
            routeProviders[t.model] = t.provider
            clientFor(t.model).complete(sys, msgs, tools, listener)
        }
        return turn to used.model
    }
    val primary = settings.activeProvider
    val fb = LlmRetry.usable(settings.fallbackModel, primary, model) { settings.providerConfigured(it) } ?: throw last
    val fdef = Providers.all.firstOrNull { it.id == fb.provider } ?: throw last
    val fcfg = settings.config(fdef.id)
    items += ChatItem.Notice(fb.label, kind = ChatItem.Notice.Kind.FALLBACK)
    reset()
    val fl = modelFactory.create(fdef, fcfg.baseUrl, fb.model, settings.apiKey(fdef.id))
    return fl.complete(sys, msgs, tools, listener) to fb.model
}

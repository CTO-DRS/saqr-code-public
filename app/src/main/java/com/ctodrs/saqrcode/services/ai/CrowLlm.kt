package com.ctodrs.saqrcode.services.ai

import kotlinx.coroutines.delay
import kotlin.coroutines.cancellation.CancellationException

/**
 * v0.1.89 · CrowLLM: a free OpenAI-compatible service with community-run backends. It is flaky
 * (429, sporadic 401, 5xx on the same key), so the provider walks an ordered list of free
 * coding-capable models. Prompts are not private on this service; the settings note says so.
 */
object CrowLlm {
    const val ID = "crowllm"
    const val BASE_URL = "https://crowllm.com/v1"

    /** Best coding model first; qwen3-14b:free is the known-good last resort. */
    val CHAIN = listOf(
        "deepseek-v4-flash-0731:free",
        "qwen3.8-flash-next:free",
        "glm-5.3-flash:free",
        "qwen3-14b:free",
    )

    /** The picked model first, then the rest of the chain, no duplicates. */
    fun chainFor(model: String): List<String> =
        if (model.isBlank()) CHAIN else (listOf(model) + CHAIN.filter { it != model })

    /** Errors where another model may succeed: rate limit, auth blips, server errors, unknown model, empty reply, network. */
    fun shouldFailover(e: Throwable): Boolean {
        if (e is CancellationException) return false
        if (e is LlmException) {
            val code = Regex("""^HTTP (\d{3})""").find(e.message.orEmpty())?.groupValues?.get(1)?.toIntOrNull()
                ?: return true
            return code == 401 || code == 403 || code == 404 || code == 408 || code == 400 || code == 429 || code in 500..599
        }
        return e is java.io.IOException
    }
}

/** Tries each model in order; moves on when one fails before it streamed anything. */
class CrowFailoverClient(
    private val models: List<String>,
    private val make: (String) -> ModelClient,
    private val pauseMs: Long = 800,
) : ModelClient {
    override suspend fun complete(system: String, messages: List<Msg>, tools: List<ToolSpec>, l: StreamListener): Turn {
        var last: Exception? = null
        for ((i, m) in models.withIndex()) {
            var started = false
            val guard = object : StreamListener {
                override fun onText(delta: String) { started = true; l.onText(delta) }
                override fun onToolStart(name: String) { started = true; l.onToolStart(name) }
                override fun onModelSwitch(from: String, to: String) = l.onModelSwitch(from, to)
            }
            try {
                return make(m).complete(system, messages, tools, guard)
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                last = e
                if (started || !CrowLlm.shouldFailover(e)) throw e
                if (i < models.lastIndex) {
                    l.onModelSwitch(m, models[i + 1])
                    if (pauseMs > 0) delay(pauseMs)
                }
            }
        }
        throw last ?: LlmException("CrowLLM: no models")
    }
}

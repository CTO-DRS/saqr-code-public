package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.services.ai.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class V0189CrowFailoverTest {
    private class L : StreamListener { val sb = StringBuilder(); override fun onText(delta: String) { sb.append(delta) } }
    private fun client(calls: MutableList<String>, behave: (String) -> Turn) = CrowFailoverClient(CrowLlm.chainFor("deepseek-v4-flash-0731:free"), { m ->
        object : ModelClient { override suspend fun complete(system: String, messages: List<Msg>, tools: List<ToolSpec>, l: StreamListener): Turn { calls += m; return behave(m) } }
    }, pauseMs = 0)

    @Test fun `chain puts the pick first without duplicates`() {
        val c = CrowLlm.chainFor("glm-5.3-flash:free")
        assertEquals("glm-5.3-flash:free", c.first()); assertEquals(c.size, c.toSet().size); assertTrue(c.contains("qwen3-14b:free"))
        assertEquals(CrowLlm.CHAIN, CrowLlm.chainFor(""))
    }
    @Test fun `429 then 401 then success walks the chain`() = runBlocking {
        val calls = mutableListOf<String>()
        val t = client(calls) { m -> when (calls.size) { 1 -> throw LlmException("HTTP 429: rate"); 2 -> throw LlmException("HTTP 401: bad"); else -> Turn("ok", emptyList(), "stop") } }
            .complete("s", emptyList(), emptyList(), L())
        assertEquals("ok", t.text); assertEquals(3, calls.size)
    }
    @Test fun `all failing rethrows the last error`() {
        val calls = mutableListOf<String>()
        try { runBlocking { client(calls) { throw LlmException("HTTP 503: down") }.complete("s", emptyList(), emptyList(), L()) }; fail() }
        catch (e: LlmException) { assertEquals(CrowLlm.CHAIN.size, calls.size) }
    }
    @Test fun `no failover once text has streamed`() {
        val calls = mutableListOf<String>()
        val l = L()
        try { runBlocking { CrowFailoverClient(CrowLlm.CHAIN, { _ -> object : ModelClient { override suspend fun complete(system: String, messages: List<Msg>, tools: List<ToolSpec>, l: StreamListener): Turn { calls += "x"; l.onText("hi"); throw LlmException("HTTP 500: x") } } }, 0).complete("s", emptyList(), emptyList(), l) }; fail() }
        catch (e: LlmException) { assertEquals(1, calls.size) }
    }
    @Test fun `provider is registered and other providers unaffected`() {
        assertEquals("https://crowllm.com/v1", Providers.byId("crowllm").defaultBaseUrl)
        assertTrue(CrowLlm.shouldFailover(LlmException("HTTP 429: x")) && !CrowLlm.shouldFailover(LlmException("HTTP 200: odd")))
    }
}

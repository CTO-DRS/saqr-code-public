package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.LlmRetry
import com.ctodrs.saqrcode.services.ai.*
import org.junit.Assert.*
import org.junit.Test

/** A stream that dies mid tool call is a retryable error, not a half-run tool. */
class V0190StreamCutTest {
    private class L : StreamListener { override fun onText(delta: String) {} }
    @Test fun `openai tool call without finish is cut off`() {
        val a = OpenAiFormat.StreamAccumulator(L())
        a.onData("""{"choices":[{"delta":{"tool_calls":[{"index":0,"id":"c","function":{"name":"read_file","arguments":"{\"pa"}}]}}]}""")
        assertTrue(a.cutOff())
        a.onData("""{"choices":[{"delta":{},"finish_reason":"tool_calls"}]}""")
        assertFalse(a.cutOff())
    }
    @Test fun `plain text without finish is not cut off`() {
        val a = OpenAiFormat.StreamAccumulator(L())
        a.onData("""{"choices":[{"delta":{"content":"hi"}}]}""")
        assertFalse(a.cutOff())
    }
    @Test fun `anthropic tool_use without stop is cut off`() {
        val a = AnthropicFormat.StreamAccumulator(L())
        a.onEvent("content_block_start", """{"type":"content_block_start","index":0,"content_block":{"type":"tool_use","id":"t","name":"list_files","input":{}}}""")
        assertTrue(a.cutOff())
        a.onEvent("message_delta", """{"type":"message_delta","delta":{"stop_reason":"tool_use"}}""")
        assertFalse(a.cutOff())
    }
    @Test fun `the cut message is retryable and failover-worthy`() {
        val e = LlmException(STREAM_CUT)
        assertTrue(LlmRetry.isRetryable(e))
        assertTrue(CrowLlm.shouldFailover(e))
    }
}

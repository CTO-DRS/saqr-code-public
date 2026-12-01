package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.SmallTalk
import com.ctodrs.saqrcode.core.agent.SystemPrompt
import org.junit.Assert.*
import org.junit.Test

class V0185SmallTalkTest {
    @Test fun greetingsAreSmallTalk() {
        listOf("مرحبا", "مرحباً", "مرحبا!", "السلام عليكم", "هلا", "Hello", "hi!", "Thanks", "شكرا", "  hey  ", "أهلاً").forEach {
            assertTrue(it, SmallTalk.isSmallTalk(it))
        }
    }
    @Test fun tasksAreNot() {
        listOf("مرحبا اصنع لي تطبيقا", "hello, fix the login bug", "fix app.js", "/clear", "@app.js hi", "build a todo app", "").forEach {
            assertFalse(it, SmallTalk.isSmallTalk(it))
        }
        assertFalse(SmallTalk.isSmallTalk("hi", hasImages = true))
    }
}

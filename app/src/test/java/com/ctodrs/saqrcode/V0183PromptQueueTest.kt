package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.PromptQueue
import org.junit.Assert.*
import org.junit.Test

class V0183PromptQueueTest {
    @Test fun ordersAndTrims() {
        val q = PromptQueue()
        assertTrue(q.add("  a ")); assertTrue(q.add("b"))
        assertEquals(listOf("a", "b"), q.list())
        assertEquals("a", q.next()); assertEquals("b", q.next()); assertNull(q.next())
    }
    @Test fun refusesBlankAndOverflow() {
        val q = PromptQueue(2)
        assertFalse(q.add("   ")); assertTrue(q.add("1")); assertTrue(q.add("2")); assertFalse(q.add("3"))
        assertEquals(2, q.size)
    }
    @Test fun clearsAndRemoves() {
        val q = PromptQueue(); q.add("a"); q.add("b"); q.add("c")
        q.removeAt(1); assertEquals(listOf("a", "c"), q.list()); q.removeAt(9)
        q.clear(); assertEquals(0, q.size)
    }
}

package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.DesertMode
import com.ctodrs.saqrcode.core.agent.ToolRegistry
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.services.web.BrowserPage
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.1.92: the agent browser's pure parts — url normalising, page rendering, action scripts, registration. */
class V0193BrowserTest {
    @Test fun `normalises urls`() {
        assertEquals("https://example.com/a", BrowserPage.normalizeUrl("example.com/a"))
        assertEquals("http://x.org", BrowserPage.normalizeUrl(" http://x.org "))
        assertNull(BrowserPage.normalizeUrl("file:///sdcard/x"))
        assertNull(BrowserPage.normalizeUrl("hello world"))
    }

    @Test fun `renders a page with numbered elements`() {
        val page = JSONObject().put("title", "Docs").put("url", "https://d.dev").put("text", "Hello\nWorld")
            .put("elements", JSONArray().put(JSONObject().put("i", 0).put("tag", "a").put("label", "Next"))
                .put(JSONObject().put("i", 1).put("tag", "input").put("type", "search").put("label", "")))
        val out = BrowserPage.render(JSONObject.quote(page.toString()))
        assertTrue(out, out.startsWith("Title: Docs\nURL: https://d.dev"))
        assertTrue(out.contains("[0] a Next"))
        assertTrue(out.contains("[1] input(search)"))
        assertTrue(BrowserPage.render("null").startsWith("Error"))
    }

    @Test fun `type script refuses passwords and quotes text`() {
        val js = BrowserPage.typeJs(3, "a'b\"c", submit = true)
        assertTrue(js.contains("'password'"))
        assertTrue(js.contains(JSONObject.quote("a'b\"c")))
        assertTrue(js.contains("requestSubmit"))
    }

    @Test fun `browser is a registered web tool`() {
        assertNotNull(ToolRegistry.get(Tools.BROWSER))
        assertEquals(DesertMode.Feature.WEB_TOOLS, DesertMode.cloudTool(Tools.BROWSER))
    }
}

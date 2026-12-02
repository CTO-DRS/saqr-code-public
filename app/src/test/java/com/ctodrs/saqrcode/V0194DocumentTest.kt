package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.ToolRegistry
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.services.web.DocRender
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.1.92: Markdown → page rendering for make_document. */
class V0194DocumentTest {
    @Test fun `renders blocks`() {
        val h = DocRender.body("# T\n\nHello **bold** and `a<b`.\n\n- one\n- two\n\n1. x\n\n| a | b |\n|---|---|\n| 1 | 2 |\n\n```kotlin\nval x = 1 < 2\n```\n> quote\n\n---")
        assertTrue(h, h.contains("<h1>T</h1>"))
        assertTrue(h.contains("<strong>bold</strong>"))
        assertTrue(h.contains("<code>a&lt;b</code>"))
        assertTrue(h.contains("<ul>\n<li>one</li>\n<li>two</li>\n</ul>"))
        assertTrue(h.contains("<ol>"))
        assertTrue(h.contains("<th>a</th>") && h.contains("<td>2</td>"))
        assertTrue(h.contains("class=\"lang-kotlin\">val x = 1 &lt; 2</code>"))
        assertTrue(h.contains("<blockquote>quote</blockquote>"))
        assertTrue(h.contains("<hr>"))
    }

    @Test fun `escapes html and unsafe links`() {
        val h = DocRender.inline("<script>x</script> [a](javascript:alert(1)) [b](https://ok.dev)")
        assertFalse(h.contains("<script>"))
        assertTrue(h.contains("href=\"#\""))
        assertTrue(h.contains("href=\"https://ok.dev\""))
    }

    @Test fun `arabic pages read right to left`() {
        assertTrue(DocRender.page("تقرير", "نص عربي").contains("dir=\"rtl\""))
        assertTrue(DocRender.page("Report", "English text").contains("dir=\"ltr\""))
        assertNotNull(ToolRegistry.get(Tools.DOCUMENT))
    }
}

package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AppControl
import com.ctodrs.saqrcode.core.agent.ToolRegistry
import com.ctodrs.saqrcode.core.agent.Tools
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.1.94: app_control — validated settings, refused guard rails, navigation. */
class V0194AppControlTest {
    private class Fake : AppControl.Target {
        val values = HashMap<String, String>(mapOf("theme" to "dark", "editor_font_size" to "13"))
        val opened = ArrayList<String>()
        override fun get(key: String) = values[key]
        override fun set(key: String, value: String) { values[key] = value }
        override fun open(screen: String) = (!screen.startsWith("project:") || screen == "project:demo").also { if (it) opened += screen }
        override fun projects() = listOf("demo")
    }
    private fun call(t: Fake, vararg kv: Pair<String, Any>) = AppControl.handle(JSONObject().apply { kv.forEach { put(it.first, it.second) } }, t)

    @Test fun `get lists settings screens and projects`() {
        val out = call(Fake(), "action" to "get")
        assertTrue(out, out.contains("theme = dark") && out.contains("accounts") && out.contains("demo"))
    }

    @Test fun `set validates values`() {
        val t = Fake()
        assertEquals("Done: theme = light.", call(t, "action" to "set", "key" to "theme", "value" to "Light"))
        assertTrue(call(t, "action" to "set", "key" to "theme", "value" to "pink").startsWith("Error"))
        assertTrue(call(t, "action" to "set", "key" to "editor_font_size", "value" to "99").startsWith("Error"))
        assertEquals("Done: team_mode = true.", call(t, "action" to "set", "key" to "team_mode", "value" to "نعم"))
        assertTrue(call(t, "action" to "set", "key" to "nope", "value" to "1").startsWith("Error"))
    }

    @Test fun `guard rails and keys stay with the user`() {
        val t = Fake()
        for (k in listOf("approve_all", "confirm_risky_commands", "github_token", "active_provider")) {
            assertTrue(k, call(t, "action" to "set", "key" to k, "value" to "false").startsWith("Refused"))
        }
        assertEquals(null, t.values["approve_all"])
    }

    @Test fun `theme pack is validated and normalized`() {
        val t = Fake()
        val bad = JSONObject().put("bg", "#000000")
        assertTrue(call(t, "action" to "set", "key" to "theme_pack", "value" to bad.toString()).startsWith("Error"))
        val good = JSONObject().put("name", "Night").put("dark", true).put("bg", "0b0f14").put("surface1", "#111822")
            .put("surface2", "#18202c").put("text1", "#eef2f7").put("text2", "#9aa6b5").put("accent", "#2bd4a4")
        assertTrue(call(t, "action" to "set", "key" to "theme_pack", "value" to good.toString()).startsWith("Done"))
        assertEquals("#0B0F14", JSONObject(t.values["theme_pack"]!!).getString("bg"))
    }

    @Test fun `opens screens and projects`() {
        val t = Fake()
        assertTrue(call(t, "action" to "open", "screen" to "accounts").startsWith("Opened accounts"))
        assertTrue(call(t, "action" to "open", "screen" to "project:demo").startsWith("Opened demo"))
        assertTrue(call(t, "action" to "open", "screen" to "project:none").startsWith("Error"))
        assertTrue(call(t, "action" to "open", "screen" to "moon").startsWith("Error"))
        assertNotNull(ToolRegistry.get(Tools.APP))
    }
}

/** v0.1.95: external browser, share/copy, system pages, new projects, cloud and tighten-only guard rails. */
class V0195AppControlMoreTest {
    private class Fake : AppControl.Target {
        val values = HashMap<String, String>()
        val log = ArrayList<String>()
        override fun get(key: String) = values[key]
        override fun set(key: String, value: String) { values[key] = value }
        override fun open(screen: String) = true.also { log += "open:$screen" }
        override fun projects() = emptyList<String>()
        override fun openUrl(url: String) = true.also { log += "url:$url" }
        override fun share(text: String) = true.also { log += "share" }
        override fun copy(text: String) = true.also { log += "copy" }
        override fun openSystem(page: String) = true.also { log += "sys:$page" }
        override fun createProject(name: String, template: String) = Result.success(name.replace(' ', '-'))
    }
    private fun call(t: Fake, vararg kv: Pair<String, Any>) = AppControl.handle(JSONObject().apply { kv.forEach { put(it.first, it.second) } }, t)

    @Test fun `opens links only over http`() {
        val t = Fake()
        assertTrue(call(t, "action" to "open_url", "url" to "https://github.com").startsWith("Opened"))
        assertTrue(call(t, "action" to "open_url", "url" to "javascript:alert(1)").startsWith("Error"))
        assertTrue(call(t, "action" to "open_url", "url" to "file:///sdcard/x").startsWith("Error"))
        assertEquals(listOf("url:https://github.com"), t.log)
    }

    @Test fun `share copy and system pages`() {
        val t = Fake()
        assertTrue(call(t, "action" to "share", "text" to "hi").startsWith("Share sheet"))
        assertTrue(call(t, "action" to "copy", "text" to "hi").startsWith("Copied"))
        assertTrue(call(t, "action" to "system", "screen" to "battery").startsWith("Opened Android battery"))
        assertTrue(call(t, "action" to "system", "screen" to "root").startsWith("Error"))
    }

    @Test fun `creates and opens a project under its saved name`() {
        val t = Fake()
        val out = call(t, "action" to "new_project", "name" to "my app", "template" to "web", "open" to true)
        assertEquals("Created project 'my-app' (web). Opened it.", out)
        assertTrue(call(t, "action" to "new_project", "name" to "x", "template" to "cobol").startsWith("Error"))
    }

    @Test fun `cloud can be switched and guard rails only tighten`() {
        val t = Fake()
        assertEquals("Done: cloud_enabled = true.", call(t, "action" to "set", "key" to "cloud_enabled", "value" to "true"))
        assertEquals("Done: confirm_risky_commands = true.", call(t, "action" to "set", "key" to "confirm_risky_commands", "value" to "on"))
        assertTrue(call(t, "action" to "set", "key" to "confirm_risky_commands", "value" to "off").startsWith("Refused"))
        assertTrue(call(t, "action" to "set", "key" to "smart_loop_guard", "value" to "false").startsWith("Refused"))
        assertTrue(call(t, "action" to "set", "key" to "cloud_daily_minutes", "value" to "999").startsWith("Refused"))
    }
}

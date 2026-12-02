package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AppControl
import com.ctodrs.saqrcode.core.agent.OwnerGuard
import com.ctodrs.saqrcode.features.home.domain.ChatSpace
import com.ctodrs.saqrcode.features.home.domain.ShowcaseKind
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** v0.1.96: ownership guard, approval rules, hand-off and the chat space. */
class V0196ShellOwnerTest {

    @Test fun `protected files cannot be touched by non owners`() {
        assertNotNull(OwnerGuard.checkPure("LICENSE", "x", "y"))
        assertNotNull(OwnerGuard.checkPure("NOTICE.md", "x", null))
        assertNotNull(OwnerGuard.checkPure("app/build.gradle.kts", "a", "b"))
        assertNotNull(OwnerGuard.checkPure("app/src/main/java/com/ctodrs/saqrcode/services/payments/LicenseCodec.kt", "a", "b"))
        assertNotNull(OwnerGuard.checkPure("release/keys.tar.enc", null, "x"))
        assertNull(OwnerGuard.checkPure("app/src/main/java/com/ctodrs/saqrcode/features/chat/Foo.kt", null, "class Foo"))
    }

    @Test fun `owned lines survive edits`() {
        val before = "<string name=\"app_name\">صقر كود</string>\n<string name=\"hi\">Hi</string>\n// Copyright CTO-DRS"
        assertNull(OwnerGuard.checkPure("res/values/strings.xml", before, before + "\n<string name=\"new\">New</string>"))
        assertNotNull(OwnerGuard.checkPure("res/values/strings.xml", before, before.replace("صقر كود", "My App")))
        assertNotNull(OwnerGuard.checkPure("Foo.kt", before, "<string name=\"hi\">Hi</string>"))
    }

    @Test fun `guard only applies to the Saqr source and not to the owner`() {
        val dir = Files.createTempDirectory("src").toFile()
        assertNull(OwnerGuard.check(dir, "LICENSE", "a", null, "someone"))
        File(dir, "app/src/main/java/com/ctodrs/saqrcode").mkdirs(); File(dir, "settings.gradle.kts").writeText("")
        assertNotNull(OwnerGuard.check(dir, "LICENSE", "a", null, "someone"))
        assertNull(OwnerGuard.check(dir, "LICENSE", "a", null, "cto-drs"))
        dir.deleteRecursively()
    }

    @Test fun `commands writing protected files are refused`() {
        assertNotNull(OwnerGuard.checkCommandPure("rm LICENSE"))
        assertNotNull(OwnerGuard.checkCommandPure("sed -i 's/a/b/' app/build.gradle.kts"))
        assertNotNull(OwnerGuard.checkCommandPure("git push -f origin main"))
        assertNull(OwnerGuard.checkCommandPure("cat LICENSE"))
        assertNull(OwnerGuard.checkCommandPure("./gradlew test"))
    }

    @Test fun `proposal url goes to the original repo`() {
        val u = OwnerGuard.proposalUrl("اقتراح", "نص")
        assertTrue(u.startsWith("https://github.com/CTO-DRS/saqr-code-public/issues/new?title="))
    }

    @Test fun `changes need a tap, reading does not`() {
        assertFalse(AppControl.needsApproval(JSONObject().put("action", "get")))
        assertFalse(AppControl.needsApproval(JSONObject().put("action", "open").put("screen", "accounts")))
        assertTrue(AppControl.needsApproval(JSONObject().put("action", "set").put("key", "theme").put("value", "light")))
        assertTrue(AppControl.needsApproval(JSONObject().put("action", "handoff")))
        assertTrue(AppControl.describe(JSONObject().put("action", "set").put("key", "theme").put("value", "light"), true).contains("light"))
    }

    @Test fun `handoff needs an existing project`() {
        val t = object : AppControl.Target {
            var sent: Pair<String, String>? = null
            override fun get(key: String): String? = null
            override fun set(key: String, value: String) {}
            override fun open(screen: String) = true
            override fun projects() = listOf("site")
            override fun handoff(project: String, request: String) = true.also { sent = project to request }
        }
        assertTrue(AppControl.handle(JSONObject().put("action", "handoff").put("project", "site").put("request", "add a footer"), t).startsWith("Handed"))
        assertEquals("site" to "add a footer", t.sent)
        assertTrue(AppControl.handle(JSONObject().put("action", "handoff").put("project", "nope").put("request", "x"), t).startsWith("Error"))
    }

    @Test fun `chat space is a hidden folder with its rules`() {
        val root = Files.createTempDirectory("projects").toFile()
        val dir = ChatSpace.ensure(root)
        assertTrue(dir.name.startsWith("."))
        assertTrue(File(dir, "AGENTS.md").readText().contains("app_control"))
        assertEquals(ShowcaseKind.OTHER, ShowcaseKind.of(dir))
        root.deleteRecursively()
    }
}

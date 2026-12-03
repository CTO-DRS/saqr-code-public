package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.cloud.CloudControl
import com.ctodrs.saqrcode.core.agent.cloud.CloudExtras
import com.ctodrs.saqrcode.core.agent.cloud.CloudExtras.Voice
import com.ctodrs.saqrcode.core.agent.cloud.CloudHub
import com.ctodrs.saqrcode.services.cloud.CloudExecResult
import com.ctodrs.saqrcode.services.cloud.CloudFile
import com.ctodrs.saqrcode.services.cloud.CloudLedger
import com.ctodrs.saqrcode.services.cloud.CloudLimits
import com.ctodrs.saqrcode.services.cloud.CloudSandbox
import com.ctodrs.saqrcode.services.cloud.CloudWorkspace
import com.ctodrs.saqrcode.services.cloud.DesktopCapable
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** v0.2.10: falcon eye, voice, needs-you, dock, clipboard and machine-panel numbers. */
class CloudExtrasTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun `falcon eye turns a circled area into a bounded look question`() {
        val a = CloudExtras.regionAsk(900, 700, 100, 50, "  ")
        assertTrue(a.contains("(100,50) to (900,700)") && a.endsWith("What is this?"))
        assertTrue(CloudExtras.regionAsk(-5, -5, 5000, 5000, "x".repeat(900)).let { it.length == 300 && it.contains("(0,0) to (1023,767)") })
        assertTrue(CloudExtras.tooSmall(10, 10, 15, 400))
    }

    @Test fun `voice becomes a key, text or an instruction for Saqr`() {
        assertEquals(Voice.Key("Return"), CloudExtras.voice("اضغط إنتر"))
        assertEquals(Voice.Key("ctrl+c"), CloudExtras.voice("Copy."))
        assertEquals(Voice.Key("Page_Down"), CloudExtras.voice("انزل"))
        assertEquals(Voice.Type("مرحبا يا صقر"), CloudExtras.voice("اكتب مرحبا يا صقر"))
        assertEquals(Voice.Ask("افتح موقع الأخبار"), CloudExtras.voice("افتح موقع الأخبار؟"))
        assertNull(CloudExtras.voice("  "))
        assertTrue(CloudExtras.voicePrompt("x").contains("cloud_desktop"))
    }

    @Test fun `only what the user should do raises needs-you`() {
        assertEquals("login", CloudExtras.needsYou("A Google Sign in page with an email field"))
        assertEquals("code", CloudExtras.needsYou("Enter the verification code we sent"))
        assertEquals("captcha", CloudExtras.needsYou("reCAPTCHA: I'm not a robot"))
        assertEquals("login", CloudExtras.needsYou("صفحة تسجيل الدخول"))
        assertNull(CloudExtras.needsYou("A news article about football"))
        assertNull(CloudExtras.needsYou("Error: login failed to load"))
    }

    @Test fun `dock and clipboard commands survive the proxy and parse back`() {
        CloudExtras.DOCK.forEach { assertTrue(it.command.matches(Regex("^echo [A-Za-z0-9+/=]+ \\| base64 -d \\| bash$"))) }
        val body = String(java.util.Base64.getDecoder().decode(CloudExtras.dock("terminal")!!.command.split(' ')[1]))
        assertTrue(body.contains("DISPLAY=:0") && body.contains("xfce4-terminal") && body.contains("disown"))
        assertNull(CloudExtras.openUrl("javascript:alert(1)")); assertNull(CloudExtras.openUrl("https://a.b/'x"))
        assertTrue(CloudExtras.openUrl("https://example.com") != null)
        assertEquals("hello\nworld", CloudExtras.clipFrom("[cloud · exit 0] 2s\n<<CLIP\nhello\nworld\nCLIP>>"))
        assertNull(CloudExtras.clipFrom("[cloud · exit 0] 1s\n<<CLIP\n\nCLIP>>"))
        assertNull(CloudExtras.clipFrom("Error: the daily cloud limit is used up"))
    }

    @Test fun `machine panel numbers`() {
        assertEquals(0.5f, CloudExtras.quota(900, 30), 0.001f)
        assertEquals(1f, CloudExtras.quota(99_999, 30), 0.001f)
        assertEquals(1 to 5, CloudExtras.uptime(1_000, 1_000 + 65 * 60_000L))
        assertEquals(0 to 0, CloudExtras.uptime(0, 5_000))
        // 30 min = 1800 s; 4 s pace → 15 frames/min × 3 s = 45 s/min → 40 min
        assertEquals(40, CloudExtras.watchMinutesLeft(0, 30, 4_000))
    }

    private class Box(val look: String) : CloudSandbox, DesktopCapable {
        override suspend fun upload(files: List<CloudFile>) {}
        override suspend fun exec(command: String, timeoutSec: Int, onLine: (String) -> Unit) = CloudExecResult(0, "ok", false, 10)
        override suspend fun close() {}
        override suspend fun desktop(action: String, args: JSONObject): String = if (action == "look") look + " | asked: " + args.optString("ask") else "ok"
    }

    @Test fun `the hub flags needs-you once, taking the wheel clears it, and the eye needs no wheel`() = runBlocking {
        val dir = tmp.newFolder()
        val states = ArrayList<String>()
        val hub = CloudHub(CloudControl(), onState = { _, st, d -> states += "$st:$d" })
        hub.attach("p") { CloudWorkspace({ Box("A sign in page") }, CloudLedger(java.io.File(tmp.root, "l.json")), CloudLimits(), dir) }
        assertTrue(hub.view("p")!!.openedAt > 0)
        hub.agentCall("p", "p", AgentRole.DEVELOPER, "look", desktop = true) { w, _ -> w.desktop("look", JSONObject()) }
        assertEquals("login", hub.view("p")!!.needsYou)
        assertTrue(states.contains("${CloudHub.NEEDS_USER}:login"))
        assertTrue(hub.userLook("p", "what?").contains("asked: what?"))
        hub.userTake("p")
        assertEquals("", hub.view("p")!!.needsYou)
    }
}

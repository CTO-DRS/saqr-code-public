package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.cloud.CloudControl
import com.ctodrs.saqrcode.core.agent.cloud.CloudHub
import com.ctodrs.saqrcode.core.agent.cloud.CloudWindow
import com.ctodrs.saqrcode.services.cloud.CloudDesktop
import com.ctodrs.saqrcode.services.cloud.CloudExecResult
import com.ctodrs.saqrcode.services.cloud.CloudFile
import com.ctodrs.saqrcode.services.cloud.CloudLedger
import com.ctodrs.saqrcode.services.cloud.CloudLimits
import com.ctodrs.saqrcode.services.cloud.CloudSandbox
import com.ctodrs.saqrcode.services.cloud.CloudWorkspace
import com.ctodrs.saqrcode.services.cloud.DesktopCapable
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** v0.2.9 «النافذة»: touch mapping, pacing, rewind, scroll keys, frame parsing and the hub's user desktop path. */
class CloudWindowTest {
    @get:Rule val tmp = TemporaryFolder()
    private val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10, 1, 2, 3)

    @Test fun `a touch maps onto the 1024x768 desktop through letterbox, zoom and pan and back`() {
        // a 400x400 view shows the desktop 400x300 with 50px bars above and below
        assertEquals(512 to 384, CloudWindow.toScreen(200f, 200f, 400f, 400f))
        assertEquals(0 to 0, CloudWindow.toScreen(0f, 50f, 400f, 400f))
        assertNull(CloudWindow.toScreen(200f, 20f, 400f, 400f)) // on the black bar
        // zoomed 2x around the centre: the view centre is still the desktop centre, an edge touch lands half way
        assertEquals(512 to 384, CloudWindow.toScreen(200f, 200f, 400f, 400f, zoom = 2f))
        assertEquals(384 to 384, CloudWindow.toScreen(100f, 200f, 400f, 400f, zoom = 2f))
        val (vx, vy) = CloudWindow.toView(300, 500, 400f, 400f, zoom = 1.5f, panX = 20f, panY = -10f)
        assertEquals(300 to 500, CloudWindow.toScreen(vx + 0.1f, vy + 0.1f, 400f, 400f, 1.5f, 20f, -10f))
    }

    @Test fun `frames are paced to save cloud minutes`() {
        assertNull(CloudWindow.Pace.next(visible = false, running = true, msSinceAction = 0, unchanged = 0))
        assertEquals(CloudWindow.Pace.AFTER_ACTION_MS, CloudWindow.Pace.next(true, false, 200, 5))
        assertEquals(CloudWindow.Pace.RUNNING_MS, CloudWindow.Pace.next(true, true, 60_000, 5))
        assertEquals(4_000L, CloudWindow.Pace.next(true, false, 60_000, 0))
        assertEquals(16_000L, CloudWindow.Pace.next(true, false, 60_000, 2))
        assertEquals(CloudWindow.Pace.MAX_MS, CloudWindow.Pace.next(true, false, 60_000, 9))
    }

    @Test fun `rewind keeps distinct frames up to its cap and scroll becomes keys`() {
        val s = CloudWindow.Filmstrip(cap = 3)
        assertTrue(s.add(1, byteArrayOf(1), "a"))
        assertFalse(s.add(2, byteArrayOf(1), "a again"))
        (2..5).forEach { s.add(it.toLong(), byteArrayOf(it.toByte()), "f$it") }
        assertEquals(listOf(3L, 4L, 5L), s.frames.map { it.at })
        assertEquals(listOf("Down", "Down"), CloudWindow.scrollKeys(-120f, 56f))
        assertEquals(4, CloudWindow.scrollKeys(9_999f, 56f).size)
        assertTrue(CloudWindow.scrollKeys(10f, 56f).isEmpty())
        val keyRe = Regex("^[A-Za-z0-9_+\\- ]{1,40}$")
        assertTrue(CloudWindow.KEYS.all { keyRe.matches(it.second) })
    }

    @Test fun `the proxy screenshot reply decodes to an image and junk does not`() {
        val b64 = java.util.Base64.getEncoder().encodeToString(png)
        assertArrayEquals(png, CloudDesktop.parseFrame(JSONObject().put("screenshot", b64)))
        assertArrayEquals(png, CloudDesktop.parseFrame(JSONObject().put("screenshot", "data:image/png;base64,$b64")))
        assertNull(CloudDesktop.parseFrame(JSONObject().put("screenshot", java.util.Base64.getEncoder().encodeToString("hello".toByteArray()))))
        assertNull(CloudDesktop.parseFrame(JSONObject().put("error", "not found")))
    }

    private inner class DeskBox : CloudSandbox, DesktopCapable {
        val actions = ArrayList<String>()
        override suspend fun upload(files: List<CloudFile>) {}
        override suspend fun exec(command: String, timeoutSec: Int, onLine: (String) -> Unit) = CloudExecResult(0, "ok", false, 10)
        override suspend fun close() {}
        override suspend fun desktop(action: String, args: JSONObject): String { actions += action + args.optInt("x", -1); return "ok" }
        override suspend fun frame(): ByteArray = png
    }

    @Test fun `watching never opens a machine, input needs the wheel, clicks leave a mark`() = runBlocking {
        val dir = tmp.newFolder(); java.io.File(dir, "a.txt").writeText("x")
        val box = DeskBox()
        val ledger = CloudLedger(java.io.File(tmp.root, "l.json"))
        val hub = CloudHub(CloudControl())
        val ws = hub.attach("p") { CloudWorkspace({ box }, ledger, CloudLimits(), dir) }!!
        assertNull(hub.frame("p")) // nothing opened the machine yet
        hub.agentCall("p", "p", AgentRole.DEVELOPER, "cloud_desktop: click", desktop = true, block = { w, _ -> w.desktop("click", JSONObject().put("x", 10).put("y", 20)) }, point = 10 to 20)
        assertEquals(CloudHub.Mark(10, 20, "p", "cloud_desktop: click", hub.view("p")!!.mark!!.at), hub.view("p")!!.mark)
        assertNotNull(hub.frame("p"))
        assertTrue(ws.isOpen)
        hub.endTurn("p", "p")
        hub.attach("p") { CloudWorkspace({ box }, ledger, CloudLimits(), dir) }
        hub.agentCall("p", "p", AgentRole.DEVELOPER, "x", block = { w, _ -> w.run("true", 5) })
        assertTrue(hub.userDesktop("p", "click", JSONObject().put("x", 5).put("y", 6)).startsWith("Error: take control"))
        hub.userTake("p")
        assertEquals("ok", hub.userDesktop("p", "click", JSONObject().put("x", 5).put("y", 6)))
        assertEquals(CloudHub.USER, hub.view("p")!!.mark!!.by)
        assertEquals(5, hub.view("p")!!.mark!!.x)
        assertTrue(box.actions.contains("click5"))
    }
}

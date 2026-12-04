package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.cloud.CloudPointer
import com.ctodrs.saqrcode.core.agent.cloud.CloudReplay
import com.ctodrs.saqrcode.core.agent.cloud.CloudScreen
import com.ctodrs.saqrcode.core.agent.cloud.CloudTransfer
import com.ctodrs.saqrcode.core.agent.cloud.CloudVitals
import com.ctodrs.saqrcode.core.agent.cloud.CloudWindow
import com.ctodrs.saqrcode.services.cloud.CloudExecResult
import com.ctodrs.saqrcode.services.cloud.CloudFile
import com.ctodrs.saqrcode.services.cloud.CloudFiles
import com.ctodrs.saqrcode.services.cloud.CloudLedger
import com.ctodrs.saqrcode.services.cloud.CloudLimits
import com.ctodrs.saqrcode.services.cloud.CloudProvider
import com.ctodrs.saqrcode.services.cloud.CloudSandbox
import com.ctodrs.saqrcode.services.cloud.CloudWorkspace
import com.ctodrs.saqrcode.services.cloud.DesktopCapable
import com.ctodrs.saqrcode.services.cloud.MachineAgent
import com.ctodrs.saqrcode.services.cloud.MachineLink
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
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

/**
 * A machine whose helper is emulated: [reply] answers each helper call (its decoded arguments), the install
 * command flips [installed], and the proxy-level extras (zip upload, ping, routes) are recorded.
 */
class FakeMachine(var reply: (List<String>) -> String) : CloudSandbox, DesktopCapable, MachineLink {
    var installed = false
    var installs = 0
    val calls = ArrayList<List<String>>()
    val zips = ArrayList<ByteArray>()
    var png: ByteArray? = PNG
    var routes: Set<String> = emptySet()
    var screen: Pair<Int, Int> = 1024 to 768

    override suspend fun upload(files: List<CloudFile>) {}
    override suspend fun exec(command: String, timeoutSec: Int, onLine: (String) -> Unit): CloudExecResult {
        if (command == MachineAgent.installCommand()) { installed = true; installs++; return CloudExecResult(0, "SAQR_OK\n", false, 5) }
        if (!command.startsWith("if [ -f ")) return CloudExecResult(0, "", false, 5)
        if (!installed) return CloudExecResult(0, MachineAgent.NO_HELPER + "\n", false, 5)
        val b64 = command.substringAfter("--j ").substringBefore(";")
        val args = JSONArray(String(Base64.getDecoder().decode(b64))).let { a -> (0 until a.length()).map { a.getString(it) } }
        calls += args
        return CloudExecResult(0, reply(args), false, 5)
    }
    override suspend fun close() {}
    override suspend fun desktop(action: String, args: JSONObject): String = "ok"
    override suspend fun frame(): ByteArray? = png
    override suspend fun screenSize(w: Int, h: Int) { screen = w to h }
    override suspend fun putZip(zip: ByteArray): Boolean { zips += zip; return true }
    override suspend fun pingMs(): Long? = 42
    override suspend fun proxyRoutes(): Set<String> = routes
    val posts = ArrayList<String>()
    override suspend fun proxyPost(route: String): JSONObject { posts += route; return JSONObject().put("ok", true) }

    companion object {
        val PNG = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10, 0, 0)
        val JPG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)
        fun caps(pil: Boolean = true, xtest: Boolean = true, xrandr: Boolean = true, w: Int = 1024, h: Int = 768) =
            JSONObject().put("v", "1").put("pil", pil).put("webp", pil).put("xtest", xtest).put("xrandr", xrandr)
                .put("w", w).put("h", h).put("maxW", 1024).put("maxH", 768).put("frozen", false).toString()
    }
}

/** v0.2.14 · the cloud computer made real: capabilities and fallback, quality and resolution, pointer, transfer, replay. */
class V0214Test {
    @get:Rule val tmp = TemporaryFolder()
    private val eps = 0.001f

    private fun workspace(m: FakeMachine, dailyMin: Int = 30): CloudWorkspace {
        val ledger = CloudLedger(java.io.File(tmp.newFolder(), "usage.json"))
        return CloudWorkspace(CloudProvider { m }, ledger, CloudLimits(dailyMinutes = dailyMin), tmp.newFolder())
    }

    // ---------------------------------------------------------------- capability detection and fallback

    @Test fun `the helper call carries base64 JSON and no dollar sign, so the proxy shell cannot mangle it`() {
        val cmd = MachineAgent.command(listOf("put", "Uploads/my \"file\" \$HOME (1).bin", "0", "1", "abc"))
        assertFalse(cmd.contains('$'))
        assertFalse(MachineAgent.installCommand().contains('$'))
        val b64 = cmd.substringAfter("--j ").substringBefore(";")
        assertEquals("Uploads/my \"file\" \$HOME (1).bin", JSONArray(String(Base64.getDecoder().decode(b64))).getString(1))
        assertTrue(cmd.contains(MachineAgent.NO_HELPER))
        assertTrue(MachineAgent.SCRIPT.contains("def pointer(") && MachineAgent.SCRIPT.contains("V = \"${MachineAgent.VERSION}\""))
    }

    @Test fun `the helper is installed on first use and again when the machine lost it`() = runBlocking {
        val m = FakeMachine { if (it[0] == "ping") "pong" else "" }
        val a = MachineAgent(m)
        assertTrue(a.ping())
        assertEquals(1, m.installs)
        assertTrue(a.ping())
        assertEquals(1, m.installs) // installed once
        m.installed = false // a fresh machine behind the same id
        assertTrue(a.ping())
        assertEquals(2, m.installs)
    }

    @Test fun `caps parse, and a proxy that lists stop and start pauses at the provider`() {
        val c = MachineAgent.parseCaps(FakeMachine.caps())!!
        assertTrue(c.realFrames && c.realPointer && c.resolution)
        assertEquals(MachineAgent.Pause.FREEZE, c.pauseKind)
        assertEquals(MachineAgent.Pause.PROVIDER, MachineAgent.parseCaps(FakeMachine.caps(), setOf("stop", "start"))!!.pauseKind)
        assertNull(MachineAgent.parseCaps("{\"error\":\"no_display\"}"))
        assertNull(MachineAgent.parseCaps("not json"))
        assertFalse(MachineAgent.parseCaps(FakeMachine.caps(xtest = false, xrandr = false))!!.let { it.realPointer || it.resolution })
        assertEquals("outside_home", MachineAgent.error("{\"error\":\"outside_home\"}"))
        assertNull(MachineAgent.error("{\"ok\":true}"))
    }

    @Test fun `frames come from the helper with the real screen size, else from the proxy PNG`() = runBlocking {
        val jpg64 = Base64.getEncoder().encodeToString(FakeMachine.JPG)
        val m = FakeMachine { a ->
            when (a[0]) { "caps" -> FakeMachine.caps(w = 576, h = 768); "frame" -> "F 576 768 jpeg ${a[2]} 288 384 $jpg64"; else -> "" }
        }
        val ws = workspace(m)
        ws.desktop("start", JSONObject()) // opens the machine
        val f = ws.frameAs("jpeg", 55, 0.5f, CloudScreen.BUDGET)!!
        assertEquals("jpeg", f.format); assertEquals(576, f.screenW); assertEquals(768, f.screenH); assertEquals(55, f.quality)
        assertArrayEquals(FakeMachine.JPG, f.bytes)
        assertEquals(576 to 768, m.screen) // agent clicks now use the new bounds
        // a machine without Pillow: the proxy's PNG, labelled as such
        val old = FakeMachine { a -> if (a[0] == "caps") FakeMachine.caps(pil = false) else "" }
        val ws2 = workspace(old)
        ws2.desktop("start", JSONObject())
        val p = ws2.frameAs("jpeg", 55, 0.5f, CloudScreen.BUDGET)!!
        assertEquals("png", p.format)
        assertArrayEquals(FakeMachine.PNG, p.bytes)
        assertTrue(old.calls.none { it[0] == "frame" })
    }

    @Test fun `a machine with no helper at all keeps the old ways and nothing opens a machine`() = runBlocking {
        val m = FakeMachine { "" } // helper answers nothing
        val ws = workspace(m)
        assertNull(ws.onMachine { a, _ -> a.ping() }) // no machine open: never opens one
        assertFalse(ws.pointer("m 1 1"))
        ws.desktop("start", JSONObject())
        assertNull(ws.machineCaps())
        assertFalse(ws.pointer("m 1 1")) // no XTest known → the window falls back to arrow keys
        assertNotNull(ws.frameAs("webp", 60, 1f, CloudScreen.BUDGET)) // proxy PNG
    }

    @Test fun `pause freezes once, agent work thaws it first`() = runBlocking {
        val m = FakeMachine { a -> when (a[0]) { "caps" -> FakeMachine.caps(); "freeze", "thaw" -> "{\"ok\":true}"; "pointer" -> "{\"ok\":true}"; else -> "" } }
        val ws = workspace(m)
        ws.desktop("start", JSONObject())
        assertNotNull(ws.machineCaps())
        assertTrue(ws.pause(true)); assertTrue(ws.frozen)
        assertTrue(ws.pause(true)) // already frozen: no second call
        assertEquals(1, m.calls.count { it[0] == "freeze" })
        assertTrue(ws.pointer("m 5 5"))
        assertFalse(ws.frozen)
        assertTrue(m.calls.indexOfFirst { it[0] == "thaw" } < m.calls.indexOfFirst { it[0] == "pointer" })
    }

    @Test fun `a proxy with native stop and start pauses the whole machine instead`() = runBlocking {
        val m = FakeMachine { a -> if (a[0] == "caps") FakeMachine.caps() else "" }
        m.routes = setOf("stop", "start", "caps")
        val ws = workspace(m)
        ws.desktop("start", JSONObject())
        assertEquals(MachineAgent.Pause.PROVIDER, ws.machineCaps()!!.pauseKind)
        assertTrue(ws.pause(true))
        assertTrue(ws.pause(false))
        assertEquals(listOf("stop", "start"), m.posts)
        assertTrue(m.calls.none { it[0] == "freeze" || it[0] == "thaw" })
    }

    @Test fun `ping reports both round trips`() = runBlocking {
        val m = FakeMachine { if (it[0] == "ping") "pong" else "" }
        val ws = workspace(m)
        assertEquals(null to null, ws.ping())
        ws.desktop("start", JSONObject())
        val (proxy, machine) = ws.ping()
        assertEquals(42L, proxy); assertNotNull(machine)
    }

    // ---------------------------------------------------------------- quality and resolution presets

    @Test fun `auto quality follows the link and never sends more pixels than the view shows`() {
        val good = CloudScreen.spec(CloudScreen.Quality.AUTO, CloudVitals.Quality.GOOD, 2_000, webp = true)
        assertEquals("webp", good.format); assertEquals(1f, good.scale, eps); assertEquals(72, good.quality)
        val poor = CloudScreen.spec(CloudScreen.Quality.AUTO, CloudVitals.Quality.POOR, 2_000, webp = false)
        assertEquals("jpeg", poor.format); assertEquals(0.5f, poor.scale, eps); assertTrue(poor.quality < good.quality)
        val small = CloudScreen.spec(CloudScreen.Quality.AUTO, CloudVitals.Quality.GOOD, 512, webp = true)
        assertEquals(0.5f, small.scale, eps) // a 512 px popup gets a half-size frame
        assertEquals(0.35f, CloudScreen.spec(CloudScreen.Quality.AUTO, CloudVitals.Quality.GOOD, 100, webp = true).scale, 0.03f)
        val png = CloudScreen.spec(CloudScreen.Quality.ORIGINAL, CloudVitals.Quality.POOR, 300, webp = true)
        assertEquals("png", png.format); assertEquals(1f, png.scale, eps) // manual presets ignore the view
        assertTrue(CloudScreen.BUDGET * 4 / 3 + 40 < 60_000) // base64 of a full budget fits one reply
    }

    @Test fun `resolution presets fit the phone's shape inside the machine's maximum, in multiples of 8`() {
        val phoneW = 1080; val phoneH = 2400
        val land = CloudScreen.target(CloudScreen.Res.LANDSCAPE, phoneW, phoneH, 1024, 768, fullScreen = false)
        assertEquals(1024, land.w); assertEquals(456, land.h) // 1024 × 1080/2400 = 460.8 → 456
        val port = CloudScreen.target(CloudScreen.Res.PORTRAIT, phoneW, phoneH, 1024, 768, fullScreen = false)
        assertEquals(768, port.h); assertTrue(port.portrait); assertEquals(344, port.w) // 768 × 0.45 = 345.6 → 344
        listOf(land, port).forEach { assertEquals(0, it.w % 8); assertEquals(0, it.h % 8); assertTrue(it.w <= 1024 && it.h <= 768) }
        assertEquals(CloudScreen.Size(1024, 768), CloudScreen.target(CloudScreen.Res.NATIVE, phoneW, phoneH, 1024, 768, true))
        assertEquals(CloudScreen.Size(1024, 768), CloudScreen.target(CloudScreen.Res.AUTO, phoneW, phoneH, 1024, 768, fullScreen = false))
        assertEquals(land, CloudScreen.target(CloudScreen.Res.AUTO, phoneH, phoneW, 1024, 768, fullScreen = true)) // rotated phone, same shape
        // a tiny or odd maximum still gives a usable size
        val tiny = CloudScreen.fit(9, 16, 300, 200)
        assertTrue(tiny.w >= CloudScreen.MIN_W && tiny.h >= CloudScreen.MIN_H)
        assertFalse(CloudScreen.needsChange(CloudScreen.Size(1024, 768), CloudScreen.Size(1020, 766)))
        assertTrue(CloudScreen.needsChange(CloudScreen.Size(1024, 768), port))
        assertTrue(CloudScreen.needsChange(null, port))
        assertEquals(CloudScreen.Res.NATIVE, CloudScreen.Res.of("native")); assertEquals(CloudScreen.Quality.AUTO, CloudScreen.Quality.of("?"))
    }

    @Test fun `touches map onto a portrait desktop and back`() {
        // a 576×768 desktop letterboxed in a 400×300 view: fit = 300/768, picture 225 wide, centred
        val p = CloudWindow.toScreen(200f, 150f, 400f, 300f, sw = 576, sh = 768)!!
        assertEquals(288, p.first); assertEquals(384, p.second)
        assertNull(CloudWindow.toScreen(10f, 150f, 400f, 300f, sw = 576, sh = 768)) // in the black bar
        val (vx, vy) = CloudWindow.toView(288, 384, 400f, 300f, sw = 576, sh = 768)
        assertEquals(200f, vx, 0.5f); assertEquals(150f, vy, 0.5f)
        assertEquals(1024 to 768, CloudWindow.toScreen(399.9f, 299.9f, 400f, 300f)!!.let { (it.first + 1) to (it.second + 1) })
    }

    // ---------------------------------------------------------------- pointer: wheel and drag mapping

    @Test fun `pointer ops encode for the helper and clamp to the screen`() {
        val s = CloudPointer.encode(listOf(CloudPointer.Op.Move(-5, 9_999), CloudPointer.Op.Down(1), CloudPointer.Op.Up(9), CloudPointer.Op.Wheel(0, 99)), 576, 768)
        assertEquals("m 0 767;d 1;u 3;w 0 ${CloudPointer.MAX_NOTCHES}", s)
        val d = CloudPointer.drag(10, 20, 110, 220)
        assertEquals(CloudPointer.Op.Down(CloudPointer.LEFT), d[1]); assertEquals(CloudPointer.Op.Up(CloudPointer.LEFT), d.last())
        assertEquals(CloudPointer.Op.Move(110, 220), d[3])
    }

    @Test fun `a mouse wheel sends whole notches and carries fractions`() {
        val w = CloudPointer.Wheel()
        assertEquals(0 to 0, w.add(0f, 0.4f))
        assertEquals(0 to 1, w.add(0f, 0.7f)) // 1.1 → one notch, 0.1 kept
        assertEquals(0 to -2, w.add(0f, -2.3f)) // 0.1 − 2.3 = −2.2 → two notches up
        assertEquals(1 to 0, w.add(1f, 0f))
        assertEquals(0 to CloudPointer.MAX_NOTCHES, w.add(0f, 100f))
    }

    @Test fun `two-finger swipes scroll naturally`() {
        assertEquals(0 to 3, CloudPointer.swipeNotches(0f, -90f, 30f)) // fingers up → page down (wheel down)
        assertEquals(0 to -2, CloudPointer.swipeNotches(0f, 60f, 30f))
        assertEquals(0 to 0, CloudPointer.swipeNotches(0f, 20f, 30f)) // under one step: nothing yet
        assertEquals(-1 to 0, CloudPointer.swipeNotches(40f, 0f, 30f))
        assertEquals(0 to 0, CloudPointer.swipeNotches(0f, -90f, 0f))
    }

    @Test fun `moves coalesce while one is in flight, buttons always release`() {
        val c = CloudPointer.Coalescer()
        assertEquals(CloudPointer.Op.Move(1, 1), c.offer(CloudPointer.Op.Move(1, 1)))
        assertNull(c.offer(CloudPointer.Op.Move(2, 2)))
        assertNull(c.offer(CloudPointer.Op.Move(3, 3))) // replaces 2,2
        assertEquals(CloudPointer.Op.Move(3, 3), c.done())
        assertNull(c.done())
        assertEquals(CloudPointer.Op.Move(4, 4), c.offer(CloudPointer.Op.Move(4, 4)))
        val d = CloudPointer.Drag()
        assertNull(d.move(1, 1)) // no drag yet
        assertEquals(listOf(CloudPointer.Op.Move(5, 6), CloudPointer.Op.Down(1)), d.start(5, 6))
        assertTrue(d.active)
        assertEquals(CloudPointer.Op.Move(7, 8), d.move(7, 8))
        assertEquals(listOf(CloudPointer.Op.Up(1)), d.end(null, null)) // cancelled: still released
        assertFalse(d.active)
        assertTrue(d.end(1, 1).isEmpty())
    }

    // ---------------------------------------------------------------- transfer: chunking and progress

    @Test fun `transfer plans cover the file exactly`() {
        val p = CloudTransfer.plan(100_001, 40_000)
        assertEquals(3, p.size)
        assertEquals(listOf(40_000, 40_000, 20_001), p.map { it.length })
        assertEquals(listOf(0L, 40_000L, 80_000L), p.map { it.offset })
        assertTrue(p.last().last && p.dropLast(1).none { it.last })
        assertEquals(listOf(CloudTransfer.Piece(0, 0, 0, true)), CloudTransfer.plan(0, 10))
        assertTrue(CloudTransfer.DOWN_CHUNK * 4 / 3 + 20 < 60_000) // one slice fits one reply
    }

    @Test fun `progress gives percent, speed and time left`() {
        val p = CloudTransfer.Progress(done = 500_000, total = 2_000_000, startedAt = 0, now = 1_000)
        assertEquals(25, p.percent); assertEquals(500_000L, p.bytesPerSec); assertEquals(3L, p.etaSec)
        assertNull(CloudTransfer.Progress(0, 10, 0, 100).etaSec)
        assertEquals(1f, CloudTransfer.Progress(0, 0, 0, 0).fraction, eps)
    }

    @Test fun `names and paths stay inside home`() {
        assertEquals("report.pdf", CloudTransfer.safeName("../../etc/report.pdf"))
        assertEquals("env", CloudTransfer.safeName(".env"))
        assertEquals("file", CloudTransfer.safeName("..."))
        assertEquals("ab.txt", CloudTransfer.safeName("a\u0000b?.txt"))
        assertEquals("passwd", CloudTransfer.join("Uploads", "../../../passwd"))
        assertEquals("Uploads/a b.txt", CloudTransfer.join("Uploads/", "a b.txt"))
        assertEquals("Uploads", CloudTransfer.parent("Uploads/x"))
        assertEquals("", CloudTransfer.parent("x"))
        assertEquals("too_big", CloudTransfer.refuse(CloudTransfer.MAX_DOWN_BYTES + 1, up = false))
        assertNull(CloudTransfer.refuse(CloudTransfer.MAX_DOWN_BYTES + 1, up = true))
        assertEquals("1.5 MB", CloudTransfer.human(1_572_864))
    }

    @Test fun `upload sends pieces as one-entry zips and checks the hash on the last`() = runBlocking {
        val data = ByteArray(9_000_000) { (it % 251).toByte() }
        val m = FakeMachine { a -> if (a[0] == "put") "{\"ok\":true,\"size\":1}" else "" }
        val ws = workspace(m)
        ws.desktop("start", JSONObject())
        val seen = ArrayList<Int>()
        val r = CloudFiles(ws).upload({ data.inputStream() }, "big file.bin", data.size.toLong()) { seen += it.percent }
        assertTrue(r is CloudFiles.Result.Ok)
        assertEquals("Uploads/big file.bin", (r as CloudFiles.Result.Ok).path)
        assertEquals(3, m.zips.size) // 4 MB + 4 MB + rest
        val back = ByteArrayOutputStream()
        m.zips.forEach { z -> ZipInputStream(z.inputStream()).use { zi -> assertEquals("chunk", zi.nextEntry!!.name); back.write(zi.readBytes()) } }
        assertArrayEquals(data, back.toByteArray())
        val puts = m.calls.filter { it[0] == "put" }
        assertEquals(listOf("0", "0", "1"), puts.map { it[3] })
        assertEquals(CloudFiles.sha256(data), puts.last()[4])
        assertTrue(puts.dropLast(1).all { it[4].isEmpty() })
        assertEquals(100, seen.last())
        assertTrue(seen.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test fun `download reads slices, unzips and refuses a bad checksum`() = runBlocking {
        val raw = ("hello cloud\n".repeat(20_000)).toByteArray()
        val gz = ByteArrayOutputStream().also { GZIPOutputStream(it).use { g -> g.write(raw) } }.toByteArray()
        var sha = CloudFiles.sha256(raw)
        val m = FakeMachine { a ->
            when (a[0]) {
                "prep" -> JSONObject().put("key", "k1").put("size", raw.size).put("wire", gz.size).put("gz", true).put("sha", sha).toString()
                "get" -> {
                    val off = a[2].toInt(); val n = minOf(a[3].toInt(), gz.size - off)
                    "C $n " + Base64.getEncoder().encodeToString(gz.copyOfRange(off, off + n))
                }
                else -> ""
            }
        }
        val ws = workspace(m)
        ws.desktop("start", JSONObject())
        val out = ByteArrayOutputStream()
        val r = CloudFiles(ws).download("Uploads/x.txt", out)
        assertTrue(r is CloudFiles.Result.Ok)
        assertArrayEquals(raw, out.toByteArray())
        sha = "0".repeat(64)
        val bad = ByteArrayOutputStream()
        assertEquals(CloudFiles.Result.Failed("checksum"), CloudFiles(ws).download("Uploads/x.txt", bad))
        assertEquals(0, bad.size()) // nothing written when the check fails
        assertNull(MachineAgent.parseChunk("C 5 " + Base64.getEncoder().encodeToString(byteArrayOf(1, 2))))
        assertArrayEquals(ByteArray(0), MachineAgent.parseChunk("C 0"))
    }

    @Test fun `frame replies are checked to be images`() {
        val ok = MachineAgent.parseFrame("F 1024 768 webp 50 512 384 " + Base64.getEncoder().encodeToString("RIFF0000WEBPVP8 ".toByteArray()))
        assertEquals("webp", ok!!.format); assertEquals(512, ok.w)
        assertNull(MachineAgent.parseFrame("F 1024 768 jpeg 50 512 384 " + Base64.getEncoder().encodeToString("nope".toByteArray())))
        assertNull(MachineAgent.parseFrame("{\"error\":\"no_display\"}"))
        assertNull(MachineAgent.parseFrame("F 1 2 3"))
    }

    // ---------------------------------------------------------------- replay storage

    @Test fun `replay keeps sessions as timelines and trims to its cap`() {
        val r = CloudReplay(tmp.newFolder("replay"), capBytes = 10_000, maxFrames = 5)
        val pic = ByteArray(1_000) { 7 }
        repeat(3) { r.add("my-computer", 1_000, 1_000L + it, pic, "step $it", 1024, 768, "jpeg") }
        repeat(7) { r.add("proj", 2_000, 2_000L + it, pic, "", 576, 768) }
        val s = r.sessions()
        assertEquals("proj", s.first().resource) // newest first
        assertEquals(5, s.first().frames) // per-session cap
        val shots = r.shots(s.first().id)
        assertEquals(listOf(2_002L, 2_003L, 2_004L, 2_005L, 2_006L), shots.map { it.at }) // oldest dropped
        assertEquals(576, shots[0].w)
        assertEquals("step 2", r.shots(s.last().id).last().caption)
        assertEquals(shots.first(), r.at(shots, 0f)); assertEquals(shots.last(), r.at(shots, 1f)); assertEquals(shots[2], r.at(shots, 0.5f))
        assertTrue(r.totalBytes() <= 10_000)
        // over the cap: the older session goes first
        repeat(5) { r.add("proj", 2_000, 3_000L + it, ByteArray(1_500), "", 1, 1) }
        assertEquals(listOf("proj"), r.sessions().map { it.resource })
        assertTrue(r.totalBytes() <= 10_000)
        r.delete(r.sessions().first().id)
        assertTrue(r.sessions().isEmpty())
        r.add("a", 1, 1, pic, "", 1, 1); r.clear()
        assertEquals(0L, r.totalBytes())
        assertNull(r.at(emptyList(), 0.5f))
    }

    @Test fun `the latency chip prefers the true machine round trip`() {
        assertEquals(900L, CloudVitals.shownMs(900, 1_500))
        assertEquals(1_500L, CloudVitals.shownMs(null, 1_500))
        assertNull(CloudVitals.shownMs(null, null))
    }
}

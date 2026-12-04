package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.cloud.CloudInput
import com.ctodrs.saqrcode.core.agent.cloud.CloudPopup
import com.ctodrs.saqrcode.core.agent.cloud.CloudVitals
import com.ctodrs.saqrcode.core.agent.cloud.CloudWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.2.13 · the cloud computer's bigger screen, popup window, input modes, keys, link quality, guards and caption. */
class V0213Test {

    private val eps = 0.01f

    // ---------------------------------------------------------------- popup window geometry

    @Test fun `the window keeps a 4 to 3 picture plus its bar and stays inside the area`() {
        val g = CloudPopup.clamp(CloudPopup.Geom(-50f, 5_000f, 5_000f), 400f, 800f)
        assertEquals(CloudPopup.heightFor(g.w), g.h, eps)
        assertEquals(g.w * 3f / 4f + CloudPopup.BAR_H, g.h, eps)
        assertTrue(g.x >= CloudPopup.MARGIN && g.right <= 400f - CloudPopup.MARGIN + eps)
        assertTrue(g.y >= CloudPopup.MARGIN && g.bottom <= 800f - CloudPopup.MARGIN + eps)
        assertTrue(g.w <= 400f * CloudPopup.MAX_W_FRAC + eps)
        // never smaller than the minimum
        assertEquals(CloudPopup.MIN_W, CloudPopup.clamp(CloudPopup.Geom(20f, 20f, 10f), 400f, 800f).w, eps)
    }

    @Test fun `in landscape the height limits the width`() {
        val max = CloudPopup.maxWidth(900f, 360f)
        assertTrue(CloudPopup.heightFor(max) <= 360f - 2 * CloudPopup.MARGIN + eps)
    }

    @Test fun `first place is a top corner on the reading end`() {
        val ltr = CloudPopup.initial(400f, 800f, rtl = false)
        val rtl = CloudPopup.initial(400f, 800f, rtl = true)
        assertEquals(400f - CloudPopup.MARGIN, ltr.right, eps)
        assertEquals(CloudPopup.MARGIN, rtl.x, eps)
        assertTrue(ltr.y < 200f)
    }

    @Test fun `a dropped window snaps to the nearer side and to a corner near the top or bottom`() {
        val area = 400f to 800f
        val mid = CloudPopup.snap(CloudPopup.Geom(230f, 300f, 220f), area.first, area.second)
        assertEquals(400f - CloudPopup.MARGIN, mid.right, eps) // centre 340 > 200 → right edge
        assertEquals(300f, mid.y, eps) // middle height stays
        val left = CloudPopup.snap(CloudPopup.Geom(20f, 30f, 220f), area.first, area.second)
        assertEquals(CloudPopup.MARGIN, left.x, eps)
        assertEquals(CloudPopup.MARGIN, left.y, eps) // top-left corner
        val low = CloudPopup.snap(CloudPopup.Geom(150f, 800f - CloudPopup.heightFor(220f) - 30f, 220f), area.first, area.second)
        assertEquals(800f - CloudPopup.MARGIN, low.bottom, eps) // bottom corner
    }

    @Test fun `drag follows the finger but never leaves the area`() {
        val g = CloudPopup.Geom(100f, 100f, 220f)
        val d = CloudPopup.drag(g, 10f, 20f, 400f, 800f)
        assertEquals(110f, d.x, eps); assertEquals(120f, d.y, eps)
        val far = CloudPopup.drag(g, 5_000f, -5_000f, 400f, 800f)
        assertEquals(400f - CloudPopup.MARGIN, far.right, eps); assertEquals(CloudPopup.MARGIN, far.y, eps)
    }

    @Test fun `resize keeps the aspect and the opposite corner`() {
        val g = CloudPopup.Geom(100f, 100f, 220f)
        val r = CloudPopup.resize(g, 40f, 0f, handleOnRight = true, areaW = 400f, areaH = 800f)
        assertEquals(260f, r.w, eps); assertEquals(100f, r.x, eps)
        val l = CloudPopup.resize(g, -40f, 0f, handleOnRight = false, areaW = 400f, areaH = 800f)
        assertEquals(260f, l.w, eps); assertEquals(g.right, l.right, eps)
        // a vertical drag grows it too, by the picture's aspect
        val v = CloudPopup.resize(g, 0f, 30f, handleOnRight = true, areaW = 400f, areaH = 800f)
        assertEquals(260f, v.w, eps)
        assertEquals(CloudPopup.MIN_W, CloudPopup.resize(g, -500f, 0f, true, 400f, 800f).w, eps)
    }

    @Test fun `the place is remembered across launches and rotation`() {
        val g = CloudPopup.snap(CloudPopup.Geom(300f, 400f, 240f), 400f, 800f)
        val p = CloudPopup.placement(g, 400f, 800f, CloudPopup.Mode.BUBBLE)
        val back = CloudPopup.decode(CloudPopup.encode(p))
        assertNotNull(back)
        assertEquals(p.right, back!!.right); assertEquals(p.yFrac, back.yFrac, 0.001f); assertEquals(240f, back.w, 1f)
        assertEquals(CloudPopup.Mode.BUBBLE, back.mode)
        // same portrait area → same place
        val again = CloudPopup.geom(back, 400f, 800f)
        assertEquals(g.x, again.x, 1f); assertEquals(g.y, again.y, 1f)
        // landscape: still on the right, still inside
        val land = CloudPopup.geom(back, 800f, 400f)
        assertEquals(800f - CloudPopup.MARGIN, land.right, eps)
        assertTrue(land.bottom <= 400f - CloudPopup.MARGIN + eps)
        // full screen comes back as the mini window
        assertEquals(CloudPopup.Mode.MINI, CloudPopup.placement(g, 400f, 800f, CloudPopup.Mode.FULL).mode)
    }

    @Test fun `bad saved places are ignored`() {
        listOf(null, "", "v2;r;0.5;240;mini", "v1;x;0.5;240;mini", "v1;r;abc;240;mini", "v1;r;0.5;-3;mini", "v1;r;0.5").forEach {
            assertNull(it, CloudPopup.decode(it))
        }
        assertEquals(CloudPopup.Mode.MINI, CloudPopup.decode("v1;l;0.2;220;weird")!!.mode)
    }

    @Test fun `the bubble sits on the window's side`() {
        val (x, _) = CloudPopup.bubbleAt(CloudPopup.Geom(150f, 100f, 230f), 400f, 800f)
        assertEquals(400f - CloudPopup.BUBBLE - CloudPopup.MARGIN, x, eps)
        val (lx, ly) = CloudPopup.bubbleAt(CloudPopup.Geom(12f, 900f, 230f), 400f, 800f)
        assertEquals(CloudPopup.MARGIN, lx, eps); assertTrue(ly <= 800f - CloudPopup.BUBBLE)
    }

    // ---------------------------------------------------------------- opening by itself

    @Test fun `the window opens when Saqr starts driving while you are elsewhere`() {
        assertEquals(CloudPopup.Act.OPEN, CloudPopup.decide(true, false, false, false, onComputerTab = false, shown = null, dismissed = false))
        // not again while it keeps driving
        assertEquals(CloudPopup.Act.NONE, CloudPopup.decide(true, true, false, false, false, null, false))
        // not on «كمبيوتر صقر»: the card shows it
        assertEquals(CloudPopup.Act.NONE, CloudPopup.decide(true, false, false, false, true, null, false))
        // not after you closed it this session
        assertEquals(CloudPopup.Act.NONE, CloudPopup.decide(true, false, true, false, false, null, true))
        // a bubble pulses instead of growing; an open or full window is left alone
        assertEquals(CloudPopup.Act.PULSE, CloudPopup.decide(true, false, false, false, false, CloudPopup.Mode.BUBBLE, false))
        assertEquals(CloudPopup.Act.NONE, CloudPopup.decide(true, false, false, false, false, CloudPopup.Mode.MINI, false))
        assertEquals(CloudPopup.Act.NONE, CloudPopup.decide(true, false, false, false, false, CloudPopup.Mode.FULL, false))
    }

    @Test fun `Saqr needing you opens the window too, once`() {
        assertEquals(CloudPopup.Act.OPEN, CloudPopup.decide(false, false, true, false, false, null, false))
        assertEquals(CloudPopup.Act.NONE, CloudPopup.decide(false, false, true, true, false, null, false))
        assertEquals(CloudPopup.Act.PULSE, CloudPopup.decide(false, false, true, false, false, CloudPopup.Mode.BUBBLE, false))
        assertEquals(CloudPopup.Act.NONE, CloudPopup.decide(false, true, false, false, false, null, false)) // Saqr stopped
    }

    // ---------------------------------------------------------------- input modes and gestures

    @Test fun `modes parse with touch as the default`() {
        assertEquals(CloudInput.Mode.TRACKPAD, CloudInput.Mode.of("trackpad"))
        assertEquals(CloudInput.Mode.TOUCH, CloudInput.Mode.of(null))
        assertEquals(CloudInput.Mode.TOUCH, CloudInput.Mode.of("x"))
    }

    @Test fun `two fingers pinch, scroll or tap`() {
        assertEquals(CloudInput.Gesture.PINCH, CloudInput.twoFinger(0f, 1.3f, 10f))
        assertEquals(CloudInput.Gesture.PINCH, CloudInput.twoFinger(50f, 0.7f, 10f))
        assertEquals(CloudInput.Gesture.TWO_SCROLL, CloudInput.twoFinger(30f, 1.02f, 10f))
        assertNull(CloudInput.twoFinger(3f, 1.01f, 10f))
        assertEquals(CloudInput.Gesture.TWO_TAP, CloudInput.twoFingerEnd(null, 150))
        assertNull(CloudInput.twoFingerEnd(null, 900))
        assertEquals(CloudInput.Gesture.TWO_SCROLL, CloudInput.twoFingerEnd(CloudInput.Gesture.TWO_SCROLL, 100))
        // two-finger scroll sends arrow keys: fingers up = page down
        assertEquals(listOf("Down", "Down"), CloudWindow.scrollKeys(-120f, 56f))
    }

    @Test fun `the trackpad cursor moves relative, faster on flicks, and stays on the desktop`() {
        // a 400x300 view shows the desktop at 0.390625 → 2.56 desktop px per view px
        val per = CloudInput.desktopPerView(400f, 300f, 1f)
        assertEquals(2.56f, per, 0.001f)
        assertEquals(1.28f, CloudInput.desktopPerView(400f, 300f, 2f), 0.001f)
        val (x1, _) = CloudInput.moveCursor(500f, 300f, 2f, 0f, per, speed = 1f)
        assertTrue(x1 > 500f && x1 < 510f)
        val slow = CloudInput.moveCursor(500f, 300f, 10f, 0f, per, 1f).first - 500f
        val fast = CloudInput.moveCursor(500f, 300f, 40f, 0f, per, 1f).first - 500f
        assertTrue(fast > slow * 4) // acceleration
        val (cx, cy) = CloudInput.moveCursor(1000f, 10f, 500f, -500f, per)
        assertEquals(CloudWindow.W - 1f, cx, eps); assertEquals(0f, cy, eps)
        assertEquals(512f to 384f, CloudInput.CURSOR_HOME)
    }

    @Test fun `a zoomed picture pans only as far as it overflows`() {
        // 400x300 view, desktop fits exactly; at 2x it overflows by 400 x 300 → ±200 x ±150
        assertEquals(200f to -150f, CloudInput.clampPan(999f, -999f, 2f, 400f, 300f))
        assertEquals(0f to 0f, CloudInput.clampPan(50f, 50f, 1f, 400f, 300f))
        // a tall view (fill mode): 400x600 shows the desktop 400x300; at 2x it overflows sideways only
        val (x, y) = CloudInput.clampPan(500f, 500f, 2f, 400f, 600f)
        assertEquals(200f, x, eps); assertEquals(0f, y, eps)
    }

    // ---------------------------------------------------------------- sticky modifiers and keys

    @Test fun `sticky modifiers go once, lock, then off`() {
        var m = CloudInput.Mods()
        assertFalse(m.any)
        m = m.tap(CloudInput.Mod.CTRL)
        assertEquals(CloudInput.Latch.ONCE, m.of(CloudInput.Mod.CTRL))
        assertEquals("ctrl+c", m.combo("c"))
        m = m.tap(CloudInput.Mod.SHIFT).tap(CloudInput.Mod.SHIFT) // shift locked
        assertEquals("ctrl+shift+Tab", m.combo("Tab"))
        m = m.afterUse()
        assertEquals(CloudInput.Latch.OFF, m.of(CloudInput.Mod.CTRL))
        assertEquals(CloudInput.Latch.LOCKED, m.of(CloudInput.Mod.SHIFT))
        assertEquals(CloudInput.Latch.OFF, m.tap(CloudInput.Mod.SHIFT).of(CloudInput.Mod.SHIFT))
        // order is always ctrl, alt, shift, super
        assertEquals("ctrl+alt+super+Delete", CloudInput.Mods().tap(CloudInput.Mod.SUPER).tap(CloudInput.Mod.ALT).tap(CloudInput.Mod.CTRL).combo("Delete"))
    }

    @Test fun `a typed letter with modifiers becomes a combo`() {
        val ctrl = CloudInput.Mods().tap(CloudInput.Mod.CTRL)
        assertEquals("ctrl+v", CloudInput.textAsCombo("V", ctrl))
        assertNull(CloudInput.textAsCombo("v", CloudInput.Mods()))
        assertNull(CloudInput.textAsCombo("hello", ctrl))
        assertNull(CloudInput.textAsCombo("س", ctrl))
    }

    @Test fun `every key and combo passes the proxy's key filter`() {
        val keyRe = Regex("^[A-Za-z0-9_+\\- ]{1,40}$")
        (CloudInput.KEYS + CloudInput.COMBOS).forEach { assertTrue(it.second, keyRe.matches(it.second)) }
        assertTrue(CloudInput.COMBOS.map { it.second }.containsAll(listOf("ctrl+c", "ctrl+v", "ctrl+z", "alt+Tab")))
    }

    @Test fun `hardware keys map to xdotool names`() {
        assertEquals("Return", CloudInput.hwKey("KEYCODE_ENTER"))
        assertEquals("a", CloudInput.hwKey("KEYCODE_A"))
        assertEquals("7", CloudInput.hwKey("KEYCODE_7"))
        assertEquals("F11", CloudInput.hwKey("KEYCODE_F11"))
        assertEquals("BackSpace", CloudInput.hwKey("KEYCODE_DEL"))
        assertEquals("Delete", CloudInput.hwKey("KEYCODE_FORWARD_DEL"))
        assertEquals("KP_4", CloudInput.hwKey("KEYCODE_NUMPAD_4"))
        assertNull(CloudInput.hwKey("KEYCODE_VOLUME_UP"))
        assertNull(CloudInput.hwKey("KEYCODE_F13"))
    }

    @Test fun `hardware keyboard types characters and sends combos`() {
        assertEquals(CloudInput.Hw.Type("a"), CloudInput.hardware("KEYCODE_A", 'a'.code, false, false, false, false))
        assertEquals(CloudInput.Hw.Type("A"), CloudInput.hardware("KEYCODE_A", 'A'.code, false, false, true, false))
        assertEquals(CloudInput.Hw.Type("ش"), CloudInput.hardware("KEYCODE_A", 'ش'.code, false, false, false, false))
        assertEquals(CloudInput.Hw.Key("ctrl+c"), CloudInput.hardware("KEYCODE_C", 'c'.code, true, false, false, false))
        assertEquals(CloudInput.Hw.Key("ctrl+shift+t"), CloudInput.hardware("KEYCODE_T", 'T'.code, true, false, true, false))
        assertEquals(CloudInput.Hw.Key("alt+Tab"), CloudInput.hardware("KEYCODE_TAB", '\t'.code, false, true, false, false))
        assertEquals(CloudInput.Hw.Key("Return"), CloudInput.hardware("KEYCODE_ENTER", '\n'.code, false, false, false, false))
        assertEquals(CloudInput.Hw.Key("super+e"), CloudInput.hardware("KEYCODE_E", 'e'.code, false, false, false, true))
        assertNull(CloudInput.hardware("KEYCODE_SHIFT_LEFT", 0, false, false, true, false))
        assertNull(CloudInput.hardware("KEYCODE_VOLUME_UP", 0, false, false, false, false))
        // the on-screen sticky Ctrl applies to the hardware key too
        assertEquals(CloudInput.Hw.Key("ctrl+a"), CloudInput.hardware("KEYCODE_A", 'a'.code, false, false, false, false, CloudInput.Mods().tap(CloudInput.Mod.CTRL)))
    }

    @Test fun `a mouse wheel scrolls with arrow keys`() {
        assertEquals(listOf("Down", "Down", "Down"), CloudInput.wheelKeys(1f))
        assertEquals(List(6) { "Up" }, CloudInput.wheelKeys(-5f))
        assertEquals(listOf("Down"), CloudInput.wheelKeys(0.1f))
        assertTrue(CloudInput.wheelKeys(0f).isEmpty())
    }

    // ---------------------------------------------------------------- link quality and presets

    @Test fun `link quality follows the frame round trip`() {
        val l = CloudVitals.Link()
        assertEquals(CloudVitals.Quality.GOOD, l.quality) // nothing measured yet
        l.ok(400); assertEquals(400L, l.ms); assertEquals(CloudVitals.Quality.GOOD, l.quality)
        repeat(12) { l.ok(3_000) }
        assertEquals(CloudVitals.Quality.POOR, l.quality)
        repeat(12) { l.ok(1_500) }
        assertEquals(CloudVitals.Quality.FAIR, l.quality)
        repeat(3) { l.fail() }
        assertEquals(CloudVitals.Quality.OFFLINE, l.quality)
        l.ok(500); assertEquals(0, l.fails)
    }

    @Test fun `presets stretch the frame pace and auto slows down on a slow link`() {
        val base = CloudWindow.Pace.WATCH_MS
        assertEquals(base, CloudVitals.pace(base, CloudVitals.Preset.SMOOTH, CloudVitals.Quality.POOR, 300))
        assertEquals(base * 2, CloudVitals.pace(base, CloudVitals.Preset.BALANCED, CloudVitals.Quality.GOOD, 300))
        assertEquals(base * 4, CloudVitals.pace(base, CloudVitals.Preset.SAVER, CloudVitals.Quality.GOOD, 300))
        assertEquals(base, CloudVitals.pace(base, CloudVitals.Preset.AUTO, CloudVitals.Quality.GOOD, 300))
        assertEquals(base * 3, CloudVitals.pace(base, CloudVitals.Preset.AUTO, CloudVitals.Quality.POOR, 3_000))
        // never faster than the link answers
        assertEquals(6_000L, CloudVitals.pace(700, CloudVitals.Preset.SMOOTH, CloudVitals.Quality.POOR, 5_000))
        assertTrue(CloudVitals.pace(20_000, CloudVitals.Preset.SAVER, CloudVitals.Quality.OFFLINE, null) <= 60_000)
        assertEquals(CloudVitals.Preset.AUTO, CloudVitals.Preset.of("nope"))
        assertEquals(CloudVitals.Preset.SAVER, CloudVitals.Preset.of("saver"))
    }

    // ---------------------------------------------------------------- daily minutes and idle guards

    @Test fun `usage warns at 80 percent and says what is left`() {
        val ok = CloudVitals.usage(10 * 60, 20)
        assertEquals(CloudVitals.Level.OK, ok.level); assertEquals(10, ok.leftMin)
        val warn = CloudVitals.usage(16 * 60, 20)
        assertEquals(CloudVitals.Level.WARN, warn.level); assertEquals(4, warn.leftMin); assertEquals(0.8f, warn.fraction, eps)
        val out = CloudVitals.usage(25 * 60, 20)
        assertEquals(CloudVitals.Level.OUT, out.level); assertEquals(0L, out.leftSec); assertEquals(1f, out.fraction, eps)
        assertEquals(CloudVitals.Level.OUT, CloudVitals.usage(0, 0).level)
    }

    @Test fun `idle pauses after the chosen minutes unless something runs`() {
        val min = 60_000L
        assertTrue(CloudVitals.idle(10 * min, 0, 0, running = false, limitMin = 5))
        assertFalse(CloudVitals.idle(10 * min, 6 * min, 0, false, 5)) // you touched it 4 min ago
        assertFalse(CloudVitals.idle(10 * min, 0, 7 * min, false, 5)) // Saqr acted 3 min ago
        assertFalse(CloudVitals.idle(10 * min, 0, 0, running = true, limitMin = 5))
        assertFalse(CloudVitals.idle(99 * min, 0, 0, false, limitMin = 0)) // off
        assertEquals(5, CloudVitals.IDLE_DEFAULT)
        assertTrue(CloudVitals.IDLE_DEFAULT in CloudVitals.IDLE_CHOICES)
    }

    // ---------------------------------------------------------------- Saqr's caption and trail

    @Test fun `labels become steps the window can say in your language`() {
        assertEquals(CloudVitals.Caption(CloudVitals.Step.CLICK, ""), CloudVitals.caption("cloud_desktop: click "))
        assertEquals(CloudVitals.Caption(CloudVitals.Step.TYPE, "hello world"), CloudVitals.caption("cloud_desktop: type hello world"))
        assertEquals(CloudVitals.Caption(CloudVitals.Step.KEY, "ctrl+c"), CloudVitals.caption("cloud_desktop: key ctrl+c"))
        assertEquals(CloudVitals.Step.LOOK, CloudVitals.caption("cloud_desktop: look ")!!.step)
        assertEquals(CloudVitals.Step.START, CloudVitals.caption("cloud_desktop: start")!!.step)
        assertEquals(CloudVitals.Caption(CloudVitals.Step.RUN, "./gradlew build"), CloudVitals.caption("cloud_run: ./gradlew build"))
        assertEquals(CloudVitals.Step.TEST, CloudVitals.caption("cloud_test")!!.step)
        assertEquals(CloudVitals.Step.SYNC, CloudVitals.caption("cloud_sync")!!.step)
        assertEquals(CloudVitals.Step.OTHER, CloudVitals.caption("open Chromium")!!.step)
        assertNull(CloudVitals.caption("  "))
        assertTrue(CloudVitals.caption("cloud_run: " + "x".repeat(300))!!.detail.length <= 60)
    }

    @Test fun `the click trail keeps the last points and fades them`() {
        val t = CloudVitals.Trail(cap = 3, ttlMs = 1_000)
        t.add(1, 1, 100); t.add(1, 1, 100) // same click twice is one point
        t.add(2, 2, 200); t.add(3, 3, 300); t.add(4, 4, 400)
        val pts = t.points(450)
        assertEquals(listOf(2, 3, 4), pts.map { it.x })
        assertEquals(0.95f, t.alpha(pts.last(), 450), eps)
        assertEquals(listOf(4), t.points(1_350).map { it.x })
        assertTrue(t.points(5_000).isEmpty())
    }
}

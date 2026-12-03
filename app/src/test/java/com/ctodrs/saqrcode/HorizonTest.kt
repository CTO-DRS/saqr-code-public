package com.ctodrs.saqrcode

import androidx.compose.ui.geometry.Offset
import com.ctodrs.saqrcode.core.agent.RunInfo
import com.ctodrs.saqrcode.core.agent.RunWait
import com.ctodrs.saqrcode.core.agent.delegation.Delegation
import com.ctodrs.saqrcode.core.agent.orchestra.Horizon
import com.ctodrs.saqrcode.features.home.ui.screens.arcPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.2.8 «الأفق»: project rings, the greeting, the pinned-project hint and the falcon arc geometry. */
class HorizonTest {
    private val now = 10_000_000L
    private fun d(p: String, s: Delegation.Status, at: Long = now - 1000, progress: Int = -1) =
        Delegation(id = "$p-$at", project = p, goal = "g", status = s, dedupeKey = p, createdAt = 1, updatedAt = at, progress = progress)

    @Test fun `rings order what needs the user first and keep recency inside a group`() {
        val runs = listOf(RunInfo("b", 1, progress = 40), RunInfo("e", 1, wait = RunWait(RunWait.Kind.values().first())))
        val dels = listOf(d("c", Delegation.Status.FAILED), d("d", Delegation.Status.COMPLETED), d("f", Delegation.Status.COMPLETED, at = now - Horizon.DONE_MS - 1))
        val r = Horizon.rings(listOf("a", "b", "c", "d", "e", "f"), runs, dels, focus = null, now = now)
        assertEquals(listOf("e", "c", "b", "d", "a", "f"), r.map { it.project })
        assertEquals(Horizon.Kind.WORKING, r.first { it.project == "b" }.kind)
        assertEquals(40, r.first { it.project == "b" }.progress)
        assertEquals(Horizon.Kind.IDLE, r.first { it.project == "f" }.kind)
    }

    @Test fun `the pinned project leads and caps hold`() {
        val many = (1..20).map { "p$it" }
        val r = Horizon.rings(many, emptyList(), emptyList(), focus = "p17", now = now)
        assertEquals("p17", r.first().project); assertTrue(r.first().focused)
        assertEquals(Horizon.MAX, r.size)
    }

    @Test fun `focus line only for a real project`() {
        assertTrue(Horizon.focusLine("site", listOf("site"))!!.contains("\"site\""))
        assertNull(Horizon.focusLine("gone", listOf("site")))
        assertNull(Horizon.focusLine(null, listOf("site")))
    }

    @Test fun `greeting follows the hour and summarises`() {
        val rings = listOf(Horizon.Ring("a", Horizon.Kind.WAITING), Horizon.Ring("b", Horizon.Kind.WORKING, 30))
        val (g, s) = Horizon.headline(8, rings, arabic = true)
        assertEquals("صباح الخير", g); assertEquals("1 تحتاجك · 1 تعمل الآن", s)
        assertEquals("مساء الخير", Horizon.headline(19, emptyList(), true).first)
        assertTrue(Horizon.headline(19, emptyList(), true).second.startsWith("كل شيء هادئ"))
        assertEquals("30%", Horizon.badge(rings[1], true))
    }

    @Test fun `falcon arc fans up toward the middle and mirrors in RTL`() {
        val a = Offset(100f, 800f)
        val ltr = (0 until 5).map { arcPoint(a, it, 5, 100f, rtl = false) }
        val rtl = (0 until 5).map { arcPoint(a, it, 5, 100f, rtl = true) }
        assertTrue(ltr.all { it.y < a.y })
        assertTrue(ltr.last().x > ltr.first().x)
        ltr.zip(rtl).forEach { (l, r) -> assertEquals(a.x - (l.x - a.x), r.x, 0.01f); assertEquals(l.y, r.y, 0.01f) }
    }
}

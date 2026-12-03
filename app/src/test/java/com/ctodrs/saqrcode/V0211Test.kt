package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.ScheduleStore
import com.ctodrs.saqrcode.core.agent.ScheduledTask
import com.ctodrs.saqrcode.core.agent.cloud.CloudExtras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** v0.2.11: schedules managed from the room, phone → machine clipboard. */
class V0211Test {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun `schedules pause, resume and delete from the room`() {
        val s = ScheduleStore(java.io.File(tmp.root, "schedules.json"))
        val now = 1_000_000L
        s.put(ScheduledTask("a", "p", "daily", ScheduledTask.Kind.DAILY, hour = 9, minute = 0, createdAt = now))
        s.put(ScheduledTask("b", "p", "once", ScheduledTask.Kind.ONCE, at = now - 10, createdAt = now - 100, lastRunAt = now - 5, enabled = false))
        assertEquals(false, s.setEnabled("a", false, now)!!.enabled)
        assertEquals(true, s.setEnabled("a", true, now)!!.enabled)
        assertNull("a one-off that already ran cannot resume", s.setEnabled("b", true, now))
        assertEquals("b", s.remove("b")!!.id)
        assertNull(s.remove("b"))
        assertEquals(listOf("a"), s.all().map { it.id })
    }

    @Test fun `phone clipboard reaches the machine intact`() {
        val cmd = CloudExtras.clipWrite("مرحبا 'quote' \$HOME `x`")
        assertTrue(cmd.matches(Regex("^echo [A-Za-z0-9+/=]+ \\| base64 -d \\| bash$")))
        val body = String(java.util.Base64.getDecoder().decode(cmd.split(' ')[1]))
        val inner = Regex("echo ([A-Za-z0-9+/=]+) \\| base64 -d \\| xclip").find(body)!!.groupValues[1]
        assertEquals("مرحبا 'quote' \$HOME `x`", String(java.util.Base64.getDecoder().decode(inner)))
        assertTrue(body.contains("disown") && body.contains("DISPLAY=:0"))
    }
}

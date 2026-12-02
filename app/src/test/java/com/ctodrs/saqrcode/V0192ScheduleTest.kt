package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.ScheduleStore
import com.ctodrs.saqrcode.core.agent.ScheduledTask
import com.ctodrs.saqrcode.core.agent.Schedules
import com.ctodrs.saqrcode.core.agent.ToolRegistry
import com.ctodrs.saqrcode.core.agent.Tools
import java.nio.file.Files
import java.time.ZoneId
import java.time.ZonedDateTime
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.1.92: scheduled tasks — next-fire math, parsing, the tool's create/list/cancel and the store. */
class V0192ScheduleTest {
    private val zone = ZoneId.of("Asia/Riyadh")
    private val now = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
    private fun store() = ScheduleStore(Files.createTempDirectory("sch").resolve("s.json").toFile())

    @Test fun `daily fires today when the time is ahead, else tomorrow`() {
        val t = ScheduledTask("a", "p", "x", ScheduledTask.Kind.DAILY, hour = 11, minute = 30)
        assertEquals(now + 90 * 60_000L, Schedules.nextFire(t, now, zone))
        val early = t.copy(hour = 9)
        assertEquals(now + 23 * 3_600_000L + 30 * 60_000L, Schedules.nextFire(early, now, zone))
    }

    @Test fun `once fires one time and interval keeps its floor`() {
        val once = ScheduledTask("b", "p", "x", ScheduledTask.Kind.ONCE, at = now + 60_000)
        assertEquals(now + 60_000, Schedules.nextFire(once, now, zone))
        assertNull(Schedules.nextFire(once.copy(lastRunAt = now), now, zone))
        val iv = ScheduledTask("c", "p", "x", ScheduledTask.Kind.INTERVAL, everyMin = 5, createdAt = now)
        assertEquals(now + Schedules.MIN_INTERVAL_MIN * 60_000L, Schedules.nextFire(iv, now, zone))
        assertNull(Schedules.nextFire(iv.copy(enabled = false), now, zone))
    }

    @Test fun `parses clock and when`() {
        assertEquals(7 to 5, Schedules.parseClock("7:05"))
        assertNull(Schedules.parseClock("24:00"))
        assertEquals(now + 30 * 60_000L, Schedules.parseWhen("in 30m", now, zone))
        assertEquals(now + 2 * 3_600_000L, Schedules.parseWhen("in 2h", now, zone))
        assertEquals(now + 3_600_000L, Schedules.parseWhen("2026-12-02 11:00", now, zone))
        assertNull(Schedules.parseWhen("tomorrow", now, zone))
    }

    @Test fun `tool creates, lists and cancels within its project`() {
        val s = store(); val armed = ArrayList<ScheduledTask>()
        var n = 0
        val out = Schedules.handle(JSONObject().put("prompt", "run the tests").put("daily_at", "03:00"), "proj", s, now, { armed += it }, zone) { "id${n++}" }
        assertTrue(out, out.startsWith("Scheduled: id0"))
        assertEquals(1, armed.size)
        assertTrue(Schedules.handle(JSONObject().put("action", "list"), "proj", s, now, {}, zone).contains("daily at 03:00"))
        assertEquals("No scheduled tasks in this project.", Schedules.handle(JSONObject().put("action", "list"), "other", s, now, {}, zone))
        assertTrue(Schedules.handle(JSONObject().put("action", "cancel").put("id", "id0"), "other", s, now, {}, zone).startsWith("Error"))
        assertEquals("Cancelled id0.", Schedules.handle(JSONObject().put("action", "cancel").put("id", "id0"), "proj", s, now, { armed += it }, zone))
        assertNull(Schedules.nextFire(armed.last(), now, zone))
    }

    @Test fun `tool refuses bad input`() {
        val s = store()
        fun call(o: JSONObject) = Schedules.handle(o, "p", s, now, {}, zone)
        assertTrue(call(JSONObject().put("daily_at", "03:00")).startsWith("Error"))
        assertTrue(call(JSONObject().put("prompt", "x").put("every_minutes", 5)).startsWith("Error"))
        assertTrue(call(JSONObject().put("prompt", "x").put("when", "2020-01-01 10:00")).startsWith("Error"))
        assertTrue(call(JSONObject().put("prompt", "x")).startsWith("Error"))
    }

    @Test fun `store round-trips and the tool is registered`() {
        val s = store()
        val t = ScheduledTask("z", "p", "نص عربي", ScheduledTask.Kind.INTERVAL, everyMin = 60, createdAt = now)
        s.put(t)
        assertEquals(t, s.get("z"))
        assertNotNull(ToolRegistry.get(Tools.SCHEDULE))
    }
}

/** v0.1.93: /schedules lists them; the fire notification names the project. */
class V0193SchedulesCommandTest {
    @Test fun `schedules command and alias resolve`() {
        val c = com.ctodrs.saqrcode.core.agent.SlashCommands.parse("/مجدولة", emptyList())
        assertEquals(com.ctodrs.saqrcode.core.agent.SlashCommands.SCHEDULES, c?.command?.name)
        assertTrue(c!!.command.template.contains("schedule_task"))
        assertTrue(com.ctodrs.saqrcode.core.agent.NotifText.scheduledTitle("app", "ar").contains("app"))
    }
}

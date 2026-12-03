package com.ctodrs.saqrcode.core.agent

import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject

/**
 * v0.1.92 «المهام المجدولة» · Scheduled tasks.
 *
 * The agent can book a prompt to run later in the same project: once at a time, every day at a
 * time, or every N minutes. When it fires, the prompt is sent to that project's chat as if the
 * user typed it (approval cards and the budget still apply). The table lives in
 * `files/agent/schedules.json`; alarms are armed by the app ([RunHooks.armSchedule]).
 *
 * Pure logic + a small file store, unit-tested in V0192ScheduleTest.
 */
data class ScheduledTask(
    val id: String,
    val project: String,
    val prompt: String,
    val kind: Kind,
    /** ONCE: epoch millis to fire at. */
    val at: Long = 0,
    /** DAILY: local hour and minute. */
    val hour: Int = 0,
    val minute: Int = 0,
    /** INTERVAL: minutes between runs (>= [Schedules.MIN_INTERVAL_MIN]). */
    val everyMin: Int = 0,
    val createdAt: Long = 0,
    val lastRunAt: Long = 0,
    val enabled: Boolean = true,
) {
    enum class Kind { ONCE, DAILY, INTERVAL }

    fun toJson(): JSONObject = JSONObject().put("id", id).put("project", project).put("prompt", prompt)
        .put("kind", kind.name.lowercase()).put("at", at).put("hour", hour).put("minute", minute)
        .put("every_min", everyMin).put("created_at", createdAt).put("last_run_at", lastRunAt).put("enabled", enabled)

    companion object {
        fun fromJson(o: JSONObject): ScheduledTask? {
            val kind = when (o.optString("kind")) { "once" -> Kind.ONCE; "daily" -> Kind.DAILY; "interval" -> Kind.INTERVAL; else -> return null }
            val id = o.optString("id").ifBlank { return null }
            return ScheduledTask(id, o.optString("project"), o.optString("prompt"), kind, o.optLong("at"), o.optInt("hour"),
                o.optInt("minute"), o.optInt("every_min"), o.optLong("created_at"), o.optLong("last_run_at"), o.optBoolean("enabled", true))
        }
    }
}

object Schedules {
    const val MIN_INTERVAL_MIN = 15
    const val MAX_ACTIVE = 12
    const val MAX_PROMPT = 2_000

    /** The next time [t] should fire after [now], or null when it never will again. */
    fun nextFire(t: ScheduledTask, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (!t.enabled) return null
        return when (t.kind) {
            ScheduledTask.Kind.ONCE -> if (t.lastRunAt == 0L) t.at.coerceAtLeast(now + 1_000) else null
            ScheduledTask.Kind.DAILY -> {
                val n = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
                var f = n.with(LocalTime.of(t.hour.coerceIn(0, 23), t.minute.coerceIn(0, 59))).withSecond(0).withNano(0)
                if (!f.isAfter(n)) f = f.plusDays(1)
                f.toInstant().toEpochMilli()
            }
            ScheduledTask.Kind.INTERVAL -> {
                val step = t.everyMin.coerceAtLeast(MIN_INTERVAL_MIN) * 60_000L
                val base = if (t.lastRunAt > 0) t.lastRunAt else t.createdAt.takeIf { it > 0 } ?: now
                (base + step).coerceAtLeast(now + 1_000)
            }
        }
    }

    /** "HH:MM" or "H:MM" → (hour, minute). */
    fun parseClock(s: String): Pair<Int, Int>? {
        val m = Regex("^(\\d{1,2}):(\\d{2})$").find(s.trim()) ?: return null
        val h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt()
        return if (h in 0..23 && mi in 0..59) h to mi else null
    }

    /** "YYYY-MM-DD HH:MM" (local) or "in 30m" / "in 2h" → epoch millis. */
    fun parseWhen(s: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val t = s.trim().lowercase()
        Regex("^in\\s+(\\d{1,4})\\s*(m|min|minutes?|h|hours?)$").find(t)?.let {
            val n = it.groupValues[1].toLong()
            return now + if (it.groupValues[2].startsWith("h")) n * 3_600_000 else n * 60_000
        }
        val m = Regex("^(\\d{4}-\\d{2}-\\d{2})[ t](\\d{1,2}:\\d{2})$").find(t) ?: return null
        val (h, mi) = parseClock(m.groupValues[2]) ?: return null
        val d = runCatching { LocalDate.parse(m.groupValues[1]) }.getOrNull() ?: return null
        return d.atTime(h, mi).atZone(zone).toInstant().toEpochMilli()
    }

    fun describe(t: ScheduledTask, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val whenTxt = when (t.kind) {
            ScheduledTask.Kind.ONCE -> "once at " + fmt(t.at, zone)
            ScheduledTask.Kind.DAILY -> String.format(java.util.Locale.US, "daily at %02d:%02d", t.hour, t.minute)
            ScheduledTask.Kind.INTERVAL -> "every ${t.everyMin} min"
        }
        val next = nextFire(t, now, zone)?.let { " · next " + fmt(it, zone) } ?: " · finished"
        return "${t.id} · $whenTxt$next · \"${t.prompt.lineSequence().first().take(80)}\""
    }

    private fun fmt(ms: Long, zone: ZoneId) = ZonedDateTime.ofInstant(Instant.ofEpochMilli(ms), zone).let {
        String.format(java.util.Locale.US, "%04d-%02d-%02d %02d:%02d", it.year, it.monthValue, it.dayOfMonth, it.hour, it.minute)
    }

    /**
     * The `schedule_task` tool. Actions: create (prompt + when/daily_at/every_minutes), list, cancel (id).
     * [arm] books the alarm for a task (or cancels it when its next fire is null).
     */
    fun handle(a: JSONObject, project: String, store: ScheduleStore, now: Long, arm: (ScheduledTask) -> Unit,
               zone: ZoneId = ZoneId.systemDefault(), newId: () -> String = { "s" + (now % 1_000_000_000).toString(36) }): String {
        return when (a.optString("action", "create").lowercase()) {
            "list" -> {
                val mine = store.all().filter { it.project == project && nextFire(it, now, zone) != null }
                if (mine.isEmpty()) "No scheduled tasks in this project." else mine.joinToString("\n") { describe(it, now, zone) }
            }
            "cancel" -> {
                val id = a.optString("id")
                val t = store.all().firstOrNull { it.id == id && it.project == project } ?: return "Error: no scheduled task with id '$id' in this project."
                val off = t.copy(enabled = false)
                store.put(off); arm(off)
                "Cancelled ${t.id}."
            }
            "create" -> {
                val prompt = a.optString("prompt").trim()
                if (prompt.isBlank()) return "Error: prompt is required."
                if (prompt.length > MAX_PROMPT) return "Error: prompt is longer than $MAX_PROMPT characters."
                val active = store.all().count { nextFire(it, now, zone) != null }
                if (active >= MAX_ACTIVE) return "Error: $MAX_ACTIVE scheduled tasks are already active; cancel one first."
                val daily = a.optString("daily_at").takeIf { it.isNotBlank() }
                val every = a.optInt("every_minutes", 0)
                val whenTxt = a.optString("when").takeIf { it.isNotBlank() }
                val base = ScheduledTask(newId(), project, prompt, ScheduledTask.Kind.ONCE, createdAt = now)
                val t = when {
                    daily != null -> {
                        val (h, m) = parseClock(daily) ?: return "Error: daily_at must be HH:MM (24h, local time)."
                        base.copy(kind = ScheduledTask.Kind.DAILY, hour = h, minute = m)
                    }
                    every > 0 -> {
                        if (every < MIN_INTERVAL_MIN) return "Error: every_minutes must be at least $MIN_INTERVAL_MIN."
                        base.copy(kind = ScheduledTask.Kind.INTERVAL, everyMin = every)
                    }
                    whenTxt != null -> {
                        val at = parseWhen(whenTxt, now, zone) ?: return "Error: when must be 'YYYY-MM-DD HH:MM' (local) or 'in 30m' / 'in 2h'."
                        if (at <= now) return "Error: that time has already passed."
                        base.copy(at = at)
                    }
                    else -> return "Error: give one of when, daily_at or every_minutes."
                }
                store.put(t); arm(t)
                "Scheduled: " + describe(t, now, zone) + ". It will run in this project's chat as a new message from the user."
            }
            else -> "Error: action must be create, list or cancel."
        }
    }
}

/** The schedules table on disk. Thread-safe; a broken file reads as empty. */
class ScheduleStore(private val file: File) {
    @Synchronized fun all(): List<ScheduledTask> = runCatching {
        if (!file.isFile) emptyList() else JSONArray(file.readText()).let { arr -> (0 until arr.length()).mapNotNull { ScheduledTask.fromJson(arr.getJSONObject(it)) } }
    }.getOrDefault(emptyList())

    @Synchronized fun get(id: String): ScheduledTask? = all().firstOrNull { it.id == id }

    @Synchronized fun put(t: ScheduledTask) {
        val rest = all().filter { it.id != t.id }
        write(rest + t)
    }

    /** v0.2.11: deletes a task for good (the room's delete). */
    @Synchronized fun remove(id: String): ScheduledTask? {
        val list = all(); val t = list.firstOrNull { it.id == id } ?: return null
        write(list.filter { it.id != id }); return t
    }

    /** v0.2.11: pause or resume from the room; resuming a one-off whose time passed is refused. */
    @Synchronized fun setEnabled(id: String, on: Boolean, now: Long): ScheduledTask? {
        val t = get(id) ?: return null
        val n = t.copy(enabled = on)
        if (on && Schedules.nextFire(n, now) == null) return null
        put(n); return n
    }

    /** Drops tasks that will never fire again and are older than a week. */
    @Synchronized fun prune(now: Long) = write(all().filter { Schedules.nextFire(it, now) != null || now - maxOf(it.lastRunAt, it.createdAt) < 7 * 86_400_000L })

    private fun write(list: List<ScheduledTask>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(JSONArray(list.map { it.toJson() }).toString())
        if (!tmp.renameTo(file)) { file.writeText(tmp.readText()); tmp.delete() }
    }
}

package com.ctodrs.saqrcode.core.agent.cloud

/**
 * v0.2.13 · the window's health (pure, JVM-tested in V0213Test): how fast the link answers and how good it is,
 * how often to ask for a frame on that link (presets + automatic), the daily-minutes guard and the idle guard,
 * and Saqr's step caption and click trail.
 *
 * v0.2.13 had only one lever (the proxy's fixed 1024×768 PNG): how often a frame is fetched. Since v0.2.14 the
 * machine's helper also sets quality, scale and resolution (CloudScreen); these presets still set the pace.
 */
object CloudVitals {

    // ---------------------------------------------------------------- link quality

    enum class Quality { GOOD, FAIR, POOR, OFFLINE }

    const val GOOD_MS = 900L
    const val FAIR_MS = 2_200L

    /** A frame round-trip meter: an exponential average of the times, and the failures in a row. */
    class Link(private val alpha: Float = 0.35f) {
        var ms: Long? = null; private set
        var fails: Int = 0; private set
        fun ok(roundTripMs: Long) {
            val t = roundTripMs.coerceAtLeast(0)
            ms = ms?.let { (it + alpha * (t - it)).toLong() } ?: t
            fails = 0
        }
        fun fail() { fails++ }
        val quality: Quality get() = quality(ms, fails)
    }

    fun quality(ms: Long?, fails: Int): Quality = when {
        fails >= 3 -> Quality.OFFLINE
        ms == null -> Quality.GOOD
        ms <= GOOD_MS -> Quality.GOOD
        ms <= FAIR_MS -> Quality.FAIR
        else -> Quality.POOR
    }

    /** v0.2.14: how often the window measures the true round trips (phone → proxy, phone → machine). */
    const val PING_EVERY_MS = 20_000L

    /**
     * v0.2.14: the latency the chip shows. The machine round trip (helper `ping` through the proxy) is the true
     * cost of every action; without it, the frame round trip as before.
     */
    fun shownMs(machineMs: Long?, frameMs: Long?): Long? = machineMs ?: frameMs

    // ---------------------------------------------------------------- frame-rate presets

    enum class Preset(val id: String) {
        AUTO("auto"), SMOOTH("smooth"), BALANCED("balanced"), SAVER("saver");
        companion object { fun of(id: String?): Preset = entries.firstOrNull { it.id == id } ?: AUTO }
    }

    /** How much slower than the base pace a preset asks for frames; Auto follows the link. */
    fun factor(p: Preset, q: Quality): Float = when (p) {
        Preset.SMOOTH -> 1f
        Preset.BALANCED -> 2f
        Preset.SAVER -> 4f
        Preset.AUTO -> when (q) { Quality.GOOD -> 1f; Quality.FAIR -> 1.5f; Quality.POOR -> 3f; Quality.OFFLINE -> 4f }
    }

    /**
     * The wait before the next frame: the base pace (CloudWindow.Pace) stretched by the preset, never faster than
     * the link can answer (1.2× its round trip), never longer than a minute.
     */
    fun pace(baseMs: Long, p: Preset, q: Quality, linkMs: Long?): Long {
        val stretched = (baseMs * factor(p, q)).toLong()
        val floor = ((linkMs ?: 0L) * 1.2).toLong()
        return maxOf(stretched, floor).coerceIn(baseMs.coerceAtMost(60_000), 60_000)
    }

    // ---------------------------------------------------------------- daily minutes guard

    enum class Level { OK, WARN, OUT }

    const val WARN_AT = 0.8f

    data class Usage(val fraction: Float, val leftSec: Long, val level: Level) {
        val leftMin: Int get() = (leftSec / 60).toInt()
    }

    fun usage(usedSec: Long, dailyMin: Int): Usage {
        val total = dailyMin.coerceAtLeast(0) * 60L
        val left = (total - usedSec).coerceAtLeast(0)
        val f = if (total <= 0) 1f else (usedSec.toFloat() / total).coerceIn(0f, 1f)
        val level = when { left <= 0 -> Level.OUT; f >= WARN_AT -> Level.WARN; else -> Level.OK }
        return Usage(f, left, level)
    }

    // ---------------------------------------------------------------- idle guard

    /** Choices for "pause after … minutes idle"; 0 = never. */
    val IDLE_CHOICES = listOf(0, 3, 5, 10, 15)
    const val IDLE_DEFAULT = 5

    /**
     * Idle = nobody touched the window and Saqr did nothing on the machine for [limitMin] minutes, and no command
     * is running. Then the window stops fetching frames (each costs cloud seconds) and offers to stop the machine.
     */
    fun idle(now: Long, lastUser: Long, lastAgent: Long, running: Boolean, limitMin: Int): Boolean =
        limitMin > 0 && !running && now - maxOf(lastUser, lastAgent) >= limitMin * 60_000L

    // ---------------------------------------------------------------- Saqr's step caption

    enum class Step { CLICK, TYPE, KEY, LOOK, START, RUN, TEST, SYNC, OTHER }

    data class Caption(val step: Step, val detail: String)

    /**
     * The machine's current label (what CloudHub shows as its command or a click's label) → the step Saqr is on,
     * so the UI can say it in the user's language. Labels come from AgentSessionDeviceTools: "cloud_desktop: click",
     * "cloud_desktop: type hello", "cloud_desktop: key ctrl+c", "cloud_run: gradle build", "cloud_test", "cloud_sync".
     */
    fun caption(label: String): Caption? {
        val l = label.trim()
        if (l.isEmpty()) return null
        fun detail(s: String) = s.trim().take(60)
        return when {
            l.startsWith("cloud_desktop:") -> {
                val rest = l.removePrefix("cloud_desktop:").trim()
                val action = rest.substringBefore(' ')
                val more = detail(rest.substringAfter(' ', ""))
                when (action) {
                    "click" -> Caption(Step.CLICK, more)
                    "type" -> Caption(Step.TYPE, more)
                    "key" -> Caption(Step.KEY, more)
                    "look" -> Caption(Step.LOOK, more)
                    "start" -> Caption(Step.START, "")
                    else -> Caption(Step.OTHER, detail(rest))
                }
            }
            l.startsWith("cloud_run:") -> Caption(Step.RUN, detail(l.removePrefix("cloud_run:")))
            l == "cloud_test" -> Caption(Step.TEST, "")
            l == "cloud_sync" -> Caption(Step.SYNC, "")
            else -> Caption(Step.OTHER, detail(l))
        }
    }

    // ---------------------------------------------------------------- Saqr's click trail

    /** The last few points Saqr clicked (desktop pixels), oldest first, each fading out after [ttlMs]. */
    class Trail(private val cap: Int = 6, val ttlMs: Long = 6_000) {
        data class Point(val x: Int, val y: Int, val at: Long)
        private val list = ArrayList<Point>()
        fun add(x: Int, y: Int, at: Long) {
            if (list.lastOrNull()?.at == at) return
            list += Point(x, y, at)
            while (list.size > cap) list.removeAt(0)
        }
        fun points(now: Long): List<Point> { list.removeAll { now - it.at > ttlMs }; return list.toList() }
        /** 1 = just clicked, 0 = gone. */
        fun alpha(p: Point, now: Long): Float = (1f - (now - p.at).toFloat() / ttlMs).coerceIn(0f, 1f)
        fun clear() = list.clear()
    }
}

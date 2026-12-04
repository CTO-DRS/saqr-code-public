package com.ctodrs.saqrcode.core.agent.cloud

import kotlin.math.abs

/**
 * v0.2.13 · the cloud computer's popup window (pure, JVM-tested in V0213Test): where the floating window sits,
 * how big it is, how it snaps to the edges and corners, how its place is remembered across launches and rotations,
 * and when it opens by itself.
 *
 * All sizes are in dp inside the area the window may use (the screen minus the system bars), measured from the
 * top-left corner in left-to-right terms; the UI places it with an absolute offset, so RTL never mirrors the maths.
 */
object CloudPopup {

    /** Mini = the floating window; Bubble = a small round button with a status dot; Full = the immersive full screen. */
    enum class Mode(val id: String) {
        MINI("mini"), BUBBLE("bubble"), FULL("full");
        companion object { fun of(id: String?): Mode = entries.firstOrNull { it.id == id } ?: MINI }
    }

    /** Height of the compact control bar under the picture. */
    const val BAR_H = 52f
    const val MIN_W = 220f
    const val MAX_W_FRAC = 0.96f
    const val DEFAULT_W = 320f
    const val MARGIN = 12f
    /** Within this distance of the top or bottom edge, a dropped window sticks to it (a corner, with the side snap). */
    const val SNAP = 40f
    const val BUBBLE = 60f
    private const val ASPECT = CloudWindow.W.toFloat() / CloudWindow.H

    data class Geom(val x: Float, val y: Float, val w: Float) {
        val h: Float get() = heightFor(w)
        val right: Float get() = x + w
        val bottom: Float get() = y + h
    }

    /** The window's height for a width: the 4:3 desktop plus its control bar. */
    fun heightFor(w: Float): Float = w / ASPECT + BAR_H

    /** The widest the window may get in an area (never less than [MIN_W], never taller than the area). */
    fun maxWidth(areaW: Float, areaH: Float): Float {
        val byW = minOf(areaW * MAX_W_FRAC, areaW - 2 * MARGIN)
        val byH = (areaH - 2 * MARGIN - BAR_H) * ASPECT
        return maxOf(MIN_W, minOf(byW, byH))
    }

    /** Keeps the window's size within limits and the whole window inside the area. */
    fun clamp(g: Geom, areaW: Float, areaH: Float): Geom {
        val w = g.w.coerceIn(MIN_W, maxWidth(areaW, areaH))
        val h = heightFor(w)
        val x = g.x.coerceIn(MARGIN, maxOf(MARGIN, areaW - w - MARGIN))
        val y = g.y.coerceIn(MARGIN, maxOf(MARGIN, areaH - h - MARGIN))
        return Geom(x, y, w)
    }

    /** First place: the top corner at the reading end (right in Arabic is the start, so the window goes left there). */
    fun initial(areaW: Float, areaH: Float, rtl: Boolean): Geom {
        val w = minOf(DEFAULT_W, areaW * 0.72f).coerceAtLeast(MIN_W)
        return clamp(Geom(if (rtl) MARGIN else areaW - w - MARGIN, MARGIN * 6, w), areaW, areaH)
    }

    /** A drag by (dx, dy): follows the finger, but never leaves the area. */
    fun drag(g: Geom, dx: Float, dy: Float, areaW: Float, areaH: Float): Geom = clamp(g.copy(x = g.x + dx, y = g.y + dy), areaW, areaH)

    /**
     * A resize from the bottom corner handle by (dx, dy): keeps the 4:3 picture, keeps the opposite corner
     * where it is ([handleOnRight] = the handle sits on the right edge, so a drag right grows the window).
     */
    fun resize(g: Geom, dx: Float, dy: Float, handleOnRight: Boolean, areaW: Float, areaH: Float): Geom {
        val byX = if (handleOnRight) dx else -dx
        val byY = dy * ASPECT
        val grow = if (abs(byX) >= abs(byY)) byX else byY
        val w = (g.w + grow).coerceIn(MIN_W, maxWidth(areaW, areaH))
        val x = if (handleOnRight) g.x else g.right - w
        return clamp(Geom(x, g.y, w), areaW, areaH)
    }

    /** Dropping the window: it moves to the nearer side edge, and to the top or bottom edge when close to one. */
    fun snap(g: Geom, areaW: Float, areaH: Float): Geom {
        val c = clamp(g, areaW, areaH)
        val toRight = c.x + c.w / 2 > areaW / 2
        val x = if (toRight) areaW - c.w - MARGIN else MARGIN
        val top = MARGIN; val bottom = areaH - c.h - MARGIN
        val y = when {
            c.y - top <= SNAP -> top
            bottom - c.y <= SNAP -> bottom
            else -> c.y
        }
        return clamp(Geom(x, y, c.w), areaW, areaH)
    }

    /** Where the bubble sits for a window: on the same side edge, at the same height (kept on screen). */
    fun bubbleAt(g: Geom, areaW: Float, areaH: Float): Pair<Float, Float> {
        val toRight = g.x + g.w / 2 > areaW / 2
        val x = if (toRight) areaW - BUBBLE - MARGIN else MARGIN
        val y = g.y.coerceIn(MARGIN, maxOf(MARGIN, areaH - BUBBLE - MARGIN))
        return x to y
    }

    // ---------------------------------------------------------------- remembered place

    /** The place as it is saved: which side, how far down (0..1 of the free height) and how wide. Survives rotation. */
    data class Placement(val right: Boolean, val yFrac: Float, val w: Float, val mode: Mode = Mode.MINI)

    fun placement(g: Geom, areaW: Float, areaH: Float, mode: Mode): Placement {
        val free = areaH - g.h - 2 * MARGIN
        val yFrac = if (free <= 0f) 0f else ((g.y - MARGIN) / free).coerceIn(0f, 1f)
        // a full-screen window comes back as a mini window next time
        return Placement(g.x + g.w / 2 > areaW / 2, yFrac, g.w, if (mode == Mode.FULL) Mode.MINI else mode)
    }

    fun geom(p: Placement, areaW: Float, areaH: Float): Geom {
        val w = p.w.coerceIn(MIN_W, maxWidth(areaW, areaH))
        val free = areaH - heightFor(w) - 2 * MARGIN
        val y = MARGIN + free.coerceAtLeast(0f) * p.yFrac.coerceIn(0f, 1f)
        return clamp(Geom(if (p.right) areaW - w - MARGIN else MARGIN, y, w), areaW, areaH)
    }

    fun encode(p: Placement): String = "v1;${if (p.right) "r" else "l"};${"%.4f".format(java.util.Locale.ROOT, p.yFrac)};${p.w.toInt()};${p.mode.id}"

    /** The saved text → a placement, or null when it is missing or from a format this build does not know. */
    fun decode(s: String?): Placement? {
        val parts = s?.split(';') ?: return null
        if (parts.size != 5 || parts[0] != "v1" || parts[1] !in setOf("l", "r")) return null
        val y = parts[2].toFloatOrNull() ?: return null
        val w = parts[3].toFloatOrNull() ?: return null
        if (y.isNaN() || w <= 0f) return null
        return Placement(parts[1] == "r", y.coerceIn(0f, 1f), w, Mode.of(parts[4]))
    }

    // ---------------------------------------------------------------- opening by itself

    enum class Act { NONE, OPEN, PULSE }

    /**
     * Whether the window should open (or the bubble pulse) after a change in the machine's view.
     *  - only on a rising edge: Saqr just started driving, or Saqr just started needing the user;
     *  - never while the user is on «كمبيوتر صقر» (the card already shows it) or the window is full screen;
     *  - an open mini window shows it already; a bubble pulses instead of growing;
     *  - never after the user closed the window for this machine in this session.
     */
    fun decide(
        agentDriving: Boolean, wasAgentDriving: Boolean,
        needsYou: Boolean, hadNeedsYou: Boolean,
        onComputerTab: Boolean, shown: Mode?, dismissed: Boolean,
    ): Act {
        val started = agentDriving && !wasAgentDriving
        val newNeed = needsYou && !hadNeedsYou
        if (!started && !newNeed) return Act.NONE
        return when (shown) {
            Mode.FULL, Mode.MINI -> Act.NONE
            Mode.BUBBLE -> Act.PULSE
            null -> if (dismissed || onComputerTab) Act.NONE else Act.OPEN
        }
    }
}

package com.ctodrs.saqrcode.core.agent.cloud

/**
 * v0.2.9 «النافذة» · pure logic behind the live cloud-desktop window (no Android types, JVM-tested in CloudWindowTest):
 * where a touch lands on the desktop (1024×768 unless a v0.2.14 resolution preset changed it), how often to fetch a frame (each one costs cloud seconds),
 * the rewind filmstrip, scroll-as-keys and the smart key bar.
 */
object CloudWindow {
    const val W = 1024
    const val H = 768

    /**
     * A touch at ([px],[py]) inside a view of [viewW]×[viewH] showing the desktop fitted (letterboxed) and then
     * zoomed by [zoom] around the view centre and moved by ([panX],[panY]) → desktop pixel, or null when it misses the picture.
     */
    fun toScreen(px: Float, py: Float, viewW: Float, viewH: Float, zoom: Float = 1f, panX: Float = 0f, panY: Float = 0f, sw: Int = W, sh: Int = H): Pair<Int, Int>? {
        if (viewW <= 0f || viewH <= 0f || zoom <= 0f || sw <= 0 || sh <= 0) return null
        val fit = minOf(viewW / sw, viewH / sh)
        val imgW = sw * fit; val imgH = sh * fit
        val left = (viewW - imgW) / 2f; val top = (viewH - imgH) / 2f
        // undo the zoom/pan the view applied (graphicsLayer: scale about the centre, then translate)
        val cx = viewW / 2f; val cy = viewH / 2f
        val ux = (px - panX - cx) / zoom + cx
        val uy = (py - panY - cy) / zoom + cy
        val x = (ux - left) / fit; val y = (uy - top) / fit
        if (x < 0f || y < 0f || x >= sw || y >= sh) return null
        return x.toInt().coerceIn(0, sw - 1) to y.toInt().coerceIn(0, sh - 1)
    }

    /** The inverse: a desktop pixel → where it sits in the view (for Saqr's click ripple). */
    fun toView(x: Int, y: Int, viewW: Float, viewH: Float, zoom: Float = 1f, panX: Float = 0f, panY: Float = 0f, sw: Int = W, sh: Int = H): Pair<Float, Float> {
        val fit = minOf(viewW / sw.coerceAtLeast(1), viewH / sh.coerceAtLeast(1))
        val left = (viewW - sw * fit) / 2f; val top = (viewH - sh * fit) / 2f
        val ux = left + x * fit; val uy = top + y * fit
        val cx = viewW / 2f; val cy = viewH / 2f
        return ((ux - cx) * zoom + cx + panX) to ((uy - cy) * zoom + cy + panY)
    }

    /**
     * Frame pacing. Every frame costs cloud seconds, so: a quick frame right after an action, a steady pace while
     * a command runs, and a growing back-off while the picture does not change. Hidden = no frames at all (null).
     */
    object Pace {
        const val AFTER_ACTION_MS = 700L
        const val RUNNING_MS = 3_000L
        const val WATCH_MS = 4_000L
        const val MAX_MS = 20_000L
        fun next(visible: Boolean, running: Boolean, msSinceAction: Long, unchanged: Int): Long? = when {
            !visible -> null
            msSinceAction in 0 until 1_500 -> AFTER_ACTION_MS
            running -> RUNNING_MS
            else -> minOf(MAX_MS, WATCH_MS shl unchanged.coerceIn(0, 3))
        }
    }

    /** One remembered frame for rewind; [caption] is what was happening (the command or Saqr's last action). */
    class Frame(val at: Long, val bytes: ByteArray, val hash: Int, val caption: String)

    /** Rewind strip: newest last, identical consecutive frames are not stored twice, capped at [cap]. */
    class Filmstrip(private val cap: Int = 24) {
        private val list = ArrayList<Frame>()
        val frames: List<Frame> get() = synchronized(list) { list.toList() }
        /** Adds a frame; true when it differs from the newest one (false = unchanged picture). */
        fun add(at: Long, bytes: ByteArray, caption: String): Boolean = synchronized(list) {
            val h = bytes.contentHashCode()
            if (list.lastOrNull()?.hash == h) return false
            list += Frame(at, bytes, h, caption)
            while (list.size > cap) list.removeAt(0)
            true
        }
        fun clear() = synchronized(list) { list.clear() }
    }

    /** A vertical swipe of [dyPx] (finger up = negative = page moves down) → key presses; [stepPx] per press, at most 4. */
    fun scrollKeys(dyPx: Float, stepPx: Float): List<String> {
        if (stepPx <= 0f) return emptyList()
        val n = (kotlin.math.abs(dyPx) / stepPx).toInt().coerceAtMost(4)
        val key = if (dyPx < 0) "Down" else "Up"
        return List(n) { key }
    }

    /** The smart key bar: label shown → xdotool key name (accepted by CloudDesktop's key filter). */
    val KEYS: List<Pair<String, String>> = listOf(
        "Enter" to "Return", "Esc" to "Escape", "Tab" to "Tab", "⌫" to "BackSpace",
        "←" to "Left", "↑" to "Up", "↓" to "Down", "→" to "Right",
        "Ctrl+C" to "ctrl+c", "Ctrl+V" to "ctrl+v", "Ctrl+A" to "ctrl+a", "Ctrl+L" to "ctrl+l",
        "Ctrl+T" to "ctrl+t", "Ctrl+W" to "ctrl+w", "PgUp" to "Page_Up", "PgDn" to "Page_Down",
    )
}

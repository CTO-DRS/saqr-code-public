package com.ctodrs.saqrcode.core.agent.cloud

import kotlin.math.abs
import kotlin.math.hypot

/**
 * v0.2.13 · how the phone drives the cloud desktop (pure, JVM-tested in V0213Test): direct touch or a trackpad
 * with its own cursor, what a two-finger gesture means, sticky modifier keys, the combo strip, and a connected
 * hardware keyboard or mouse.
 *
 * The proxy has click (left/right/double), type and key routes only. Since v0.2.14 the machine's helper adds a real
 * pointer (CloudPointer: move, drag, wheel); the phone-drawn cursor and arrow-key scrolling stay as the fallback
 * for a machine without XTest.
 */
object CloudInput {

    enum class Mode(val id: String) {
        /** Touch is the mouse: a tap clicks where the finger is. */
        TOUCH("touch"),
        /** Laptop trackpad: one finger moves a cursor, a tap clicks under the cursor. */
        TRACKPAD("trackpad");
        companion object { fun of(id: String?): Mode = entries.firstOrNull { it.id == id } ?: TOUCH }
    }

    // ---------------------------------------------------------------- gestures

    enum class Gesture { TWO_TAP, TWO_SCROLL, PINCH }

    /** A two-finger tap must end within this time and without moving past the slop. */
    const val TWO_TAP_MS = 280L
    /** Fingers spreading or closing by more than this fraction is a pinch, not a scroll. */
    const val PINCH_RATIO = 0.10f

    /**
     * What a two-finger gesture is so far: a pinch once the span changes enough, a scroll once the fingers moved
     * together past [slopPx]; null while it is still undecided.
     */
    fun twoFinger(centroidMovePx: Float, spanRatio: Float, slopPx: Float): Gesture? = when {
        spanRatio > 0f && abs(spanRatio - 1f) > PINCH_RATIO -> Gesture.PINCH
        centroidMovePx > slopPx -> Gesture.TWO_SCROLL
        else -> null
    }

    /** An undecided two-finger gesture that ended: a tap when it was short (opens the keyboard sheet). */
    fun twoFingerEnd(decided: Gesture?, durationMs: Long): Gesture? = decided ?: if (durationMs <= TWO_TAP_MS) Gesture.TWO_TAP else null

    // ---------------------------------------------------------------- trackpad cursor

    /** Desktop pixels per view pixel for a view of [viewW]×[viewH] showing the fitted desktop zoomed by [zoom]. */
    fun desktopPerView(viewW: Float, viewH: Float, zoom: Float, sw: Int = CloudWindow.W, sh: Int = CloudWindow.H): Float {
        if (viewW <= 0f || viewH <= 0f || zoom <= 0f || sw <= 0 || sh <= 0) return 1f
        val fit = minOf(viewW / sw, viewH / sh)
        return 1f / (fit * zoom)
    }

    /**
     * The cursor after a finger move of (dx, dy) view pixels: scaled to the desktop, faster for quick flicks
     * (up to 2.5×) so one swipe crosses the screen, and always kept on the desktop.
     */
    fun moveCursor(x: Float, y: Float, dx: Float, dy: Float, perView: Float, speed: Float = 1.2f, sw: Int = CloudWindow.W, sh: Int = CloudWindow.H): Pair<Float, Float> {
        val dist = hypot(dx, dy)
        val gain = speed * (1f + (dist / 24f).coerceAtMost(1.5f))
        val nx = (x + dx * perView * gain).coerceIn(0f, sw - 1f)
        val ny = (y + dy * perView * gain).coerceIn(0f, sh - 1f)
        return nx to ny
    }

    /**
     * Keeps a zoomed picture's pan so the picture always covers the view where it can: the fitted desktop scaled by
     * [zoom] may move by at most half of how much it overflows the view on each axis (0 when it does not overflow).
     */
    fun clampPan(px: Float, py: Float, zoom: Float, viewW: Float, viewH: Float, sw: Int = CloudWindow.W, sh: Int = CloudWindow.H): Pair<Float, Float> {
        if (viewW <= 0f || viewH <= 0f || zoom <= 1f || sw <= 0 || sh <= 0) return 0f to 0f
        val fit = minOf(viewW / sw, viewH / sh)
        val mx = maxOf(0f, (sw * fit * zoom - viewW) / 2f)
        val my = maxOf(0f, (sh * fit * zoom - viewH) / 2f)
        return px.coerceIn(-mx, mx) to py.coerceIn(-my, my)
    }

    /** Where the cursor starts: the middle of the desktop. */
    val CURSOR_HOME: Pair<Float, Float> = CloudWindow.W / 2f to CloudWindow.H / 2f

    // ---------------------------------------------------------------- sticky modifiers

    enum class Mod(val key: String, val label: String) { CTRL("ctrl", "Ctrl"), ALT("alt", "Alt"), SHIFT("shift", "Shift"), SUPER("super", "Super") }

    /** Off; on for the next key only; locked on until tapped again. */
    enum class Latch { OFF, ONCE, LOCKED }

    /** The state of the four sticky keys. Immutable: every change returns a new value. */
    data class Mods(val state: Map<Mod, Latch> = emptyMap()) {
        fun of(m: Mod): Latch = state[m] ?: Latch.OFF
        val active: List<Mod> get() = Mod.entries.filter { of(it) != Latch.OFF }
        val any: Boolean get() = active.isNotEmpty()

        /** One tap: off → next key → locked → off. */
        fun tap(m: Mod): Mods = Mods(state + (m to when (of(m)) { Latch.OFF -> Latch.ONCE; Latch.ONCE -> Latch.LOCKED; Latch.LOCKED -> Latch.OFF }))

        /** [key] (an xdotool name) with the held modifiers in front: "ctrl+shift+Tab". */
        fun combo(key: String): String = (active.map { it.key } + key).joinToString("+")

        /** After a key went out: one-shot modifiers drop, locked ones stay. */
        fun afterUse(): Mods = Mods(state.filterValues { it == Latch.LOCKED })

        fun clear(): Mods = Mods()
    }

    /** One typed character while modifiers are held → a key combo ("ctrl+c"); null = type the text normally. */
    fun textAsCombo(text: String, mods: Mods): String? {
        if (!mods.any || text.length != 1) return null
        val ch = text[0]
        if (!(ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9')) return null
        return mods.combo(ch.lowercaseChar().toString())
    }

    /** The always-there keys (label → xdotool name). */
    val KEYS: List<Pair<String, String>> = listOf(
        "Esc" to "Escape", "Tab" to "Tab", "Enter" to "Return", "⌫" to "BackSpace", "Del" to "Delete",
        "←" to "Left", "↑" to "Up", "↓" to "Down", "→" to "Right",
        "Home" to "Home", "End" to "End", "PgUp" to "Page_Up", "PgDn" to "Page_Down", "F5" to "F5",
    )

    /** The compact combo strip. */
    val COMBOS: List<Pair<String, String>> = listOf(
        "Ctrl+C" to "ctrl+c", "Ctrl+V" to "ctrl+v", "Ctrl+X" to "ctrl+x", "Ctrl+Z" to "ctrl+z", "Ctrl+A" to "ctrl+a",
        "Ctrl+S" to "ctrl+s", "Alt+Tab" to "alt+Tab", "Ctrl+L" to "ctrl+l", "Ctrl+T" to "ctrl+t", "Ctrl+W" to "ctrl+w", "Alt+F4" to "alt+F4",
    )

    // ---------------------------------------------------------------- hardware keyboard and mouse

    private val NAMED: Map<String, String> = mapOf(
        "ENTER" to "Return", "NUMPAD_ENTER" to "Return", "DEL" to "BackSpace", "FORWARD_DEL" to "Delete", "TAB" to "Tab",
        "ESCAPE" to "Escape", "SPACE" to "space", "DPAD_LEFT" to "Left", "DPAD_RIGHT" to "Right", "DPAD_UP" to "Up",
        "DPAD_DOWN" to "Down", "MOVE_HOME" to "Home", "MOVE_END" to "End", "PAGE_UP" to "Page_Up", "PAGE_DOWN" to "Page_Down",
        "INSERT" to "Insert", "MINUS" to "minus", "EQUALS" to "equal", "LEFT_BRACKET" to "bracketleft",
        "RIGHT_BRACKET" to "bracketright", "BACKSLASH" to "backslash", "SEMICOLON" to "semicolon", "APOSTROPHE" to "apostrophe",
        "COMMA" to "comma", "PERIOD" to "period", "SLASH" to "slash", "GRAVE" to "grave",
    )
    private val MODIFIER_CODES = setOf(
        "CTRL_LEFT", "CTRL_RIGHT", "ALT_LEFT", "ALT_RIGHT", "SHIFT_LEFT", "SHIFT_RIGHT", "META_LEFT", "META_RIGHT",
        "CAPS_LOCK", "NUM_LOCK", "SCROLL_LOCK", "FUNCTION", "SYM",
    )

    /** Android's key-code name ("KEYCODE_ENTER", from KeyEvent.keyCodeToString) → an xdotool key name, or null. */
    fun hwKey(codeName: String): String? {
        val n = codeName.removePrefix("KEYCODE_")
        if (n.length == 1 && (n[0] in 'A'..'Z' || n[0] in '0'..'9')) return n.lowercase()
        Regex("^F([1-9]|1[0-2])$").matchEntire(n)?.let { return n }
        Regex("^NUMPAD_([0-9])$").matchEntire(n)?.let { return "KP_" + it.groupValues[1] }
        return NAMED[n]
    }

    sealed interface Hw {
        data class Key(val key: String) : Hw
        data class Type(val text: String) : Hw
    }

    /**
     * One key from a hardware keyboard → what to send. A printable character without Ctrl/Alt/Meta types itself
     * (so any layout, Arabic included, and Shift work); everything else is a key with its modifiers.
     * [char] is the key's Unicode character (0 when none). Modifier keys alone send nothing.
     */
    fun hardware(codeName: String, char: Int, ctrl: Boolean, alt: Boolean, shift: Boolean, meta: Boolean, sticky: Mods = Mods()): Hw? {
        val n = codeName.removePrefix("KEYCODE_")
        if (n in MODIFIER_CODES) return null
        val held = sticky.active.toSet()
        val c = ctrl || Mod.CTRL in held; val a = alt || Mod.ALT in held; val m = meta || Mod.SUPER in held
        val s = shift || Mod.SHIFT in held
        val printable = char > 0x1F && char != 0x7F && n !in setOf("ENTER", "NUMPAD_ENTER", "TAB", "DEL", "FORWARD_DEL", "ESCAPE")
        if (printable && !c && !a && !m && Mod.SHIFT !in held) return Hw.Type(String(Character.toChars(char)))
        val key = hwKey(codeName) ?: return null
        val mods = buildList { if (c) add("ctrl"); if (a) add("alt"); if (s) add("shift"); if (m) add("super") }
        return Hw.Key((mods + key).joinToString("+"))
    }

    /** A mouse wheel turn ([dy] > 0 = towards the user = page moves down) → arrow keys, three per notch, at most six. */
    fun wheelKeys(dy: Float): List<String> {
        if (dy == 0f) return emptyList()
        val n = (abs(dy) * 3).toInt().coerceIn(1, 6)
        return List(n) { if (dy > 0) "Down" else "Up" }
    }
}

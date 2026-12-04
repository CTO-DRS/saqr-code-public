package com.ctodrs.saqrcode.core.agent.cloud

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * v0.2.14 · the real mouse on the cloud desktop (pure, JVM-tested in V0214Test).
 *
 * The machine's helper moves the X pointer, presses and releases buttons and turns the wheel through XTest
 * (services/cloud/MachineAgent `pointer`). This file turns what the phone does into those operations:
 * hover and trackpad moves (coalesced: only the newest point is sent while one is in flight), a drag
 * (button down → moves → button up, in order), and wheel notches from a mouse wheel or a two-finger swipe.
 */
object CloudPointer {

    /** X button numbers: 1 left, 2 middle, 3 right; 4/5 wheel up/down, 6/7 wheel left/right. */
    const val LEFT = 1
    const val MIDDLE = 2
    const val RIGHT = 3

    sealed interface Op {
        data class Move(val x: Int, val y: Int) : Op
        data class Down(val button: Int) : Op
        data class Up(val button: Int) : Op
        /** Wheel notches: [dy] > 0 scrolls the page down, [dx] > 0 scrolls right. */
        data class Wheel(val dx: Int, val dy: Int) : Op
    }

    /** At most this many notches per wheel op, so one fling cannot scroll a page away. */
    const val MAX_NOTCHES = 15

    /** The helper's wire form: "m 10 20;d 1;m 30 40;u 1;w 0 3". Coordinates are clamped to the screen. */
    fun encode(ops: List<Op>, screenW: Int = CloudWindow.W, screenH: Int = CloudWindow.H): String = ops.joinToString(";") { op ->
        when (op) {
            is Op.Move -> "m ${op.x.coerceIn(0, screenW - 1)} ${op.y.coerceIn(0, screenH - 1)}"
            is Op.Down -> "d ${op.button.coerceIn(1, 3)}"
            is Op.Up -> "u ${op.button.coerceIn(1, 3)}"
            is Op.Wheel -> "w ${op.dx.coerceIn(-MAX_NOTCHES, MAX_NOTCHES)} ${op.dy.coerceIn(-MAX_NOTCHES, MAX_NOTCHES)}"
        }
    }

    /** A drag from one desktop point to another as one sequence (used by a quick mouse drag). */
    fun drag(x1: Int, y1: Int, x2: Int, y2: Int, button: Int = LEFT): List<Op> =
        listOf(Op.Move(x1, y1), Op.Down(button), Op.Move((x1 + x2) / 2, (y1 + y2) / 2), Op.Move(x2, y2), Op.Up(button))

    // ---------------------------------------------------------------- wheel

    /**
     * A hardware mouse wheel event → notches. Compose reports one notch as about 1.0 ([dy] > 0 = towards the user =
     * page moves down); smooth wheels and touchpads give fractions, so the remainder is carried in [Wheel].
     */
    class Wheel(private val perNotch: Float = 1f) {
        private var accX = 0f
        private var accY = 0f
        /** Adds a scroll delta; returns whole notches to send now (0,0 = nothing yet). */
        fun add(dx: Float, dy: Float): Pair<Int, Int> {
            accX += dx / perNotch; accY += dy / perNotch
            val nx = accX.toInt(); val ny = accY.toInt()
            accX -= nx; accY -= ny
            return nx.coerceIn(-MAX_NOTCHES, MAX_NOTCHES) to ny.coerceIn(-MAX_NOTCHES, MAX_NOTCHES)
        }
        fun reset() { accX = 0f; accY = 0f }
    }

    /**
     * A two-finger swipe of ([dxPx], [dyPx]) view pixels → wheel notches, natural scrolling: fingers moving up
     * (negative dy) scroll the page down, like a phone. One notch per [stepPx].
     */
    fun swipeNotches(dxPx: Float, dyPx: Float, stepPx: Float): Pair<Int, Int> {
        if (stepPx <= 0f) return 0 to 0
        val ny = (-dyPx / stepPx).let { if (abs(it) < 1f) 0 else it.roundToInt() }
        val nx = (-dxPx / stepPx).let { if (abs(it) < 1f) 0 else it.roundToInt() }
        return nx.coerceIn(-MAX_NOTCHES, MAX_NOTCHES) to ny.coerceIn(-MAX_NOTCHES, MAX_NOTCHES)
    }

    // ---------------------------------------------------------------- coalescing

    /**
     * Moves that arrive faster than the machine answers: while one is on its way only the newest point is kept,
     * so the real cursor follows the finger without a growing queue. Buttons and wheel never coalesce.
     */
    class Coalescer {
        private var pending: Op.Move? = null
        private var inFlight = false

        /** Offer a move; returns it when it should be sent now, or null when it was parked behind the one in flight. */
        @Synchronized fun offer(m: Op.Move): Op.Move? {
            if (inFlight) { pending = m; return null }
            inFlight = true
            return m
        }

        /** The move in flight is done; returns the parked newest move to send next (still in flight), or null. */
        @Synchronized fun done(): Op.Move? {
            val next = pending
            pending = null
            inFlight = next != null
            return next
        }

        @Synchronized fun clear() { pending = null; inFlight = false }
    }

    // ---------------------------------------------------------------- drag state

    /** A drag in progress: knows whether the button is down so an interrupted gesture always releases it. */
    class Drag {
        var button: Int = 0; private set
        val active get() = button != 0
        fun start(x: Int, y: Int, b: Int = LEFT): List<Op> { button = b; return listOf(Op.Move(x, y), Op.Down(b)) }
        fun move(x: Int, y: Int): Op.Move? = if (active) Op.Move(x, y) else null
        fun end(x: Int?, y: Int?): List<Op> {
            if (!active) return emptyList()
            val b = button; button = 0
            return listOfNotNull(if (x != null && y != null) Op.Move(x, y) else null, Op.Up(b))
        }
    }
}

package com.ctodrs.saqrcode.features.home.ui.screens

import android.content.res.Configuration
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.cloud.CloudControl
import com.ctodrs.saqrcode.core.agent.cloud.CloudExtras
import com.ctodrs.saqrcode.core.agent.cloud.CloudHub
import com.ctodrs.saqrcode.core.agent.cloud.CloudInput
import com.ctodrs.saqrcode.core.agent.cloud.CloudPointer
import com.ctodrs.saqrcode.core.agent.cloud.CloudVitals
import com.ctodrs.saqrcode.core.agent.cloud.CloudWindow
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.HapticKind
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics
import com.ctodrs.saqrcode.features.home.ui.components.CloudLinkChip
import kotlinx.coroutines.delay
import org.json.JSONObject

/*
 * v0.2.13 · the live desktop picture and everything you do on it (split out of CloudWindowUi.kt).
 *
 * Gestures (one detector, so they never fight):
 *  - touch mode: tap = click where you touch, long-press = right click, double-tap = double click (at fit) or back
 *    to fit (when zoomed), one-finger drag = pan when zoomed or scroll while you drive;
 *  - trackpad mode: one finger moves the cursor (relative, with flick acceleration), tap / double-tap / long-press
 *    click under the cursor;
 *  - both: two fingers scroll, pinch zooms around the fingers, a two-finger tap opens the keyboard;
 *  - a hardware mouse clicks where it points (right button = right click, wheel = scroll) and a hardware keyboard
 *    types while you drive (CloudInput.hardware).
 * v0.2.14, on a machine whose helper has XTest (CloudPointer): scrolling is real wheel notches, the trackpad and a
 * hovering mouse move the real cursor, and a drag is real (mouse: press-move-release; touch: long-press then move,
 * long-press alone right-clicks on release; trackpad: tap, then press and move). Without it, the 0.2.13 ways stay.
 * Overlays: Saqr's fading click trail and ripple, its step caption, the trackpad cursor, the idle pause, the empty
 * state with «شغّل سطح المكتب», Fit / Fill and zoom chips.
 */
@Composable
internal fun DesktopView(
    v: CloudHub.View, feed: WindowFeed, modifier: Modifier,
    interactive: Boolean = true,
    /** Fill = the picture covers the box (cropped, pannable); Fit = the whole desktop shows. Null = no toggle. */
    fill: Boolean = false, onFill: ((Boolean) -> Unit)? = null,
    /** The popup's small picture: link chip on the picture, a shorter empty state. */
    compact: Boolean = false,
) {
    val c = Saqr.colors
    val haptics = rememberSaqrHaptics()
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val rewind = RewindBus.pick[feed.resource]
    // v0.2.15: live video (noVNC) replaces the picture and its gestures while the proxy offers it
    val liveUrl = feed.liveUrl
    if (interactive && liveUrl != null && feed.liveWanted(rewinding = rewind != null)) {
        LiveVideo(feed, liveUrl, modifier)
        return
    }
    val ripple = remember { Animatable(1f) }
    val trailClock = remember { Animatable(0f) }
    var hint by remember { mutableStateOf(false) }
    var dragA by remember { mutableStateOf(Offset.Zero) }
    var dragB by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val step = with(density) { 56.dp.toPx() }
    val focus = remember { FocusRequester() }
    val cfg = LocalConfiguration.current
    val hwKeyboard = cfg.keyboard == Configuration.KEYBOARD_QWERTY && cfg.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
    val pad = LiveWindows.inputMode == CloudInput.Mode.TRACKPAD
    val drive = v.userHasControl
    // v0.2.14: the machine's real size (resolution presets) and its real pointer (move, drag, wheel)
    val sw = feed.screenW; val sh = feed.screenH
    val real = drive && feed.realPointer
    LaunchedEffect(v.mark?.at) {
        val m = v.mark ?: return@LaunchedEffect
        if (m.by != CloudHub.USER) { feed.trail.add(m.x, m.y, m.at); feed.trailVersion++ }
        ripple.snapTo(0f); ripple.animateTo(1f, tween(900))
    }
    LaunchedEffect(feed.trailVersion) { trailClock.snapTo(0f); trailClock.animateTo(1f, tween(feed.trail.ttlMs.toInt(), easing = LinearEasing)) }
    LaunchedEffect(hint) { if (hint) { delay(1800); hint = false } }
    val shown: ImageBitmap? = rewind?.let { r -> remember(r) { BitmapFactory.decodeByteArray(r.bytes, 0, r.bytes.size)?.asImageBitmap() } } ?: feed.bitmap
    BoxWithConstraints(modifier.background(Color.Black)) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        if (interactive) feed.viewPx = w.toInt()
        // Fill: zoom so the fitted picture covers the whole box
        LaunchedEffect(fill, w, h, sw, sh) {
            if (w > 0f && h > 0f) {
                val fit = minOf(w / sw, h / sh)
                val cover = maxOf(w / sw, h / sh)
                zoom = if (fill) cover / fit else 1f
                pan = CloudInput.clampPan(0f, 0f, zoom, w, h, sw, sh).let { Offset(it.first, it.second) }
            }
        }
        fun setPan(p: Offset) { pan = CloudInput.clampPan(p.x, p.y, zoom, w, h, sw, sh).let { Offset(it.first, it.second) } }
        fun toScreen(at: Offset): Pair<Int, Int>? = CloudWindow.toScreen(at.x, at.y, w, h, zoom, pan.x, pan.y, sw, sh)
        fun toView(x: Int, y: Int): Pair<Float, Float> = CloudWindow.toView(x, y, w, h, zoom, pan.x, pan.y, sw, sh)
        /** Real wheel notches where the pointer is (the cursor in trackpad mode, the finger otherwise). */
        fun wheelAt(at: Offset?, nx: Int, ny: Int) {
            if (nx == 0 && ny == 0) return
            val p = if (pad || at == null) feed.cursor.let { it.first.toInt() to it.second.toInt() } else toScreen(at)
            pointer(feed, listOfNotNull(p?.let { CloudPointer.Op.Move(it.first, it.second) }, CloudPointer.Op.Wheel(nx, ny)))
        }
        fun fitNow() { zoom = 1f; pan = Offset.Zero; onFill?.invoke(false) }
        fun clickAt(at: Offset?, args: JSONObject.() -> Unit = {}) {
            if (!drive) { hint = true; return }
            val p = if (pad || at == null) feed.cursor.let { it.first.toInt() to it.second.toInt() }
                else toScreen(at) ?: return
            haptics.perform(HapticKind.TICK)
            act(feed, "click", JSONObject().put("x", p.first).put("y", p.second).apply(args))
        }
        fun scroll(acc: Float, at: Offset? = null): Float {
            if (real) {
                // v0.2.14: real wheel notches, natural direction (fingers up = page down)
                val (_, ny) = CloudPointer.swipeNotches(0f, acc, step / 2f)
                if (ny == 0) return acc
                wheelAt(at, 0, ny)
                return acc + ny * (step / 2f)
            }
            val keys = CloudWindow.scrollKeys(acc, step)
            if (keys.isEmpty()) return acc
            keys.forEach { sendKey(feed, it) }
            return 0f
        }
        Box(
            Modifier.fillMaxSize()
                // a connected keyboard types on the machine while you drive
                .onPreviewKeyEvent { ke ->
                    if (!interactive || !drive || ke.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val ne = ke.nativeKeyEvent
                    val hw = CloudInput.hardware(
                        android.view.KeyEvent.keyCodeToString(ne.keyCode), ne.unicodeChar,
                        ne.isCtrlPressed, ne.isAltPressed, ne.isShiftPressed, ne.isMetaPressed, feed.mods,
                    ) ?: return@onPreviewKeyEvent false
                    when (hw) { is CloudInput.Hw.Key -> sendKey(feed, hw.key); is CloudInput.Hw.Type -> sendText(feed, hw.text) }
                    if (feed.mods.any) feed.mods = feed.mods.afterUse()
                    true
                }
                .focusRequester(focus)
                .focusable(interactive)
                // «عين الصقر»: draw a box around what you ask about
                .then(if (!interactive || !feed.askMode) Modifier else Modifier.pointerInput(w, h) {
                    detectDragGestures(
                        onDragStart = { dragA = it; dragB = it },
                        onDrag = { ch, d -> ch.consume(); dragB += d },
                        onDragEnd = {
                            val a = toScreen(dragA)
                            val b = toScreen(dragB)
                            if (a != null && b != null && !CloudExtras.tooSmall(a.first, a.second, b.first, b.second)) {
                                haptics.perform(HapticKind.CONFIRM)
                                feed.region = intArrayOf(a.first, a.second, b.first, b.second)
                            }
                            dragA = Offset.Zero; dragB = Offset.Zero
                        },
                    )
                })
                // the mouse wheel scrolls (real wheel notches since v0.2.14) and a mouse hovering moves the real cursor
                .then(if (!interactive) Modifier else Modifier.pointerInput(drive, real, w, h, sw, sh) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            val ch = e.changes.firstOrNull() ?: continue
                            if (e.type == PointerEventType.Scroll) {
                                val d = ch.scrollDelta
                                if (real) {
                                    val (nx, ny) = feed.wheel.add(d.x, d.y)
                                    val p = toScreen(ch.position)
                                    if (nx != 0 || ny != 0) pointer(feed, listOfNotNull(p?.let { CloudPointer.Op.Move(it.first, it.second) }, CloudPointer.Op.Wheel(nx, ny)))
                                } else if (drive) CloudInput.wheelKeys(d.y).forEach { sendKey(feed, it) }
                                e.changes.forEach { it.consume() }
                            } else if (e.type == PointerEventType.Move && real && ch.type == PointerType.Mouse && !ch.pressed) {
                                toScreen(ch.position)?.let { p -> feed.cursor = p.first.toFloat() to p.second.toFloat(); hover(feed, p.first, p.second) }
                            }
                        }
                    }
                })
                // touch, trackpad and mouse clicks
                .then(if (!interactive || feed.askMode) Modifier else Modifier.pointerInput(drive, pad, real, w, h, sw, sh) {
                    val slop = viewConfiguration.touchSlop
                    val longMs = viewConfiguration.longPressTimeoutMillis
                    val dblMs = viewConfiguration.doubleTapTimeoutMillis
                    var lastMouseUp = 0L
                    var lastMouseAt = Offset.Zero
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (hwKeyboard) runCatching { focus.requestFocus() }
                        if (down.type == PointerType.Mouse) {
                            val right = currentEvent.buttons.isSecondaryPressed
                            // v0.2.14: press, move and release with the left button is a real drag (select, move a window)
                            var dragging = false
                            var upAt: Offset = down.position
                            var released = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull() ?: break
                                upAt = ch.position
                                if (!ch.pressed) { released = true; ch.consume(); break }
                                if (real && !right && !dragging && (ch.position - down.position).getDistance() > slop) {
                                    val a = toScreen(down.position) ?: break
                                    dragging = true
                                    pointer(feed, feed.drag.start(a.first, a.second))
                                }
                                if (dragging) {
                                    toScreen(ch.position)?.let { p -> feed.drag.move(p.first, p.second)?.let { m -> hover(feed, m.x, m.y) } }
                                    ch.consume()
                                }
                            }
                            if (dragging || feed.drag.active) {
                                val p = toScreen(upAt)
                                feed.moves.clear()
                                pointer(feed, feed.drag.end(p?.first, p?.second))
                                return@awaitEachGesture
                            }
                            if (!released) return@awaitEachGesture
                            val upTime = currentEvent.changes.firstOrNull()?.uptimeMillis ?: 0L
                            val double = !right && upTime - lastMouseUp < 400 && (upAt - lastMouseAt).getDistance() < slop * 2
                            lastMouseUp = upTime; lastMouseAt = upAt
                            if (!drive) { hint = true; return@awaitEachGesture }
                            val p = toScreen(upAt) ?: return@awaitEachGesture
                            feed.cursor = p.first.toFloat() to p.second.toFloat()
                            act(feed, "click", JSONObject().put("x", p.first).put("y", p.second).apply {
                                if (right) put("button", "right"); if (double) put("double", true)
                            })
                            return@awaitEachGesture
                        }
                        val t0 = down.uptimeMillis
                        var lastT = t0
                        var last = down.position
                        var total = Offset.Zero
                        var moved = false; var long = false; var two = false
                        var decided: CloudInput.Gesture? = null
                        var startSpan = 0f; var startCentroid = Offset.Zero; var prevCentroid = Offset.Zero; var prevSpan = 0f
                        var acc = 0f
                        // v0.2.14 touch mode: long-press then move = a real drag-select; long-press alone = right click on release
                        var holdForDrag = false
                        while (true) {
                            val ev = if (!two && !moved && !long) withTimeoutOrNull((longMs - (lastT - t0)).coerceAtLeast(1L)) { awaitPointerEvent() }
                                else awaitPointerEvent()
                            if (ev == null) {
                                // held still: long-press = right click
                                long = true
                                haptics.perform(HapticKind.CONFIRM)
                                if (real && !pad) holdForDrag = true else clickAt(last) { put("button", "right") }
                                continue
                            }
                            lastT = ev.changes.maxOf { it.uptimeMillis }
                            val pressed = ev.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (pressed.size >= 2) {
                                val centroid = ev.calculateCentroid(useCurrent = true)
                                val span = ev.calculateCentroidSize(useCurrent = true)
                                if (!two) { two = true; startSpan = span; startCentroid = centroid; prevCentroid = centroid; prevSpan = span }
                                if (decided == null) decided = CloudInput.twoFinger((centroid - startCentroid).getDistance(), if (startSpan > 0f) span / startSpan else 1f, slop)
                                when (decided) {
                                    CloudInput.Gesture.PINCH -> {
                                        val z = if (prevSpan > 0f) span / prevSpan else 1f
                                        val nz = (zoom * z).coerceIn(1f, 4f)
                                        val real = nz / zoom
                                        val cx = w / 2f; val cy = h / 2f
                                        // keep what is under the fingers under the fingers
                                        val nx = centroid.x - cx - (prevCentroid.x - cx - pan.x) * real
                                        val ny = centroid.y - cy - (prevCentroid.y - cy - pan.y) * real
                                        zoom = nz
                                        if (zoom <= 1.01f) { zoom = 1f; pan = Offset.Zero; onFill?.invoke(false) } else setPan(Offset(nx, ny))
                                    }
                                    CloudInput.Gesture.TWO_SCROLL -> {
                                        val dy = centroid.y - prevCentroid.y
                                        if (drive) acc = scroll(acc + dy, centroid) else if (zoom > 1.01f) setPan(pan + (centroid - prevCentroid))
                                    }
                                    else -> {}
                                }
                                prevCentroid = centroid; prevSpan = span
                                ev.changes.forEach { it.consume() }
                            } else if (!two) {
                                val ch = pressed.first()
                                val d = ch.positionChange()
                                total += d; last = ch.position
                                if (!moved && total.getDistance() > slop) moved = true
                                if (moved && long && holdForDrag) {
                                    if (!feed.drag.active) toScreen(down.position)?.let { pointer(feed, feed.drag.start(it.first, it.second)) }
                                    toScreen(ch.position)?.let { p -> feed.drag.move(p.first, p.second)?.let { m -> hover(feed, m.x, m.y) } }
                                    ch.consume()
                                } else if (moved && !long) {
                                    when {
                                        pad && drive -> {
                                            feed.cursor = CloudInput.moveCursor(feed.cursor.first, feed.cursor.second, d.x, d.y, CloudInput.desktopPerView(w, h, zoom, sw, sh), sw = sw, sh = sh)
                                            if (real) hover(feed, feed.cursor.first.toInt(), feed.cursor.second.toInt())
                                        }
                                        zoom > 1.01f -> setPan(pan + d)
                                        drive -> acc = scroll(acc + d.y, ch.position)
                                    }
                                    ch.consume()
                                }
                            } else ev.changes.forEach { it.consume() }
                        }
                        if (feed.drag.active) {
                            val p = toScreen(last)
                            feed.moves.clear()
                            pointer(feed, feed.drag.end(p?.first, p?.second))
                            return@awaitEachGesture
                        }
                        if (holdForDrag && long && !two) { clickAt(last) { put("button", "right") }; return@awaitEachGesture }
                        if (two) {
                            if (CloudInput.twoFingerEnd(decided, lastT - t0) == CloudInput.Gesture.TWO_TAP && drive) {
                                haptics.perform(HapticKind.CONFIRM); feed.keyboard = true
                            }
                            return@awaitEachGesture
                        }
                        if (moved || long) return@awaitEachGesture
                        // a tap: a second one soon after makes it a double tap
                        val second = withTimeoutOrNull(dblMs) { awaitFirstDown(requireUnconsumed = false) }
                        if (second == null) { clickAt(last); return@awaitEachGesture }
                        if (pad && real) {
                            // v0.2.14 trackpad: tap, then press and move = a real drag under the cursor (like a laptop)
                            var mv = Offset.Zero
                            var dragging = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull() ?: break
                                if (!ch.pressed) { ch.consume(); break }
                                val d = ch.positionChange()
                                mv += d
                                if (!dragging && mv.getDistance() > slop) {
                                    dragging = true
                                    pointer(feed, feed.drag.start(feed.cursor.first.toInt(), feed.cursor.second.toInt()))
                                }
                                if (dragging) {
                                    feed.cursor = CloudInput.moveCursor(feed.cursor.first, feed.cursor.second, d.x, d.y, CloudInput.desktopPerView(w, h, zoom, sw, sh), sw = sw, sh = sh)
                                    feed.drag.move(feed.cursor.first.toInt(), feed.cursor.second.toInt())?.let { m -> hover(feed, m.x, m.y) }
                                    ch.consume()
                                }
                            }
                            if (dragging) {
                                feed.moves.clear()
                                pointer(feed, feed.drag.end(feed.cursor.first.toInt(), feed.cursor.second.toInt()))
                            } else clickAt(null) { put("double", true) }
                            return@awaitEachGesture
                        }
                        val up2 = waitForUpOrCancellation() ?: run { clickAt(last); return@awaitEachGesture }
                        when {
                            pad && drive -> clickAt(null) { put("double", true) }
                            zoom > 1.01f -> fitNow()
                            drive -> clickAt(up2.position) { put("double", true) }
                            else -> {
                                // watching: double-tap zooms in around the finger
                                val nz = 2f; val cx = w / 2f; val cy = h / 2f
                                zoom = nz; setPan(Offset((up2.position.x - cx) * (1 - nz), (up2.position.y - cy) * (1 - nz)))
                            }
                        }
                    }
                }),
        ) {
            if (shown != null) {
                Image(
                    shown, stringResource(R.string.window_title), contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y },
                )
            } else EmptyDesktop(v, feed, interactive, compact, Modifier.align(Alignment.Center))
            // Saqr's recent clicks: a fading trail, and a ripple on the newest click (Saqr's or yours)
            if (rewind == null) Canvas(Modifier.fillMaxSize()) {
                if (trailClock.value < 0f) return@Canvas // read: redraw while the trail fades
                val now = System.currentTimeMillis()
                val pts = feed.trail.points(now)
                var prev: Offset? = null
                pts.forEach { p ->
                    val (x, y) = toView(p.x, p.y)
                    val a = feed.trail.alpha(p, now)
                    val at = Offset(x, y)
                    prev?.let { drawLine(c.accent.copy(alpha = 0.45f * a), it, at, 2.dp.toPx(), cap = StrokeCap.Round) }
                    drawCircle(c.accent.copy(alpha = 0.55f * a), 5.dp.toPx(), at)
                    prev = at
                }
                val m = v.mark
                if (m != null && ripple.value < 1f) {
                    val (x, y) = toView(m.x, m.y)
                    val r = 10.dp.toPx() + 34.dp.toPx() * ripple.value
                    drawCircle(c.accent.copy(alpha = 0.9f * (1f - ripple.value)), r, Offset(x, y), style = Stroke(3.dp.toPx()))
                    drawCircle(c.accent.copy(alpha = 0.35f * (1f - ripple.value)), 7.dp.toPx(), Offset(x, y))
                }
                // the trackpad cursor
                if (interactive && pad && drive && shown != null) {
                    val (x, y) = toView(feed.cursor.first.toInt(), feed.cursor.second.toInt())
                    val s = 18.dp.toPx()
                    val arrow = Path().apply {
                        moveTo(x, y); lineTo(x, y + s); lineTo(x + s * 0.28f, y + s * 0.72f)
                        lineTo(x + s * 0.5f, y + s * 1.08f); lineTo(x + s * 0.64f, y + s); lineTo(x + s * 0.42f, y + s * 0.66f)
                        lineTo(x + s * 0.76f, y + s * 0.66f); close()
                    }
                    drawPath(arrow, Color.White)
                    drawPath(arrow, Color.Black, style = Stroke(1.5.dp.toPx()))
                }
            }
        }
        if (feed.askMode && dragA != dragB) {
            Canvas(Modifier.fillMaxSize()) {
                val tl = Offset(minOf(dragA.x, dragB.x), minOf(dragA.y, dragB.y))
                val sz = Size(kotlin.math.abs(dragB.x - dragA.x), kotlin.math.abs(dragB.y - dragA.y))
                drawRoundRect(c.accent.copy(alpha = 0.18f), tl, sz, CornerRadius(12.dp.toPx()))
                drawRoundRect(c.accent, tl, sz, CornerRadius(12.dp.toPx()), style = Stroke(2.dp.toPx()))
            }
        }
        if (feed.askMode && interactive) {
            Box(Modifier.align(Alignment.TopCenter).padding(8.dp).clip(RoundedCornerShape(50)).background(c.accent).padding(horizontal = 12.dp, vertical = 5.dp)) {
                Text(stringResource(R.string.eye_hint), style = Saqr.type.caption, color = c.onAccent)
            }
        }
        // chips over the picture: rewind state, zoom reset, Fit / Fill, and the link in the popup
        Row(Modifier.align(Alignment.TopStart).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (rewind != null) OverlayChip(stringResource(R.string.window_live), Lucide.Play, accent = true) { RewindBus.pick[feed.resource] = null }
            if (onFill != null && shown != null) OverlayChip(stringResource(if (fill) R.string.cw_fit else R.string.window_full), if (fill) Lucide.Minimize2 else Lucide.Maximize2) { onFill(!fill) }
            if (zoom > 1.01f && !fill) OverlayChip("${(zoom * 100).toInt()}%", Lucide.X) { fitNow() }
        }
        if (compact && interactive) CloudLinkChip(feed.chipQuality, feed.chipMs, Modifier.align(Alignment.TopEnd).padding(6.dp), onDark = true, proxyMs = feed.proxyMs)
        // Saqr's current step, in your language
        AgentCaption(v, Modifier.align(Alignment.BottomCenter).padding(8.dp))
        if (hint) {
            Box(Modifier.align(Alignment.BottomCenter).padding(8.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.75f)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(stringResource(R.string.window_take_hint), style = Saqr.type.caption, color = Color.White)
            }
        }
        if (feed.paused && interactive) IdleOverlay(v, feed, compact)
    }
}

/** No picture yet: a proper start action instead of a line of text. */
@Composable
private fun EmptyDesktop(v: CloudHub.View, feed: WindowFeed, interactive: Boolean, compact: Boolean, modifier: Modifier) {
    val c = Saqr.colors
    Column(modifier.padding(if (compact) Sp.sm else Sp.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
        SIcon(Lucide.Cpu, size = if (compact) 22.dp else 30.dp, tint = c.accentText)
        if (!feed.missing) {
            Text(stringResource(R.string.window_loading), style = Saqr.type.caption, color = Color.White.copy(alpha = 0.8f))
            return@Column
        }
        if (!compact) Text(stringResource(R.string.cw_empty_sub), style = Saqr.type.caption, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.widthIn(max = 300.dp))
        if (interactive) SaqrButton(stringResource(R.string.window_start), { startDesktop(v, feed) }, icon = Lucide.Play)
    }
}

/** One line on the picture saying what Saqr is doing now ("صقر يكتب «…»"), only while Saqr drives. */
@Composable
private fun AgentCaption(v: CloudHub.View, modifier: Modifier) {
    if (v.userHasControl || v.controllerKind != CloudControl.Kind.AGENT) return
    val label = when {
        v.running && v.command.isNotBlank() -> v.command
        v.mark != null && v.mark.by != CloudHub.USER && System.currentTimeMillis() - v.mark.at < 8_000 -> v.mark.label
        else -> ""
    }
    val cap = CloudVitals.caption(label) ?: return
    val c = Saqr.colors
    Row(
        modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.72f)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(Lucide.Sparkles, size = 13.dp, tint = c.accent)
        Spacer(Modifier.width(6.dp))
        Text(stepText(cap), style = Saqr.type.caption, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun stepText(cap: CloudVitals.Caption): String = when (cap.step) {
    CloudVitals.Step.CLICK -> stringResource(R.string.cw_step_click)
    CloudVitals.Step.TYPE -> stringResource(R.string.cw_step_type, cap.detail)
    CloudVitals.Step.KEY -> stringResource(R.string.cw_step_key, cap.detail)
    CloudVitals.Step.LOOK -> stringResource(R.string.cw_step_look)
    CloudVitals.Step.START -> stringResource(R.string.cw_step_start)
    CloudVitals.Step.RUN -> stringResource(R.string.cw_step_run, cap.detail)
    CloudVitals.Step.TEST -> stringResource(R.string.cw_step_test)
    CloudVitals.Step.SYNC -> stringResource(R.string.cw_step_sync)
    CloudVitals.Step.OTHER -> stringResource(R.string.cw_step_other, cap.detail)
}

/** Nobody acted for a while: frames stopped to save minutes; resume, or turn the machine off. */
@Composable
private fun IdleOverlay(v: CloudHub.View, feed: WindowFeed, compact: Boolean) {
    val c = Saqr.colors
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)).clickable { feed.poke() }, contentAlignment = Alignment.Center) {
        Column(Modifier.padding(Sp.md), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            SIcon(Lucide.Pause, size = if (compact) 20.dp else 28.dp, tint = Color.White)
            Text(stringResource(R.string.cw_idle_title), style = Saqr.type.label, color = Color.White)
            if (!compact) Text(stringResource(R.string.cw_idle_sub, LiveWindows.idleMin), style = Saqr.type.caption, color = Color.White.copy(alpha = 0.75f))
            // v0.2.14: the desktop's processes are really stopped (state kept, no CPU) until you resume
            if (feed.frozen) Text(stringResource(R.string.cw_idle_frozen), style = Saqr.type.micro, color = Color.White.copy(alpha = 0.7f))
            Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                SaqrButton(stringResource(R.string.cw_resume), { feed.poke() }, icon = Lucide.Play)
                if (!compact && !v.running) SaqrButton(stringResource(R.string.cw_turn_off), { turnOff(scope, v.resource) }, variant = ButtonVariant.Secondary, tint = c.danger)
            }
            if (!compact && !v.running && v.resource == com.ctodrs.saqrcode.service.MyComputer.NAME) Text(
                stringResource(R.string.park_title), style = Saqr.type.caption, color = Color.White,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { parkNow(scope, feed) }.padding(horizontal = 12.dp, vertical = 10.dp),
            )
            if (compact && !v.running) Text(
                stringResource(R.string.cw_turn_off), style = Saqr.type.caption, color = c.danger,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { turnOff(scope, v.resource) }.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun OverlayChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Boolean = false, onClick: () -> Unit) {
    val c = Saqr.colors
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (accent) c.accent else Color.Black.copy(alpha = 0.6f)).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(icon, size = 12.dp, tint = if (accent) c.onAccent else Color.White)
        Spacer(Modifier.width(4.dp))
        Text(text, style = Saqr.type.caption, color = if (accent) c.onAccent else Color.White)
    }
}

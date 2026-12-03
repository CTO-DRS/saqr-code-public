package com.ctodrs.saqrcode.features.home.ui.screens

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.cloud.CloudHub
import com.ctodrs.saqrcode.core.agent.cloud.CloudWindow
import com.ctodrs.saqrcode.core.agent.cloud.CloudExtras
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.HapticKind
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics
import com.ctodrs.saqrcode.navigation.AppNav
import com.ctodrs.saqrcode.service.AgentRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/*
 * v0.2.9 «النافذة» · the cloud computer you can see and touch.
 *  - a real picture of the machine's desktop (frames from the proxy's cu/screenshot), paced by CloudWindow.Pace
 *    so watching does not eat the day's cloud minutes; frames stop when nothing shows it or the app is in the back;
 *  - touch is the mouse: tap = click where you touched, double-tap = double click, long-press = right click,
 *    a vertical swipe scrolls (arrow keys; the proxy has no scroll route), pinch zooms and pans;
 *  - Saqr's own clicks ripple in the theme colour, with a line saying what it is doing;
 *  - «خذ القيادة» / «أعدها لصقر» through the phase-5 control lock; input only works while you hold it;
 *  - a rewind filmstrip (CloudWindow.Filmstrip), a smart key bar and phone-clipboard paste;
 *  - three places: the card in «كمبيوتر صقر», a floating mini window over every tab, full screen in landscape.
 */

/** One machine's live picture, shared by every surface showing it so frames are fetched once. */
@Stable
class WindowFeed(val resource: String) {
    var bitmap by mutableStateOf<ImageBitmap?>(null)
    var frameAt by mutableLongStateOf(0L)
    var missing by mutableStateOf(false)
    var lastAction by mutableLongStateOf(0L)
    var stripVersion by mutableIntStateOf(0)
    val strip = CloudWindow.Filmstrip()
    // v0.2.10 «عين الصقر»
    var askMode by mutableStateOf(false)
    var region by mutableStateOf<IntArray?>(null)
    var answer by mutableStateOf<String?>(null)
    var asking by mutableStateOf(false)
    internal var viewers = 0
    internal var job: Job? = null
    fun poke() { lastAction = System.currentTimeMillis() }
}

object LiveWindows {
    private val scope: CoroutineScope = MainScope()
    private val feeds = HashMap<String, WindowFeed>()
    fun feed(resource: String): WindowFeed = feeds.getOrPut(resource) { WindowFeed(resource) }

    /** Starts frames for [resource] while at least one surface shows it; returns the stop handle. */
    fun watch(ctx: Context, resource: String): () -> Unit {
        val f = feed(resource)
        f.viewers++
        if (f.job?.isActive != true) f.job = scope.launch { loop(ctx.applicationContext, f) }
        return { f.viewers--; if (f.viewers <= 0) { f.viewers = 0; f.job?.cancel(); f.job = null } }
    }

    private fun foreground(): Boolean = runCatching {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }.getOrDefault(true)

    private suspend fun loop(ctx: Context, f: WindowFeed) {
        val hub = AgentRuntime.cloudHub
        var unchanged = 0
        while (kotlin.coroutines.coroutineContext.isActive) {
            val visible = foreground()
            val v = hub.view(f.resource)
            if (visible && v != null && v.status != CloudHub.Status.CLOSED) {
                val bytes = withContext(Dispatchers.IO) { runCatching { hub.frame(f.resource) }.getOrNull() }
                if (bytes != null) {
                    val caption = v.mark?.label?.takeIf { it.isNotBlank() } ?: v.command
                    if (f.strip.add(System.currentTimeMillis(), bytes, caption)) {
                        val bmp = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
                        if (bmp != null) { f.bitmap = bmp; f.stripVersion++ }
                        unchanged = 0
                    } else unchanged++
                    f.frameAt = System.currentTimeMillis(); f.missing = false
                } else { f.missing = true; unchanged++ }
            }
            val wait = CloudWindow.Pace.next(visible, v?.running == true, System.currentTimeMillis() - f.lastAction, unchanged) ?: 5_000L
            // wake early when the user acts, so the picture follows the finger
            withTimeoutOrNull(wait) { snapshotFlow { f.lastAction }.drop(1).first() }
                ?.let { delay(CloudWindow.Pace.AFTER_ACTION_MS) }
        }
    }
}

@Composable
fun rememberWindowFeed(resource: String): WindowFeed {
    val ctx = LocalContext.current
    val f = remember(resource) { LiveWindows.feed(resource) }
    DisposableEffect(resource) { val stop = LiveWindows.watch(ctx, resource); onDispose { stop() } }
    return f
}

/** Sends one desktop action as the user, then asks for a fresh frame. */
private fun act(scope: CoroutineScope, feed: WindowFeed, action: String, args: JSONObject = JSONObject(), onResult: (String) -> Unit = {}) {
    feed.poke()
    scope.launch {
        val r = withContext(Dispatchers.IO) { AgentRuntime.cloudHub.userDesktop(feed.resource, action, args) }
        feed.poke()
        onResult(r)
    }
}

/** The card in «كمبيوتر صقر»: one per open machine. */
@Composable
fun CloudWindowCards() {
    val views by AgentRuntime.cloudHub.views.collectAsState()
    val open = views.values.filter { it.status != CloudHub.Status.CLOSED }.sortedBy { it.resource != com.ctodrs.saqrcode.service.MyComputer.NAME }
    // v0.2.11: your own computer can be opened from here, without asking an agent first
    if (open.none { it.resource == com.ctodrs.saqrcode.service.MyComputer.NAME }) MyComputerStart()
    open.forEach { v -> CloudWindowCard(v) }
}

@Composable
private fun CloudWindowCard(v: CloudHub.View) {
    val c = Saqr.colors
    val feed = rememberWindowFeed(v.resource)
    SaqrCard {
        Column(Modifier.padding(Sp.md), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            WindowHeader(v, feed, compact = false)
            NeedsYouBanner(v)
            DesktopView(v, feed, Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(14.dp)))
            ActivityLine(v)
            EyeAnswer(feed)
            ExtrasBar(v, feed)
            if (v.userHasControl) KeyBar(feed)
            Filmstrip(feed)
            MachinePanel(v, feed)
        }
    }
}

@Composable
private fun WindowHeader(v: CloudHub.View, feed: WindowFeed, compact: Boolean, onClose: (() -> Unit)? = null) {
    val c = Saqr.colors
    val haptics = rememberSaqrHaptics()
    val scope = rememberCoroutineScope()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Sp.xs)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (v.running) c.accent else c.success))
        Column(Modifier.weight(1f)) {
            Text(if (v.resource == com.ctodrs.saqrcode.service.MyComputer.NAME) stringResource(R.string.my_computer) else v.resource.ifBlank { stringResource(R.string.window_title) }, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    v.userHasControl -> stringResource(R.string.window_you_drive)
                    v.controller.isNotBlank() -> stringResource(R.string.window_saqr_drives)
                    else -> stringResource(R.string.window_watching)
                },
                style = Saqr.type.caption, color = if (v.userHasControl) c.accentText else c.text2,
            )
        }
        // take / hand back control
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(if (v.userHasControl) c.surface2 else c.accent)
                .clickable {
                    haptics.perform(HapticKind.CONFIRM)
                    if (v.userHasControl) AgentRuntime.cloudHub.userHandBack(v.resource) else AgentRuntime.cloudHub.userTake(v.resource)
                    feed.poke()
                }
                .padding(horizontal = Sp.sm, vertical = 6.dp),
        ) {
            Text(
                stringResource(if (v.userHasControl) R.string.window_hand_back else R.string.window_take),
                style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = if (v.userHasControl) c.text1 else c.onAccent,
            )
        }
        if (!compact) {
            HeaderIcon(Lucide.Minus, R.string.window_float) { AppNav.windowFloat = v.resource }
            HeaderIcon(Lucide.ExternalLink, R.string.window_full) { AppNav.windowFull = v.resource }
            if (v.resource == com.ctodrs.saqrcode.service.MyComputer.NAME) HeaderIcon(Lucide.Square, R.string.my_computer_off) {
                scope.launch { withContext(Dispatchers.IO) { com.ctodrs.saqrcode.service.MyComputer.shutDown() } }
            }
        }
        if (onClose != null) HeaderIcon(Lucide.X, R.string.window_close, onClose)
        if (feed.missing && v.userHasControl) {
            HeaderIcon(Lucide.Play, R.string.window_start) { act(scope, feed, "start") }
        }
    }
}

@Composable
private fun HeaderIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) {
    val c = Saqr.colors
    Box(
        Modifier.minimumInteractiveComponentSize().size(32.dp).clip(CircleShape).background(c.surface2).border(1.dp, c.border, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { SIcon(icon, size = 15.dp, tint = c.text1, contentDescription = stringResource(label)) }
}

/** The picture itself with touch-as-mouse, zoom and Saqr's click ripples. */
@Composable
private fun DesktopView(v: CloudHub.View, feed: WindowFeed, modifier: Modifier, interactive: Boolean = true) {
    val c = Saqr.colors
    val haptics = rememberSaqrHaptics()
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val rewind = RewindBus.pick[feed.resource]
    val ripple = remember { Animatable(1f) }
    var hint by remember { mutableStateOf(false) }
    var dragA by remember { mutableStateOf(Offset.Zero) }
    var dragB by remember { mutableStateOf(Offset.Zero) }
    val step = with(LocalDensity.current) { 56.dp.toPx() }
    LaunchedEffect(v.mark?.at) { if (v.mark != null) { ripple.snapTo(0f); ripple.animateTo(1f, tween(900)) } }
    LaunchedEffect(hint) { if (hint) { delay(1800); hint = false } }
    val shown: ImageBitmap? = rewind?.let { r -> remember(r) { BitmapFactory.decodeByteArray(r.bytes, 0, r.bytes.size)?.asImageBitmap() } } ?: feed.bitmap
    BoxWithConstraints(modifier.background(Color.Black)) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        fun send(action: String, at: Offset, args: JSONObject.() -> Unit = {}) {
            if (!v.userHasControl) { hint = true; return }
            val p = CloudWindow.toScreen(at.x, at.y, w, h, zoom, pan.x, pan.y) ?: return
            haptics.perform(HapticKind.TICK)
            act(scope, feed, action, JSONObject().put("x", p.first).put("y", p.second).apply(args))
        }
        Box(
            Modifier.fillMaxSize()
                .then(if (!interactive || !feed.askMode) Modifier else Modifier
                    .pointerInput(w, h) {
                        detectDragGestures(
                            onDragStart = { dragA = it; dragB = it },
                            onDrag = { ch, d -> ch.consume(); dragB += d },
                            onDragEnd = {
                                val a = CloudWindow.toScreen(dragA.x, dragA.y, w, h, zoom, pan.x, pan.y)
                                val b = CloudWindow.toScreen(dragB.x, dragB.y, w, h, zoom, pan.x, pan.y)
                                if (a != null && b != null && !CloudExtras.tooSmall(a.first, a.second, b.first, b.second)) {
                                    haptics.perform(HapticKind.CONFIRM)
                                    feed.region = intArrayOf(a.first, a.second, b.first, b.second)
                                }
                                dragA = Offset.Zero; dragB = Offset.Zero
                            },
                        )
                    })
                .then(if (!interactive || feed.askMode) Modifier else Modifier
                    .pointerInput(v.userHasControl, w, h) {
                        detectTapGestures(
                            onTap = { send("click", it) },
                            onDoubleTap = { send("click", it) { put("double", true) } },
                            onLongPress = { send("click", it) { put("button", "right") } },
                        )
                    }
                    .pointerInput(v.userHasControl) {
                        var acc = 0f
                        detectTransformGestures { _, p, z, _ ->
                            val nz = (zoom * z).coerceIn(1f, 4f)
                            if (nz > 1.01f || zoom > 1.01f) {
                                zoom = nz
                                pan = if (zoom <= 1.01f) Offset.Zero else Offset(
                                    (pan.x + p.x).coerceIn(-w * (zoom - 1) / 2, w * (zoom - 1) / 2),
                                    (pan.y + p.y).coerceIn(-h * (zoom - 1) / 2, h * (zoom - 1) / 2),
                                )
                            } else if (v.userHasControl) {
                                acc += p.y
                                val keys = CloudWindow.scrollKeys(acc, step)
                                if (keys.isNotEmpty()) {
                                    acc = 0f
                                    keys.forEach { k -> act(scope, feed, "key", JSONObject().put("key", k)) }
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
            } else {
                Column(Modifier.align(Alignment.Center).padding(Sp.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                    SIcon(Lucide.Cpu, size = 28.dp, tint = c.accentText)
                    Spacer(Modifier.height(Sp.xs))
                    Text(
                        stringResource(if (feed.missing) R.string.window_no_desktop else R.string.window_loading),
                        style = Saqr.type.caption, color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
            // Saqr's (or your) last click: an expanding ring in the theme colour
            v.mark?.let { m ->
                if (ripple.value < 1f && rewind == null) {
                    val (x, y) = CloudWindow.toView(m.x, m.y, w, h, zoom, pan.x, pan.y)
                    Canvas(Modifier.fillMaxSize()) {
                        val r = 10.dp.toPx() + 34.dp.toPx() * ripple.value
                        drawCircle(c.accent.copy(alpha = 0.9f * (1f - ripple.value)), r, Offset(x, y), style = Stroke(3.dp.toPx()))
                        drawCircle(c.accent.copy(alpha = 0.35f * (1f - ripple.value)), 7.dp.toPx(), Offset(x, y))
                    }
                }
            }
        }
        if (feed.askMode && dragA != dragB) {
            Canvas(Modifier.fillMaxSize()) {
                val tl = Offset(minOf(dragA.x, dragB.x), minOf(dragA.y, dragB.y))
                val sz = androidx.compose.ui.geometry.Size(kotlin.math.abs(dragB.x - dragA.x), kotlin.math.abs(dragB.y - dragA.y))
                drawRoundRect(c.accent.copy(alpha = 0.18f), tl, sz, androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()))
                drawRoundRect(c.accent, tl, sz, androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()), style = Stroke(2.dp.toPx()))
            }
        }
        if (feed.askMode && interactive) {
            Box(Modifier.align(Alignment.TopCenter).padding(8.dp).clip(RoundedCornerShape(50)).background(c.accent).padding(horizontal = 12.dp, vertical = 5.dp)) {
                Text(stringResource(R.string.eye_hint), style = Saqr.type.caption, color = c.onAccent)
            }
        }
        // chips over the picture: rewind state, zoom reset, "take control" hint
        Row(Modifier.align(Alignment.TopStart).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (rewind != null) OverlayChip(stringResource(R.string.window_live), Lucide.Play, accent = true) { RewindBus.pick[feed.resource] = null }
            if (zoom > 1.01f) OverlayChip("${(zoom * 100).toInt()}%", Lucide.X) { zoom = 1f; pan = Offset.Zero }
        }
        if (hint) {
            Box(Modifier.align(Alignment.BottomCenter).padding(8.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(stringResource(R.string.window_take_hint), style = Saqr.type.caption, color = Color.White)
            }
        }
    }
}

/** Filmstrip → picture: which old frame each machine's window shows (null = live). */
internal object RewindBus { val pick = androidx.compose.runtime.mutableStateMapOf<String, CloudWindow.Frame?>() }

@Composable
private fun OverlayChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Boolean = false, onClick: () -> Unit) {
    val c = Saqr.colors
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (accent) c.accent else Color.Black.copy(alpha = 0.6f)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(icon, size = 12.dp, tint = if (accent) c.onAccent else Color.White)
        Spacer(Modifier.width(4.dp))
        Text(text, style = Saqr.type.caption, color = if (accent) c.onAccent else Color.White)
    }
}

/** One line under the picture: what is happening now. */
@Composable
private fun ActivityLine(v: CloudHub.View) {
    val c = Saqr.colors
    val line = when {
        v.mark != null && System.currentTimeMillis() - v.mark.at < 8_000 && v.mark.by != CloudHub.USER && v.mark.label.isNotBlank() -> v.mark.label
        v.running && v.command.isNotBlank() -> v.command
        else -> ""
    }
    if (line.isNotBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.Sparkles, size = 13.dp, tint = c.accentText)
            Spacer(Modifier.width(6.dp))
            Text(line, style = Saqr.type.caption, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The smart key bar + a text line + paste from the phone. */
@Composable
private fun KeyBar(feed: WindowFeed) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberSaqrHaptics()
    var text by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CloudWindow.KEYS, key = { it.second }) { (label, key) ->
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(c.surface2).border(1.dp, c.border, RoundedCornerShape(10.dp))
                        .clickable { haptics.perform(HapticKind.TICK); act(scope, feed, "key", JSONObject().put("key", key)) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) { Text(label, style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text1) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            fun sendText() {
                val t = text.trim(); if (t.isEmpty()) return
                act(scope, feed, "type", JSONObject().put("text", t.take(500))); text = ""
            }
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(c.surface1).border(1.dp, c.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
            ) {
                if (text.isEmpty()) Text(stringResource(R.string.window_type_hint), style = Saqr.type.bodySmall, color = c.text3)
                BasicTextField(
                    text, { text = it }, singleLine = true, textStyle = Saqr.type.bodySmall.copy(color = c.text1),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendText() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            HeaderIcon(Lucide.ClipboardPaste, R.string.window_paste) {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                if (clip.isNotBlank()) act(scope, feed, "type", JSONObject().put("text", clip.take(500)))
            }
            HeaderIcon(Lucide.CornerDownLeft, R.string.window_send) { sendText() }
        }
    }
}

/** Rewind: the last frames with the time and what was happening; tap one to look back, «مباشر» to return. */
@Composable
private fun Filmstrip(feed: WindowFeed) {
    val c = Saqr.colors
    val version = feed.stripVersion
    val frames = remember(version) { feed.strip.frames.reversed() }
    if (frames.size < 2) return
    val fmt = remember { java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.History, size = 13.dp, tint = c.text2)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.window_rewind), style = Saqr.type.caption, color = c.text2)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(end = Sp.sm)) {
            items(frames, key = { it.at }) { f ->
                val thumb = remember(f) {
                    val o = BitmapFactory.Options().apply { inSampleSize = 8 }
                    BitmapFactory.decodeByteArray(f.bytes, 0, f.bytes.size, o)?.asImageBitmap()
                }
                val picked = RewindBus.pick[feed.resource]?.at == f.at
                Column(Modifier.width(84.dp).clickable { RewindBus.pick[feed.resource] = if (picked) null else f }) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(8.dp)).background(Color.Black)
                            .border(if (picked) 2.dp else 1.dp, if (picked) c.accent else c.border, RoundedCornerShape(8.dp)),
                    ) { if (thumb != null) Image(thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                    Text(fmt.format(java.util.Date(f.at)), style = Saqr.type.caption, color = c.text3, maxLines = 1)
                    if (f.caption.isNotBlank()) Text(f.caption, style = Saqr.type.caption, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Floating mini window over every tab (MainShell); drag it anywhere, tap to go full screen. */
@Composable
fun FloatingCloudWindow(resource: String) {
    val c = Saqr.colors
    val v = AgentRuntime.cloudHub.views.collectAsState().value[resource]
    if (v == null || v.status == CloudHub.Status.CLOSED) { LaunchedEffect(Unit) { AppNav.windowFloat = null }; return }
    val feed = rememberWindowFeed(resource)
    var off by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().systemBarsPadding().padding(Sp.md)) {
        Column(
            Modifier.align(Alignment.TopEnd)
                .offset { IntOffset(off.x.toInt(), off.y.toInt()) }
                .width(200.dp)
                .clip(RoundedCornerShape(16.dp)).background(c.surface1).border(1.dp, c.accent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .pointerInput(Unit) { detectDragGestures { ch, d -> ch.consume(); off += d } },
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clickable { AppNav.windowFull = resource; AppNav.windowFloat = null }) {
                DesktopView(v, feed, Modifier.fillMaxSize(), interactive = false)
            }
            Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (v.running) c.accent else c.success))
                Spacer(Modifier.width(6.dp))
                Text(v.command.ifBlank { resource }, style = Saqr.type.caption, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                SIcon(Lucide.X, size = 14.dp, tint = c.text2, modifier = Modifier.clickable { AppNav.windowFloat = null }, contentDescription = stringResource(R.string.window_close))
            }
        }
    }
}

/** Full screen in landscape; Back or ✕ returns. */
@Composable
fun FullCloudWindow(resource: String) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    val v = AgentRuntime.cloudHub.views.collectAsState().value[resource]
    val close = { AppNav.windowFull = null }
    DisposableEffect(Unit) {
        val act = ctx as? Activity
        val before = act?.requestedOrientation
        act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { if (act != null && before != null) act.requestedOrientation = before }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        if (v == null || v.status == CloudHub.Status.CLOSED) { LaunchedEffect(Unit) { close() }; return@Dialog }
        val feed = rememberWindowFeed(resource)
        Row(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DesktopView(v, feed, Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(10.dp)))
            Column(
                Modifier.width(260.dp).fillMaxSize().clip(RoundedCornerShape(14.dp)).background(c.bg).padding(Sp.sm)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Sp.sm),
            ) {
                WindowHeader(v, feed, compact = true, onClose = close)
                NeedsYouBanner(v)
                ActivityLine(v)
                EyeAnswer(feed)
                ExtrasBar(v, feed)
                if (v.userHasControl) KeyBar(feed)
                Filmstrip(feed)
            }
        }
    }
}


// ====================================================================== v0.2.10 extras

/** Saqr reached something only you should do (sign-in, code, captcha, a decision). */
@Composable
private fun NeedsYouBanner(v: CloudHub.View) {
    if (v.needsYou.isBlank() || v.userHasControl) return
    val c = Saqr.colors
    val text = stringResource(when (v.needsYou) {
        "login" -> R.string.needs_login; "code" -> R.string.needs_code; "captcha" -> R.string.needs_captcha; else -> R.string.needs_decision
    })
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.accentSoft).border(1.dp, c.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .clickable { AgentRuntime.cloudHub.userTake(v.resource) }.padding(Sp.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(Lucide.Bell, size = 16.dp, tint = c.accentText)
        Spacer(Modifier.width(8.dp))
        Text(text, style = Saqr.type.bodySmall, color = c.text1, modifier = Modifier.weight(1f))
    }
}

/** The tools row: eye, voice, dock, clipboard, share, save. */
@Composable
private fun ExtrasBar(v: CloudHub.View, feed: WindowFeed) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var dock by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(note) { if (note != null) { delay(2500); note = null } }
    val needWheel = stringResource(R.string.window_take_hint)
    val voiceLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val said = res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return@rememberLauncherForActivityResult
        when (val cmd = CloudExtras.voice(said)) {
            is CloudExtras.Voice.Key -> if (v.userHasControl) act(scope, feed, "key", JSONObject().put("key", cmd.key)) else note = needWheel
            is CloudExtras.Voice.Type -> if (v.userHasControl) act(scope, feed, "type", JSONObject().put("text", cmd.text.take(500))) else note = needWheel
            is CloudExtras.Voice.Ask -> {
                AppNav.queuePrompt(v.resource, CloudExtras.voicePrompt(cmd.text))
                AppNav.windowFull = null
                AppNav.windowFloat = v.resource
                AppNav.go("project:" + v.resource)
            }
            null -> {}
        }
    }
    val sent = stringResource(R.string.extras_done)
    val noClip = stringResource(R.string.clip_empty)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { ToolChip(Lucide.ScanEye, R.string.eye_title, active = feed.askMode) { feed.askMode = !feed.askMode; feed.region = null } }
            item {
                ToolChip(Lucide.Mic, R.string.voice_title) {
                    val i = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, AgentRuntime.lang())
                    runCatching { voiceLauncher.launch(i) }.onFailure { note = ctx.getString(R.string.voice_missing) }
                }
            }
            item { ToolChip(Lucide.Layers, R.string.dock_title, active = dock) { dock = !dock } }
            item {
                ToolChip(Lucide.Copy, R.string.clip_pull) {
                    if (!v.userHasControl) { note = needWheel; return@ToolChip }
                    scope.launch {
                        note = ctx.getString(R.string.extras_working)
                        val r = withContext(Dispatchers.IO) { AgentRuntime.cloudHub.userRun(v.resource, CloudExtras.CLIP_READ, 120, "clipboard → phone") }
                        val t = CloudExtras.clipFrom(r)
                        if (t != null) {
                            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(android.content.ClipData.newPlainText("Saqr cloud", t))
                            note = sent
                        } else note = noClip
                    }
                }
            }
            item {
                ToolChip(Lucide.ClipboardPaste, R.string.clip_push) {
                    if (!v.userHasControl) { note = needWheel; return@ToolChip }
                    val t = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()
                    if (t.isNullOrEmpty()) { note = ctx.getString(R.string.clip_phone_empty); return@ToolChip }
                    scope.launch {
                        note = ctx.getString(R.string.extras_working)
                        val r = withContext(Dispatchers.IO) { AgentRuntime.cloudHub.userRun(v.resource, CloudExtras.clipWrite(t), 120, "phone clipboard → machine") }
                        note = ctx.getString(if (r.contains("copied")) R.string.clip_pushed else R.string.snap_failed)
                    }
                }
            }
            item { ToolChip(Lucide.Share2, R.string.snap_share) { WindowShots.share(ctx, feed, all = false) } }
            item { ToolChip(Lucide.Image, R.string.snap_clip) { WindowShots.share(ctx, feed, all = true) } }
            item { ToolChip(Lucide.ArrowDownToLine, R.string.snap_save) { note = ctx.getString(if (WindowShots.save(ctx, feed)) R.string.snap_saved else R.string.snap_failed) } }
        }
        if (dock) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CloudExtras.DOCK.forEach { app ->
                    val icon = when (app.id) { "browser" -> Lucide.Globe; "terminal" -> Lucide.SquareTerminal; "files" -> Lucide.Folder; else -> Lucide.FolderOpen }
                    val label = when (app.id) { "browser" -> R.string.dock_browser; "terminal" -> R.string.dock_terminal; "files" -> R.string.dock_files; else -> R.string.dock_project }
                    ToolChip(icon, label) {
                        if (!v.userHasControl) { note = needWheel; return@ToolChip }
                        feed.poke()
                        scope.launch { withContext(Dispatchers.IO) { AgentRuntime.cloudHub.userRun(v.resource, app.command, 30, "open ${app.label}") }; feed.poke() }
                        dock = false
                    }
                }
            }
        }
        note?.let { Text(it, style = Saqr.type.caption, color = c.accentText) }
    }
    // «عين الصقر»: a circled area waits for its question
    feed.region?.let { r -> EyeAskDialog(v, feed, r) }
}

@Composable
private fun ToolChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, active: Boolean = false, onClick: () -> Unit) {
    val c = Saqr.colors
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (active) c.accentSoft else c.surface2)
            .border(1.dp, if (active) c.accent.copy(alpha = 0.6f) else c.border, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(icon, size = 14.dp, tint = if (active) c.accentText else c.text1)
        Spacer(Modifier.width(5.dp))
        Text(stringResource(label), style = Saqr.type.caption, color = if (active) c.accentText else c.text1, maxLines = 1)
    }
}

@Composable
private fun EyeAskDialog(v: CloudHub.View, feed: WindowFeed, r: IntArray) {
    val c = Saqr.colors
    val scope = rememberCoroutineScope()
    val def = stringResource(R.string.eye_default)
    var q by remember { mutableStateOf("") }
    Dialog(onDismissRequest = { feed.region = null }) {
        Column(Modifier.clip(RoundedCornerShape(20.dp)).background(c.surface1).padding(Sp.md), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SIcon(Lucide.ScanEye, size = 18.dp, tint = c.accentText)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.eye_title), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
            }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(10.dp)) {
                if (q.isEmpty()) Text(def, style = Saqr.type.bodySmall, color = c.text3)
                BasicTextField(q, { q = it }, textStyle = Saqr.type.bodySmall.copy(color = c.text1), cursorBrush = SolidColor(c.accent), modifier = Modifier.fillMaxWidth())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.window_close), style = Saqr.type.label, color = c.text2,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { feed.region = null }.padding(horizontal = 12.dp, vertical = 8.dp))
                Text(stringResource(R.string.eye_ask), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.onAccent,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(c.accent).clickable {
                        val ask = CloudExtras.regionAsk(r[0], r[1], r[2], r[3], q.ifBlank { def })
                        feed.region = null; feed.askMode = false; feed.asking = true; feed.answer = null
                        scope.launch {
                            val a = withContext(Dispatchers.IO) { AgentRuntime.cloudHub.userLook(v.resource, ask) }
                            feed.answer = a.substringBefore("\n(Coordinates are estimates").trim(); feed.asking = false
                        }
                    }.padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
    }
}

/** The eye's answer under the picture. */
@Composable
private fun EyeAnswer(feed: WindowFeed) {
    val c = Saqr.colors
    if (!feed.asking && feed.answer == null) return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(Sp.sm),
        verticalAlignment = Alignment.Top,
    ) {
        SIcon(Lucide.ScanEye, size = 16.dp, tint = c.accentText)
        Spacer(Modifier.width(8.dp))
        Text(if (feed.asking) stringResource(R.string.eye_looking) else feed.answer.orEmpty(), style = Saqr.type.bodySmall, color = c.text1, modifier = Modifier.weight(1f))
        if (!feed.asking) SIcon(Lucide.X, size = 14.dp, tint = c.text2, modifier = Modifier.clickable { feed.answer = null }, contentDescription = stringResource(R.string.window_close))
    }
}

/** Machine panel: quota ring, uptime, who drives, frames and watching time left. */
@Composable
private fun MachinePanel(v: CloudHub.View, feed: WindowFeed) {
    val c = Saqr.colors
    val app = com.ctodrs.saqrcode.SaqrApp.instance
    val daily = app.settings.cloudDailyMinutes
    val used = remember(feed.frameAt / 30_000) {
        runCatching { com.ctodrs.saqrcode.services.cloud.CloudLedger(java.io.File(app.filesDir, "usage/cloud_usage.json")).usedSecondsToday() }.getOrDefault(0L)
    }
    val frac = CloudExtras.quota(used, daily)
    val (hh, mm) = CloudExtras.uptime(v.openedAt, System.currentTimeMillis() + 0 * feed.frameAt)
    val left = CloudExtras.watchMinutesLeft(used, daily, if (v.running) CloudWindow.Pace.RUNNING_MS else CloudWindow.Pace.WATCH_MS)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface1).border(1.dp, c.border, RoundedCornerShape(14.dp)).padding(Sp.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(c.border, -90f, 360f, false, style = Stroke(5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                drawArc(c.accent, -90f, 360f * frac, false, style = Stroke(5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            Text("${(frac * 100).toInt()}%", style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
        }
        Spacer(Modifier.width(Sp.sm))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.panel_minutes, (used / 60).toInt(), daily), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
            Text(stringResource(R.string.panel_uptime, hh, mm), style = Saqr.type.caption, color = c.text2)
            Text(
                stringResource(R.string.panel_driver, if (v.userHasControl) stringResource(R.string.panel_you) else if (v.controller.isNotBlank()) stringResource(R.string.panel_saqr) else stringResource(R.string.panel_nobody)),
                style = Saqr.type.caption, color = c.text2,
            )
            Text(stringResource(R.string.panel_watch_left, left, feed.strip.frames.size), style = Saqr.type.caption, color = c.text3)
        }
    }
}

/** Save the current frame to the gallery, or share it / the rewind strip. */
object WindowShots {
    private fun latest(feed: WindowFeed): ByteArray? = (RewindBus.pick[feed.resource] ?: feed.strip.frames.lastOrNull())?.bytes

    fun save(ctx: Context, feed: WindowFeed): Boolean {
        val bytes = latest(feed) ?: return false
        val name = "saqr-cloud-${System.currentTimeMillis()}.png"
        return runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Saqr")
                }
                val uri = ctx.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return false
                true
            } else {
                // Android 8–9: no gallery write without a storage permission; hand it to the share sheet instead
                share(ctx, feed, all = false); true
            }
        }.getOrDefault(false)
    }

    fun share(ctx: Context, feed: WindowFeed, all: Boolean) {
        val frames = if (all) feed.strip.frames else listOfNotNull((RewindBus.pick[feed.resource] ?: feed.strip.frames.lastOrNull()))
        if (frames.isEmpty()) return
        val dir = java.io.File(ctx.cacheDir, "window").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val uris = ArrayList<android.net.Uri>()
        frames.forEachIndexed { i, f ->
            val file = java.io.File(dir, "saqr-cloud-${i + 1}.png").apply { writeBytes(f.bytes) }
            uris += androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
        }
        val send = if (uris.size == 1) android.content.Intent(android.content.Intent.ACTION_SEND).putExtra(android.content.Intent.EXTRA_STREAM, uris[0])
            else android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, uris)
        send.setType("image/png").addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { ctx.startActivity(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}


/** v0.2.11: the start card for your own cloud computer, always visible in «كمبيوتر صقر». */
@Composable
private fun MyComputerStart() {
    val c = Saqr.colors
    val scope = rememberCoroutineScope()
    val haptics = rememberSaqrHaptics()
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val blocked = com.ctodrs.saqrcode.service.MyComputer.blocked()
    val off = stringResource(R.string.my_computer_need_cloud)
    val failed = stringResource(R.string.my_computer_failed)
    SaqrCard {
        Column(Modifier.padding(Sp.md), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
                    SIcon(Lucide.Smartphone, size = 22.dp, tint = c.accentText)
                }
                Spacer(Modifier.width(Sp.sm))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.my_computer), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                    Text(stringResource(R.string.my_computer_sub), style = Saqr.type.caption, color = c.text2)
                }
            }
            // a dim desktop placeholder so the window's place is visible before it opens
            Box(
                Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(14.dp)).background(c.surface2)
                    .border(1.dp, c.border, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    if (busy) {
                        val t = rememberInfiniteTransition(label = "boot")
                        val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "boot_a")
                        Box(Modifier.size(14.dp).clip(CircleShape).background(c.accent.copy(alpha = a)))
                        Text(stringResource(R.string.my_computer_booting), style = Saqr.type.bodySmall, color = c.text2)
                    } else {
                        SIcon(Lucide.Cpu, size = 34.dp, tint = c.text3)
                        Text(
                            stringResource(R.string.my_computer_start),
                            style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.onAccent,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (blocked == null) c.accent else c.text3)
                                .clickable {
                                    if (blocked != null) { err = off; return@clickable }
                                    haptics.perform(HapticKind.CONFIRM)
                                    busy = true; err = null
                                    scope.launch {
                                        val r = withContext(Dispatchers.IO) { runCatching { com.ctodrs.saqrcode.service.MyComputer.open() }.getOrElse { "Error: " + it.message } }
                                        busy = false
                                        if (r.startsWith("Error")) err = failed + " " + r.removePrefix("Error:").trim().take(120)
                                    }
                                }
                                .padding(horizontal = Sp.lg, vertical = 10.dp),
                        )
                    }
                }
            }
            Text(stringResource(R.string.my_computer_note), style = Saqr.type.caption, color = c.text3)
            err?.let { Text(it, style = Saqr.type.caption, color = c.danger) }
        }
    }
}

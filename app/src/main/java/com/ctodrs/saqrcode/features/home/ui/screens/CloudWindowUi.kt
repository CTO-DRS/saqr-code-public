package com.ctodrs.saqrcode.features.home.ui.screens

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.cloud.CloudControl
import com.ctodrs.saqrcode.core.agent.cloud.CloudExtras
import com.ctodrs.saqrcode.core.agent.cloud.CloudHub
import com.ctodrs.saqrcode.core.agent.cloud.CloudInput
import com.ctodrs.saqrcode.core.agent.cloud.CloudPointer
import com.ctodrs.saqrcode.core.agent.cloud.CloudReplay
import com.ctodrs.saqrcode.core.agent.cloud.CloudScreen
import com.ctodrs.saqrcode.core.agent.cloud.CloudTransfer
import com.ctodrs.saqrcode.core.agent.cloud.CloudVitals
import com.ctodrs.saqrcode.core.agent.cloud.CloudWindow
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.IconButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrIconButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.HapticKind
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics
import com.ctodrs.saqrcode.features.home.ui.components.CloudKeyboard
import com.ctodrs.saqrcode.features.home.ui.components.CloudKeyboardSheet
import com.ctodrs.saqrcode.features.home.ui.components.CloudLinkChip
import com.ctodrs.saqrcode.navigation.AppNav
import com.ctodrs.saqrcode.service.AgentRuntime
import com.ctodrs.saqrcode.service.MyComputer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/*
 * v0.2.9 «النافذة» · the cloud computer you can see and touch; v0.2.13 makes it bigger and adds the popup window.
 *  - a real picture of the machine's desktop (frames from the proxy's cu/screenshot), paced by CloudWindow.Pace and
 *    stretched by the refresh-rate preset and the link quality (CloudVitals), so watching does not eat the day's
 *    cloud minutes; frames stop when nothing shows it, when the app is in the back, and when the window is idle;
 *  - touch is the mouse, or a trackpad with its own cursor (CloudInput); two fingers scroll, pinch zooms, a
 *    two-finger tap opens the keyboard; a hardware keyboard and mouse work while you drive (CloudDesktopView.kt);
 *  - Saqr's clicks leave a fading trail and its current step is captioned in your language;
 *  - «خذ القيادة» / «أعدها لصقر» through the phase-5 control lock; input only works while you hold it;
 *  - a rewind filmstrip, sticky Ctrl/Alt/Shift/Super with a shortcut strip, phone-clipboard paste;
 *  - four places: the card in «كمبيوتر صقر», the popup window or its bubble over every tab (CloudPopupUi.kt),
 *    immersive full screen, and Android picture-in-picture when you leave the app while it shows.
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
    // v0.2.13: link quality, today's minutes, the idle pause, input state and Saqr's trail
    internal val link = CloudVitals.Link()
    var linkMs by mutableStateOf<Long?>(null)
    var quality by mutableStateOf(CloudVitals.Quality.GOOD)
    /** Cloud seconds used today; -1 until first read. */
    var usedSec by mutableLongStateOf(-1L)
    var paused by mutableStateOf(false)
    internal var pausedAt = 0L
    internal var lastAgent = 0L
    internal var watchSince = 0L
    internal var usageReadAt = 0L
    var mods by mutableStateOf(CloudInput.Mods())
    var cursor by mutableStateOf(CloudInput.CURSOR_HOME)
    /** The keyboard bottom sheet (popup ⌨, or a two-finger tap on the picture). */
    var keyboard by mutableStateOf(false)
    val trail = CloudVitals.Trail()
    var trailVersion by mutableIntStateOf(0)
    /** Desktop actions go out one at a time, in the order they were made (typing must not scramble). */
    internal val sendLock = Mutex()
    internal var viewers = 0
    internal var job: Job? = null
    // v0.2.14: the machine's real size and abilities, true round trips, the real pointer, replay
    var screenW by mutableIntStateOf(CloudWindow.W)
    var screenH by mutableIntStateOf(CloudWindow.H)
    var caps by mutableStateOf<com.ctodrs.saqrcode.services.cloud.MachineAgent.Caps?>(null)
    internal var capsTriedAt = 0L
    /** Phone → machine and phone → proxy round trips (ms), measured every CloudVitals.PING_EVERY_MS. */
    var machineMs by mutableStateOf<Long?>(null)
    var proxyMs by mutableStateOf<Long?>(null)
    internal var pingAt = 0L
    /** "WEBP 72 · 768×576" — what the last frame was, for the quality menu. */
    var frameNote by mutableStateOf("")
    /** The picture's width on the phone (px), so Auto never sends more pixels than shown. */
    internal var viewPx = 0
    /** The machine's desktop processes are stopped by the idle guard (state kept). */
    var frozen by mutableStateOf(false)
    internal var freezeFailedAt = 0L
    internal var resWanted: CloudScreen.Size? = null
    // v0.2.15 · live video (noVNC): the link, when it came, for which control mode, and how many live views show it
    var liveUrl by mutableStateOf<String?>(null)
    internal var liveAt = 0L
    internal var liveControl = false
    internal var liveFailedAt = 0L
    var liveViews by mutableIntStateOf(0)
    /** True when this window should be live video now (the views read it; the loop keeps the link fresh). */
    fun liveWanted(rewinding: Boolean = false): Boolean = com.ctodrs.saqrcode.services.cloud.CloudLive.wanted(
        LiveWindows.live, caps?.proxyRoutes ?: emptySet(), (caps?.w ?: 0) > 0, paused, rewinding)
    internal val moves = CloudPointer.Coalescer()
    internal val wheel = CloudPointer.Wheel()
    internal val drag = CloudPointer.Drag()
    /** The files sheet (popup ⋮, the card's tools row) and the transfer it runs. */
    var filesOpen by mutableStateOf(false)
    var transfer by mutableStateOf<TransferUi?>(null)
    val realPointer: Boolean get() = caps?.realPointer == true
    /** The chip shows the true machine round trip once measured (else the frame round trip, as in 0.2.13). */
    val chipMs: Long? get() = CloudVitals.shownMs(machineMs, linkMs)
    val chipQuality: CloudVitals.Quality get() = machineMs?.let { CloudVitals.quality(it, link.fails) } ?: quality
    fun poke() { lastAction = System.currentTimeMillis(); if (paused) paused = false }
    fun usage(): CloudVitals.Usage = CloudVitals.usage(usedSec.coerceAtLeast(0), SaqrApp.instance.settings.cloudDailyMinutes)
}

object LiveWindows {
    internal val scope: CoroutineScope = MainScope()
    private val feeds = HashMap<String, WindowFeed>()
    fun feed(resource: String): WindowFeed { loadPrefs(); return feeds.getOrPut(resource) { WindowFeed(resource) } }

    // v0.2.13: the window's own choices, kept in settings (new keys)
    private var loaded = false
    var inputMode by mutableStateOf(CloudInput.Mode.TOUCH)
        private set
    var preset by mutableStateOf(CloudVitals.Preset.AUTO)
        private set
    var idleMin by mutableIntStateOf(CloudVitals.IDLE_DEFAULT)
        private set
    var quality by mutableStateOf(CloudScreen.Quality.AUTO)
        private set
    var res by mutableStateOf(CloudScreen.Res.NATIVE)
        private set
    var replayCapMb by mutableIntStateOf(40)
    /** v0.2.15: live video when the proxy offers it (default on). */
    var live by mutableStateOf(true)
        private set
    private fun loadPrefs() {
        if (loaded) return
        loaded = true
        val s = SaqrApp.instance.settings
        inputMode = CloudInput.Mode.of(s.cloudWindowInput)
        preset = CloudVitals.Preset.of(s.cloudWindowPreset)
        idleMin = s.cloudWindowIdleMin
        quality = CloudScreen.Quality.of(s.cloudWindowQuality)
        res = CloudScreen.Res.of(s.cloudWindowRes)
        replayCapMb = s.cloudReplayCapMb
        live = s.cloudWindowLive
    }
    fun chooseLive(on: Boolean) { live = on; SaqrApp.instance.settings.cloudWindowLive = on; feeds.values.forEach { it.liveUrl = null } }
    fun chooseQuality(q: CloudScreen.Quality) { quality = q; SaqrApp.instance.settings.cloudWindowQuality = q.id }
    fun chooseRes(r: CloudScreen.Res) { res = r; SaqrApp.instance.settings.cloudWindowRes = r.id; feeds.values.forEach { it.resWanted = null } }
    /** A new cap applies from the next picture kept (the store trims to it then). */
    fun chooseReplayCap(mb: Int) { replayCapMb = mb; SaqrApp.instance.settings.cloudReplayCapMb = mb; replayStore = null }
    private var replayStore: CloudReplay? = null
    internal fun replayStore(): CloudReplay = replayStore ?: CloudReplay(java.io.File(SaqrApp.instance.filesDir, "cloud-replay"), replayCapMb * 1024L * 1024L).also { replayStore = it }
    fun chooseInput(m: CloudInput.Mode) { inputMode = m; SaqrApp.instance.settings.cloudWindowInput = m.id }
    fun choosePreset(p: CloudVitals.Preset) { preset = p; SaqrApp.instance.settings.cloudWindowPreset = p.id }
    fun chooseIdle(min: Int) { idleMin = min; SaqrApp.instance.settings.cloudWindowIdleMin = min }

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
        val app = SaqrApp.instance
        var unchanged = 0
        f.watchSince = System.currentTimeMillis()
        while (kotlin.coroutines.coroutineContext.isActive) {
            val now = System.currentTimeMillis()
            // picture-in-picture is visible though the process is no longer "foreground"
            val visible = foreground() || AppNav.pip
            val v = hub.view(f.resource)
            val open = v != null && v.status != CloudHub.Status.CLOSED
            if (v != null) {
                val agentAt = maxOf(v.mark?.takeIf { it.by != CloudHub.USER }?.at ?: 0L,
                    if (v.running && v.controllerKind == CloudControl.Kind.AGENT) now else 0L)
                if (agentAt > f.lastAgent) f.lastAgent = agentAt
            }
            // idle guard: Saqr acting again wakes the picture; nobody acting for N minutes pauses it
            if (f.paused && f.lastAgent > f.pausedAt) f.paused = false
            if (!f.paused && open && CloudVitals.idle(now, maxOf(f.lastAction, f.watchSince), f.lastAgent, v?.running == true, idleMin)) {
                f.paused = true; f.pausedAt = now
            }
            if (!open) { f.caps = null; f.capsTriedAt = 0; f.frozen = false; f.resWanted = null }
            // v0.2.14: the idle pause really stops the desktop's processes (state kept) and starts them on resume
            if (open && f.paused != f.frozen && (f.caps != null || !f.paused) && (!f.paused || now - f.freezeFailedAt > 60_000)) {
                val want = f.paused
                val ok = withContext(Dispatchers.IO) { runCatching { hub.pause(f.resource, want) }.getOrDefault(false) }
                if (ok) f.frozen = want else if (want) f.freezeFailedAt = now else f.frozen = false
            }
            // v0.2.14: what the machine can do, read once its desktop runs (retried each minute when the helper could not run)
            if (open && visible && (f.caps == null && now - f.capsTriedAt > 60_000 || f.caps?.w == 0 && f.bitmap != null && now - f.capsTriedAt > 10_000)) {
                f.capsTriedAt = now
                f.caps = withContext(Dispatchers.IO) { runCatching { hub.caps(f.resource) }.getOrNull() }
                f.caps?.takeIf { it.w > 0 }?.let { f.screenW = it.w; f.screenH = it.h; f.frozen = it.frozen }
            }
            // v0.2.14: the desktop size follows the chosen preset while you drive
            if (open && v?.userHasControl == true && f.caps?.resolution == true && !f.paused) {
                val c = f.caps!!
                val dm = ctx.resources.displayMetrics
                val want = CloudScreen.target(res, dm.widthPixels, dm.heightPixels, c.maxW, c.maxH, hostOf(f.resource) == WindowHost.FULL)
                if (want != f.resWanted && CloudScreen.needsChange(CloudScreen.Size(f.screenW, f.screenH), want)) {
                    f.resWanted = want
                    val got = withContext(Dispatchers.IO) { runCatching { hub.userResolution(f.resource, want.w, want.h) }.getOrNull() }
                    if (got != null) { f.screenW = got.first; f.screenH = got.second; f.cursor = got.first / 2f to got.second / 2f }
                } else if (want != f.resWanted) f.resWanted = want
            }
            // v0.2.14: true latency, phone → machine (and → proxy), every 20 s while the window shows
            if (visible && open && !f.paused && now - f.pingAt > CloudVitals.PING_EVERY_MS) {
                f.pingAt = now
                val (px, mx) = withContext(Dispatchers.IO) { runCatching { hub.ping(f.resource) }.getOrDefault(null to null) }
                f.proxyMs = px; f.machineMs = mx
            }
            if (f.usedSec < 0 || now - f.usageReadAt > 30_000) {
                f.usageReadAt = now
                f.usedSec = withContext(Dispatchers.IO) {
                    runCatching { com.ctodrs.saqrcode.services.cloud.CloudLedger(java.io.File(app.filesDir, "usage/cloud_usage.json")).usedSecondsToday() }.getOrDefault(0L)
                }
            }
            // v0.2.15: live video replaces frames while a live view shows it; keep its link fresh
            val liveNow = open && visible && f.liveWanted()
            if (!liveNow && !open) f.liveUrl = null
            if (liveNow) {
                val ctl = v?.userHasControl == true
                if (com.ctodrs.saqrcode.services.cloud.CloudLive.needsLink(f.liveUrl, f.liveAt, now, ctl, f.liveControl) && now - f.liveFailedAt > 30_000) {
                    val u = withContext(Dispatchers.IO) { runCatching { hub.liveUrl(f.resource, ctl) }.getOrNull() }
                    if (u != null) { f.liveUrl = u; f.liveAt = now; f.liveControl = ctl } else f.liveFailedAt = now
                }
            }
            if (visible && open && !f.paused && !(liveNow && f.liveUrl != null && f.liveViews > 0)) {
                val t0 = SystemClock.elapsedRealtime()
                val spec = CloudScreen.spec(quality, f.quality, f.viewPx, f.caps?.webp == true, f.screenW)
                val got = withContext(Dispatchers.IO) { runCatching { hub.frameAs(f.resource, spec) }.getOrNull() }
                val bytes = got?.bytes
                val rt = SystemClock.elapsedRealtime() - t0
                if (got != null) {
                    if (got.screenW > 0 && (got.screenW != f.screenW || got.screenH != f.screenH)) { f.screenW = got.screenW; f.screenH = got.screenH }
                    f.frameNote = "${got.format.uppercase()} ${if (got.format == "png") "" else got.quality.toString() + " "}· ${got.w}×${got.h} · ${CloudTransfer.human(got.bytes.size.toLong())}"
                }
                // a quick empty answer is "no desktop yet" (the link worked); only a long silence counts as a failure
                if (bytes != null || rt < 15_000) f.link.ok(rt) else f.link.fail()
                f.linkMs = f.link.ms; f.quality = f.link.quality
                if (bytes != null) {
                    val caption = v?.mark?.label?.takeIf { it.isNotBlank() } ?: v?.command.orEmpty()
                    if (f.strip.add(System.currentTimeMillis(), bytes, caption)) {
                        val bmp = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
                        if (bmp != null) { f.bitmap = bmp; f.stripVersion++ }
                        unchanged = 0
                        // v0.2.14 session replay: every changed picture with Saqr's step, kept on the phone under a cap
                        if (replayCapMb > 0) withContext(Dispatchers.IO) {
                            runCatching {
                                replayStore().add(f.resource, v.openedAt, System.currentTimeMillis(), bytes, caption, f.screenW, f.screenH, got?.format ?: "png")
                            }
                        }
                    } else unchanged++
                    f.frameAt = System.currentTimeMillis(); f.missing = false
                } else { f.missing = true; unchanged++ }
            }
            val base = CloudWindow.Pace.next(visible, v?.running == true, System.currentTimeMillis() - f.lastAction, unchanged) ?: 5_000L
            val wait = if (f.paused) 5_000L else if (liveNow && f.liveViews > 0) 5_000L else CloudVitals.pace(base, preset, f.quality, f.linkMs)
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

/** Sends one desktop action as the user (queued in order), then asks for a fresh frame. */
internal fun act(feed: WindowFeed, action: String, args: JSONObject = JSONObject(), onResult: (String) -> Unit = {}) {
    feed.poke()
    LiveWindows.scope.launch {
        val r = feed.sendLock.withLock { withContext(Dispatchers.IO) { AgentRuntime.cloudHub.userDesktop(feed.resource, action, args) } }
        feed.poke()
        onResult(r)
    }
}

internal fun sendKey(feed: WindowFeed, k: String) = act(feed, "key", JSONObject().put("key", k))
internal fun sendText(feed: WindowFeed, t: String) = act(feed, "type", JSONObject().put("text", t.take(500)))

/** v0.2.14: real pointer ops (buttons, wheel, a drag's steps), queued in order with clicks and keys. */
internal fun pointer(feed: WindowFeed, ops: List<CloudPointer.Op>) {
    if (ops.isEmpty()) return
    feed.poke()
    LiveWindows.scope.launch { feed.sendLock.withLock { withContext(Dispatchers.IO) { AgentRuntime.cloudHub.userPointer(feed.resource, ops) } }; feed.poke() }
}

/** v0.2.14: move the real cursor; while one move is on its way only the newest point waits (no growing queue). */
internal fun hover(feed: WindowFeed, x: Int, y: Int) {
    val first = feed.moves.offer(CloudPointer.Op.Move(x, y)) ?: return
    LiveWindows.scope.launch {
        var m: CloudPointer.Op.Move? = first
        while (m != null) {
            val send = m
            feed.sendLock.withLock { withContext(Dispatchers.IO) { runCatching { AgentRuntime.cloudHub.userPointer(feed.resource, listOf(send)) } } }
            m = feed.moves.done()
        }
    }
}

/** Takes the wheel if needed and starts the machine's desktop. */
internal fun startDesktop(v: CloudHub.View, feed: WindowFeed) {
    if (!v.userHasControl) AgentRuntime.cloudHub.userTake(v.resource)
    act(feed, "start")
}

internal fun pasteFromPhone(ctx: Context, feed: WindowFeed) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
    if (clip.isNotBlank()) sendText(feed, clip)
}

/** Which surface hosts a machine's dialogs and keyboard sheet, so only one shows them. */
internal enum class WindowHost { CARD, POPUP, FULL }

internal fun hostOf(resource: String): WindowHost = when {
    AppNav.windowFull == resource && !AppNav.pip -> WindowHost.FULL
    AppNav.windowFloat == resource -> WindowHost.POPUP
    else -> WindowHost.CARD
}

/** The keyboard sheet and «عين الصقر»'s question dialog, shown by the one surface that hosts them. */
@Composable
internal fun WindowDialogs(v: CloudHub.View, feed: WindowFeed, here: WindowHost) {
    if (hostOf(v.resource) != here) return
    val ctx = LocalContext.current
    if (feed.keyboard) {
        if (v.userHasControl) CloudKeyboardSheet(
            feed.mods, { feed.mods = it }, { k -> sendKey(feed, k) }, { t -> sendText(feed, t) }, { pasteFromPhone(ctx, feed) },
            onDismiss = { feed.keyboard = false },
        ) else LaunchedEffect(Unit) { feed.keyboard = false }
    }
    feed.region?.let { r -> EyeAskDialog(v, feed, r) }
    if (feed.filesOpen) FilesSheet(v, feed)
}

internal val CloudHub.View.title: String
    @Composable get() = if (resource == MyComputer.NAME) stringResource(R.string.my_computer) else resource.ifBlank { stringResource(R.string.window_title) }

/** What the window is doing, in one short line. */
@Composable
internal fun modeLabel(v: CloudHub.View): String = when {
    v.userHasControl -> stringResource(if (LiveWindows.inputMode == CloudInput.Mode.TRACKPAD) R.string.cw_you_drive_pad else R.string.window_you_drive)
    v.controller.isNotBlank() -> stringResource(R.string.window_saqr_drives)
    else -> stringResource(R.string.window_watching)
}

/** The card in «كمبيوتر صقر»: one per open machine. */
@Composable
fun CloudWindowCards() {
    val views by AgentRuntime.cloudHub.views.collectAsState()
    val open = views.values.filter { it.status != CloudHub.Status.CLOSED }.sortedBy { it.resource != MyComputer.NAME }
    // v0.2.11: your own computer can be opened from here, without asking an agent first
    if (open.none { it.resource == MyComputer.NAME }) MyComputerStart()
    open.forEach { v -> CloudWindowCard(v) }
}

@Composable
private fun CloudWindowCard(v: CloudHub.View) {
    val ctx = LocalContext.current
    val feed = rememberWindowFeed(v.resource)
    val popped = AppNav.windowFloat == v.resource
    var fill by remember(v.resource) { mutableStateOf(false) }
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    // v0.2.13: the picture takes the card's full width; the card keeps only a hairline of padding
    SaqrCard(padding = PaddingValues(6.dp)) {
        Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            WindowHeader(v, feed, Modifier.padding(start = Sp.sm, end = Sp.xs, top = Sp.xs))
            UsageBanner(feed)
            NeedsYouBanner(v)
            if (popped) PoppedPlaceholder()
            else BoxWithConstraints(Modifier.fillMaxWidth()) {
                val h = if (fill) maxOf(maxWidth * 0.75f, screenH * 0.62f) else maxWidth * 0.75f
                DesktopView(v, feed, Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(12.dp)), fill = fill, onFill = { fill = it })
            }
            Column(Modifier.padding(horizontal = Sp.xs, vertical = Sp.xs), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                ActivityLine(v)
                EyeAnswer(feed)
                ExtrasBar(v, feed)
                if (v.userHasControl && !popped) CloudKeyboard(feed.mods, { feed.mods = it }, { k -> sendKey(feed, k) }, { t -> sendText(feed, t) }, { pasteFromPhone(ctx, feed) })
                Filmstrip(feed)
                MachinePanel(v, feed)
            }
        }
    }
    WindowDialogs(v, feed, WindowHost.CARD)
}

/** While the machine shows in the popup window, the card keeps a slim note with «أعدها للبطاقة». */
@Composable
private fun PoppedPlaceholder() {
    val c = Saqr.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2)
            .border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(horizontal = Sp.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(Lucide.PictureInPicture2, size = 20.dp, tint = c.accentText)
        Spacer(Modifier.width(Sp.sm))
        Text(stringResource(R.string.cw_popout), style = Saqr.type.bodySmall, color = c.text2, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        SaqrButton(stringResource(R.string.cw_dock), { AppNav.closePopup(dismiss = true) }, variant = ButtonVariant.Secondary, icon = Lucide.Minimize2)
    }
}

/**
 * v0.2.13 header: row 1 = status dot, the full title and a one-line mode label, the link chip, pop out and ⋮;
 * row 2 = take / give back (wide), touch ↔ trackpad and full screen. Every target is at least 48dp; nothing overlaps.
 */
@Composable
internal fun WindowHeader(v: CloudHub.View, feed: WindowFeed, modifier: Modifier = Modifier, onClose: (() -> Unit)? = null, inFull: Boolean = false) {
    val c = Saqr.colors
    val haptics = rememberSaqrHaptics()
    val popped = AppNav.windowFloat == v.resource
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Sp.xs)) {
            StatusDot(v, feed)
            Column(Modifier.weight(1f)) {
                Text(v.title, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(modeLabel(v), style = Saqr.type.caption, color = if (v.userHasControl) c.accentText else c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            CloudLinkChip(feed.chipQuality, feed.chipMs, proxyMs = feed.proxyMs)
            if (!inFull) SaqrIconButton(
                if (popped) Lucide.Minimize2 else Lucide.PictureInPicture2, stringResource(if (popped) R.string.cw_dock else R.string.cw_popout),
                { if (popped) AppNav.closePopup(dismiss = true) else AppNav.popOut(v.resource) }, variant = IconButtonVariant.Header, active = popped,
            )
            WindowMenu(v, feed)
            if (onClose != null) SaqrIconButton(Lucide.X, stringResource(R.string.window_close), onClose, variant = IconButtonVariant.Header)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Sp.xs)) {
            SaqrButton(
                stringResource(if (v.userHasControl) R.string.window_hand_back else R.string.window_take),
                {
                    haptics.perform(HapticKind.CONFIRM)
                    if (v.userHasControl) AgentRuntime.cloudHub.userHandBack(v.resource) else AgentRuntime.cloudHub.userTake(v.resource)
                    feed.poke()
                },
                Modifier.weight(1f),
                icon = if (v.userHasControl) Lucide.Bot else Lucide.Hand,
                variant = if (v.userHasControl) ButtonVariant.Secondary else ButtonVariant.Primary,
            )
            InputModeButton()
            if (!inFull) SaqrIconButton(Lucide.Maximize2, stringResource(R.string.cw_full), { AppNav.windowFull = v.resource }, variant = IconButtonVariant.Header)
        }
    }
}

@Composable
internal fun InputModeButton() {
    val pad = LiveWindows.inputMode == CloudInput.Mode.TRACKPAD
    SaqrIconButton(
        if (pad) Lucide.MousePointer2 else Lucide.Hand,
        stringResource(if (pad) R.string.cw_mode_pad else R.string.cw_mode_touch),
        { LiveWindows.chooseInput(if (pad) CloudInput.Mode.TOUCH else CloudInput.Mode.TRACKPAD) },
        variant = IconButtonVariant.Header, active = pad,
    )
}

/** Green = idle, accent pulse = a command runs, amber pulse = Saqr needs you, grey = paused. */
@Composable
internal fun StatusDot(v: CloudHub.View, feed: WindowFeed, size: androidx.compose.ui.unit.Dp = 10.dp) {
    val c = Saqr.colors
    val need = v.needsYou.isNotBlank() && !v.userHasControl
    val color = when { need -> c.warning; feed.paused -> c.text3; v.running -> c.accent; else -> c.success }
    val t = rememberInfiniteTransition(label = "cwDot")
    val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "cwDotA")
    Box(Modifier.size(size).clip(CircleShape).background(color.copy(alpha = if (need || v.running) a else 1f)))
}

/** ⋮: the less-used choices — refresh rate, pause when idle, start or turn off the machine, and how input works. */
@Composable
internal fun WindowMenu(v: CloudHub.View, feed: WindowFeed) {
    val c = Saqr.colors
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    Box {
        SaqrIconButton(Lucide.EllipsisVertical, stringResource(R.string.cw_more), { open = true }, variant = IconButtonVariant.Header)
        DropdownMenu(open, { open = false }, Modifier.background(c.surface2)) {
            MenuHeader(R.string.cw_preset_title)
            CloudVitals.Preset.entries.forEach { p ->
                MenuChoice(stringResource(presetLabel(p)), LiveWindows.preset == p) { LiveWindows.choosePreset(p) }
            }
            Text(stringResource(R.string.cw_preset_note), style = Saqr.type.micro, color = c.text3, modifier = Modifier.padding(horizontal = Sp.lg).width(240.dp))
            MenuHeader(R.string.cw_idle_choice)
            Row(Modifier.padding(horizontal = Sp.md), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CloudVitals.IDLE_CHOICES.forEach { m ->
                    val on = LiveWindows.idleMin == m
                    Box(
                        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(if (on) c.accentSoft else c.surface1)
                            .border(1.dp, if (on) c.accent else c.border, RoundedCornerShape(50))
                            .clickable { LiveWindows.chooseIdle(m) }.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(if (m == 0) stringResource(R.string.cw_idle_off) else "$m", style = Saqr.type.caption, color = if (on) c.accentText else c.text1) }
                }
            }
            Spacer(Modifier.height(Sp.xs))
            // v0.2.14: picture quality and desktop size, real on a machine with the helper
            val caps = feed.caps
            // v0.2.15: live video (real-time picture and touch) or picture frames
            if (com.ctodrs.saqrcode.services.cloud.CloudLive.supported(caps?.proxyRoutes ?: emptySet())) {
                MenuHeader(R.string.cw_live_title)
                MenuChoice(stringResource(R.string.cw_live_on), LiveWindows.live) { LiveWindows.chooseLive(true) }
                MenuChoice(stringResource(R.string.cw_live_off), !LiveWindows.live) { LiveWindows.chooseLive(false) }
                Spacer(Modifier.height(Sp.xs))
            }
            if (!feed.liveWanted()) {
            MenuHeader(R.string.cw_quality_title)
            if (caps?.realFrames == true) {
                CloudScreen.Quality.entries.forEach { q ->
                    MenuChoice(stringResource(qualityLabel(q)), LiveWindows.quality == q) { LiveWindows.chooseQuality(q) }
                }
                if (feed.frameNote.isNotBlank()) Text(feed.frameNote, style = Saqr.type.micro, color = c.text3, modifier = Modifier.padding(horizontal = Sp.lg).width(240.dp))
            } else Text(stringResource(R.string.cw_quality_none), style = Saqr.type.micro, color = c.text3, modifier = Modifier.padding(horizontal = Sp.lg).width(240.dp))
            } // live video has no frame quality to choose
            MenuHeader(R.string.cw_res_title)
            if (caps?.resolution == true) {
                CloudScreen.Res.entries.forEach { r ->
                    MenuChoice(stringResource(resLabel(r)), LiveWindows.res == r) { LiveWindows.chooseRes(r); feed.poke() }
                }
                Text(stringResource(R.string.cw_res_note, "${feed.screenW}×${feed.screenH}", "${caps?.maxW}×${caps?.maxH}"), style = Saqr.type.micro, color = c.text3,
                    modifier = Modifier.padding(horizontal = Sp.lg).width(240.dp))
            } else Text(stringResource(R.string.cw_quality_none), style = Saqr.type.micro, color = c.text3, modifier = Modifier.padding(horizontal = Sp.lg).width(240.dp))
            DropdownMenuItem(
                text = { Text(stringResource(R.string.files_title), color = c.text1) },
                leadingIcon = { SIcon(Lucide.HardDrive, size = 16.dp, tint = c.text1) },
                onClick = { open = false; feed.filesOpen = true },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.replay_title), color = c.text1) },
                leadingIcon = { SIcon(Lucide.History, size = 16.dp, tint = c.text1) },
                onClick = { open = false; ReplayBus.open = true },
            )
            if (v.userHasControl && (feed.missing || feed.bitmap == null)) DropdownMenuItem(
                text = { Text(stringResource(R.string.window_start), color = c.text1) },
                leadingIcon = { SIcon(Lucide.Play, size = 16.dp, tint = c.text1) },
                onClick = { open = false; startDesktop(v, feed) },
            )
            if (v.resource == MyComputer.NAME || !v.running) DropdownMenuItem(
                text = { Text(stringResource(if (v.resource == MyComputer.NAME) R.string.my_computer_off else R.string.cw_turn_off), color = c.danger) },
                leadingIcon = { SIcon(Lucide.Square, size = 16.dp, tint = c.danger) },
                onClick = { open = false; turnOff(scope, v.resource) },
            )
            if (v.resource == MyComputer.NAME && !v.running) DropdownMenuItem(
                text = { Text(stringResource(R.string.park_title), color = c.text1) },
                leadingIcon = { SIcon(Lucide.Save, size = 16.dp, tint = c.text1) },
                onClick = { open = false; parkNow(scope, feed) },
            )
            Text(
                stringResource(if (LiveWindows.inputMode == CloudInput.Mode.TRACKPAD) R.string.cw_mode_hint_pad else R.string.cw_mode_hint_touch),
                style = Saqr.type.micro, color = c.text3, modifier = Modifier.padding(horizontal = Sp.lg, vertical = Sp.sm).width(240.dp),
            )
        }
    }
}

@Composable
private fun MenuHeader(label: Int) = Text(
    stringResource(label), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = Saqr.colors.text3,
    modifier = Modifier.padding(horizontal = Sp.lg, vertical = Sp.xs),
)

@Composable
private fun MenuChoice(text: String, on: Boolean, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(text, color = if (on) Saqr.colors.accentText else Saqr.colors.text1) },
    trailingIcon = { if (on) SIcon(Lucide.Check, size = 16.dp, tint = Saqr.colors.accentText) },
    onClick = onClick,
)

internal fun qualityLabel(q: CloudScreen.Quality): Int = when (q) {
    CloudScreen.Quality.AUTO -> R.string.cw_quality_auto; CloudScreen.Quality.SHARP -> R.string.cw_quality_sharp
    CloudScreen.Quality.BALANCED -> R.string.cw_quality_balanced; CloudScreen.Quality.SAVER -> R.string.cw_quality_saver
    CloudScreen.Quality.ORIGINAL -> R.string.cw_quality_png
}

internal fun resLabel(r: CloudScreen.Res): Int = when (r) {
    CloudScreen.Res.AUTO -> R.string.cw_res_auto; CloudScreen.Res.NATIVE -> R.string.cw_res_native
    CloudScreen.Res.LANDSCAPE -> R.string.cw_res_landscape; CloudScreen.Res.PORTRAIT -> R.string.cw_res_portrait
}

/** v0.2.14: «أطفئ واحفظ الملفات» — files to the phone, then the machine turns off (MyComputer.park). */
internal fun parkNow(scope: CoroutineScope, feed: WindowFeed) {
    val t = TransferUi(SaqrApp.instance.getString(R.string.park_file), up = false)
    feed.transfer = t
    scope.launch {
        val r = withContext(Dispatchers.IO) { runCatching { MyComputer.park { p -> t.progress = p } }.getOrDefault("failed") }
        t.ok = r == "ok"
        t.result = if (r == "ok") "ok" else if (r.startsWith("too_big")) "too_big" else "other"
        if (r == "ok") {
            if (AppNav.windowFloat == MyComputer.NAME) AppNav.closePopup(dismiss = true)
            if (AppNav.windowFull == MyComputer.NAME) AppNav.windowFull = null
        }
    }
}

internal fun presetLabel(p: CloudVitals.Preset): Int = when (p) {
    CloudVitals.Preset.AUTO -> R.string.cw_preset_auto; CloudVitals.Preset.SMOOTH -> R.string.cw_preset_smooth
    CloudVitals.Preset.BALANCED -> R.string.cw_preset_balanced; CloudVitals.Preset.SAVER -> R.string.cw_preset_saver
}

/** Turns the machine off (the user's own computer, or a project machine with nothing running). */
internal fun turnOff(scope: CoroutineScope, resource: String) {
    if (AppNav.windowFloat == resource) AppNav.closePopup(dismiss = true)
    if (AppNav.windowFull == resource) AppNav.windowFull = null
    scope.launch { withContext(Dispatchers.IO) { AgentRuntime.cloudHub.close(resource, "user") } }
}

/** v0.2.13: amber at 80 % of today's cloud minutes, red when they are used up. */
@Composable
internal fun UsageBanner(feed: WindowFeed) {
    if (feed.usedSec < 0) return
    val u = feed.usage()
    if (u.level == CloudVitals.Level.OK) return
    val c = Saqr.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.warningBg).border(1.dp, c.warningBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = Sp.sm, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(Lucide.Timer, size = 16.dp, tint = if (u.level == CloudVitals.Level.OUT) c.danger else c.warning)
        Spacer(Modifier.width(8.dp))
        Text(
            if (u.level == CloudVitals.Level.OUT) stringResource(R.string.cw_usage_out) else stringResource(R.string.cw_usage_warn, (u.fraction * 100).toInt(), u.leftMin),
            style = Saqr.type.caption, color = c.text1, modifier = Modifier.weight(1f),
        )
    }
}

/** One line under the picture: the command you started (Saqr's own steps are captioned on the picture). */
@Composable
private fun ActivityLine(v: CloudHub.View) {
    val c = Saqr.colors
    if (!v.running || v.command.isBlank() || !v.userHasControl) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        SIcon(Lucide.Sparkles, size = 13.dp, tint = c.accentText)
        Spacer(Modifier.width(6.dp))
        Text(v.command, style = Saqr.type.caption, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Filmstrip → picture: which old frame each machine's window shows (null = live). */
internal object RewindBus { val pick = androidx.compose.runtime.mutableStateMapOf<String, CloudWindow.Frame?>() }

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

/** Immersive full screen (landscape); Back, ✕ or «اخرج من ملء الشاشة» returns to where it came from. */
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
        // immersive: the system bars hide and come back with a swipe
        val view = LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            val ctl = window?.let { WindowCompat.getInsetsController(it, view) }
            ctl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl?.hide(WindowInsetsCompat.Type.systemBars())
            onDispose { ctl?.show(WindowInsetsCompat.Type.systemBars()) }
        }
        val feed = rememberWindowFeed(resource)
        Row(Modifier.fillMaxSize().background(Color.Black).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DesktopView(v, feed, Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(10.dp)))
            Column(
                Modifier.width(280.dp).fillMaxSize().clip(RoundedCornerShape(14.dp)).background(c.bg).padding(Sp.sm)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Sp.sm),
            ) {
                WindowHeader(v, feed, onClose = close, inFull = true)
                UsageBanner(feed)
                NeedsYouBanner(v)
                ActivityLine(v)
                EyeAnswer(feed)
                ExtrasBar(v, feed)
                if (v.userHasControl) CloudKeyboard(feed.mods, { feed.mods = it }, { k -> sendKey(feed, k) }, { t -> sendText(feed, t) }, { pasteFromPhone(ctx, feed) })
                Filmstrip(feed)
                SaqrButton(stringResource(R.string.cw_exit_full), close, Modifier.fillMaxWidth(), icon = Lucide.Minimize2, variant = ButtonVariant.Secondary)
            }
        }
        WindowDialogs(v, feed, WindowHost.FULL)
    }
}

// ====================================================================== v0.2.10 extras

/** Saqr reached something only you should do (sign-in, code, captcha, a decision). */
@Composable
internal fun NeedsYouBanner(v: CloudHub.View) {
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
internal fun ExtrasBar(v: CloudHub.View, feed: WindowFeed) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var dock by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(note) { if (note != null) { delay(2500); note = null } }
    val needWheel = stringResource(R.string.window_take_hint)
    val voice = rememberCloudVoice(v, feed) { note = it }
    val sent = stringResource(R.string.extras_done)
    val noClip = stringResource(R.string.clip_empty)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { ToolChip(Lucide.ScanEye, R.string.eye_title, active = feed.askMode) { feed.askMode = !feed.askMode; feed.region = null } }
            item {
                ToolChip(Lucide.Mic, R.string.voice_title) { voice() }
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
            item { ToolChip(Lucide.HardDrive, R.string.files_title, active = feed.filesOpen) { feed.filesOpen = true } }
            item { ToolChip(Lucide.History, R.string.replay_title) { ReplayBus.open = true } }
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
        // v0.2.14: a file transfer keeps its line here while it runs (and shows how it ended)
        feed.transfer?.let { TransferLine(it) }
    }
}

@Composable
private fun ToolChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, active: Boolean = false, onClick: () -> Unit) {
    val c = Saqr.colors
    Row(
        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(if (active) c.accentSoft else c.surface2)
            .border(1.dp, if (active) c.accent.copy(alpha = 0.6f) else c.border, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(icon, size = 14.dp, tint = if (active) c.accentText else c.text1)
        Spacer(Modifier.width(5.dp))
        Text(stringResource(label), style = Saqr.type.caption, color = if (active) c.accentText else c.text1, maxLines = 1)
    }
}

@Composable
internal fun EyeAskDialog(v: CloudHub.View, feed: WindowFeed, r: IntArray) {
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
internal fun EyeAnswer(feed: WindowFeed) {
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
    val used = feed.usedSec.coerceAtLeast(0)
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
            // v0.2.14: files kept from «أطفئ واحفظ الملفات» go back on the next start; past sessions can be replayed
            if (remember { com.ctodrs.saqrcode.service.MyComputer.parked().exists() }) Text(stringResource(R.string.park_restore_note), style = Saqr.type.caption, color = c.accentText)
            Text(
                stringResource(R.string.replay_title), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.accentText,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { ReplayBus.open = true }.padding(horizontal = 4.dp, vertical = 10.dp),
            )
            err?.let { Text(it, style = Saqr.type.caption, color = c.danger) }
        }
    }
}


/**
 * Voice over the screen (v0.2.10), shared by the tools row and the popup's menu: a key or text goes to the machine
 * while you drive; anything else becomes an instruction for the project's Saqr.
 */
@Composable
internal fun rememberCloudVoice(v: CloudHub.View, feed: WindowFeed, onNote: (String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val needWheel = stringResource(R.string.window_take_hint)
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val said = res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return@rememberLauncherForActivityResult
        when (val cmd = CloudExtras.voice(said)) {
            is CloudExtras.Voice.Key -> if (v.userHasControl) sendKey(feed, cmd.key) else onNote(needWheel)
            is CloudExtras.Voice.Type -> if (v.userHasControl) sendText(feed, cmd.text) else onNote(needWheel)
            is CloudExtras.Voice.Ask -> {
                AppNav.queuePrompt(v.resource, CloudExtras.voicePrompt(cmd.text))
                AppNav.windowFull = null
                AppNav.popOut(v.resource)
                AppNav.go("project:" + v.resource)
            }
            null -> {}
        }
    }
    return {
        val i = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, AgentRuntime.lang())
        runCatching { launcher.launch(i) }.onFailure { onNote(ctx.getString(R.string.voice_missing)) }
    }
}

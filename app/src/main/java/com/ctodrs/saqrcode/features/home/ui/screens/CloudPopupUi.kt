package com.ctodrs.saqrcode.features.home.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.cloud.CloudControl
import com.ctodrs.saqrcode.core.agent.cloud.CloudHub
import com.ctodrs.saqrcode.core.agent.cloud.CloudPopup
import com.ctodrs.saqrcode.designsystem.components.buttons.IconButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrIconButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.HapticKind
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics
import com.ctodrs.saqrcode.features.home.ui.components.CloudTimeChip
import com.ctodrs.saqrcode.navigation.AppNav
import com.ctodrs.saqrcode.service.AgentRuntime

/*
 * v0.2.13 · the cloud computer's popup window («نافذة منبثقة») over every tab of the app.
 *  - a floating window with the live desktop and a compact control bar; drag it by the bar, resize it from the grip
 *    on its inner bottom corner (the 4:3 picture is kept), drop it and it snaps to the nearer side and to a corner
 *    near the top or bottom (CloudPopup); its place and size are remembered across launches and rotations;
 *  - «—» shrinks it to a bubble with a live thumbnail and a status dot (amber pulse when Saqr needs you), tap to
 *    grow it back; «⤢» goes immersive full screen and back; «✕» closes it for this session;
 *  - it opens by itself when Saqr starts driving the machine while you are on another tab, or when Saqr needs you
 *    (a bubble pulses instead), never after you closed it this session (CloudPopup.decide);
 *  - the bar: take / give back, the keyboard sheet, minutes left today, ⋮ (eye, voice, input mode, full screen,
 *    back to the card), minimize, close. Android picture-in-picture shows the same picture (CloudPipView).
 */

/** The popup host (SaqrNavHost draws it over every screen). */
@Composable
fun CloudPopupWindow(resource: String) {
    val v = AgentRuntime.cloudHub.views.collectAsState().value[resource]
    if (v == null || v.status == CloudHub.Status.CLOSED) { LaunchedEffect(Unit) { AppNav.closePopup(dismiss = false) }; return }
    val feed = rememberWindowFeed(resource)
    val settings = SaqrApp.instance.settings
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
        val areaW = maxWidth.value; val areaH = maxHeight.value
        var geom by remember(areaW, areaH) {
            mutableStateOf(CloudPopup.decode(settings.cloudWindowPlace)?.let { CloudPopup.geom(it, areaW, areaH) } ?: CloudPopup.initial(areaW, areaH, rtl))
        }
        fun save() { settings.cloudWindowPlace = CloudPopup.encode(CloudPopup.placement(geom, areaW, areaH, AppNav.windowMode)) }
        LaunchedEffect(AppNav.windowMode) { save() }
        val toDp = { px: Float -> px / density.density }
        if (AppNav.windowMode == CloudPopup.Mode.BUBBLE) {
            Bubble(v, feed, geom, areaW, areaH,
                onMove = { dx, dy -> geom = CloudPopup.drag(geom, toDp(dx), toDp(dy), areaW, areaH) },
                onDrop = { geom = CloudPopup.snap(geom, areaW, areaH); save() })
        } else {
            MiniWindow(v, feed, geom,
                onMove = { dx, dy -> geom = CloudPopup.drag(geom, toDp(dx), toDp(dy), areaW, areaH) },
                onResize = { dx, dy, right -> geom = CloudPopup.resize(geom, toDp(dx), toDp(dy), right, areaW, areaH) },
                onDrop = { geom = CloudPopup.snap(geom, areaW, areaH); save() },
                onRight = geom.x + geom.w / 2 > areaW / 2)
        }
    }
    WindowDialogs(v, feed, WindowHost.POPUP)
}

@Composable
private fun MiniWindow(
    v: CloudHub.View, feed: WindowFeed, g: CloudPopup.Geom,
    onMove: (Float, Float) -> Unit, onResize: (Float, Float, Boolean) -> Unit, onDrop: () -> Unit, onRight: Boolean,
) {
    val c = Saqr.colors
    val need = v.needsYou.isNotBlank() && !v.userHasControl
    val shape = RoundedCornerShape(18.dp)
    val t = rememberInfiniteTransition(label = "popupNeed")
    val glow by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "popupNeedA")
    Column(
        Modifier.absoluteOffset(g.x.dp, g.y.dp).width(g.w.dp).height(g.h.dp)
            .shadow(18.dp, shape, ambientColor = c.accent.copy(alpha = 0.3f), spotColor = c.accent.copy(alpha = 0.3f))
            .clip(shape).background(c.surface1)
            .border(if (need) 2.dp else 1.dp, if (need) c.warning.copy(alpha = glow) else c.accent.copy(alpha = 0.5f), shape),
    ) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            DesktopView(v, feed, Modifier.fillMaxSize(), compact = true)
            if (need) NeedsYouPill(v, Modifier.align(Alignment.TopCenter).padding(top = 34.dp))
            // resize grip on the inner bottom corner (away from the screen edge the window sits on)
            val grip = stringResource(R.string.cw_resize)
            Box(
                Modifier.align(if (onRight) AbsoluteAlignment.BottomLeft else AbsoluteAlignment.BottomRight).size(36.dp)
                    .semantics { contentDescription = grip }
                    .pointerInput(onRight) {
                        detectDragGestures(onDragEnd = onDrop, onDragCancel = onDrop) { ch, d -> ch.consume(); onResize(d.x, d.y, !onRight) }
                    },
                contentAlignment = if (onRight) AbsoluteAlignment.BottomLeft else AbsoluteAlignment.BottomRight,
            ) {
                androidx.compose.foundation.Canvas(Modifier.padding(6.dp).size(14.dp)) {
                    val s = size.width
                    val l = if (onRight) 0f else s
                    for (i in 1..3) {
                        val k = s * i / 3f
                        drawLine(Color.White.copy(alpha = 0.7f), androidx.compose.ui.geometry.Offset(l, s - k), androidx.compose.ui.geometry.Offset(if (onRight) k else s - k, s), 1.5.dp.toPx())
                    }
                }
            }
        }
        PopupBar(v, feed, Modifier.fillMaxWidth().height(CloudPopup.BAR_H.dp)
            .pointerInput(Unit) { detectDragGestures(onDragEnd = onDrop, onDragCancel = onDrop) { ch, d -> ch.consume(); onMove(d.x, d.y) } })
    }
}

/** The compact control bar; it is also the handle that drags the window. */
@Composable
private fun PopupBar(v: CloudHub.View, feed: WindowFeed, modifier: Modifier) {
    val c = Saqr.colors
    val haptics = rememberSaqrHaptics()
    var menu by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(note) { if (note != null) { kotlinx.coroutines.delay(2500); note = null } }
    val voice = rememberCloudVoice(v, feed) { note = it }
    BoxWithConstraints(modifier.background(c.surface2)) {
        // the bar never scrolls (it is the drag handle): narrow windows move the keyboard and the time into ⋮
        val wide = maxWidth >= 316.dp
        val roomy = maxWidth >= 264.dp
        Row(Modifier.fillMaxSize().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            SaqrIconButton(
                if (v.userHasControl) Lucide.Bot else Lucide.Hand,
                stringResource(if (v.userHasControl) R.string.window_hand_back else R.string.window_take),
                {
                    haptics.perform(HapticKind.CONFIRM)
                    if (v.userHasControl) AgentRuntime.cloudHub.userHandBack(v.resource) else AgentRuntime.cloudHub.userTake(v.resource)
                    feed.poke()
                },
                variant = IconButtonVariant.Header, active = !v.userHasControl,
            )
            if (v.userHasControl && roomy) SaqrIconButton(Lucide.Keyboard, stringResource(R.string.cw_keyboard), { feed.keyboard = !feed.keyboard },
                variant = IconButtonVariant.Ghost, active = feed.keyboard)
            if (wide && feed.usedSec >= 0) CloudTimeChip(feed.usage())
            Spacer(Modifier.weight(1f))
            Box {
                SaqrIconButton(Lucide.EllipsisVertical, stringResource(R.string.cw_more), { menu = true }, variant = IconButtonVariant.Ghost)
                DropdownMenu(menu, { menu = false }, Modifier.background(c.surface2)) {
                    if (feed.usedSec >= 0 && !wide) MenuRow(Lucide.Timer, stringResource(R.string.cw_left_min, feed.usage().leftMin)) { menu = false }
                    if (v.userHasControl && !roomy) MenuRow(Lucide.Keyboard, stringResource(R.string.cw_keyboard)) { menu = false; feed.keyboard = true }
                    MenuRow(Lucide.ScanEye, stringResource(R.string.eye_title)) { menu = false; feed.askMode = !feed.askMode; feed.region = null }
                    MenuRow(Lucide.Mic, stringResource(R.string.voice_title)) { menu = false; voice() }
                    val pad = LiveWindows.inputMode == com.ctodrs.saqrcode.core.agent.cloud.CloudInput.Mode.TRACKPAD
                    MenuRow(if (pad) Lucide.Hand else Lucide.MousePointer2, stringResource(if (pad) R.string.cw_mode_touch else R.string.cw_mode_pad)) {
                        menu = false
                        LiveWindows.chooseInput(if (pad) com.ctodrs.saqrcode.core.agent.cloud.CloudInput.Mode.TOUCH else com.ctodrs.saqrcode.core.agent.cloud.CloudInput.Mode.TRACKPAD)
                    }
                    MenuRow(Lucide.HardDrive, stringResource(R.string.files_title)) { menu = false; feed.filesOpen = true }
                    MenuRow(Lucide.History, stringResource(R.string.replay_title)) { menu = false; ReplayBus.open = true }
                    MenuRow(Lucide.Maximize2, stringResource(R.string.cw_full)) { menu = false; AppNav.windowFull = v.resource }
                    MenuRow(Lucide.Minimize2, stringResource(R.string.cw_dock)) {
                        menu = false; AppNav.closePopup(dismiss = true); AppNav.room = AppNav.ROOM_CLOSED; AppNav.tab = AppNav.TAB_COMPUTER
                    }
                }
            }
            SaqrIconButton(Lucide.Minus, stringResource(R.string.cw_minimize), { AppNav.windowMode = CloudPopup.Mode.BUBBLE }, variant = IconButtonVariant.Ghost)
            SaqrIconButton(Lucide.X, stringResource(R.string.window_close), { AppNav.closePopup(dismiss = true) }, variant = IconButtonVariant.Ghost)
        }
        note?.let {
            Text(it, style = Saqr.type.micro, color = c.accentText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.TopCenter).background(c.surface2).padding(horizontal = 8.dp))
        }
    }
}

@Composable
private fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(text, color = Saqr.colors.text1) },
    leadingIcon = { SIcon(icon, size = 16.dp, tint = Saqr.colors.text1) },
    onClick = onClick,
)

/** "Saqr needs you · take the wheel" on the popup's picture. */
@Composable
private fun NeedsYouPill(v: CloudHub.View, modifier: Modifier) {
    val c = Saqr.colors
    Row(
        modifier.clip(RoundedCornerShape(50)).background(c.warning).clickable { AgentRuntime.cloudHub.userTake(v.resource) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(Lucide.Bell, size = 14.dp, tint = Color.Black)
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.cw_needs_you) + " · " + stringResource(R.string.window_take),
            style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = Color.Black, maxLines = 1)
    }
}

/** The minimized window: a live thumbnail in a circle with a status dot; tap to grow, drag to move. */
@Composable
private fun Bubble(
    v: CloudHub.View, feed: WindowFeed, g: CloudPopup.Geom, areaW: Float, areaH: Float,
    onMove: (Float, Float) -> Unit, onDrop: () -> Unit,
) {
    val c = Saqr.colors
    val (x, y) = CloudPopup.bubbleAt(g, areaW, areaH)
    val need = v.needsYou.isNotBlank() && !v.userHasControl
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(AppNav.windowPulse) { if (AppNav.windowPulse > 0) repeat(3) { pulse.animateTo(1.18f, tween(180)); pulse.animateTo(1f, tween(220)) } }
    val t = rememberInfiniteTransition(label = "bubble")
    val halo by t.animateFloat(1f, 1.6f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "bubbleHalo")
    val fade by t.animateFloat(0.6f, 0f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "bubbleFade")
    val ring = if (need) c.warning else c.accent
    val expand = stringResource(R.string.cw_expand)
    Box(Modifier.absoluteOffset(x.dp, y.dp).size(CloudPopup.BUBBLE.dp), contentAlignment = Alignment.Center) {
        if (need || v.running) Box(Modifier.size(CloudPopup.BUBBLE.dp).graphicsLayer { scaleX = halo; scaleY = halo; alpha = fade }.clip(CircleShape).background(ring))
        Box(
            Modifier.size(CloudPopup.BUBBLE.dp).graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
                .shadow(12.dp, CircleShape).clip(CircleShape).background(Color.Black).border(2.dp, ring, CircleShape)
                .semantics { contentDescription = expand }
                .pointerInput(Unit) { detectDragGestures(onDragEnd = onDrop, onDragCancel = onDrop) { ch, d -> ch.consume(); onMove(d.x, d.y) } }
                .clickable { AppNav.windowMode = CloudPopup.Mode.MINI },
            contentAlignment = Alignment.Center,
        ) {
            val bmp = feed.bitmap
            if (bmp != null) Image(bmp, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.85f })
            else SIcon(Lucide.Cpu, size = 24.dp, tint = c.accentText)
        }
        Box(Modifier.align(Alignment.TopEnd).size(16.dp).clip(CircleShape).background(c.surface1), contentAlignment = Alignment.Center) {
            StatusDot(v, feed, 10.dp)
        }
    }
}

/**
 * Opens the popup by itself when Saqr starts driving a machine or needs you (CloudPopup.decide). Lives in SaqrNavHost;
 * [onComputerTab] = the «كمبيوتر صقر» tab is on screen (its card already shows the machine).
 */
@Composable
fun CloudAutoOpen(onComputerTab: () -> Boolean) {
    LaunchedEffect(Unit) {
        val prev = HashMap<String, Pair<Boolean, Boolean>>()
        AgentRuntime.cloudHub.views.collect { map ->
            map.values.forEach { v ->
                val open = v.status != CloudHub.Status.CLOSED
                val agent = open && v.controllerKind == CloudControl.Kind.AGENT
                val need = open && v.needsYou.isNotBlank() && !v.userHasControl
                val (wasAgent, hadNeed) = prev[v.resource] ?: (false to false)
                prev[v.resource] = agent to need
                val shown = when {
                    AppNav.windowFull != null -> CloudPopup.Mode.FULL
                    AppNav.windowFloat == v.resource -> AppNav.windowMode
                    AppNav.windowFloat != null -> CloudPopup.Mode.MINI // another machine is up; leave it
                    else -> null
                }
                when (CloudPopup.decide(agent, wasAgent, need, hadNeed, onComputerTab(), shown, v.resource in AppNav.windowDismissed)) {
                    CloudPopup.Act.OPEN -> { AppNav.windowMode = CloudPopup.Mode.MINI; AppNav.windowFloat = v.resource }
                    CloudPopup.Act.PULSE -> AppNav.windowPulse++
                    CloudPopup.Act.NONE -> {}
                }
            }
        }
    }
}

/** Android picture-in-picture: only the live picture, Saqr's caption and trail (MainActivity draws it in PiP). */
@Composable
fun CloudPipView(resource: String) {
    val v = AgentRuntime.cloudHub.views.collectAsState().value[resource] ?: return
    val feed = rememberWindowFeed(resource)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        DesktopView(v, feed, Modifier.fillMaxSize(), interactive = false, compact = true)
        Box(Modifier.align(Alignment.TopStart).padding(6.dp)) { StatusDot(v, feed, 9.dp) }
    }
}

/** Whether leaving the app should go to picture-in-picture: a live window is on screen (full or the mini window). */
fun cloudPipResource(): String? {
    val r = AppNav.windowFull ?: AppNav.windowFloat?.takeIf { AppNav.windowMode == CloudPopup.Mode.MINI } ?: return null
    return r.takeIf { AgentRuntime.cloudHub.view(it)?.status.let { s -> s != null && s != CloudHub.Status.CLOSED } }
}

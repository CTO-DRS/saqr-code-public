package com.ctodrs.saqrcode.features.home.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.Schedules
import com.ctodrs.saqrcode.core.agent.orchestra.Horizon
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.HapticKind
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics
import com.ctodrs.saqrcode.features.tasks.ui.TaskLogBody
import com.ctodrs.saqrcode.navigation.AppNav
import com.ctodrs.saqrcode.service.AgentRuntime
import com.ctodrs.saqrcode.service.ScheduleReceiver

/*
 * v0.2.8 «الأفق» · Saqr Chat becomes the one room:
 *  - the horizon strip: a live ring per project (fills with progress, pulses in the theme colour when it
 *    waits for you, red when it stalled, green when done); tap pins the project for the chat, long-press opens it;
 *  - pull the strip down → the command room (projects · showcase · tasks · schedules) with a smart greeting;
 *  - long-press the chat tab → the falcon arc of quick actions (in MainShell).
 */

@Composable
internal fun rememberRings(): List<Horizon.Ring> {
    val runs by AgentRuntime.state.collectAsState()
    val dels by AgentRuntime.delegations.collectAsState()
    val focus = AppNav.focus
    return remember(runs, dels, focus) {
        val projects = runCatching { SaqrApp.instance.projects.list().map { it.name } }.getOrDefault(emptyList())
        Horizon.rings(projects, runs, dels, focus, System.currentTimeMillis())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HorizonStrip(onOpenProject: (String) -> Unit, onPullDown: () -> Unit) {
    val c = Saqr.colors
    val arabic = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = rememberSaqrHaptics()
    val rings = rememberRings()
    val threshold = with(LocalDensity.current) { 42.dp.toPx() }
    var pulled by remember { mutableFloatStateOf(0f) }
    val drag = rememberDraggableState { pulled += it }
    Column(
        Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()
            .draggable(drag, Orientation.Vertical, onDragStopped = {
                if (pulled > threshold) { haptics.perform(HapticKind.POP); onPullDown() }
                pulled = 0f
            }),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = Sp.xs), verticalAlignment = Alignment.CenterVertically) {
            LazyRow(
                Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = Sp.md),
                horizontalArrangement = Arrangement.spacedBy(Sp.sm),
            ) {
                item("auto") {
                    RingItem(
                        label = stringResource(R.string.horizon_auto), badge = "", kind = null, progress = -1,
                        focused = AppNav.focus == null, icon = Lucide.Sparkles,
                        onTap = { haptics.perform(HapticKind.TICK); AppNav.focus = null }, onLong = {},
                    )
                }
                items(rings, key = { it.project }) { r ->
                    RingItem(
                        label = r.project, badge = Horizon.badge(r, arabic), kind = r.kind, progress = r.progress, focused = r.focused,
                        onTap = { haptics.perform(HapticKind.TICK); AppNav.focus = if (r.focused) null else r.project },
                        onLong = { haptics.perform(HapticKind.HEAVY); onOpenProject(r.project) },
                    )
                }
            }
            // the handle: tap (or pull the strip down) to open the command room
            Box(
                Modifier.padding(end = Sp.md, start = Sp.xs).size(36.dp).clip(CircleShape).background(c.surface2)
                    .border(1.dp, c.border, CircleShape).clickable { haptics.perform(HapticKind.POP); onPullDown() },
                contentAlignment = Alignment.Center,
            ) { SIcon(Lucide.ChevronDown, size = 18.dp, tint = c.accentText, contentDescription = stringResource(R.string.room_title)) }
        }
        AppNav.focus?.let { p ->
            Row(
                Modifier.padding(horizontal = Sp.md, vertical = 2.dp).clip(RoundedCornerShape(50)).background(c.accentSoft)
                    .clickable { haptics.perform(HapticKind.TICK); AppNav.focus = null }.padding(horizontal = Sp.sm, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.horizon_pinned, p), style = Saqr.type.caption, color = c.accentText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(4.dp))
                SIcon(Lucide.X, size = 12.dp, tint = c.accentText)
            }
        }
        Spacer(Modifier.height(Sp.xs))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RingItem(
    label: String, badge: String, kind: Horizon.Kind?, progress: Int, focused: Boolean,
    onTap: () -> Unit, onLong: () -> Unit, icon: ImageVector? = null,
) {
    val c = Saqr.colors
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, spring(dampingRatio = 0.5f), label = "ring")
    val t = rememberInfiniteTransition(label = "ringT")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "spin")
    val beat by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "beat")
    val ringColor = when (kind) {
        Horizon.Kind.WAITING -> c.accent
        Horizon.Kind.FAILED -> c.danger
        Horizon.Kind.DONE -> c.success
        Horizon.Kind.WORKING -> c.accent
        else -> if (focused) c.accent else c.border
    }
    Column(
        Modifier.width(62.dp).clip(RoundedCornerShape(14.dp)).combinedClickable(onClick = onTap, onLongClick = onLong).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(52.dp).graphicsLayer { scaleX = scale; scaleY = scale }, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 3.dp.toPx()
                val inset = w / 2
                val arc = Size(size.width - w, size.height - w)
                val tl = Offset(inset, inset)
                drawArc(c.border.copy(alpha = 0.6f), 0f, 360f, false, tl, arc, style = Stroke(w))
                when (kind) {
                    Horizon.Kind.WORKING -> if (progress >= 0) {
                        drawArc(ringColor, -90f, 360f * progress / 100f, false, tl, arc, style = Stroke(w, cap = StrokeCap.Round))
                    } else rotate(spin) {
                        // a comet circling the ring while the agent works with no task graph
                        drawArc(Brush.sweepGradient(listOf(Color.Transparent, ringColor)), 0f, 110f, false, tl, arc, style = Stroke(w, cap = StrokeCap.Round))
                    }
                    Horizon.Kind.WAITING -> drawArc(ringColor.copy(alpha = beat), 0f, 360f, false, tl, arc, style = Stroke(w * 1.4f))
                    Horizon.Kind.FAILED, Horizon.Kind.DONE -> drawArc(ringColor, 0f, 360f, false, tl, arc, style = Stroke(w))
                    else -> if (focused) drawArc(ringColor, 0f, 360f, false, tl, arc, style = Stroke(w))
                }
            }
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(c.surface3, c.surface1))),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) SIcon(icon, size = 18.dp, tint = if (focused) c.accentText else c.text2)
                else Text(initials(label), style = Saqr.type.label.copy(fontWeight = FontWeight.Bold), color = if (focused) c.accentText else c.text1)
            }
        }
        Text(label, style = Saqr.type.caption, color = if (focused) c.text1 else c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (badge.isNotEmpty()) {
            Text(
                badge, style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), maxLines = 1,
                color = when (kind) { Horizon.Kind.FAILED -> c.danger; Horizon.Kind.DONE -> c.success; else -> c.accentText },
            )
        }
    }
}

private fun initials(name: String): String {
    val words = name.split(' ', '-', '_', '.').filter { it.isNotBlank() }
    return when {
        words.size >= 2 -> "${words[0].first()}${words[1].first()}"
        words.isNotEmpty() -> words[0].take(2)
        else -> "•"
    }.uppercase()
}

/** The command room: pulled down from the horizon; pull up (or tap the handle) to go back to the chat. */
@Composable
fun CommandRoom(onOpenProject: (String) -> Unit, onSettings: () -> Unit, onPaywall: () -> Unit, onClose: () -> Unit) {
    val c = Saqr.colors
    val arabic = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = rememberSaqrHaptics()
    val rings = rememberRings()
    val hour = remember { java.time.LocalTime.now().hour }
    val (greet, sub) = remember(rings, arabic) { Horizon.headline(hour, rings, arabic) }
    val dels by AgentRuntime.delegations.collectAsState()
    val need = remember(dels) { dels.count { com.ctodrs.saqrcode.core.agent.delegation.TaskLog.matches(it, com.ctodrs.saqrcode.core.agent.delegation.TaskLog.Filter.ATTENTION) } }
    val threshold = with(LocalDensity.current) { 42.dp.toPx() }
    var pulled by remember { mutableFloatStateOf(0f) }
    val drag = rememberDraggableState { pulled += it }
    val section = AppNav.room.coerceIn(0, 3)
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(c.accentSoft, c.bg)))
                .statusBarsPadding()
                .draggable(drag, Orientation.Vertical, onDragStopped = {
                    if (pulled < -threshold) { haptics.perform(HapticKind.POP); onClose() }
                    pulled = 0f
                })
                .padding(start = Sp.lg, end = Sp.lg, top = Sp.md, bottom = Sp.sm),
            verticalArrangement = Arrangement.spacedBy(Sp.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(greet, style = Saqr.type.title1, color = c.text1)
                    Text(sub, style = Saqr.type.bodySmall, color = c.text2, maxLines = 2)
                }
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(c.surface2).border(1.dp, c.border, CircleShape)
                        .clickable { haptics.perform(HapticKind.POP); onClose() },
                    contentAlignment = Alignment.Center,
                ) { SIcon(Lucide.ChevronDown, size = 20.dp, tint = c.accentText, modifier = Modifier.graphicsLayer { rotationZ = 180f }, contentDescription = stringResource(R.string.room_back)) }
            }
            Segmented(
                listOf(
                    stringResource(R.string.room_projects), stringResource(R.string.room_showcase),
                    stringResource(R.string.tasks_title) + if (need > 0) " $need" else "", stringResource(R.string.room_schedules),
                ),
                section, { haptics.perform(HapticKind.TICK); AppNav.room = it },
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            androidx.compose.runtime.CompositionLocalProvider(com.ctodrs.saqrcode.features.ide.ui.bars.LocalNoStatusInset provides true) {
                when (section) {
                    AppNav.ROOM_PROJECTS -> NoStatusInsets { HomeScreen(onOpen = onOpenProject, onSettings = onSettings, onPaywall = onPaywall) }
                    AppNav.ROOM_SHOWCASE -> NoStatusInsets { ProjectsShowcase(onOpen = onOpenProject, onAskChat = onClose) }
                    AppNav.ROOM_TASKS -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .padding(start = Sp.lg, end = Sp.lg, bottom = Sp.lg + LocalShellBarSpace.current),
                    ) { TaskLogBody() }
                    else -> SchedulesBody()
                }
            }
        }
    }
}

/** HomeScreen / the showcase pad themselves under the status bar; inside the room the header already does. */
@Composable
private fun NoStatusInsets(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().consumeWindowInsets(WindowInsets.statusBars)) { content() }
}

@Composable
private fun SchedulesBody() {
    val c = Saqr.colors
    val ctx = LocalContext.current
    val now = remember { System.currentTimeMillis() }
    var tick by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val store = remember { ScheduleReceiver.store(ctx) }
    val list = remember(tick) { runCatching { store.all() }.getOrDefault(emptyList()).sortedBy { Schedules.nextFire(it, now) ?: Long.MAX_VALUE } }
    var confirm by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = Sp.lg, end = Sp.lg, bottom = Sp.lg + LocalShellBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(Sp.sm),
    ) {
        Text(stringResource(R.string.room_schedules_sub), style = Saqr.type.bodySmall, color = c.text2)
        if (list.isEmpty()) Text(stringResource(R.string.room_schedules_empty), style = Saqr.type.bodySmall, color = c.text3)
        list.forEach { t ->
            val live = Schedules.nextFire(t, System.currentTimeMillis()) != null
            SaqrCard {
                Column {
                    ListRow(
                        title = t.prompt.take(80), subtitle = Schedules.describe(t, now) + " · " + t.project,
                        icon = Lucide.Clock, iconTint = if (live) c.accentText else c.text3,
                    )
                    // v0.2.11: manage schedules right here (pause / resume, run now, delete)
                    Row(Modifier.padding(start = Sp.lg, end = Sp.lg, bottom = Sp.sm), horizontalArrangement = Arrangement.spacedBy(Sp.xs)) {
                        if (t.enabled) SchedChip(Lucide.Pause, R.string.sched_pause) {
                            store.setEnabled(t.id, false, System.currentTimeMillis())?.let { ScheduleReceiver.arm(ctx, it) }; tick++
                        } else SchedChip(Lucide.Play, R.string.sched_resume) {
                            store.setEnabled(t.id, true, System.currentTimeMillis())?.let { ScheduleReceiver.arm(ctx, it) }; tick++
                        }
                        SchedChip(Lucide.Zap, R.string.sched_run_now) {
                            AppNav.queuePrompt(t.project, t.prompt)
                            AppNav.room = AppNav.ROOM_CLOSED
                            if (t.project == com.ctodrs.saqrcode.features.home.domain.ChatSpace.NAME) AppNav.tab = AppNav.TAB_CHAT
                            else AppNav.go("project:" + t.project)
                        }
                        Spacer(Modifier.weight(1f))
                        SchedChip(Lucide.Trash2, if (confirm == t.id) R.string.sched_delete_sure else R.string.sched_delete, danger = true) {
                            if (confirm != t.id) confirm = t.id
                            else {
                                store.remove(t.id)?.let { ScheduleReceiver.arm(ctx, it.copy(enabled = false)) }
                                confirm = null; tick++
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchedChip(icon: ImageVector, label: Int, danger: Boolean = false, onClick: () -> Unit) {
    val c = Saqr.colors
    val tint = if (danger) c.danger else c.text1
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(c.surface2).border(1.dp, c.border, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(icon, size = 14.dp, tint = tint)
        Spacer(Modifier.width(5.dp))
        Text(stringResource(label), style = Saqr.type.caption, color = tint, maxLines = 1)
    }
}

/** One action of the falcon arc. */
internal data class ArcAction(val icon: ImageVector, val label: Int, val run: () -> Unit)

/** The falcon arc while it is open: the chat tab's centre, the finger, the action under it, and whether the finger is still down. */
internal data class FalconArcState(val anchor: Offset, val finger: Offset, val hover: Int, val held: Boolean = true)

/** Where action [i] of [n] sits: fanned up from the chat tab toward the middle of the screen. */
internal fun arcPoint(anchor: Offset, i: Int, n: Int, radius: Float, rtl: Boolean): Offset {
    val start = -100.0; val end = -15.0
    val deg = if (n <= 1) start else start + (end - start) * i / (n - 1)
    val a = Math.toRadians(if (rtl) 180.0 - deg else deg)
    return Offset(anchor.x + (radius * Math.cos(a)).toFloat(), anchor.y + (radius * Math.sin(a)).toFloat())
}

@Composable
internal fun FalconArc(state: FalconArcState, actions: List<ArcAction>, onHover: (Int) -> Unit, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = Saqr.colors
    val d = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val radius = with(d) { 132.dp.toPx() }
    val hit = with(d) { 40.dp.toPx() }
    val itemPx = with(d) { 54.dp.toPx() }
    val colPx = with(d) { 80.dp.toPx() }
    var shown by remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { shown = true }
    val grow by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 380f), label = "arc")
    val points = actions.indices.map { arcPoint(state.anchor, it, actions.size, radius * grow, rtl) }
    // while the finger is down, the action nearest to it lights up
    if (state.held) {
        val near = points.indices.minByOrNull { (points[it] - state.finger).getDistance() }
        val idx = near?.takeIf { (points[it] - state.finger).getDistance() < hit } ?: -1
        androidx.compose.runtime.SideEffect { onHover(idx) }
    }
    Box(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(c.scrim.copy(alpha = 0.55f * grow), c.scrim.copy(alpha = 0.25f * grow)), center = state.anchor, radius = radius * 2.2f))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onDismiss),
    ) {
        actions.forEachIndexed { i, a ->
            val on = state.hover == i
            val s by animateFloatAsState(if (on) 1.2f else 1f, spring(dampingRatio = 0.5f), label = "arcItem")
            val p = points[i]
            Column(
                Modifier
                    .absoluteOffset { androidx.compose.ui.unit.IntOffset((p.x - colPx / 2).toInt(), (p.y - itemPx / 2).toInt()) }
                    .width(80.dp)
                    .graphicsLayer { alpha = grow.coerceIn(0f, 1f); scaleX = s; scaleY = s },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(54.dp).clip(CircleShape)
                        .background(if (on) Brush.verticalGradient(listOf(c.accent, c.accent.copy(alpha = 0.75f))) else Brush.verticalGradient(listOf(c.surface3, c.surface1)))
                        .border(1.dp, if (on) c.accent else c.borderStrong, CircleShape)
                        .clickable { onPick(i) },
                    contentAlignment = Alignment.Center,
                ) { SIcon(a.icon, size = 22.dp, tint = if (on) c.onAccent else c.accentText) }
                Text(
                    stringResource(a.label), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp), textAlign = TextAlign.Center,
                )
            }
        }
    }
}

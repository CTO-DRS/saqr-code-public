package com.ctodrs.saqrcode.features.home.ui.screens

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.home.domain.ChatSpace
import com.ctodrs.saqrcode.features.ide.ui.screens.IdeScreen
import com.ctodrs.saqrcode.navigation.AppNav

/**
 * v0.1.96 · The app's three rooms, one tap apart:
 *  «صقر شات» — the conversation that runs the app (opens first),
 *  «صقر كود» — projects, templates and building,
 *  «مشاريع الصقر» — a showcase of finished work, with «اطلب تعديل» to send a change back to Saqr Code.
 */
@Composable
fun MainShell(
    onOpenProject: (String) -> Unit,
    onSettings: () -> Unit,
    onPaywall: () -> Unit,
    onAccounts: () -> Unit,
    onFeatureSettings: (String) -> Unit,
) {
    val c = Saqr.colors
    val app = SaqrApp.instance
    remember { ChatSpace.ensure(app.projects.root) }
    val density = LocalDensity.current
    val imeOpen = WindowInsets.ime.getBottom(density) > 0
    val showBar = !imeOpen
    // v0.1.98 · The bar truly floats: lists scroll behind it (no solid strip), and each room adds
    // [LocalShellBarSpace] at the end of its list so the last card can still scroll clear of it.
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val barSpace = if (showBar) SHELL_BAR_HEIGHT + SHELL_BAR_GAP + navBottom + Sp.sm else 0.dp
    // v0.2.8: the old Code / Projects tabs (tab:code, tab:projects, older callers) now open the command room
    LaunchedEffect(AppNav.tab) {
        when (AppNav.tab) {
            AppNav.TAB_CODE -> AppNav.openRoom(AppNav.ROOM_PROJECTS)
            AppNav.TAB_PROJECTS -> AppNav.openRoom(AppNav.ROOM_SHOWCASE)
        }
    }
    val roomOpen = AppNav.room != AppNav.ROOM_CLOSED && AppNav.tab == AppNav.TAB_CHAT
    androidx.activity.compose.BackHandler(enabled = roomOpen) { AppNav.room = AppNav.ROOM_CLOSED }
    // the falcon arc (long-press the chat tab): where the press started and where the finger is now
    var arc by remember { androidx.compose.runtime.mutableStateOf<FalconArcState?>(null) }
    var shellCoords by remember { androidx.compose.runtime.mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val haptics = com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics()
    // v0.2.11: «تحدّث» in the falcon arc — speak a request straight into Saqr Chat
    val voice = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val said = res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (!said.isNullOrEmpty()) {
            AppNav.room = AppNav.ROOM_CLOSED; AppNav.tab = AppNav.TAB_CHAT
            AppNav.queuePrompt(com.ctodrs.saqrcode.features.home.domain.ChatSpace.NAME, said)
        }
    }
    val ctxVoice = androidx.compose.ui.platform.LocalContext.current
    val actions = remember {
        listOf(
            ArcAction(Lucide.Mic, R.string.arc_voice) {
                val i = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, com.ctodrs.saqrcode.service.AgentRuntime.lang())
                runCatching { voice.launch(i) }.onFailure { android.widget.Toast.makeText(ctxVoice, R.string.voice_missing, android.widget.Toast.LENGTH_SHORT).show() }
            },
            ArcAction(Lucide.FolderPlus, R.string.arc_new_project) { AppNav.openRoom(AppNav.ROOM_PROJECTS) },
            ArcAction(Lucide.Image, R.string.room_showcase) { AppNav.openRoom(AppNav.ROOM_SHOWCASE) },
            ArcAction(Lucide.ListChecks, R.string.tasks_title) { AppNav.openRoom(AppNav.ROOM_TASKS) },
            ArcAction(Lucide.Clock, R.string.room_schedules) { AppNav.openRoom(AppNav.ROOM_SCHEDULES) },
            ArcAction(Lucide.Cpu, R.string.shell_computer) { AppNav.room = AppNav.ROOM_CLOSED; AppNav.tab = AppNav.TAB_COMPUTER },
        )
    }
    Box(Modifier.fillMaxSize().background(c.bg).onGloballyPositioned { shellCoords = it }) {
        CompositionLocalProvider(LocalShellBarSpace provides barSpace) {
            Box(Modifier.fillMaxSize().then(if (showBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) {
                when (AppNav.tab) {
                    AppNav.TAB_COMPUTER -> SaqrComputer()
                    // v0.2.8 «الأفق»: the one room — live project rings over the conversation that runs the app
                    else -> Column(Modifier.fillMaxSize().padding(bottom = barSpace)) {
                        HorizonStrip(onOpenProject = onOpenProject, onPullDown = { AppNav.openRoom(AppNav.ROOM_PROJECTS) })
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            CompositionLocalProvider(com.ctodrs.saqrcode.features.ide.ui.bars.LocalNoStatusInset provides true) {
                                IdeScreen(
                                    projectName = ChatSpace.NAME, onBack = {}, onSettings = onSettings, onAccounts = onAccounts,
                                    onPaywall = onPaywall, onFeatureSettings = onFeatureSettings, chatMode = true,
                                )
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    roomOpen,
                    enter = androidx.compose.animation.expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow), expandFrom = Alignment.Top) + fadeIn(),
                    exit = androidx.compose.animation.shrinkVertically(tween(220), shrinkTowards = Alignment.Top) + fadeOut(tween(180)),
                ) {
                    CommandRoom(onOpenProject = onOpenProject, onSettings = onSettings, onPaywall = onPaywall, onClose = { AppNav.room = AppNav.ROOM_CLOSED })
                }
            }
        }
        AnimatedVisibility(showBar, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            ShellBar(
                onArcStart = { anchor -> haptics.perform(com.ctodrs.saqrcode.designsystem.theme.HapticKind.HEAVY); arc = FalconArcState(anchor, anchor, -1) },
                onArcMove = { p -> arc = arc?.let { a -> a.copy(finger = p) } },
                onArcEnd = { arc?.let { a -> if (a.hover >= 0) { arc = null; actions[a.hover].run() } else arc = a.copy(held = false) } },
                shell = { shellCoords },
            )
        }
        arc?.let { a ->
            FalconArc(a, actions, onHover = { i -> if (i != a.hover) { if (i >= 0) haptics.perform(com.ctodrs.saqrcode.designsystem.theme.HapticKind.TICK); arc = a.copy(hover = i) } },
                onPick = { i -> arc = null; haptics.perform(com.ctodrs.saqrcode.designsystem.theme.HapticKind.CONFIRM); actions[i].run() },
                onDismiss = { arc = null })
        }
        // v0.2.9 «النافذة»: the cloud desktop floating over every tab, or full screen
        AppNav.windowFloat?.let { FloatingCloudWindow(it) }
        AppNav.windowFull?.let { FullCloudWindow(it) }
    }
}

/** v0.1.98 · Height the floating shell bar takes at the bottom (0 when hidden); rooms pad their lists by it. */
val LocalShellBarSpace = staticCompositionLocalOf { 0.dp }
private val SHELL_BAR_HEIGHT = 66.dp
private val SHELL_BAR_GAP = 10.dp

/**
 * v0.1.97 · The floating three-room bar: a glass capsule with a spring-sliding light pill under the
 * chosen room, a bouncing icon, a light haptic tick, and live badges (a pulsing dot on «صقر كود» while
 * a project's agent works, amber when one waits for you; a dot on «صقر شات» when the chat waits).
 */
@Composable
private fun ShellBar(
    onArcStart: (androidx.compose.ui.geometry.Offset) -> Unit,
    onArcMove: (androidx.compose.ui.geometry.Offset) -> Unit,
    onArcEnd: () -> Unit,
    shell: () -> androidx.compose.ui.layout.LayoutCoordinates?,
) {
    val c = Saqr.colors
    val runs by com.ctodrs.saqrcode.service.AgentRuntime.state.collectAsState()
    val codeRuns = runs.filter { it.project != ChatSpace.NAME }
    val codeBadge = when {
        codeRuns.any { it.waiting } -> Badge.WAITING
        codeRuns.isNotEmpty() -> Badge.WORKING
        else -> Badge.NONE
    }
    // v0.2.8: one room for chat + projects, so its dot carries both
    val chatBadge = when {
        runs.any { it.waiting } -> Badge.WAITING
        codeBadge == Badge.WORKING -> Badge.WORKING
        else -> Badge.NONE
    }
    // v0.1.98: a green dot on «كمبيوتر صقر» while the cloud computer is switched on and has a token
    val st = SaqrApp.instance.settings
    val sv by st.version.collectAsState()
    val computerBadge = remember(sv) { if (st.cloudEnabled && st.cloudToken.isNotBlank()) Badge.WORKING else Badge.NONE }
    val haptics = com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics()
    val shape = RoundedCornerShape(28.dp)
    // no background here: only the capsule is drawn, floating over the content
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = Sp.md, end = Sp.md, bottom = SHELL_BAR_GAP)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(SHELL_BAR_HEIGHT)
                .shadow(18.dp, shape, ambientColor = c.accent.copy(alpha = 0.25f), spotColor = c.accent.copy(alpha = 0.25f))
                .clip(shape)
                .background(Brush.verticalGradient(listOf(c.surface2.copy(alpha = 0.97f), c.surface1.copy(alpha = 0.97f))))
                .border(1.dp, Brush.verticalGradient(listOf(c.accent.copy(alpha = 0.35f), c.border.copy(alpha = 0.25f))), shape),
        ) {
            val tabW = maxWidth / 2
            val slot = if (AppNav.tab == AppNav.TAB_COMPUTER) 1 else 0
            val x by animateDpAsState(tabW * slot, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), label = "shellPill")
            // the sliding light pill (Modifier.offset mirrors itself in RTL, like the Row)
            Box(Modifier.offset(x = x).width(tabW).fillMaxHeight().padding(6.dp)) {
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(c.accent.copy(alpha = 0.22f), c.accentSoft)))
                        .border(1.dp, c.accent.copy(alpha = 0.30f), RoundedCornerShape(22.dp)),
                )
                Box(Modifier.align(Alignment.TopCenter).width(22.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(c.accent))
            }
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                val pick: (Int) -> Unit = { t ->
                    haptics.perform(if (t == AppNav.tab) com.ctodrs.saqrcode.designsystem.theme.HapticKind.POP else com.ctodrs.saqrcode.designsystem.theme.HapticKind.TICK)
                    AppNav.room = AppNav.ROOM_CLOSED
                    AppNav.tab = t
                }
                var tabCoords by remember { androidx.compose.runtime.mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                fun toShell(local: androidx.compose.ui.geometry.Offset): androidx.compose.ui.geometry.Offset {
                    val s = shell(); val t = tabCoords
                    return if (s != null && t != null && t.isAttached && s.isAttached) s.localPositionOf(t, local) else local
                }
                ShellTab(
                    AppNav.TAB_CHAT, Lucide.MessagesSquare, R.string.shell_chat, chatBadge, pick,
                    Modifier.onGloballyPositioned { tabCoords = it }.pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { onArcStart(toShell(androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f))); onArcMove(toShell(it)) },
                            onDrag = { change, _ -> change.consume(); onArcMove(toShell(change.position)) },
                            onDragEnd = onArcEnd, onDragCancel = onArcEnd,
                        )
                    },
                )
                ShellTab(AppNav.TAB_COMPUTER, Lucide.Cpu, R.string.shell_computer, computerBadge, pick)
            }
        }
    }
}

private enum class Badge { NONE, WORKING, WAITING }

@Composable
private fun androidx.compose.foundation.layout.RowScope.ShellTab(tab: Int, icon: ImageVector, label: Int, badge: Badge, onPick: (Int) -> Unit, extra: Modifier = Modifier) {
    val c = Saqr.colors
    val on = if (tab == AppNav.TAB_COMPUTER) AppNav.tab == tab else AppNav.tab != AppNav.TAB_COMPUTER
    val scale by animateFloatAsState(if (on) 1.14f else 1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "tabIcon")
    val lift by animateDpAsState(if (on) (-1).dp else 1.dp, spring(dampingRatio = 0.6f), label = "tabLift")
    val tint by animateColorAsState(if (on) c.accentText else c.text3, label = "tabTint")
    val text by animateColorAsState(if (on) c.text1 else c.text3, label = "tabText")
    val name = stringResource(label)
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp)).then(extra)
            .pressable(role = Role.Tab, onClickLabel = name, onClick = { onPick(tab) })
            .semantics { selected = on },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.offset(y = lift)) {
            SIcon(icon, size = 22.dp, tint = tint, modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
            if (badge != Badge.NONE) BadgeDot(badge, Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-3).dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(name, style = Saqr.type.caption.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), color = text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@Composable
private fun BadgeDot(badge: Badge, modifier: Modifier) {
    val c = Saqr.colors
    val color = if (badge == Badge.WAITING) c.warning else c.success
    val pulse = rememberInfiniteTransition(label = "badge")
    val halo by pulse.animateFloat(1f, 2.2f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "halo")
    val fade by pulse.animateFloat(0.55f, 0f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "fade")
    Box(modifier.size(9.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(9.dp).graphicsLayer { scaleX = halo; scaleY = halo; alpha = fade }.clip(CircleShape).background(color))
        Box(Modifier.size(9.dp).clip(CircleShape).background(color).border(1.5.dp, c.surface1, CircleShape))
    }
}

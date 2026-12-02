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
    Box(Modifier.fillMaxSize().background(c.bg)) {
        CompositionLocalProvider(LocalShellBarSpace provides barSpace) {
            Box(Modifier.fillMaxSize().then(if (showBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) {
                when (AppNav.tab) {
                    // the chat keeps its composer above the bar
                    AppNav.TAB_CHAT -> Box(Modifier.fillMaxSize().padding(bottom = barSpace)) {
                        IdeScreen(
                            projectName = ChatSpace.NAME, onBack = {}, onSettings = onSettings, onAccounts = onAccounts,
                            onPaywall = onPaywall, onFeatureSettings = onFeatureSettings, chatMode = true,
                        )
                    }
                    AppNav.TAB_PROJECTS -> ProjectsShowcase(onOpen = onOpenProject, onAskChat = { AppNav.tab = AppNav.TAB_CHAT })
                    AppNav.TAB_COMPUTER -> SaqrComputer()
                    else -> HomeScreen(onOpen = onOpenProject, onSettings = onSettings, onPaywall = onPaywall)
                }
            }
        }
        AnimatedVisibility(showBar, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) { ShellBar() }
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
private fun ShellBar() {
    val c = Saqr.colors
    val runs by com.ctodrs.saqrcode.service.AgentRuntime.state.collectAsState()
    val codeRuns = runs.filter { it.project != ChatSpace.NAME }
    val codeBadge = when {
        codeRuns.any { it.waiting } -> Badge.WAITING
        codeRuns.isNotEmpty() -> Badge.WORKING
        else -> Badge.NONE
    }
    val chatBadge = runs.firstOrNull { it.project == ChatSpace.NAME }?.let { if (it.waiting) Badge.WAITING else Badge.NONE } ?: Badge.NONE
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
            val tabW = maxWidth / 4
            val x by animateDpAsState(tabW * AppNav.tab, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), label = "shellPill")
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
                    AppNav.tab = t
                }
                ShellTab(AppNav.TAB_CHAT, Lucide.MessagesSquare, R.string.shell_chat, chatBadge, pick)
                ShellTab(AppNav.TAB_CODE, Lucide.CodeXml, R.string.shell_code, codeBadge, pick)
                ShellTab(AppNav.TAB_PROJECTS, Lucide.FolderOpen, R.string.shell_projects, Badge.NONE, pick)
                ShellTab(AppNav.TAB_COMPUTER, Lucide.Cpu, R.string.shell_computer, computerBadge, pick)
            }
        }
    }
}

private enum class Badge { NONE, WORKING, WAITING }

@Composable
private fun androidx.compose.foundation.layout.RowScope.ShellTab(tab: Int, icon: ImageVector, label: Int, badge: Badge, onPick: (Int) -> Unit) {
    val c = Saqr.colors
    val on = AppNav.tab == tab
    val scale by animateFloatAsState(if (on) 1.14f else 1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "tabIcon")
    val lift by animateDpAsState(if (on) (-1).dp else 1.dp, spring(dampingRatio = 0.6f), label = "tabLift")
    val tint by animateColorAsState(if (on) c.accentText else c.text3, label = "tabTint")
    val text by animateColorAsState(if (on) c.text1 else c.text3, label = "tabText")
    val name = stringResource(label)
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp))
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

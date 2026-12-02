package com.ctodrs.saqrcode.features.home.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.semantics.role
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
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Box(Modifier.weight(1f).fillMaxWidth().then(if (showBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) {
            when (AppNav.tab) {
                AppNav.TAB_CHAT -> IdeScreen(
                    projectName = ChatSpace.NAME, onBack = {}, onSettings = onSettings, onAccounts = onAccounts,
                    onPaywall = onPaywall, onFeatureSettings = onFeatureSettings, chatMode = true,
                )
                AppNav.TAB_PROJECTS -> ProjectsShowcase(onOpen = onOpenProject, onAskChat = { AppNav.tab = AppNav.TAB_CHAT })
                else -> HomeScreen(onOpen = onOpenProject, onSettings = onSettings, onPaywall = onPaywall)
            }
        }
        AnimatedVisibility(showBar, enter = fadeIn(), exit = fadeOut()) { ShellBar() }
    }
}

@Composable
private fun ShellBar() {
    val c = Saqr.colors
    Row(
        Modifier.fillMaxWidth().background(c.surface1).border(1.dp, c.border.copy(alpha = 0.5f)).navigationBarsPadding()
            .height(64.dp).padding(horizontal = Sp.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ShellTab(AppNav.TAB_CHAT, Lucide.MessagesSquare, R.string.shell_chat)
        ShellTab(AppNav.TAB_CODE, Lucide.CodeXml, R.string.shell_code)
        ShellTab(AppNav.TAB_PROJECTS, Lucide.FolderOpen, R.string.shell_projects)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ShellTab(tab: Int, icon: ImageVector, label: Int) {
    val c = Saqr.colors
    val on = AppNav.tab == tab
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).pressable(onClick = { AppNav.tab = tab })
            .semantics { role = Role.Tab; selected = on }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) c.accentSoft else c.surface1).padding(horizontal = 18.dp, vertical = 4.dp)) {
            SIcon(icon, size = 20.dp, tint = if (on) c.accentText else c.text3)
        }
        Spacer(Modifier.height(2.dp))
        Text(stringResource(label), style = Saqr.type.caption.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
            color = if (on) c.text1 else c.text3, maxLines = 1)
    }
}

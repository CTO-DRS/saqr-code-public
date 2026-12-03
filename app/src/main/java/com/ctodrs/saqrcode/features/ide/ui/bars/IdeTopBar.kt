package com.ctodrs.saqrcode.features.ide.ui.bars

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.FalconMark
import com.ctodrs.saqrcode.designsystem.components.GlassPill
import com.ctodrs.saqrcode.designsystem.components.buttons.IconButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrIconButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.ide.presentation.Pane

val TopBarHeight: Dp = 68.dp
/** Content with a floating glass top bar over a soft scrim. `content` receives the top inset to pad by. */
@Composable
fun IdeFrame(topBar: @Composable () -> Unit, content: @Composable (Dp) -> Unit) {
    val c = Saqr.colors
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Box(Modifier.fillMaxSize()) { content(TopBarHeight + statusBarHeight()) }
        Box(Modifier.fillMaxWidth().height(TopBarHeight + statusBarHeight() + 20.dp)
            .background(Brush.verticalGradient(0f to c.bg, 0.62f to c.bg.copy(alpha = 0.92f), 1f to Color.Transparent)))
        Box(if (LocalNoStatusInset.current) Modifier else Modifier.statusBarsPadding()) { topBar() }
    }
}

/** v0.2.8: true when something above (the chat's horizon strip) already sits under the status bar. */
val LocalNoStatusInset = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
private fun statusBarHeight(): Dp {
    if (LocalNoStatusInset.current) return 0.dp
    val insets = androidx.compose.foundation.layout.WindowInsets.statusBars
    val d = androidx.compose.ui.platform.LocalDensity.current
    return with(d) { insets.getTop(d).toDp() }
}
@Composable
fun IdeTopBar(
    pane: Int, onDrawer: () -> Unit, onPane: (Int) -> Unit, overflow: (@Composable () -> Unit)? = null, center: @Composable () -> Unit,
    onSearch: (() -> Unit)? = null,
    /** Opens the current pane's own settings (AI & agent, editor, Git, build); null hides the button. */
    onPaneSettings: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().height(TopBarHeight).padding(horizontal = Sp.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaqrIconButton(Lucide.PanelLeft, stringResource(R.string.menu), onDrawer)
        onSearch?.let { SaqrIconButton(Lucide.Search, stringResource(R.string.palette_open), it) }
        onPaneSettings?.let { SaqrIconButton(Lucide.Settings, stringResource(R.string.settings_of_feature, stringResource(paneMeta(pane).second)), it) }
        Spacer(Modifier.weight(1f))
        GlassPill { center() }
        Spacer(Modifier.weight(1f))
        GlassPill {
            SaqrIconButton(Lucide.Globe, stringResource(R.string.tab_preview), { onPane(Pane.PREVIEW) }, active = pane == Pane.PREVIEW, variant = IconButtonVariant.Ghost)
            SaqrIconButton(Lucide.SquareTerminal, stringResource(R.string.tab_terminal), { onPane(Pane.TERMINAL) }, active = pane == Pane.TERMINAL, variant = IconButtonVariant.Ghost)
            SaqrIconButton(Lucide.Package, stringResource(R.string.tab_build), { onPane(Pane.BUILD) }, active = pane == Pane.BUILD, variant = IconButtonVariant.Ghost)
            overflow?.invoke()
        }
    }
}
@Composable
fun PaneTitle(pane: Int, projectName: String) {
    val c = Saqr.colors
    val (icon, label) = paneMeta(pane)
    Row(Modifier.padding(horizontal = Sp.sm), verticalAlignment = Alignment.CenterVertically) {
        SIcon(icon, size = 17.dp, tint = c.accentText)
        Spacer(Modifier.width(Sp.sm))
        Text(stringResource(label), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1)
        Text(" · $projectName", style = Saqr.type.label, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 110.dp))
    }
}
fun paneMeta(pane: Int): Pair<ImageVector, Int> = when (pane) {
    Pane.FILES -> Lucide.FileCode to R.string.tab_files
    Pane.TERMINAL -> Lucide.SquareTerminal to R.string.tab_terminal
    Pane.GIT -> Lucide.GitBranch to R.string.tab_git
    Pane.PREVIEW -> Lucide.Globe to R.string.tab_preview
    Pane.BUILD -> Lucide.Package to R.string.tab_build
    else -> Lucide.Sparkles to R.string.tab_agent
}

/** v0.1.96 «صقر شات» top bar: settings, the title (or the running pill), and the chat menu. */
@Composable
fun ChatModeTopBar(onSettings: () -> Unit, overflow: @Composable () -> Unit, running: Boolean, onStop: () -> Unit) {
    val c = Saqr.colors
    Row(
        Modifier.fillMaxWidth().height(TopBarHeight).padding(horizontal = Sp.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaqrIconButton(Lucide.Settings, stringResource(R.string.settings), onSettings)
        Spacer(Modifier.weight(1f))
        GlassPill {
            Row(Modifier.padding(horizontal = Sp.md), verticalAlignment = Alignment.CenterVertically) {
                SIcon(Lucide.Sparkles, size = 16.dp, tint = c.accentText)
                Spacer(Modifier.width(Sp.sm))
                Text(stringResource(R.string.shell_chat), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1)
                if (running) {
                    Spacer(Modifier.width(Sp.sm))
                    SaqrIconButton(Lucide.Square, stringResource(R.string.stop), onStop, variant = IconButtonVariant.Ghost)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        GlassPill { overflow() }
    }
}

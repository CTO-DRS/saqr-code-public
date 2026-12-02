package com.ctodrs.saqrcode.features.terminal.ui.settings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** Font sizes offered for the terminal (the store clamps to 8..22). */
internal val TERMINAL_FONT_SIZES = listOf(10, 11, 12, 14, 16, 18)

/** Terminal settings (route `settings:terminal`), opened from the Terminal pane's top bar or from Settings. */
@Composable
fun TerminalSettingsScreen(onBack: () -> Unit) {
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    version
    TerminalSettingsContent(settings.terminalFontSize, { settings.terminalFontSize = it }, onBack)
}

@Composable
fun TerminalSettingsContent(fontSize: Int, onFontSize: (Int) -> Unit, onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.tab_terminal), onBack) {
        Group {
            Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                LabeledIcon(Lucide.SquareTerminal, stringResource(R.string.terminal_font))
                Segmented(
                    TERMINAL_FONT_SIZES.map { it.toString() },
                    TERMINAL_FONT_SIZES.indexOf(fontSize).coerceAtLeast(0),
                    { onFontSize(TERMINAL_FONT_SIZES[it]) },
                )
            }
        }
    }
}

package com.ctodrs.saqrcode.features.editor.ui.settings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.editor.presentation.EditorSettingsUi

/** Editor settings (route `settings:editor`), opened from the Files pane's top bar or from Settings. */
@Composable
fun EditorSettingsScreen(onBack: () -> Unit) {
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    version
    EditorSettingsContent(
        EditorSettingsUi(
            editorFontSize = settings.editorFontSize,
            onEditorFontSize = { settings.editorFontSize = it },
            editorWrap = settings.editorWrap,
            onEditorWrap = { settings.editorWrap = it },
        ),
        onBack,
    )
}

@Composable
fun EditorSettingsContent(ui: EditorSettingsUi, onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.editor_section), onBack) {
        Group {
            Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                LabeledIcon(Lucide.CodeXml, stringResource(R.string.editor_font))
                val sizes = listOf(12, 13, 14, 16, 18, 20)
                Segmented(sizes.map { it.toString() }, sizes.indexOf(ui.editorFontSize).coerceAtLeast(0), { ui.onEditorFontSize(sizes[it]) })
                Spacer(Modifier.height(Sp.xs))
                ListRow(
                    title = stringResource(R.string.editor_wrap), subtitle = stringResource(R.string.editor_wrap_desc), icon = Lucide.ArrowUpDown,
                    trailing = { SaqrSwitch(ui.editorWrap, ui.onEditorWrap) },
                )
            }
        }
    }
}

package com.ctodrs.saqrcode.features.build.ui.settings.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.RowDivider
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.features.build.presentation.BuildSettingsUi
import com.ctodrs.saqrcode.features.build.ui.settings.sections.Aapt2MirrorEditor
import com.ctodrs.saqrcode.designsystem.components.BatteryDialog

/** On-device build settings (route `settings:build`), opened from the Build pane's top bar or from Settings. */
@Composable
fun BuildSettingsScreen(onBack: () -> Unit) {
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    version
    var showBattery by remember { mutableStateOf(false) }
    if (showBattery) BatteryDialog(onDismiss = { showBattery = false })
    BuildSettingsContent(
        BuildSettingsUi(
            aapt2Mirror = settings.aapt2Mirror,
            onAapt2Mirror = { settings.aapt2Mirror = it },
            keepLastApk = settings.keepLastApk,
            onKeepLastApk = { settings.keepLastApk = it },
            keepInBackground = settings.keepInBackground,
            onKeepInBackground = { settings.keepInBackground = it },
            onBatterySettings = { showBattery = true },
        ),
        onBack,
    )
}

@Composable
fun BuildSettingsContent(ui: BuildSettingsUi, onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.build_section), onBack) {
        Group { Aapt2MirrorEditor(ui) }
        Group {
            Column {
                ListRow(
                    title = stringResource(R.string.keep_last_apk), subtitle = stringResource(R.string.keep_last_apk_desc), icon = Lucide.HardDrive,
                    trailing = { SaqrSwitch(ui.keepLastApk, ui.onKeepLastApk) },
                )
            }
        }
        Group {
            Column {
                ListRow(
                    title = stringResource(R.string.keep_background), subtitle = stringResource(R.string.keep_background_desc), icon = Lucide.Zap,
                    trailing = { SaqrSwitch(ui.keepInBackground, ui.onKeepInBackground) },
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.battery_title), subtitle = stringResource(R.string.battery_row_desc), icon = Lucide.BatteryCharging,
                    onClick = ui.onBatterySettings, trailing = { SIcon(Lucide.ChevronRight, size = 18.dp, tint = Saqr.colors.text3) },
                )
            }
        }
    }
}

package com.ctodrs.saqrcode.features.chat.ui.settings.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.RowDivider
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.services.device.CommandEngine
import com.ctodrs.saqrcode.services.device.DeviceAuditLog
import com.ctodrs.saqrcode.services.device.DeviceDiagnostics
import com.ctodrs.saqrcode.services.device.LocalShellEngine
import com.ctodrs.saqrcode.services.device.RootEngine
import com.ctodrs.saqrcode.services.device.ShizukuEngine
import com.ctodrs.saqrcode.services.device.ShizukuProbe
import com.ctodrs.saqrcode.services.device.ShizukuState
import kotlinx.coroutines.launch

/** v0.1.72 · Device control page: engine status, read-only diagnostics, recent audit entries. */
@Composable
internal fun DeviceControlSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var shizuku by remember { mutableStateOf(ShizukuProbe.state(ctx)) }
    var root by remember { mutableStateOf<Boolean?>(null) }
    var lines by remember { mutableStateOf<List<DeviceDiagnostics.Line>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var crashText by remember { mutableStateOf("") }
    val audit = remember { DeviceAuditLog(java.io.File(ctx.filesDir, "device-audit.jsonl")) }
    var recent by remember { mutableStateOf(audit.entries(8)) }

    Group {
        Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.xs)) {
            Text(stringResource(R.string.device_about), style = Saqr.type.caption, color = Saqr.colors.text2)
        }
    }
    Group {
        Column {
            ListRow(stringResource(R.string.device_engine_local), stringResource(R.string.device_engine_local_d), icon = Lucide.Smartphone)
            RowDivider()
            ListRow(
                stringResource(R.string.device_engine_shizuku),
                stringResource(when (shizuku) {
                    ShizukuState.NOT_INSTALLED -> R.string.device_shizuku_missing
                    ShizukuState.NOT_RUNNING -> R.string.device_shizuku_stopped
                    ShizukuState.NEEDS_PERMISSION -> R.string.device_shizuku_perm
                    ShizukuState.READY -> R.string.device_shizuku_ready
                }),
                icon = Lucide.Plug,
            )
            RowDivider()
            ListRow(
                stringResource(R.string.device_engine_root),
                stringResource(when (root) { null -> R.string.device_root_unknown; true -> R.string.device_root_yes; false -> R.string.device_root_no }),
                icon = Lucide.ShieldCheck,
            )
        }
    }
    Group {
        Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            if (shizuku == ShizukuState.NEEDS_PERMISSION) SaqrButton(stringResource(R.string.device_grant), { ShizukuProbe.requestPermission() })
            SaqrButton(stringResource(R.string.device_recheck), {
                shizuku = ShizukuProbe.state(ctx)
                scope.launch { root = RootEngine().available() }
            }, variant = ButtonVariant.Secondary)
            SaqrButton(stringResource(R.string.device_check_crashes), {
                if (!busy) scope.launch {
                    busy = true
                    val ce = CommandEngine(listOf(ShizukuEngine(ctx), LocalShellEngine()), audit) { _, _ -> false }
                    val r = ce.run(com.ctodrs.saqrcode.services.device.LogcatAnalyzer.COMMAND, null, 15_000)
                    crashText = if (r.success) com.ctodrs.saqrcode.services.device.LogcatAnalyzer.describe(com.ctodrs.saqrcode.services.device.LogcatAnalyzer.analyze(r.output)) else (r.refused ?: r.error).take(200)
                    recent = audit.entries(8)
                    busy = false
                }
            }, variant = ButtonVariant.Secondary)
            SaqrButton(stringResource(R.string.device_list_apps), {
                if (!busy) scope.launch {
                    busy = true
                    val ce = CommandEngine(listOf(ShizukuEngine(ctx), LocalShellEngine()), audit) { _, _ -> false }
                    val r = ce.run(com.ctodrs.saqrcode.services.device.AppList.COMMAND_USER, null, 15_000)
                    crashText = if (r.success) com.ctodrs.saqrcode.services.device.AppList.describe(com.ctodrs.saqrcode.services.device.AppList.parse(r.output)) else (r.refused ?: r.error).take(200)
                    recent = audit.entries(8)
                    busy = false
                }
            }, variant = ButtonVariant.Secondary)
            if (crashText.isNotEmpty()) Text(crashText, style = Saqr.type.caption, color = Saqr.colors.text2)
            SaqrButton(stringResource(R.string.device_run_diag), {
                if (!busy) scope.launch {
                    busy = true
                    val ce = CommandEngine(listOf(ShizukuEngine(ctx), LocalShellEngine()), audit) { _, _ -> false } // diagnostics are SAFE only: nothing to confirm
                    lines = DeviceDiagnostics(ce).run()
                    recent = audit.entries(8)
                    busy = false
                }
            })
        }
    }
    if (lines.isNotEmpty()) Group {
        Column {
            lines.forEachIndexed { i, l ->
                if (i > 0) RowDivider()
                ListRow(l.label, l.value, icon = if (l.ok) Lucide.CircleCheck else Lucide.Info)
            }
        }
    }
    if (recent.isNotEmpty()) Group {
        Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.xs)) {
            Text(stringResource(R.string.device_audit), style = Saqr.type.body, color = Saqr.colors.text1)
            recent.takeLast(8).forEach {
                Text("${it.optString("risk")} · ${it.optString("engine")} · ${it.optString("cmd").take(60)}", style = Saqr.type.caption, color = Saqr.colors.text3)
            }
        }
    }
}

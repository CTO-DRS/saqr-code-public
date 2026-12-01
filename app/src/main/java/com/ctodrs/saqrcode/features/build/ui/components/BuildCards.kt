package com.ctodrs.saqrcode.features.build.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.ide.presentation.Workspace
import com.ctodrs.saqrcode.services.git.CloudBuild
import com.ctodrs.saqrcode.services.ondevice.BuildCache
import com.ctodrs.saqrcode.services.ondevice.OnDeviceBuild
import com.ctodrs.saqrcode.services.ondevice.SigningConfig
import kotlinx.coroutines.launch

/** v0.9: keystore fields for a signed release build. Passwords are never persisted. */
@Composable
internal fun ReleaseCard(
    visible: Boolean,
    signOn: Boolean, onSignOn: (Boolean) -> Unit,
    ksPath: String, onKsPath: (String) -> Unit,
    ksAlias: String, onKsAlias: (String) -> Unit,
    ksPass: String, onKsPass: (String) -> Unit,
    ksKeyPass: String, onKsKeyPass: (String) -> Unit,
    ksExists: Boolean,
) {
    if (!visible) return
    val c = Saqr.colors
    val settings = SaqrApp.instance.settings
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg))
            .background(c.surface1).border(1.dp, c.border, RoundedCornerShape(Radius.lg)).padding(Sp.md),
        verticalArrangement = Arrangement.spacedBy(Sp.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.KeyRound, size = 16.dp, tint = c.accentText)
            Spacer(Modifier.width(Sp.sm))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.build_release_title), style = Saqr.type.label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.text1)
                Text(
                    stringResource(if (ksExists) R.string.build_release_found else R.string.build_release_missing, ksPath.trim()),
                    style = Saqr.type.caption, color = if (ksExists) c.success else c.text3, maxLines = 1,
                )
            }
            SaqrSwitch(signOn, {
                onSignOn(it)
                settings.releaseKeystorePath = ksPath
                settings.releaseKeyAlias = ksAlias
            })
        }
        if (signOn) {
            Text(stringResource(R.string.build_release_desc), style = Saqr.type.caption, color = c.text3)
            SaqrField(ksPath, onKsPath, label = stringResource(R.string.build_release_keystore), placeholder = "keystore/release.jks", mono = true)
            SaqrField(ksAlias, onKsAlias, label = stringResource(R.string.build_release_alias), placeholder = "saqr", mono = true)
            SaqrField(ksPass, onKsPass, label = stringResource(R.string.build_release_pass),
                visual = PasswordVisualTransformation(), keyboard = KeyboardOptions(keyboardType = KeyboardType.Password), mono = true)
            SaqrField(ksKeyPass, onKsKeyPass, label = stringResource(R.string.build_release_key_pass),
                visual = PasswordVisualTransformation(), keyboard = KeyboardOptions(keyboardType = KeyboardType.Password), mono = true)
        }
    }
}
/** v0.9: what the build environment occupies, with one-tap reclaim per component. */
@Composable
internal fun StorageCard(components: List<com.ctodrs.saqrcode.services.ondevice.BuildCache.Entry>, onReclaim: (com.ctodrs.saqrcode.services.ondevice.BuildCache.Entry) -> Unit) {
    val c = Saqr.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg))
            .background(c.surface1).border(1.dp, c.border, RoundedCornerShape(Radius.lg)).padding(Sp.md),
        verticalArrangement = Arrangement.spacedBy(Sp.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.HardDrive, size = 16.dp, tint = c.accentText)
            Spacer(Modifier.width(Sp.sm))
            Text(
                stringResource(R.string.build_storage_title, BuildCache.formatBytes(BuildCache.total(components))),
                style = Saqr.type.label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                color = c.text1, modifier = Modifier.weight(1f),
            )
        }
        components.forEach { e ->
            Row(Modifier.fillMaxWidth().heightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.label, style = Saqr.type.caption, color = c.text1, maxLines = 1)
                }
                Text(BuildCache.formatBytes(e.sizeBytes), style = Saqr.type.monoSmall, color = c.text2)
                Spacer(Modifier.width(Sp.sm))
                if (e.sizeBytes > 0) {
                    SaqrButton(stringResource(R.string.build_storage_reclaim), { onReclaim(e) }, icon = Lucide.Trash2, variant = ButtonVariant.Text)
                }
            }
        }
    }
}
@Composable
internal fun BuildPhaseTag(phase: OnDeviceBuild.Phase) {
    val c = Saqr.colors
    val (res, color) = when (phase) {
        OnDeviceBuild.Phase.NOT_SETUP -> R.string.build_phase_setup to c.text3
        OnDeviceBuild.Phase.BOOTSTRAPPING -> R.string.build_phase_setup_run to c.warning
        OnDeviceBuild.Phase.READY -> R.string.build_phase_ready to c.success
        OnDeviceBuild.Phase.BUILDING -> R.string.build_phase_building to c.warning
        OnDeviceBuild.Phase.BUILT -> R.string.build_phase_built to c.success
        OnDeviceBuild.Phase.FAILED -> R.string.build_phase_failed to c.danger
    }
    com.ctodrs.saqrcode.designsystem.components.Tag(stringResource(res), color = color, dot = true)
}
/**
 * v0.14.2 · بطاقة البناء السحابي · Cloud build (BYOC) card: start/stop a build on the user's
 * own GitHub Actions, a live log tail of the running job, and a one-tap install of the APK
 * that comes back as an artifact. Hints name exactly what is missing (remote or token).
 */
@Composable
internal fun CloudCard(
    phase: com.ctodrs.saqrcode.services.git.CloudBuild.Phase,
    msg: com.ctodrs.saqrcode.services.git.CloudBuild.Msg?,
    log: List<String>,
    apk: java.io.File?,
    runUrl: String?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onInstall: () -> Unit,
    onOpen: () -> Unit,
) {
    val c = Saqr.colors
    val busy = phase == CloudBuild.Phase.PREPARING || phase == CloudBuild.Phase.RUNNING || phase == CloudBuild.Phase.DOWNLOADING
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg))
            .background(c.surface1).border(1.dp, c.border, RoundedCornerShape(Radius.lg)).padding(Sp.md),
        verticalArrangement = Arrangement.spacedBy(Sp.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.CloudUpload, size = 16.dp, tint = c.accentText)
            Spacer(Modifier.width(Sp.sm))
            Text(stringResource(R.string.build_cloud_title), style = Saqr.type.label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.text1, modifier = Modifier.weight(1f))
            val (tagRes, tagColor) = when (phase) {
                CloudBuild.Phase.PREPARING -> R.string.build_cloud_state_queued to c.warning
                CloudBuild.Phase.RUNNING -> R.string.build_cloud_state_running to c.warning
                CloudBuild.Phase.DOWNLOADING -> R.string.build_cloud_state_downloading to c.warning
                CloudBuild.Phase.READY -> R.string.build_cloud_state_success to c.success
                CloudBuild.Phase.FAILED -> R.string.build_cloud_state_failed to c.danger
                CloudBuild.Phase.IDLE -> return@Row
            }
            com.ctodrs.saqrcode.designsystem.components.Tag(stringResource(tagRes), color = tagColor, dot = true)
        }
        Text(stringResource(R.string.build_cloud_desc), style = Saqr.type.caption, color = c.text3)
        msg?.let { m ->
            val (res, color) = when (m) {
                com.ctodrs.saqrcode.services.git.CloudBuild.Msg.NEEDS_REMOTE -> R.string.build_cloud_needs_remote to c.text3
                com.ctodrs.saqrcode.services.git.CloudBuild.Msg.NEEDS_TOKEN -> R.string.build_cloud_needs_token to c.text3
                com.ctodrs.saqrcode.services.git.CloudBuild.Msg.WF_INSTALLED -> R.string.build_cloud_wf_installed to c.success
                com.ctodrs.saqrcode.services.git.CloudBuild.Msg.DISPATCHED -> R.string.build_cloud_dispatched to c.accentText
                com.ctodrs.saqrcode.services.git.CloudBuild.Msg.TIMEOUT -> R.string.build_cloud_timeout to c.danger
                com.ctodrs.saqrcode.services.git.CloudBuild.Msg.NO_APK -> R.string.build_cloud_no_apk to c.danger
                com.ctodrs.saqrcode.services.git.CloudBuild.Msg.FAILED -> R.string.build_cloud_generic_fail to c.danger
                com.ctodrs.saqrcode.services.git.CloudBuild.Msg.CANCELLED -> R.string.build_cloud_cancelled to c.text2
            }
            Text(
                if (m == com.ctodrs.saqrcode.services.git.CloudBuild.Msg.TIMEOUT)
                    stringResource(res, com.ctodrs.saqrcode.services.git.CloudBuildKit.TIMEOUT_MINUTES.toInt())
                else stringResource(res),
                style = Saqr.type.caption, color = color,
            )
        }
        when {
            busy -> Row(horizontalArrangement = Arrangement.spacedBy(Sp.xs), verticalAlignment = Alignment.CenterVertically) {
                SaqrButton(stringResource(R.string.build_cloud_working), {}, icon = Lucide.CloudUpload, enabled = false, variant = ButtonVariant.Text)
                SaqrButton(stringResource(R.string.build_cloud_stop), onStop, icon = Lucide.Square, variant = ButtonVariant.Text)
            }
            phase == CloudBuild.Phase.READY && apk != null -> Row(horizontalArrangement = Arrangement.spacedBy(Sp.xs), verticalAlignment = Alignment.CenterVertically) {
                SaqrButton(stringResource(R.string.build_cloud_install), onInstall, icon = Lucide.Rocket)
                SaqrButton(stringResource(R.string.build_cloud_again), onStart, icon = Lucide.CloudUpload, variant = ButtonVariant.Text)
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(Sp.xs), verticalAlignment = Alignment.CenterVertically) {
                SaqrButton(stringResource(R.string.build_cloud_start), onStart, icon = Lucide.CloudUpload)
                if (runUrl != null) {
                    SaqrButton(stringResource(R.string.build_cloud_open), onOpen, icon = Lucide.ExternalLink, variant = ButtonVariant.Text)
                }
            }
        }
        if (phase == CloudBuild.Phase.READY && apk != null) {
            Text(
                stringResource(R.string.build_cloud_apk_ready, apk.name, (apk.length() / 1024).toString()),
                style = Saqr.type.caption.copy(textDirection = TextDirection.Ltr), color = c.success,
            )
        }
        if (log.isNotEmpty()) {
            Text(stringResource(R.string.build_cloud_log_hint), style = Saqr.type.caption, color = c.text3)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2).padding(Sp.sm),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                log.takeLast(8).forEach { line ->
                    Text(
                        line, style = Saqr.type.monoMicro.copy(fontFamily = FontFamily.Monospace),
                        color = if (line.startsWith("✗")) c.danger else if (line.startsWith("✓")) c.success else c.text2,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}
/**
 * v0.12.1 · عدّة الميدان · Field kit card: the recorded build-step timings with one-tap
 * export — a README-ready Markdown table and a shareable CSV — so field numbers on
 * Snapdragon/MediaTek hardware land in the repo straight from the device.
 */
@Composable
internal fun FieldKitCard(records: List<com.ctodrs.saqrcode.services.ondevice.FieldKit.Record>) {
    if (records.isEmpty()) return
    val c = Saqr.colors
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg))
            .background(c.surface1).border(1.dp, c.border, RoundedCornerShape(Radius.lg)).padding(Sp.md),
        verticalArrangement = Arrangement.spacedBy(Sp.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.Crosshair, size = 16.dp, tint = c.accentText)
            Spacer(Modifier.width(Sp.sm))
            Text(
                stringResource(R.string.field_title),
                style = Saqr.type.label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                color = c.text1, modifier = Modifier.weight(1f),
            )
            Text(stringResource(R.string.field_records, records.size.toString()), style = Saqr.type.micro, color = c.text3)
        }
        val lastBuild = records.lastOrNull { it.step == "gradle" }
        lastBuild?.let {
            Text(
                stringResource(R.string.field_last, com.ctodrs.saqrcode.services.ondevice.FieldKit.formatMs(it.ms), it.device),
                style = Saqr.type.caption, color = c.text2,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Sp.xs)) {
            SaqrButton(stringResource(R.string.field_copy_md), {
                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText(
                    "saqr-field", com.ctodrs.saqrcode.services.ondevice.FieldKit.markdown(records)))
                android.widget.Toast.makeText(ctx, R.string.field_copied, android.widget.Toast.LENGTH_SHORT).show()
            }, icon = Lucide.Copy, variant = ButtonVariant.Text)
            SaqrButton(stringResource(R.string.field_share), {
                val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_SUBJECT, "Saqr Code — field numbers")
                    putExtra(android.content.Intent.EXTRA_TEXT, com.ctodrs.saqrcode.services.ondevice.FieldKit.csv(records))
                }
                runCatching { ctx.startActivity(android.content.Intent.createChooser(i, null)) }
            }, icon = Lucide.Upload, variant = ButtonVariant.Text)
        }
    }
}

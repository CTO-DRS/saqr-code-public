package com.ctodrs.saqrcode.features.home.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.cloud.CloudHub
import com.ctodrs.saqrcode.core.agent.cloud.CloudTransfer
import com.ctodrs.saqrcode.designsystem.components.SaqrSheet
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonSize
import com.ctodrs.saqrcode.designsystem.components.buttons.IconButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrIconButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.service.AgentRuntime
import com.ctodrs.saqrcode.services.cloud.CloudFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * v0.2.14 · «ملفات الآلة»: real files between the phone and the cloud machine (services/cloud/CloudFiles).
 *  - browse the machine's home folder (folders first), go up, refresh;
 *  - upload from the phone (the system file picker) into the folder you are in — home sends to ~/Uploads —
 *    while you hold the wheel; the file is checked with SHA-256 on the machine before it appears;
 *  - download any file (≤ 25 MB) into the phone's Downloads/Saqr (MediaStore; on Android 8–9 the app's own
 *    Downloads folder, since writing shared storage there needs a permission the app does not ask for);
 *  - one transfer at a time, with a progress bar, speed and time left; it keeps going if the sheet closes.
 */

/** One running or finished transfer, shown in the sheet and as a line on the card. */
@Stable
class TransferUi(val name: String, val up: Boolean) {
    var progress by mutableStateOf<CloudTransfer.Progress?>(null)
    var result by mutableStateOf<String?>(null)
    var ok by mutableStateOf(false)
    val running get() = result == null
}

@Composable
internal fun FilesSheet(v: CloudHub.View, feed: WindowFeed) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    var path by remember(v.resource) { mutableStateOf("") }
    var entries by remember(v.resource) { mutableStateOf<List<CloudTransfer.Entry>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val target = if (path.isBlank()) CloudTransfer.UPLOAD_DIR else path
    LaunchedEffect(path, tick, feed.transfer?.result) {
        loading = true; failed = false
        val r = withContext(Dispatchers.IO) { runCatching { AgentRuntime.cloudHub.files(v.resource)?.list(path) }.getOrNull() }
        loading = false
        if (r == null) { failed = true; entries = emptyList() } else { path = r.first; entries = r.second }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) startUpload(ctx, v.resource, feed, uri, target)
    }
    SaqrSheet({ feed.filesOpen = false }) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
            SIcon(Lucide.HardDrive, size = 18.dp, tint = c.accentText)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.files_title), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, modifier = Modifier.weight(1f))
            SaqrIconButton(Lucide.RefreshCw, stringResource(R.string.files_refresh), { tick++ }, variant = IconButtonVariant.Ghost, size = ButtonSize.Small)
            SaqrIconButton(Lucide.X, stringResource(R.string.window_close), { feed.filesOpen = false }, variant = IconButtonVariant.Ghost, size = ButtonSize.Small)
        }
        // where you are, and up
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(horizontal = 6.dp)) {
            SaqrIconButton(Lucide.ArrowUp, stringResource(R.string.files_up), { path = CloudTransfer.parent(path) }, variant = IconButtonVariant.Ghost, size = ButtonSize.Small, enabled = path.isNotBlank())
            Text("~/" + path, style = Saqr.type.caption, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(Sp.sm))
        SaqrButton(
            stringResource(R.string.files_upload_to, "~/$target"),
            { if (!v.userHasControl) AgentRuntime.cloudHub.userTake(v.resource); pick.launch(arrayOf("*/*")) },
            Modifier.fillMaxWidth(), icon = Lucide.CloudUpload, enabled = feed.transfer?.running != true,
        )
        if (!v.userHasControl) Text(stringResource(R.string.files_upload_takes), style = Saqr.type.micro, color = c.text3, modifier = Modifier.padding(top = 4.dp))
        feed.transfer?.let { TransferLine(it, Modifier.padding(top = Sp.sm)) }
        Spacer(Modifier.height(Sp.sm))
        Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 420.dp)) {
            when {
                loading && entries == null -> Text(stringResource(R.string.window_loading), style = Saqr.type.caption, color = c.text2, modifier = Modifier.align(Alignment.Center))
                failed -> Text(stringResource(R.string.files_cannot_list), style = Saqr.type.caption, color = c.danger, modifier = Modifier.align(Alignment.Center))
                entries.isNullOrEmpty() -> Text(stringResource(R.string.files_empty), style = Saqr.type.caption, color = c.text3, modifier = Modifier.align(Alignment.Center))
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(entries.orEmpty(), key = { it.name }) { e ->
                        FileRow(e, busy = feed.transfer?.running == true,
                            onOpen = { path = CloudTransfer.join(path, e.name) },
                            onDownload = { startDownload(ctx, v.resource, feed, CloudTransfer.join(path, e.name), e.name) })
                    }
                }
            }
        }
        Text(stringResource(R.string.files_note), style = Saqr.type.micro, color = c.text3, modifier = Modifier.padding(top = Sp.sm))
    }
}

@Composable
private fun FileRow(e: CloudTransfer.Entry, busy: Boolean, onOpen: () -> Unit, onDownload: () -> Unit) {
    val c = Saqr.colors
    val tooBig = !e.dir && e.size > CloudTransfer.MAX_DOWN_BYTES
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
            .clickable(enabled = e.dir || (!busy && !tooBig)) { if (e.dir) onOpen() else onDownload() }.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(if (e.dir) Lucide.Folder else Lucide.File, size = 18.dp, tint = if (e.dir) c.accentText else c.text2)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(e.name, style = Saqr.type.bodySmall, color = if (e.name.startsWith(".")) c.text3 else c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!e.dir) Text(CloudTransfer.human(e.size) + if (tooBig) " · " + stringResource(R.string.files_too_big) else "", style = Saqr.type.micro, color = c.text3)
        }
        if (!e.dir && !tooBig) SIcon(Lucide.CloudDownload, size = 18.dp, tint = if (busy) c.text3 else c.text1)
        if (e.dir) SIcon(Lucide.ChevronRight, size = 16.dp, tint = c.text3)
    }
}

/** "Uploading report.pdf · 45 % · 1.2 MB/s · 8 s left", a bar, and the result when it ends. */
@Composable
internal fun TransferLine(t: TransferUi, modifier: Modifier = Modifier) {
    val c = Saqr.colors
    val p = t.progress
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val head = stringResource(if (t.up) R.string.files_uploading else R.string.files_downloading, t.name)
        val tail = when {
            t.result != null && t.ok -> stringResource(if (t.up) R.string.files_up_done else R.string.files_down_done)
            t.result != null -> stringResource(R.string.files_failed, transferReason(t.result.orEmpty()))
            p == null -> ""
            else -> buildString {
                append("${p.percent}%")
                p.bytesPerSec?.let { append(" · ${CloudTransfer.human(it)}/s") }
                p.etaSec?.let { append(" · ~${it}s") }
            }
        }
        Text("$head  $tail", style = Saqr.type.caption, color = if (t.result != null && !t.ok) c.danger else c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (t.running) Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(c.surface2)) {
            Box(Modifier.fillMaxWidth(p?.fraction ?: 0f).fillMaxHeight().clip(RoundedCornerShape(50)).background(c.accent))
        }
    }
}

@Composable
private fun transferReason(code: String): String = stringResource(when (code) {
    "too_big" -> R.string.files_err_big
    "checksum" -> R.string.files_err_check
    "machine_closed" -> R.string.files_err_closed
    "no_control" -> R.string.window_take_hint
    else -> R.string.files_err_other
})

private fun startUpload(ctx: Context, resource: String, feed: WindowFeed, uri: Uri, dir: String) {
    val cr = ctx.contentResolver
    var name = "file"; var size = -1L
    runCatching {
        cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { q ->
            if (q.moveToFirst()) {
                q.getString(0)?.let { name = it }
                if (!q.isNull(1)) size = q.getLong(1)
            }
        }
    }
    val t = TransferUi(CloudTransfer.safeName(name), up = true)
    feed.transfer = t
    LiveWindows.scope.launch {
        val files = AgentRuntime.cloudHub.files(resource)
        val r = when {
            files == null -> CloudFiles.Result.Failed("machine_closed")
            AgentRuntime.cloudHub.view(resource)?.userHasControl != true -> CloudFiles.Result.Failed("no_control")
            else -> withContext(Dispatchers.IO) {
                runCatching {
                    files.upload({ cr.openInputStream(uri) ?: throw java.io.IOException("no stream") }, name, size, dir) { p -> t.progress = p }
                }.getOrElse { CloudFiles.Result.Failed("other") }
            }
        }
        t.ok = r is CloudFiles.Result.Ok
        t.result = if (r is CloudFiles.Result.Failed) r.reason else "ok"
        feed.poke()
    }
}

private fun startDownload(ctx: Context, resource: String, feed: WindowFeed, path: String, name: String) {
    val t = TransferUi(CloudTransfer.safeName(name), up = false)
    feed.transfer = t
    LiveWindows.scope.launch {
        val files = AgentRuntime.cloudHub.files(resource)
        val r = if (files == null) CloudFiles.Result.Failed("machine_closed") else withContext(Dispatchers.IO) {
            runCatching { saveToDownloads(ctx, t.name) { out -> files.download(path, out) { p -> t.progress = p } } }.getOrElse { CloudFiles.Result.Failed("other") }
        }
        t.ok = r is CloudFiles.Result.Ok
        t.result = if (r is CloudFiles.Result.Failed) r.reason else "ok"
    }
}

/**
 * Writes into Downloads/Saqr through MediaStore (Android 10+, no permission), or the app's own Downloads folder on
 * Android 8–9. The entry stays pending (invisible) until the checksum passed, and is removed when it did not.
 */
private suspend fun saveToDownloads(ctx: Context, name: String, write: suspend (java.io.OutputStream) -> CloudFiles.Result): CloudFiles.Result {
    val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"
    if (android.os.Build.VERSION.SDK_INT >= 29) {
        val cr = ctx.contentResolver
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
            put(android.provider.MediaStore.Downloads.MIME_TYPE, mime)
            put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/Saqr")
            put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = cr.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return CloudFiles.Result.Failed("other")
        val r = try { cr.openOutputStream(uri)?.use { write(it) } ?: CloudFiles.Result.Failed("other") } catch (e: Exception) { CloudFiles.Result.Failed("other") }
        if (r is CloudFiles.Result.Ok) {
            cr.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        } else runCatching { cr.delete(uri, null, null) }
        return r
    }
    val dir = ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: return CloudFiles.Result.Failed("other")
    val f = java.io.File(dir, name)
    val r = try { f.outputStream().use { write(it) } } catch (e: Exception) { CloudFiles.Result.Failed("other") }
    if (r !is CloudFiles.Result.Ok) f.delete()
    return r
}

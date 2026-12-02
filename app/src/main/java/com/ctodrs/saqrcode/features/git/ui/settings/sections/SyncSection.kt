package com.ctodrs.saqrcode.features.git.ui.settings.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.BuildConfig
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.SlashCommands
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.components.polite
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** v0.14.4 repository sync: the encrypted snapshot travels through the user's own private repo — or a file. */
@Composable
internal fun SyncSection() {
    val c = Saqr.colors
    val ctx = LocalContext.current
    val settings = SaqrApp.instance.settings
    val scope = rememberCoroutineScope()

    var pass by remember { mutableStateOf("") }
    var repoText by remember { mutableStateOf(settings.syncRepo) }
    var busyKind by remember { mutableStateOf<String?>(null) }
    var errRes by remember { mutableStateOf<Int?>(null) }
    var pushedRepo by remember { mutableStateOf<String?>(null) }
    var repoMissing by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<com.ctodrs.saqrcode.data.SyncPayload?>(null) }

    // The import-from-file picker lands in the same decrypt path as a pull.
    val filePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (com.ctodrs.saqrcode.data.SyncKit.passphraseProblem(pass) != null) {
            errRes = R.string.sync_pass_short; return@rememberLauncherForActivityResult
        }
        busyKind = "import"
        scope.launch {
            val text = withContext(kotlinx.coroutines.Dispatchers.IO) { syncReadText(ctx, uri) }
            busyKind = null
            val (payload, err) = syncOpenContainer(text, pass)
            if (payload != null) { errRes = null; pending = payload } else errRes = err
        }
    }

    var chatMsg by remember { mutableStateOf<String?>(null) }
    val chatsRoot = remember { java.io.File(ctx.filesDir, "chats") }
    val chatSave = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pw = pass
        scope.launch {
            val ok = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val text = com.ctodrs.saqrcode.data.ChatBackup.seal(chatsRoot, pw, System.currentTimeMillis())
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } != null
                }.getOrDefault(false)
            }
            chatMsg = ctx.getString(if (ok) R.string.chat_backup_done else R.string.chat_backup_fail)
        }
    }
    val chatOpen = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pw = pass
        scope.launch {
            val msg = withContext(kotlinx.coroutines.Dispatchers.IO) {
                val text = syncReadText(ctx, uri)
                try {
                    val r = com.ctodrs.saqrcode.data.ChatBackup.restore(chatsRoot, text.orEmpty(), pw)
                    ctx.getString(R.string.chat_restore_done, r.sessions, r.skipped)
                } catch (e: com.ctodrs.saqrcode.data.SyncException) {
                    ctx.getString(when (e.reason) { "short" -> R.string.sync_pass_short; "passphrase" -> R.string.sync_bad_pass; else -> R.string.sync_bad_container })
                }
            }
            chatMsg = msg
        }
    }

    fun tokenAndSlug(): Pair<String, Pair<String, String>>? {
        val tok = settings.githubToken
        if (tok == null) { errRes = R.string.sync_needs_account; return null }
        val owner = settings.accounts.github?.login.orEmpty()
        val slug = com.ctodrs.saqrcode.data.SyncKit.repoSlug(repoText, owner)
        if (slug == null || slug.second.isBlank()) { errRes = R.string.sync_bad_repo; return null }
        return tok to slug
    }

    fun failOf(e: Exception) {
        when (e) {
            is com.ctodrs.saqrcode.data.SyncException -> errRes = when (e.reason) {
                "short" -> R.string.sync_pass_short
                "passphrase" -> R.string.sync_bad_pass
                else -> R.string.sync_bad_container
            }
            is com.ctodrs.saqrcode.services.git.GhException -> when (e.code) {
                404 -> { repoMissing = true; errRes = R.string.sync_missing_repo }
                403 -> errRes = R.string.sync_no_scope
                else -> errRes = R.string.sync_net_fail
            }
            else -> errRes = R.string.sync_net_fail
        }
    }

    fun push() {
        errRes = null
        if (com.ctodrs.saqrcode.data.SyncKit.passphraseProblem(pass) != null) { errRes = R.string.sync_pass_short; return }
        val (tok, slug) = tokenAndSlug() ?: return
        busyKind = "push"
        scope.launch {
            val res = runCatching {
                withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val client = com.ctodrs.saqrcode.data.SyncClient(tok)
                    val payload = com.ctodrs.saqrcode.data.SyncKit.snapshot(
                        settings, android.os.Build.MODEL, BuildConfig.VERSION_NAME, System.currentTimeMillis())
                    val container = com.ctodrs.saqrcode.data.SyncKit.seal(payload, pass)
                    val sha = client.headSha(slug.first, slug.second)
                    client.put(slug.first, slug.second, container, "sync: encrypted Saqr snapshot", sha)
                }
            }
            busyKind = null
            res.fold(onSuccess = {
                pushedRepo = slug.second; repoMissing = false
                settings.syncRepo = repoText.trim(); settings.syncAt = System.currentTimeMillis()
                android.widget.Toast.makeText(ctx, ctx.getString(R.string.sync_pushed, slug.second), android.widget.Toast.LENGTH_SHORT).show()
            }, onFailure = { failOf(it as Exception) })
        }
    }

    fun pull() {
        errRes = null
        if (com.ctodrs.saqrcode.data.SyncKit.passphraseProblem(pass) != null) { errRes = R.string.sync_pass_short; return }
        val (tok, slug) = tokenAndSlug() ?: return
        busyKind = "pull"
        scope.launch {
            val res = runCatching {
                withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.ctodrs.saqrcode.data.SyncClient(tok).get(slug.first, slug.second)
                }
            }
            busyKind = null
            res.fold(onSuccess = { body ->
                repoMissing = false
                try {
                    val p = com.ctodrs.saqrcode.data.SyncKit.open(body, pass)
                    if (p != null) { errRes = null; pending = p } else errRes = R.string.sync_bad_container
                } catch (e: com.ctodrs.saqrcode.data.SyncException) {
                    errRes = when (e.reason) { "passphrase" -> R.string.sync_bad_pass; else -> R.string.sync_bad_container }
                }
            }, onFailure = { failOf(it as Exception) })
        }
    }

    fun createAndPush() {
        val (tok, slug) = tokenAndSlug() ?: return
        busyKind = "create"
        scope.launch {
            val res = runCatching {
                withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.ctodrs.saqrcode.data.SyncClient(tok).createPrivateRepo(slug.second)
                }
            }
            busyKind = null
            res.fold(onSuccess = {
                android.widget.Toast.makeText(ctx, ctx.getString(R.string.sync_created, slug.second), android.widget.Toast.LENGTH_SHORT).show()
                push()
            }, onFailure = { e ->
                if (e is com.ctodrs.saqrcode.services.git.GhException && e.code == 422) {
                    // The name is taken — if it's the user's own repo, a plain push will do.
                    errRes = R.string.sync_repo_exists
                } else failOf(e as Exception)
            })
        }
    }

    fun share() {
        errRes = null
        if (com.ctodrs.saqrcode.data.SyncKit.passphraseProblem(pass) != null) { errRes = R.string.sync_pass_short; return }
        val payload = com.ctodrs.saqrcode.data.SyncKit.snapshot(
            settings, android.os.Build.MODEL, BuildConfig.VERSION_NAME, System.currentTimeMillis())
        val container = com.ctodrs.saqrcode.data.SyncKit.seal(payload, pass)
        runCatching {
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_SUBJECT, "saqr-sync.saqrsync")
                putExtra(android.content.Intent.EXTRA_TEXT, container)
            }
            ctx.startActivity(android.content.Intent.createChooser(send, null))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
        Text(stringResource(R.string.sync_desc), style = Saqr.type.caption, color = c.text2)
        Text(stringResource(R.string.sync_whats_in), style = Saqr.type.micro, color = c.text3)
        SaqrField(
            pass, { pass = it }, label = stringResource(R.string.sync_passphrase),
            visual = PasswordVisualTransformation(), supporting = stringResource(R.string.sync_pass_hint),
        )
        SaqrField(
            repoText, { repoText = it }, label = stringResource(R.string.sync_repo),
            supporting = stringResource(R.string.sync_repo_hint),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
            SaqrButton(
                if (busyKind == "push" || busyKind == "create") stringResource(R.string.sync_tag_pushing) else stringResource(R.string.sync_push),
                { push() }, icon = Lucide.CloudUpload, enabled = busyKind == null, variant = ButtonVariant.Text,
            )
            SaqrButton(
                if (busyKind == "pull" || busyKind == "import") stringResource(R.string.sync_tag_pulling) else stringResource(R.string.sync_pull),
                { pull() }, icon = Lucide.ArrowDownToLine, enabled = busyKind == null, variant = ButtonVariant.Text,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
            SaqrButton(stringResource(R.string.sync_share), { share() }, icon = Lucide.ArrowUpFromLine, enabled = busyKind == null, variant = ButtonVariant.Text)
            SaqrButton(stringResource(R.string.sync_import), { filePicker.launch(arrayOf("*/*")) }, icon = Lucide.HardDrive, enabled = busyKind == null, variant = ButtonVariant.Text)
        }
        Text(stringResource(R.string.chat_backup_desc), style = Saqr.type.micro, color = c.text3)
        Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
            SaqrButton(stringResource(R.string.chat_backup), {
                if (com.ctodrs.saqrcode.data.SyncKit.passphraseProblem(pass) != null) errRes = R.string.sync_pass_short
                else { errRes = null; chatSave.launch(com.ctodrs.saqrcode.data.ChatBackup.FILE_NAME) }
            }, icon = Lucide.ArrowUpFromLine, enabled = busyKind == null, variant = ButtonVariant.Text)
            SaqrButton(stringResource(R.string.chat_restore), {
                if (com.ctodrs.saqrcode.data.SyncKit.passphraseProblem(pass) != null) errRes = R.string.sync_pass_short
                else { errRes = null; chatOpen.launch(arrayOf("*/*")) }
            }, icon = Lucide.HardDrive, enabled = busyKind == null, variant = ButtonVariant.Text)
        }
        chatMsg?.let { Text(it, style = Saqr.type.micro, color = c.text2, modifier = Modifier.polite()) }
        if (settings.accounts.github == null) {
            Text(stringResource(R.string.sync_needs_account), style = Saqr.type.micro, color = c.text3)
        }
        if (settings.syncAt > 0L) {
            Text(stringResource(R.string.sync_last, syncFmt(settings.syncAt)), style = Saqr.type.micro, color = c.text3)
        }
        pushedRepo?.let {
            Text(stringResource(R.string.sync_pushed, it), style = Saqr.type.micro, color = c.success, modifier = Modifier.polite())
        }

        pending?.let { p ->
            val saved = com.ctodrs.saqrcode.designsystem.theme.ThemeStudio.decodePacks(p.themes["saved"].orEmpty()).size
            val cmds = com.ctodrs.saqrcode.core.agent.SlashCommands.decode(p.commandsJson).size
            val packs = com.ctodrs.saqrcode.data.SaqrPackCodec.decodePacks(p.packsJson).size
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2)
                    .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(Radius.sm)).padding(Sp.md),
                verticalArrangement = Arrangement.spacedBy(Sp.sm),
            ) {
                Text(
                    stringResource(R.string.sync_snapshot_from, p.device.ifBlank { "—" }, syncFmt(p.createdAt)),
                    style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1,
                )
                Text(stringResource(R.string.sync_counts, p.settings.size, saved, cmds, packs), style = Saqr.type.micro, color = c.text2)
                Text(stringResource(R.string.sync_apply_warn), style = Saqr.type.micro, color = c.warning)
                SaqrButton(stringResource(R.string.sync_apply), {
                    val a = com.ctodrs.saqrcode.data.SyncKit.apply(p, settings)
                    settings.syncAt = System.currentTimeMillis()
                    pending = null
                    android.widget.Toast.makeText(
                        ctx,
                        ctx.getString(R.string.sync_applied, a.settings, a.themes, a.commands, a.packs) +
                            (if (a.hasSkillNews) "\n" + ctx.getString(R.string.sync_applied_skills, a.skills, a.skillsRefused) else ""),
                        if (a.hasSkillNews) android.widget.Toast.LENGTH_LONG else android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }, icon = Lucide.Check)
            }
        }
        if (repoMissing) {
            SaqrButton(stringResource(R.string.sync_create_repo), { createAndPush() }, icon = Lucide.ExternalLink, enabled = busyKind == null, variant = ButtonVariant.Text)
        }
        errRes?.let { Text(stringResource(it), style = Saqr.type.caption, color = c.danger, modifier = Modifier.polite()) }
    }
}
private fun syncFmt(ms: Long): String =
    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(ms))
/** One text read of a picked document, or null (the caller refuses honestly). */
private fun syncReadText(ctx: android.content.Context, uri: android.net.Uri): String? = runCatching {
    ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
}.getOrNull()
/** File-import path = pull path: decrypt with the same passphrase, parse strictly. */
private fun syncOpenContainer(text: String?, pass: String): Pair<com.ctodrs.saqrcode.data.SyncPayload?, Int> {
    if (text.isNullOrBlank()) return null to R.string.sync_bad_container
    return try {
        val p = com.ctodrs.saqrcode.data.SyncKit.open(text, pass)
        if (p == null) null to R.string.sync_bad_container else p to 0
    } catch (e: com.ctodrs.saqrcode.data.SyncException) {
        null to when (e.reason) {
            "short" -> R.string.sync_pass_short
            "passphrase" -> R.string.sync_bad_pass
            else -> R.string.sync_bad_container
        }
    }
}

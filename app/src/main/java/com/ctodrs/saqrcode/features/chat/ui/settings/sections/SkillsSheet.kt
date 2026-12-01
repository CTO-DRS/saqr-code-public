package com.ctodrs.saqrcode.features.chat.ui.settings.sections
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.skills.InstalledSkill
import com.ctodrs.saqrcode.core.agent.skills.SkillManager
import com.ctodrs.saqrcode.core.agent.skills.SkillSource
import com.ctodrs.saqrcode.data.GalleryEntry
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.SaqrSheet
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SkillsSheet(ui: SkillsUi, onDismiss: () -> Unit) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val arabic = LocalLayoutDirection.current == LayoutDirection.Rtl
    val installer = rememberSkillInstaller(ui)
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var detailId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    // SAF save: the JSON waiting for the user's chosen file
    var toSave by remember { mutableStateOf<String?>(null) }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val text = toSave
        toSave = null
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null }.getOrDefault(false)
            }
            toastOf(ctx, if (ok) R.string.skills_saved_file else R.string.skills_save_failed)
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { r ->
                        val buf = CharArray(SkillManager.MAX_RAW_CHARS + 1)
                        val n = r.read(buf)
                        if (n <= 0) "" else String(buf, 0, n)
                    }
                }.getOrNull()
            }
            installer.install(text.orEmpty(), SkillSource.FILE) { ok -> if (ok) toastOf(ctx, R.string.skills_installed_toast) }
        }
    }

    val shown = remember(ui.installed, query, category) { SkillManager.search(ui.installed, query, category) }
    val cats = remember(ui.installed) { SkillManager.categories(ui.installed) }
    val gallery = remember { ui.gallery() }
    val galleryNewer: (InstalledSkill) -> GalleryEntry? = { s ->
        gallery.firstOrNull { e -> e.pack?.id == s.packId && e.pack.skills.any { it.id == s.skill.id && SkillManager.newerIn(s, listOf(it)) != null } }
    }

    SaqrSheet(onDismiss) {
        Row(Modifier.padding(bottom = Sp.md), verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.Sparkles, size = 20.dp, tint = c.accentText)
            Spacer(Modifier.width(Sp.sm))
            Text(stringResource(R.string.skills_title), style = Saqr.type.title2, color = c.text1)
            Spacer(Modifier.width(Sp.sm))
            Tag(ui.installed.size.toString(), color = c.text2)
        }
        Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            SaqrField(query, { query = it }, placeholder = stringResource(R.string.skills_search))
            if (cats.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(stringResource(R.string.skills_all), category == null) { category = null }
                    cats.forEach { cat -> FilterChip(cat, category == cat) { category = if (category == cat) null else cat } }
                }
            }
            if (ui.installed.isEmpty()) Text(stringResource(R.string.skills_none), style = Saqr.type.caption, color = c.text3)
            else if (shown.isEmpty()) Text(stringResource(R.string.skills_no_match), style = Saqr.type.caption, color = c.text3)
            shown.forEach { s ->
                SkillRow(s, arabic, galleryNewer(s) != null, onOpen = { detailId = s.skill.id }, onEnabled = { ui.onEnabled(s.skill.id, it) })
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                SaqrButton(stringResource(R.string.skills_import_file), { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, icon = Lucide.Upload, variant = ButtonVariant.Text)
                SaqrButton(stringResource(R.string.skills_export_all), {
                    val ex = SkillManager.exportBundle(ui.installed)
                    if (ex == null) toastOf(ctx, R.string.skills_nothing_to_export)
                    else {
                        android.widget.Toast.makeText(ctx, ctx.getString(R.string.skills_exported_n, ex.exported, ex.skippedPrivate), android.widget.Toast.LENGTH_SHORT).show()
                        shareText(ctx, "saqr-skills.saqrpack", ex.json)
                    }
                }, icon = Lucide.ArrowUpFromLine, variant = ButtonVariant.Text)
                SaqrButton(stringResource(R.string.skills_new), { creating = true }, icon = Lucide.Plus, variant = ButtonVariant.Text)
            }
        }
    }

    detailId?.let { id ->
        val s = ui.installed.firstOrNull { it.skill.id == id }
        if (s == null) detailId = null
        else SkillDetails(
            s = s, arabic = arabic, newer = galleryNewer(s), ui = ui, installer = installer,
            onSave = { json, name -> toSave = json; saver.launch(name) },
            onDismiss = { detailId = null },
        )
    }
    if (creating) NewSkillDialog(ui, onDismiss = { creating = false })
}

@Composable
internal fun FilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = Saqr.colors
    Box(
        Modifier.clip(RoundedCornerShape(Radius.sm))
            .background(if (selected) c.accentSoft else c.surface2)
            .border(1.dp, if (selected) c.accent else c.border, RoundedCornerShape(Radius.sm))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) { Text(text, style = Saqr.type.micro, color = if (selected) c.accentText else c.text2) }
}

@Composable
internal fun SkillRow(s: InstalledSkill, arabic: Boolean, updatable: Boolean, onOpen: () -> Unit, onEnabled: (Boolean) -> Unit) {
    val c = Saqr.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2)
            .border(1.dp, if (updatable) c.accent.copy(alpha = 0.45f) else c.border, RoundedCornerShape(Radius.sm))
            .clickable(onClick = onOpen).padding(horizontal = Sp.md, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(s.skill.displayName(arabic), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (s.private) Tag(stringResource(R.string.skills_private), color = c.warning)
                if (updatable) Tag(stringResource(R.string.skills_update_available), color = c.accentText, dot = true)
            }
            Text(
                buildString {
                    append("v").append(s.skill.version).append("  ·  ").append(s.skill.category)
                    if (s.rating > 0) append("  ·  ").append("★".repeat(s.rating))
                    append("  ·  $").append(s.skill.id)
                },
                style = Saqr.type.micro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(stringResource(R.string.skills_uses, s.uses), style = Saqr.type.micro, color = c.text3)
        }
        SaqrSwitch(s.enabled, onEnabled)
    }
}

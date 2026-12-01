package com.ctodrs.saqrcode.features.chat.ui.settings.sections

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.components.polite
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi
import com.ctodrs.saqrcode.shared.util.toast
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** v0.14.3 community gallery: browse the public index, search Arabic-aware, install in one tap. */
@Composable
internal fun GallerySection(ui: AgentSettingsUi) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    val settings = SaqrApp.instance.settings
    val scope = rememberCoroutineScope()

    // The cache decodes keyed on the fetch stamp: fresh fetch → re-decode; a pack install
    // (which bumps the settings version but not the stamp) never re-decodes underneath.
    var index by remember(settings.galleryFetchedAt) {
        mutableStateOf(com.ctodrs.saqrcode.data.GalleryKit.parseIndex(settings.galleryCache))
    }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var fromCache by remember { mutableStateOf(settings.galleryFetchedAt > 0L) }
    var errRes by remember { mutableStateOf<Int?>(null) }

    // First visit with nothing cached: fetch once automatically — browsing is one tap.
    LaunchedEffect(Unit) {
        if (settings.galleryFetchedAt == 0L && settings.galleryCache.isEmpty()) {
            loading = true
            val (body, at, code) = fetchIndex()
            loading = false
            val parsed = applyFetch(body, at, code)
            if (parsed != null) {
                index = parsed; fromCache = false
                settings.galleryCache = body; settings.galleryFetchedAt = at
            } else errRes = fetchErrorRes(code)
        }
    }

    fun refresh() {
        loading = true; errRes = null
        scope.launch {
            val (body, at, code) = fetchIndex()
            loading = false
            val parsed = applyFetch(body, at, code)
            if (parsed != null) {
                index = parsed; fromCache = false
                settings.galleryCache = body; settings.galleryFetchedAt = at
            } else errRes = fetchErrorRes(code)
        }
    }

    val shown = remember(index, query) {
        com.ctodrs.saqrcode.data.GalleryKit.search(index?.entries ?: emptyList(), query)
    }
    val installed = com.ctodrs.saqrcode.data.GalleryKit.installedIds(ui.packs, ui.skills.installed)
    val installer = rememberSkillInstaller(ui.skills)

    Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
        Text(stringResource(R.string.gallery_desc), style = Saqr.type.caption, color = c.text2)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
            SaqrButton(
                if (loading) stringResource(R.string.gallery_loading) else stringResource(R.string.gallery_refresh),
                { refresh() }, icon = Lucide.RefreshCw, enabled = !loading, variant = ButtonVariant.Text,
            )
            Text(
                stringResource(R.string.gallery_count, shown.size),
                style = Saqr.type.micro, color = c.text3,
            )
        }
        SaqrField(query, { query = it }, placeholder = stringResource(R.string.gallery_search))
        shown.forEach { e ->
            val isInstalled = e.id in installed
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2)
                    .border(1.dp, if (isInstalled) c.accent.copy(alpha = 0.45f) else c.border, RoundedCornerShape(Radius.sm))
                    .padding(horizontal = Sp.md, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            e.nameAr.ifBlank { e.name },
                            style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1,
                        )
                        Text(
                            if (e.nameAr.isNotBlank()) e.name else e.description,
                            style = Saqr.type.micro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val updatable = isInstalled && com.ctodrs.saqrcode.data.GalleryKit.updateAvailable(e, ui.packs, ui.skills.installed)
                    if (updatable) Tag(stringResource(R.string.skills_update_available), color = c.accentText, dot = true)
                    else if (isInstalled) Tag(stringResource(R.string.gallery_installed), color = c.success, dot = true)
                }
                // v0.18 optional entry fields: version, skills, rating (display only), permissions, checksum
                val meta = buildList {
                    if (e.version.isNotBlank()) add("v" + e.version)
                    if (e.skillCount > 0) add(stringResource(R.string.skills_gallery_skills, e.skillCount))
                    e.rating?.let { add(stringResource(R.string.skills_gallery_rating, String.format(java.util.Locale.ROOT, "%.1f", it), e.ratingCount)) }
                }
                if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), style = Saqr.type.micro, color = c.text3, maxLines = 1)
                if (e.permissions.isNotEmpty()) {
                    Text(stringResource(R.string.skills_gallery_perms, e.permissions.joinToString(", ")),
                        style = Saqr.type.micro, color = c.text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                when (e.integrity) {
                    com.ctodrs.saqrcode.data.GalleryEntry.Integrity.OK -> Tag(stringResource(R.string.skills_gallery_verified), color = c.success, dot = true)
                    com.ctodrs.saqrcode.data.GalleryEntry.Integrity.MISMATCH -> Tag(stringResource(R.string.skills_gallery_mismatch), color = c.danger, dot = true)
                    com.ctodrs.saqrcode.data.GalleryEntry.Integrity.NONE -> Unit
                }
                if (e.description.isNotBlank() && e.nameAr.isNotBlank()) {
                    Text(e.description, style = Saqr.type.micro, color = c.text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    buildString {
                        if (e.author.isNotBlank()) append(stringResource(R.string.gallery_by, e.author))
                        if (e.tags.isNotEmpty()) {
                            if (isNotEmpty()) append("  ·  ")
                            append(e.tags.joinToString(" · "))
                        }
                    },
                    style = Saqr.type.micro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    val updatable = isInstalled && com.ctodrs.saqrcode.data.GalleryKit.updateAvailable(e, ui.packs, ui.skills.installed)
                    SaqrButton(
                        stringResource(when {
                            updatable -> R.string.skills_update
                            isInstalled -> R.string.gallery_reinstall
                            else -> R.string.gallery_install
                        }),
                        {
                            // v0.18: the gallery's SHA-256 (when listed) must match, and updates show their changelog first
                            installer.install(e.packJson, com.ctodrs.saqrcode.core.agent.skills.SkillSource.GALLERY, e.sha256,
                                onRefused = { errRes = R.string.gallery_install_failed }) { ok ->
                                if (ok) {
                                    errRes = null
                                    val skillsOnly = e.pack?.templateRef.isNullOrBlank() && e.pack?.files.isNullOrEmpty()
                                    toast(ctx, if (skillsOnly) R.string.skills_installed_toast else R.string.gallery_installed_toast)
                                }
                            }
                        },
                        icon = if (updatable) Lucide.RefreshCw else Lucide.Package, variant = ButtonVariant.Text,
                    )
                    if (e.changelogUrl.isNotBlank()) SaqrButton(stringResource(R.string.skills_gallery_changelog), {
                        runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(e.changelogUrl))) }
                    }, icon = Lucide.ExternalLink, variant = ButtonVariant.Text)
                }
            }
        }
        if (index != null && shown.isEmpty()) {
            Text(stringResource(R.string.gallery_empty), style = Saqr.type.caption, color = c.text3)
        }
        if (index == null && !loading && errRes == null) {
            Text(stringResource(R.string.gallery_empty_all), style = Saqr.type.caption, color = c.text3)
        }
        if (settings.galleryFetchedAt > 0L) {
            Text(
                stringResource(
                    R.string.gallery_updated,
                    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                        .format(java.util.Date(settings.galleryFetchedAt)),
                ) + if (fromCache) "  ·  " + stringResource(R.string.gallery_cached) else "",
                style = Saqr.type.micro, color = c.text3,
            )
        }
        errRes?.let { Text(stringResource(it), style = Saqr.type.caption, color = c.danger, modifier = Modifier.polite()) }
        SaqrButton(stringResource(R.string.gallery_contribute), {
            runCatching {
                ctx.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(com.ctodrs.saqrcode.data.GalleryKit.REPO_URL))
                )
            }
        }, icon = Lucide.ExternalLink, variant = ButtonVariant.Text)
    }
}
/** One anonymous GET of the raw index: (body, wall-clock on success, http code on failure). */
private suspend fun fetchIndex(): Triple<String, Long, Int> =
    withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val body = com.ctodrs.saqrcode.data.GalleryClient().fetch()
            Triple(body, System.currentTimeMillis(), 200)
        }.getOrElse { e ->
            Triple("", 0L, if (e is com.ctodrs.saqrcode.services.git.GhException) e.code else -1)
        }
    }
/** Applies a fetch: null when the body could not become a usable index (caller shows the error). */
private fun applyFetch(
    body: String,
    at: Long,
    code: Int,
): com.ctodrs.saqrcode.data.GalleryIndex? {
    if (code != 200) return null
    return com.ctodrs.saqrcode.data.GalleryKit.parseIndex(body)
}
/** A readable error for the failed fetch: 404 names the missing index, everything else is the network. */
private fun fetchErrorRes(code: Int): Int = when (code) {
    404 -> R.string.gallery_no_index
    else -> R.string.gallery_fetch_fail
}

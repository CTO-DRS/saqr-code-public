package com.ctodrs.saqrcode.features.settings.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.settings.presentation.AppSettingsUi
import com.ctodrs.saqrcode.shared.util.toast
import kotlinx.coroutines.launch

@Composable
internal fun ThemeStudioCard(ui: AppSettingsUi) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    val haptics = com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics()
    var mood by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var genPack by remember { mutableStateOf<com.ctodrs.saqrcode.designsystem.theme.ThemePack?>(null) }
    var importJson by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()

    fun apply(p: com.ctodrs.saqrcode.designsystem.theme.ThemePack) {
        ui.onApplyPack(p)
        haptics.perform(com.ctodrs.saqrcode.designsystem.theme.HapticKind.CONFIRM)
    }

    // v0.12.1: image → theme. The bitmap is down-sampled in-process; the palette itself
    // is extracted offline by ImagePalette (histogram + saturation pick) in milliseconds.
    val imgPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; err = null
        val pack = runCatching {
            val px = imagePixels(ctx, uri) ?: error("decode")
            com.ctodrs.saqrcode.designsystem.theme.ImagePalette.packFromImage(
                px, ctx.getString(R.string.studio_image_theme), "From image", ctx.getString(R.string.studio_image_mood),
            )
        }.getOrNull()
        busy = false
        genPack = pack
        if (pack != null) haptics.perform(com.ctodrs.saqrcode.designsystem.theme.HapticKind.POP)
        else err = R.string.studio_image_fail
    }

    Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
        LabeledIcon(Lucide.Sparkles, stringResource(R.string.studio_section))
        Text(stringResource(R.string.studio_packs), style = Saqr.type.caption, color = c.text2)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            com.ctodrs.saqrcode.designsystem.theme.ThemeStudio.builtins.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { p ->
                        PackChip(p, Modifier.weight(1f), active = ui.activePackId == p.id) {
                            apply(p); toast(ctx, R.string.studio_applied)
                        }
                    }
                }
            }
        }
        if (ui.savedPacks.isNotEmpty()) {
            Text(stringResource(R.string.studio_saved_packs), style = Saqr.type.caption, color = c.text2)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ui.savedPacks.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2)
                            .border(1.dp, if (ui.activePackId == p.id) c.accent.copy(alpha = 0.5f) else c.border, RoundedCornerShape(Radius.sm))
                            .padding(horizontal = Sp.md, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1)
                            Text(p.nameEn.ifBlank { p.mood }, style = Saqr.type.micro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        ColorDot(p.colors.accent); Spacer(Modifier.width(4.dp)); ColorDot(p.colors.bg)
                        Spacer(Modifier.width(Sp.sm))
                        Box(Modifier.minimumInteractiveComponentSize().size(30.dp).clip(CircleShape).clickable(role = Role.Button) { ui.onCopyPack(p) }, contentAlignment = Alignment.Center) {
                            SIcon(Lucide.Copy, size = 14.dp, tint = c.text3, contentDescription = stringResource(R.string.studio_copy))
                        }
                        Box(Modifier.minimumInteractiveComponentSize().size(30.dp).clip(CircleShape).clickable(role = Role.Button) { ui.onDeletePack(p.id) }, contentAlignment = Alignment.Center) {
                            SIcon(Lucide.Trash2, size = 14.dp, tint = c.danger, contentDescription = stringResource(R.string.delete))
                        }
                        Box(Modifier.minimumInteractiveComponentSize().size(30.dp).clip(CircleShape).clickable(role = Role.Button) { apply(p); toast(ctx, R.string.studio_applied) }, contentAlignment = Alignment.Center) {
                            SIcon(Lucide.Check, size = 15.dp, tint = c.accentText, contentDescription = stringResource(R.string.studio_apply))
                        }
                    }
                }
            }
        }
        SaqrField(mood, { mood = it; err = null }, label = stringResource(R.string.studio_mood), placeholder = "غروب على الكورنيش")
        Row(horizontalArrangement = Arrangement.spacedBy(Sp.xs), verticalAlignment = Alignment.CenterVertically) {
            SaqrButton(
                stringResource(if (busy) R.string.studio_generating else R.string.studio_generate),
                {
                    busy = true; err = null
                    scope.launch {
                        val r = ui.generateTheme(mood)
                        busy = false
                        genPack = r.getOrNull()
                        if (genPack == null) err = R.string.studio_bad_json
                    }
                },
                icon = Lucide.Sparkles, enabled = !busy && mood.isNotBlank(),
            )
            SaqrButton(stringResource(R.string.studio_from_image), { imgPicker.launch("image/*") }, icon = Lucide.Image, enabled = !busy, variant = ButtonVariant.Text)
        }
        genPack?.let { p ->
            PreviewRow(p,
                onApply = { apply(p); toast(ctx, R.string.studio_applied) },
                onSave = { ui.onSavePack(p); toast(ctx, R.string.studio_saved) },
                onCopy = { ui.onCopyPack(p) })
        }
        SaqrField(importJson, { importJson = it }, label = stringResource(R.string.studio_import), placeholder = "{\"name\":…}", mono = true)
        SaqrButton(stringResource(R.string.studio_import_apply), {
            val p = com.ctodrs.saqrcode.designsystem.theme.ThemePack.fromJson(importJson)
            if (p != null) { apply(p); toast(ctx, R.string.studio_applied); err = null } else err = R.string.studio_bad_json
        }, icon = Lucide.Upload, variant = ButtonVariant.Text)
        err?.let { Text(stringResource(it), style = Saqr.type.caption, color = c.danger) }
    }
}
@Composable
private fun PackChip(p: com.ctodrs.saqrcode.designsystem.theme.ThemePack, modifier: Modifier, active: Boolean, onClick: () -> Unit) {
    val c = Saqr.colors
    Column(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(Radius.sm))
            .background(if (active) c.accentSoft else c.surface2)
            .border(1.dp, if (active) c.accent.copy(alpha = 0.55f) else c.border, RoundedCornerShape(Radius.sm))
            .clickable(onClick = onClick).padding(horizontal = Sp.md, vertical = 6.dp),
    ) {
        Text(p.name, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.nameEn, style = Saqr.type.micro, color = c.text3, maxLines = 1, modifier = Modifier.weight(1f))
            ColorDot(p.colors.accent); Spacer(Modifier.width(4.dp)); ColorDot(p.colors.bg)
        }
    }
}
@Composable
private fun ColorDot(argb: Int) {
    val c = Saqr.colors
    Box(Modifier.size(12.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color(argb)).border(1.dp, c.border, CircleShape))
}
@Composable
private fun PreviewRow(p: com.ctodrs.saqrcode.designsystem.theme.ThemePack, onApply: () -> Unit, onSave: () -> Unit, onCopy: () -> Unit) {
    val c = Saqr.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface2)
            .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(Radius.sm)).padding(Sp.md),
        verticalArrangement = Arrangement.spacedBy(Sp.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.name, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1)
                Text(p.nameEn.ifBlank { p.mood }, style = Saqr.type.micro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            ColorDot(p.colors.bg); Spacer(Modifier.width(4.dp)); ColorDot(p.colors.surface1); Spacer(Modifier.width(4.dp)); ColorDot(p.colors.accent)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Sp.xs)) {
            SaqrButton(stringResource(R.string.studio_apply), onApply, icon = Lucide.Check)
            SaqrButton(stringResource(R.string.studio_save), onSave, icon = Lucide.Save, variant = ButtonVariant.Text)
            SaqrButton(stringResource(R.string.studio_copy), onCopy, icon = Lucide.Copy, variant = ButtonVariant.Text)
        }
    }
}
/** v0.12.1: decodes a picked image into a small pixel array (≤128px on the long side). */
private fun imagePixels(ctx: android.content.Context, uri: android.net.Uri): IntArray? = runCatching {
    val src = android.graphics.BitmapFactory.decodeStream(ctx.contentResolver.openInputStream(uri)) ?: error("decode")
    val maxSide = 128
    val scale = maxOf(1, maxOf(src.width, src.height) / maxSide)
    val bmp = if (scale > 1) android.graphics.Bitmap.createScaledBitmap(src, src.width / scale, src.height / scale, true) else src
    val px = IntArray(bmp.width * bmp.height)
    bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
    if (bmp !== src) bmp.recycle()
    if (src != bmp) src.recycle()
    px
}.getOrNull()

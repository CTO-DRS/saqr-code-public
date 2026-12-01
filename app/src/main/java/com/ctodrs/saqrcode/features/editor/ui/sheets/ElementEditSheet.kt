package com.ctodrs.saqrcode.features.editor.ui.sheets

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.ElementContext
import com.ctodrs.saqrcode.core.agent.ImageMath
import com.ctodrs.saqrcode.core.agent.ImagePart
import com.ctodrs.saqrcode.core.agent.PickedElement
import com.ctodrs.saqrcode.core.agent.PickerJs
import com.ctodrs.saqrcode.core.agent.PickerSecurity
import com.ctodrs.saqrcode.core.agent.SourceLocator
import com.ctodrs.saqrcode.core.agent.SourceMatch
import com.ctodrs.saqrcode.designsystem.components.EmptyState
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.SaqrSheet
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.data.ImageCodec
import com.ctodrs.saqrcode.features.editor.ui.components.PickResult
import com.ctodrs.saqrcode.features.ide.presentation.Pane
import com.ctodrs.saqrcode.features.ide.presentation.Workspace
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ElementEditSheet(r: PickResult, attachShot: Boolean, busy: Boolean, onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    var text by remember(r) { mutableStateOf("") }
    SaqrSheet(onDismiss) {
        ElementEditContent(r.el, r.match, r.locating, r.crop, attachShot, busy, text, { text = it }, { onSubmit(text) })
    }
}
/** The element summary + "What should change?" form. Stateless so it can be screenshot-tested. */
@Composable
fun ElementEditContent(
    el: PickedElement, match: SourceMatch?, locating: Boolean, crop: ImagePart?, attachShot: Boolean, busy: Boolean,
    text: String, onText: (String) -> Unit, onSubmit: () -> Unit,
) {
    val c = Saqr.colors
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
                SIcon(Lucide.Crosshair, size = 18.dp, tint = c.accentText)
            }
            Spacer(Modifier.width(Sp.md))
            Text(stringResource(R.string.pick_sheet_title), style = Saqr.type.title2, color = c.text1, modifier = Modifier.weight(1f))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text("<${el.tag}>", style = Saqr.type.monoSmall.copy(fontWeight = FontWeight.SemiBold), color = c.accentText,
                    modifier = Modifier.clip(CircleShape).background(c.surface2).border(1.dp, c.border, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp))
            }
        }

        // ---- summary card
        val shape = RoundedCornerShape(Radius.md)
        Column(Modifier.fillMaxWidth().clip(shape).background(c.surface2).border(1.dp, c.border, shape).padding(Sp.md),
            verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            Row(verticalAlignment = Alignment.Top) {
                if (crop != null) {
                    com.ctodrs.saqrcode.features.chat.ui.components.ImagePreview(crop, 110.dp, 76.dp)
                    Spacer(Modifier.width(Sp.md))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(el.selector, style = Saqr.type.monoSmall.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 2,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (match != null) {
                            FileTypeIcon(match.path.substringAfterLast('/'), 15.dp)
                            Spacer(Modifier.width(6.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(match.toString(), style = Saqr.type.monoSmall, color = c.accentText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            SIcon(Lucide.Search, size = 14.dp, tint = c.text3)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(if (locating) R.string.pick_locating else R.string.pick_source_none), style = Saqr.type.caption, color = c.text3, maxLines = 1)
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text("${el.w.toInt()} × ${el.h.toInt()}", style = Saqr.type.monoMicro, color = c.text3)
                    }
                }
            }
            if (el.text.isNotBlank()) {
                Text("“" + el.text.replace('\n', ' ').take(140) + "”", style = Saqr.type.bodySmall.copy(textDirection = TextDirection.Content),
                    color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            StyleChips(el.styles)
        }

        // ---- instruction
        SaqrField(text, onText, label = stringResource(R.string.pick_what_change), placeholder = stringResource(R.string.pick_placeholder), singleLine = false)
        QuickChips { onText((text.trimEnd() + " " + it).trimStart()) }
        if (!attachShot) Note(Lucide.Info, stringResource(R.string.pick_no_vision), c.text3)
        if (busy) Note(Lucide.TriangleAlert, stringResource(R.string.pick_busy), c.warning)
        SaqrButton(stringResource(R.string.pick_send), onSubmit, Modifier.fillMaxWidth(), icon = Lucide.ArrowUp, enabled = text.isNotBlank() && !busy)
        Spacer(Modifier.height(Sp.xs))
    }
}
@Composable
private fun Note(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SIcon(icon, size = 14.dp, tint = tint)
        Spacer(Modifier.width(6.dp))
        Text(text, style = Saqr.type.caption, color = tint)
    }
}
@Composable
private fun QuickChips(onPick: (String) -> Unit) {
    val c = Saqr.colors
    val chips = listOf(
        R.string.chip_color to R.string.chip_color_prompt, R.string.chip_size to R.string.chip_size_prompt,
        R.string.chip_text to R.string.chip_text_prompt, R.string.chip_delete to R.string.chip_delete_prompt,
        R.string.chip_move to R.string.chip_move_prompt,
    )
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
        chips.forEach { (label, prompt) ->
            val p = stringResource(prompt)
            Text(stringResource(label), style = Saqr.type.label, color = c.text1,
                modifier = Modifier.heightIn(min = 36.dp).clip(CircleShape).background(c.surface2).border(1.dp, c.border, CircleShape)
                    .clickable { onPick(p) }.padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
}
/** color / background as swatches, the rest as small mono chips. */
@Composable
private fun StyleChips(styles: Map<String, String>) {
    val c = Saqr.colors
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("color", "background", "font-size", "display").forEach { k ->
                val v = styles[k] ?: return@forEach
                Row(Modifier.clip(RoundedCornerShape(Radius.xs)).background(c.surface3.copy(alpha = 0.7f)).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    cssColor(v)?.let { col ->
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(col).border(1.dp, c.borderStrong, RoundedCornerShape(3.dp)))
                        Spacer(Modifier.width(5.dp))
                    }
                    Text("$k: " + (if (cssColor(v) != null) cssHex(v) else v.take(24)), style = Saqr.type.monoMicro, color = c.text2, maxLines = 1)
                }
            }
        }
    }
}
private val RGB = Regex("""rgba?\(\s*(\d+)[,\s]+(\d+)[,\s]+(\d+)(?:[,\s/]+([\d.]+))?\s*\)""")
/** `rgb(…)` / `rgba(…)` from getComputedStyle → Color; null when transparent or not a color. */
fun cssColor(v: String): Color? {
    val m = RGB.find(v) ?: return null
    val a = m.groupValues[4].toFloatOrNull() ?: 1f
    if (a == 0f) return null
    return Color(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt(), (a * 255).toInt().coerceIn(0, 255))
}
fun cssHex(v: String): String {
    val m = RGB.find(v) ?: return v
    return "#%02X%02X%02X".format(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
}

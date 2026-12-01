package com.ctodrs.saqrcode.features.ide.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.ide.domain.PaletteItem
import com.ctodrs.saqrcode.features.ide.domain.PaletteKind
import com.ctodrs.saqrcode.features.ide.domain.PaletteLogic

/** The command palette dialog: search box + ranked results from [com.ctodrs.saqrcode.features.ide.domain.PaletteLogic]. */
private fun PaletteKind.icon(): ImageVector = when (this) {
    PaletteKind.FILE -> Lucide.FileCode
    PaletteKind.COMMAND -> Lucide.Command
    PaletteKind.SETTING -> Lucide.Settings
    PaletteKind.SESSION -> Lucide.MessagesSquare
}

@Composable
fun CommandPaletteDialog(visible: Boolean, onDismiss: () -> Unit, items: List<PaletteItem>, onSelect: (PaletteItem) -> Unit) {
    if (!visible) return
    val c = Saqr.colors
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val results = remember(query, items) { PaletteLogic.search(query, items) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.lg))
                .background(c.surface1)
                .border(1.dp, c.borderStrong, RoundedCornerShape(Radius.lg))
                .imePadding()
                .navigationBarsPadding()
                .padding(vertical = Sp.md),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Sp.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SIcon(Lucide.Search, size = 17.dp, tint = c.accentText)
                Spacer(Modifier.width(Sp.md))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = Saqr.type.body.copy(color = c.text1),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { results.firstOrNull()?.let(onSelect) }),
                    decorationBox = { inner ->
                        Box(Modifier.heightIn(min = 30.dp), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text(stringResource(R.string.palette_hint), style = Saqr.type.body, color = c.text3)
                            inner()
                        }
                    },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                )
                Spacer(Modifier.width(Sp.sm))
                Box(
                    Modifier.heightIn(min = 26.dp).clip(RoundedCornerShape(8.dp)).background(c.surface3)
                        .clickable(onClick = onDismiss).padding(horizontal = Sp.sm),
                    contentAlignment = Alignment.Center,
                ) { Text("Esc", style = Saqr.type.monoMicro, color = c.text3) }
            }
            Spacer(Modifier.height(Sp.sm))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            if (results.isEmpty()) {
                Text(
                    stringResource(R.string.palette_no_results),
                    style = Saqr.type.body, color = c.text3,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Sp.lg, vertical = Sp.xl),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = Sp.xs),
                    modifier = Modifier.heightIn(max = 380.dp),
                ) {
                    items(results) { item ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onSelect(item) }
                                .padding(horizontal = Sp.lg, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                                    .background(if (item.kind == PaletteKind.COMMAND) c.accentSoft else c.surface2),
                                contentAlignment = Alignment.Center,
                            ) {
                                SIcon(item.kind.icon(), size = 15.dp, tint = if (item.kind == PaletteKind.COMMAND) c.accentText else c.text2)
                            }
                            Spacer(Modifier.width(Sp.md))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.title,
                                    style = if (item.kind == PaletteKind.FILE) Saqr.type.monoSmall else Saqr.type.label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                                    color = c.text1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.semantics { contentDescription = item.title },
                                )
                                if (item.subtitle.isNotBlank() && item.kind != PaletteKind.FILE) {
                                    Text(item.subtitle, style = Saqr.type.caption, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            SIcon(Lucide.CornerDownLeft, size = 13.dp, tint = c.text3.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }
}

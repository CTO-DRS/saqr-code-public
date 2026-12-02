package com.ctodrs.saqrcode.features.editor.ui.bars

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonSize
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.IconButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrIconButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.editor.domain.CodePalette
import com.ctodrs.saqrcode.features.editor.domain.FindReplace
import com.ctodrs.saqrcode.features.editor.domain.HighlightTransformation
import com.ctodrs.saqrcode.features.editor.domain.IncrementalHighlighter
import com.ctodrs.saqrcode.features.editor.domain.SyntaxHighlighter
import com.ctodrs.saqrcode.features.ide.presentation.OpenFile

/** Find-bar state kept per open file. */
internal class FindState {
    var open by mutableStateOf(false)
    var showReplace by mutableStateOf(false)
    var query by mutableStateOf("")
    var replacement by mutableStateOf("")
    var caseSensitive by mutableStateOf(false)
    var regex by mutableStateOf(false)
    var current by mutableIntStateOf(0)
    var replacedCount by mutableIntStateOf(-1)
    val options get() = FindReplace.Options(caseSensitive, regex)
}
@Composable
private fun ToggleChip(text: String, label: String, on: Boolean, onClick: () -> Unit) {
    val c = Saqr.colors
    Box(
        Modifier.size(width = 32.dp, height = 28.dp).clip(RoundedCornerShape(6.dp)).background(if (on) c.accentSoft else c.surface3)
            .clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Saqr.type.monoMicro, color = if (on) c.accentText else c.text2) }
}
@Composable
private fun FindField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier, error: Boolean = false, onEnter: () -> Unit) {
    val c = Saqr.colors
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = Saqr.type.monoSmall.copy(color = c.text1), cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onEnter() }, onDone = { onEnter() }),
        modifier = modifier.onPreviewKeyEvent { e ->
            if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) { onEnter(); true } else false
        },
        decorationBox = { inner ->
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).background(c.surface3).border(1.dp, if (error) c.danger else c.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = Sp.sm, vertical = 6.dp),
            ) {
                if (value.isEmpty()) Text(hint, style = Saqr.type.caption, color = c.text3)
                inner()
            }
        },
    )
}
@Composable
internal fun FindBar(
    find: FindState, result: FindReplace.Result, curIdx: Int, focus: FocusRequester,
    next: () -> Unit, prev: () -> Unit, replaceOne: () -> Unit, replaceAll: () -> Unit,
) {
    val c = Saqr.colors
    val count = result.matches.size
    Column(Modifier.fillMaxWidth().background(c.surface2).padding(horizontal = Sp.sm, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SaqrIconButton(if (find.showReplace) Lucide.ChevronDown else Lucide.ChevronRight, stringResource(R.string.find_toggle_replace), onClick = { find.showReplace = !find.showReplace }, variant = IconButtonVariant.Tool)
            FindField(find.query, { find.query = it; find.current = 0; find.replacedCount = -1 }, stringResource(R.string.find_hint),
                Modifier.weight(1f).focusRequester(focus), error = result.error != null, onEnter = next)
            ToggleChip("Aa", stringResource(R.string.find_case), find.caseSensitive) { find.caseSensitive = !find.caseSensitive }
            ToggleChip(".*", stringResource(R.string.find_regex), find.regex) { find.regex = !find.regex }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val status = when {
                result.error != null -> stringResource(R.string.find_invalid_regex)
                find.replacedCount >= 0 -> stringResource(R.string.replaced_n, find.replacedCount)
                find.query.isEmpty() -> ""
                count == 0 -> stringResource(R.string.find_no_results)
                else -> stringResource(R.string.find_count, curIdx + 1, count) + if (count >= FindReplace.MAX_MATCHES) "+" else ""
            }
            Text(status, style = Saqr.type.micro, color = if (result.error != null || (count == 0 && find.query.isNotEmpty())) c.danger else c.text3,
                modifier = Modifier.weight(1f).padding(start = Sp.sm))
            SaqrIconButton(Lucide.ArrowUp, stringResource(R.string.find_prev), onClick = prev, variant = IconButtonVariant.Tool, enabled = count > 0)
            SaqrIconButton(Lucide.ArrowDown, stringResource(R.string.find_next), onClick = next, variant = IconButtonVariant.Tool, enabled = count > 0)
            SaqrIconButton(Lucide.X, stringResource(R.string.find_close), onClick = { find.open = false }, variant = IconButtonVariant.Tool)
        }
        if (find.showReplace) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FindField(find.replacement, { find.replacement = it }, stringResource(R.string.replace_hint), Modifier.weight(1f), onEnter = replaceOne)
            SaqrButton(stringResource(R.string.replace_one), onClick = replaceOne, enabled = curIdx >= 0, variant = ButtonVariant.Secondary, size = ButtonSize.Small)
            SaqrButton(stringResource(R.string.replace_all), onClick = replaceAll, enabled = count > 0, variant = ButtonVariant.Secondary, size = ButtonSize.Small)
        }
    }
}

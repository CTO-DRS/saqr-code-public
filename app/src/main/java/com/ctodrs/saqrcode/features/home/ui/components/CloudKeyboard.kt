package com.ctodrs.saqrcode.features.home.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.cloud.CloudInput
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonSize
import com.ctodrs.saqrcode.designsystem.components.buttons.IconButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrIconButton
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Saqr

/**
 * v0.2.13 · the cloud computer's keyboard: sticky Ctrl/Alt/Shift/Super, the shortcut strip, the key row and a text
 * line with paste from the phone. Used inline under the card's picture, in full screen, and in the popup's sheet.
 * It only reports what to send; the window sends it to the machine in order.
 */
@Composable
fun CloudKeyboard(
    mods: CloudInput.Mods,
    onMods: (CloudInput.Mods) -> Unit,
    /** An xdotool key name, modifiers already applied. */
    onKey: (String) -> Unit,
    onType: (String) -> Unit,
    onPaste: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Saqr.colors
    var text by remember { mutableStateOf("") }
    fun key(k: String) { onKey(mods.combo(k)); onMods(mods.afterUse()) }
    fun sendText() {
        val t = text.trim(); if (t.isEmpty()) return
        val combo = CloudInput.textAsCombo(t, mods)
        if (combo != null) { onKey(combo); onMods(mods.afterUse()) } else onType(t.take(500))
        text = ""
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // sticky modifiers + shortcuts in one compact strip
        val modsHint = stringResource(R.string.cw_mods)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.semantics { stateDescription = modsHint }) {
            items(CloudInput.Mod.entries, key = { "m" + it.key }) { m ->
                val latch = mods.of(m)
                KeyCap(
                    m.label + if (latch == CloudInput.Latch.LOCKED) " •" else "",
                    selected = latch != CloudInput.Latch.OFF, locked = latch == CloudInput.Latch.LOCKED,
                ) { onMods(mods.tap(m)) }
            }
            item(key = "sep") { Box(Modifier.padding(horizontal = 2.dp).widthIn(min = 1.dp).heightIn(min = 32.dp).background(c.border)) }
            items(CloudInput.COMBOS, key = { "c" + it.second }) { (label, k) -> KeyCap(label, subtle = true) { onKey(k); onMods(mods.afterUse()) } }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CloudInput.KEYS, key = { "k" + it.second }) { (label, k) -> KeyCap(label) { key(k) } }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(c.surface1)
                    .border(1.dp, if (mods.any) c.accent.copy(alpha = 0.6f) else c.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.isEmpty()) Text(
                    if (mods.any) mods.combo("…") else stringResource(R.string.window_type_hint),
                    style = Saqr.type.bodySmall, color = c.text3, maxLines = 1,
                )
                BasicTextField(
                    text, { text = it }, singleLine = true, textStyle = Saqr.type.bodySmall.copy(color = c.text1),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendText() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            SaqrIconButton(Lucide.ClipboardPaste, stringResource(R.string.window_paste), onPaste, variant = IconButtonVariant.Header)
            SaqrIconButton(Lucide.CornerDownLeft, stringResource(R.string.window_send), { if (text.isBlank()) key("Return") else sendText() },
                variant = IconButtonVariant.Header, active = true)
        }
    }
}

/** One key: 48dp tall touch target, a raised cap; [selected] = a held modifier, [locked] = held until tapped again. */
@Composable
private fun KeyCap(label: String, selected: Boolean = false, locked: Boolean = false, subtle: Boolean = false, onClick: () -> Unit) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.heightIn(min = 48.dp).widthIn(min = 44.dp).padding(vertical = 4.dp).clip(shape)
            .background(when { locked -> c.accent; selected -> c.accentSoft; subtle -> c.surface1; else -> c.surface2 })
            .border(1.dp, if (selected) c.accent.copy(alpha = 0.7f) else c.border, shape)
            .pressable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), maxLines = 1,
            color = when { locked -> c.onAccent; selected -> c.accentText; else -> c.text1 },
        )
    }
}

/** The keyboard in a bottom sheet (the popup window's ⌨ and a two-finger tap open it). */
@Composable
fun CloudKeyboardSheet(
    mods: CloudInput.Mods, onMods: (CloudInput.Mods) -> Unit, onKey: (String) -> Unit, onType: (String) -> Unit,
    onPaste: () -> Unit, onDismiss: () -> Unit,
) {
    com.ctodrs.saqrcode.designsystem.components.SaqrSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            Text(stringResource(R.string.cw_keyboard), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = Saqr.colors.text1,
                modifier = Modifier.weight(1f))
            SaqrIconButton(Lucide.X, stringResource(R.string.window_close), onDismiss, variant = IconButtonVariant.Ghost, size = ButtonSize.Small)
        }
        CloudKeyboard(mods, onMods, onKey, onType, onPaste)
    }
}

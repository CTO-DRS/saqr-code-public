package com.ctodrs.saqrcode.designsystem.components
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

@Composable
fun SaqrSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Saqr.colors
    val haptics = com.ctodrs.saqrcode.designsystem.theme.rememberSaqrHaptics()
    Switch(
        checked, { haptics.perform(com.ctodrs.saqrcode.designsystem.theme.HapticKind.TICK); onChange(it) },
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, checkedBorderColor = c.accent,
            uncheckedThumbColor = c.text3, uncheckedTrackColor = c.surface3, uncheckedBorderColor = c.borderStrong,
        ),
    )
}

/** Styled single/multi-line field matching the design system (no M3 outline). */
@Composable
fun SaqrField(
    value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    label: String? = null, placeholder: String? = null, singleLine: Boolean = true,
    mono: Boolean = false, visual: VisualTransformation = VisualTransformation.None,
    keyboard: KeyboardOptions = KeyboardOptions.Default, trailing: (@Composable () -> Unit)? = null,
    supporting: String? = null, isError: Boolean = false,
) {
    val c = Saqr.colors
    val style: TextStyle = (if (mono) Saqr.type.mono else Saqr.type.body).copy(color = c.text1)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) Text(label, style = Saqr.type.caption.copy(fontWeight = FontWeight.Medium), color = c.text2)
        val shape = RoundedCornerShape(Radius.md)
        // v0.1.98: the field lights up with the accent while focused
        val focusSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val focused by focusSrc.collectIsFocusedAsState()
        val edge by animateColorAsState(when { isError -> c.danger; focused -> c.accent.copy(alpha = 0.85f); else -> c.border }, label = "fieldEdge")
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape).background(c.surface3.copy(alpha = if (c.isDark) 0.6f else 0.7f))
                .then(if (focused) Modifier.background(c.accentSoft.copy(alpha = c.accentSoft.alpha * 0.5f)) else Modifier)
                .border(if (focused) 1.5.dp else 1.dp, edge, shape).padding(horizontal = Sp.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value, onChange, Modifier.weight(1f).padding(vertical = Sp.md), textStyle = style, singleLine = singleLine,
                visualTransformation = visual, keyboardOptions = keyboard, cursorBrush = SolidColor(c.accent), interactionSource = focusSrc,
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty() && placeholder != null)
                            Text(placeholder, style = (if (placeholder.any { it in '\u0600'..'\u06FF' }) Saqr.type.bodySmall else style).copy(color = c.text3),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        inner()
                    }
                },
            )
            trailing?.invoke()
        }
        if (supporting != null) Text(supporting, style = Saqr.type.caption, color = if (isError) c.danger else c.text3)
    }
}

/** Segmented control (e.g. theme / language). */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Saqr.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).background(c.surface3.copy(alpha = 0.6f))
            .border(1.dp, c.border, RoundedCornerShape(Radius.sm)).padding(3.dp),
    ) {
        options.forEachIndexed { i, o ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(Radius.sm - 3.dp))
                    .background(if (sel) c.surface1 else Color.Transparent)
                    .then(if (sel) Modifier.background(Brush.verticalGradient(listOf(c.accentSoft, Color.Transparent))) else Modifier) // v0.1.98
                    .then(if (sel) Modifier.border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(Radius.sm - 3.dp)) else Modifier)
                    .clickable { onSelect(i) }
                    .semantics(mergeDescendants = true) {
                        role = androidx.compose.ui.semantics.Role.RadioButton
                        this.selected = sel
                    },
                contentAlignment = Alignment.Center,
            ) { Text(o, style = if (sel) Saqr.type.label.copy(fontWeight = FontWeight.SemiBold) else Saqr.type.label, color = if (sel) c.accentText else c.text2, maxLines = 1) }
        }
    }
}

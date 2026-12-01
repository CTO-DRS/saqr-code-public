package com.ctodrs.saqrcode.designsystem.components
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.designsystem.theme.Saqr

@Composable
fun DiffChip(added: Int?, removed: Int?) {
    val c = Saqr.colors
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (added != null && added > 0) Chip("+$added", c.diffAdd, c.diffAddBg)
        if (removed != null && removed > 0) Chip("−$removed", c.diffDel, c.diffDelBg)
    }
}

@Composable
fun Chip(text: String, fg: Color, bg: Color, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 6.dp, vertical = 1.dp)) {
        Text(text, style = Saqr.type.monoMicro.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr), color = fg, maxLines = 1)
    }
}

/** Arabic-Indic → Latin digits, so numbers read the same everywhere in the UI (as in most Gulf tech products). */
fun String.latinDigits(): String = buildString(length) {
    for (ch in this@latinDigits) append(if (ch in '\u0660'..'\u0669') '0' + (ch - '\u0660') else if (ch in '\u06F0'..'\u06F9') '0' + (ch - '\u06F0') else ch)
}

/** A tag chip with optional leading dot. */
@Composable
fun Tag(text: String, color: Color = Saqr.colors.text2, dot: Boolean = false, modifier: Modifier = Modifier) {
    val c = Saqr.colors
    Row(
        modifier.clip(CircleShape).background(c.surface2).border(1.dp, c.border, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) { Box(Modifier.size(6.dp).clip(CircleShape).background(color)); Spacer(Modifier.width(6.dp)) }
        Text(text, style = Saqr.type.micro, color = color, maxLines = 1)
    }
}

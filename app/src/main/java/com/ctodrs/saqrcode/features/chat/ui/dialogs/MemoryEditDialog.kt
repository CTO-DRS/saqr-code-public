package com.ctodrs.saqrcode.features.chat.ui.dialogs

import android.text.format.DateUtils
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.AgentSession
import com.ctodrs.saqrcode.core.agent.MemoryBank
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.ui.sheets.kindLabel

@Composable
internal fun MemoryEditDialog(
    title: String,
    key: String, onKey: (String) -> Unit,
    value: String, onValue: (String) -> Unit,
    kind: MemoryBank.Kind, onKind: (MemoryBank.Kind) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    valid: Boolean,
) {
    val c = Saqr.colors
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.BookMarked, size = 24.dp, tint = c.accentText) },
        title = { Text(title, style = Saqr.type.title2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                SaqrField(key, onKey, label = stringResource(R.string.memory_key), placeholder = stringResource(R.string.memory_key_ph))
                SaqrField(value, onValue, label = stringResource(R.string.memory_value), placeholder = stringResource(R.string.memory_value_ph), singleLine = false)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryBank.Kind.entries.forEach { k ->
                        val sel = k == kind
                        Box(
                            Modifier.clip(RoundedCornerShape(Radius.sm))
                                .background(if (sel) c.accentSoft else c.surface2)
                                .border(1.dp, if (sel) c.accent else c.border, RoundedCornerShape(Radius.sm))
                                .clickable { onKind(k) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) { Text(kindLabel(k), style = Saqr.type.micro, color = if (sel) c.accentText else c.text2) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = onSave) { Text(stringResource(R.string.save), color = if (valid) c.accentText else c.text3) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}

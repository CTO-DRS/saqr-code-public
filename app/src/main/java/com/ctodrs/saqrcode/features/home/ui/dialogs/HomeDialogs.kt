package com.ctodrs.saqrcode.features.home.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.ctodrs.saqrcode.data.SaqrPack
import com.ctodrs.saqrcode.data.Template
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.home.presentation.templateGallery
import com.ctodrs.saqrcode.designsystem.components.errorLine

@Composable
fun CreateProjectDialog(initial: Template, onDismiss: () -> Unit, onCreate: (String, Template) -> Result<*>) {
    val c = Saqr.colors
    var name by remember { mutableStateOf("") }
    var tpl by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        title = { Text(stringResource(R.string.new_project), style = Saqr.type.title2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                SaqrField(name, { name = it; error = null }, label = stringResource(R.string.project_name), placeholder = "my-app",
                    isError = error != null, supporting = error)
                Text(stringResource(R.string.template), style = Saqr.type.caption.copy(fontWeight = FontWeight.Medium), color = c.text2)
                templateGallery.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                        row.forEach { t ->
                            val sel = tpl == t.template
                            Row(
                                Modifier.weight(1f).heightIn(min = 46.dp).clip(RoundedCornerShape(Radius.sm))
                                    .background(if (sel) c.accentSoft else c.surface2)
                                    .border(1.dp, if (sel) c.accent.copy(alpha = 0.55f) else c.border, RoundedCornerShape(Radius.sm))
                                    .pressable { tpl = t.template }.padding(horizontal = Sp.md),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FileTypeIcon(t.icon, 18.dp)
                                Spacer(Modifier.width(Sp.sm))
                                Text(stringResource(t.title), style = Saqr.type.caption.copy(fontWeight = FontWeight.Medium),
                                    color = if (sel) c.text1 else c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            SaqrButton(stringResource(R.string.create), enabled = name.isNotBlank(), onClick = { onCreate(name, tpl).onFailure { error = errorLine(it) } })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}
/** v0.14: create a project from an installed skill pack — the pack files (template + rules) are written as-is. */
@Composable
fun CreatePackDialog(pack: SaqrPack, onDismiss: () -> Unit, onCreate: (String, SaqrPack) -> Result<*>) {
    val c = Saqr.colors
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        title = { Text(stringResource(R.string.new_project), style = Saqr.type.title2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                SaqrField(name, { name = it; error = null }, label = stringResource(R.string.project_name), placeholder = "my-app",
                    isError = error != null, supporting = error)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(RoundedCornerShape(Radius.sm)).background(c.accentSoft), contentAlignment = Alignment.Center) {
                        SIcon(Lucide.Package, size = 16.dp, tint = c.accentText)
                    }
                    Spacer(Modifier.width(Sp.sm))
                    Column {
                        Text(pack.description.ifBlank { pack.name }, style = Saqr.type.caption, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (pack.templateRef.isNotBlank()) {
                            Text(stringResource(R.string.pack_template_of, pack.templateRef), style = Saqr.type.micro, color = c.text3)
                        }
                    }
                }
            }
        },
        confirmButton = {
            SaqrButton(stringResource(R.string.create), enabled = name.isNotBlank(), onClick = { onCreate(name, pack).onFailure { error = errorLine(it) } })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}

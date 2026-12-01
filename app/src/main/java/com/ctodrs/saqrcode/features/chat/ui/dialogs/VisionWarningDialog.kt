package com.ctodrs.saqrcode.features.chat.ui.dialogs

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.ImagePart
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.data.ImageCodec
import com.ctodrs.saqrcode.features.chat.presentation.ltr

/** The selected model has no image input: offer a vision model, sending text only, or cancel. */
@Composable
fun VisionWarningDialog(model: String, suggestion: String?, onSwitch: (String) -> Unit, onTextOnly: () -> Unit, onDismiss: () -> Unit) {
    val c = Saqr.colors
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.TriangleAlert, size = 24.dp, tint = c.warning) },
        title = { Text(stringResource(R.string.vision_warn_title), style = Saqr.type.title2) },
        text = {
            Text(stringResource(R.string.vision_warn_body, ltr(model)) + if (suggestion == null) "\n\n" + stringResource(R.string.vision_none_hint) else "",
                style = Saqr.type.body)
        },
        confirmButton = {
            if (suggestion != null) TextButton(onClick = { onSwitch(suggestion) }) {
                Text(stringResource(R.string.vision_switch, ltr(suggestion)), color = c.accentText)
            } else TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.accentText) }
        },
        dismissButton = {
            Row {
                if (suggestion != null) TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) }
                TextButton(onClick = onTextOnly) { Text(stringResource(R.string.vision_text_only), color = c.text2) }
            }
        },
    )
}

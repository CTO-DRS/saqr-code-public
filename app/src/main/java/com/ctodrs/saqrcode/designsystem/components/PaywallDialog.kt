package com.ctodrs.saqrcode.designsystem.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr

/** Small gate dialog opened when a free-tier limit is hit. */
@Composable
fun PaywallDialog(show: Boolean, onDismiss: () -> Unit, onOpenPaywall: () -> Unit, message: String? = null) {
    if (!show) return
    val c = Saqr.colors
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.Star, size = 24.dp, tint = c.accentText) },
        title = { Text(stringResource(R.string.paywall_gate_title), style = Saqr.type.title3, color = c.text1) },
        text = { Text(message ?: stringResource(R.string.paywall_gate_body), style = Saqr.type.body, color = c.text2) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onOpenPaywall() }) {
                Text(stringResource(R.string.paywall_gate_cta), color = c.accentText, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}

package com.ctodrs.saqrcode.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** One-time explanation of OEM battery killers (Infinix/XOS, Xiaomi…) with shortcuts to the right settings. */
@Composable
fun BatteryDialog(onDismiss: () -> Unit) {
    val c = Saqr.colors
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.BatteryCharging, size = 26.dp, tint = c.accentText) },
        title = { Text(stringResource(R.string.battery_title), style = Saqr.type.title2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                Text(stringResource(R.string.battery_body), style = Saqr.type.body, color = c.text1)
                Text(stringResource(R.string.battery_oem), style = Saqr.type.bodySmall, color = c.text2)
                Row(Modifier.fillMaxWidth().padding(top = Sp.xs), horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton(stringResource(R.string.battery_settings), {
                        runCatching {
                            ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + ctx.packageName)))
                        }
                        onDismiss()
                    }, Modifier.weight(1f), variant = com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant.Secondary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                @android.annotation.SuppressLint("BatteryLife")
                val i = android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + ctx.packageName))
                runCatching { ctx.startActivity(i) }.onFailure {
                    runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
                onDismiss()
            }) { Text(stringResource(R.string.battery_allow), color = c.accentText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.later), color = c.text2) } },
    )
}

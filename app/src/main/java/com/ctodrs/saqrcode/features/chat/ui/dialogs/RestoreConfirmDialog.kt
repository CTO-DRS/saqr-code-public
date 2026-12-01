package com.ctodrs.saqrcode.features.chat.ui.dialogs

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.Budget
import com.ctodrs.saqrcode.core.agent.Checkpoints
import com.ctodrs.saqrcode.core.agent.ModelPrice
import com.ctodrs.saqrcode.core.agent.PriceTable
import com.ctodrs.saqrcode.core.agent.Usage
import com.ctodrs.saqrcode.designsystem.components.ProgressLine
import com.ctodrs.saqrcode.designsystem.components.latinDigits
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.formatDuration
import com.ctodrs.saqrcode.features.chat.presentation.formatTokens
import com.ctodrs.saqrcode.features.chat.presentation.formatUsd
import com.ctodrs.saqrcode.features.chat.presentation.ltr
import com.ctodrs.saqrcode.features.chat.ui.sheets.FileLine
import java.util.Locale

/** Confirm dialog listing the files a restore will revert / delete / skip. */
@Composable
fun RestoreConfirmDialog(point: Checkpoints.Point, plan: Checkpoints.Plan, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val c = Saqr.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface1,
        icon = { SIcon(Lucide.RotateCcw, size = 24.dp, tint = c.accentText) },
        title = { Text(stringResource(R.string.checkpoint_confirm_title), style = Saqr.type.title2) },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("“" + point.prompt + "”", style = Saqr.type.bodySmall.copy(textDirection = TextDirection.Content), color = c.text2,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(Sp.xs))
                if (plan.isEmpty) Text(stringResource(R.string.checkpoint_nothing), style = Saqr.type.bodySmall, color = c.text2)
                else Text(stringResource(R.string.checkpoint_confirm_body), style = Saqr.type.bodySmall, color = c.text1)
                plan.restored.forEach { FileLine(it, stringResource(R.string.cp_will_restore), c.accentText) }
                plan.deleted.forEach { FileLine(it, stringResource(R.string.cp_will_delete), c.danger) }
                plan.skipped.forEach { FileLine(it, stringResource(R.string.cp_skipped), c.text3) }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm, enabled = plan.changedCount > 0) { Text(stringResource(R.string.restore), color = if (plan.changedCount > 0) c.accentText else c.text3) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.text2) } },
    )
}

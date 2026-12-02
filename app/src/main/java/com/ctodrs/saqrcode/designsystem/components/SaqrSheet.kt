package com.ctodrs.saqrcode.designsystem.components

import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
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
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaqrSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val c = Saqr.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface1, contentColor = c.text1, scrimColor = c.bg.copy(alpha = 0.6f),
        // v0.1.98: rounder top, a slim accent-tinted handle
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(2.dp))
                .background(Brush.horizontalGradient(listOf(c.text3.copy(alpha = 0.5f), c.accent.copy(alpha = 0.7f), c.text3.copy(alpha = 0.5f)))))
        },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = Sp.lg, end = Sp.lg, bottom = Sp.xl)) { content() }
    }
}

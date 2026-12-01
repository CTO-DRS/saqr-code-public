package com.ctodrs.saqrcode.features.terminal.ui.bars

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.PrimaryButton
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.Spinner
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.JetBrainsMono
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.ide.presentation.Workspace
import com.ctodrs.saqrcode.services.terminal.LinuxEnv
import com.ctodrs.saqrcode.services.terminal.TermPalette
import com.ctodrs.saqrcode.services.terminal.TermRender
import com.ctodrs.saqrcode.services.terminal.TermRun
import com.termux.terminal.TerminalEmulator
import kotlinx.coroutines.launch

internal val EXTRA_KEYS = listOf("ESC", "TAB", "CTRL", "ALT", "↑", "↓", "←", "→", "^C", "^D", "^Z", "^L", "HOME", "END", "PGUP", "PGDN", "|", "-", "/", "~", "$")
@Composable
internal fun ChromeIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.minimumInteractiveComponentSize().size(30.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        SIcon(icon, size = 14.dp, tint = Color(0xFF8A919B), contentDescription = label)
    }
}
@Composable
internal fun ExtraKey(label: String, active: Boolean, onClick: () -> Unit) {
    val c = Saqr.colors
    Box(
        Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(8.dp)).background(if (active) c.accent else Color(0xFF15181D))
            .border(1.dp, if (active) c.accent else Color(0xFF262A31), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick).padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = Saqr.type.monoMicro, color = if (active) c.onAccent else Color(0xFFB5BCC6)) }
}

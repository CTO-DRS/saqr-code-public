package com.ctodrs.saqrcode.features.chat.ui.bars
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.PromptLibrary
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.ProviderBadge
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.domain.ChatKeys
import com.ctodrs.saqrcode.features.chat.presentation.ChatUiState
import com.ctodrs.saqrcode.features.chat.ui.components.ImageAction
import com.ctodrs.saqrcode.features.chat.ui.components.PendingImagesStrip
import com.ctodrs.saqrcode.features.chat.ui.sheets.PromptLibrarySheet

import androidx.compose.ui.focus.onFocusChanged
@Composable
internal fun Composer(
    state: ChatUiState, input: String, onInput: (String) -> Unit, onSend: () -> Unit, onStop: () -> Unit,
    onPickModel: (String) -> Unit, onManageProviders: () -> Unit,
    modelMenu: Boolean, setModelMenu: (Boolean) -> Unit,
    onImageAction: (ImageAction) -> Unit = {}, onRemoveImage: (Int) -> Unit = {},
    onMic: () -> Unit = {}, onMicLongPress: () -> Unit = {},
    onQueue: () -> Unit = {},
) {
    val c = Saqr.colors
    var library by remember { mutableStateOf(false) }
    if (library) PromptLibrarySheet(state.customCommands, { cmd -> library = false; onInput(PromptLibrary.insertion(cmd)) }, { library = false })
    val shape = RoundedCornerShape(Radius.xxl)
    var attach by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val edge = if (focused) c.accent.copy(alpha = 0.55f) else c.borderStrong.copy(alpha = 0.7f)
    Column(
        // sky design: the composer floats as a glassy pill with a soft shadow over the canvas
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = Sp.md, end = Sp.md, bottom = Sp.lg, top = Sp.xs)
            .shadow(18.dp, shape).clip(shape).background(c.glass).border(1.dp, edge, shape)
            .padding(start = Sp.md, end = Sp.md, top = Sp.md, bottom = Sp.sm),
    ) {
        if (state.pendingImages.isNotEmpty()) PendingImagesStrip(state.pendingImages, state.imageToCode, onRemoveImage)
        BasicTextField(
            input, onInput,
            Modifier.fillMaxWidth().heightIn(min = 30.dp, max = 168.dp).padding(horizontal = Sp.xs)
                .onFocusChanged { focused = it.isFocused }
                .chatKeys(state.running, (input.isNotBlank() || state.pendingImages.isNotEmpty()) && state.ready, onSend, onStop),
            textStyle = Saqr.type.body.copy(color = c.text1, textDirection = TextDirection.Content),
            cursorBrush = SolidColor(c.accent), maxLines = 7,
            decorationBox = { inner ->
                Box {
                    if (input.isEmpty()) Text(stringResource(if (state.imageToCode) R.string.image_to_code_hint else R.string.ask_agent_hint), style = Saqr.type.body, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            },
        )
        Spacer(Modifier.height(Sp.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                Box(Modifier.minimumInteractiveComponentSize().size(40.dp).pressable { attach = true }.clip(CircleShape).background(c.surface2).border(1.dp, c.border, CircleShape),
                    contentAlignment = Alignment.Center) { SIcon(Lucide.Plus, size = 20.dp, tint = c.text1, contentDescription = stringResource(R.string.attach_file)) }
                DropdownMenu(attach, { attach = false }, Modifier.heightIn(max = 420.dp).background(c.surface2)) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.prompt_library), style = Saqr.type.label, color = c.text1) },
                        leadingIcon = { SIcon(Lucide.Sparkles, size = 18.dp, tint = c.accentText) },
                        onClick = { attach = false; library = true },
                    )
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(stringResource(R.string.image_to_code), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                                Text(stringResource(R.string.image_to_code_desc), style = Saqr.type.caption, color = c.text3)
                            }
                        },
                        leadingIcon = { SIcon(Lucide.ScanEye, size = 18.dp, tint = c.accentText) },
                        onClick = { attach = false; onImageAction(ImageAction.IMAGE_TO_CODE) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.attach_image), style = Saqr.type.label, color = c.text1) },
                        leadingIcon = { SIcon(Lucide.Image, size = 18.dp, tint = c.text2) },
                        onClick = { attach = false; onImageAction(ImageAction.PICK) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.take_photo), style = Saqr.type.label, color = c.text1) },
                        leadingIcon = { SIcon(Lucide.Camera, size = 18.dp, tint = c.text2) },
                        onClick = { attach = false; onImageAction(ImageAction.CAMERA) },
                    )
                    HorizontalDivider(color = c.border)
                    Text(stringResource(R.string.attach_file), style = Saqr.type.caption, color = c.text3, modifier = Modifier.padding(horizontal = Sp.lg, vertical = Sp.xs))
                    val files = remember(attach) { if (attach) state.projectFiles() else emptyList() }
                    files.forEach { f ->
                        DropdownMenuItem(
                            text = { Text(f, style = Saqr.type.monoSmall, color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { FileTypeIcon(f.substringAfterLast('/'), 18.dp) },
                            onClick = { attach = false; onInput((input.trimEnd() + " @" + f + " ").trimStart()) },
                        )
                    }
                }
            }
            Spacer(Modifier.width(Sp.sm))
            Box(Modifier.weight(1f, fill = false)) {
                Row(
                    Modifier.heightIn(min = 40.dp).pressable { setModelMenu(true) }.clip(CircleShape).background(c.surface2).border(1.dp, c.border, CircleShape)
                        .padding(start = 6.dp, end = Sp.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProviderBadge(state.providerId, 28.dp)
                    Spacer(Modifier.width(Sp.sm))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(state.model.ifBlank { "—" }, style = Saqr.type.label, color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 170.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    SIcon(Lucide.ChevronDown, size = 16.dp, tint = c.text3)
                }
                DropdownMenu(modelMenu, { setModelMenu(false) }, Modifier.background(c.surface2)) {
                    state.models.forEach { m ->
                        DropdownMenuItem(
                            text = { Text(m, style = Saqr.type.label, color = c.text1) },
                            trailingIcon = { if (m == state.model) SIcon(Lucide.Check, size = 16.dp, tint = c.accentText) },
                            onClick = { setModelMenu(false); onPickModel(m) },
                        )
                    }
                    HorizontalDivider(color = c.border)
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.manage_providers), style = Saqr.type.label, color = c.text1) },
                        leadingIcon = { SIcon(Lucide.Settings, size = 16.dp) },
                        onClick = { setModelMenu(false); onManageProviders() },
                    )
                }
            }
            Spacer(Modifier.weight(0.001f).widthIn(min = Sp.sm))
            val showMic = !state.running && state.pendingImages.isEmpty() && (input.isEmpty() || state.voice.listening)
            if (showMic) {
                MicButton(state.voice, onMic, onMicLongPress)
                Spacer(Modifier.width(Sp.sm))
            }
            if (state.running && input.isNotBlank() && state.ready) {
                val qd = stringResource(R.string.queue_next)
                Box(Modifier.minimumInteractiveComponentSize().size(42.dp).pressable(onClick = onQueue), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                        SIcon(Lucide.ArrowUp, size = 18.dp, tint = c.onAccent, contentDescription = qd + (if (state.queued > 0) " (" + state.queued + ")" else ""))
                    }
                }
                Spacer(Modifier.width(Sp.sm))
            }
            SendButton(running = state.running, enabled = (input.isNotBlank() || state.pendingImages.isNotEmpty()) && state.ready, onSend = onSend, onStop = onStop)
        }
    }
}

// ---------------------------------------------------------------- plan pill (used by the top bar)
/** Wave E: Ctrl/Cmd+Enter sends, Esc stops (see [ChatKeys]); everything else is left to the text field. */
internal fun Modifier.chatKeys(running: Boolean, canSend: Boolean, onSend: () -> Unit, onStop: () -> Unit): Modifier =
    this.onPreviewKeyEvent { e ->
        if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val action = ChatKeys.decide(
            ctrlOrMeta = e.isCtrlPressed || e.isMetaPressed,
            enter = e.key == androidx.compose.ui.input.key.Key.Enter || e.key == androidx.compose.ui.input.key.Key.NumPadEnter,
            escape = e.key == androidx.compose.ui.input.key.Key.Escape,
            running = running, canSend = canSend,
        )
        when (action) {
            ChatKeys.Action.SEND -> { onSend(); true }
            ChatKeys.Action.STOP -> { onStop(); true }
            ChatKeys.Action.NONE -> false
        }
    }

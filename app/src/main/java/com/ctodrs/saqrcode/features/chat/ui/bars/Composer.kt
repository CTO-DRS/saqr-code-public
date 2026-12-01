package com.ctodrs.saqrcode.features.chat.ui.bars

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.sp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.PromptLibrary
import com.ctodrs.saqrcode.core.agent.SlashCommand
import com.ctodrs.saqrcode.core.agent.SlashCommands
import com.ctodrs.saqrcode.designsystem.components.Spinner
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
import com.ctodrs.saqrcode.features.chat.presentation.VoiceUi
import com.ctodrs.saqrcode.features.chat.ui.components.ImageAction
import com.ctodrs.saqrcode.features.chat.ui.components.PendingImagesStrip
import com.ctodrs.saqrcode.features.chat.ui.sheets.PromptLibrarySheet

/** "Listening… (العربية)" with a level meter, above the composer while dictating. */
@Composable
internal fun ListeningBar(v: VoiceUi) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.md)
    val pulse by animateFloatAsState(v.level, tween(120), label = "lvl")
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Sp.md, vertical = Sp.xs).clip(shape).background(c.accentSoft)
            .border(1.dp, c.accent.copy(alpha = 0.35f), shape).padding(horizontal = Sp.md, vertical = Sp.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(c.danger))
        Spacer(Modifier.width(Sp.sm))
        Text(stringResource(R.string.voice_listening), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
        Spacer(Modifier.width(6.dp))
        Text("· " + stringResource(if (v.lang.startsWith("ar")) R.string.lang_ar else R.string.lang_en), style = Saqr.type.caption, color = c.text2, maxLines = 1)
        Spacer(Modifier.weight(1f))
        // five bars that follow the microphone level
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(0.45f, 0.8f, 1f, 0.7f, 0.4f).forEach { k ->
                Box(Modifier.width(3.dp).height((6 + 16 * (0.15f + 0.85f * pulse) * k).dp).clip(RoundedCornerShape(2.dp)).background(c.accent))
            }
        }
        Spacer(Modifier.width(Sp.sm))
        Text(stringResource(R.string.voice_tap_stop), style = Saqr.type.caption, color = c.text3, maxLines = 1)
    }
}
/** Popup list of slash commands while the input is "/…" (no space yet). */
@Composable
internal fun SlashPopup(commands: List<SlashCommand>, onPick: (SlashCommand) -> Unit) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Sp.md, vertical = Sp.xs).clip(shape).background(c.surface1)
            .border(1.dp, c.accent.copy(alpha = 0.35f), shape).heightIn(max = 288.dp).verticalScroll(rememberScrollState())
            .padding(vertical = Sp.xs),
    ) {
        commands.forEach { cmd ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { onPick(cmd) }.padding(horizontal = Sp.md, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text("/" + cmd.name, style = Saqr.type.mono.copy(fontWeight = FontWeight.SemiBold), color = c.accentText, maxLines = 1)
                }
                cmd.aliases.firstOrNull()?.let {
                    Spacer(Modifier.width(6.dp))
                    Text("/$it", style = Saqr.type.caption, color = c.text3, maxLines = 1)
                }
                Spacer(Modifier.width(Sp.md))
                Text(slashDescription(cmd), style = Saqr.type.caption.copy(textDirection = TextDirection.Content), color = c.text2,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
    }
}
@Composable
fun slashDescription(cmd: SlashCommand): String = if (!cmd.builtin) cmd.template.lineSequence().first().take(80) else stringResource(when (cmd.name) {
    SlashCommands.FIX -> R.string.slash_fix
    SlashCommands.EXPLAIN -> R.string.slash_explain
    SlashCommands.LEARN -> R.string.slash_learn
    SlashCommands.TEST -> R.string.slash_test
    SlashCommands.REVIEW -> R.string.slash_review
    SlashCommands.PLAN -> R.string.slash_plan
    SlashCommands.CLEAR -> R.string.slash_clear
    SlashCommands.MODEL -> R.string.slash_model
    SlashCommands.COMMIT -> R.string.slash_commit
    SlashCommands.REFACTOR -> R.string.slash_refactor
    SlashCommands.DOCS -> R.string.slash_docs
    SlashCommands.PERF -> R.string.slash_perf
    SlashCommands.SECURE -> R.string.slash_secure
    SlashCommands.DEBUG -> R.string.slash_debug
    else -> R.string.slash_custom
})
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
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = Sp.md, end = Sp.md, bottom = Sp.md, top = Sp.xs)
            .clip(shape).background(c.surface1).border(1.dp, c.borderStrong.copy(alpha = 0.7f), shape)
            .padding(start = Sp.md, end = Sp.md, top = Sp.md, bottom = Sp.sm),
    ) {
        if (state.pendingImages.isNotEmpty()) PendingImagesStrip(state.pendingImages, state.imageToCode, onRemoveImage)
        BasicTextField(
            input, onInput,
            Modifier.fillMaxWidth().heightIn(min = 30.dp, max = 168.dp).padding(horizontal = Sp.xs)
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
/** Mic: tap to dictate / stop, long-press to switch Arabic ↔ English. Shows the language it will use. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MicButton(v: VoiceUi, onTap: () -> Unit, onLongPress: () -> Unit) {
    val c = Saqr.colors
    val ring by animateFloatAsState(if (v.listening) 1f + 0.15f * v.level else 1f, tween(120), label = "ring")
    val desc = stringResource(if (v.listening) R.string.voice_stop else R.string.voice_start)
    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
        if (v.listening) Box(Modifier.size(42.dp).scale(ring).clip(CircleShape).background(c.accent.copy(alpha = 0.22f)))
        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .background(if (v.listening) c.accent else c.surface2)
                .border(1.dp, if (v.listening) c.accent else c.border, CircleShape)
                .combinedClickable(onClick = onTap, onLongClick = onLongPress, onClickLabel = desc),
            contentAlignment = Alignment.Center,
        ) {
            if (v.listening) Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(c.onAccent))
            else SIcon(Lucide.Mic, size = 19.dp, tint = if (v.available) c.text1 else c.text3, contentDescription = desc)
        }
        // tiny language badge (ع / EN) in the corner
        Box(Modifier.align(Alignment.BottomEnd).clip(CircleShape).background(c.surface1)
            .border(1.dp, c.accent.copy(alpha = 0.6f), CircleShape).padding(horizontal = 4.dp, vertical = 1.dp)) {
            Text(if (v.lang.startsWith("ar")) "ع" else "EN",
                style = Saqr.type.micro.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 11.sp), color = c.accentText, maxLines = 1)
        }
    }
}
@Composable
private fun SendButton(running: Boolean, enabled: Boolean, onSend: () -> Unit, onStop: () -> Unit) {
    val c = Saqr.colors
    if (running) {
        Box(Modifier.minimumInteractiveComponentSize().size(42.dp).pressable(onClick = onStop), contentAlignment = Alignment.Center) {
            Spinner(42.dp, c.accent, 2.dp)
            Box(Modifier.size(34.dp).clip(CircleShape).background(c.surface3), contentAlignment = Alignment.Center) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(c.text1))
            }
        }
    } else {
        Box(
            Modifier.minimumInteractiveComponentSize().size(42.dp).pressable(enabled, onClick = onSend).clip(CircleShape)
                .background(if (enabled) Brush.verticalGradient(listOf(c.accent, Color(0xFF2BA596))) else SolidColor(c.surface3)),
            contentAlignment = Alignment.Center,
        ) { SIcon(Lucide.ArrowUp, size = 20.dp, tint = if (enabled) c.onAccent else c.text3, contentDescription = stringResource(R.string.send)) }
    }
}

// ---------------------------------------------------------------- plan pill (used by the top bar)
/** Wave E: Ctrl/Cmd+Enter sends, Esc stops (see [ChatKeys]); everything else is left to the text field. */
private fun Modifier.chatKeys(running: Boolean, canSend: Boolean, onSend: () -> Unit, onStop: () -> Unit): Modifier =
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

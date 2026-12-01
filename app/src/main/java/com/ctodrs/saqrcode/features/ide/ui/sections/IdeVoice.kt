package com.ctodrs.saqrcode.features.ide.ui.sections

import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.Budget
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.Checkpoints
import com.ctodrs.saqrcode.core.agent.ImagePart
import com.ctodrs.saqrcode.core.agent.SlashCommand
import com.ctodrs.saqrcode.core.agent.SlashCommands
import com.ctodrs.saqrcode.core.agent.SlashContext
import com.ctodrs.saqrcode.core.agent.Stack
import com.ctodrs.saqrcode.core.agent.StackDetector
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.core.agent.Usage
import com.ctodrs.saqrcode.core.agent.Vision
import com.ctodrs.saqrcode.designsystem.components.PillIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.build.ui.screens.BuildPane
import com.ctodrs.saqrcode.features.chat.data.ImageCodec
import com.ctodrs.saqrcode.features.chat.presentation.ChatUiState
import com.ctodrs.saqrcode.features.chat.presentation.formatUsd
import com.ctodrs.saqrcode.features.chat.ui.components.ImageAction
import com.ctodrs.saqrcode.features.chat.ui.components.PlanPillContent
import com.ctodrs.saqrcode.features.chat.ui.dialogs.RestoreConfirmDialog
import com.ctodrs.saqrcode.features.chat.ui.dialogs.VisionWarningDialog
import com.ctodrs.saqrcode.features.chat.ui.screens.ChatContent
import com.ctodrs.saqrcode.features.chat.ui.sheets.CheckpointsSheet
import com.ctodrs.saqrcode.features.chat.ui.sheets.UsageSheet
import com.ctodrs.saqrcode.features.chat.ui.sheets.UsageSummary
import com.ctodrs.saqrcode.features.editor.ui.components.PreviewPane
import com.ctodrs.saqrcode.features.ide.presentation.IdeUiState
import com.ctodrs.saqrcode.features.ide.presentation.Pane
import com.ctodrs.saqrcode.features.ide.presentation.Workspace
import com.ctodrs.saqrcode.features.ide.presentation.paneSettingsKey
import com.ctodrs.saqrcode.features.ide.ui.bars.IdeFrame
import com.ctodrs.saqrcode.features.ide.ui.bars.IdeTopBar
import com.ctodrs.saqrcode.features.ide.ui.bars.PaneTitle
import com.ctodrs.saqrcode.features.ide.ui.components.ChatOverflow
import com.ctodrs.saqrcode.features.ide.ui.components.IdeDrawer
import com.ctodrs.saqrcode.features.ide.ui.dialogs.DuelDialog
import com.ctodrs.saqrcode.features.ide.ui.dialogs.RulesDialog
import com.ctodrs.saqrcode.features.terminal.ui.screens.TerminalPane
import com.ctodrs.saqrcode.services.ai.Providers
import com.ctodrs.saqrcode.shared.components.BatteryDialog
import com.ctodrs.saqrcode.shared.components.CommandPaletteDialog
import com.ctodrs.saqrcode.shared.components.PaletteKind
import com.ctodrs.saqrcode.shared.components.PaletteLogic
import com.ctodrs.saqrcode.shared.settings.SettingsKeys
import com.ctodrs.saqrcode.shared.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The IDE's voice: one-shot dictation, hands-free mode, «يا صقر» voice commands and read-aloud. */
internal class IdeVoice(
    val voice: com.ctodrs.saqrcode.features.chat.presentation.VoiceInput,
    val speaker: com.ctodrs.saqrcode.features.chat.presentation.Speaker,
    val continuous: com.ctodrs.saqrcode.features.chat.presentation.ContinuousDictation,
    val voiceLang: String,
    val micPermission: ManagedActivityResultLauncher<String, Boolean>,
    val onMic: () -> Unit,
    val onMicLongPress: () -> Unit,
)

/**
 * The voice section of the IDE screen (v0.6 voice, v0.13.4 hands-free, v0.1.12 voice commands).
 * Listens exactly while hands-free is on and this project screen is open.
 */
@Composable
internal fun rememberIdeVoice(ws: Workspace, st: IdeUiState, sendRef: Array<((String) -> Unit)?>, beforeFirstBackgroundRun: () -> Unit): IdeVoice {
    val ctx = LocalContext.current
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    val voice = remember { com.ctodrs.saqrcode.features.chat.presentation.VoiceInput(ctx) }
    val speaker = remember { com.ctodrs.saqrcode.features.chat.presentation.Speaker(ctx) }
    // v0.13.4 «صوت بلا يدين": continuous dictation + the «يا صقر» command buffer
    val continuous = remember { com.ctodrs.saqrcode.features.chat.presentation.ContinuousDictation(ctx) }
    val cmdBuf = remember { com.ctodrs.saqrcode.core.agent.Dictation.CommandBuffer() }
    var micGranted by remember {
        mutableStateOf(androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED)
    }
    val dMode = com.ctodrs.saqrcode.core.agent.Dictation.Mode.from(settings.dictation.also { version })
    androidx.compose.runtime.DisposableEffect(Unit) {
        speaker.onFail = { p ->
            val msg = when (p) {
                com.ctodrs.saqrcode.features.chat.presentation.Speaker.Problem.NO_ENGINE -> R.string.tts_unavailable
                com.ctodrs.saqrcode.features.chat.presentation.Speaker.Problem.NO_ARABIC_VOICE -> R.string.tts_no_arabic
                com.ctodrs.saqrcode.features.chat.presentation.Speaker.Problem.NOTHING_TO_READ -> R.string.tts_nothing
            }
            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
        }
        onDispose { voice.release(); speaker.release(); continuous.release() }
    }
    val appLang = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    val voiceLang = com.ctodrs.saqrcode.core.agent.VoiceLocale.pick(appLang, settings.voiceLang.also { version })
    fun startVoice() {
        voice.start(voiceLang, st.input, onText = { st.input = it }, onFinal = { text ->
            st.input = text
            if (settings.voiceAutoSend && text.isNotBlank() && !ws.agent.running) sendRef[0]?.invoke(text)
        }, onError = { code ->
            val msg = when (code) {
                -1 -> R.string.voice_no_service
                android.speech.SpeechRecognizer.ERROR_NO_MATCH, android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> R.string.voice_no_match
                android.speech.SpeechRecognizer.ERROR_NETWORK, android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> R.string.voice_network
                android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.voice_permission_denied
                else -> R.string.voice_error
            }
            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
        })
    }
    val activity = ctx as? android.app.Activity
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
        // hands-free (if on) starts through the DisposableEffect below; one-shot only when it is off
        if (granted && dMode == com.ctodrs.saqrcode.core.agent.Dictation.Mode.OFF) startVoice()
        else if (!granted && activity != null && !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, android.Manifest.permission.RECORD_AUDIO)) st.micDenied = true
    }
    fun onMic() {
        // v0.13.4: while hands-free is on, the mic button stops it (a long-press still toggles the language)
        if (dMode != com.ctodrs.saqrcode.core.agent.Dictation.Mode.OFF) {
            settings.dictation = com.ctodrs.saqrcode.core.agent.Dictation.Mode.OFF.key
            android.widget.Toast.makeText(ctx, R.string.hands_free_stopped, android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        if (voice.listening) { voice.stop(); return }
        if (!voice.available) { android.widget.Toast.makeText(ctx, R.string.voice_no_service, android.widget.Toast.LENGTH_LONG).show(); return }
        if (micGranted) startVoice() else st.micRationale = true
    }
    fun onMicLongPress() {
        val next = com.ctodrs.saqrcode.core.agent.VoiceLocale.toggle(voiceLang)
        settings.voiceLang = next
        android.widget.Toast.makeText(ctx, if (next.startsWith("ar")) R.string.voice_lang_ar else R.string.voice_lang_en, android.widget.Toast.LENGTH_SHORT).show()
        if (voice.listening) { voice.cancel(); voice.start(next, st.input, { st.input = it }, { st.input = it }, { }) }
    }

    // ---- v0.13.4 «صوت بلا يدين»: the continuous dictation lifecycle.
    // Listens exactly while hands-free is on AND this project screen is open; the notification
    // mirrors the state and its Stop action flips the persisted mode back.
    fun wakeFeed(raw: String) {
        val after = com.ctodrs.saqrcode.core.agent.WakePhrase.after(raw)
        if (after != null) {
            if (!cmdBuf.armed) st.typedPrefix = st.input
            cmdBuf.wake(after)
        } else if (cmdBuf.armed) cmdBuf.feed(raw)
    }

    /** v0.1.12: run a recognized voice command (Gulf Arabic + English) instead of sending it as a prompt. */
    fun runVoiceCommand(c: com.ctodrs.saqrcode.core.agent.VoiceCommands.Command) {
        val VC = com.ctodrs.saqrcode.core.agent.VoiceCommands
        val hasHistory = ws.agent.items.any { it is com.ctodrs.saqrcode.core.agent.ChatItem.User }
        val speaking = speaker.speakingKey != -1L
        if (!VC.allowed(c, ws.agent.running, speaking, hasHistory)) {
            android.widget.Toast.makeText(ctx, R.string.voice_cmd_na, android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        fun toast(res: Int) = android.widget.Toast.makeText(ctx, res, android.widget.Toast.LENGTH_SHORT).show()
        when (c) {
            com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.STOP -> { ws.agent.stop(); toast(R.string.voice_cmd_stopped) }
            com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.SEND -> {
                val text = st.typedPrefix.trim()
                st.typedPrefix = ""; st.input = ""
                if (text.isBlank()) toast(R.string.voice_cmd_na)
                else if (!ws.agent.running) sendRef[0]?.invoke(text) else st.input = text
            }
            com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.UNDO -> {
                val lastUser = ws.agent.items.lastOrNull { it is com.ctodrs.saqrcode.core.agent.ChatItem.User } as? com.ctodrs.saqrcode.core.agent.ChatItem.User
                if (lastUser == null || !ws.agent.switchBranch(lastUser, -1)) toast(R.string.voice_cmd_na)
            }
            com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.REGENERATE -> { beforeFirstBackgroundRun(); if (ws.agent.regenerate()) Unit else toast(R.string.voice_cmd_na) }
            com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.NEW_CHAT -> { ws.agent.newSession(); toast(R.string.voice_cmd_new_chat) }
            com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.SESSIONS -> { st.showSessions = true; ws.tab = Pane.AGENT }
            com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.READ -> {
                val last = ws.agent.items.lastOrNull { it is com.ctodrs.saqrcode.core.agent.ChatItem.Assistant } as? com.ctodrs.saqrcode.core.agent.ChatItem.Assistant
                if (last == null) toast(R.string.voice_cmd_na) else { toast(R.string.voice_cmd_reading); speaker.toggle(last.key, last.text) }
            }
            com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.MUTE -> { speaker.stop(); toast(R.string.voice_cmd_muted) }
            com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.CLEAR -> { st.input = ""; toast(R.string.voice_cmd_cleared) }
            com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.SLEEP -> {
                settings.dictation = com.ctodrs.saqrcode.core.agent.Dictation.Mode.OFF.key
                toast(R.string.hands_free_stopped)
            }
        }
    }
    fun finishVoiceCommand(cmd: String) {
        val voiceCmd = com.ctodrs.saqrcode.core.agent.VoiceCommands.match(cmd)
        if (voiceCmd != null) {
            cmdBuf.disarm()
            st.input = st.typedPrefix
            // SEND consumes st.typedPrefix itself; every other command is done with it
            if (voiceCmd != com.ctodrs.saqrcode.core.agent.VoiceCommands.Command.SEND) st.typedPrefix = ""
            runVoiceCommand(voiceCmd)
            return
        }
        val full = com.ctodrs.saqrcode.core.agent.VoiceLocale.merge(st.typedPrefix, cmd).trim()
        st.typedPrefix = ""; cmdBuf.disarm()
        if (full.isBlank()) { st.input = ""; return }
        if (!ws.agent.running) sendRef[0]?.invoke(full) else st.input = full
    }
    androidx.compose.runtime.DisposableEffect(dMode, micGranted) {
        val off = dMode == com.ctodrs.saqrcode.core.agent.Dictation.Mode.OFF
        val canRun = !off && micGranted && continuous.available
        if (canRun) {
            com.ctodrs.saqrcode.service.Notifs.dictation(ctx, appLang)
            continuous.start(voiceLang,
                buffer = { if (dMode == com.ctodrs.saqrcode.core.agent.Dictation.Mode.TYPING) st.input else "" },
                onText = { raw ->
                    if (dMode == com.ctodrs.saqrcode.core.agent.Dictation.Mode.TYPING) st.input = raw
                    else { wakeFeed(raw); if (cmdBuf.armed) st.input = com.ctodrs.saqrcode.core.agent.VoiceLocale.merge(st.typedPrefix, cmdBuf.draft) }
                },
                onFinal = { raw ->
                    if (dMode == com.ctodrs.saqrcode.core.agent.Dictation.Mode.TYPING) {
                        st.input = raw
                        if (settings.voiceAutoSend && raw.isNotBlank() && !ws.agent.running) sendRef[0]?.invoke(raw)
                    } else {
                        wakeFeed(raw)
                        if (cmdBuf.armed && cmdBuf.draft.isNotBlank()) finishVoiceCommand(cmdBuf.draft)
                    }
                },
                onError = { code ->
                    if (dMode != com.ctodrs.saqrcode.core.agent.Dictation.Mode.OFF) {
                        if (!com.ctodrs.saqrcode.core.agent.Dictation.retryable(code)) {
                            // fatal: stop cleanly instead of leaving a dead «on» mode
                            settings.dictation = com.ctodrs.saqrcode.core.agent.Dictation.Mode.OFF.key
                            val msg = when (code) {
                                android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.voice_permission_denied
                                else -> R.string.voice_error
                            }
                            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
                        }
                        // transient errors (silence, busy service, network) just keep listening
                    }
                },
            )
        } else {
            com.ctodrs.saqrcode.service.Notifs.cancelDictation(ctx)
            if (!off && !micGranted) st.micRationale = true
        }
        onDispose {
            continuous.stop()
            com.ctodrs.saqrcode.service.Notifs.cancelDictation(ctx)
            cmdBuf.disarm(); st.typedPrefix = ""
        }
    }
    return IdeVoice(voice, speaker, continuous, voiceLang, micPermission, onMic = { onMic() }, onMicLongPress = { onMicLongPress() })
}

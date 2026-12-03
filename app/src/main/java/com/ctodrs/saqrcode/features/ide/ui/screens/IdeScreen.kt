package com.ctodrs.saqrcode.features.ide.ui.screens

import com.ctodrs.saqrcode.navigation.AppNav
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.ctodrs.saqrcode.features.ide.presentation.Pane
import com.ctodrs.saqrcode.features.ide.presentation.IdeUiState
import com.ctodrs.saqrcode.features.ide.presentation.Workspace
import com.ctodrs.saqrcode.features.ide.ui.sections.IdeAgentPane
import com.ctodrs.saqrcode.features.ide.ui.sections.IdeOverlays
import com.ctodrs.saqrcode.features.ide.ui.sections.rememberIdeVoice
import com.ctodrs.saqrcode.features.ide.presentation.paneSettingsKey
import com.ctodrs.saqrcode.features.ide.ui.bars.IdeFrame
import com.ctodrs.saqrcode.features.ide.ui.bars.IdeTopBar
import com.ctodrs.saqrcode.features.ide.ui.bars.ChatModeTopBar
import com.ctodrs.saqrcode.features.ide.ui.bars.PaneTitle
import com.ctodrs.saqrcode.features.ide.ui.components.ChatOverflow
import com.ctodrs.saqrcode.features.ide.ui.components.IdeDrawer
import com.ctodrs.saqrcode.features.ide.ui.dialogs.DuelDialog
import com.ctodrs.saqrcode.features.ide.ui.dialogs.RulesDialog
import com.ctodrs.saqrcode.features.terminal.ui.screens.TerminalPane
import com.ctodrs.saqrcode.services.ai.Providers
import com.ctodrs.saqrcode.designsystem.components.BatteryDialog
import com.ctodrs.saqrcode.features.ide.ui.dialogs.CommandPaletteDialog
import com.ctodrs.saqrcode.features.ide.domain.PaletteKind
import com.ctodrs.saqrcode.features.ide.domain.PaletteLogic
import com.ctodrs.saqrcode.shared.settings.SettingsKeys
import com.ctodrs.saqrcode.shared.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun IdeScreen(
    projectName: String, onBack: () -> Unit, onSettings: () -> Unit, onAccounts: () -> Unit = onSettings, onPaywall: () -> Unit = onSettings,
    /** Opens a feature's own settings screen by its `SettingsKeys` key. */
    onFeatureSettings: (String) -> Unit = { onSettings() },
    /** v0.1.96 «صقر شات»: the app-level conversation — chat only, no panes or project drawer. */
    chatMode: Boolean = false,
) {
    val ws = remember(projectName) { Workspace.get(projectName) }
    if (ws == null) { LaunchedEffect(Unit) { onBack() }; return }
    val app = SaqrApp.instance
    val settings = app.settings
    val version by settings.version.collectAsState()
    version // recompose on settings changes (the sections read settings too)
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val st = remember { IdeUiState() }
    val arabicUi = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "ar"
    val ctx = LocalContext.current
    // ---- image attachments (v0.5)
    val pendingImages = remember(projectName) { mutableStateListOf<ImagePart>() }
    fun addImage(uri: android.net.Uri?, deleteAfter: java.io.File? = null) {
        if (uri == null) { if (pendingImages.isEmpty()) st.imageToCode = false; return }
        scope.launch {
            val part = withContext(Dispatchers.IO) { ImageCodec.load(ctx, uri).also { deleteAfter?.delete() } }
            if (part != null) pendingImages += part
            else android.widget.Toast.makeText(ctx, R.string.image_load_failed, android.widget.Toast.LENGTH_SHORT).show()
            if (pendingImages.isEmpty()) st.imageToCode = false
        }
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { addImage(it) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = st.cameraUri
        addImage(if (ok) uri else null, java.io.File(ctx.cacheDir, "camera/shot.jpg"))
    }
    fun onImageAction(a: ImageAction) {
        when (a) {
            ImageAction.IMAGE_TO_CODE -> { st.imageToCode = true; pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            ImageAction.PICK -> pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            ImageAction.CAMERA -> runCatching {
                val f = java.io.File(ctx.cacheDir, "camera/shot.jpg").apply { parentFile?.mkdirs() }
                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                st.cameraUri = uri
                takePhoto.launch(uri)
            }.onFailure { android.widget.Toast.makeText(ctx, R.string.image_load_failed, android.widget.Toast.LENGTH_SHORT).show() }
        }
    }
    /** Sends [text] with the pending images ([withImages] = false drops them, e.g. for a text-only model). */
    fun sendWithImages(text: String, withImages: Boolean = true) {
        val images = if (withImages) pendingImages.toList() else emptyList()
        val i2c = st.imageToCode && withImages
        val stack = if (i2c) StackDetector.detect(ws.dir) else Stack.UNKNOWN
        val prompt = when {
            i2c -> StackDetector.imageToCodePrompt(stack, text)
            text.isBlank() && images.isNotEmpty() -> "(see the attached image)"
            else -> text
        }
        val display = text.ifBlank { if (i2c) ctx.getString(R.string.image_to_code) else "" }
        if (prompt.isBlank() && images.isEmpty()) return
        ws.agent.send(prompt, display = display, images = images)
        st.previewWhenDone = i2c && stack == Stack.WEB
        pendingImages.clear(); st.imageToCode = false
    }

    fun askRestore(id: String?) {
        val p = id?.let { ws.agent.checkpoints.get(it) } ?: return
        st.confirmRestore = p to ws.agent.checkpoints.preview(p)
    }

    /** Run a slash command or send the text as is. */
    // v0.1.14 «قارن»: the question being compared across two models (null = no duel open)
    fun dispatch(raw: String) {
        val inv = SlashCommands.parse(raw, settings.customCommands)
        when (inv?.command?.action) {
            null -> ws.agent.send(raw)
            SlashCommand.Action.CLEAR -> ws.agent.clear()
            SlashCommand.Action.MODEL -> Unit // handled by the composer (opens the model menu)
            SlashCommand.Action.COMPARE -> {
                if (inv.args.isBlank()) android.widget.Toast.makeText(ctx, R.string.duel_hint, android.widget.Toast.LENGTH_LONG).show()
                else st.duelQuestion = inv.args
            }
            SlashCommand.Action.PROMPT -> {
                val tab = ws.tabs.getOrNull(ws.activeTab)
                val sel = tab?.value?.let { v -> if (v.selection.collapsed) null else v.text.substring(v.selection.min, v.selection.max) }
                ws.agent.send(SlashCommands.expand(inv, SlashContext(tab?.path, sel, arabicUi)), display = raw.trim())
            }
        }
    }

    /** Vision check for attachments, then send (or run a slash command when there are none). */
    fun submit(text: String) {
        if (pendingImages.isEmpty()) { dispatch(text); return }
        val model = settings.config(settings.activeProvider).model
        // v0.17: with the smart router on, an image turn goes to a configured vision model instead of the warning
        if (!settings.supportsVision(model) && !ws.agent.visionRouteAvailable()) st.visionPending = text else sendWithImages(text)
    }

    // ---- v0.6: sessions, voice, background
    // v0.1.13: the project's AGENTS.md rules editor
    // v0.12: command palette
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val sendRef = remember { arrayOfNulls<(String) -> Unit>(1) }
    /** First turn that may run in the background: explain battery killers once, ask for notifications. */
    fun beforeFirstBackgroundRun() {
        if (!settings.keepInBackground) return
        if (android.os.Build.VERSION.SDK_INT >= 33 && !settings.notificationsAsked &&
            androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            settings.notificationsAsked = true
            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else if (!settings.batteryTipShown) {
            val pm = ctx.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
            settings.batteryTipShown = true
            if (!pm.isIgnoringBatteryOptimizations(ctx.packageName)) st.batteryDialog = true
        }
    }

    // ---- voice, dictation and voice commands (sections/IdeVoice)
    val ideVoice = rememberIdeVoice(ws, st, sendRef, ::beforeFirstBackgroundRun)

    // v0.1.96: Saqr Chat stays on the conversation; a request handed off to this project runs on arrival
    LaunchedEffect(chatMode) { if (chatMode) ws.tab = Pane.AGENT }
    LaunchedEffect(projectName, AppNav.promptTick) {
        AppNav.takePrompt(projectName)?.let { req ->
            ws.tab = Pane.AGENT
            if (!ws.agent.enqueue(req)) submit(req)
        }
    }

    // "Image → Code" on a web project: show the result in the preview when the turn ends.
    LaunchedEffect(ws.agent.running) { if (!ws.agent.running && st.previewWhenDone) { st.previewWhenDone = false; ws.tab = Pane.PREVIEW } }

    // Any agent activity may change files: refresh tree + clean editor tabs.
    LaunchedEffect(ws.agent.items.size, ws.agent.running) { ws.fsVersion++; ws.syncFromDisk() }

    val chatOverflow: @Composable () -> Unit = {
        ChatOverflow(onCheckpoints = { st.showCheckpoints = true }, onUsage = { st.showUsage = true }, onNewChat = { ws.agent.clear() },
            onSessions = { st.showSessions = true }, onMemory = { st.showMemory = true }, onRules = { st.showRules = true })
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = !chatMode,
        drawerContent = {
            IdeDrawer(
                projectName = projectName, current = ws.tab,
                onPane = { ws.tab = it; scope.launch { drawer.close() } },
                onNewChat = { ws.agent.clear(); ws.tab = Pane.AGENT; scope.launch { drawer.close() } },
                onRestore = { st.showCheckpoints = true; scope.launch { drawer.close() } },
                onSessions = { st.showSessions = true; ws.tab = Pane.AGENT; scope.launch { drawer.close() } },
                onSettings = { scope.launch { drawer.close() }; onSettings() },
                onCloud = { scope.launch { drawer.close() }; onFeatureSettings(SettingsKeys.AI_CLOUD) },
                onProjects = { scope.launch { drawer.close() }; onBack() },
            )
        },
    ) {
        IdeFrame(
            topBar = {
                if (chatMode) ChatModeTopBar(onSettings = onSettings, overflow = chatOverflow, running = ws.agent.running, onStop = { ws.agent.stop() })
                else IdeTopBar(
                    pane = ws.tab, onDrawer = { scope.launch { drawer.open() } },
                    onPane = { ws.tab = if (ws.tab == it) Pane.AGENT else it },
                    overflow = chatOverflow.takeIf { ws.tab == Pane.AGENT },
                    onSearch = { st.showPalette = true },
                    onPaneSettings = paneSettingsKey(ws.tab)?.let { key -> { onFeatureSettings(key) } },
                    center = {
                        if (ws.tab == Pane.AGENT) PlanPillContent(ws.agent.plan, ws.agent.running, onPause = { ws.agent.stop() }, title = projectName)
                        else PaneTitle(ws.tab, projectName)
                    },
                )
            },
        ) { top ->
            AnimatedContent(ws.tab, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "pane") { tab ->
                when (tab) {
                    Pane.AGENT -> IdeAgentPane(
                        ws, st, pendingImages, ideVoice, sendRef, top,
                        submit = { submit(it) }, beforeFirstBackgroundRun = { beforeFirstBackgroundRun() },
                        askRestore = { askRestore(it) }, onImageAction = { onImageAction(it) },
                        onManageProviders = { onFeatureSettings(SettingsKeys.AI_MODELS) },
                    )
                    Pane.FILES -> Box(Modifier.padding(top = top).imePadding()) { FilesPane(ws) }
                    Pane.TERMINAL -> Box(Modifier.padding(top = top).imePadding()) { TerminalPane(ws) }
                    Pane.GIT -> Box(Modifier.padding(top = top).imePadding()) { GitPane(ws, onAccounts) }
                    Pane.BUILD -> Box(Modifier.padding(top = top)) { BuildPane(ws, onPaywall) }
                    else -> Box(Modifier.padding(top = top)) { PreviewPane(ws) }
                }
            }
        }
    }

    IdeOverlays(
        ws, st, ideVoice,
        askRestore = { askRestore(it) }, sendWithImages = { text, withImages -> sendWithImages(text, withImages) },
        submit = { submit(it) }, beforeFirstBackgroundRun = { beforeFirstBackgroundRun() }, onSettings = onSettings,
        onFeatureSettings = onFeatureSettings,
    )
}

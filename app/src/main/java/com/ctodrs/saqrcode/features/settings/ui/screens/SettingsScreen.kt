package com.ctodrs.saqrcode.features.settings.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import com.ctodrs.saqrcode.BuildConfig
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.CoachSnapshot
import com.ctodrs.saqrcode.core.agent.SaqrCoach
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.RowDivider
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.SettingsLink
import com.ctodrs.saqrcode.designsystem.components.SettingsLinkGroup
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.components.polite
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.coach.ui.sheets.CoachSheet
import com.ctodrs.saqrcode.features.settings.domain.SettingsSearch
import com.ctodrs.saqrcode.features.settings.presentation.AppSettingsUi
import com.ctodrs.saqrcode.features.settings.presentation.DEST_ACCOUNTS
import com.ctodrs.saqrcode.features.settings.presentation.DEST_COACH
import com.ctodrs.saqrcode.features.settings.presentation.SETTINGS_SECTIONS
import com.ctodrs.saqrcode.features.settings.presentation.settingsSectionIndex
import com.ctodrs.saqrcode.services.ai.LlmClient
import com.ctodrs.saqrcode.services.ai.Providers
import com.ctodrs.saqrcode.shared.settings.SettingsKeys

/** The app-wide settings wired to the real stores (appearance, language, theme studio, coach). */
@Composable
internal fun rememberAppSettingsUi(onCoach: () -> Unit, coachProgressLabel: String): AppSettingsUi {
    val settings = SaqrApp.instance.settings
    val ctx = LocalContext.current
    val version by settings.version.collectAsState()
    version
    return AppSettingsUi(
        themeMode = settings.themeMode,
        langTag = AppCompatDelegate.getApplicationLocales().toLanguageTags(),
        versionName = BuildConfig.VERSION_NAME,
        onTheme = { settings.themeMode = it },
        onLang = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(it)) },
        savedPacks = com.ctodrs.saqrcode.designsystem.theme.ThemeStudio.decodePacks(settings.savedThemesJson),
        activePackId = com.ctodrs.saqrcode.designsystem.theme.ThemePack.fromJson(settings.customThemeJson)?.id.takeIf { settings.themeMode == "custom" },
        onApplyPack = { pack ->
            settings.customThemeJson = pack.toJson()
            settings.themeMode = "custom"
        },
        onSavePack = { pack ->
            val studio = com.ctodrs.saqrcode.designsystem.theme.ThemeStudio
            val cur = studio.decodePacks(settings.savedThemesJson).filter { it.id != pack.id }
            settings.savedThemesJson = studio.encodePacks(cur + pack)
        },
        onDeletePack = { id ->
            val studio = com.ctodrs.saqrcode.designsystem.theme.ThemeStudio
            settings.savedThemesJson = studio.encodePacks(studio.decodePacks(settings.savedThemesJson).filter { it.id != id })
        },
        onCopyPack = { pack ->
            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("saqr-theme", pack.toJson()))
            android.widget.Toast.makeText(ctx, R.string.studio_export_copied, android.widget.Toast.LENGTH_SHORT).show()
        },
        coachProgressLabel = coachProgressLabel,
        onCoach = onCoach,
        generateTheme = { mood ->
            runCatching {
                require(settings.activeReady()) { "no_provider" }
                val def = Providers.byId(settings.activeProvider)
                val cfg = settings.config(def.id)
                val client = LlmClient(def, cfg.baseUrl, cfg.model, settings.apiKey(def.id))
                val turn = client.complete(
                    com.ctodrs.saqrcode.designsystem.theme.ThemeStudio.SYSTEM_PROMPT,
                    listOf(com.ctodrs.saqrcode.services.ai.Msg.User(com.ctodrs.saqrcode.designsystem.theme.ThemeStudio.buildRequest(mood))),
                    emptyList(),
                    object : com.ctodrs.saqrcode.services.ai.StreamListener { override fun onText(delta: String) {} },
                )
                com.ctodrs.saqrcode.designsystem.theme.ThemeStudio.parseModelOutput(turn.text) ?: error("theme_json")
            }
        },
    )
}

/**
 * The global Settings screen: only app-wide items (appearance, help, about) plus shortcuts to
 * each feature's own settings. [onOpen] receives a [SettingsKeys] value.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onAccounts: () -> Unit = {}, onOpen: (String) -> Unit = {}) {
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    // v0.13.3 Saqr Coach: reopen the path from settings (also unhides the home card)
    var coachOpen by remember { mutableStateOf(false) }
    val coachSnap = remember(version) {
        val app = SaqrApp.instance
        CoachSnapshot(
            hasKey = settings.activeReady(),
            hasProject = app.projects.list().isNotEmpty(),
            hasFirstMessage = settings.coachFirstMessageAt > 0L,
            hasBuildAttempt = app.builds.anyAttempt(),
            hasSuccessfulBuild = app.builds.anySuccess(),
        )
    }
    val ui = rememberAppSettingsUi(
        onCoach = { settings.coachDismissed = false; coachOpen = true },
        coachProgressLabel = "${SaqrCoach.progress(coachSnap)}/${SaqrCoach.STEPS.size}",
    )
    if (coachOpen) CoachSheet(
        snap = coachSnap,
        progress = settings.coachProgress(),
        template = remember(version) {
            val latest = SaqrApp.instance.projects.list().firstOrNull()
            if (latest == null) "WEB"
            else SaqrCoach.guessTemplate(
                latest.dir.walkTopDown().onEnter { it.name !in setOf(".git", "node_modules", ".saqr") }
                    .filter { it.isFile }.take(60).map { it.name }.toList())
        },
        onDismiss = { coachOpen = false },
        onHide = { settings.coachDismissed = true; coachOpen = false },
    )
    SettingsHomeContent(ui, onBack, onOpen, onAccounts)
}

/** The Settings home: a search box, the app-wide entries and one shortcut per feature's settings. */
@Composable
fun SettingsHomeContent(ui: AppSettingsUi, onBack: () -> Unit, onOpen: (String) -> Unit, onAccounts: () -> Unit = {}) {
    val c = Saqr.colors
    var query by remember { mutableStateOf("") }
    val sections = settingsSectionIndex()
    fun go(dest: String) = when (dest) {
        DEST_ACCOUNTS -> onAccounts()
        DEST_COACH -> ui.onCoach()
        else -> onOpen(dest)
    }
    SettingsPage(
        stringResource(R.string.settings), onBack,
        header = {
            SaqrField(
                query, { query = it }, Modifier.padding(horizontal = Sp.lg).padding(bottom = Sp.sm),
                placeholder = stringResource(R.string.settings_search),
            )
        },
    ) {
        if (query.isNotBlank()) {
            val results = SettingsSearch.match(sections, query)
            if (results.isEmpty()) Text(stringResource(R.string.settings_search_none), style = Saqr.type.body, color = c.text3, modifier = Modifier.padding(Sp.lg).polite())
            else Group {
                Column {
                    results.forEachIndexed { i, k ->
                        if (i > 0) RowDivider()
                        ListRow(title = sections.first { it.key == k }.title, icon = Lucide.Search, onClick = {
                            query = ""
                            SETTINGS_SECTIONS.firstOrNull { it.key == k }?.let { go(it.dest) }
                        })
                    }
                }
            }
            return@SettingsPage
        }
        SettingsLinkGroup(stringResource(R.string.settings_group_app), listOf(
            SettingsLink(Lucide.Palette, stringResource(R.string.appearance), stringResource(R.string.settings_appearance_desc), { onOpen(SettingsKeys.APPEARANCE) }),
            SettingsLink(Lucide.Languages, stringResource(R.string.language), stringResource(R.string.settings_language_desc), { onOpen(SettingsKeys.LANGUAGE) }),
            SettingsLink(Lucide.ShieldCheck, stringResource(R.string.privacy_section), stringResource(R.string.settings_privacy_desc), { onOpen(SettingsKeys.PRIVACY) }),
        ))
        SettingsLinkGroup(stringResource(R.string.settings_group_features), listOf(
            SettingsLink(Lucide.Sparkles, stringResource(R.string.settings_ai_title), stringResource(R.string.settings_ai_desc), { onOpen(SettingsKeys.AI) }),
            SettingsLink(Lucide.CodeXml, stringResource(R.string.editor_section), stringResource(R.string.settings_editor_desc), { onOpen(SettingsKeys.EDITOR) }),
            SettingsLink(Lucide.SquareTerminal, stringResource(R.string.tab_terminal), stringResource(R.string.settings_terminal_desc), { onOpen(SettingsKeys.TERMINAL) }),
            SettingsLink(Lucide.Hammer, stringResource(R.string.build_section), stringResource(R.string.settings_build_desc), { onOpen(SettingsKeys.BUILD) }),
            SettingsLink(Lucide.GitBranch, stringResource(R.string.settings_git_title), stringResource(R.string.settings_git_desc), { onOpen(SettingsKeys.GIT) }),
            SettingsLink(Lucide.User, stringResource(R.string.accounts), stringResource(R.string.accounts_desc), onAccounts),
            SettingsLink(Lucide.Star, stringResource(R.string.billing_section), stringResource(R.string.settings_billing_desc), { onOpen(SettingsKeys.BILLING) }),
        ))
        val coachTrailing: (@Composable () -> Unit)? =
            if (ui.coachProgressLabel.isNotBlank()) { { Tag(ui.coachProgressLabel, color = c.accentText, dot = false) } } else null
        SettingsLinkGroup(stringResource(R.string.settings_group_help), listOf(
            SettingsLink(Lucide.ListChecks, stringResource(R.string.coach_row_title), stringResource(R.string.coach_row_desc), ui.onCoach,
                trailing = coachTrailing),
            SettingsLink(Lucide.Info, stringResource(R.string.about), stringResource(R.string.settings_about_desc), { onOpen(SettingsKeys.ABOUT) }),
        ))
    }
}

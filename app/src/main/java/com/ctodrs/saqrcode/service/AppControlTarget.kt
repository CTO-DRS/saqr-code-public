package com.ctodrs.saqrcode.service

import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.AppControl
import com.ctodrs.saqrcode.core.agent.DesertMode
import com.ctodrs.saqrcode.core.agent.DesertState
import com.ctodrs.saqrcode.designsystem.theme.ThemePack
import com.ctodrs.saqrcode.navigation.AppNav
import com.ctodrs.saqrcode.navigation.Routes
import com.ctodrs.saqrcode.shared.settings.SettingsKeys

/** v0.1.94 · The app side of [AppControl]: real settings, the app language and [AppNav]. Same storage keys as Settings. */
class AppControlTarget(private val app: SaqrApp) : AppControl.Target {
    companion object { const val SOURCE_PROJECT = "saqr-code-src" }
    private val s get() = app.settings
    private val main = Handler(Looper.getMainLooper())

    override fun get(key: String): String? = when (key) {
        "theme" -> s.themeMode
        "app_icon" -> AppIcons.current(app)
        "language" -> AppCompatDelegate.getApplicationLocales()[0]?.language ?: "system"
        "editor_font_size" -> s.editorFontSize.toString()
        "editor_wrap" -> s.editorWrap.toString()
        "terminal_font_size" -> s.terminalFontSize.toString()
        "voice_auto_send" -> s.voiceAutoSend.toString()
        "voice_lang" -> s.voiceLang.ifBlank { "default" }
        "daily_digest" -> s.sentinelDigest.toString()
        "keep_in_background" -> s.keepInBackground.toString()
        "team_mode" -> s.chiefMode.toString()
        "falcon_router" -> s.falconRouter.toString()
        "auto_compact" -> s.autoCompact.toString()
        "plan_first" -> s.planFirst.toString()
        "learning_mode" -> s.learningMode.toString()
        "parallel_tools" -> s.parallelTools.toString()
        "session_summary" -> s.sessionSummary.toString()
        "skills_enabled" -> s.skillsEnabled.toString()
        "desert" -> s.desert.ifBlank { "off" }
        "cloud_enabled" -> s.cloudEnabled.toString()
        "smart_router" -> s.smartRouter.toString()
        "agent_mode" -> s.agentMode
        "review_auto_tests" -> s.reviewAutoTests.toString()
        "retry_llm" -> s.retryLlm.toString()
        "task_journal" -> s.taskJournal.toString()
        "memory_relevance" -> s.memoryRelevance.toString()
        "memory_lessons" -> s.memoryLessons.toString()
        "auto_attach_skills" -> s.autoAttachSkills.toString()
        "team_cost_estimate" -> s.teamCostEstimate.toString()
        "keep_last_apk" -> s.keepLastApk.toString()
        "verify_before_done" -> s.verifyBeforeDone.toString()
        "smart_loop_guard" -> s.smartLoopGuard.toString()
        "confirm_risky_commands" -> s.confirmRiskyCommands.toString()
        "untrusted_marking" -> s.untrustedMarking.toString()
        "audit_log" -> s.auditLog.toString()
        "git_name" -> s.gitName
        "git_email" -> s.gitEmail
        else -> null
    }

    override fun set(key: String, value: String) {
        val b = value == "true"
        when (key) {
            "theme" -> s.themeMode = value
            "app_icon" -> AppIcons.set(app, value)
            "theme_pack" -> ThemePack.fromJson(value)?.let { s.customThemeJson = it.toJson(); s.themeMode = "custom" }
            "language" -> main.post {
                AppCompatDelegate.setApplicationLocales(if (value == "system") LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(value))
            }
            "editor_font_size" -> s.editorFontSize = value.toInt()
            "editor_wrap" -> s.editorWrap = b
            "terminal_font_size" -> s.terminalFontSize = value.toInt()
            "voice_auto_send" -> s.voiceAutoSend = b
            "voice_lang" -> s.voiceLang = value
            "daily_digest" -> { s.sentinelDigest = b; SentinelReceiver.schedule(app, b) }
            "keep_in_background" -> s.keepInBackground = b
            "team_mode" -> s.chiefMode = b
            "falcon_router" -> s.falconRouter = b
            "auto_compact" -> s.autoCompact = b
            "plan_first" -> s.planFirst = b
            "learning_mode" -> s.learningMode = b
            "parallel_tools" -> s.parallelTools = b
            "session_summary" -> s.sessionSummary = b
            "skills_enabled" -> s.skillsEnabled = b
            "desert" -> { s.desert = if (value == "off") "" else value; DesertState.mode = DesertMode.Mode.from(s.desert) }
            "cloud_enabled" -> s.cloudEnabled = b
            "smart_router" -> s.smartRouter = b
            "agent_mode" -> s.agentMode = value
            "review_auto_tests" -> s.reviewAutoTests = b
            "retry_llm" -> s.retryLlm = b
            "task_journal" -> s.taskJournal = b
            "memory_relevance" -> s.memoryRelevance = b
            "memory_lessons" -> s.memoryLessons = b
            "auto_attach_skills" -> s.autoAttachSkills = b
            "team_cost_estimate" -> s.teamCostEstimate = b
            "keep_last_apk" -> s.keepLastApk = b
            // guard rails: AppControl only lets these through as "true"
            "verify_before_done" -> if (b) s.verifyBeforeDone = true
            "smart_loop_guard" -> if (b) s.smartLoopGuard = true
            "confirm_risky_commands" -> if (b) s.confirmRiskyCommands = true
            "untrusted_marking" -> if (b) s.untrustedMarking = true
            "audit_log" -> if (b) s.auditLog = true
            "git_name" -> s.gitName = value
            "git_email" -> s.gitEmail = value
        }
    }

    override fun open(screen: String): Boolean {
        val route = when (screen) {
            "home" -> Routes.HOME
            "chat" -> "tab:chat"
            "code" -> "tab:code"
            "projects" -> "tab:projects"
            "computer" -> "tab:computer"
            "tasks" -> "tasks"
            "settings" -> Routes.SETTINGS
            "accounts" -> Routes.ACCOUNTS
            "billing" -> SettingsKeys.BILLING
            "appearance" -> SettingsKeys.APPEARANCE
            "language" -> SettingsKeys.LANGUAGE
            "privacy" -> SettingsKeys.PRIVACY
            "editor" -> SettingsKeys.EDITOR
            "terminal" -> SettingsKeys.TERMINAL
            "models" -> SettingsKeys.AI_MODELS
            "agent" -> SettingsKeys.AI_AGENT
            "tools" -> SettingsKeys.AI_TOOLS
            "voice" -> SettingsKeys.AI_VOICE
            "cloud" -> SettingsKeys.AI_CLOUD
            "build" -> SettingsKeys.BUILD
            "git" -> SettingsKeys.GIT
            "about" -> SettingsKeys.ABOUT
            else -> if (screen.startsWith("project:") && app.projects.get(screen.removePrefix("project:")) != null) screen else return false
        }
        AppNav.go(route)
        return true
    }

    override fun projects(): List<String> = app.projects.list().map { it.name }

    private fun launch(i: android.content.Intent): Boolean = runCatching {
        app.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); true
    }.getOrDefault(false)

    override fun openUrl(url: String): Boolean =
        launch(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addCategory(android.content.Intent.CATEGORY_BROWSABLE))

    override fun share(text: String): Boolean {
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
        return launch(android.content.Intent.createChooser(send, null))
    }

    override fun copy(text: String): Boolean = runCatching {
        val cm = app.getSystemService(android.content.ClipboardManager::class.java) ?: return false
        main.post { cm.setPrimaryClip(android.content.ClipData.newPlainText("Saqr", text)) }
        true
    }.getOrDefault(false)

    override fun openSystem(page: String): Boolean {
        val pkg = app.packageName
        val i = when (page) {
            "notifications" -> android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, pkg)
            "battery" -> android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            "accessibility" -> android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
            "app_info" -> android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg"))
            "wifi" -> android.content.Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)
            "developer" -> android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            else -> return false
        }
        return launch(i)
    }

    override fun createProject(name: String, template: String): Result<String> {
        val t = com.ctodrs.saqrcode.data.Template.entries.firstOrNull { it.name.equals(template, ignoreCase = true) }
            ?: return Result.failure(IllegalArgumentException("unknown template $template"))
        return app.projects.create(name, t).map { it.name }
    }

    override fun handoff(project: String, request: String): Boolean {
        if (app.projects.get(project) == null) return false
        AppNav.queuePrompt(project, request)
        AppNav.go(Routes.project(project))
        return true
    }

    /** SAQR AI phase 3: a durable background delegation instead of jumping to the project's screen. */
    override fun delegate(project: String, request: String, requirements: List<String>, constraints: List<String>): String? {
        val route = runCatching {
            com.ctodrs.saqrcode.core.agent.routing.CapabilityRouter.route(com.ctodrs.saqrcode.core.agent.routing.RouteContext(
                request, fromChat = false, currentProject = project, projects = app.projects.list().map { it.name }))
        }.getOrNull()
        val out = AgentRuntime.onMainBlocking {
            AgentRuntime.delegator.delegate(project, request, requirements, constraints,
                intent = route?.intent?.id.orEmpty(), roles = route?.roles?.map { it.id }.orEmpty())
        } ?: return "Error: the delegation did not start in time; try again."
        val d = out.delegation
        return when (out) {
            is com.ctodrs.saqrcode.core.agent.delegation.Delegator.Outcome.Started ->
                "Delegated as ${d!!.id} to project '$project'; it is running in the background and its progress and approvals show in this chat. Tell the user briefly; do not repeat the work here."
            is com.ctodrs.saqrcode.core.agent.delegation.Delegator.Outcome.Queued ->
                "Delegated as ${d!!.id}; project '$project' is busy, so it starts as soon as the current run there ends. Tell the user."
            is com.ctodrs.saqrcode.core.agent.delegation.Delegator.Outcome.Duplicate ->
                "Not started again: the same request is already ${d!!.status.id} as ${d.id} in '$project'" +
                    (if (d.result.isNotBlank()) " (result: ${d.result.take(200)})" else "") + ". Tell the user."
            is com.ctodrs.saqrcode.core.agent.delegation.Delegator.Outcome.Refused -> "Error: ${out.reason}."
        }
    }

    override fun improveApp(request: String): String {
        val owner = com.ctodrs.saqrcode.core.agent.OwnerGuard.isOwner(s.githubUser)
        if (!owner) {
            val url = com.ctodrs.saqrcode.core.agent.OwnerGuard.proposalUrl(
                "اقتراح تطوير: " + request.lineSequence().first().take(80),
                request + "\n\n— أُرسل من صقر شات · Saqr Code " + com.ctodrs.saqrcode.BuildConfig.VERSION_NAME,
            )
            return if (openUrl(url)) "Saqr Code belongs to its original developer, so this is sent as a proposal: a prefilled request on the original " +
                "repository opened in the user's browser. Tell the user to review it and tap Submit (a GitHub account is needed)."
            else "Error: could not open the proposal page."
        }
        val name = SOURCE_PROJECT
        if (app.projects.get(name) == null) {
            val dir = java.io.File(app.projects.root, name)
            val git = com.ctodrs.saqrcode.services.git.GitService(app.filesDir, s.accounts)
            val r = runCatching { git.clone("https://github.com/" + com.ctodrs.saqrcode.core.agent.OwnerGuard.OWNER + "/saqr-code.git", dir) }
            if (r.isFailure) { dir.deleteRecursively(); return "Error: could not fetch the Saqr source (" + (r.exceptionOrNull()?.message ?: "clone failed") + "). Ask the owner to connect GitHub in accounts." }
        }
        handoff(name, "طوّر صقر كود نفسه (مشروع المصدر):\n" + request +
            "\n\nاتبع ADR-0002: ادفع التغيير كفرع مرشّح وانتظر نجاح CI قبل الدمج، وارفع versionCode.")
        return "The owner's Saqr source is open in Saqr Code as '$name' and the request is running there (candidate branch, CI builds the APK)."
    }

    override fun info(): String = buildString {
        append("Saqr Code ").append(com.ctodrs.saqrcode.BuildConfig.VERSION_NAME)
        append(" on ").append(android.os.Build.MANUFACTURER).append(' ').append(android.os.Build.MODEL)
        append(" (Android ").append(android.os.Build.VERSION.RELEASE).append(")\n")
        append("Cloud workspace: ").append(if (s.cloudEnabled) (if (s.cloudToken.isNotBlank()) "on" else "on, but the user has not added a cloud token") else "off")
        append(" · GitHub: ").append(s.githubUser.ifBlank { "not connected" })
        append(" · Desert mode: ").append(DesertState.mode.name.lowercase())
    }
}

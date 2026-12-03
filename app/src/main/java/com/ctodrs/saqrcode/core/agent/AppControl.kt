package com.ctodrs.saqrcode.core.agent

import org.json.JSONObject

/**
 * v0.1.94 «الوكيل يتحكم بالتطبيق» · The `app_control` tool: the agent reads and changes the app's own
 * settings (theme, a custom theme pack it designs, language, editor, voice, team mode …) and opens any
 * screen (settings pages, Accounts for GitHub sign-in, a project). Safety switches, keys, billing and
 * cloud credentials are deliberately NOT here: only the user changes those, from Settings.
 *
 * Pure logic over a [Target]; the app implements it ([RunHooks.appTarget]). Unit-tested in V0194AppControlTest.
 */
object AppControl {

    /** What the app gives the tool. Values are strings; [set] receives an already-validated value. */
    interface Target {
        fun get(key: String): String?
        fun set(key: String, value: String)
        /** Navigates the app; false when the screen does not exist. */
        fun open(screen: String): Boolean
        fun projects(): List<String>
        /** v0.1.95: opens a link in the user's own browser app. */
        fun openUrl(url: String): Boolean = false
        /** v0.1.95: Android share sheet (the user picks where it goes). */
        fun share(text: String): Boolean = false
        fun copy(text: String): Boolean = false
        /** v0.1.95: an Android system page from [SYSTEM_PAGES]. */
        fun openSystem(page: String): Boolean = false
        /** v0.1.95: creates a project; the name it was saved under, or the error. */
        fun createProject(name: String, template: String): Result<String> = Result.failure(UnsupportedOperationException("not available"))
        /** v0.1.96: opens [project] in Saqr Code and sends [request] there as the user's message. */
        fun handoff(project: String, request: String): Boolean = false
        /**
         * SAQR AI phase 3: delegate [request] to [project]'s session in the background (durable,
         * de-duplicated, followed from the parent chat). Null = not available here: fall back to [handoff].
         */
        fun delegate(project: String, request: String, requirements: List<String>, constraints: List<String>): String? = null
        /** v0.1.96: «طوّر صقر» — owner: source project + handoff; anyone else: a proposal to the original repo. */
        fun improveApp(request: String): String = "Error: not available."
        /** v0.1.95: app version, device and engine status, one line each. */
        fun info(): String = ""
    }

    /** A JSON array of strings, or one string split on new lines (both accepted for requirements/constraints). */
    private fun lines(a: JSONObject, key: String): List<String> {
        val arr = a.optJSONArray(key)
        val raw = if (arr != null) (0 until arr.length()).map { arr.optString(it) } else a.optString(key).lines()
        return raw.map { it.trim().removePrefix("-").trim() }.filter { it.isNotEmpty() }.take(12)
    }

    private val COLORS = listOf("bg", "surface1", "surface2", "text1", "text2", "accent")

    enum class Kind { BOOL, INT, ENUM, TEXT, THEME_PACK }

    data class Setting(val key: String, val kind: Kind, val help: String, val values: List<String> = emptyList(), val min: Int = 0, val max: Int = 0,
        /** v0.1.95: a guard rail the agent may switch ON but never OFF. */ val tightenOnly: Boolean = false)

    val SETTINGS: List<Setting> = listOf(
        Setting("theme", Kind.ENUM, "app theme", listOf("dark", "light", "system", "oled", "dynamic")),
        Setting("app_icon", Kind.ENUM, "launcher icon style", listOf("classic", "light", "desert", "night", "emerald")),
        Setting("theme_pack", Kind.THEME_PACK, "custom theme you design: JSON {name, dark, bg, surface1, surface2, text1, text2, accent} with #RRGGBB colors; applying it switches theme to custom"),
        Setting("language", Kind.ENUM, "app language", listOf("ar", "en", "system")),
        Setting("editor_font_size", Kind.INT, "code editor font size (sp)", min = 10, max = 28),
        Setting("editor_wrap", Kind.BOOL, "wrap long lines in the editor"),
        Setting("terminal_font_size", Kind.INT, "terminal font size (sp)", min = 8, max = 24),
        Setting("voice_auto_send", Kind.BOOL, "send voice input as soon as it is recognized"),
        Setting("voice_lang", Kind.TEXT, "speech language tag, e.g. ar-SA or en-US"),
        Setting("daily_digest", Kind.BOOL, "morning digest notification (uncommitted work and spend)"),
        Setting("keep_in_background", Kind.BOOL, "keep agent runs alive in the background"),
        Setting("team_mode", Kind.BOOL, "the Chief staffs big tasks with a team of agents"),
        Setting("falcon_router", Kind.BOOL, "route simple steps to cheaper models"),
        Setting("auto_compact", Kind.BOOL, "compact long conversations automatically"),
        Setting("plan_first", Kind.BOOL, "show a plan for approval before big tasks"),
        Setting("learning_mode", Kind.BOOL, "explain while working, for learning"),
        Setting("parallel_tools", Kind.BOOL, "run read-only tools side by side"),
        Setting("session_summary", Kind.BOOL, "keep a running session summary"),
        Setting("skills_enabled", Kind.BOOL, "use installed skills"),
        Setting("desert", Kind.ENUM, "offline/data-saving mode", listOf("off", "auto", "always")),
        // v0.1.95: cloud, memory, review and quality switches
        Setting("cloud_enabled", Kind.BOOL, "cloud workspace (cloud_run/cloud_test/cloud_desktop); needs the user's cloud token"),
        Setting("smart_router", Kind.BOOL, "pick the model per step automatically"),
        Setting("agent_mode", Kind.ENUM, "single agent or reviewer pair", listOf("single", "review")),
        Setting("review_auto_tests", Kind.BOOL, "reviewer runs tests automatically"),
        Setting("retry_llm", Kind.BOOL, "retry failed model calls"),
        Setting("task_journal", Kind.BOOL, "keep a task journal"),
        Setting("memory_relevance", Kind.BOOL, "attach only relevant memories"),
        Setting("memory_lessons", Kind.BOOL, "learn lessons from finished tasks"),
        Setting("auto_attach_skills", Kind.BOOL, "attach matching skills automatically"),
        Setting("team_cost_estimate", Kind.BOOL, "estimate cost before a team run"),
        Setting("keep_last_apk", Kind.BOOL, "keep the last built APK"),
        Setting("verify_before_done", Kind.BOOL, "verify work before finishing (you may only turn it on)", tightenOnly = true),
        Setting("smart_loop_guard", Kind.BOOL, "stop runaway loops (you may only turn it on)", tightenOnly = true),
        Setting("confirm_risky_commands", Kind.BOOL, "ask before risky commands (you may only turn it on)", tightenOnly = true),
        Setting("untrusted_marking", Kind.BOOL, "mark web/tool text as untrusted (you may only turn it on)", tightenOnly = true),
        Setting("audit_log", Kind.BOOL, "keep an audit log (you may only turn it on)", tightenOnly = true),
        Setting("git_name", Kind.TEXT, "commit author name"),
        Setting("git_email", Kind.TEXT, "commit author email"),
    )

    /** Settings only the user may change (the agent must never loosen its own guard rails or touch money/keys). */
    val USER_ONLY = setOf(
        "approve_all", "approval_mode", "max_steps", "max_minutes", "max_cost", "spend_cap", "budget", "cloud_proxy", "cloud_daily_minutes",
        "global_memory", "api_key", "api_keys", "provider_keys", "github_token", "cloud_token", "billing", "payment",
        "active_provider", "release_keystore",
    )

    val SCREENS: Map<String, String> = linkedMapOf(
        "home" to "the main shell",
        "chat" to "Saqr Chat tab (the app conversation)",
        "code" to "Saqr Code tab (projects, templates, building)",
        "projects" to "Saqr Projects tab (showcase of finished work)",
        "computer" to "Saqr Computer tab (the cloud computer: status, usage, quick jobs, cloud + device controls)",
        "tasks" to "the task log: every delegated task with its status, timeline and controls",
        "settings" to "settings home",
        "accounts" to "accounts: connect GitHub / sign in",
        "appearance" to "theme and Theme Studio",
        "language" to "app language",
        "privacy" to "privacy",
        "editor" to "editor settings",
        "terminal" to "terminal settings",
        "models" to "AI providers, models and keys",
        "agent" to "agent behavior and approvals",
        "tools" to "MCP servers, skills and packs",
        "voice" to "voice input",
        "cloud" to "cloud workspace and device engine",
        "build" to "build and APK",
        "git" to "git and sync",
        "billing" to "plan and billing",
        "about" to "about and guide",
    )

    val SYSTEM_PAGES: Map<String, String> = linkedMapOf(
        "notifications" to "this app's notification settings",
        "battery" to "battery optimization (let runs keep going in the background)",
        "accessibility" to "accessibility services (needed for phone_do)",
        "app_info" to "this app's Android info page (permissions, storage)",
        "wifi" to "Wi-Fi settings",
        "developer" to "Android developer options",
    )

    val TEMPLATES = listOf("empty", "web", "python", "node", "compose", "ime", "lite_web")

    fun describeAll(t: Target): String = buildString {
        t.info().takeIf { it.isNotBlank() }?.let { append(it).append("\n\n") }
        append("Settings you can change (key = current value · what it is):\n")
        for (s in SETTINGS) {
            val v = if (s.kind == Kind.THEME_PACK) (if (t.get("theme") == "custom") "applied" else "none") else t.get(s.key) ?: "?"
            append("- ").append(s.key).append(" = ").append(v).append(" · ").append(s.help)
            when (s.kind) {
                Kind.ENUM -> append(" [").append(s.values.joinToString("|")).append(']')
                Kind.INT -> append(" [").append(s.min).append("..").append(s.max).append(']')
                else -> {}
            }
            append('\n')
        }
        append("\nScreens you can open: ").append(SCREENS.keys.joinToString(", ")).append(", project:<name>\n")
        append("Projects: ").append(t.projects().take(30).joinToString(", ").ifEmpty { "(none)" }).append('\n')
        append("System pages (action=system): ").append(SYSTEM_PAGES.keys.joinToString(", ")).append('\n')
        append("Other actions: open_url (user's browser), share, copy, new_project (name, template: ").append(TEMPLATES.joinToString("|")).append("), ")
        append("handoff (project, request, optional requirements[] and constraints[]: delegate coding work to that project's session; it runs in the background and its progress shows in this chat), improve_app (request: a change to Saqr Code itself)\n")
        append("Only the user changes approvals, safety switches, API keys, cloud tokens and billing (open their screen instead).")
    }

    /** Validates [raw] for [s]; returns the normalized value or an error line. */
    fun validate(s: Setting, raw: String): Result<String> {
        val v = raw.trim()
        return when (s.kind) {
            Kind.BOOL -> when (v.lowercase()) {
                "true", "on", "1", "yes", "نعم", "تشغيل" -> Result.success("true")
                "false", "off", "0", "no", "لا", "إيقاف", "ايقاف" -> Result.success("false")
                else -> Result.failure(IllegalArgumentException("${s.key} takes true or false"))
            }
            Kind.INT -> v.toIntOrNull()?.takeIf { it in s.min..s.max }?.let { Result.success(it.toString()) }
                ?: Result.failure(IllegalArgumentException("${s.key} takes a number from ${s.min} to ${s.max}"))
            Kind.ENUM -> v.lowercase().takeIf { it in s.values }?.let { Result.success(it) }
                ?: Result.failure(IllegalArgumentException("${s.key} takes one of ${s.values.joinToString(", ")}"))
            Kind.TEXT -> if (v.isEmpty() || v.length > 80 || v.any { it == '\n' }) Result.failure(IllegalArgumentException("${s.key} takes one short line"))
                else Result.success(v)
            Kind.THEME_PACK -> runCatching { JSONObject(v) }.fold(
                { o ->
                    val hex = Regex("^#?[0-9a-fA-F]{6}$")
                    val missing = COLORS.filter { !hex.matches(o.optString(it)) }
                    if (missing.isEmpty()) { COLORS.forEach { k -> o.put(k, "#" + o.optString(k).removePrefix("#").uppercase()) }; Result.success(o.toString()) } else Result.failure(IllegalArgumentException("theme_pack needs #RRGGBB colors for: " + missing.joinToString(", ")))
                },
                { Result.failure(IllegalArgumentException("theme_pack must be a JSON object")) },
            )
        }
    }

    /** v0.1.96: what needs the user's tap first (anything that changes the app or leaves it); reading, in-app navigation and copy do not. */
    fun needsApproval(a: JSONObject): Boolean = a.optString("action", "get").lowercase() in setOf("set", "open_url", "share", "system", "new_project", "handoff", "improve_app")

    /** One line for the approval card, in the user's language. */
    fun describe(a: JSONObject, ar: Boolean): String {
        val v = a.optString("value").let { if (it.length > 60) it.take(57) + "…" else it }
        return when (a.optString("action").lowercase()) {
            "set" -> if (a.optString("key") == "theme_pack") (if (ar) "تطبيق سمة مخصصة جديدة" else "Apply a new custom theme")
                else (if (ar) "تغيير الإعداد ${a.optString("key")} إلى «$v»" else "Change ${a.optString("key")} to \"$v\"")
            "open_url" -> (if (ar) "فتح الرابط في متصفحك: " else "Open in your browser: ") + a.optString("url").take(120)
            "share" -> if (ar) "مشاركة نص عبر تطبيق تختاره" else "Share text with an app you pick"
            "system" -> (if (ar) "فتح إعدادات أندرويد: " else "Open Android settings: ") + a.optString("screen").ifBlank { a.optString("page") }
            "new_project" -> (if (ar) "إنشاء مشروع جديد: " else "Create a new project: ") + a.optString("name")
            "handoff" -> (if (ar) "إرسال طلب إلى صقر كود في «" else "Send a request to Saqr Code in \"") + a.optString("project") + (if (ar) "»: " else "\": ") + a.optString("request").take(100)
            "improve_app" -> (if (ar) "تطوير صقر نفسه: " else "Improve Saqr itself: ") + a.optString("request").take(100)
            else -> a.optString("action")
        }
    }

    fun handle(a: JSONObject, t: Target): String = when (a.optString("action", "get").lowercase()) {
        "get", "list" -> describeAll(t)
        "set" -> {
            val key = a.optString("key").trim().lowercase()
            val raw = if (a.has("value")) a.get("value").let { if (it is JSONObject) it.toString() else it.toString() } else ""
            val s = SETTINGS.firstOrNull { it.key == key }
            when {
                key in USER_ONLY || USER_ONLY.any { key.contains(it) } -> "Refused: only the user changes '$key'. Offer to open its screen with action=open."
                s == null -> "Error: unknown setting '$key'. Call action=get to see what can be changed."
                s.tightenOnly && validate(s, raw).getOrNull() == "false" -> "Refused: '$key' is a guard rail; you may turn it on, only the user turns it off."
                else -> validate(s, raw).fold(
                    { v -> t.set(key, v); "Done: $key = " + (if (s.kind == Kind.THEME_PACK) "custom pack applied" else v) + "." },
                    { e -> "Error: " + e.message },
                )
            }
        }
        "open" -> {
            val screen = a.optString("screen").trim()
            when {
                screen.startsWith("project:") && screen.removePrefix("project:").isNotBlank() ->
                    if (t.open(screen)) "Opened ${screen.removePrefix("project:")}." else "Error: no project named '${screen.removePrefix("project:")}'."
                screen.lowercase() in SCREENS -> if (t.open(screen.lowercase())) "Opened ${screen.lowercase()} (${SCREENS[screen.lowercase()]})." else "Error: could not open $screen."
                else -> "Error: unknown screen '$screen'. Screens: " + SCREENS.keys.joinToString(", ") + ", project:<name>."
            }
        }
        "open_url" -> {
            val url = a.optString("url").trim()
            when {
                !Regex("^https?://[^\\s]+$", RegexOption.IGNORE_CASE).matches(url) || url.length > 2000 -> "Error: open_url takes one http(s) link."
                t.openUrl(url) -> "Opened $url in the user's browser."
                else -> "Error: no browser app could open the link."
            }
        }
        "share" -> {
            val text = a.optString("text").trim()
            if (text.isEmpty() || text.length > 20_000) "Error: share takes text (up to 20,000 characters)."
            else if (t.share(text)) "Share sheet shown; the user picks where it goes." else "Error: sharing is not available."
        }
        "copy" -> {
            val text = a.optString("text")
            if (text.isEmpty() || text.length > 100_000) "Error: copy takes text." else if (t.copy(text)) "Copied to the clipboard." else "Error: clipboard not available."
        }
        "system" -> {
            val page = a.optString("screen").ifBlank { a.optString("page") }.trim().lowercase()
            when {
                page !in SYSTEM_PAGES -> "Error: unknown system page '$page'. Pages: " + SYSTEM_PAGES.keys.joinToString(", ") + "."
                t.openSystem(page) -> "Opened Android $page settings (${SYSTEM_PAGES[page]}). Tell the user what to switch."
                else -> "Error: this phone has no $page page."
            }
        }
        "new_project" -> {
            val name = a.optString("name").trim()
            val template = a.optString("template", "empty").trim().lowercase().ifBlank { "empty" }
            when {
                name.isEmpty() || name.length > 60 -> "Error: new_project takes a name (up to 60 characters)."
                template !in TEMPLATES -> "Error: template must be one of " + TEMPLATES.joinToString(", ") + "."
                else -> t.createProject(name, template).fold(
                    { saved -> "Created project '$saved' ($template)." + if (a.optBoolean("open", false) && t.open("project:$saved")) " Opened it." else "" },
                    { e -> "Error: " + (e.message ?: "could not create the project") },
                )
            }
        }
        "handoff" -> {
            val project = a.optString("project").ifBlank { a.optString("name") }.trim().removePrefix("project:")
            val request = a.optString("request").ifBlank { a.optString("text") }.trim()
            when {
                project.isEmpty() || request.isEmpty() -> "Error: handoff takes project and request."
                project !in t.projects() -> "Error: no project named '$project'. Create it first with new_project."
                else -> t.delegate(project, request, lines(a, "requirements"), lines(a, "constraints")) ?: when {
                    t.handoff(project, request) -> "Handed to Saqr Code in '$project'; the request is running there. Tell the user they can follow it in the Code tab."
                    else -> "Error: could not open '$project'."
                }
            }
        }
        "improve_app" -> {
            val request = a.optString("request").ifBlank { a.optString("text") }.trim()
            if (request.isEmpty() || request.length > 4000) "Error: improve_app takes the requested change (up to 4,000 characters)." else t.improveApp(request)
        }
        else -> "Error: action must be get, set, open, open_url, share, copy, system, new_project, handoff or improve_app."
    }
}

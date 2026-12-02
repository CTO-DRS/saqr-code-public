package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.services.ai.ToolSpec
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Tool schemas exposed to the model + pure file helpers. */
object Tools {
    const val LIST = "list_files"
    const val READ = "read_file"
    const val WRITE = "write_file"
    const val EDIT = "edit_file"
    const val MULTI_EDIT = "multi_edit_file"
    const val MOVE = "move_file"
    const val CLOUD_RUN = "cloud_run"
    const val CLOUD_TEST = "cloud_test"
    const val CLOUD_SYNC = "cloud_sync"
    const val CLOUD_DESKTOP = "cloud_desktop"
    const val DEVICE_RUN = "device_run"
    const val PHONE_DO = "phone_do"
    const val SCREEN_READ = "screen_read"
    const val DELETE = "delete_file"
    const val RUN = "run_command"
    const val SEARCH = "search"
    const val PROJECT_SEARCH = "project_search"
    const val PLAN = "update_plan"
    const val ASK = "ask_user"
    const val SCHEDULE = "schedule_task"
    const val BROWSER = "browser"
    const val DOCUMENT = "make_document"
    const val APP = "app_control"
    const val MEMORY_SAVE = "memory_save"
    const val MEMORY_FORGET = "memory_forget"
    const val GIT_STATUS = "git_status"
    const val GIT_DIFF = "git_diff"
    const val GIT_LOG = "git_log"
    const val GIT_COMMIT = "git_commit"
    const val GIT_BRANCH = "git_branch"
    const val GIT_PULL = "git_pull"
    const val GIT_PUSH = "git_push"
    const val WEB_SEARCH = "web_search"
    const val WEB_FETCH = "web_fetch"
    const val LINT = "lint_project"
    const val TESTS = "run_tests"
    const val RELEASE_CHECK = "release_check"
    const val RELEASE_TAG = "release_tag"

    val GIT = setOf(GIT_STATUS, GIT_DIFF, GIT_LOG, GIT_COMMIT, GIT_BRANCH, GIT_PULL, GIT_PUSH)

    val CLOUD = setOf(CLOUD_RUN, CLOUD_TEST, CLOUD_SYNC, CLOUD_DESKTOP)

    val MUTATING = setOf(WRITE, EDIT, MULTI_EDIT, MOVE, DELETE)

    private fun schema(props: JSONObject, required: List<String>) =
        JSONObject().put("type", "object").put("properties", props).put("required", JSONArray(required))

    private fun p(type: String, desc: String) = JSONObject().put("type", type).put("description", desc)

    val specs: List<ToolSpec> = listOf(
        ToolSpec(LIST, "List files and folders in the project. Paths are relative to the project root.",
            schema(JSONObject()
                .put("path", p("string", "Folder relative to project root. Default '.'"))
                .put("recursive", p("boolean", "List recursively (max 400 entries). Default true")), emptyList())),
        ToolSpec(READ, "Read a text file. Optionally a 1-based inclusive line range. When a big file is truncated, the result ends with a symbol outline (line| declaration) so you can pick the right range.",
            schema(JSONObject()
                .put("path", p("string", "File path relative to project root"))
                .put("start_line", p("integer", "First line (1-based)"))
                .put("end_line", p("integer", "Last line (inclusive)")), listOf("path"))),
        ToolSpec(WRITE, "Create or fully overwrite a file with complete content. Put `path` first. Never write placeholders like '...rest of code'.",
            schema(JSONObject()
                .put("path", p("string", "File path relative to project root"))
                .put("content", p("string", "The complete file content")), listOf("path", "content"))),
        ToolSpec(EDIT, "Replace an exact snippet in an existing file. old_string must match exactly once unless replace_all is true. Prefer this for small changes.",
            schema(JSONObject()
                .put("path", p("string", "File path relative to project root"))
                .put("old_string", p("string", "Exact existing text to replace"))
                .put("new_string", p("string", "Replacement text"))
                .put("replace_all", p("boolean", "Replace every occurrence")), listOf("path", "old_string", "new_string"))),
        ToolSpec(MULTI_EDIT, "Apply several exact replacements to ONE existing file in order, all or nothing. Use it instead of many edit_file calls on the same file; each old_string is matched against the result of the previous edit.",
            schema(JSONObject()
                .put("path", p("string", "File path relative to project root"))
                .put("edits", JSONObject().put("type", "array").put("description", "Ordered edits")
                    .put("items", schema(JSONObject()
                        .put("old_string", p("string", "Exact existing text to replace"))
                        .put("new_string", p("string", "Replacement text"))
                        .put("replace_all", p("boolean", "Replace every occurrence")), listOf("old_string", "new_string")))), listOf("path", "edits"))),
        ToolSpec(MOVE, "Rename or move a text file inside the project (the destination must not exist). Shown to the user as a delete plus a create, so it goes through the same approval and undo.",
            schema(JSONObject()
                .put("path", p("string", "Existing file path relative to project root"))
                .put("to", p("string", "New file path relative to project root")), listOf("path", "to"))),
        ToolSpec(CLOUD_RUN, "Run a shell command in the user's CLOUD workspace (a fast Debian 13 Linux machine (not Alpine: there is no apk) with Node 24, npm, Python 3, pip and git already installed. Java is NOT preinstalled. Install system packages with `sudo apt-get install -y <pkg>` (passwordless sudo, no root login). It starts empty and gets a copy of the project first, never secrets). Use it for builds, installs and tests the phone terminal is too slow for. Results are text. The user's saved cloud secrets are available there as environment variables (you never see their values; list the names with `env | cut -d= -f1`). Fails with a clear message if the cloud workspace is off or the daily limit is used.",
            schema(JSONObject()
                .put("command", p("string", "Shell command, run in the project root"))
                .put("timeout_sec", p("integer", "Max seconds (default 300, cap 600)")), listOf("command"))),
        ToolSpec(PHONE_DO, "Do one fixed phone command on THIS Android phone through a system intent: open_app, alarm, timer, settings (open a settings page), message (prepare an SMS, the user presses send), dial (open the dialer, the user presses call), maps, web. It never sends, calls or changes a setting by itself, and the user approves each one. Saqr must be in front.",
            schema(JSONObject()
                .put("action", p("string", "open_app | alarm | timer | settings | message | dial | maps | web"))
                .put("app", p("string", "open_app: app name or package"))
                .put("hour", p("integer", "alarm: 0-23")).put("minute", p("integer", "alarm: 0-59"))
                .put("seconds", p("integer", "timer: 1-86400")).put("label", p("string", "alarm or timer label"))
                .put("page", p("string", "settings: " + com.ctodrs.saqrcode.services.device.PhoneActions.SETTINGS.keys.joinToString(" | ")))
                .put("text", p("string", "message: the text")).put("to", p("string", "message: phone number (optional)"))
                .put("number", p("string", "dial: phone number")).put("query", p("string", "maps: place or search"))
                .put("url", p("string", "web: http(s) link")), listOf("action"))),
        ToolSpec(SCREEN_READ, "Read the text on the screen the user is looking at right now (buttons, labels, fields; password fields stay hidden). Needs Shizuku and the user's approval. Use it when the user asks what is on their screen.",
            schema(JSONObject(), emptyList())),
        ToolSpec(DEVICE_RUN, "Run one shell command on THIS Android phone through the device command engine (Shizuku shell when ready, else the app's own shell). Read-only commands (getprop, dumpsys, cat /proc/*, pm list) run at once. Anything that changes the phone shows the user an approval card with a plain-words risk reason and runs only if they tap yes. Every command is written to an audit log. Never try to get around a refusal.",
            schema(JSONObject()
                .put("command", p("string", "Shell command to run on the phone"))
                .put("timeout_sec", p("integer", "Max seconds (default 30, cap 120)")), listOf("command"))),
        ToolSpec(CLOUD_TEST, "Detect the project's test command (gradlew, npm, pytest) and run it in the cloud workspace. Returns pass/fail output.",
            schema(JSONObject().put("timeout_sec", p("integer", "Max seconds (default 600)")), emptyList())),
        ToolSpec(CLOUD_DESKTOP, "Drive a live Linux desktop (1024x768) on the user's cloud machine, for sites or apps with no API. Actions: start (once), look (a vision model describes the screen and lists clickable things with estimated x,y; use ask to focus), click (x,y), type (text), key (e.g. Return, ctrl+l). Look after every click. Never type passwords or secrets the user has not given you; never sign in by guessing. Counts against the free cloud minutes.",
            schema(JSONObject()
                .put("action", p("string", "start | look | click | type | key"))
                .put("x", p("integer", "click x, 0-1023"))
                .put("y", p("integer", "click y, 0-767"))
                .put("text", p("string", "text to type (max 500 chars)"))
                .put("key", p("string", "key name or combo"))
                .put("ask", p("string", "what to look for")), listOf("action"))),
        ToolSpec(CLOUD_SYNC, "Copy the current project to the cloud workspace now (cloud_run and cloud_test already do this automatically when files changed).",
            schema(JSONObject(), emptyList())),
        ToolSpec(DELETE, "Delete a file in the project.",
            schema(JSONObject().put("path", p("string", "File path relative to project root")), listOf("path"))),
        ToolSpec(RUN, "Run a shell command in the project's Linux terminal (Alpine via proot, cwd=/workspace = project root). Use `apk add <pkg>` to install tools. Non-interactive only; servers must listen on 127.0.0.1. Dangerous commands are blocked.",
            schema(JSONObject()
                .put("command", p("string", "Shell command"))
                .put("timeout_sec", p("integer", "Timeout in seconds (default 120, max 600)")), listOf("command"))),
        ToolSpec(SEARCH, "Search file contents in the project (case-insensitive substring, or regex).",
            schema(JSONObject()
                .put("query", p("string", "Text or regex to search for"))
                .put("regex", p("boolean", "Treat query as a regular expression"))
                .put("path", p("string", "Folder to search, default '.'")), listOf("query"))),
        ToolSpec(PROJECT_SEARCH, "Search the project's symbol index (files, classes, objects, interfaces, enums, functions) — instant. Use this FIRST to locate where something lives (file:line) instead of listing directories or reading whole files. Understands Arabic and English names.",
            schema(JSONObject()
                .put("query", p("string", "A symbol/class/function/file name or path fragment (Arabic or English)")), listOf("query"))),
        ToolSpec(WEB_SEARCH, "Search the public web (DuckDuckGo) for current docs, API references and error messages. Returns titles, URLs and snippets; follow a URL with web_fetch to read the full page.",
            schema(JSONObject()
                .put("query", p("string", "Search keywords"))
                .put("max_results", p("integer", "1–10, default 6")), listOf("query"))),
        ToolSpec(WEB_FETCH, "Fetch a public web page by URL and return its readable text (HTML stripped, capped). Use for documentation and error pages found by web_search. Private/local addresses are blocked by policy.",
            schema(JSONObject()
                .put("url", p("string", "http(s) URL to fetch"))
                .put("max_chars", p("integer", "Max characters of text (default 8000)")), listOf("url"))),
        ToolSpec(LINT, "Run quick quality checks on the project: node --check for JS, py_compile for Python, JSON validation and HTML tag balance. Returns file:line issues. Needs nodejs/python3 installed in the terminal for their checks.",
            schema(JSONObject(), emptyList())),
        ToolSpec(RELEASE_CHECK, "Read-only release readiness check for an Android project: version name and code, a matching CHANGELOG.md entry, and secret-looking files in the tree. It never builds, signs, pushes or publishes. Use it before telling the user a release is ready.",
            schema(JSONObject(), emptyList())),
        ToolSpec(RELEASE_TAG, "Publish step for a release: runs the release check, then asks the user to approve creating the tag v<versionName> on HEAD and pushing only that tag to origin. Never uses signing keys, never builds, never moves or deletes an existing tag. A CI workflow on the remote may build from the tag.",
            schema(JSONObject(), emptyList())),
        ToolSpec(TESTS, "Detect and run the project's tests (npm test, pytest or python unittest) in the terminal and return the runner output. If no tests exist, offer to write them.",
            schema(JSONObject(), emptyList())),
        ToolSpec(PLAN, "Create or replace your step-by-step plan for the current task. The user sees it as a progress pill. Send the full list every time.",
            schema(JSONObject().put("items", JSONObject().put("type", "array").put("description", "Ordered steps")
                .put("items", JSONObject().put("type", "object")
                    .put("properties", JSONObject()
                        .put("title", p("string", "Short step title in the user's language"))
                        .put("status", JSONObject().put("type", "string").put("enum", JSONArray(listOf("pending", "in_progress", "done")))))
                    .put("required", JSONArray(listOf("title", "status"))))), listOf("items"))),
        AskUserTool.spec,
        ToolSpec(BROWSER, "A real web browser on the phone (JavaScript runs, so it works on sites web_fetch cannot read). Actions: open (url), read (current page again), click (index), type (index, text, submit), scroll (direction up|down), back, close. Every result is the page text plus numbered interactive elements; use those numbers for click/type. Prefer web_search/web_fetch for plain docs. Never type passwords or payment details, and never buy, post or send anything without the user's explicit request.",
            schema(JSONObject()
                .put("action", JSONObject().put("type", "string").put("enum", JSONArray(listOf("open", "read", "click", "type", "scroll", "back", "close"))))
                .put("url", p("string", "open: http(s) address"))
                .put("index", p("integer", "click/type: element number from the last result"))
                .put("text", p("string", "type: text to enter"))
                .put("submit", p("boolean", "type: press Enter / submit the form after typing"))
                .put("direction", p("string", "scroll: up or down (default down)"))
                .put("max_chars", p("integer", "page text cap (default 6000)")), listOf("action"))),
        ToolSpec(DOCUMENT, "Turn Markdown into a finished, styled deliverable in the project: a self-contained HTML page (path ends .html) or an A4 PDF (path ends .pdf). Right-to-left is automatic for Arabic. Use it when the user asks for a report, a document, a README page, a spec or a landing page they can open or share. It refuses to overwrite an existing file unless overwrite=true.",
            schema(JSONObject()
                .put("path", p("string", "Output path in the project, ending .html or .pdf (e.g. docs/report.pdf)"))
                .put("title", p("string", "Document title (shown as the heading)"))
                .put("content", p("string", "The body in Markdown: headings, lists, tables, code blocks, links"))
                .put("overwrite", p("boolean", "Replace the file if it exists (default false)")), listOf("path", "title", "content"))),
        ToolSpec(APP, "Control Saqr Code itself for the user: action=get lists every setting you may change with its value, the screens and the projects; action=set changes one (key, value), e.g. theme=light, language=ar, editor_font_size=16, team_mode=true, or theme_pack = a JSON theme you design ({name, dark, bg, surface1, surface2, text1, text2, accent} as #RRGGBB, readable contrast); action=open shows a screen (accounts to connect GitHub or sign in, models for AI keys, appearance, cloud, settings, project:<name> …); action=open_url opens a link in the user's own browser; action=share opens the share sheet with text; action=copy puts text on the clipboard; action=system opens an Android page (notifications, battery, accessibility, app_info, wifi, developer); action=new_project creates a project (name, template, open=true to jump in). action=handoff delegates coding work to a project's own session (project, request, optional requirements/constraints): it runs in the background, its progress and approvals show in the SAQR AI chat, and an identical request is not run twice. action=improve_app asks for a change to Saqr Code itself (request). Guard rails such as confirm_risky_commands may be turned on, never off. Approvals, safety switches, API keys, tokens and billing are the user's: open their screen and tell them what to tap. Say what you changed.",
            schema(JSONObject()
                .put("action", JSONObject().put("type", "string").put("enum", JSONArray(listOf("get", "set", "open", "open_url", "share", "copy", "system", "new_project", "handoff", "improve_app"))))
                .put("url", p("string", "open_url: http(s) link"))
                .put("text", p("string", "share/copy: the text"))
                .put("name", p("string", "new_project: project name"))
                .put("template", p("string", "new_project: empty|web|python|node|compose|ime|lite_web"))
                .put("open", p("boolean", "new_project: open it after creating"))
                .put("key", p("string", "set: setting key from action=get"))
                .put("value", p("string", "set: new value (true/false, a number, an option, or theme JSON)"))
                .put("screen", p("string", "open: screen name from action=get, or project:<name>; system: Android page"))
                // v0.2.1 SAQR AI phase 3: handoff = a delegation to a project session (improve_app takes request too)
                .put("project", p("string", "handoff: the target project's name"))
                .put("request", p("string", "handoff/improve_app: the self-contained task (goal) for that project"))
                .put("requirements", JSONObject().put("type", "array").put("items", JSONObject().put("type", "string")).put("description", "handoff: what the result must include"))
                .put("constraints", JSONObject().put("type", "array").put("items", JSONObject().put("type", "string")).put("description", "handoff: limits to respect (files not to touch, style, no new libraries…)")), listOf("action"))),
        ToolSpec(SCHEDULE, "Schedule a prompt to run later in THIS project's chat, as if the user sent it: once (when = 'YYYY-MM-DD HH:MM' local, or 'in 30m' / 'in 2h'), every day (daily_at = 'HH:MM'), or every N minutes (every_minutes >= 15). Use only when the user asks for something later or recurring (a nightly test run, a morning dependency check, a reminder). Write the prompt so it stands alone. Also: action=list shows this project's tasks, action=cancel with id stops one.",
            schema(JSONObject()
                .put("action", JSONObject().put("type", "string").put("enum", JSONArray(listOf("create", "list", "cancel"))).put("description", "Default create"))
                .put("prompt", p("string", "create: the full instruction to run at that time"))
                .put("when", p("string", "create once: 'YYYY-MM-DD HH:MM' (device local time) or 'in 45m' / 'in 3h'"))
                .put("daily_at", p("string", "create daily: 'HH:MM' 24h local time"))
                .put("every_minutes", p("integer", "create repeating: minutes between runs, at least 15"))
                .put("id", p("string", "cancel: the task id from list")), emptyList())),
        ToolSpec(MEMORY_SAVE, "Save a durable memory about the user or this project (kept across sessions, auto-recalled): a decision (stack, architecture, naming), a user preference (language, style, workflow) or a project fact (entry points, conventions, how to run). Use one concise key + one short value; saving the same key again updates it. Never store secrets (passwords, tokens, API keys) — they are refused.",
            schema(JSONObject()
                .put("key", p("string", "Short stable name for the memory, e.g. 'state management' or 'لغة الواجهة'"))
                .put("value", p("string", "The memory itself, one or two sentences"))
                .put("kind", JSONObject().put("type", "string").put("enum", JSONArray(listOf("preference", "decision", "fact")))
                    .put("description", "preference = how the user likes things, decision = what was agreed, fact = how the project is. Default fact"))
                .put("type", JSONObject().put("type", "string").put("enum", JSONArray(listOf("note", "decision", "architecture", "dependency", "convention", "lesson", "preference")))
                    .put("description", "Optional finer category: architecture (structure/design), dependency (libraries/versions), convention (naming/style rules), lesson (an error and how it was fixed)"))
                .put("files", JSONObject().put("type", "array").put("items", JSONObject().put("type", "string"))
                    .put("description", "Optional project-relative files this memory is about (flagged stale if they disappear)"))
                .put("scope", JSONObject().put("type", "string").put("enum", JSONArray(listOf("project", "global")))
                    .put("description", "project (default). global = a personal preference of the user for ALL projects; only when the user asked for it — refused unless they enabled global memory")), listOf("key", "value"))),
        ToolSpec(MEMORY_FORGET, "Delete memories by key, or by words that appear in a key or value. Use when the user corrects or retracts something remembered.",
            schema(JSONObject().put("key", p("string", "Exact key, or words contained in the key/value to forget"))
                .put("scope", JSONObject().put("type", "string").put("enum", JSONArray(listOf("project", "global")))
                    .put("description", "project (default) or global (the user's cross-project preferences)")), listOf("key"))),
    ) + GitTools.specs

    val IGNORED_DIRS = setOf(".git", "node_modules", "build", ".gradle", "__pycache__", ".venv", "dist", ".saqr")

    /** Resolve a model-supplied path safely inside [root]. */
    fun resolve(root: File, path: String?): File {
        val clean = (path ?: ".").trim().removePrefix("/workspace").trimStart('/').ifEmpty { "." }
        val f = File(root, clean).canonicalFile
        val r = root.canonicalFile
        require(f.path == r.path || f.path.startsWith(r.path + File.separator)) { "Path escapes the project: $path" }
        return f
    }

    fun rel(root: File, f: File): String = f.canonicalFile.relativeTo(root.canonicalFile).path.ifEmpty { "." }

    fun listFiles(root: File, path: String?, recursive: Boolean, max: Int = 400): String {
        val dir = resolve(root, path)
        if (!dir.isDirectory) return "Not a directory: $path"
        val out = ArrayList<String>()
        fun walk(d: File, depth: Int) {
            val children = (d.listFiles() ?: emptyArray()).sortedWith(compareBy({ !it.isDirectory }, { it.name }))
            for (c in children) {
                if (out.size >= max) return
                if (c.isDirectory && c.name in IGNORED_DIRS) { out += rel(root, c) + "/ (skipped)"; continue }
                out += if (c.isDirectory) rel(root, c) + "/" else "${rel(root, c)} (${c.length()} B)"
                if (recursive && c.isDirectory && depth < 12) walk(c, depth + 1)
            }
        }
        walk(dir, 0)
        if (out.isEmpty()) return "(empty)"
        return out.joinToString("\n") + if (out.size >= max) "\n…(limit reached)" else ""
    }

    fun projectMap(root: File, max: Int = 150): String = listFiles(root, ".", true, max)

    fun readFile(root: File, path: String?, start: Int?, end: Int?, maxChars: Int = 40_000): String {
        val f = resolve(root, path)
        if (!f.isFile) return "File not found: $path"
        if (f.length() > 2_000_000) return "File too large (${f.length()} bytes)"
        val lines = f.readText().split('\n')
        val s = ((start ?: 1).coerceAtLeast(1)) - 1
        val e = (end ?: lines.size).coerceAtMost(lines.size)
        if (s >= e && lines.isNotEmpty() && !(s == 0 && e == 0)) return "Empty range (file has ${lines.size} lines)"
        val body = lines.subList(s, maxOf(s, e)).mapIndexed { i, l -> "${s + i + 1}| $l" }.joinToString("\n")
        val header = "$path (${lines.size} lines)\n"
        return header + if (body.length > maxChars) body.take(maxChars) + "\n…[truncated; use start_line/end_line]" + SymbolOutline.render(f.name, lines) else body
    }

    /** Applies an exact replacement; returns new content or throws with a helpful message. */
    fun applyEdit(content: String, old: String, new: String, replaceAll: Boolean): String {
        require(old.isNotEmpty()) { "old_string is empty" }
        val count = content.windowedCount(old)
        if (count == 0) {
            // tolerate CRLF / trailing-whitespace differences
            val norm = old.replace("\r\n", "\n")
            if (norm != old && content.contains(norm)) return applyEdit(content, norm, new, replaceAll)
            lineTolerant(content, old, new)?.let { return it }
            throw IllegalArgumentException("old_string not found. Re-read the file and copy the exact text.")
        }
        if (count > 1 && !replaceAll) throw IllegalArgumentException("old_string matches $count times; add more context or set replace_all.")
        return if (replaceAll) content.replace(old, new) else content.replaceFirst(old, new)
    }

    /** v0.1.63: when the exact text is missing, match whole lines ignoring indentation and trailing spaces; only when exactly one place matches. */
    fun lineTolerant(content: String, old: String, new: String): String? {
        val want = old.replace("\r\n", "\n").trim('\n').split("\n").map { it.trim() }
        if (want.all { it.isEmpty() }) return null
        val lines = content.split("\n")
        val hits = ArrayList<Int>()
        for (i in 0..lines.size - want.size) {
            if (want.indices.all { lines[i + it].trim() == want[it] }) hits += i
        }
        if (hits.size != 1) return null
        val at = hits[0]
        val indent = lines[at].takeWhile { it == ' ' || it == '\t' }
        val firstWant = old.trim('\n').lines().first()
        val shift = indent.length - firstWant.takeWhile { it == ' ' || it == '\t' }.length
        val repl = new.trim('\n').split("\n").map { l ->
            if (l.isBlank()) l else if (shift > 0) indent.take(shift) + l else l.drop(minOf(-shift, l.takeWhile { it == ' ' }.length))
        }
        return (lines.subList(0, at) + repl + lines.subList(at + want.size, lines.size)).joinToString("\n")
    }

    /** v0.1.64: pure checks for a move; returns an error text or null. */
    fun moveProblem(srcRel: String, dstRel: String, srcExists: Boolean, dstExists: Boolean): String? = when {
        srcRel == dstRel -> "Source and destination are the same path."
        !srcExists -> "File does not exist: $srcRel"
        dstExists -> "Destination already exists: $dstRel. Pick another name or delete it first."
        else -> null
    }

    /** v0.1.63: ordered edits on one file, all or nothing; the error names the failing edit. */
    fun applyEdits(content: String, edits: JSONArray): String {
        require(edits.length() > 0) { "edits is empty" }
        var cur = content
        for (i in 0 until edits.length()) {
            val e = edits.optJSONObject(i) ?: throw IllegalArgumentException("edit #${i + 1} is not an object")
            cur = try {
                applyEdit(cur, e.optString("old_string"), e.optString("new_string"), e.optBoolean("replace_all"))
            } catch (x: IllegalArgumentException) {
                throw IllegalArgumentException("edit #${i + 1} of ${edits.length()} failed (nothing was changed): ${x.message}")
            }
        }
        return cur
    }

    private fun String.windowedCount(sub: String): Int {
        var i = 0; var c = 0
        while (true) { i = indexOf(sub, i); if (i < 0) return c; c++; i += sub.length }
    }

    fun search(root: File, query: String, regex: Boolean, path: String?, maxHits: Int = 120): String {
        val dir = resolve(root, path)
        val re = if (regex) runCatching { Regex(query, RegexOption.IGNORE_CASE) }.getOrElse { return "Bad regex: ${it.message}" } else null
        val hits = ArrayList<String>()
        dir.walkTopDown().onEnter { it == dir || it.name !in IGNORED_DIRS }.filter { it.isFile && it.length() < 1_000_000 }.forEach { f ->
            if (hits.size >= maxHits) return@forEach
            val text = runCatching { f.readText() }.getOrNull() ?: return@forEach
            if (text.contains('\u0000')) return@forEach
            text.split('\n').forEachIndexed { i, line ->
                if (hits.size < maxHits) {
                    val ok = re?.containsMatchIn(line) ?: line.contains(query, ignoreCase = true)
                    if (ok) hits += "${rel(root, f)}:${i + 1}: ${line.trim().take(200)}"
                }
            }
        }
        return if (hits.isEmpty()) "No matches." else hits.joinToString("\n") + if (hits.size >= maxHits) "\n…(more matches omitted)" else ""
    }

    fun summarizeArgs(name: String, args: JSONObject): String = when (name) {
        RUN -> args.optString("command")
        SEARCH -> "\"" + args.optString("query") + "\""
        LIST -> args.optString("path", ".")
        GIT_COMMIT -> args.optString("message").lineSequence().firstOrNull().orEmpty().take(80)
        GIT_BRANCH -> args.optString("action", "list") + (args.optString("name").takeIf { it.isNotBlank() }?.let { " $it" } ?: "")
        GIT_PUSH, GIT_PULL -> args.optString("remote", "origin") + (args.optString("branch").takeIf { it.isNotBlank() }?.let { " $it" } ?: "")
        GIT_LOG -> "-n " + args.optInt("max_count", 15)
        GIT_STATUS -> "."
        GIT_DIFF -> args.optString("path").ifBlank { if (args.optBoolean("staged")) "--staged" else "." }
        WEB_SEARCH -> "\"" + args.optString("query") + "\""
        WEB_FETCH -> args.optString("url").take(60)
        LINT, TESTS, RELEASE_CHECK -> "auto"
        RELEASE_TAG -> "tag"
        CLOUD_RUN -> args.optString("command")
        CLOUD_TEST -> "tests"
        CLOUD_SYNC -> "sync"
        CLOUD_DESKTOP -> args.optString("action") + " " + args.optString("text").take(40)
        DEVICE_RUN -> args.optString("command")
        PHONE_DO -> args.optString("action")
        SCREEN_READ -> "screen"
        BROWSER -> args.optString("action") + " " + (args.optString("url").ifBlank { args.optInt("index", -1).takeIf { it >= 0 }?.let { "#$it" } ?: "" }).take(60)
        DOCUMENT -> args.optString("path")
        APP -> args.optString("action") + " " + args.optString("key").ifBlank { args.optString("screen") } + (args.optString("value").takeIf { it.isNotBlank() && it.length < 30 }?.let { " = $it" } ?: "")
        SCHEDULE -> args.optString("action", "create") + " " + (args.optString("daily_at").ifBlank { args.optString("when") }.ifBlank { args.optString("id") })
        else -> args.optString("path")
    }
}

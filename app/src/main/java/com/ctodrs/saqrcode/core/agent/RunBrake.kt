package com.ctodrs.saqrcode.core.agent

/**
 * v0.2.12 · The escalation brake: keeps a failing run from turning into a chain of installs and phone actions.
 *
 * - [needsLinux]: a command whose program only exists in the Linux environment (node, npm, python, apk, git…). When
 *   Linux is not installed the command is not run; the user is told once, in the app's language, how to install it.
 * - [nodeTarget] + [isBrowserJs]: `node file.js` on browser JavaScript (DOM code, or a script an HTML page loads) is
 *   refused — node cannot verify it. `node --check` (syntax only) is allowed. HTML/CSS/browser JS are checked with
 *   lint_project and the preview.
 * - [MAX_FAILED_RUNS] failing run/install commands in a row (run_command, cloud_run, device_run; a file change in
 *   between starts the count over) stop the turn: the model gets one tool-less step to summarise and offer options.
 *
 * Pure Kotlin; tested in V0212Test.
 */
object RunBrake {
    const val MAX_FAILED_RUNS = 2

    private val LINUX_PROGRAMS = setOf(
        "node", "nodejs", "npm", "npx", "yarn", "pnpm", "deno", "bun", "python", "python3", "pip", "pip3", "pytest",
        "apk", "apt", "apt-get", "gcc", "g++", "make", "java", "javac", "gradle", "./gradlew", "gradlew", "ruby", "gem",
        "go", "cargo", "rustc", "php", "composer", "git", "tsc", "vite", "proot",
    )
    private val ENV_ASSIGN = Regex("""^[A-Za-z_][A-Za-z0-9_]*=\S*$""")

    /** The program of each command segment (`cd x && node a.js | tee log` → cd, node, tee). */
    fun programs(cmd: String): List<String> = cmd.split(Regex("""&&|\|\||[;|\n]"""))
        .mapNotNull { seg ->
            seg.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                .dropWhile { it == "sudo" || it == "env" || it == "time" || it == "exec" || ENV_ASSIGN.matches(it) }
                .firstOrNull()?.trim('(', ')')
        }

    /** The first Linux-only program [cmd] needs, or null when it can run on Android's own shell. */
    fun needsLinux(cmd: String): String? = programs(cmd).firstOrNull { it in LINUX_PROGRAMS || it.substringAfterLast('/') in LINUX_PROGRAMS }

    /** The message the model gets when a Linux-only command is refused. */
    fun linuxMissing(program: String, cloudOn: Boolean = false) =
        "Error: not run. The Linux environment is not installed, so `$program` is not available on this phone, and it cannot be " +
            "installed from here (no apk, no apt, no phone_do, no app_control). The app has already shown the user how to install Linux from the Terminal tab. " +
            (if (cloudOn) "The cloud workspace is on: cloud_run can run it there if the work really needs it. " else "") +
            "Do not try other installs or workarounds. Finish with a short reply in the user's language: what you would do once Linux is installed, " +
            "or an approach that needs no runtime."

    private val NODE_RUN = Regex("""(?:^|&&|\|\||[;|\n])\s*(?:sudo\s+)?(?:node|nodejs)\s+([^\s;&|-][^\s;&|]*\.(?:m?js|cjs))(?![\w.])""")
    private val DOM = Regex("""\b(document|window|localStorage|sessionStorage|navigator)\s*\.|\bquerySelector(All)?\s*\(|\bgetElementById\s*\(|\balert\s*\(""")
    private val NODE_ONLY = Regex("""\brequire\s*\(|\bprocess\.(argv|exit)|\bmodule\.exports\b|from\s+['"](node:|fs['"]|path['"])""")

    /** The JS file `node` is asked to run in [cmd] (not `node --check`, which only parses), or null. */
    fun nodeTarget(cmd: String): String? = NODE_RUN.find(cmd)?.groupValues?.get(1)

    /** Browser JavaScript: loaded by an HTML page, or DOM code with nothing Node-specific in it. */
    fun isBrowserJs(content: String, loadedByHtml: Boolean): Boolean =
        loadedByHtml || (DOM.containsMatchIn(content) && !NODE_ONLY.containsMatchIn(content))

    /** True when some HTML text loads [fileName] with a `<script src=…>`. */
    fun loadedBy(fileName: String, htmlTexts: Sequence<String>): Boolean {
        val name = Regex.escape(fileName.substringAfterLast('/'))
        val re = Regex("""<script[^>]*\bsrc\s*=\s*["']?[^"'>]*\b$name\b""", RegexOption.IGNORE_CASE)
        return htmlTexts.any { re.containsMatchIn(it) }
    }

    fun browserJs(file: String) =
        "Error: not run. `$file` is browser JavaScript (it uses the page's DOM or an HTML page loads it), so `node` cannot verify it: " +
            "it would fail on document/window and prove nothing. Check HTML/CSS/browser JS with lint_project (or `node --check $file` for syntax), " +
            "and tell the user to open the preview to try it."

    private val EXIT_FAIL = Regex("""^\[(?:cloud · )?(?:exit [1-9]|timed out)|^\[\S+ exit -?[1-9]""")

    /** A run/install command result that counts as a failure: errors, blocks, a non-zero exit on the phone, the cloud or the device. */
    fun isFailedRun(out: String): Boolean =
        LoopDetector.isFailure(out) || EXIT_FAIL.containsMatchIn(out) || out.startsWith("The user REJECTED or the engine refused")

    /** Fed to the model once the brake engages; the next step has no tools. */
    const val STOP_NOTE = "[Saqr] Two commands failed in a row, so this run stops here. Do not call any more tools. Reply to the user now, " +
        "in their language, in a few short lines: what you tried, why it failed, and two concrete options for them (for example installing Linux " +
        "from the Terminal tab, or a different approach). Do not claim that anything worked."

    /** Refusal for a tool call after the brake engaged. */
    const val STOPPED = "Error: not run. The run was stopped after repeated command failures. Reply to the user with a short summary and options instead."
}

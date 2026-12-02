package com.ctodrs.saqrcode.core.agent

import java.io.File

/**
 * v0.1.96 «حارس الملكية» · Saqr Code stays its original developer's, however much the agent evolves it.
 *
 * Inside a checkout of Saqr Code's own source, three code-enforced limits apply to every agent edit
 * unless the signed-in GitHub account is the owner ([OWNER]):
 *  1. Protected files (license, notice, licensing/payment code, signing and release keys, the app's
 *     Gradle identity) cannot be written, moved or deleted.
 *  2. Protected lines (anything naming the developer, the copyright, the package/applicationId or the
 *     app name) must survive every edit unchanged: an edit may add code around them, never remove them.
 *  3. Shell commands that write to a protected file are refused.
 * Everyone else can only propose changes to the original repository ([proposalUrl]).
 * Pure; unit-tested in V0196OwnerGuardTest.
 */
object OwnerGuard {
    const val OWNER = "CTO-DRS"
    const val ORIGIN_REPO = "CTO-DRS/saqr-code-public"

    private val PROTECTED_FILES = listOf(
        Regex("^(LICENSE|LICENCE|NOTICE|COPYING|COPYRIGHT)([._-].*)?$", RegexOption.IGNORE_CASE),
        Regex("^docs/RELEASE_KEYS\\.md$"),
        Regex("^release/.*"),
        Regex("^app/build\\.gradle\\.kts$"),
        Regex("^settings\\.gradle\\.kts$"),
        Regex("^app/src/main/java/com/ctodrs/saqrcode/services/payments/.*"),
        Regex("^app/src/main/java/com/ctodrs/saqrcode/core/agent/OwnerGuard\\.kt$"),
        Regex(".*\\.(jks|keystore|p12|pem|key)$", RegexOption.IGNORE_CASE),
    )

    /** A line holding any of these is owned: it may move, but never disappear or change. */
    private val PROTECTED_MARKERS = listOf(
        "CTO-DRS", "cto.drs", "ctodrs", "Copyright", "©", "applicationId", "app_name", "رشيد", "LicenseCodec", "Ed25519",
    )

    fun isSaqrSource(dir: File): Boolean =
        File(dir, "app/src/main/java/com/ctodrs/saqrcode").isDirectory && File(dir, "settings.gradle.kts").isFile

    fun isOwner(githubUser: String?): Boolean = githubUser.equals(OWNER, ignoreCase = true)

    fun isProtectedFile(rel: String): Boolean = rel.replace('\\', '/').trimStart('/').let { p -> PROTECTED_FILES.any { it.matches(p) } }

    fun protectedLines(text: String?): List<String> =
        text.orEmpty().lineSequence().map { it.trim() }.filter { l -> l.isNotEmpty() && PROTECTED_MARKERS.any { l.contains(it, ignoreCase = true) } }.toList()

    /**
     * Why this change is refused, or null when it may go ahead. [before] null = new file; [after] null = deletion.
     */
    fun check(projectDir: File, rel: String, before: String?, after: String?, githubUser: String?): String? =
        if (!isSaqrSource(projectDir) || isOwner(githubUser)) null else checkPure(rel, before, after)

    fun checkPure(rel: String, before: String?, after: String?): String? {
        if (isProtectedFile(rel)) return refusal("$rel is a protected file")
        val missing = linesRemoved(before, after)
        if (missing.isNotEmpty()) return refusal("the edit removes or changes owned lines in $rel: " + missing.take(3).joinToString(" | ") { it.take(80) })
        return null
    }

    /** Owned lines of [before] (as a multiset) that [after] no longer contains. */
    fun linesRemoved(before: String?, after: String?): List<String> {
        val left = protectedLines(after).groupingBy { it }.eachCount().toMutableMap()
        val gone = ArrayList<String>()
        for (l in protectedLines(before)) {
            val n = left[l] ?: 0
            if (n > 0) left[l] = n - 1 else gone += l
        }
        return gone
    }

    private val WRITE_VERBS = Regex("(^|[;&|\\s])(rm|mv|cp|sed\\s+-i|truncate|tee|chmod|git\\s+(rm|mv|checkout|restore|filter-branch|reset))\\b|>")

    /** Refusal for a shell command in the source tree that writes to a protected file, else null. */
    fun checkCommand(projectDir: File, command: String, githubUser: String?): String? =
        if (!isSaqrSource(projectDir) || isOwner(githubUser)) null else checkCommandPure(command)

    fun checkCommandPure(command: String): String? {
        if (Regex("git\\s+push\\s+.*(--force|-f\\b)").containsMatchIn(command)) return refusal("force-pushing rewrites the original history")
        if (!WRITE_VERBS.containsMatchIn(command)) return null
        val hits = listOf("LICENSE", "LICENCE", "NOTICE", "COPYING", "RELEASE_KEYS", "release/", "build.gradle", "settings.gradle", "payments/", "OwnerGuard", ".jks", ".keystore")
            .filter { command.contains(it, ignoreCase = true) }
        if (Regex("git\\s+push\\s+.*(--force|-f\\b)").containsMatchIn(command)) return refusal("force-pushing rewrites the original history")
        return if (hits.isEmpty()) null else refusal("the command touches protected files (" + hits.joinToString(", ") + ")")
    }

    fun refusal(why: String): String =
        "Refused by the ownership guard: $why. Saqr Code belongs to its original developer ($OWNER); only that account can change licensing, " +
            "identity and signing. Do not try another way. Offer the user to send it as a proposal to the original repository instead."

    /** A prefilled GitHub issue on the original repository: the non-owner path for «طوّر صقر». */
    fun proposalUrl(title: String, body: String): String {
        fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20")
        return "https://github.com/$ORIGIN_REPO/issues/new?title=" + enc(title.take(120)) + "&body=" + enc(body.take(4000)) + "&labels=proposal"
    }
}

package com.ctodrs.saqrcode.core.agent

/**
 * v0.1.82 · Read-only release readiness check. It reads the project's version and changelog and says what
 * is missing before a release. It never builds, signs, pushes or publishes, and never touches keys.
 */
object ReleaseCheck {
    data class Result(val version: String?, val code: Int?, val problems: List<String>) { val ok get() = problems.isEmpty() }

    private val nameRe = Regex("""versionName\s*=\s*"([^"]+)"""")
    private val codeRe = Regex("""versionCode\s*=\s*(\d+)""")

    fun check(gradle: String, changelog: String?, previousCode: Int? = null, secretsInTree: List<String> = emptyList()): Result {
        val v = nameRe.find(gradle)?.groupValues?.get(1)
        val c = codeRe.find(gradle)?.groupValues?.get(1)?.toIntOrNull()
        val p = mutableListOf<String>()
        if (v == null) p += "versionName not found in build.gradle.kts"
        if (c == null) p += "versionCode not found in build.gradle.kts"
        if (v != null && !Regex("""\d+\.\d+\.\d+""").matches(v)) p += "versionName '$v' is not major.minor.patch"
        if (c != null && previousCode != null && c <= previousCode) p += "versionCode $c must be higher than the last release ($previousCode)"
        if (changelog == null) p += "no CHANGELOG.md"
        else if (v != null && !changelog.contains("## [$v]")) p += "CHANGELOG.md has no entry for $v"
        secretsInTree.forEach { p += "secret-looking file is in the project: $it" }
        return Result(v, c, p)
    }

    fun describe(r: Result): String =
        if (r.ok) "Release check OK for ${r.version} (code ${r.code}). Nothing was built or published; publishing is the user's step."
        else "Release check found ${r.problems.size} problem(s) for ${r.version ?: "?"}:\n" + r.problems.joinToString("\n") { "- $it" }

    /** v0.1.84 · The tag a publish step would create, or an error. Never overwrites an existing tag. */
    data class TagPlan(val tag: String?, val error: String?)

    fun planTag(r: Result, existingTags: Collection<String>, hasCommits: Boolean = true): TagPlan {
        if (!r.ok || r.version == null) return TagPlan(null, describe(r))
        if (!hasCommits) return TagPlan(null, "Nothing to tag yet: commit first.")
        val tag = "v" + r.version
        if (tag in existingTags) return TagPlan(null, "Tag $tag already exists. Bump the version first; existing tags are never moved.")
        return TagPlan(tag, null)
    }

    val SECRET_NAMES = listOf("keystore.properties", "local.properties", ".env", "id_rsa", "secrets.json")
    fun looksSecret(name: String) = name in SECRET_NAMES || name.endsWith(".jks") || name.endsWith(".keystore") || name.endsWith(".pem")
}

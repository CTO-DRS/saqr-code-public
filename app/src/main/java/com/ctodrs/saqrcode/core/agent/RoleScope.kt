package com.ctodrs.saqrcode.core.agent

/**
 * SAQR AI phase 4 (v0.2.2) · tool and permission isolation per role.
 *
 * [AgentRole.tools] says WHICH tools a role may call; RoleScope adds WHERE a role may write and
 * which tools it must never get, whatever a skill or a future edit of the tool list says.
 *  - DESIGNER writes interface files only (screens, components, theme, resources, styles, markup,
 *    images as text such as SVG). Logic, data, build files, CI, keys and the agent's own core are out.
 *  - ANALYST is read-only: no write, no command, no git write, no cloud, no device, no app control.
 *  - Every other role keeps its old behaviour (no path limit), so nothing that worked before changes.
 *
 * Pure Kotlin, unit-tested in SaqrAiPhase4Test. Enforced in [executeTools] before any approval card,
 * so a refused write never reaches the user as a card and is audited as BLOCKED.
 */
object RoleScope {

    /** Tools that change something outside the files: never for a read-only analyst or the designer. */
    private val SIDE_EFFECTS = setOf(
        Tools.RUN, Tools.DELETE, Tools.GIT_COMMIT, Tools.GIT_BRANCH, Tools.GIT_PULL, Tools.GIT_PUSH,
        Tools.RELEASE_TAG, Tools.APP, Tools.SCHEDULE, Tools.BROWSER, Tools.DEVICE_RUN, Tools.PHONE_DO,
        Tools.MEMORY_SAVE, Tools.MEMORY_FORGET,
    ) + Tools.CLOUD

    fun forbiddenTools(role: AgentRole): Set<String> = when (role) {
        AgentRole.ANALYST -> SIDE_EFFECTS + Tools.MUTATING
        AgentRole.DESIGNER -> SIDE_EFFECTS
        else -> emptySet()
    }

    /** Folder names that mark interface code inside a source tree. */
    private val UI_DIRS = setOf(
        "ui", "theme", "themes", "designsystem", "design", "components", "component", "screens", "screen",
        "views", "view", "widgets", "widget", "layouts", "layout", "styles", "style", "pages", "assets", "public", "static", "css",
    )

    /** Extensions that are interface by nature (markup, styles, vector art). */
    private val UI_EXT = setOf("css", "scss", "sass", "less", "html", "htm", "svg", "vue", "svelte")

    /** Never writable by a scoped role even inside an interface folder. */
    private val SENSITIVE = listOf(
        Regex("""(^|/)\.git(/|$)"""), Regex("""(^|/)\.github/"""), Regex("""(^|/)release/"""),
        Regex("""(^|/)docs/RELEASE_KEYS\.md$"""), Regex("""\.(jks|keystore|p12|pem|key|enc)$""", RegexOption.IGNORE_CASE),
        Regex("""(^|/)(build\.gradle(\.kts)?|settings\.gradle(\.kts)?|gradle\.properties|local\.properties|AndroidManifest\.xml|package\.json|proguard-rules\.pro)$"""),
        Regex("""(^|/)\.env"""), Regex("""(^|/)core/agent/"""),
    )

    /** Android resource folders a designer may touch (values = strings, colours, dimens, themes). */
    private val RES_DIRS = Regex("""(^|/)res/(values[^/]*|drawable[^/]*|mipmap[^/]*|layout[^/]*|font|anim|animator|color[^/]*)/""")

    /** Is [rel] (project-relative, `/` separated) an interface file? */
    fun isInterfacePath(rel: String): Boolean {
        val p = rel.replace('\\', '/').trimStart('/')
        if (p.isBlank() || SENSITIVE.any { it.containsMatchIn(p) }) return false
        if (RES_DIRS.containsMatchIn(p)) return true
        val ext = p.substringAfterLast('.', "").lowercase()
        if (ext in UI_EXT) return true
        val dirs = p.split('/').dropLast(1).map { it.lowercase() }
        val code = ext in setOf("kt", "java", "swift", "dart", "js", "jsx", "ts", "tsx", "xml")
        return code && dirs.any { it in UI_DIRS }
    }

    /**
     * Null when [role] may write [rel]; otherwise the refusal its model gets. Read access is never
     * narrowed here (a designer must read the logic it shows).
     */
    fun writeRefusal(role: AgentRole?, rel: String): String? = when (role) {
        AgentRole.ANALYST -> "The Analyst role is read-only: it never changes files. Report what should change and which role should do it."
        AgentRole.DESIGNER -> if (isInterfacePath(rel)) null else
            "'${rel.take(120)}' is outside the Designer's permissions (interface files only: screens, components, theme, resources, styles, markup). " +
                "Leave it unchanged and say in your report what the Developer should change there."
        else -> null
    }

    /** One extra line for the role's system section, or null for roles without a scope. */
    fun promptLine(role: AgentRole): String? = when (role) {
        AgentRole.DESIGNER -> "Permissions: you may change interface files only (ui/, theme/, components/, screens/, res/values|drawable|layout, CSS/HTML/SVG). " +
            "You cannot run commands, delete files, commit or push; any other file is refused."
        AgentRole.ANALYST -> "Permissions: strictly read-only — no file changes, no commands, no git writes. Your report is your only output."
        else -> null
    }
}

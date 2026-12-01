package com.ctodrs.saqrcode.navigation

/**
 * App-level destinations. The values are plain strings because they are kept with
 * `rememberSaveable` across process death: never change an existing value.
 */
object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ACCOUNTS = "accounts"
    const val PAYWALL = "paywall"
    private const val PROJECT_PREFIX = "project:"
    private const val SETTINGS_PAGE_PREFIX = "settings:"

    /** The IDE route for one project. */
    fun project(name: String): String = PROJECT_PREFIX + name

    fun isProject(route: String): Boolean = route.startsWith(PROJECT_PREFIX)

    fun projectName(route: String): String = route.removePrefix(PROJECT_PREFIX)

    /**
     * A feature's own settings screen, e.g. `settings:ai/models` or `settings:git`.
     * [key] is one of the `SettingsKeys` the features own (nested keys use `/`).
     */
    fun settingsPage(key: String): String = SETTINGS_PAGE_PREFIX + key

    fun isSettingsPage(route: String): Boolean = route.startsWith(SETTINGS_PAGE_PREFIX)

    fun settingsKey(route: String): String = route.removePrefix(SETTINGS_PAGE_PREFIX)

    /** Where system Back goes from [route]. Settings pages use the back stack kept by [SaqrNavHost]. */
    fun back(route: String, returnTo: String, accountsReturn: String): String = when (route) {
        SETTINGS -> returnTo
        ACCOUNTS -> accountsReturn
        PAYWALL -> returnTo
        else -> HOME
    }

    /** Back stack of settings pages, saved as one string (routes never contain [STACK_SEP]). */
    const val STACK_SEP = '\u0001'

    fun push(stack: String, route: String): String = if (stack.isEmpty()) route else stack + STACK_SEP + route

    /** (top, rest) of [stack]; top is null when the stack is empty. */
    fun pop(stack: String): Pair<String?, String> {
        if (stack.isEmpty()) return null to ""
        val i = stack.lastIndexOf(STACK_SEP)
        return if (i < 0) stack to "" else stack.substring(i + 1) to stack.substring(0, i)
    }
}

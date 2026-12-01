package com.ctodrs.saqrcode.shared.settings

/**
 * Keys of the settings screens each feature owns. The app shell turns a key into a route
 * (`Routes.settingsPage(key)`) and back; features use them to open their own settings.
 * Values are persisted inside routes: never change an existing one.
 */
object SettingsKeys {
    /** AI & agent (features/chat): a hub plus its sub-screens. */
    const val AI = "ai"
    const val AI_MODELS = "ai/models"
    const val AI_AGENT = "ai/agent"
    const val AI_TOOLS = "ai/tools"
    const val AI_VOICE = "ai/voice"
    const val AI_CLOUD = "ai/cloud"
    /** features/editor */
    const val EDITOR = "editor"
    /** features/build */
    const val BUILD = "build"
    /** features/git */
    const val GIT = "git"
    /** features/terminal */
    const val TERMINAL = "terminal"
    /** features/billing */
    const val BILLING = "billing"
    /** App-wide (features/settings). */
    const val APPEARANCE = "appearance"
    const val LANGUAGE = "language"
    const val PRIVACY = "privacy"
    const val ABOUT = "about"

    val all = listOf(AI, AI_MODELS, AI_AGENT, AI_TOOLS, AI_VOICE, AI_CLOUD, EDITOR, TERMINAL, BUILD, GIT, BILLING, APPEARANCE, LANGUAGE, PRIVACY, ABOUT)
}

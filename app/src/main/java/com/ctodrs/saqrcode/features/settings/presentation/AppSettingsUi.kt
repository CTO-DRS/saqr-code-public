package com.ctodrs.saqrcode.features.settings.presentation

/** The app-wide settings: appearance (theme, theme studio, language), about and the coach. */
class AppSettingsUi(
    val themeMode: String,
    val langTag: String,
    val versionName: String,
    val onTheme: (String) -> Unit,
    val onLang: (String) -> Unit,
    /** v0.12 theme studio: saved packs, the active pack id, and the model generation callback. */
    val savedPacks: List<com.ctodrs.saqrcode.designsystem.theme.ThemePack> = emptyList(),
    val activePackId: String? = null,
    val onApplyPack: (com.ctodrs.saqrcode.designsystem.theme.ThemePack) -> Unit = {},
    val onSavePack: (com.ctodrs.saqrcode.designsystem.theme.ThemePack) -> Unit = {},
    val onDeletePack: (String) -> Unit = {},
    val onCopyPack: (com.ctodrs.saqrcode.designsystem.theme.ThemePack) -> Unit = {},
    val generateTheme: suspend (String) -> Result<com.ctodrs.saqrcode.designsystem.theme.ThemePack> = { Result.failure(IllegalStateException()) },
    /** v0.13.3 Saqr Coach: completed-steps label and the reopen callback. */
    val coachProgressLabel: String = "",
    val onCoach: () -> Unit = {},
)

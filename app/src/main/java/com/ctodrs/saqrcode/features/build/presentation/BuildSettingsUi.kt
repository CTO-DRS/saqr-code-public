package com.ctodrs.saqrcode.features.build.presentation

/** The on-device build and background-run settings. */
class BuildSettingsUi(
    val keepInBackground: Boolean = true,
    val onKeepInBackground: (Boolean) -> Unit = {},
    val onBatterySettings: () -> Unit = {},
    /** v0.8/v0.9 on-device build: aapt2 source — blank, a preset id, or a direct URL. */
    val aapt2Mirror: String = "",
    val onAapt2Mirror: (String) -> Unit = {},
    /** v0.10: «keep only the last APK» — auto-clean after a successful build. */
    val keepLastApk: Boolean = false,
    val onKeepLastApk: (Boolean) -> Unit = {},
)

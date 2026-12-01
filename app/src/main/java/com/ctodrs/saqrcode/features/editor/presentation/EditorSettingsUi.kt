package com.ctodrs.saqrcode.features.editor.presentation

/** The editor settings (font size and line wrap). */
class EditorSettingsUi(
    /** v0.12 editor: font size (12–20sp) + line wrap. */
    val editorFontSize: Int = 13,
    val onEditorFontSize: (Int) -> Unit = {},
    val editorWrap: Boolean = false,
    val onEditorWrap: (Boolean) -> Unit = {},
)

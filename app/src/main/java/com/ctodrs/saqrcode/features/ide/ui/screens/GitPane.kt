package com.ctodrs.saqrcode.features.ide.ui.screens

import androidx.compose.runtime.Composable
import com.ctodrs.saqrcode.features.git.ui.screens.GitScreen
import com.ctodrs.saqrcode.features.ide.presentation.Workspace

@Composable
fun GitPane(ws: Workspace, onAccounts: () -> Unit = {}) { GitScreen(ws, onAccounts) }

// Preview: see ElementPicker.kt (PreviewPane + element picker).

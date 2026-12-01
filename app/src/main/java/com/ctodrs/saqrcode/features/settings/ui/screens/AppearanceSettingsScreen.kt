package com.ctodrs.saqrcode.features.settings.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.settings.presentation.AppSettingsUi
import com.ctodrs.saqrcode.features.settings.ui.sections.ThemeStudioCard

/** Appearance (route `settings:appearance`): theme, the theme studio and the app language. */
@Composable
fun AppearanceSettingsScreen(onBack: () -> Unit) {
    AppearanceSettingsContent(rememberAppSettingsUi(onCoach = {}, coachProgressLabel = ""), onBack)
}

@Composable
fun AppearanceSettingsContent(ui: AppSettingsUi, onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.appearance), onBack) {
        Group {
            Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                LabeledIcon(Lucide.Palette, stringResource(R.string.theme))
                val themes = buildList {
                    addAll(listOf("dark", "light", "oled", "system"))
                    if (android.os.Build.VERSION.SDK_INT >= 31) add("dynamic")
                }
                Segmented(themes.map { t ->
                    stringResource(when (t) {
                        "dark" -> R.string.theme_dark; "light" -> R.string.theme_light
                        "oled" -> R.string.theme_oled; "system" -> R.string.theme_system
                        else -> R.string.theme_dynamic
                    })
                }, themes.indexOf(ui.themeMode).coerceAtLeast(0), { ui.onTheme(themes[it]) })
                Spacer(Modifier.height(Sp.xs))
                ThemeStudioCard(ui)
                Spacer(Modifier.height(Sp.xs))
                LabeledIcon(Lucide.Languages, stringResource(R.string.language))
                val langs = listOf("", "ar", "en")
                val cur = when { ui.langTag.startsWith("ar") -> 1; ui.langTag.startsWith("en") -> 2; else -> 0 }
                Segmented(listOf(stringResource(R.string.lang_system), stringResource(R.string.lang_ar), stringResource(R.string.lang_en)), cur, { ui.onLang(langs[it]) })
            }
        }
    }
}

package com.ctodrs.saqrcode.features.settings.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** The language tags the app offers; "" follows the system. */
internal val APP_LANGUAGES = listOf("", "ar", "en")

/** Index of [langTag] in [APP_LANGUAGES] (0 = system). */
internal fun languageIndex(langTag: String): Int = when {
    langTag.startsWith("ar") -> 1
    langTag.startsWith("en") -> 2
    else -> 0
}

/** Language (route `settings:language`): the per-app locale. */
@Composable
fun LanguageSettingsScreen(onBack: () -> Unit) {
    LanguageSettingsContent(
        langTag = AppCompatDelegate.getApplicationLocales().toLanguageTags(),
        onLang = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(it)) },
        onBack = onBack,
    )
}

@Composable
fun LanguageSettingsContent(langTag: String, onLang: (String) -> Unit, onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.language), onBack) {
        Group {
            Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                LabeledIcon(Lucide.Languages, stringResource(R.string.language))
                Segmented(
                    listOf(stringResource(R.string.lang_system), stringResource(R.string.lang_ar), stringResource(R.string.lang_en)),
                    languageIndex(langTag),
                    { onLang(APP_LANGUAGES[it]) },
                )
            }
        }
    }
}

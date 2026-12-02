package com.ctodrs.saqrcode.features.settings.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.features.settings.ui.sections.CrashReportSection
import com.ctodrs.saqrcode.features.settings.ui.sections.SecretsStorageNotice

/** Public privacy policy (docs/PRIVACY.md on the public mirror). */
internal const val PRIVACY_POLICY_URL = "https://github.com/CTO-DRS/saqr-code-public/blob/main/docs/PRIVACY.md"

/** Privacy (route `settings:privacy`): the policy, the local crash report and how keys are stored. */
@Composable
fun PrivacySettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    SettingsPage(stringResource(R.string.privacy_section), onBack) {
        Group {
            Column {
                ListRow(
                    title = stringResource(R.string.privacy_policy), subtitle = stringResource(R.string.privacy_policy_desc),
                    icon = Lucide.ShieldCheck,
                    onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))) } },
                )
            }
        }
        CrashReportSection()
        SecretsStorageNotice(SaqrApp.instance.settings.secretsEncrypted)
    }
}

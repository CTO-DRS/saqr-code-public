package com.ctodrs.saqrcode.features.git.ui.settings.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.git.presentation.GitSettingsUi
import com.ctodrs.saqrcode.features.git.ui.settings.sections.SyncSection

/** Git & GitHub settings (route `settings:git`): the linked account and encrypted repository sync. */
@Composable
fun GitSettingsScreen(onBack: () -> Unit, onAccounts: () -> Unit) {
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    version
    GitSettingsContent(
        GitSettingsUi(
            githubUser = settings.accounts.github?.login ?: "",
            githubTokenSet = settings.githubToken != null,
            onAccounts = onAccounts,
        ),
        onBack,
    )
}

@Composable
fun GitSettingsContent(ui: GitSettingsUi, onBack: () -> Unit) {
    val c = Saqr.colors
    SettingsPage(stringResource(R.string.settings_git_title), onBack) {
        // ---- linked account (opens Accounts)
        SectionLabel(stringResource(R.string.accounts), Modifier.padding(top = Sp.xs))
        Group {
            ListRow(
                title = stringResource(R.string.github),
                subtitle = if (ui.githubTokenSet && ui.githubUser.isNotBlank()) "@" + ui.githubUser else stringResource(R.string.accounts_desc),
                icon = Lucide.Github, onClick = ui.onAccounts,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Tag(stringResource(if (ui.githubTokenSet) R.string.connected else R.string.not_connected),
                            color = if (ui.githubTokenSet) c.success else c.text3, dot = true)
                        Spacer(Modifier.width(Sp.xs))
                        SIcon(Lucide.ChevronRight, size = 18.dp, tint = c.text3)
                    }
                },
            )
        }
        // ---- v0.14.4 repository sync: encrypted snapshot → the user's own private repo or a file
        SectionLabel(stringResource(R.string.sync_section), Modifier.padding(top = Sp.md))
        Group { SyncSection() }
    }
}

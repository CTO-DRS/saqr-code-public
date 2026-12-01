package com.ctodrs.saqrcode.features.accounts.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.data.AccountStore
import com.ctodrs.saqrcode.data.GitHubAccount
import com.ctodrs.saqrcode.designsystem.components.GhostButton
import com.ctodrs.saqrcode.designsystem.components.GlassIconButton
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.PrimaryButton
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.accounts.ui.components.GitHubCard
import com.ctodrs.saqrcode.features.accounts.ui.components.IdentityCard
import com.ctodrs.saqrcode.features.accounts.ui.components.OtherHostsCard
import com.ctodrs.saqrcode.services.git.GitHubApi
import com.ctodrs.saqrcode.services.git.Redact
import com.ctodrs.saqrcode.shared.components.errorLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

const val GITHUB_NEW_TOKEN_URL = "https://github.com/settings/personal-access-tokens/new"
/** What the accounts screen needs; [AccountsScreen] wires it to the real stores. */
class AccountsUi(
    val github: GitHubAccount?,
    val gitName: String,
    val gitEmail: String,
    /** Validates the token with GitHub and links it; returns the account or the error. */
    val verifyGithub: suspend (token: String) -> Result<GitHubAccount>,
    /** v0.9: same but marks the account as linked through the OAuth Device Flow. */
    val verifyDevice: suspend (token: String) -> Result<GitHubAccount> = verifyGithub,
    val onSignOut: () -> Unit,
    val onSaveIdentity: (name: String, email: String) -> Unit,
    val onOpenUrl: (String) -> Unit,
    val loadAvatar: suspend (url: String) -> ImageBitmap? = { null },
    /** v0.9 Device Flow: the user's OAuth App Client ID (public value). */
    val clientId: String = "",
    val onClientId: (String) -> Unit = {},
    /** v0.10 GitLab / Gitea: linked hosts, their API dialect, add / change / remove. */
    val hosts: List<com.ctodrs.saqrcode.data.HostToken> = emptyList(),
    val hostKind: (String) -> String = { "" },
    val onAddHost: (host: String, username: String, token: String) -> String? = { _, _, _ -> null },
    val onHostKind: (host: String, kind: String) -> Unit = { _, _ -> },
    val onRemoveHost: (host: String) -> Unit = {},
)
@Composable
fun AccountsScreen(onBack: () -> Unit) {
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    version
    val ctx = LocalContext.current
    // v0.11: opened when a free-tier user tries to link a second git host
    var hostGate by remember { mutableStateOf(false) }
    val ui = AccountsUi(
        github = settings.accounts.github,
        gitName = settings.gitName,
        gitEmail = settings.gitEmail,
        verifyGithub = { raw -> verifyAccount(settings, raw, viaDeviceFlow = false) },
        verifyDevice = { raw -> verifyAccount(settings, raw, viaDeviceFlow = true) },
        onSignOut = { settings.accounts.signOutGitHub(); settings.accountsChanged() },
        onSaveIdentity = { n, e -> settings.gitName = n; settings.gitEmail = e },
        onOpenUrl = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) } },
        loadAvatar = { url ->
            withContext(Dispatchers.IO) {
                runCatching {
                    GitHubApi.defaultClient.newCall(Request.Builder().url(url).build()).execute().use { r ->
                        val bytes = r.body?.bytes() ?: return@use null
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        },
        clientId = settings.githubClientId,
        onClientId = { settings.githubClientId = it },
        hosts = settings.accounts.hosts(),
        hostKind = { settings.accounts.hostKind(it) },
        onAddHost = { h, u, t ->
            try {
                // v0.11: free tier links one git host — the rest need Pro.
                val existing = settings.accounts.hosts()
                if (!existing.any { it.host.equals(h.trim(), ignoreCase = true) } &&
                    !settings.limits().unlimitedHosts && existing.size >= settings.limits().maxGitHosts
                ) {
                    hostGate = true
                    "Free plan: 1 git host — upgrade to Pro to link more."
                } else {
                    settings.accounts.saveHost(h, u, t); settings.accountsChanged(); null
                }
            } catch (e: Exception) {
                e.message ?: e.javaClass.simpleName
            }
        },
        onHostKind = { h, k -> settings.accounts.setHostKind(h, k); settings.accountsChanged() },
        onRemoveHost = { h -> settings.accounts.removeHost(h); settings.accountsChanged() },
    )
    com.ctodrs.saqrcode.shared.components.PaywallDialog(
        show = hostGate, onDismiss = { hostGate = false }, onOpenPaywall = onBack,
    )
    AccountsContent(ui, onBack)
}
/** Shared token verification: shape-check → /user → save. [viaDeviceFlow] only changes the badge. */
private suspend fun verifyAccount(settings: com.ctodrs.saqrcode.data.SettingsStore, raw: String, viaDeviceFlow: Boolean): Result<GitHubAccount> {
    val token = raw.trim()
    return runCatching {
        require(AccountStore.looksLikeToken(token)) { "That doesn't look like a GitHub token (github_pat_… or ghp_…)." }
        val me = withContext(Dispatchers.IO) { GitHubApi(token).me() }
        val acct = GitHubAccount(me.login, me.name, me.avatarUrl, me.id, me.scopes, viaDeviceFlow = viaDeviceFlow)
        settings.accounts.saveGitHub(token, acct)
        settings.githubUser = me.login
        settings.accountsChanged()
        acct
    }.recoverCatching { throw IllegalStateException(Redact.text(it.message ?: it.toString(), token)) }
}
@Composable
fun AccountsContent(ui: AccountsUi, onBack: () -> Unit) {
    val c = Saqr.colors
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Sp.md, vertical = Sp.md), verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Lucide.ArrowLeft, stringResource(R.string.back), onBack)
            Spacer(Modifier.width(Sp.md))
            Text(stringResource(R.string.accounts), style = Saqr.type.title1, color = c.text1)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Sp.lg).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Sp.sm),
        ) {
            SectionLabel(stringResource(R.string.github), Modifier.padding(top = Sp.xs))
            Group { GitHubCard(ui) }

            SectionLabel(stringResource(R.string.other_hosts), Modifier.padding(top = Sp.md))
            Group { OtherHostsCard(ui) }

            SectionLabel(stringResource(R.string.commit_identity), Modifier.padding(top = Sp.md))
            Group { IdentityCard(ui) }

            Row(Modifier.padding(horizontal = Sp.xs), verticalAlignment = Alignment.CenterVertically) {
                SIcon(Lucide.ShieldCheck, size = 14.dp, tint = c.success)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.keys_secure_note), style = Saqr.type.caption, color = c.text3)
            }
            Spacer(Modifier.height(Sp.xxl))
        }
    }
}

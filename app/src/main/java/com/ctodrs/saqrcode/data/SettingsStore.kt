package com.ctodrs.saqrcode.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.ctodrs.saqrcode.data.settings.SettingsHandle
import com.ctodrs.saqrcode.data.settings.AppPrefs
import com.ctodrs.saqrcode.data.settings.ProviderPrefs
import com.ctodrs.saqrcode.data.settings.CloudDevicePrefs
import com.ctodrs.saqrcode.data.settings.GitPrefs
import com.ctodrs.saqrcode.data.settings.AgentPrefs
import com.ctodrs.saqrcode.data.settings.TeamPrefs
import com.ctodrs.saqrcode.data.settings.MemoryRouterPrefs
import com.ctodrs.saqrcode.data.settings.UsagePrefs
import com.ctodrs.saqrcode.data.settings.SkillsPrefs
import com.ctodrs.saqrcode.data.settings.McpPrefs
import com.ctodrs.saqrcode.data.settings.CoachPrefs
import com.ctodrs.saqrcode.data.settings.BuildPrefs
import com.ctodrs.saqrcode.data.settings.VoicePrefs
import com.ctodrs.saqrcode.data.settings.EditorPrefs
import com.ctodrs.saqrcode.data.settings.TerminalPrefs
import com.ctodrs.saqrcode.data.settings.BillingPrefs

data class ProviderConfig(
    val id: String,
    val baseUrl: String,
    val model: String,
    val hasKey: Boolean,
)

/**
 * Non-secret settings in plain prefs; secrets delegated to [SecureStore].
 * The members live in one interface per feature under `data/settings/` (single responsibility);
 * this class only owns the storage, the change signal and the accounts store.
 */
class SettingsStore(context: Context, private val secure: SecureStore) :
    AppPrefs,
    ProviderPrefs,
    CloudDevicePrefs,
    GitPrefs,
    AgentPrefs,
    TeamPrefs,
    MemoryRouterPrefs,
    UsagePrefs,
    SkillsPrefs,
    McpPrefs,
    CoachPrefs,
    BuildPrefs,
    VoicePrefs,
    EditorPrefs,
    TerminalPrefs,
    BillingPrefs {
    private val prefs = context.getSharedPreferences("saqr_settings", Context.MODE_PRIVATE)

    private val _version = MutableStateFlow(0)

    /** Bumps whenever settings change so Compose can recompose. */
    val version: StateFlow<Int> = _version

    private fun bump() { _version.value++ }

    override val handle: SettingsHandle = SettingsHandle(prefs, secure) { bump() }

    /** Git hosting accounts (GitHub + other HTTPS hosts); tokens encrypted by [SecureStore]. */
    override val accounts = AccountStore(secure).also { it.migrateLegacy(prefs.getString("github_user", null)) }

    /** False only when the keystore failed and keys are stored unencrypted; Settings then says so. */
    val secretsEncrypted: Boolean get() = secure.encrypted

    fun accountsChanged() = bump()
}

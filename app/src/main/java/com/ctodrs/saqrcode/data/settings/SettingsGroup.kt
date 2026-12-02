package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences
import com.ctodrs.saqrcode.data.AccountStore
import com.ctodrs.saqrcode.data.SecureStore

/** The plain prefs, the encrypted store and the change signal shared by every settings group. */
class SettingsHandle internal constructor(
    internal val prefs: SharedPreferences,
    internal val secure: SecureStore,
    private val onChange: () -> Unit,
) {
    internal fun bump() = onChange()
}

/** Base of the per-feature settings groups that [com.ctodrs.saqrcode.data.SettingsStore] implements. */
interface SettingsGroup {
    val handle: SettingsHandle
    val accounts: AccountStore
}

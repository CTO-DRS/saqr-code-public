package com.ctodrs.saqrcode.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.concurrent.ConcurrentHashMap

/**
 * Secrets live in EncryptedSharedPreferences whose master key is held by Android Keystore.
 * If encryption is unavailable, secrets stay in memory for this process only; they are never
 * persisted in plain preferences. Legacy plain preferences are migrated only into encryption
 * when possible, otherwise loaded for this session and then removed.
 */
class SecureStore(context: Context) : KeyValue {
    /** False when encryption is unavailable and values are session-only. */
    var encrypted: Boolean = true
        private set

    private val memoryFallback = ConcurrentHashMap<String, String>()
    private val prefs: SharedPreferences? = runCatching { create(context) }
        .recoverCatching {
            // Corrupted keyset (e.g. after restore). Reset once, then fail closed if it persists.
            Log.w("SecureStore", "Resetting encrypted prefs: ${it.javaClass.simpleName}")
            context.deleteSharedPreferences(FILE)
            create(context)
        }
        .onFailure {
            Log.w("SecureStore", "Encrypted prefs unavailable; secrets are session-only: ${it.javaClass.simpleName}")
        }
        .getOrNull()

    init {
        encrypted = prefs != null
        migrateLegacyPlainPreferences(context, prefs)
    }

    private fun create(context: Context): SharedPreferences {
        val key = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context, FILE, key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun migrateLegacyPlainPreferences(context: Context, encryptedPrefs: SharedPreferences?) {
        val legacy = runCatching {
            context.getSharedPreferences(LEGACY_FILE, Context.MODE_PRIVATE)
        }.getOrElse {
            Log.w("SecureStore", "Could not inspect legacy secret preferences: ${it.javaClass.simpleName}")
            return
        }
        val values = runCatching { legacy.all.filterValues { value -> value is String } }
            .getOrElse {
                Log.w("SecureStore", "Could not read legacy secret preferences: ${it.javaClass.simpleName}")
                return
            }

        if (encryptedPrefs != null) {
            val editor = encryptedPrefs.edit()
            values.forEach { (name, value) ->
                val existing = runCatching { encryptedPrefs.getString(name, null) }.getOrNull()
                if (existing == null) editor.putString(name, value as String)
            }
            if (!runCatching { editor.commit() }.getOrDefault(false)) {
                Log.w("SecureStore", "Legacy secrets could not be migrated; the old file was left untouched")
                return
            }
        } else {
            values.forEach { (name, value) -> memoryFallback[name] = value as String }
        }

        if (!context.deleteSharedPreferences(LEGACY_FILE)) {
            Log.w("SecureStore", "Could not remove legacy plain secret preferences")
        }
    }

    override fun get(name: String): String? =
        (prefs?.getString(name, null) ?: memoryFallback[name])?.takeIf { it.isNotBlank() }

    override fun put(name: String, value: String?) {
        if (prefs != null) {
            prefs.edit().apply { if (value.isNullOrBlank()) remove(name) else putString(name, value.trim()) }.apply()
        } else if (value.isNullOrBlank()) {
            memoryFallback.remove(name)
        } else {
            memoryFallback[name] = value.trim()
        }
    }

    fun has(name: String) = get(name) != null

    companion object {
        private const val FILE = "saqr_secrets"
        private const val LEGACY_FILE = "${FILE}_plain"
    }
}

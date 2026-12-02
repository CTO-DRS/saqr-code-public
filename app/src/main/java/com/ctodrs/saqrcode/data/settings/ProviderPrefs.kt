package com.ctodrs.saqrcode.data.settings

import com.ctodrs.saqrcode.services.ai.ProviderKind
import com.ctodrs.saqrcode.services.ai.Providers
import android.content.SharedPreferences
import com.ctodrs.saqrcode.data.ProviderConfig
import com.ctodrs.saqrcode.data.SecureStore

/** AI providers: the active one, per-provider URL/model/key, Free AI, fallback and vision overrides. Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface ProviderPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private val secure: SecureStore get() = handle.secure
    private fun bump() = handle.bump()

    var activeProvider: String
        get() = prefs.getString("active_provider", Providers.all.first().id)!!
        set(v) { prefs.edit().putString("active_provider", v).apply(); bump() }

    fun setModel(id: String, model: String) { prefs.edit().putString("model_$id", model.trim()).apply(); bump() }

    fun config(id: String): ProviderConfig {
        val def = Providers.byId(id)
        return ProviderConfig(
            id = id,
            baseUrl = prefs.getString("base_$id", null)?.takeIf { it.isNotBlank() } ?: def.defaultBaseUrl,
            model = prefs.getString("model_$id", null)?.takeIf { it.isNotBlank() } ?: def.defaultModel,
            hasKey = if (id == "saqr-free") apiKey(id) != null else secure.has("key_$id"),
        )
    }

    /** The built-in free provider authenticates with the cloud access token, so nothing extra to paste. */
    fun apiKey(id: String): String? =
        if (id == "saqr-free") cloudProxyToken.ifBlank { freeAiToken }.ifBlank { null } else secure.get("key_$id")

    fun saveProvider(id: String, baseUrl: String, model: String, apiKey: String?) {
        prefs.edit().putString("base_$id", baseUrl.trim()).putString("model_$id", model.trim()).apply()
        if (apiKey != null) secure.put("key_$id", apiKey)
        bump()
    }

    fun clearKey(id: String) { secure.put("key_$id", null); bump() }

    fun activeReady(): Boolean {
        val def = Providers.byId(activeProvider)
        return def.kind == ProviderKind.OPENAI_COMPAT && def.keyOptional || apiKey(activeProvider) != null
    }

    /** v0.15: is [providerId] usable without asking — a saved key, or a keyless (local) provider. */
    fun providerConfigured(providerId: String): Boolean {
        val def = com.ctodrs.saqrcode.services.ai.Providers.all.firstOrNull { it.id == providerId } ?: return false
        return (def.kind == ProviderKind.OPENAI_COMPAT && def.keyOptional) || apiKey(providerId) != null
    }

    /** v0.15: the user's fallback model on an already-configured provider; null = none. */
    var fallbackModel: com.ctodrs.saqrcode.core.agent.FallbackTarget?
        get() = com.ctodrs.saqrcode.core.agent.LlmRetry.decode(prefs.getString("fallback_model", null))
        set(v) { prefs.edit().putString("fallback_model", com.ctodrs.saqrcode.core.agent.LlmRetry.encode(v)).apply(); bump() }

    /** v0.1.67: the per-install Free AI token, obtained from the proxy on first launch. */
    var freeAiToken: String
        get() = secure.get("free_ai_token").orEmpty()
        set(v) { secure.put("free_ai_token", v.trim().ifBlank { null }); bump() }

    var freeAiInstallId: String
        get() = prefs.getString("free_ai_install", null) ?: com.ctodrs.saqrcode.services.ai.FreeAi.newInstallId().also { prefs.edit().putString("free_ai_install", it).apply() }
        set(v) { prefs.edit().putString("free_ai_install", v).apply() }

    /**
     * v0.1.67: a fresh install, or an older build with no usable provider, switches to the built-in
     * Free AI so chat works with zero setup. Never overrides a provider that already has a key.
     */
    fun adoptFreeAiIfNothingReady(): Boolean {
        val def = Providers.byId(activeProvider)
        val ready = (def.kind == ProviderKind.OPENAI_COMPAT && def.keyOptional && def.id != "custom") || secure.has("key_${def.id}") || (def.id == "saqr-free")
        if (ready) return false
        val anyKey = Providers.all.any { it.id != "saqr-free" && secure.has("key_${it.id}") }
        if (anyKey) return false
        activeProvider = "saqr-free"
        return true
    }

    var cloudProxyToken: String
        get() = secure.get("cloud_proxy_token").orEmpty()
        set(v) { secure.put("cloud_proxy_token", v.trim().ifBlank { null }); bump() }

    /**
     * v0.17: providers the router may use — a saved key, or a keyless custom endpoint with a
     * real base URL and a model. The active provider is always included (it is the user's choice).
     */
    fun routableProviders(): List<com.ctodrs.saqrcode.core.agent.AvailableProvider> =
        com.ctodrs.saqrcode.services.ai.Providers.all.mapNotNull { def ->
            val cfg = config(def.id)
            val active = def.id == activeProvider
            if (!active && !providerConfigured(def.id)) return@mapNotNull null
            if (cfg.model.isBlank()) return@mapNotNull null
            if (def.baseUrlEditable && !Regex("^https?://[^/\\s]+").containsMatchIn(cfg.baseUrl)) return@mapNotNull null
            val models = (listOf(cfg.model) + if (def.id == "custom") emptyList() else def.suggestedModels).filter { it.isNotBlank() }.distinct()
            com.ctodrs.saqrcode.core.agent.AvailableProvider(def.id, models, def.contextWindow)
        }

    /** Per-model vision overrides ("on" / "off"); models without one use [com.ctodrs.saqrcode.core.agent.Vision.heuristic]. */
    var visionOverrides: Map<String, String>
        get() = com.ctodrs.saqrcode.core.agent.Vision.decode(prefs.getString("vision_overrides", null))
        set(v) { prefs.edit().putString("vision_overrides", com.ctodrs.saqrcode.core.agent.Vision.encode(v)).apply(); bump() }

    /** [mode] is Vision.AUTO / ON / OFF. */
    fun setVisionMode(model: String, mode: String) {
        val k = com.ctodrs.saqrcode.core.agent.Vision.normalizeKey(model)
        visionOverrides = if (mode == com.ctodrs.saqrcode.core.agent.Vision.AUTO) visionOverrides - k else visionOverrides + (k to mode)
    }

    fun visionMode(model: String): String = visionOverrides[com.ctodrs.saqrcode.core.agent.Vision.normalizeKey(model)] ?: com.ctodrs.saqrcode.core.agent.Vision.AUTO

    fun supportsVision(model: String) = com.ctodrs.saqrcode.core.agent.Vision.supports(model, visionOverrides)
}

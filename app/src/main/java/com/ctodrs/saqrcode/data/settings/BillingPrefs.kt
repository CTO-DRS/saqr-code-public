package com.ctodrs.saqrcode.data.settings

import com.ctodrs.saqrcode.services.billing.Entitlement
import com.ctodrs.saqrcode.services.billing.Entitlements
import com.ctodrs.saqrcode.services.billing.Plan
import com.ctodrs.saqrcode.services.billing.PlanLimits
import com.ctodrs.saqrcode.services.billing.PlanTier
import com.ctodrs.saqrcode.services.billing.Plans
import com.ctodrs.saqrcode.services.payments.LicenseCodec
import android.content.SharedPreferences
import com.ctodrs.saqrcode.data.SecureStore

/** Plan entitlement, licenses and merchant tools (features/billing). Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface BillingPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private val secure: SecureStore get() = handle.secure
    private fun bump() = handle.bump()

    /** v0.11: the persisted entitlement JSON (plan tier, source, expiry). Empty = free tier. */
    var entitlementJson: String
        get() = prefs.getString("entitlement", "") ?: ""
        set(v) { prefs.edit().putString("entitlement", v).apply(); bump() }

    fun entitlement(): Entitlement? = Entitlements.decode(entitlementJson)

    fun setEntitlement(e: Entitlement?) {
        entitlementJson = e?.let { Entitlements.encode(it) } ?: ""
    }

    /** The tier in force right now (grace keeps the paid tier, expiry falls back to FREE). */
    fun planTier(): PlanTier = Entitlements.effectiveTier(entitlement(), System.currentTimeMillis())

    /** Project/MCP/host limits and feature flags for the current tier. */
    fun limits(): PlanLimits = Plans.limitsFor(planTier())

    /** v0.11: a Play purchase is its own proof — acknowledged and re-verified at every start. */
    fun applyPlayPurchase(plan: Plan, purchaseTime: Long, orderId: String) {
        val cur = entitlement()
        val exp = if (plan.monthly) Entitlements.renewMonthly(cur, purchaseTime) else null
        setEntitlement(Entitlements.merge(cur, Entitlement(plan.tier, Entitlements.SOURCE_PLAY, exp, orderId)))
    }

    /** v0.11: a verified license token grants (or extends) the plan it names. */
    fun applyLicense(verified: LicenseCodec.Verified) {
        val cur = entitlement()
        val inc = Entitlement(
            tier = verified.tier,
            source = Entitlements.SOURCE_LICENSE,
            expiresAt = verified.expiresAt,
            orderId = verified.orderId.ifBlank { "license" },
            email = verified.email,
        )
        setEntitlement(Entitlements.merge(cur, inc))
    }

    /** v0.11: the merchant's public Moyasar payment page (safe to show to users; no secrets). */
    var moyasarPayLink: String
        get() = prefs.getString("moyasar_pay_link", "") ?: ""
        set(v) { prefs.edit().putString("moyasar_pay_link", v.trim()).apply(); bump() }

    /** v0.11: Moyasar secret key — merchant tools only, lives in [SecureStore] on one device. */
    fun moyasarSecret(): String? = secure.get("moyasar_secret")

    fun setMoyasarSecret(value: String?) {
        secure.put("moyasar_secret", value?.trim()?.takeIf { it.isNotBlank() })
    }

    /** v0.1.89: the merchant's Ed25519 license signing seed (64 hex), only on the merchant's own device. */
    fun licenseSigningSeed(): String? = secure.get("license_signing_seed")

    fun setLicenseSigningSeed(value: String?) {
        secure.put("license_signing_seed", value?.trim()?.lowercase()?.takeIf { it.isNotBlank() })
    }
}

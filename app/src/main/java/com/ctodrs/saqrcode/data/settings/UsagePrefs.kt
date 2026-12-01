package com.ctodrs.saqrcode.data.settings

import com.ctodrs.saqrcode.core.agent.ModelPrice
import com.ctodrs.saqrcode.core.agent.PriceTable
import android.content.SharedPreferences

/** Price table, budgets and spend caps. Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface UsagePrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** v0.17: hard daily spend cap in USD (priced spend); 0 = off. */
    var dailySpendCap: Double
        get() = prefs.getString("daily_spend_cap", null)?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0
        set(v) { prefs.edit().putString("daily_spend_cap", v.takeIf { it > 0.0 }?.toString()).apply(); bump() }

    /** v0.17: hard monthly spend cap in USD (priced spend); 0 = off. Separate from the monthly budget's warn/confirm. */
    var monthlySpendCap: Double
        get() = prefs.getString("monthly_spend_cap", null)?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0
        set(v) { prefs.edit().putString("monthly_spend_cap", v.takeIf { it > 0.0 }?.toString()).apply(); bump() }

    /** The user's price rows (overrides / additions to [PriceTable.seeds]). */
    var userPrices: List<ModelPrice>
        get() = PriceTable.decode(prefs.getString("prices", null))
        set(v) { prefs.edit().putString("prices", PriceTable.encode(v)).apply(); bump() }

    /** Effective price table: seeds merged with the user's rows. */
    fun prices(): List<ModelPrice> = PriceTable.merge(userPrices)

    fun setPrice(row: ModelPrice) {
        userPrices = userPrices.filter { PriceTable.key(it.model) != PriceTable.key(row.model) } + row
    }

    /** Optional monthly budget in USD; null = no budget. */
    var monthlyBudget: Double?
        get() = prefs.getString("monthly_budget_usd", null)?.toDoubleOrNull()?.takeIf { it > 0.0 }
        set(v) { prefs.edit().putString("monthly_budget_usd", v?.takeIf { it > 0.0 }?.toString()).apply(); bump() }

    /** v0.1.15: optional daily budget in USD; null = no daily cap. */
    var dailyBudget: Double?
        get() = prefs.getString("daily_budget_usd", null)?.toDoubleOrNull()?.takeIf { it > 0.0 }
        set(v) { prefs.edit().putString("daily_budget_usd", v?.takeIf { it > 0.0 }?.toString()).apply(); bump() }
}

package com.ctodrs.saqrcode.features.billing.presentation

/** The plan in force and the way to the paywall. */
class BillingSettingsUi(
    /** v0.11 billing: the tier in force, its expiry line, and the paywall navigation. */
    val planTier: com.ctodrs.saqrcode.services.billing.PlanTier = com.ctodrs.saqrcode.services.billing.PlanTier.FREE,
    val planUntil: String = "",
    val onPaywall: () -> Unit = {},
)

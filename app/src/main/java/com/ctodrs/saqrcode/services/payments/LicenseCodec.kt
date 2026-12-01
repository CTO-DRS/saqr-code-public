package com.ctodrs.saqrcode.services.payments

import com.ctodrs.saqrcode.services.billing.PlanTier
import java.security.SecureRandom
import java.util.Base64
import org.json.JSONObject

/**
 * تراخيص دون اتصال · Offline license tokens for the Moyasar/manual payment path.
 *
 * v0.1.89 token format: `SQ2.<base64url(payload JSON)>.<base64url(Ed25519 signature)>` —
 * newline-free so it can be pasted anywhere. The app ships only the 32-byte PUBLIC key
 * (`BuildConfig.SAQR_LICENSE_PUBKEY`), so an APK can verify tokens but cannot mint them.
 * Tokens are minted by the developer with the private seed — `scripts/license_tool.py`, or
 * Settings → Billing → merchant tools after the merchant saves the seed on their own device.
 *
 * `SQ1.` (HMAC-SHA256, v0.11–v0.1.88) is retired: its shared key had to live inside the APK, so
 * anyone could extract it and mint tokens. A license already activated with SQ1 stays active
 * (the entitlement is stored on the device); pasting a new SQ1 token is refused as "legacy token".
 *
 * Patching the open-source app can still bypass any client-side check; Play Billing stays the
 * enforcement channel. Pure and unit-tested in V0189LicenseTest and V011FeaturesTest.
 */
object LicenseCodec {

    const val VERSION = "SQ2"
    const val LEGACY_VERSION = "SQ1"
    const val TIER_PRO = "pro"
    const val TIER_STUDENT = "student"
    const val TIER_LIFETIME = "lifetime"

    data class Verified(val tier: PlanTier, val expiresAt: Long?, val email: String?, val orderId: String)

    /** A fresh 32-byte private signing seed. */
    fun generateKey(): ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }

    /** The public key that verifies tokens signed with [seed]. */
    fun publicKeyOf(seed: ByteArray): ByteArray = Ed25519.publicKey(seed)

    fun encodeKey(key: ByteArray): String = key.joinToString("") { "%02x".format(it) }

    /** Exactly 32 bytes of hex (a seed or a public key), else null. */
    fun decodeKey(hex: String): ByteArray? = runCatching {
        val h = hex.trim().lowercase()
        require(h.length == 64 && h.all { it in '0'..'9' || it in 'a'..'f' }) { "key must be 32 bytes of hex" }
        ByteArray(32) { i -> ((Character.digit(h[i * 2], 16) shl 4) + Character.digit(h[i * 2 + 1], 16)).toByte() }
    }.getOrNull()

    private fun b64url(data: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(data)

    private fun unb64url(text: String): ByteArray = Base64.getUrlDecoder().decode(text)

    /** Builds the payload JSON for one license. [tier] is one of the TIER_* constants. */
    fun payloadJson(tier: String, email: String?, orderId: String, expiresAt: Long?, issuedAt: Long): JSONObject =
        JSONObject()
            .put("v", 2)
            .put("tier", tier)
            .put("email", email ?: JSONObject.NULL)
            .put("order", orderId)
            .put("exp", expiresAt ?: JSONObject.NULL)
            .put("iat", issuedAt)

    /** Signs a payload into a `SQ2.` token with the private [seed]. */
    fun sign(payload: JSONObject, seed: ByteArray): String {
        val body = payload.toString().toByteArray(Charsets.UTF_8)
        return "$VERSION.${b64url(body)}.${b64url(Ed25519.sign(seed, body))}"
    }

    /** Convenience: sign straight from fields. */
    fun sign(tier: String, email: String?, orderId: String, expiresAt: Long?, issuedAt: Long, seed: ByteArray): String =
        sign(payloadJson(tier, email, orderId, expiresAt, issuedAt), seed)

    /**
     * Verifies signature + expiry against the [publicKey]. Errors: "legacy token" / "malformed" /
     * "bad signature" / "expired".
     */
    fun verify(token: String, publicKey: ByteArray, now: Long): Result<Verified> = runCatching {
        val parts = token.trim().split('.')
        require(parts.firstOrNull() != LEGACY_VERSION) { "legacy token" }
        require(parts.size == 3 && parts[0] == VERSION) { "malformed" }
        val body = runCatching { unb64url(parts[1]) }.getOrElse { error("malformed") }
        val sig = runCatching { unb64url(parts[2]) }.getOrElse { error("malformed") }
        require(Ed25519.verify(publicKey, body, sig)) { "bad signature" }
        val o = runCatching { JSONObject(String(body, Charsets.UTF_8)) }.getOrElse { error("malformed") }
        val tier = when (o.optString("tier")) {
            TIER_PRO -> PlanTier.PRO
            TIER_STUDENT -> PlanTier.STUDENT
            TIER_LIFETIME -> PlanTier.LIFETIME
            else -> error("malformed")
        }
        val exp = if (o.isNull("exp")) null else o.optLong("exp", 0L).takeIf { it > 0 }
        if (exp != null && now > exp) error("expired")
        Verified(
            tier = tier,
            expiresAt = exp,
            email = o.optString("email").takeIf { it.isNotBlank() && !o.isNull("email") },
            orderId = o.optString("order", ""),
        )
    }
}

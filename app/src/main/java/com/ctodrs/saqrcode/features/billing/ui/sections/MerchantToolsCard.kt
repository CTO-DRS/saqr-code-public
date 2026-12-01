package com.ctodrs.saqrcode.features.billing.ui.sections

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.BuildConfig
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.data.SettingsStore
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.billing.ui.screens.Paywall
import com.ctodrs.saqrcode.features.billing.ui.screens.planTitleRes
import com.ctodrs.saqrcode.services.billing.Entitlements
import com.ctodrs.saqrcode.services.billing.PlanTier
import com.ctodrs.saqrcode.services.billing.Plans
import com.ctodrs.saqrcode.services.billing.PlayBilling
import com.ctodrs.saqrcode.services.payments.LicenseCodec
import com.ctodrs.saqrcode.services.payments.Moyasar
import com.ctodrs.saqrcode.services.payments.MoyasarClient
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/**
 * v0.11 · أدوات التاجر · Merchant card in Settings → Billing: Moyasar secret key + payment link,
 * invoice creation per plan, status polling, and license-token minting once the invoice is paid.
 * Everything here belongs to the developer; end users never see this card's inputs' values.
 */
@Composable
fun MerchantToolsCard(settings: SettingsStore) {
    val c = Saqr.colors
    val clipboard = LocalClipboardManager.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var payLink by remember { mutableStateOf(settings.moyasarPayLink) }
    var secret by remember { mutableStateOf(settings.moyasarSecret() ?: "") }
    var signingSeed by remember { mutableStateOf(settings.licenseSigningSeed() ?: "") }
    var email by remember { mutableStateOf("") }
    var invoice by remember { mutableStateOf<Moyasar.Invoice?>(null) }
    var token by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val savedMsg = stringResource(R.string.merchant_saved)
    val tokenReady = stringResource(R.string.merchant_token_ready)

    fun client(): MoyasarClient? {
        val key = settings.moyasarSecret()
        if (key.isNullOrBlank()) { note = "Set the Moyasar secret key first"; return null }
        return MoyasarClient(key)
    }

    SaqrCard(Modifier.padding(horizontal = Sp.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
            Text(stringResource(R.string.merchant_title), style = Saqr.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
            Text(stringResource(R.string.merchant_desc), style = Saqr.type.caption, color = c.text3)
            SaqrField(value = payLink, onChange = { payLink = it }, label = stringResource(R.string.merchant_pay_link))
            SaqrField(value = secret, onChange = { secret = it }, label = stringResource(R.string.merchant_secret),
                mono = true, visual = PasswordVisualTransformation())
            SaqrField(value = signingSeed, onChange = { signingSeed = it }, label = stringResource(R.string.merchant_signing_key),
                mono = true, visual = PasswordVisualTransformation())
            SaqrButton(stringResource(R.string.merchant_save), {
                settings.moyasarPayLink = payLink
                settings.setMoyasarSecret(secret)
                settings.setLicenseSigningSeed(signingSeed)
                note = savedMsg
            }, icon = Lucide.Check, variant = ButtonVariant.Secondary)
            SaqrField(value = email, onChange = { email = it }, label = stringResource(R.string.merchant_email), placeholder = "name@example.com")
            Row(horizontalArrangement = Arrangement.spacedBy(Sp.md)) {
                Plans.CATALOG.forEach { plan ->
                    SaqrButton(stringResource(planTitleRes(plan.tier)), {
                        val cl = client() ?: return@SaqrButton
                        busy = true; token = ""
                        scope.launch {
                            val body = Moyasar.createInvoiceBody(
                                plan,
                                description = "Saqr Code ${plan.id}",
                                metadata = mapOf("saqr_plan" to plan.id, "saqr_email" to email),
                            )
                            cl.createInvoice(body)
                                .onSuccess { invoice = it; note = it.url }
                                .onFailure { note = it.message }
                            busy = false
                        }
                    }, enabled = !busy, variant = ButtonVariant.Text)
                }
            }
            invoice?.let { inv ->
                Column(verticalArrangement = Arrangement.spacedBy(Sp.xs)) {
                    Text("${inv.id}", style = Saqr.type.monoMicro, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.merchant_invoice_status, inv.status.name.lowercase()), style = Saqr.type.caption, color = c.text2)
                    if (inv.url.isNotBlank()) {
                        SaqrButton(stringResource(R.string.merchant_open_invoice), {
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(inv.url))) }
                        }, icon = Lucide.ExternalLink, variant = ButtonVariant.Text)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Sp.md)) {
                        SaqrButton(stringResource(R.string.merchant_refresh), {
                            val cl = client() ?: return@SaqrButton
                            busy = true
                            scope.launch {
                                cl.fetchInvoice(inv.id)
                                    .onSuccess { invoice = it }
                                    .onFailure { note = it.message }
                                busy = false
                            }
                        }, icon = Lucide.RefreshCw, enabled = !busy, variant = ButtonVariant.Text)
                        if (inv.status == Moyasar.InvoiceStatus.PAID && token.isBlank()) {
                            SaqrButton(stringResource(R.string.merchant_mint_token), {
                                val key = settings.licenseSigningSeed()?.let { LicenseCodec.decodeKey(it) }
                                val buildPub = Paywall.licensePublicKey()
                                if (key == null) note = "Set the license signing key (64 hex) first"
                                else if (buildPub == null || !LicenseCodec.publicKeyOf(key).contentEquals(buildPub)) {
                                    note = "This signing key does not match the app's license public key"
                                } else {
                                    val tierStr = when (inv.description.substringAfter("Saqr Code ", "pro")) {
                                        "student_monthly" -> LicenseCodec.TIER_STUDENT
                                        "lifetime" -> LicenseCodec.TIER_LIFETIME
                                        else -> LicenseCodec.TIER_PRO
                                    }
                                    val exp = if (tierStr == LicenseCodec.TIER_LIFETIME) null else System.currentTimeMillis() + Entitlements.MONTH_MS
                                    token = LicenseCodec.sign(tierStr, email.ifBlank { null }, inv.id, exp, System.currentTimeMillis(), key)
                                    note = tokenReady
                                }
                            }, icon = Lucide.KeyRound, variant = ButtonVariant.Text)
                        }
                    }
                    if (token.isNotBlank()) {
                        Text(token, style = Saqr.type.monoSmall, color = c.text1, maxLines = 6, overflow = TextOverflow.Ellipsis)
                        SaqrButton(stringResource(R.string.merchant_copy_token), {
                            clipboard.setText(AnnotatedString(token))
                        }, icon = Lucide.Copy, variant = ButtonVariant.Secondary)
                    }
                }
            }
            note?.let { Text(it, style = Saqr.type.caption, color = c.text2, maxLines = 4, overflow = TextOverflow.Ellipsis) }
        }
    }
}

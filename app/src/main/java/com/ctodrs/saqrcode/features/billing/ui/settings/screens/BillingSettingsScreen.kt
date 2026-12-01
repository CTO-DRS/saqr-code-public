package com.ctodrs.saqrcode.features.billing.ui.settings.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.billing.presentation.BillingSettingsUi
import com.ctodrs.saqrcode.features.billing.ui.sections.MerchantToolsCard

/** Subscription & licensing (route `settings:billing`): the plan in force, the paywall and merchant tools. */
@Composable
fun BillingSettingsScreen(onBack: () -> Unit, onPaywall: () -> Unit) {
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    version
    BillingSettingsContent(
        BillingSettingsUi(
            planTier = settings.planTier(),
            planUntil = settings.entitlement()?.expiresAt?.let { exp ->
                java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(exp))
            } ?: "",
            onPaywall = onPaywall,
        ),
        onBack,
    )
}

@Composable
fun BillingSettingsContent(ui: BillingSettingsUi, onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.billing_section), onBack) {
        Group {
            Column {
                ListRow(
                    title = stringResource(when (ui.planTier) {
                        com.ctodrs.saqrcode.services.billing.PlanTier.PRO -> R.string.tier_pro
                        com.ctodrs.saqrcode.services.billing.PlanTier.STUDENT -> R.string.tier_student
                        com.ctodrs.saqrcode.services.billing.PlanTier.LIFETIME -> R.string.tier_lifetime
                        com.ctodrs.saqrcode.services.billing.PlanTier.FREE -> R.string.tier_free
                    }),
                    subtitle = stringResource(R.string.billing_row_desc, ui.planUntil.ifBlank { "—" }),
                    icon = Lucide.Star,
                    onClick = ui.onPaywall,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Tag(stringResource(R.string.manage), color = Saqr.colors.accentText, dot = false)
                            Spacer(Modifier.width(Sp.xs))
                            SIcon(Lucide.ChevronRight, size = 18.dp, tint = Saqr.colors.text3)
                        }
                    },
                )
            }
        }
        Group { MerchantToolsCard(settings = SaqrApp.instance.settings) }
    }
}

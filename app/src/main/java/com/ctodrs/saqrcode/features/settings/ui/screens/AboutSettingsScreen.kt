package com.ctodrs.saqrcode.features.settings.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.BuildConfig
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.FalconMark
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.developer.domain.DeveloperBanners
import com.ctodrs.saqrcode.features.developer.ui.components.DeveloperBannerCarousel
import com.ctodrs.saqrcode.features.developer.ui.components.DeveloperCard
import com.ctodrs.saqrcode.features.settings.ui.sections.GuideList

/** About & help (route `settings:about`): the user guide, version, crash report, key-storage notice and the developer. */
@Composable
fun AboutSettingsScreen(onBack: () -> Unit, versionName: String = BuildConfig.VERSION_NAME) {
    val c = Saqr.colors
    SettingsPage(stringResource(R.string.about), onBack) {
        // ---- v0.1.46 user guide
        SectionLabel(stringResource(R.string.guide_section), Modifier.padding(top = Sp.xs))
        Group { GuideList() }

        // ---- about
        SectionLabel(stringResource(R.string.about), Modifier.padding(top = Sp.md))
        Group {
            Row(Modifier.padding(Sp.lg), verticalAlignment = Alignment.CenterVertically) {
                FalconMark(44.dp)
                Spacer(Modifier.width(Sp.md))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.app_name), style = Saqr.type.title3.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                    Text(stringResource(R.string.about_text, versionName), style = Saqr.type.caption, color = c.text2)
                }
            }
        }

        // ---- the developer
        SectionLabel(stringResource(R.string.about_developer), Modifier.padding(top = Sp.md))
        val dctx = androidx.compose.ui.platform.LocalContext.current
        val ver = remember { runCatching { dctx.packageManager.getPackageInfo(dctx.packageName, 0).versionName }.getOrNull().orEmpty() }
        val banners = remember { DeveloperBanners.load(dctx) }
        DeveloperBannerCarousel(banners, Modifier.padding(bottom = Sp.md)) { url -> runCatching { dctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } }
        DeveloperCard(versionName = ver)
    }
}

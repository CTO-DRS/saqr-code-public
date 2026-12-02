package com.ctodrs.saqrcode.features.home.ui.sections

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.CoachSnapshot
import com.ctodrs.saqrcode.core.agent.SaqrCoach
import com.ctodrs.saqrcode.data.SaqrPack
import com.ctodrs.saqrcode.data.SaqrPackCodec
import com.ctodrs.saqrcode.data.Template
import com.ctodrs.saqrcode.designsystem.components.FalconMark
import com.ctodrs.saqrcode.designsystem.components.GlassIconButton
import com.ctodrs.saqrcode.designsystem.components.PrimaryButton
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.latinDigits
import com.ctodrs.saqrcode.designsystem.icons.FileTypeIcon
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.coach.ui.components.CoachCard
import com.ctodrs.saqrcode.features.coach.ui.sheets.CoachSheet
import com.ctodrs.saqrcode.features.home.presentation.ProjectCard
import com.ctodrs.saqrcode.features.home.presentation.TemplateInfo
import com.ctodrs.saqrcode.features.home.presentation.branchOf
import com.ctodrs.saqrcode.features.home.presentation.templateGallery
import com.ctodrs.saqrcode.features.home.presentation.toCard
import com.ctodrs.saqrcode.features.home.ui.components.PackCard
import com.ctodrs.saqrcode.features.home.ui.dialogs.CreatePackDialog
import com.ctodrs.saqrcode.features.home.ui.dialogs.CreateProjectDialog
import com.ctodrs.saqrcode.shared.components.PaywallDialog

@Composable
internal fun Hero(onNew: () -> Unit) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.xl)
    Box(Modifier.fillMaxWidth().clip(shape).background(c.surface1).border(1.dp, c.border, shape)) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = if (c.isDark) 0.20f else 0.22f), Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.05f), radius = size.width * 0.75f),
                radius = size.width * 0.75f, center = Offset(size.width * 0.12f, size.height * 0.05f))
            // faint code grid lines
            val step = 22.dp.toPx()
            var y = step
            while (y < size.height) { drawLine(c.border.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), 1f); y += step }
        }
        Column(Modifier.padding(Sp.xl)) {
            Row(Modifier.clip(RoundedCornerShape(50)).background(c.accentSoft).padding(horizontal = 10.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                SIcon(Lucide.Sparkles, size = 13.dp, tint = c.accentText)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.hero_badge), style = Saqr.type.micro, color = c.accentText)
            }
            Spacer(Modifier.height(Sp.md))
            Text(stringResource(R.string.hero_title), style = Saqr.type.title1, color = c.text1)
            Spacer(Modifier.height(Sp.xs))
            Text(stringResource(R.string.hero_body), style = Saqr.type.bodySmall, color = c.text2)
            Spacer(Modifier.height(Sp.lg))
            PrimaryButton(stringResource(R.string.new_project), onNew, icon = Lucide.Plus)
        }
    }
}
@Composable
internal fun SetupBanner(onSettings: () -> Unit) {
    val c = Saqr.colors
    SaqrCard(Modifier.fillMaxWidth(), color = c.warningBg, border = c.warningBorder, onClick = onSettings, padding = PaddingValues(Sp.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.KeyRound, size = 20.dp, tint = c.warning)
            Spacer(Modifier.width(Sp.md))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.setup_title), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                Text(stringResource(R.string.setup_body), style = Saqr.type.caption, color = c.text2)
            }
            SIcon(Lucide.ChevronRight, size = 18.dp, tint = c.text3)
        }
    }
}
/** v0.11: shown when the free tier's project cap is reached — taps open the paywall. */
@Composable
internal fun UpgradeBanner(onPaywall: () -> Unit) {
    val c = Saqr.colors
    SaqrCard(Modifier.fillMaxWidth(), color = c.accentSoft, onClick = onPaywall, padding = PaddingValues(Sp.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(Lucide.Star, size = 20.dp, tint = c.accentText)
            Spacer(Modifier.width(Sp.md))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.upgrade_banner_title), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                Text(stringResource(R.string.upgrade_banner_body), style = Saqr.type.caption, color = c.text2)
            }
            SIcon(Lucide.ChevronRight, size = 18.dp, tint = c.text3)
        }
    }
}

package com.ctodrs.saqrcode.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrIconButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/** A rounded surface card that groups settings rows (used by every feature's settings screens). */
@Composable
internal fun Group(content: @Composable () -> Unit) {
    val c = Saqr.colors
    val shape = RoundedCornerShape(Radius.lg)
    Box(Modifier.fillMaxWidth().clip(shape).background(c.surface1).border(1.dp, c.border, shape)) { content() }
}
@Composable
internal fun LabeledIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, modifier: Modifier = Modifier) {
    val c = Saqr.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        SIcon(icon, size = 17.dp, tint = c.accentText)
        Spacer(Modifier.width(Sp.sm))
        Text(text, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
    }
}
/** Wave E: TalkBack announces this text when it appears or changes (status and error messages). */
internal fun Modifier.polite(): Modifier = this.semantics {
    liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
}

/** The settings top bar: a back button and the page title (same look on every settings screen). */
@Composable
internal fun SettingsTopBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Sp.md, vertical = Sp.md), verticalAlignment = Alignment.CenterVertically) {
        SaqrIconButton(Lucide.ArrowLeft, stringResource(R.string.back), onBack)
        Spacer(Modifier.width(Sp.md))
        Text(title, style = Saqr.type.title1, color = Saqr.colors.text1)
    }
}

/** A full settings screen: [SettingsTopBar], optional [header] (e.g. a search field), then a scrolling column of groups. */
@Composable
internal fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    header: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Saqr.colors.bg)) {
        SettingsTopBar(title, onBack)
        header()
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Sp.lg).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Sp.sm),
        ) {
            content()
            Spacer(Modifier.height(Sp.xxl))
        }
    }
}

/** One navigation row inside a settings page: icon, title, short subtitle and a chevron. */
@Composable
internal fun SettingsLinkRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    ListRow(
        title = title, subtitle = subtitle, icon = icon, onClick = onClick,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                trailing?.let { it(); Spacer(Modifier.width(Sp.xs)) }
                SIcon(Lucide.ChevronRight, size = 18.dp, tint = Saqr.colors.text3)
            }
        },
    )
}

/** A titled block of [SettingsLinkRow]s inside one [Group], separated by dividers. */
@Composable
internal fun SettingsLinkGroup(label: String?, rows: List<SettingsLink>) {
    if (rows.isEmpty()) return
    label?.let { SectionLabel(it, Modifier.padding(top = Sp.md)) }
    Group {
        Column {
            rows.forEachIndexed { i, r ->
                if (i > 0) RowDivider()
                SettingsLinkRow(r.icon, r.title, r.subtitle, r.onClick, r.trailing)
            }
        }
    }
}

/** Data for one [SettingsLinkRow]. */
internal class SettingsLink(
    val icon: ImageVector,
    val title: String,
    val subtitle: String?,
    val onClick: () -> Unit,
    val trailing: (@Composable () -> Unit)? = null,
)

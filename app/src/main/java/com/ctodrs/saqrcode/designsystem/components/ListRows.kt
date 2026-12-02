package com.ctodrs.saqrcode.designsystem.components
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = Sp.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = Saqr.colors.text2, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** Settings/list row with leading icon tile. */
@Composable
fun ListRow(
    title: String, subtitle: String? = null, icon: ImageVector? = null, leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null, iconTint: Color = Saqr.colors.accentText,
) {
    val c = Saqr.colors
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Sp.lg, vertical = Sp.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            leading != null -> leading()
            icon != null -> Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(iconTint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                SIcon(icon, size = 18.dp, tint = iconTint)
            }
        }
        if (leading != null || icon != null) Spacer(Modifier.width(Sp.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = Saqr.type.title3.copy(fontSize = Saqr.type.body.fontSize), color = c.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = Saqr.type.caption, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) { Spacer(Modifier.width(Sp.sm)); trailing() }
    }
}

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 62.dp).height(1.dp).background(Saqr.colors.border))
}

// ---------------------------------------------------------------- brand

/** Empty / zero state: mark, title, body, optional action. */
@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, icon: ImageVector? = null,
               action: (@Composable () -> Unit)? = null) {
    val c = Saqr.colors
    Column(modifier.widthIn(max = 420.dp).padding(Sp.xxl), horizontalAlignment = Alignment.CenterHorizontally) {
        if (icon == null) FalconMark(64.dp, glow = true)
        else Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(c.surface2).border(1.dp, c.border, RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
            SIcon(icon, size = 28.dp, tint = c.accentText)
        }
        Spacer(Modifier.height(Sp.xl))
        Text(title, style = Saqr.type.title2, color = c.text1, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(Sp.sm))
        Text(body, style = Saqr.type.bodySmall, color = c.text2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(Sp.xl)); action() }
    }
}

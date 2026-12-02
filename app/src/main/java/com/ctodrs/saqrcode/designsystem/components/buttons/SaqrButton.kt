package com.ctodrs.saqrcode.designsystem.components.buttons

import androidx.compose.ui.draw.shadow
import com.ctodrs.saqrcode.designsystem.components.saqrSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.designsystem.components.lerpColor
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.ButtonDimens
import com.ctodrs.saqrcode.designsystem.theme.ButtonPalette
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.SaqrColors
import com.ctodrs.saqrcode.designsystem.theme.SaqrType
import com.ctodrs.saqrcode.designsystem.theme.Sp

/**
 * The one button family of the app. Every button is either a labelled [SaqrButton] or an icon-only [SaqrIconButton];
 * both press with the shared [pressable] (scale, haptic tick, ripple clipped to the shape) and announce as
 * [Role.Button]. Rows mirror in RTL, so a leading icon stays at the reading start in Arabic.
 */
enum class ButtonVariant {
    /** Filled gold gradient — the main action of a screen or card. */
    Primary,
    /** Raised surface with a hairline border; Small is a compact tonal chip (find bar). */
    Secondary,
    /** No container — inline/ghost action; Small is the pill under chat messages. */
    Text,
    /** Developer sheet/card button on the fixed indigo palette, outlined. */
    Sheet,
    /** Developer sheet/card main action: indigo → violet gradient. */
    SheetPrimary,
}

enum class ButtonSize { Small, Medium }

enum class IconButtonVariant {
    /** Circular glass button of floating top bars. `active` = soft accent. */
    Glass,
    /** Transparent circle (pill icons, overflow, terminal chrome at Small). `active` = soft accent. */
    Ghost,
    /** 48dp transparent circle of action bars (message actions, chat search, plan review); supports `selected`. */
    Bar,
    /** Raised circle of the git repo header. `active` = filled accent (e.g. push when ahead). */
    Header,
    /** Rounded-square tool of the editor toolbar / find bar. `active` = soft accent. */
    Tool,
}

@Immutable
internal data class ButtonStyle(
    val minHeight: Dp, val shape: Shape, val padding: PaddingValues, val iconSize: Dp, val gap: Dp, val text: TextStyle,
    val fill: Brush?, val border: Color?, val content: Color, val centered: Boolean,
)

/** Resolves a labelled button's look from the theme tokens. Pure, so it is unit-tested without Compose. */
internal fun buttonStyle(variant: ButtonVariant, size: ButtonSize, enabled: Boolean, tint: Color?, c: SaqrColors, t: SaqrType): ButtonStyle {
    val off = c.text3
    if (size == ButtonSize.Small) {
        val pad = PaddingValues(horizontal = Sp.sm)
        val text = t.caption.copy(fontWeight = if (variant == ButtonVariant.Primary) FontWeight.SemiBold else FontWeight.Medium)
        return when (variant) {
            ButtonVariant.Primary -> ButtonStyle(ButtonDimens.smallHeight, RoundedCornerShape(Radius.sm), pad, ButtonDimens.iconSmall, ButtonDimens.gapTight, text,
                if (enabled) primaryFill(c) else SolidColor(c.surface3), null, if (enabled) c.onAccent else off, true)
            ButtonVariant.Secondary -> ButtonStyle(ButtonDimens.smallHeight, RoundedCornerShape(Radius.sm), pad, ButtonDimens.iconSmall, ButtonDimens.gapTight, text,
                SolidColor(c.surface3), null, if (enabled) tint ?: c.text1 else off, true)
            ButtonVariant.Text -> ButtonStyle(ButtonDimens.smallHeight, CircleShape, pad, ButtonDimens.iconSmall, ButtonDimens.gapTight, text,
                null, null, if (enabled) tint ?: c.accentText else off, false)
            ButtonVariant.Sheet, ButtonVariant.SheetPrimary -> sheetStyle(variant, enabled, t).copy(
                minHeight = ButtonDimens.smallHeight, padding = pad, iconSize = ButtonDimens.iconSmall, gap = ButtonDimens.gapTight, text = text)
        }
    }
    return when (variant) {
        ButtonVariant.Primary -> ButtonStyle(ButtonDimens.primaryHeight, RoundedCornerShape(Radius.md), PaddingValues(horizontal = Sp.xl, vertical = Sp.md),
            ButtonDimens.iconMd, Sp.sm, t.label.copy(fontWeight = FontWeight.SemiBold),
            if (enabled) primaryFill(c) else SolidColor(c.surface3), null, if (enabled) c.onAccent else off, true)
        ButtonVariant.Secondary -> ButtonStyle(ButtonDimens.secondaryHeight, RoundedCornerShape(Radius.md), PaddingValues(horizontal = Sp.lg, vertical = Sp.sm + Sp.xxs),
            ButtonDimens.iconSm, Sp.sm, t.label, SolidColor(c.surface2), c.border, if (enabled) tint ?: c.text1 else off, true)
        ButtonVariant.Text -> ButtonStyle(ButtonDimens.textHeight, RoundedCornerShape(Radius.sm), PaddingValues(horizontal = Sp.md, vertical = Sp.sm),
            ButtonDimens.iconSm, ButtonDimens.gapText, t.label, null, null, if (enabled) tint ?: c.accentText else off, false)
        ButtonVariant.Sheet, ButtonVariant.SheetPrimary -> sheetStyle(variant, enabled, t)
    }
}

private fun primaryFill(c: SaqrColors): Brush = Brush.verticalGradient(listOf(c.accent, lerpColor(c.accent, ButtonPalette.primaryShade, 0.55f)))

private fun sheetStyle(variant: ButtonVariant, enabled: Boolean, t: SaqrType) = ButtonStyle(
    ButtonDimens.sheetHeight, RoundedCornerShape(ButtonDimens.sheetRadius), PaddingValues(0.dp), ButtonDimens.iconMd, Sp.sm,
    t.body.copy(fontWeight = FontWeight.SemiBold),
    if (variant == ButtonVariant.SheetPrimary) Brush.linearGradient(listOf(ButtonPalette.sheetPrimaryStart, ButtonPalette.sheetPrimaryEnd))
    else SolidColor(ButtonPalette.sheetFill),
    ButtonPalette.sheetBorder, ButtonPalette.sheetContent.copy(alpha = if (enabled) 1f else 0.5f), true,
)

/** A labelled button: optional leading [icon] then [text]. [tint] overrides the content colour of Secondary/Text. */
@Composable
fun SaqrButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Medium,
    tint: Color? = null,
) {
    val s = buttonStyle(variant, size, enabled, tint, Saqr.colors, Saqr.type)
    Row(
        modifier.heightIn(min = s.minHeight)
            .then(if (variant == ButtonVariant.Primary && enabled && size == ButtonSize.Medium)
                Modifier.shadow(10.dp, s.shape, ambientColor = Saqr.colors.accent.copy(alpha = 0.45f), spotColor = Saqr.colors.accent.copy(alpha = 0.45f)) else Modifier)
            .clip(s.shape).pressable(enabled, role = Role.Button, onClick = onClick)
            .then(if (s.fill != null) Modifier.background(s.fill) else Modifier)
            // v0.1.98: a glassy top highlight on filled buttons, a top-lit hairline on outlined ones
            .then(if (s.fill != null && enabled) Modifier.background(Brush.verticalGradient(0f to Color.White.copy(alpha = if (variant == ButtonVariant.Primary) 0.22f else 0.05f), 0.5f to Color.Transparent)) else Modifier)
            .then(if (s.border != null) Modifier.border(1.dp, Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(s.border, Color.White, if (Saqr.colors.isDark) 0.10f else 0.30f), s.border)), s.shape) else Modifier)
            .padding(s.padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (s.centered) Arrangement.Center else Arrangement.Start,
    ) {
        if (icon != null) { SIcon(icon, size = s.iconSize, tint = s.content); Spacer(Modifier.width(s.gap)) }
        Text(text, style = s.text, color = s.content, maxLines = 1)
    }
}

@Immutable
internal data class IconButtonStyle(
    val container: Dp, val iconSize: Dp, val shape: Shape, val minTouch: Boolean, val fill: Color?, val border: Color?, val content: Color,
)

/** Resolves an icon button's look from the theme tokens. Pure, so it is unit-tested without Compose. */
internal fun iconButtonStyle(variant: IconButtonVariant, size: ButtonSize, enabled: Boolean, active: Boolean, tint: Color?, c: SaqrColors): IconButtonStyle {
    val st = when (variant) {
        IconButtonVariant.Glass -> IconButtonStyle(ButtonDimens.glass, ButtonDimens.iconLg, CircleShape, false,
            if (active) c.accentSoft else c.glass, if (active) c.accent.copy(alpha = 0.45f) else c.border,
            when { !enabled -> c.text3; active -> c.accentText; else -> tint ?: c.text1 })
        IconButtonVariant.Ghost -> IconButtonStyle(ButtonDimens.ghost, ButtonDimens.iconLg, CircleShape, true,
            if (active) c.accentSoft else null, null,
            when { !enabled -> c.text3; active -> c.accentText; else -> tint ?: c.text1 })
        IconButtonVariant.Bar -> IconButtonStyle(ButtonDimens.bar, ButtonDimens.iconMd, CircleShape, false, null, null,
            when { !enabled -> c.text3.copy(alpha = 0.4f); active -> c.accentText; else -> tint ?: c.text2 })
        IconButtonVariant.Header -> {
            val on = active && enabled
            IconButtonStyle(ButtonDimens.header, ButtonDimens.iconSm, CircleShape, true,
                if (on) c.accent else c.surface2, if (on) c.accent else c.border,
                when { !enabled -> c.text3.copy(alpha = 0.5f); active -> c.onAccent; else -> tint ?: c.text1 })
        }
        IconButtonVariant.Tool -> IconButtonStyle(ButtonDimens.tool, ButtonDimens.iconXs, RoundedCornerShape(ButtonDimens.toolRadius), false,
            if (active) c.accentSoft else c.surface1, null,
            when { active -> c.accentText; !enabled -> c.text3.copy(alpha = 0.45f); else -> tint ?: c.text2 })
    }
    return if (size == ButtonSize.Small) st.copy(container = ButtonDimens.small, iconSize = ButtonDimens.iconSmall, minTouch = true) else st
}

/**
 * An icon-only button. [contentDescription] is the TalkBack label (also the click label); pass null only when a
 * parent already labels it. [selected] adds a selected state for toggles (e.g. good/bad answer).
 */
@Composable
fun SaqrIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: IconButtonVariant = IconButtonVariant.Glass,
    size: ButtonSize = ButtonSize.Medium,
    enabled: Boolean = true,
    active: Boolean = false,
    selected: Boolean? = null,
    tint: Color? = null,
) = IconButtonFrame(contentDescription, onClick, modifier, variant, size, enabled, active, selected, tint) { s ->
    SIcon(icon, size = s.iconSize, tint = s.content, contentDescription = contentDescription)
}

/** Same container as the icon overload with a short text glyph (e.g. «A+») in place of the icon. */
@Composable
fun SaqrIconButton(
    glyph: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: IconButtonVariant = IconButtonVariant.Glass,
    size: ButtonSize = ButtonSize.Medium,
    enabled: Boolean = true,
) = IconButtonFrame(contentDescription, onClick, modifier, variant, size, enabled, false, null, null) { s ->
    Text(glyph, style = Saqr.type.micro, color = s.content, modifier = Modifier.semantics { this.contentDescription = contentDescription })
}

@Composable
private fun IconButtonFrame(
    label: String?, onClick: () -> Unit, modifier: Modifier, variant: IconButtonVariant, size: ButtonSize,
    enabled: Boolean, active: Boolean, selected: Boolean?, tint: Color?, content: @Composable (IconButtonStyle) -> Unit,
) {
    val s = iconButtonStyle(variant, size, enabled, active, tint, Saqr.colors)
    Box(
        modifier.then(if (s.minTouch) Modifier.minimumInteractiveComponentSize() else Modifier)
            .size(s.container).clip(s.shape)
            .pressable(enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .then(if (selected != null) Modifier.semantics { this.selected = selected } else Modifier)
            .then(if (s.fill != null || s.border != null) Modifier.saqrSurface(s.shape, s.fill ?: Color.Transparent, s.border, sheen = s.fill != null) else Modifier),
        contentAlignment = Alignment.Center,
    ) { content(s) }
}

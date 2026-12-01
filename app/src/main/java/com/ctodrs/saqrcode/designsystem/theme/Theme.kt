package com.ctodrs.saqrcode.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/*
 * Saqr design system ("Falcon").
 *
 * Signature accent: Saqr Gold (#E9B44C). Why gold and not teal: the falcon (صقر) and Gulf falconry
 * are the brand's whole identity, gold reads as premium on near-black graphite, it keeps ~10:1
 * contrast on the dark background, and it sets Saqr apart from the blue accents most coding tools
 * (PolyDev included) use. Teal is kept only as a quiet supporting hue for info states.
 */

val LocalSaqrColors = staticCompositionLocalOf { DarkSaqr }
val LocalSaqrType = staticCompositionLocalOf { SaqrType() }
object Saqr {
    val colors: SaqrColors @Composable @ReadOnlyComposable get() = LocalSaqrColors.current
    val type: SaqrType @Composable @ReadOnlyComposable get() = LocalSaqrType.current
}
/** "system" | "dark" | "light" | "oled" | "custom" (Theme Studio pack) | "dynamic" (Material You, 12+) */
@Composable
fun SaqrTheme(themeMode: String = "dark", customPack: ThemePack? = null, dynamicAccent: Int? = null, content: @Composable () -> Unit) {
    val dark = when {
        themeMode == "light" -> false
        themeMode == "system" || themeMode == "dynamic" -> isSystemInDarkTheme()
        themeMode == "custom" -> customPack?.dark ?: true
        else -> true
    }
    val c = when (themeMode) {
        "oled" -> NightSaqr
        "custom" -> customPack?.toSaqrColors() ?: DarkSaqr
        // v0.12.1: Material You seed over the fixed Saqr neutrals; gold until the system seed arrives.
        "dynamic" -> DynamicAccent.withAccent(if (dark) DarkSaqr else LightSaqr, dynamicAccent ?: 0xFFE9B44C.toInt())
        else -> if (dark) DarkSaqr else LightSaqr
    }
    val type = SaqrType()
    val scheme = if (dark) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.accentText,
        secondary = c.info, onSecondary = Color.Black,
        background = c.bg, onBackground = c.text1,
        surface = c.surface1, onSurface = c.text1, surfaceVariant = c.surface2, onSurfaceVariant = c.text2,
        surfaceContainerLowest = c.bg, surfaceContainerLow = c.surface1, surfaceContainer = c.surface1,
        surfaceContainerHigh = c.surface2, surfaceContainerHighest = c.surface3, surfaceBright = c.surface3,
        error = c.danger, outline = c.borderStrong, outlineVariant = c.border, scrim = Color.Black,
        inverseSurface = c.text1, inverseOnSurface = c.bg,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.accentText,
        secondary = c.info, onSecondary = Color.White,
        background = c.bg, onBackground = c.text1,
        surface = c.surface1, onSurface = c.text1, surfaceVariant = c.surface2, onSurfaceVariant = c.text2,
        surfaceContainerLowest = c.surface1, surfaceContainerLow = c.surface1, surfaceContainer = c.surface1,
        surfaceContainerHigh = c.surface1, surfaceContainerHighest = c.surface2, surfaceBright = c.surface1,
        error = c.danger, outline = c.borderStrong, outlineVariant = c.border,
        inverseSurface = c.text1, inverseOnSurface = c.bg,
    )
    val m3Type = Typography(
        displayLarge = type.display, displayMedium = type.display, displaySmall = type.title1,
        headlineLarge = type.title1, headlineMedium = type.title1, headlineSmall = type.title2,
        titleLarge = type.title2, titleMedium = type.title3, titleSmall = type.label.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = type.body, bodyMedium = type.bodySmall, bodySmall = type.caption,
        labelLarge = type.label, labelMedium = type.caption.copy(fontWeight = FontWeight.Medium), labelSmall = type.micro,
    )
    CompositionLocalProvider(LocalSaqrColors provides c, LocalSaqrType provides type) {
        MaterialTheme(colorScheme = scheme, typography = m3Type, content = content)
    }
}

package com.ctodrs.saqrcode.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class SaqrColors(
    val isDark: Boolean,
    val bg: Color,            // app background
    val surface1: Color,      // cards, sheets
    val surface2: Color,      // raised: pills, chips, top-bar glass base
    val surface3: Color,      // inputs, pressed, hover
    val border: Color,        // hairline
    val borderStrong: Color,
    val text1: Color,
    val text2: Color,
    val text3: Color,
    val accent: Color,        // gold for fills (buttons, progress)
    val accentText: Color,    // gold tuned for text / icons on the current background
    val accentSoft: Color,    // tinted backgrounds
    val onAccent: Color,
    val success: Color,
    val danger: Color,
    val warning: Color,
    val warningBg: Color,
    val warningBorder: Color,
    val info: Color,
    val diffAdd: Color,
    val diffAddBg: Color,
    val diffDel: Color,
    val diffDelBg: Color,
    val codeBg: Color,
    val codeHeader: Color,
    val termBg: Color,
    val termText: Color,
    val glass: Color,         // floating bars
    val scrim: Color,
)
val DarkSaqr = SaqrColors(
    isDark = true,
    bg = Color(0xFF08090C),          // v0.1.98: a touch deeper, surfaces lifted a little cooler
    surface1 = Color(0xFF101319),
    surface2 = Color(0xFF161A21),
    surface3 = Color(0xFF1E232C),
    border = Color(0xFF242A33),
    borderStrong = Color(0xFF333A45),
    text1 = Color(0xFFEDEEF0),
    text2 = Color(0xFFA4AAB3),
    text3 = Color(0xFF6D737D),
    accent = Color(0xFF3FC7B8),
    accentText = Color(0xFF6FDDD0),
    accentSoft = Color(0x1F3FC7B8),
    onAccent = Color(0xFF04201D),
    success = Color(0xFF46C98B),
    danger = Color(0xFFF2555A),
    warning = Color(0xFFF0A93B),
    warningBg = Color(0xFF221A0C),
    warningBorder = Color(0xFF5E4519),
    info = Color(0xFF5FB3A1),
    diffAdd = Color(0xFF5BD47F),
    diffAddBg = Color(0x1F5BD47F),
    diffDel = Color(0xFFF4736B),
    diffDelBg = Color(0x1FF4736B),
    codeBg = Color(0xFF0D0F12),
    codeHeader = Color(0xFF14171B),
    termBg = Color(0xFF07080A),
    termText = Color(0xFFD3D9E0),
    glass = Color(0xE0161A21),
    scrim = Color(0xFF0A0B0D),
)
val LightSaqr = SaqrColors(
    isDark = false,
    bg = Color(0xFFF6F5F2),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF0EEE9),
    surface3 = Color(0xFFE7E4DE),
    border = Color(0xFFE3E0D9),
    borderStrong = Color(0xFFD3CFC6),
    text1 = Color(0xFF16181B),
    text2 = Color(0xFF545A63),
    text3 = Color(0xFF777D85),
    accent = Color(0xFF14998C),
    accentText = Color(0xFF0B6B62),
    accentSoft = Color(0x2414998C),
    onAccent = Color(0xFF04201D),
    success = Color(0xFF1E9A5A),
    danger = Color(0xFFD5383E),
    warning = Color(0xFFB7791F),
    warningBg = Color(0xFFFFF6E5),
    warningBorder = Color(0xFFEBCB8B),
    info = Color(0xFF2E8B78),
    diffAdd = Color(0xFF1A7F37),
    diffAddBg = Color(0x1F2DA44E),
    diffDel = Color(0xFFC62B31),
    diffDelBg = Color(0x1FE5534B),
    codeBg = Color(0xFFF8F6F1),
    codeHeader = Color(0xFFEFECE5),
    termBg = Color(0xFF0E1013),
    termText = Color(0xFFD3D9E0),
    glass = Color(0xEBFFFFFF),
    scrim = Color(0xFFF6F5F2),
)
/**
 * v0.12 «ليل» — the OLED theme: pure black to save power on OLED panels, with the gold tuned a
 * step lighter so it keeps its pop on the deeper background. Same structure as [DarkSaqr].
 */
val NightSaqr = SaqrColors(
    isDark = true,
    bg = Color(0xFF000000),
    surface1 = Color(0xFF0A0B0D),
    surface2 = Color(0xFF101114),
    surface3 = Color(0xFF171A1F),
    border = Color(0xFF1E2126),
    borderStrong = Color(0xFF2A2F36),
    text1 = Color(0xFFE8E9EB),
    text2 = Color(0xFFA6ACB5),
    text3 = Color(0xFF6E747E),
    accent = Color(0xFF5EDACB),
    accentText = Color(0xFF8AE8DD),
    accentSoft = Color(0x1F5EDACB),
    onAccent = Color(0xFF04201D),
    success = Color(0xFF46C98B),
    danger = Color(0xFFF2555A),
    warning = Color(0xFFF0A93B),
    warningBg = Color(0xFF221A0C),
    warningBorder = Color(0xFF5E4519),
    info = Color(0xFF5FB3A1),
    diffAdd = Color(0xFF5BD47F),
    diffAddBg = Color(0x1F5BD47F),
    diffDel = Color(0xFFF4736B),
    diffDelBg = Color(0x1FF4736B),
    codeBg = Color(0xFF050607),
    codeHeader = Color(0xFF0B0D10),
    termBg = Color(0xFF000000),
    termText = Color(0xFFD3D9E0),
    glass = Color(0xE60E1013),
    scrim = Color(0xFF000000),
)

/**
 * Button colours that do not come from the theme pack: the warm shade the primary gradient blends toward, and the
 * developer sheet palette (always drawn on its own dark indigo surface, so it is fixed in every theme).
 */
object ButtonPalette {
    val primaryShade = Color(0xFFC98F2A)
    val sheetPrimaryStart = Color(0xFF6366F1)
    val sheetPrimaryEnd = Color(0xFF8B5CF6)
    val sheetFill = Color(0x1AFFFFFF)
    val sheetBorder = Color(0x33FFFFFF)
    val sheetContent = Color.White
}

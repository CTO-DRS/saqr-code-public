package com.ctodrs.saqrcode.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.unit.dp

/** Spacing scale (dp). */
object Sp {
    val xxs = 2.dp; val xs = 4.dp; val sm = 8.dp; val md = 12.dp; val lg = 16.dp
    val xl = 20.dp; val xxl = 24.dp; val xxxl = 32.dp
}
/** Corner radius scale (dp). */
object Radius {
    val xs = 6.dp; val sm = 10.dp; val md = 14.dp; val lg = 18.dp; val xl = 24.dp; val xxl = 28.dp
}
/** Button geometry (dp): container heights / sizes per variant, icon sizes, and the small size shared by all. */
object ButtonDimens {
    val touchTarget = 48.dp
    val primaryHeight = 48.dp; val secondaryHeight = 44.dp; val textHeight = 40.dp; val sheetHeight = 52.dp; val smallHeight = 32.dp
    val sheetRadius = 16.dp; val toolRadius = 8.dp
    val glass = 44.dp; val ghost = 36.dp; val bar = 48.dp; val header = 38.dp; val tool = 34.dp; val small = 30.dp
    val iconLg = 20.dp; val iconMd = 18.dp; val iconSm = 17.dp; val iconXs = 16.dp; val iconSmall = 14.dp
    val gapTight = 5.dp; val gapText = 6.dp
}
/** Motion tokens. */
object Motion {
    const val fast = 140
    const val base = 220
    const val slow = 320
    val emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val standard = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
}

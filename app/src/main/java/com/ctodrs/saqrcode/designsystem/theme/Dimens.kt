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
/** Motion tokens. */
object Motion {
    const val fast = 140
    const val base = 220
    const val slow = 320
    val emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val standard = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
}

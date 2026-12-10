package com.ctodrs.saqrcode.designsystem.components

import kotlin.random.Random

/**
 * A twinkling star in the sky canvas. Coordinates are fractions of the canvas (0f..1f) so the same
 * field scales to any size; [phase] offsets the twinkle so stars do not pulse in lockstep.
 */
data class SkyStar(val x: Float, val y: Float, val radius: Float, val phase: Float)

/**
 * Deterministic star field for the sky canvas. Pure Kotlin (no Android imports) so the layout is
 * unit-testable: same [seed] and [count] always produce the same field, every coordinate stays
 * inside the canvas, and stars keep to the upper [skyFraction] of the height where the sky shows.
 */
fun generateStars(seed: Int, count: Int, skyFraction: Float = 0.55f): List<SkyStar> {
    require(count >= 0) { "count must be >= 0" }
    val r = Random(seed)
    return List(count) {
        SkyStar(
            x = r.nextFloat(),
            y = r.nextFloat() * skyFraction.coerceIn(0f, 1f),
            radius = 0.6f + r.nextFloat() * 1.6f,
            phase = r.nextFloat(),
        )
    }
}

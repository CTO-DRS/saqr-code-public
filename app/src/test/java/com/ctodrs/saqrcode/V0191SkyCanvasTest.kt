package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.designsystem.components.generateStars
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sky canvas star field is deterministic and stays inside the canvas. */
class V0191SkyCanvasTest {
    @Test fun sameSeedSameField() {
        assertEquals(generateStars(7, 42), generateStars(7, 42))
    }
    @Test fun differentSeedDifferentField() {
        assertTrue(generateStars(7, 42) != generateStars(8, 42))
    }
    @Test fun countRespectedAndBoundsHold() {
        val stars = generateStars(99, 120)
        assertEquals(120, stars.size)
        stars.forEach { s ->
            assertTrue(s.x in 0f..1f)
            assertTrue(s.y in 0f..0.55f)
            assertTrue(s.radius in 0.6f..2.2f)
            assertTrue(s.phase in 0f..1f)
        }
    }
    @Test fun emptyFieldAllowed() {
        assertTrue(generateStars(1, 0).isEmpty())
    }
}

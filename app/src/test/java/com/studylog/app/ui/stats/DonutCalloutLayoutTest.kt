package com.studylog.app.ui.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DonutCalloutLayoutTest {

    @Test
    fun overlappingLabelsArePushedApartWithinBounds() {
        val desired = listOf(100f, 104f, 108f, 112f)
        val resolved = resolveCalloutYPositions(
            desiredYs = desired,
            minGap = 40f,
            minY = 20f,
            maxY = 300f
        )

        assertEquals(4, resolved.size)
        for (i in 1 until resolved.size) {
            assertTrue("Adjacent labels must keep at least minGap", resolved[i] - resolved[i - 1] >= 39.9f)
        }
        assertTrue(resolved.first() >= 20f)
        assertTrue(resolved.last() <= 300f)
    }

    @Test
    fun denseLabelsClampedToBottomStillFitWithinBounds() {
        val desired = listOf(280f, 285f, 290f, 295f)
        val resolved = resolveCalloutYPositions(
            desiredYs = desired,
            minGap = 40f,
            minY = 20f,
            maxY = 300f
        )

        assertEquals(4, resolved.size)
        assertTrue(resolved.first() >= 20f)
        assertTrue(resolved.last() <= 300f)
        for (i in 1 until resolved.size) {
            assertTrue(resolved[i] - resolved[i - 1] >= 39.9f)
        }
    }
}

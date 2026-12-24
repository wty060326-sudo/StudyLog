package com.studylog.app.ui.common

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PieChartStyleTest {

    @Test
    fun `dominant 93 percent slice places label cleanly inside while 7 percent sliver uses floating pill`() {
        val radius = 150f
        // 93% slice (~335 deg)
        val mathPos = PieChartStyle.findInsideLabelOffset(
            startAngleDeg = -90f,
            sweepAngleDeg = 335f,
            radius = radius,
            boxWidth = 100f,
            boxHeight = 64f
        )
        assertNotNull("Dominant 93% slice should place label directly inside pie", mathPos)

        // 7% sliver (~25 deg)
        val engPos = PieChartStyle.findInsideLabelOffset(
            startAngleDeg = 245f,
            sweepAngleDeg = 25f,
            radius = radius,
            boxWidth = 90f,
            boxHeight = 60f
        )
        assertNull("Narrow 7% sliver should delegate to rim-hugging pill", engPos)
    }

    @Test
    fun `single 100 percent slice centers label at origin`() {
        val pos = PieChartStyle.findInsideLabelOffset(
            startAngleDeg = -90f,
            sweepAngleDeg = 360f,
            radius = 150f,
            boxWidth = 120f,
            boxHeight = 64f
        )
        assertNotNull(pos)
        assertTrue(pos!!.first == 0f && pos.second == 0f)
    }

    @Test
    fun `harmonized slice gradient produces distinct luminous opaque stops`() {
        val grad = PieChartStyle.sliceGradient(0xFF0284C7)
        assertTrue("Start color must be opaque", (grad.startArgb ushr 24) == 0xFF)
        assertTrue("End color must be opaque", (grad.endArgb ushr 24) == 0xFF)
        assertTrue("Gradient stops should differ for soft luminance", grad.startArgb != grad.endArgb)
    }
}

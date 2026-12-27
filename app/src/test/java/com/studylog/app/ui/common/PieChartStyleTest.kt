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

    @Test
    fun `balancedStartAngle splits small slices symmetrically across 12 o clock`() {
        // User's real-world 91.1% / 7.7% / 1.2% distribution
        val s0 = 0.911f * 360f
        val s1 = 0.077f * 360f
        val s2 = 0.012f * 360f
        val start0 = PieChartStyle.balancedStartAngle(s0, 3)
        val mid0 = start0 + s0 / 2f
        val mid1 = start0 + s0 + s1 / 2f
        val mid2 = start0 + s0 + s1 + s2 / 2f

        // Largest slice centered squarely at 6 o'clock (90 deg)
        assertTrue(kotlin.math.abs(mid0 - 90f) < 0.01f)
        // Small slice 1 lands on left of 12 o'clock (< 270), slice 2 lands on right (> 270)
        assertTrue("Slice 1 should be left of 12 o'clock: $mid1", mid1 < 270f)
        assertTrue("Slice 2 should be right of 12 o'clock: $mid2", mid2 > 270f)

        assertTrue(PieChartStyle.formatPercent(0.911f) == "91.1%")
        assertTrue(PieChartStyle.formatPercent(0.012f) == "1.2%")
        assertTrue(PieChartStyle.formatPercent(1f) == "100%")
    }
}

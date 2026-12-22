package com.studylog.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CountdownCalculatorTest {

    @Test
    fun `targetEpochDayFromDays computes exact future date and round-trips remaining days`() {
        val today = LocalDate.of(2026, 12, 22)
        val targetEpoch = CountdownCalculator.targetEpochDayFromDays(100, today)
        assertEquals(100L, CountdownCalculator.daysRemaining(targetEpoch, today))
        assertEquals(LocalDate.of(2027, 4, 1).toEpochDay(), targetEpoch)

        // Next day automatically counts down by 1
        val tomorrow = today.plusDays(1)
        assertEquals(99L, CountdownCalculator.daysRemaining(targetEpoch, tomorrow))
    }

    @Test
    fun `formatSummarySentence handles future today and past dates cleanly`() {
        val today = LocalDate.of(2026, 12, 22)
        val futureItem = CountdownItem(id = "1", title = "考研初试", targetEpochDay = today.plusDays(45).toEpochDay())
        val todayItem = CountdownItem(id = "2", title = "期末考试", targetEpochDay = today.toEpochDay())
        val pastItem = CountdownItem(id = "3", title = "英语六级", targetEpochDay = today.minusDays(3).toEpochDay())

        assertEquals("距离 考研初试 还有 45 天", CountdownCalculator.formatSummarySentence(futureItem, today))
        assertEquals("距离 期末考试 就是今天", CountdownCalculator.formatSummarySentence(todayItem, today))
        assertEquals("英语六级 已过去 3 天", CountdownCalculator.formatSummarySentence(pastItem, today))

        val displayToday = CountdownCalculator.toDisplay(todayItem, today)
        assertTrue(displayToday.isToday)
        assertFalse(displayToday.isPast)

        val displayPast = CountdownCalculator.toDisplay(pastItem, today)
        assertTrue(displayPast.isPast)
        assertEquals(3L, displayPast.absDays)
    }
}

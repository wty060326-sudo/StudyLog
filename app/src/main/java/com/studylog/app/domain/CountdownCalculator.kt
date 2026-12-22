package com.studylog.app.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

@Serializable
data class CountdownItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val targetEpochDay: Long
)

data class CountdownDisplay(
    val item: CountdownItem,
    val daysRemaining: Long,
    val targetDateText: String
) {
    val isToday: Boolean get() = daysRemaining == 0L
    val isPast: Boolean get() = daysRemaining < 0L
    val absDays: Long get() = if (daysRemaining < 0L) -daysRemaining else daysRemaining
}

object CountdownCalculator {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")

    fun daysRemaining(targetEpochDay: Long, today: LocalDate = LocalDate.now()): Long {
        return targetEpochDay - today.toEpochDay()
    }

    fun targetEpochDayFromDays(daysFromToday: Int, today: LocalDate = LocalDate.now()): Long {
        val safeDays = daysFromToday.coerceIn(0, 36500)
        return today.plusDays(safeDays.toLong()).toEpochDay()
    }

    fun formatTargetDate(targetEpochDay: Long): String {
        return LocalDate.ofEpochDay(targetEpochDay).format(dateFormatter)
    }

    fun toDisplay(item: CountdownItem, today: LocalDate = LocalDate.now()): CountdownDisplay {
        return CountdownDisplay(
            item = item,
            daysRemaining = daysRemaining(item.targetEpochDay, today),
            targetDateText = formatTargetDate(item.targetEpochDay)
        )
    }

    fun formatSummarySentence(item: CountdownItem, today: LocalDate = LocalDate.now()): String {
        val days = daysRemaining(item.targetEpochDay, today)
        return when {
            days > 0L -> "距离 ${item.title} 还有 $days 天"
            days == 0L -> "距离 ${item.title} 就是今天"
            else -> "${item.title} 已过去 ${-days} 天"
        }
    }
}

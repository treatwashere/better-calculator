package com.bettercalculator.app.logic

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

data class HistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val expression: String,
    val result: String,
    val value: Double,
    val timestamp: Long,
)

data class HistorySection(val title: String, val entries: List<HistoryEntry>)

object HistoryGrouping {
    /**
     * Groups like the iOS Calculator: Today, Yesterday, Previous 7 Days, Previous 30 Days,
     * then month names ("October"), with the year added for earlier years.
     */
    fun group(
        entries: List<HistoryEntry>,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): List<HistorySection> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val buckets = LinkedHashMap<String, MutableList<HistoryEntry>>()
        for (entry in entries.sortedByDescending { it.timestamp }) {
            val day: LocalDate = Instant.ofEpochMilli(entry.timestamp).atZone(zone).toLocalDate()
            val days = ChronoUnit.DAYS.between(day, today)
            val month = day.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            val title = when {
                days <= 0 -> "Today"
                days == 1L -> "Yesterday"
                days < 7 -> "Previous 7 Days"
                days < 30 -> "Previous 30 Days"
                day.year == today.year -> month
                else -> "$month ${day.year}"
            }
            buckets.getOrPut(title) { mutableListOf() }.add(entry)
        }
        return buckets.map { (title, list) -> HistorySection(title, list) }
    }
}

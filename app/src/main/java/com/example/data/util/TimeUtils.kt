package com.example.data.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Utility for formatting timestamps into relative time strings
 * for messages, chat list previews, and date group headers.
 */
object TimeUtils {

    /**
     * Formats a message timestamp into a relative timestamp string for message bubbles.
     * Examples:
     * - Today: "10:30 AM"
     * - Yesterday: "Yesterday, 10:30 AM"
     * - Within 6 days: "Mon, 10:30 AM"
     * - Older: "Aug 3, 10:30 AM"
     */
    fun formatMessageRelativeTime(timestamp: Long): String {
        if (timestamp <= 0L) return ""

        val now = Calendar.getInstance()
        val msgTime = Calendar.getInstance().apply { timeInMillis = timestamp }

        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val formattedTime = timeFormat.format(Date(timestamp))

        // Same day -> "10:30 AM"
        if (isSameDay(now, msgTime)) {
            return formattedTime
        }

        // Yesterday -> "Yesterday, 10:30 AM"
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (isSameDay(yesterday, msgTime)) {
            return "Yesterday, $formattedTime"
        }

        // Within last 6 days -> "Mon, 10:30 AM"
        val diffMillis = now.timeInMillis - timestamp
        val diffDays = diffMillis / (1000 * 60 * 60 * 24)
        if (diffDays in 2..6) {
            val dayFormat = SimpleDateFormat("EEE, h:mm a", Locale.getDefault())
            return dayFormat.format(Date(timestamp))
        }

        // Same year -> "Aug 3, 10:30 AM"
        if (now.get(Calendar.YEAR) == msgTime.get(Calendar.YEAR)) {
            val dateFormat = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
            return dateFormat.format(Date(timestamp))
        }

        // Different year -> "Aug 3, 2025, 10:30 AM"
        val fullFormat = SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.getDefault())
        return fullFormat.format(Date(timestamp))
    }

    /**
     * Formats a timestamp for chat list/conversation row previews.
     * Examples:
     * - Today: "10:30 AM"
     * - Yesterday: "Yesterday"
     * - Within last 6 days: "Monday"
     * - Older: "Aug 3" or "8/3/25"
     */
    fun formatChatListRelativeTime(timestamp: Long): String {
        if (timestamp <= 0L) return ""

        val now = Calendar.getInstance()
        val msgTime = Calendar.getInstance().apply { timeInMillis = timestamp }

        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())

        if (isSameDay(now, msgTime)) {
            return timeFormat.format(Date(timestamp))
        }

        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (isSameDay(yesterday, msgTime)) {
            return "Yesterday"
        }

        val diffMillis = now.timeInMillis - timestamp
        val diffDays = diffMillis / (1000 * 60 * 60 * 24)
        if (diffDays in 2..6) {
            val dayOfWeekFormat = SimpleDateFormat("EEEE", Locale.getDefault())
            return dayOfWeekFormat.format(Date(timestamp))
        }

        if (now.get(Calendar.YEAR) == msgTime.get(Calendar.YEAR)) {
            val dateFormat = SimpleDateFormat("MMM d", Locale.getDefault())
            return dateFormat.format(Date(timestamp))
        }

        val fullDateFormat = SimpleDateFormat("M/d/yy", Locale.getDefault())
        return fullDateFormat.format(Date(timestamp))
    }

    /**
     * Formats a timestamp into a date section header label for message streams.
     * Examples:
     * - Today: "Today"
     * - Yesterday: "Yesterday"
     * - Within last 6 days: "Monday"
     * - Older: "August 3, 2026"
     */
    fun formatDateHeader(timestamp: Long): String {
        if (timestamp <= 0L) return ""

        val now = Calendar.getInstance()
        val msgTime = Calendar.getInstance().apply { timeInMillis = timestamp }

        if (isSameDay(now, msgTime)) {
            return "Today"
        }

        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (isSameDay(yesterday, msgTime)) {
            return "Yesterday"
        }

        val diffMillis = now.timeInMillis - timestamp
        val diffDays = diffMillis / (1000 * 60 * 60 * 24)
        if (diffDays in 2..6) {
            val dayOfWeekFormat = SimpleDateFormat("EEEE", Locale.getDefault())
            return dayOfWeekFormat.format(Date(timestamp))
        }

        if (now.get(Calendar.YEAR) == msgTime.get(Calendar.YEAR)) {
            val dateFormat = SimpleDateFormat("MMMM d", Locale.getDefault())
            return dateFormat.format(Date(timestamp))
        }

        val fullFormat = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
        return fullFormat.format(Date(timestamp))
    }

    /**
     * Helper to check if two timestamps fall on the same calendar day.
     */
    fun isSameDay(timestamp1: Long, timestamp2: Long): Boolean {
        val cal1 = Calendar.getInstance().apply { timeInMillis = timestamp1 }
        val cal2 = Calendar.getInstance().apply { timeInMillis = timestamp2 }
        return isSameDay(cal1, cal2)
    }

    private fun isSameDay(cal1: Calendar, cal2: Calendar): Boolean {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }
}

package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object VancouverTime {
    val zone: TimeZone = TimeZone.getTimeZone("America/Vancouver")
    private val utcZone: TimeZone = TimeZone.getTimeZone("UTC")

    fun nowMillis(): Long = System.currentTimeMillis()

    fun parseUtcIsoToEpoch(iso: String): Long? {
        val cleaned = iso.trim()
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm'Z'",
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = utcZone
                    isLenient = false
                }
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // Try next ISO format
            }
        }
        return null
    }

    fun parseVancouverLocalIsoToEpoch(iso: String): Long? {
        val cleaned = iso.trim()
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd",
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = zone
                    isLenient = false
                }
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // Try next local ISO format
            }
        }
        return null
    }

    fun formatUtcIso(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = utcZone
        }
        return sdf.format(Date(epochMs))
    }

    fun formatTime12h(epochMs: Long): String {
        val sdf = SimpleDateFormat("h:mm a", Locale.US).apply {
            timeZone = zone
        }
        return sdf.format(Date(epochMs))
    }

    fun formatCompactHour(epochMs: Long): String {
        val sdf = SimpleDateFormat("ha", Locale.US).apply {
            timeZone = zone
        }
        return sdf.format(Date(epochMs)).lowercase(Locale.US).replace("m", "")
    }

    fun formatFooterClock(epochMs: Long): String {
        val sdf = SimpleDateFormat("EEE, MMM d · h:mm a z", Locale.US).apply {
            timeZone = zone
        }
        return sdf.format(Date(epochMs))
    }

    fun formatDayShort(epochMs: Long, nowMs: Long = nowMillis()): String {
        val dayDelta = vancouverDayDelta(nowMs, epochMs)
        return when (dayDelta) {
            0 -> "Today"
            1 -> "Tomorrow"
            -1 -> "Yesterday"
            else -> SimpleDateFormat("EEE", Locale.US).apply { timeZone = zone }.format(Date(epochMs))
        }
    }

    fun formatScrubTimestamp(epochMs: Long, nowMs: Long = nowMillis()): String {
        val day = formatDayShort(epochMs, nowMs)
        return "$day · ${formatTime12h(epochMs)}"
    }

    fun formatCountdown(diffMs: Long): String {
        val totalMinutes = (abs(diffMs) / 60_000L).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            minutes > 0 -> "${minutes}m"
            else -> "Now"
        }
    }

    fun formatRelativeSync(syncedAtMs: Long, nowMs: Long = nowMillis()): String {
        val diffMin = ((nowMs - syncedAtMs).coerceAtLeast(0L) / 60_000L).toInt()
        return when {
            diffMin < 1 -> "Just now"
            diffMin < 60 -> "${diffMin}m ago"
            diffMin < 1_440 -> "${diffMin / 60}h ago"
            else -> "${diffMin / 1_440}d ago"
        }
    }

    fun formatDaysSinceDate(dateIso: String?, nowMs: Long = nowMillis()): String {
        if (dateIso.isNullOrBlank()) return "Seasonal schedule"
        val sampleMs = parseVancouverLocalIsoToEpoch(dateIso) ?: return "Seasonal schedule"
        val delta = vancouverDayDelta(sampleMs, nowMs)
        return when {
            delta <= 0 -> "Sampled today"
            delta == 1 -> "Sampled 1 day ago"
            else -> "Sampled $delta days ago"
        }
    }

    fun startOfVancouverDay(nowMs: Long = nowMillis(), dayOffset: Int = 0): Long {
        val cal = Calendar.getInstance(zone, Locale.US).apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun isWithinToday(epochMs: Long, nowMs: Long = nowMillis()): Boolean {
        val start = startOfVancouverDay(nowMs, 0)
        val end = startOfVancouverDay(nowMs, 1)
        return epochMs in start until end
    }

    fun isVchMonitoringSeason(nowMs: Long = nowMillis()): Boolean {
        val cal = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = nowMs }
        val month = cal.get(Calendar.MONTH) // 0-indexed: May = 4, Sept = 8
        return month in Calendar.MAY..Calendar.SEPTEMBER
    }

    fun formatIsoDateVancouver(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = zone
        }
        return sdf.format(Date(epochMs))
    }

    private fun vancouverDayDelta(fromMs: Long, toMs: Long): Int {
        val fromStart = startOfVancouverDay(fromMs, 0)
        val toStart = startOfVancouverDay(toMs, 0)
        return ((toStart - fromStart) / 86_400_000L).toInt()
    }
}

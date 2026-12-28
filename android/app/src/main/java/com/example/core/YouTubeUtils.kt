package com.example.core

import java.security.SecureRandom
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object YouTubeUtils {
    private val YOUTUBE_ID_REGEX = Regex(
        """(?:youtube\.com/(?:watch\?(?:.*&)?v=|shorts/|live/|embed/|v/)|youtu\.be/)([A-Za-z0-9_-]{11})""",
        RegexOption.IGNORE_CASE,
    )
    private val RAW_ID_REGEX = Regex("""^[A-Za-z0-9_-]{11}$""")
    private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    fun extractVideoId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        if (RAW_ID_REGEX.matches(trimmed)) return trimmed
        return YOUTUBE_ID_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
    }

    fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        val id = extractVideoId(trimmed)
        return if (id != null) "https://youtu.be/$id" else trimmed
    }

    fun generateInviteCode(): String {
        val sb = StringBuilder(6)
        repeat(6) {
            sb.append(CODE_CHARS[secureRandom.nextInt(CODE_CHARS.length)])
        }
        return sb.toString()
    }

    fun currentWeekKey(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
        val year = cal.get(Calendar.YEAR)
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    fun nextSundayCountdownLabel(): String {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val now = Calendar.getInstance(ist)
        val target = Calendar.getInstance(ist).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val daysUntilSunday = ((Calendar.SUNDAY - get(Calendar.DAY_OF_WEEK)) + 7) % 7
            add(Calendar.DAY_OF_YEAR, if (daysUntilSunday == 0) 7 else daysUntilSunday)
        }
        val diffMillis = (target.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
        val days = diffMillis / (1000L * 60 * 60 * 24)
        val hours = (diffMillis / (1000L * 60 * 60)) % 24
        return "${days}d ${hours}h"
    }

    fun formatDuration(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
        } else {
            String.format(Locale.US, "%02d:%02d", m, sec)
        }
    }

    fun parseTimestampToSeconds(ts: String): Int {
        val parts = ts.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> 0
        }
    }

    fun buildTimestampWatchUrl(videoIdOrUrl: String, timestamp: String): String? {
        val id = extractVideoId(videoIdOrUrl) ?: return null
        val seconds = parseTimestampToSeconds(timestamp).coerceAtLeast(0)
        return if (seconds > 0) "https://youtu.be/$id?t=$seconds" else "https://youtu.be/$id"
    }
}

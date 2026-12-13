package dev.sagor.gitx.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object TimeUtils {
    private val isoFormats = listOf(
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX"
    )

    fun parseEpochMillis(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        for (pattern in isoFormats) {
            runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                sdf.parse(iso)?.time?.let { return it }
            }
        }
        return 0L
    }

    fun relativeTime(iso: String?): String {
        val time = parseEpochMillis(iso)
        if (time <= 0L) return iso.orEmpty()
        return relativeTime(time)
    }

    fun relativeTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        val diffSec = abs(System.currentTimeMillis() - epochMillis) / 1000L
        return when {
            diffSec < 60 -> "just now"
            diffSec < 3600 -> "${diffSec / 60}m ago"
            diffSec < 86400 -> "${diffSec / 3600}h ago"
            diffSec < 2592000 -> "${diffSec / 86400}d ago"
            diffSec < 31536000 -> "${diffSec / 2592000}mo ago"
            else -> "${diffSec / 31536000}y ago"
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        if (mb < 1024) return "%.1f MB".format(mb)
        return "%.2f GB".format(mb / 1024.0)
    }

    fun formatDuration(startIso: String?, endIso: String?): String {
        val s = parseEpochMillis(startIso)
        val e = parseEpochMillis(endIso)
        if (s <= 0L || e <= s) return "--"
        val secs = (e - s) / 1000L
        val m = secs / 60
        val r = secs % 60
        return if (m > 0) "${m}m ${r}s" else "${r}s"
    }

    fun formatResetTime(epochSec: Long): String {
        if (epochSec <= 0L) return "--"
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date(epochSec * 1000L))
    }
}

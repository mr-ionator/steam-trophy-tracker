package io.github.mrionator.trophytracker.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Small, pure formatting helpers shared by the screens. Unit tested in FormatTest. */
object Format {
    fun relativeTime(epochSeconds: Long, nowSeconds: Long = System.currentTimeMillis() / 1000): String {
        val delta = (nowSeconds - epochSeconds).coerceAtLeast(0)
        return when {
            delta < 60 -> "just now"
            delta < 3_600 -> "${delta / 60} min ago"
            delta < 86_400 -> plural(delta / 3_600, "hour") + " ago"
            delta < 7 * 86_400 -> plural(delta / 86_400, "day") + " ago"
            else -> date(epochSeconds)
        }
    }

    fun date(epochSeconds: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
            .format(Instant.ofEpochSecond(epochSeconds).atZone(zone))

    fun dateTime(epochSeconds: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
            .format(Instant.ofEpochSecond(epochSeconds).atZone(zone))

    fun compactCount(n: Long): String = when {
        n >= 1_000_000_000 -> one(n / 1e9) + "B"
        n >= 1_000_000 -> one(n / 1e6) + "M"
        n >= 1_000 -> one(n / 1e3) + "K"
        else -> n.toString()
    }

    fun duration(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    fun playtime(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        else -> "${(minutes / 60.0).let { if (it < 10) one(it) else it.roundToInt().toString() }} h"
    }

    fun percent(value: Double): String = if (value < 10) "%.1f%%".format(Locale.US, value) else "${value.roundToInt()}%"

    fun interval(minutes: Int): String = if (minutes < 60) "Every $minutes minutes" else
        if (minutes == 60) "Every hour" else "Every ${minutes / 60} hours"

    private fun plural(n: Long, unit: String) = if (n == 1L) "1 $unit" else "$n ${unit}s"

    private fun one(v: Double): String =
        "%.1f".format(Locale.US, v).removeSuffix(".0")
}

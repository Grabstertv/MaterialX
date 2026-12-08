package com.grabsterstudios.materialx.ui.common

import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val X_DATE = DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss Z yyyy", Locale.US)

/** X's `created_at` ("Wed Oct 10 20:19:24 +0000 2018") as a local time, or null. */
fun parseXDate(raw: String?): ZonedDateTime? =
    raw?.let { runCatching { ZonedDateTime.parse(it, X_DATE).withZoneSameInstant(ZoneId.systemDefault()) }.getOrNull() }

/** Timeline style: "now", "42s", "5m", "3h", "Dec 5", "Dec 5, 2024". */
fun relativeTime(raw: String?, now: ZonedDateTime = ZonedDateTime.now()): String {
    val t = parseXDate(raw) ?: return ""
    val d = Duration.between(t, now)
    return when {
        d.seconds < 5 -> "now"
        d.seconds < 60 -> "${d.seconds}s"
        d.toMinutes() < 60 -> "${d.toMinutes()}m"
        d.toHours() < 24 -> "${d.toHours()}h"
        t.year == now.year -> t.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
        else -> t.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
    }
}

/** Post detail style: "4:20 PM · Dec 8, 2026". */
fun fullTime(raw: String?): String =
    parseXDate(raw)?.format(DateTimeFormatter.ofPattern("h:mm a · MMM d, yyyy", Locale.getDefault())) ?: ""

/** Profile style: "Joined March 2009". */
fun joinedDate(raw: String?): String? =
    parseXDate(raw)?.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))?.let { "Joined $it" }

/** 999, 1.2K, 12K, 1.5M: same rounding as X. Zero renders as an empty string, like X's action row. */
fun compactCount(n: Long, showZero: Boolean = false): String = when {
    n <= 0 -> if (showZero) "0" else ""
    n < 1_000 -> n.toString()
    n < 10_000 -> trim(n / 1_000.0) + "K"
    n < 1_000_000 -> "${n / 1_000}K"
    n < 10_000_000 -> trim(n / 1_000_000.0) + "M"
    n < 1_000_000_000 -> "${n / 1_000_000}M"
    else -> trim(n / 1_000_000_000.0) + "B"
}

private fun trim(v: Double): String {
    val s = String.format(Locale.US, "%.1f", kotlin.math.floor(v * 10) / 10)
    return if (s.endsWith(".0")) s.dropLast(2) else s
}

fun durationLabel(ms: Long?): String? = ms?.let {
    val total = it / 1000
    "%d:%02d".format(total / 60, total % 60)
}

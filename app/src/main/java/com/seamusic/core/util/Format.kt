package com.seamusic.core.util

import kotlin.math.absoluteValue
import kotlin.math.round

fun formatRecapDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0 dtk"
    val totalSeconds = durationMs / 1000L
    if (totalSeconds < 60L) {
        return "$totalSeconds dtk"
    }
    val totalMinutes = totalSeconds / 60L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        val minPadded = if (minutes < 10L) "0$minutes" else "$minutes"
        "$hours j $minPadded mnt"
    } else {
        "$minutes mnt"
    }
}

/** `m:ss` below an hour, `h:mm:ss` above it. Placeholder while unknown. */
fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "--:--"
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0L) {
        "$hours:${minutes.pad2()}:${seconds.pad2()}"
    } else {
        "$minutes:${seconds.pad2()}"
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        bytes < 1024L -> "$bytes B"
        kb < 1024.0 -> "${oneDecimal(kb)} KB"
        mb < 1024.0 -> "${oneDecimal(mb)} MB"
        else -> "${oneDecimal(gb)} GB"
    }
}

/** Up to two letters drawn from the first words of [text], for the placeholder art. */
fun initialsOf(text: String): String {
    val words = text.trim().split(' ', '\t', '\n').filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}

private fun Long.pad2(): String = if (this < 10L) "0$this" else toString()

private fun oneDecimal(value: Double): String =
    (round(value * 10) / 10).toString().removeSuffix(".0")

/** A stable, non-negative hue in `0..<360` derived from [this]. */
fun String.stableHue(): Float = (hashCode().absoluteValue % 360).toFloat()

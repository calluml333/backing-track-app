package com.onbeat.backingtracks.core.domain

private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L

/**
 * Formats a duration for display on stage: `m:ss` below one hour, `h:mm:ss` from one hour up.
 *
 * Partial seconds are dropped (999 ms shows as `0:00`), and negative input is treated as zero, so a
 * glitchy position can never render as a negative time. Used for elapsed/remaining time (PLAY-4)
 * and set running time (SET-6).
 */
fun formatDuration(millis: Long): String {
    val totalSeconds = millis.coerceAtLeast(0) / MILLIS_PER_SECOND
    val hours = totalSeconds / SECONDS_PER_HOUR
    val minutes = (totalSeconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val seconds = totalSeconds % SECONDS_PER_MINUTE
    // Built by hand rather than String.format, which follows the device locale and could render
    // non-ASCII digits; stage displays must look the same on every phone.
    return if (hours > 0) {
        "$hours:${minutes.twoDigits()}:${seconds.twoDigits()}"
    } else {
        "$minutes:${seconds.twoDigits()}"
    }
}

private fun Long.twoDigits(): String = toString().padStart(2, '0')

package com.jetoh.trackdeck.core.domain

private const val BYTES_PER_KB = 1_000L
private const val BYTES_PER_TENTH_MB = 100_000L
private const val BYTES_PER_TENTH_GB = 100_000_000L
private const val TENTHS_PER_UNIT = 10L

/** The point where a rounded value moves up to the next unit (1000 KB is 1.0 MB). */
private const val NEXT_UNIT = 1_000L

/**
 * Formats a file size for the edit screen (spec 003, AC-1): "0 B", "850 KB", "4.2 MB", "1.1 GB".
 * Decimal units (1 KB = 1000 B), as Android's own file sizes use. Rounded to the nearest whole KB, or tenth
 * of a MB or GB. Built by hand, like [formatDuration], so it reads the same on every device.
 */
fun formatFileSize(bytes: Long): String {
    val size = bytes.coerceAtLeast(0)
    val kb = (size + BYTES_PER_KB / 2) / BYTES_PER_KB
    val tenthsOfMb = (size + BYTES_PER_TENTH_MB / 2) / BYTES_PER_TENTH_MB
    return when {
        size < BYTES_PER_KB -> "$size B"
        kb < NEXT_UNIT -> "$kb KB"
        tenthsOfMb < NEXT_UNIT * TENTHS_PER_UNIT -> "${tenths(tenthsOfMb)} MB"
        else -> "${tenths((size + BYTES_PER_TENTH_GB / 2) / BYTES_PER_TENTH_GB)} GB"
    }
}

private fun tenths(value: Long): String = "${value / TENTHS_PER_UNIT}.${value % TENTHS_PER_UNIT}"

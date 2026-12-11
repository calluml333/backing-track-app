package com.jetoh.trackdeck.core.domain.library

/** The longest title a track can have, in characters (spec 003, AC-3). */
const val MAX_TITLE_LENGTH = 100

/** The longest note a track can have, in characters (spec 003, AC-9). */
const val MAX_NOTE_LENGTH = 200

/**
 * A title as it's saved: line breaks become spaces, surrounding spaces are trimmed, and anything past
 * [MAX_TITLE_LENGTH] is cut. Returns `null` when nothing is left, which the edit screen shows as
 * "Enter a title" (spec 003, AC-3).
 */
fun cleanTitle(raw: String): String? = cleanLine(raw, MAX_TITLE_LENGTH)

/** A note as it's saved: the same rules as [cleanTitle], up to [MAX_NOTE_LENGTH]. `null` means no note (AC-9). */
fun cleanNote(raw: String?): String? = raw?.let { cleanLine(it, MAX_NOTE_LENGTH) }

private val LINE_BREAKS = Regex("\\R")

private fun cleanLine(
    raw: String,
    maxLength: Int,
): String? =
    raw
        .replace(LINE_BREAKS, " ")
        .trim()
        .cutTo(maxLength)
        .trimEnd()
        .ifEmpty { null }

/** Cuts to [maxLength] characters, never between the two halves of an emoji or other surrogate pair. */
internal fun String.cutTo(maxLength: Int): String {
    if (length <= maxLength) return this
    val end = if (Character.isHighSurrogate(this[maxLength - 1])) maxLength - 1 else maxLength
    return substring(0, end)
}

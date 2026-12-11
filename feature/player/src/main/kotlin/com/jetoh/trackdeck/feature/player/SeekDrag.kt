package com.jetoh.trackdeck.feature.player

/**
 * Seeking by dragging only (spec 004, AC-11). While you drag, the times follow your finger and nothing seeks;
 * letting go seeks once. A tap on the bar, with no drag, does nothing, so a stray touch mid-song never jumps.
 * Plain data, so it's tested on the JVM; the bar keeps it in Compose state.
 */
data class SeekDrag(
    val dragging: Boolean = false,
    /** Where your finger is, while dragging. */
    val shownMs: Long? = null,
) {
    fun started() = copy(dragging = true)

    /** The slider moved: followed only while dragging, so a tap doesn't move it. */
    fun moved(toMs: Long) = if (dragging) copy(shownMs = toMs) else this

    /** Let go: where to seek, if a drag moved it, and the reset state. */
    fun released(): Pair<SeekDrag, Long?> = SeekDrag() to shownMs?.takeIf { dragging }
}

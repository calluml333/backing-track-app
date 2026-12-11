package com.jetoh.trackdeck.core.domain.library

import kotlin.time.Instant

/** A track's identity: a random UUID, also the base of its private file name (ADR-0006). */
@JvmInline
value class TrackId(
    val value: String,
)

/**
 * A tile colour, in the order the palette shows them (spec 003, AC-5, AC-23). Stored by name, never as a hex
 * value: [DEFAULT] is drawn in the app's own deep shade (deep amber in Lite, deep violet in Pro; spec 002,
 * AC-12a), and the named colours look the same in both editions. New entries need no migration (AC-8).
 * The deep shades come first, then the bright ones, which take black text ([defaultText]).
 */
enum class TileColour { DEFAULT, BLUE, CYAN, PURPLE, PINK, ORANGE, BROWN, SLATE, YELLOW, SKY, SILVER }

/** The colour of a tile's title (spec 003, Amendment A). */
enum class TileText { WHITE, BLACK }

/**
 * The colour's own text colour (AC-20): black on the bright colours, white on the deep ones and on Default.
 * Each pairing meets WCAG AA contrast, which the palette test checks.
 */
val TileColour.defaultText: TileText
    get() =
        when (this) {
            TileColour.YELLOW, TileColour.SKY, TileColour.SILVER -> TileText.BLACK

            TileColour.DEFAULT, TileColour.BLUE, TileColour.CYAN, TileColour.PURPLE, TileColour.PINK,
            TileColour.ORANGE, TileColour.BROWN, TileColour.SLATE,
            -> TileText.WHITE
        }

/**
 * A backing track in the library (scope §5, plus [sizeBytes] and [contentHash] from spec 002).
 *
 * @property fileName the private copy's name inside the tracks folder, for example `3f2a….flac`.
 * @property originalName the picked file's display name, kept for messages such as the duplicate question.
 * @property sizeBytes the private copy's size at import; the health check compares against it (AC-13).
 * @property contentHash SHA-256 of the file's bytes, lower-case hex; finds duplicates (AC-4c).
 * @property textColour the title's colour as chosen on the edit screen, or `null` for Automatic: the colour's
 *   [defaultText] (spec 003, AC-21).
 */
data class Track(
    val id: TrackId,
    val title: String,
    val fileName: String,
    val originalName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val contentHash: String,
    val importedAt: Instant,
    val trimStartMs: Long = 0,
    val trimEndMs: Long? = null,
    val colour: TileColour = TileColour.DEFAULT,
    val note: String? = null,
    val textColour: TileText? = null,
)

/** The colour a tile's title is drawn in: the track's own choice, or its colour's default (spec 003, AC-21). */
fun Track.tileText(): TileText = textColour ?: colour.defaultText

/** The result of the startup health check for one track (LIB-7). Held in memory, never stored. */
enum class TrackHealth { CHECKING, OK, MISSING, DAMAGED }

/** Why a picked file wasn't imported, each shown to the user as a plain-language reason (AC-4). */
enum class ImportFailureReason { UNSUPPORTED_FORMAT, DAMAGED, NO_SPACE, UNREADABLE }

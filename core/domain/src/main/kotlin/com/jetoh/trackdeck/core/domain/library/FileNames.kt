package com.jetoh.trackdeck.core.domain.library

private const val MAX_EXTENSION_LENGTH = 10

/** Used for a private copy when the picked file has no usable extension. */
const val FALLBACK_EXTENSION = "audio"

/**
 * A track's default title: the file name without its last extension (LIB-4, AC-10).
 * `Mr Brightside (backing).mp3` → `Mr Brightside (backing)`. A name with no extension, a name that is only
 * an extension (`.wav`) or one ending in a dot is kept whole, so a title is never empty.
 */
fun titleFromFileName(name: String): String {
    val dot = name.lastIndexOf('.')
    return if (dot <= 0 || dot == name.lastIndex) name else name.substring(0, dot)
}

/**
 * The extension for a track's private copy: the picked file's last extension in lower case, if it is short
 * and plain ASCII letters or digits; otherwise [FALLBACK_EXTENSION]. The audio is identified by reading it
 * (AC-9), so the extension is only a convenience and never trusted.
 */
fun privateExtensionFor(name: String): String {
    val dot = name.lastIndexOf('.')
    if (dot <= 0 || dot == name.lastIndex) return FALLBACK_EXTENSION
    val extension = name.substring(dot + 1).lowercase()
    val plain = extension.length <= MAX_EXTENSION_LENGTH && extension.all { it in 'a'..'z' || it in '0'..'9' }
    return if (plain) extension else FALLBACK_EXTENSION
}

/** The private copy's file name: `<id>.<extension>`. Ids are unique, so two copies never collide. */
fun privateFileName(
    id: TrackId,
    originalName: String,
): String = "${id.value}.${privateExtensionFor(originalName)}"

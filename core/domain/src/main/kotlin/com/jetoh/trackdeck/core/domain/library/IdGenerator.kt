package com.jetoh.trackdeck.core.domain.library

/**
 * Makes new track ids (a port). The app uses random UUIDs; tests use a fixed sequence.
 * Time comes from [kotlin.time.Clock], which is already an interface.
 */
fun interface IdGenerator {
    fun newId(): TrackId
}

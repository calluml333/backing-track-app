package com.jetoh.trackdeck.core.playback

import androidx.media3.common.Player

/**
 * What controls outside the app may do: the notification, the lock screen, headphones, Bluetooth and pedals
 * (spec 004, AC-18; ADR-0008). Play and pause only, which a second press undoes. Never stop, skip or seek: a
 * knocked button mid-song must not lose your place.
 */
internal val OUTSIDE_COMMANDS: Set<Int> =
    setOf(
        Player.COMMAND_PLAY_PAUSE,
        Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
        Player.COMMAND_GET_TIMELINE,
        Player.COMMAND_GET_METADATA,
    )

internal fun isAllowedFromOutside(command: Int): Boolean = command in OUTSIDE_COMMANDS

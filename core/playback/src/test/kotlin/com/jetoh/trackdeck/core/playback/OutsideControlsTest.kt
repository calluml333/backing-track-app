package com.jetoh.trackdeck.core.playback

import androidx.media3.common.Player
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/** Outside controls can play and pause, and nothing else that changes playback (spec 004, AC-18). */
class OutsideControlsTest {
    @Test
    fun `outside controls can play and pause`() {
        isAllowedFromOutside(Player.COMMAND_PLAY_PAUSE).shouldBeTrue()
    }

    @ParameterizedTest
    @ValueSource(
        ints = [
            Player.COMMAND_STOP,
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SEEK_FORWARD,
            Player.COMMAND_SEEK_BACK,
            Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
            Player.COMMAND_SET_MEDIA_ITEM,
            Player.COMMAND_CHANGE_MEDIA_ITEMS,
            Player.COMMAND_SET_SPEED_AND_PITCH,
            Player.COMMAND_SET_REPEAT_MODE,
            Player.COMMAND_SET_VOLUME,
            Player.COMMAND_PREPARE,
            Player.COMMAND_RELEASE,
        ],
    )
    fun `outside controls can't stop, skip, seek or change the track`(command: Int) {
        isAllowedFromOutside(command).shouldBeFalse()
    }
}

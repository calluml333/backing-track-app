package com.jetoh.trackdeck.feature.library

import com.jetoh.trackdeck.core.domain.library.TileColour
import io.kotest.matchers.collections.shouldHaveSize
import org.junit.jupiter.api.Test

/** The colour names, for the swatches and TalkBack (spec 003, AC-7). */
class TileColourNamesTest {
    @Test
    fun `every colour has its own name for the swatches and TalkBack`() {
        TileColour.entries.map { it.nameRes() }.toSet() shouldHaveSize TileColour.entries.size
    }
}

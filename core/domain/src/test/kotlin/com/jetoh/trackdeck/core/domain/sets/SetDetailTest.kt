package com.jetoh.trackdeck.core.domain.sets

import com.jetoh.trackdeck.core.domain.library.track
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** A set's running time (SET-6; spec 005, AC-14). */
class SetDetailTest {
    @Test
    fun `the total is every track's length added up`() {
        val detail =
            SetDetail(
                trackSet("s", "Friday"),
                listOf(
                    SetEntry(track("a").copy(durationMs = 200_000), 0),
                    SetEntry(track("b").copy(durationMs = 3_600_000), 4),
                ),
            )

        detail.totalMs shouldBe 3_800_000
    }
}

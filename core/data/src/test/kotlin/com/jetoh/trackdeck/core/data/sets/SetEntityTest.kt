package com.jetoh.trackdeck.core.data.sets

import com.jetoh.trackdeck.core.domain.sets.SetId
import com.jetoh.trackdeck.core.domain.sets.TrackSet
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Instant

/** Sets to and from their rows (spec 005; ADR-0009). */
class SetEntityTest {
    private val set =
        TrackSet(
            id = SetId("s1"),
            name = "  Friday Gig ",
            createdAt = Instant.fromEpochMilliseconds(1_797_000_000_000),
            updatedAt = Instant.fromEpochMilliseconds(1_797_000_000_500),
        )

    @Test
    fun `a set's row keeps every field, with its name key trimmed and lower-case`() {
        val row = set.toEntity()

        row.nameKey shouldBe "friday gig"
        row.toSet() shouldBe set
    }
}

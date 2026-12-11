package com.jetoh.trackdeck.feature.player

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** Seeking by dragging only (spec 004, AC-11). */
class SeekDragTest {
    @Test
    fun `while dragging, the position follows and nothing seeks yet`() {
        val drag = SeekDrag().started().moved(30_000).moved(45_000)

        drag.shownMs shouldBe 45_000
    }

    @Test
    fun `letting go seeks once, to where the finger stopped`() {
        val (reset, seekTo) =
            SeekDrag()
                .started()
                .moved(30_000)
                .moved(45_000)
                .released()

        seekTo shouldBe 45_000
        reset shouldBe SeekDrag()
    }

    @Test
    fun `a tap without a drag doesn't seek`() {
        val (_, seekTo) = SeekDrag().moved(120_000).released()

        seekTo.shouldBeNull()
    }

    @Test
    fun `a tap doesn't move the shown position`() {
        SeekDrag().moved(120_000).shownMs.shouldBeNull()
    }

    @Test
    fun `a drag that never moved doesn't seek`() {
        val (_, seekTo) = SeekDrag().started().released()

        seekTo.shouldBeNull()
    }

    @Test
    fun `a second drag starts fresh`() {
        val (reset, _) = SeekDrag().started().moved(30_000).released()

        val (_, seekTo) = reset.moved(90_000).released()

        seekTo.shouldBeNull()
    }
}

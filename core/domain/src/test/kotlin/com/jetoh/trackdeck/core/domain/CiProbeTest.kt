package com.jetoh.trackdeck.core.domain

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** Throwaway: proves the CI `test` check fails on a failing test (spec 001, T14). Reverted in the next commit. */
class CiProbeTest {
    @Test
    fun `CI test check fails when a test fails`() {
        (1 + 1) shouldBe 3
    }
}

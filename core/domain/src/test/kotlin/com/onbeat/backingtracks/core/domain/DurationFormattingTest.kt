package com.onbeat.backingtracks.core.domain

import io.kotest.matchers.shouldBe
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class DurationFormattingTest {
    @ParameterizedTest(name = "{0} ms -> {1}")
    @CsvSource(
        "0, 0:00",
        "999, 0:00",
        "59000, 0:59",
        "60000, 1:00",
        "225000, 3:45",
        "3599000, 59:59",
        "3600000, 1:00:00",
        "3723000, 1:02:03",
        "-5000, 0:00",
    )
    fun `formats durations for display`(
        millis: Long,
        expected: String,
    ) {
        formatDuration(millis) shouldBe expected
    }
}

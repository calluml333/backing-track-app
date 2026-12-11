package com.jetoh.trackdeck.core.domain

import io.kotest.matchers.shouldBe
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class SizeFormattingTest {
    @ParameterizedTest(name = "{0} bytes -> {1}")
    @CsvSource(
        "-5, '0 B'",
        "0, '0 B'",
        "999, '999 B'",
        "1000, '1 KB'",
        "1499, '1 KB'",
        "1500, '2 KB'",
        "850000, '850 KB'",
        "999499, '999 KB'",
        "999500, '1.0 MB'",
        "4249999, '4.2 MB'",
        "4250000, '4.3 MB'",
        "999949999, '999.9 MB'",
        "999950000, '1.0 GB'",
        "1100000000, '1.1 GB'",
        "25000000000, '25.0 GB'",
    )
    fun `file sizes use decimal units and read the same on every device`(
        bytes: Long,
        text: String,
    ) {
        formatFileSize(bytes) shouldBe text
    }
}

package com.jetoh.trackdeck.core.domain.sets

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** Set names (spec 005, AC-1 to AC-3). */
class SetNamesTest {
    @Test
    fun `a blank name is refused`() {
        SetNames.check("   ", emptyList()) shouldBe NameCheck.Blank
    }

    @Test
    fun `a name is trimmed`() {
        SetNames.check("  Friday gig ", emptyList()) shouldBe NameCheck.Ok("Friday gig")
    }

    @Test
    fun `a name another set has is refused, ignoring case and spaces`() {
        SetNames.check(" friday GIG", listOf("Friday gig")) shouldBe NameCheck.Taken("friday GIG")
    }

    @Test
    fun `a copy is called (copy), then (copy 2) and (copy 3)`() {
        SetNames.copyName("Friday", listOf("Friday")) shouldBe "Friday (copy)"
        SetNames.copyName("Friday", listOf("Friday", "friday (COPY)")) shouldBe "Friday (copy 2)"
        SetNames.copyName("Friday", listOf("Friday", "Friday (copy)", "Friday (copy 2)")) shouldBe "Friday (copy 3)"
    }
}

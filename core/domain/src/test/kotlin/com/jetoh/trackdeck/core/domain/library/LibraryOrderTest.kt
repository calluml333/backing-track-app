package com.jetoh.trackdeck.core.domain.library

import io.kotest.matchers.collections.shouldContainExactly
import org.junit.jupiter.api.Test

class LibraryOrderTest {
    private fun titles(tracks: List<Track>) = sortedForLibrary(tracks).map { it.title }

    @Test
    fun `sorts alphabetically ignoring case`() {
        val tracks = listOf(track("1", "beta"), track("2", "Alpha"), track("3", "charlie"), track("4", "Bravo"))
        titles(tracks) shouldContainExactly listOf("Alpha", "beta", "Bravo", "charlie")
    }

    @Test
    fun `equal titles keep a stable order by import time, then id`() {
        val later = track(id = "a", title = "Intro", importedAtSeconds = 20)
        val earlier = track(id = "b", title = "Intro", importedAtSeconds = 10)
        val sameTimeLowerId = track(id = "0", title = "Intro", importedAtSeconds = 20)
        sortedForLibrary(listOf(later, earlier, sameTimeLowerId)).map { it.id.value } shouldContainExactly
            listOf("b", "0", "a")
    }

    @Test
    fun `titles differing only in case have a fixed order`() {
        val tracks = listOf(track("1", "intro"), track("2", "Intro"))
        titles(tracks) shouldContainExactly listOf("Intro", "intro")
        titles(tracks.reversed()) shouldContainExactly listOf("Intro", "intro")
    }

    @Test
    fun `accented first letters sort the same way every time`() {
        val tracks = listOf(track("1", "Zebra"), track("2", "Été"), track("3", "apple"))
        titles(tracks) shouldContainExactly listOf("apple", "Zebra", "Été")
        titles(tracks.reversed()) shouldContainExactly listOf("apple", "Zebra", "Été")
    }
}

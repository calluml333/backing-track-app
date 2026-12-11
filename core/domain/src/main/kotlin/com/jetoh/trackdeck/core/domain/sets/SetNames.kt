package com.jetoh.trackdeck.core.domain.sets

/** The naming rules for sets (spec 005, AC-1 to AC-3). */
object SetNames {
    /** What a name is compared by: trimmed and lower-case, so "Friday" and " friday " are the same (AC-1). */
    fun key(name: String): String = name.trim().lowercase()

    /** Checks a new name against the other sets' names. */
    fun check(
        name: String,
        others: Collection<String>,
    ): NameCheck {
        val trimmed = name.trim()
        val taken = others.map(::key).toSet()
        return when {
            trimmed.isEmpty() -> NameCheck.Blank
            key(trimmed) in taken -> NameCheck.Taken(trimmed)
            else -> NameCheck.Ok(trimmed)
        }
    }

    /** "[name] (copy)", or "(copy 2)", "(copy 3)" and so on when that's taken (AC-3). */
    fun copyName(
        name: String,
        taken: Collection<String>,
    ): String {
        val keys = taken.map(::key).toSet()
        val base = name.trim()
        return generateSequence(1) { it + 1 }
            .map { n -> if (n == 1) "$base (copy)" else "$base (copy $n)" }
            .first { key(it) !in keys }
    }
}

/** Whether a set name can be used. */
sealed interface NameCheck {
    data class Ok(
        val name: String,
    ) : NameCheck

    data object Blank : NameCheck

    data class Taken(
        val name: String,
    ) : NameCheck
}

package com.jetoh.trackdeck.core.domain

/**
 * Which TrackDeck app this build is: TrackDeck Lite (free) or TrackDeck Pro (paid), published as two
 * separate apps (scope §1, ADR-0004).
 *
 * The value is fixed at build time by the `edition` product flavor, which sets `BuildConfig.EDITION`
 * in `:app`. Nothing can change it while the app runs: no setting, flag or licence check (spec 001,
 * AC-6). Pro-only code doesn't branch on this; it lives in the `com.jetoh.trackdeck.pro` package,
 * which the Lite app never contains (AC-7).
 */
enum class Edition {
    LITE,
    PRO,
}

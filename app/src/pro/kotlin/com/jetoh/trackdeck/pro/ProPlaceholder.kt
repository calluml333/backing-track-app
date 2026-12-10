package com.jetoh.trackdeck.pro

/**
 * Marks where TrackDeck Pro-only code lives (spec 001, AC-7; ADR-0004).
 *
 * Anything in the `com.jetoh.trackdeck.pro` package is Pro-only. It goes either here, in the `pro`
 * source set of :app, or in a `:pro:*` module that :app adds with `proImplementation`. The build check
 * `verifyNoProCodeInLite` fails if any Lite variant contains a class from this package, including
 * through a dependency. Shared code never imports from here.
 *
 * This object holds no behaviour. It exists so the Pro APK has a known Pro-only class that the
 * guard-rail script can look for, and it can be removed once real Pro features arrive.
 */
internal object ProPlaceholder

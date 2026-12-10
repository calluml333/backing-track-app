# ADR-0001: Native Kotlin and Jetpack Compose stack

- Status: Accepted (2026-12-09)
- Scope: [PROJECT_SCOPE.md §6.1](../PROJECT_SCOPE.md)
- Note (2026-12-10): the app was later named **TrackDeck** (by Jetoh), with Lite and Pro editions (spec 001, ADR-0004). This decision is unchanged.

## Context
The app plays backing tracks live on stage. Its core risk is audio: low start latency (under 150 ms, NFR-1), no dropouts over a 2-hour show (NFR-2), and playback that survives screen-off, app switching, notifications and output-device changes (LIVE-1 to LIVE-5). Android comes first, and iOS may follow.

## Decision
Build a **native Android app in Kotlin**, with:
- **Jetpack Compose** (Material 3, always dark) for UI
- **AndroidX Media3** (ExoPlayer and `MediaSessionService`) for playback in a foreground service
- **Room** for persistence
- **Hilt** for dependency injection in Android modules only
- **Coroutines and Flow** for async work and state

Keep `:core:domain` **pure Kotlin**, with no Android or AndroidX and no DI framework. The build enforces this (`verifyPureKotlin`), so the domain can later move to Kotlin Multiplatform and be shared with an iOS app.

## Alternatives considered
- **Flutter or React Native:** one codebase for both platforms from day one. Rejected for v1. Low-latency, interruption-proof audio is the core risk, and native Media3 (and later AVAudioEngine on iOS) gives the most direct control over audio focus, output routing, becoming-noisy events and foreground-service behaviour. Cross-platform audio plugins add a layer we would have to debug under show conditions.
- **Kotlin Multiplatform with Compose Multiplatform from day one:** more set-up and less mature tooling than we need before there's an iOS app. The pure-domain rule keeps this path open at low cost.

## Consequences
- An iOS app means rewriting the UI and playback layers. With KMP, the domain (and possibly data) layer can be shared.
- Android-specific behaviour (audio focus, noisy intents, foreground service) can be implemented and tested directly against platform APIs.
- Room may need replacing with SQLDelight if the data layer moves to KMP. That decision is deferred until iOS is real.

# ADR-0004: Editions as product flavors

- Status: Proposed (2026-12-10). It will be Accepted when spec 001 is signed off.
- Date: 2026-12-10
- Spec: [001 – TrackDeck Editions](../../specs/001-trackdeck-editions/spec.md)

## Context
OnBeat will sell the app in two editions: **TrackDeck Lite**, which is free, and **TrackDeck Pro**, a paid one-off purchase. Lite is built first. Pro adds features later, with channel routing as the headline feature (scope §3.2). The app must never use the network (NFR-8), and it must be predictable on stage. The editions need permanent identities before anything is published.

## Options considered
1. **One app, unlocked with an in-app purchase.** This needs Google Play Billing, which means network access and a licence check that could fail on stage. It breaks NFR-8, so it's rejected.
2. **One app with a runtime edition switch.** A setting or flag could flip by accident, and Pro code would ship inside the free app. Rejected.
3. **Two apps from one codebase, using Gradle product flavors.** Each edition is its own Play Store listing with its own permanent ID. The edition is fixed when the app is built. **Chosen.**

## Decision
- One flavor dimension, `edition`, with flavors `lite` and `pro`. It's defined only in the `onbeat.android.application` convention plugin. **Only `:app` has flavors.** Library modules are shared and have none.
- Permanent application IDs: `com.onbeat.trackdeck.lite` and `com.onbeat.trackdeck.pro`. Debug builds add `.debug`.
- The edition is a compile-time constant: `BuildConfig.EDITION` of type `com.onbeat.trackdeck.core.domain.Edition`. There are no runtime switches, settings or licence checks.
- **Pro-only code** lives in the `com.onbeat.trackdeck.pro` package, either in `app/src/pro/` or in `:pro:*` modules added with `proImplementation`. The build check `verifyNoProCodeInLite` fails if any Lite variant's classes, including its dependencies, contain that package.
- Both editions build, lint and pass the no-INTERNET check on every run.
- Colours: Lite's accent is amber `#FFB300` and Pro's is violet `#A78BFA`. Green (playing) and red (stopped) are reserved for playback status in both editions.

## Consequences
- Lite and Pro can't share data on a device. Moving from Lite to Pro needs export and import, which is scope §9, question 8, and must be ready before Pro launches.
- `:app` builds roughly twice per run. Shared modules don't. Build times are watched (spec 001, Risks).
- Application IDs can never change once published.

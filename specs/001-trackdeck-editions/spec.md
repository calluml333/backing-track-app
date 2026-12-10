# 001 – TrackDeck Editions

Status: Approved
Requirements: Scope §1 Editions, §6.4 Editions in the build, NFR-8 (no network, both editions), NFR-4

## Summary
Rename the app from its working title "Backing Tracks" to **TrackDeck**, made by **Jetoh**, and set up the build to produce two separate apps from one codebase: **TrackDeck Lite** (free) and **TrackDeck Pro** (paid).

No features are added. Both editions still show the placeholder screen. The point is to fix the permanent identities now (application IDs, package names), before anything is published and while renaming is cheap. Every later spec then builds Lite features in shared code, and Pro features have a clear place to go.

## User stories
- As Jetoh, I want the app to be called TrackDeck everywhere (launcher, code, docs), so the brand is consistent from the start.
- As Jetoh, I want Lite and Pro to be separate apps with their own permanent IDs, so they can be separate Play Store listings: one free, one paid.
- As a performer, I want Lite and Pro to install side by side and look different in the launcher, so I can tell which one I'm opening, and trying Pro never overwrites Lite.
- As the developer, I want one command to build, test and lint both editions, so neither edition can quietly break.
- As the developer, I want it to be impossible for Pro-only code to end up in Lite, so the free app never ships paid features.

## Acceptance criteria

**Naming**
- **AC-1** (§1) Every user-visible name is **TrackDeck Lite** or **TrackDeck Pro**, and the maker is shown as **Jetoh**. The placeholder screen shows the edition name and "by Jetoh · v0.0.1". No user-visible text says "Backing Tracks".
- **AC-2** Kotlin packages and Android namespaces are `com.jetoh.trackdeck.<module>`, for example `com.jetoh.trackdeck.core.domain`. Code names follow, for example `TrackDeckApp` and `TrackDeckTheme`. Searching the source for `backingtracks` or `BackingTracks` finds nothing outside the history in `specs/000-*` and the ADRs.

**Editions**
- **AC-3** (§6.4) A product-flavor dimension `edition` with flavors `lite` and `pro` is defined once, in the application convention plugin, and not copied into module build files.
- **AC-4** (§6.4) The flavors have these permanent application IDs, and debug builds add `.debug`:

  | Edition | Release ID | Debug ID | Launcher name (debug adds " (debug)") |
  |---|---|---|---|
  | Lite | `com.jetoh.trackdeck.lite` | `com.jetoh.trackdeck.lite.debug` | TrackDeck Lite |
  | Pro | `com.jetoh.trackdeck.pro` | `com.jetoh.trackdeck.pro.debug` | TrackDeck Pro |
- **AC-5** Each edition has a **visually distinct launcher icon**. Both stay placeholders, for example the same play glyph in each edition's accent colour: amber `#FFB300` for Lite, violet `#A78BFA` for Pro.
- **AC-6** Code can tell which edition it's in at build time, through a typed constant such as `Edition.LITE` or `Edition.PRO`. There is no runtime switch, setting or licence check that could change the edition.
- **AC-7** Pro-only code has a defined home: `src/pro/` source sets, and Pro-only modules that only `pro` depends on. A build check fails if the Lite APK contains any class from a Pro-only package (`com.jetoh.trackdeck.pro.*`). This spec proves the check with a placeholder Pro-only class.

**Green bar covers both editions**
- **AC-8** `docker compose run --rm build` produces **both** debug APKs: `app/build/outputs/apk/lite/debug/app-lite-debug.apk` and `app/build/outputs/apk/pro/debug/app-pro-debug.apk`.
- **AC-9** `docker compose run --rm test` and `docker compose run --rm lint` cover both editions. Android Lint runs on both flavors. The no-INTERNET check (`verifyNoInternetPermission`) runs on all four variants (lite/pro × debug/release) and passes.
- **AC-10** The verification script (`scripts/verify-m0.sh`, renamed if the plan says so) passes. It checks both APKs for INTERNET and also proves the AC-7 check fails when Pro code leaks into Lite.

**Device**
- **AC-11** Both debug APKs install **side by side** on the Galaxy Tab A11, each opens to its own placeholder screen without crashing, and they show as two separate icons in the launcher.

**Docs**
- **AC-12** `CLAUDE.md`, `README.md` and the ADRs use the new names. CLAUDE.md gains a short **Editions** section: where Pro-only code goes, that Lite never contains Pro code, and that there are no runtime edition switches. README shows how to build and install each edition. ADR-0004 records the editions decision (separate apps, flavors, no in-app purchases).

## Edge cases & failure modes
- **Leftover old installs.** The tablet still has `com.onbeat.backingtracks.debug` installed from spec 000. After the rename it's a different app and won't be replaced. The device check removes it first (`adb uninstall com.onbeat.backingtracks.debug`), and the README notes this once.
- **Build time.** Building two editions doubles some of the work. Tasks that don't depend on the flavor, such as the JVM domain module, run only once. If the warm `build` grows past about 60 s, the plan should look at building one edition by default with an option for both. The green bar must still cover both before commits.
- **Pro-only modules can't leak through dependencies.** A Pro-only module must use `proImplementation`, never `implementation`, in `:app`. The AC-7 check catches mistakes.
- **IDs are permanent.** Once either edition is published, its application ID can never change. A web search on 2026-12-10 found no app called "TrackDeck" on Google Play or the App Store. ("TrackPal" was dropped because "TrackPal Lite" already exists on the App Store.) Before first publication, search inside both stores and check trademark registers (class 9).
- **Maker name.** The maker was "OnBeat" until 2026-12-10, when it changed to **Jetoh** because OnBeat is already a registered company on Companies House. Packages and IDs use `com.jetoh.*`.
- **Shared data.** The two editions can't see each other's data. Moving from Lite to Pro needs export and import. That is deliberately not in this spec (scope §9, question 8).

## Out of scope
- Any real Pro features. Spec 001 only creates the place where they'll live.
- Export and import between editions.
- Play Store listings, pricing, signing and release builds for publishing.
- Final branding: icon artwork, colours and fonts. The placeholders only need to be distinct.
- Renaming the repository folder (`backing-track-app`). It only affects local paths, and you can do it any time.

## Open questions
1. ~~**Pro's application ID**~~ **Resolved 2026-12-10:** `com.jetoh.trackdeck.pro`, matching `com.jetoh.trackdeck.lite`.
2. ~~**Build both by default?**~~ **Resolved 2026-12-10:** yes. `docker compose run --rm build` always builds both editions.
3. ~~**Accent colours**~~ **Resolved 2026-12-10:** Lite keeps amber `#FFB300`. Pro uses violet `#A78BFA`. Green and red are kept for playback status (playing and stopped) in both editions, so neither edition uses them as its accent.

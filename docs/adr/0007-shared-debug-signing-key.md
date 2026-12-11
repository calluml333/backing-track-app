# ADR-0007: A shared, committed debug signing key

- Status: Accepted (2026-12-11)
- Found in: [spec 002](../../specs/002-track-import/tasks.md), task T11

## Context
Android installs an update only if it is signed with the same key as the installed app. Debug builds are signed with a debug key that the Android Gradle Plugin creates in `~/.android/debug.keystore` if none exists. In our containers that folder isn't kept, so **every `docker compose run --rm build`, and every CI run, signed the APK with a new key.** A new build could only be installed by uninstalling the old one first, which erases the app's data: the whole library. Android Studio builds on the Mac used a third key.

That makes "the library survives an update" (NFR-6) untestable on a device, and makes every device check start from an empty library.

## Decision
- One debug keystore, `config/debug.keystore` (PKCS12, alias `androiddebugkey`, Android's standard debug password `android`, valid until 2056), is **committed**. `.gitignore` excludes it from the `*.keystore` rule.
- The `jetoh.android.application` convention plugin signs every debug build with it (`DebugSigning.kt`), in Docker, in CI and in Android Studio alike.
- `scripts/verify-guardrails.sh` checks that both debug APKs carry this key's certificate (SHA-256 `00e44df7…7b74f8`).

## Consequences
- Any debug build, local or a CI artifact, updates any other debug build in place, keeping its data.
- The key is public by design. It signs only debug builds (`.debug` application IDs), which can't be confused with releases. **Release signing is separate** and will be decided when the first release is prepared. Its key will never be committed.
- Debug builds installed before this change were signed with other keys. Uninstall them once.

# 008 – Area labels for pull requests

Status: **Implemented** (signed off 2026-12-10). Approved (2026-12-10). **Amendment A** (JDK guard rail, AC-7 to AC-9) approved 2026-12-10.
Requirements: Scope §6.2 (Docker and CI), §6.3 (repo layout), §7 (spec-driven workflow). Tooling only: no app behaviour changes.

## Summary
Every pull request already carries one `spec:*`, one `type:*` and one `edition:*` label (spec 001, AC-16). This spec adds a fourth, more granular group, **`area:*`**, which says *which parts of the codebase* a PR touches: for example `area:playback`, `area:ci` or `area:docs`.

The areas follow the repo layout one-to-one, so a label always means the same folders. A PR touching several parts gets several area labels.

It also corrects the token permissions in the README, which T12 of spec 001 got wrong.

**Amendment A (2026-12-10).** Android Studio's *Gradle JDK* setting wrote `gradle/gradle-daemon-jvm.properties` (`toolchainVersion=25`). Docker mounts the project folder, so every Docker build then downloaded an unpinned JDK 25 from foojay.io and ran on it, instead of the image's pinned JDK 21. The build still passed, so nothing noticed. This spec closes that hole, because it's the branch in flight.

## User stories
- As the developer, I want each PR labelled with the parts of the code it changes, so I can filter `main`'s history by module, for example "every change to playback".
- As the developer, I want area labels to match the folders exactly, so there's never a question of which label applies.
- As the developer, I want the README's token instructions to be right, so a fine-grained token can do everything the workflow needs.
- As the developer, I want every build, in Docker, CI and Android Studio, to fail rather than quietly download and use a different JDK, so the green bar always proves the pinned build (ADR-0002, ADR-0003).

## Acceptance criteria

**Area labels**
- **AC-1** `.github/labels.yml` defines one `area:*` label per part of the repo, each with a colour and description:

  | Label | Paths |
  |---|---|
  | `area:app` | `app/` |
  | `area:domain` | `core/domain/` |
  | `area:data` | `core/data/` |
  | `area:playback` | `core/playback/` |
  | `area:library` | `feature/library/` |
  | `area:sets` | `feature/sets/` |
  | `area:player` | `feature/player/` |
  | `area:build` | `build-logic/`, `gradle/`, `config/`, `scripts/`, root `*.gradle.kts`, `gradle.properties`, `gradlew`, `gradlew.bat`, `.editorconfig`, `.gitignore` |
  | `area:docker` | `docker/`, `docker-compose*.yml`, `.dockerignore`, `.devcontainer/` |
  | `area:ci` | `.github/` |
  | `area:docs` | `docs/`, `specs/`, `README.md`, `CLAUDE.md` |

  Every tracked file in the repo falls under at least one area. Checked on 2026-12-10 against `git ls-files`. `scripts/sync-labels.sh` creates the labels on GitHub.
- **AC-2** A PR gets **every** area label that matches its changed files, and **only** those. If a later push stops touching an area, its label is removed. They're applied **automatically** from the changed paths (Q1).
- **AC-3** The mapping from paths to areas is defined in **one place** in the repo, so adding a module means editing one file.
- **AC-4** A check proves the mapping is complete: it fails if a tracked file matches no area. This runs in CI, so a new top-level folder can't slip through unlabelled.

**Docs**
- **AC-5** The README's PR section lists the area labels and how they're applied. `CLAUDE.md` says to add an area (label and mapping) whenever a new module is added.
- **AC-6** The README's fine-grained token permissions are corrected:
  - **Contents:** read and write, for merging.
  - **Actions:** read and write, for rerunning jobs and deleting caches.
  - **Pull requests** and **Issues:** read and write.
  - **Commit statuses:** read.
  - **Administration:** off, added only for the rare repository-settings change.

**JDK guard rail (Amendment A)**
- **AC-7** `gradle.properties` sets `org.gradle.java.installations.auto-download=false`. Gradle never downloads a JDK, and fails with a clear message if a build asks for a JDK that isn't installed.
- **AC-8** `gradle/gradle-daemon-jvm.properties` is in `.gitignore`. `verify-guardrails.sh` proves the rule:
  - **Positive:** the file doesn't exist, and the build runs on the image's JDK (`./gradlew --version` reports `/opt/java/openjdk`).
  - **Negative:** with a temporary `toolchainVersion=25` file present, the build fails, and no JDK appears under `~/.gradle/jdks`.
- **AC-9** The README's Android Studio section says to set *Gradle JDK* to a JDK 21 directly, and not to accept daemon JVM criteria. ADR-0003 records the rule.

## Edge cases
- **A PR touching many areas**, for example a rename: it gets many labels. That's correct, not noise.
- **A new module or folder** with no area: AC-4 fails the check until it's mapped.
- **Areas that don't exist yet:** there are deliberately **no `api` or `network` labels**. The app has no network access (NFR-8) and no API module, and a `network` label would suggest one is allowed. A label is only added with the folder it describes.
- **Spec 001's PR is already merged.** It isn't relabelled.
- **Studio already set to daemon JVM criteria:** Studio's Gradle sync fails with the same "auto-provisioning is not enabled" message, until *Gradle JDK* is set to a JDK 21. That's intended: loud, not silent.
- **A JDK 25 that Studio already downloaded on the Mac** (in `~/.gradle/jdks` on the host) is left alone. Only the container's cache was affected, and it was cleaned on 2026-12-10.

## Out of scope
- Changing the existing `spec:*`, `type:*` and `edition:*` groups, or the rule of exactly one each.
- Labels for issues (there's no issue workflow yet).
- Renumbering the planned feature specs 002 to 007. This tooling spec takes the next free number, 008.

## Open questions
1. ~~**Applied automatically or by hand?**~~ **Resolved 2026-12-10: (a) automatically.**
   - **(a) Automatically (recommended).** A workflow uses `actions/labeler` (pinned by SHA) to set area labels from the changed paths on every push, adding and removing them. The mapping lives in `.github/labeler.yml` (AC-3).
     - **Cost:** that one job needs `pull-requests: write`, the first write permission in CI. It still uses only the `pull_request` trigger, so no secrets, and it's limited to PRs from this repository.
     - **Quirk:** labels it adds don't trigger other workflows. That's harmless, because area labels aren't gated.
   - **(b) By hand.** No write permission is needed, but you or I pick the labels on each PR, and they drift.
2. ~~**Should area labels be required by the `labels` check?**~~ **Resolved 2026-12-10: no.** Recommended: **no**. With (a) they're always right by construction, and gating them would add nothing. With (b), the check would need at least one, and its value would depend on choosing correctly.
3. ~~**Is the granularity right?**~~ **Resolved 2026-12-10: keep it as drafted.** One label per module, plus build, docker, ci and docs. For example, `area:build` could split into `build-logic` and `scripts`, or `area:docs` into `docs` and `specs`. Recommended: keep it as above, and split later if a group gets busy.

# 008 – Area labels: plan

Status: Approved (2026-12-10). The Amendment A section is a draft.
Spec: [spec.md](spec.md), approved 2026-12-10 (Q1 automatic, Q2 not required, Q3 granularity as drafted)

## Approach
1. **Labels:** add the 11 `area:*` labels to `.github/labels.yml`. The existing `scripts/sync-labels.sh` already reads that file, so it creates them on GitHub without changes.
2. **Mapping, in one place (AC-3):** `.github/labeler.yml` maps each area label to its path globs, in `actions/labeler`'s own format.
3. **Applying (AC-2):** a new workflow, `.github/workflows/pr-areas.yml`, runs `actions/labeler` v7.0.0 on every PR push. It uses `sync-labels: true`, so it removes labels for areas the PR no longer touches.
4. **Completeness (AC-4):** a new script, `scripts/verify-areas.sh`, fails if any tracked file matches no glob in `labeler.yml`. `verify-guardrails.sh` runs it, with a negative test, so it's covered by the existing required `guardrails` check.
5. **Docs (AC-5, AC-6):**
   - README: the area labels, and the corrected token permissions.
   - `CLAUDE.md`: add an area whenever you add a module.
   - ADR-0005: an update recording CI's first write permission.
   - ADR-0003: the labeler version.

No app code, Gradle or Docker changes.

## Files

| File | Change |
|---|---|
| `.github/labels.yml` | Add 11 `area:*` labels. All share one colour, `BFDADC` (grey-teal), so the group reads as one family and stays clear of the edition accents and the reserved green and red. |
| `.github/labeler.yml` | New. One entry per area, `changed-files` → `any-glob-to-any-file` with the globs from spec AC-1, for example `area:build` → `build-logic/**`, `gradle/**`, `config/**`, `scripts/**`, `*.gradle.kts`, `gradle.properties`, `gradlew`, `gradlew.bat`, `.editorconfig`, `.gitignore`. |
| `.github/workflows/pr-areas.yml` | New. See below. |
| `scripts/verify-areas.sh` | New. See below. |
| `scripts/verify-guardrails.sh` | Two new checks: "every file has an area" (positive), and "an unmapped file fails" (negative, with a temporary untracked-then-added file). |
| `README.md`, `CLAUDE.md`, ADR-0003, ADR-0005 | Docs, as above. |

## The `pr-areas.yml` workflow

```yaml
on:
  pull_request:
    branches: [main]
    types: [opened, synchronize, reopened]
permissions: {}                 # nothing at the top level
jobs:
  areas:
    runs-on: ubuntu-24.04
    timeout-minutes: 5
    permissions:
      contents: read
      pull-requests: write      # the only write permission in CI
    steps:
      - uses: actions/labeler@bf12e9b00b37c5c0ca2b87b79b2daf7891dbda13 # v7.0.0
        with:
          sync-labels: true
```

- **Trigger:** only `pull_request`, never `pull_request_target`. On a PR from a fork, GitHub gives the job a read-only token, so labelling fails safely rather than gaining write access. This repo has no fork contributors, so that's acceptable.
- **No checkout:** the labeler reads `.github/labeler.yml` through the API, and runs no code from the PR. That's why the write token is safe here.
- **Not a required check (Q2).** If it fails, the PR shows a red `areas` check, but merging isn't blocked. The ruleset is unchanged, so no Administration permission is needed.
- **Quirk:** label changes made with `GITHUB_TOKEN` don't trigger other workflows. The `labels` check ignores `area:*` labels, so nothing depends on this.

## `scripts/verify-areas.sh`
- It reads every glob from `.github/labeler.yml` with `awk`. The format is kept simple for this: one glob per line, single-quoted.
- It checks each path from `git ls-files` against the globs, using bash pattern matching (`[[ $path == $glob ]]`). Inside `[[ ]]`, `*` matches across `/`, so `docs/**` and `docs/*` both cover subfolders. The script treats them the same.
- It prints every unmapped file and exits 1, or prints the count and exits 0.
- It works on bash 3.2, with no associative arrays and no `grep -q` in pipes (CLAUDE.md gotchas). `shellcheck` is clean.
- It needs no Docker, so it also runs in seconds on the Mac.

## How each acceptance criterion is tested

| AC | Test |
|---|---|
| AC-1 Labels | `sync-labels.sh` runs. `gh label list` shows the 11 `area:*` labels with colour `BFDADC`. The table in the spec matches `labeler.yml`, checked by eye in review. |
| AC-2 Auto-apply and removal | On this spec's PR: (1) Opening it adds exactly `area:ci`, `area:build` and `area:docs`. (2) A throwaway commit adding `core/domain/AREA_PROBE.md` adds `area:domain`. (3) The next commit deletes it, and `area:domain` is removed. The PR's commit history keeps the two throwaway commits. |
| AC-3 One mapping file | Only `.github/labeler.yml` holds paths. `verify-areas.sh` reads the same file. |
| AC-4 Completeness | `verify-areas.sh` passes on the branch. The negative guard rail (a temporary `UNMAPPED_PROBE` file at the root) makes it fail. Both run in `guardrails` in CI. |
| AC-5, AC-6 Docs | Review. The token list matches what was proved on 2026-12-10: reads worked with Commit statuses read access. The PR's label changes and its merge will prove Pull requests, Issues and Contents write access. |

## Amendment A: JDK guard rail (AC-7 to AC-9)

| File | Change |
|---|---|
| `gradle.properties` | Add `org.gradle.java.installations.auto-download=false`, with a comment pointing to ADR-0003. Tested on 2026-12-10: with a `toolchainVersion=25` override present, `./gradlew help` fails with "Toolchain auto-provisioning is not enabled", and nothing is downloaded. |
| `.gitignore` | Add `gradle/gradle-daemon-jvm.properties`, with a comment saying Studio writes it. |
| `scripts/verify-guardrails.sh` | Positive check: no override file, and `./gradlew -q --version` shows `Daemon JVM: /opt/java/openjdk`. Negative check: write a temporary override, expect `build` to fail and `~/.gradle/jdks` to stay absent, then remove the override. The script's existing restore step removes it even on failure. |
| `README.md` | Android Studio section: set *Gradle JDK* to JDK 21, and decline daemon JVM criteria. |
| ADR-0003 | Policy: Gradle never provisions JDKs; the JDK comes only from the pinned image (ADR-0002), or from your Studio setting on the Mac. |

**Testing:** the guard-rail checks above run locally and in CI (`guardrails`).

## Risks

| Risk | Mitigation |
|---|---|
| A glob in `labeler.yml` uses syntax that bash matching doesn't treat the same way as the labeler's minimatch. | Only plain `dir/**`, `*.ext` and exact names are used. `verify-areas.sh` rejects any glob containing `{`, `[`, `!` or `?`, so the two can't quietly disagree. |
| First write permission in CI. | Scoped to one job with no checkout and no code from the PR, plus an action pinned by SHA. `permissions: {}` at the top level. Recorded in ADR-0005. |
| The labeler fails without anyone noticing. | Its check shows red on the PR. And AC-2's test proves it works on this PR. |
| The auto-download setting breaks someone's Studio sync. | Intended. The message names the cause, and the README says how to set the Gradle JDK. |
| Labels drift from the folders when modules are added. | AC-4 fails the required `guardrails` check, and `CLAUDE.md` says to add the area. |

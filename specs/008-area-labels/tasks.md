# 008 – Area labels: tasks

Status: Approved (2026-12-10). **Done** (2026-12-10).
Spec: [spec.md](spec.md) (with Amendment A) · Plan: [plan.md](plan.md)

**Rules for every task:**
- Work on `feature/008-area-labels`. Check the branch before committing, because Android Studio shares this folder and can switch it.
- Make one commit per task, starting with its ID (for example `008-T1: …`), only when green, and push it straight away.
- Green means `docker compose run --rm build`, `test` and `lint` pass. Also run `scripts/verify-guardrails.sh` for any task that touches build logic, a guard rail or a script.
- Merge only through the PR, after T7's sign-off and your approval.

T1 comes first, so every later task's green bar is proved on the pinned JDK.

## Tasks

- [x] **T1: JDK guard rail.**
  - `gradle.properties`: add `org.gradle.java.installations.auto-download=false`, with a comment pointing to ADR-0003.
  - `.gitignore`: add `gradle/gradle-daemon-jvm.properties`, with a comment saying Android Studio writes it.
  - `scripts/verify-guardrails.sh`:
    - add the override file to `PROBES`, so the script refuses to start if it exists and always removes it afterwards;
    - positive check: `./gradlew -q --version` shows `Daemon JVM: /opt/java/openjdk`;
    - negative check: with a temporary `toolchainVersion=25` override, `build` fails with "auto-provisioning is not enabled", and `~/.gradle/jdks` stays absent.
  - README, in the Android Studio part: set *Gradle JDK* to JDK 21, and decline daemon JVM criteria.
  - ADR-0003: Gradle never provisions JDKs.

  *Tests:* the two new guard-rail checks, then `verify-guardrails.sh` ALL PASSED, and `shellcheck` is clean.
  *Done when:* green, and both checks pass. *(AC-7, AC-8, AC-9)*
  *Result (2026-12-10):* green. `verify-guardrails.sh`: ALL PASSED, 33 checks in 3 min 32 s. The five new checks:
  - `008/AC-8`: the override file is ignored by git.
  - `008/AC-7`: Gradle's daemon runs on `/opt/java/openjdk`.
  - `008/AC-7`: nothing has ever been downloaded into `~/.gradle/jdks`.
  - `008/AC-7`: a `toolchainVersion=25` override fails `build` with "auto-provisioning is not enabled".
  - `008/AC-7`: still nothing in `~/.gradle/jdks` after the override.

  Also checked:
  - With the override present, the script refuses to start (exit 2) and explains how to fix Studio. `git status` doesn't list the file.
  - `shellcheck` 0.11.0 is clean. It ran from the official `koalaman/shellcheck:v0.11.0` image, the same version actionlint bundles.
  - **Change from the plan:** the "file must not exist" check is a start-up refusal with its own message, rather than a numbered check. If the file existed, every later check would run on the wrong JDK, so the script stops before any of them run.

- [x] **T2: Area labels and the mapping.**
  - `.github/labels.yml`: add the 11 `area:*` labels, colour `BFDADC`, each with a description.
  - New `.github/labeler.yml`: one entry per area, using `changed-files` → `any-glob-to-any-file`, with one single-quoted glob per line, as in the spec's AC-1 table.
  - Run `docker compose run --rm dev scripts/sync-labels.sh`. This is also the first write with your fine-grained token: it needs Issues write.

  *Tests:* `gh label list` shows the 11 labels in `BFDADC`; the `labeler.yml` globs match the spec's table, checked by eye.
  *Done when:* green, and the labels exist on GitHub. *(AC-1, AC-3)*
  *Result (2026-12-10):* green.
  - `sync-labels.sh` created the 11 `area:*` labels, all in `BFDADC`. This was the first write with your fine-grained token, and it proves Issues write access.
  - `.github/labeler.yml` has 11 areas and 26 globs, matching the spec's table. Ruby's YAML parser loads both files, and every labeler key has a label in `labels.yml`.
  - **Fixed on the way:** two label descriptions contained `: `, which isn't valid in plain YAML (`sync-labels.sh` reads the file with `awk`, so it didn't notice). They're reworded. The labeler keys are quoted (`'area:app':`) for safety.

- [x] **T3: Completeness check.**
  - New `scripts/verify-areas.sh`: read the globs from `labeler.yml` with `awk`, and reject any containing `{`, `[`, `!` or `?`. Match every `git ls-files` path against them with `[[ == ]]`. Exit 1 listing unmapped files, or exit 0 with the count. Bash 3.2 compatible.
  - `verify-guardrails.sh`:
    - positive check: `verify-areas.sh` passes;
    - negative check: a temporary root file `UNMAPPED_PROBE`, added with `git add -N` so it counts as tracked, makes it fail and is named in the output. It's added to `PROBES`, and the restore step resets the index.

  *Tests:* both checks; `verify-guardrails.sh` ALL PASSED; `shellcheck` is clean.
  *Done when:* green, and both checks pass. *(AC-4)*
  *Result (2026-12-10):* green. `verify-guardrails.sh`: ALL PASSED, 35 checks in 3 min 39 s, which includes build, test and lint.
  - `verify-areas.sh`, on macOS bash 3.2: all 96 tracked files have an area (26 globs).
  - The negative check: `UNMAPPED_PROBE` fails the check and is named in the output. The tree and index are restored.
  - **Change from the plan:** globs are converted to regexes instead of compared with `[[ == ]]`. In bash, `*` also matches `/`, so `*.gradle.kts` would have "covered" `foo/build.gradle.kts`, which the labeler (minimatch) doesn't label. Now `**` matches anything and `*` matches anything except `/`, the same as the labeler. Checked by hand: a root `sub-probe.gradle.kts` is covered, and `foo/build.gradle.kts` is reported as unmapped.
  - `shellcheck` is clean. One SC2016 is suppressed with a reason: the `$` in a sed pattern is a regex character, not an expansion.

- [x] **T4: Area labels workflow.**
  - New `.github/workflows/pr-areas.yml`, as in the plan:
    - top level `permissions: {}`;
    - one job, `areas`, with `contents: read` and `pull-requests: write`;
    - `actions/labeler@bf12e9b00b37c5c0ca2b87b79b2daf7891dbda13 # v7.0.0` with `sync-labels: true`;
    - no checkout, `pull_request` trigger only, and a 5-minute timeout.
  - ADR-0005: record the first write permission in CI and why it's safe.
  - ADR-0003: record the labeler version and SHA.

  *Tests:* `actionlint` is clean. The real run is proved in T6.
  *Done when:* green, and `actionlint` is clean. *(AC-2, partly)*
  *Result (2026-12-10):* green, and `actionlint` 1.7.12 is clean for all three workflows.
  - `pr-areas.yml` is as planned, plus a `concurrency` group per PR, so a quick second push cancels a stale labelling run.
  - ADR-0005 records the one write permission and why it's safe. ADR-0003 records `actions/labeler` v7.0.0 (`bf12e9b0…`), and the `koalaman/shellcheck:v0.11.0` image used since T1, which is pinned by tag only.
  - The real run is proved in T6.

- [x] **T5: Docs.**
  - README, PR section: the area group, how it's applied automatically, and that it isn't required.
  - README token list corrected:
    - Contents: read and write;
    - Actions: read and write;
    - Pull requests and Issues: read and write;
    - Commit statuses: read;
    - Administration: off, except for rare repository-settings changes.
  - `CLAUDE.md`: when you add a module or top-level folder, add its area to `labels.yml` and `labeler.yml`, and run `sync-labels.sh`. Also mention the JDK rule from T1.
  - `specs/README.md`: update spec 008's status.

  *Done when:* green, and the docs read correctly. *(AC-5, AC-6)*
  *Result (2026-12-10):* green.
  - **README:**
    - The token section is now a permissions table: Contents and Actions are read and write, and Administration is off except for rare settings changes. It also says to answer **n** to "Authenticate Git", as you did.
    - The PR section has an **Area labels** table: what they mean, that they're automatic and not required, where the mapping lives, the completeness check, and why there's no `api` or `network` label.
    - The checks table mentions the non-required `areas` workflow.
  - **`CLAUDE.md`:** a rule to give every new module or top-level folder an area, and a gotcha about the JDK and daemon JVM criteria.
  - **`specs/README.md`:** spec 008's status updated.

- [x] **T6: Open the PR and prove the labels.**
  1. Open the PR from `feature/008-area-labels` into `main` with the template. Add `spec:008`, `type:build` and `edition:shared`.
  2. **Expect:** `areas` adds exactly `area:ci`, `area:build` and `area:docs`, and all five required checks are green.
  3. Push a throwaway commit that adds `core/domain/AREA_PROBE.md`. **Expect:** `area:domain` is added.
  4. Push a commit that deletes it. **Expect:** `area:domain` is removed, and everything is green again.

  The PR's history keeps the two throwaway commits. If the labeler can't read `labeler.yml` without a checkout, fix it with a read-only `actions/checkout` (`persist-credentials: false`), and record that in the Result line and ADR-0005.
  *Done when:* steps 2 to 4 are seen on the PR. *(AC-2, AC-4)*
  *Result (2026-12-10):* done, on PR [#2](https://github.com/calluml333/trackdeck/pull/2).
  1. **Opened** with `spec:008`, `type:build` and `edition:shared`. `areas` added exactly `area:build`, `area:ci` and `area:docs` in 7 s. The labeler read `labeler.yml` **without a checkout**, as planned.
  2. **Probe added** (`8a013ab`, `core/domain/AREA_PROBE.md`): `area:domain` was added.
  3. **Probe removed** (`f63ff3b`): `area:domain` was removed. All five required checks are green, plus `areas`.

     | Check | Time |
     |---|---|
     | `build` | 1 min 31 s |
     | `test` | 1 min 34 s |
     | `lint` | 1 min 59 s |
     | `guardrails` | 3 min 23 s |
     | `labels` | 3 s |

  - **Broke on the way, and fixed** (you approved the fix on 2026-12-10):
    - **What happened:** the first run's `lint` failed on a Maven Central 429. It had started cold, because **GitHub scopes caches to a branch**: a PR can restore only its own caches and `main`'s, never another PR's. On `main`, the post-merge run of PR #1 had also lost `build` and `lint` to 429s. So `main` was red for those two checks, and had only the `test` and `guardrails` caches.
    - **Fix:** in `prepare-build`, a job with no cache now falls back to the **`guardrails` cache** first (it holds every job's dependencies), then to `build`'s (`0ed10be`). ADR-0005 now explains branch scoping.
    - **Reruns:** I reran `main`'s failed jobs. `main` is green, and has all four caches.
    - **Observed:** `actions/cache` searches the current branch for every fallback key before it looks at `main`. So on PR #2, `lint` restored the PR's own `build` cache, not `main`'s `guardrails` cache. The new fallback helps a brand-new PR, which is the case that broke.
  - **Process note:** combining `git rm` with a `bash -c` script in one command was stopped by a safety check, so the probe was removed in a separate command. Nothing was lost.

- [x] **T7: Sign-off and merge.**
  Fill in the acceptance checklist, set the spec to Implemented, push, and wait for green checks. Merge the PR **only with your approval**. The merge also proves your token's Contents write access.
  *Done when:* every AC is met, you sign off, and the PR is merged.
  *Result (2026-12-10):* you signed off spec 008 and approved the merge. PR #2 is merged into `main` with a merge commit, once all five checks were green. The merge also proves your fine-grained token's Contents write access (AC-6).

---

## Acceptance checklist

| AC | Covered by | Met |
|---|---|---|
| AC-1 Area labels defined | T2 | ✅ 11 `area:*` labels in `BFDADC` on GitHub, matching `labels.yml` |
| AC-2 Applied and removed automatically | T4, T6 | ✅ PR #2: three areas set on open, `area:domain` added and then removed |
| AC-3 One mapping file | T2, T3 | ✅ Only `.github/labeler.yml`, which `verify-areas.sh` reads too |
| AC-4 Completeness check | T3, T6 | ✅ Locally (macOS bash 3.2) and in CI through `guardrails`; an unmapped file fails it |
| AC-5 Docs: areas | T5 | ✅ README area table; `CLAUDE.md` rule for new modules |
| AC-6 Docs: token permissions | T5, T7 | ✅ Corrected table. With the fine-grained token: reads, label creation (Issues write) and PR labels were proved. Contents write is proved by the merge |
| AC-7 No JDK auto-download | T1 | ✅ A JDK 25 override fails the build and downloads nothing (guard rail, local and CI) |
| AC-8 Override ignored and guarded | T1 | ✅ Ignored by git; the guard-rail script refuses to start while it exists |
| AC-9 Docs: Studio JDK | T1 | ✅ README Studio note; ADR-0003 rule; `CLAUDE.md` gotcha |

# ADR-0005: CI on GitHub Actions and a reusable dev container

- Status: Accepted (2026-12-10, spec 001 signed off)
- Date: 2026-12-10
- Spec: [001 – TrackDeck Editions](../../specs/001-trackdeck-editions/spec.md), Amendment A (AC-13 to AC-20)

## Context
Until now, the green bar (build, test, lint) and the guard-rail script only ran on one Mac, by hand. You asked for every merge into `main` to go through a labelled pull request with automatic checks. You also asked for a reusable development environment, rather than installing tools such as the GitHub CLI on the Mac.

[ADR-0002](0002-docker-build-amd64.md) already makes Docker the source of truth for builds, so CI and the dev environment should build on that image rather than define their own.

## Options considered
1. **CI with Gradle installed directly on the runner** (for example `setup-java` and the Gradle action). It's faster to start, but it's a second build environment that can drift from Docker. Rejected.
2. **CI running the same `docker compose` services as the Mac.** One definition of the build environment. Runners are x86, so the `linux/amd64` image runs natively there. **Chosen.**
3. **Dev tools installed on the Mac** (for example `brew install gh`). It's quick, but not reproducible and not reusable on another machine. Rejected in favour of a dev container.

## Decision

### One Dockerfile, two stages
- `build` is the image for `build`, `test`, `lint` and `shell`, and for CI. It only contains what the build needs.
- `dev` is `FROM build` plus `gh` and `adb` (platform-tools), each pinned by version and SHA-256 (ADR-0003).
- The `builder` user's UID/GID are build arguments taken from `HOST_UID`/`HOST_GID` (default 1000), so files written to the bind-mounted repo belong to the caller on Linux runners too.

### Dev container
- `docker-compose.yml` sets `name: trackdeck`, so volume names (`trackdeck_gh-config`, `trackdeck_adb-keys`, …) don't depend on the folder the repo is cloned into.
- The compose `dev` service (image `jetoh/android-dev:local`) mounts the repo, the Gradle and SDK cache volumes, and a `gh-config` volume for the GitHub sign-in.
- `.devcontainer/devcontainer.json` points at that compose service and defines nothing of its own, so VS Code, the `devcontainer` CLI and Codespaces get exactly the same environment.
- Android Studio stays on the host: it doesn't support containers properly.
- USB can't reach containers on macOS, so `adb` in the container connects over Wi-Fi. An `adb-keys` volume keeps adb's key pair, so a device is paired once rather than once per container.

### CI
- `.github/workflows/pr-checks.yml` runs on PRs into `main` and on pushes to `main`. It has four parallel jobs: `build`, `test`, `lint` (each `docker compose run --rm <service>`) and `guardrails` (`scripts/verify-guardrails.sh`). Runner: `ubuntu-24.04`.
- `.github/workflows/pr-labels.yml` holds the `labels` job. It requires exactly one `spec:*`, one `type:*` and one `edition:*` label, and re-runs whenever labels change. It's a separate workflow, so a label change doesn't re-run or cancel the build.
- Shared job setup lives in a local composite action, `.github/actions/prepare-build`:
  - **The image** is built with Buildx and the GitHub Actions cache.
  - **Gradle and the SDK** are cached through `docker-compose.ci.yml`, which swaps the named volumes for runner folders that `actions/cache` can save. **Each job keeps its own cache** (`gradle-sdk-<job>-<hash>`). When it has none yet, it falls back to the `guardrails` cache, which holds everything because `guardrails` runs build, test and lint, and then to `build`'s. GitHub scopes caches to a branch: a PR can restore only its own caches and `main`'s, never another PR's. So `main`'s caches are what new PRs start from (spec 008, T6). An earlier design, where only `build` saved one shared cache, left out the test and lint dependencies (`assembleDebug` never resolves them). The other jobs then downloaded them on every run, and a `429 Too Many Requests` from Maven Central failed `test` (T15a). The cost is four caches of roughly 1–1.5 GB each, within GitHub's 10 GB per repository. Only the `build` job writes the Docker image cache.
- **Artifacts:** a green `build` uploads both debug APKs (kept 14 days). Every failing job uploads its reports (kept 7 days).
- **Security:**
  - top-level `permissions: contents: read`;
  - no secrets, and only the `pull_request` trigger, never `pull_request_target`;
  - checkout without persisted credentials;
  - label names passed through an environment variable, never inlined into scripts;
  - every action pinned to a full commit SHA;
  - per-job timeouts, and superseded runs cancelled.
- **The one write permission** *(added 2026-12-10, spec 008)*: `.github/workflows/pr-areas.yml` has `permissions: {}` at the top level, and its single `areas` job has `contents: read` and `pull-requests: write`. That job runs `actions/labeler`, pinned by SHA, to set the `area:*` labels.
  - It's acceptable because the job checks out and runs nothing from the PR: the labeler reads `.github/labeler.yml` through the API.
  - It still uses only the `pull_request` trigger. On a PR from a fork, GitHub gives it a read-only token, so it fails rather than gaining write access.
  - It isn't a required check, so a labeler outage never blocks a merge.

### Labels and branch protection
- The labels are defined in `.github/labels.yml` and created with `scripts/sync-labels.sh` in the dev container. There's one `spec:NNN` label per spec folder.
- `area:*` labels *(spec 008)* map one-to-one to the repo layout, in `.github/labeler.yml`. They're applied automatically and aren't required. `scripts/verify-areas.sh`, run by the `guardrails` check, fails if a tracked file has no area.
- `main` is protected by a repository ruleset: PRs only, all five checks required, the branch must be up to date, and no force-pushes or deletion. It's applied only with your approval.

## Consequences
- What passes on the Mac passes in CI, and the reverse, because both use the same compose services and image.
- A new machine needs only Docker and a one-time `gh auth login`.
- The first CI run, or a run after a version change, is slow because the caches are cold. Later runs restore the image and dependencies from cache.
- The `gh` token is stored as a file in a Docker volume, not in macOS Keychain. Use a fine-grained token limited to this repository.
- Every PR runs the guard-rail script. It's the slowest check, but it proves the guard rails still bite.
- After a change to the cache key (a version or a `*.gradle.kts` file), the four jobs download dependencies at the same time, and Maven Central can answer `429 Too Many Requests`. Rerun the failed job: it starts from the `build` job's cache and needs far fewer downloads. Warm runs download nothing.

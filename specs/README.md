# Specs

There is one folder per feature: `specs/NNN-feature-name/`. Each feature moves through three documents, and each needs sign-off before the next one starts:

```
spec.md   → what & why      (no implementation detail)
plan.md   → how             (modules, data, interfaces, tests, risks)
tasks.md  → ordered steps   (small, verifiable, each names its tests)
```

Every spec traces to requirement IDs in [`docs/PROJECT_SCOPE.md`](../docs/PROJECT_SCOPE.md) §3–4.

## Planned features (TrackDeck Lite v1)

Pro features get their own specs after Lite v1 ships (scope §3.2).

| # | Feature | Requirements | Status |
|---|---|---|---|
| 000 | project-setup | M0, Docker, NFR-4, NFR-8 | Implemented; M0 signed off and merged 2026-12-09 |
| 001 | trackdeck-editions | Rename to TrackDeck; Lite/Pro flavors (§1 Editions, §6.4) | Implemented (2026-12-10), merged in PR #1. Includes Amendment A (PR checks, dev container) |
| 002 | track-import | LIB-1 to LIB-4, LIB-7 | Implemented (2026-12-11), merged in PR #3. Also added ADR-0007 (shared debug signing key) |
| 003 | track-metadata | LIB-5, LIB-6 | Implemented (signed off 2026-12-11) |
| 004 | playback-service | PLAY-2 to PLAY-5, LIVE-1 to LIVE-5, NFR-1 | Implemented (signed off 2026-12-11) |
| 005 | sets | SET-1, SET-2, SET-4 to SET-8, PLAY-3 (Next and Previous) | In progress: plan approved; tasks drafted, awaiting approval. Replacing a flagged track's file (003 Q5) is a later spec (005 Q6) |
| 006 | grid-ordering | SET-3, PLAY-1, PLAY-7, PLAY-8 | Not started. Also: deleting several tracks at once (003 Q4); mark active and cued tiles with more than a fill colour, because Yellow tiles are close to Lite's accent (003 Q6) |
| 007 | stage-mode-settings | PLAY-6, SETT-1, SETT-2, NFR-5, NFR-7 | Not started |

Tooling specs take the next free number.

| # | Feature | Requirements | Status |
|---|---|---|---|
| 008 | area-labels | §6.2, §6.3, §7 (tooling) | Implemented (2026-12-10), merged in PR #2. Includes Amendment A (JDK guard rail) |

---

## Template: `spec.md`

```markdown
# NNN – Feature Name

Status: Draft | Approved | Implemented
Requirements: LIB-1, LIB-2, ...

## Summary
One paragraph: what this feature does and why it matters on stage.

## User stories
- As a performer, I want …, so that …

## Acceptance criteria
- **AC-1** (LIB-1) Given …, when …, then …
- **AC-2** …

## Edge cases & failure modes
- What happens if … (file missing, storage full, call comes in mid-song, etc.)

## Out of scope
- …

## Open questions
- …
```

## Template: `plan.md`

```markdown
# NNN – Plan

## Approach
## Modules & files touched
## Data model / migration changes
## Public interfaces (Kotlin signatures)
## Test strategy (map each AC to a test)
## Risks & mitigations
## ADRs raised
```

## Template: `tasks.md`

```markdown
# NNN – Tasks

- [ ] T1: … (tests: …) (covers AC-1)
- [ ] T2: …
```

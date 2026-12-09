# Specs

There is one folder per feature: `specs/NNN-feature-name/`. Each feature moves through three documents, and each needs sign-off before the next one starts:

```
spec.md   → what & why      (no implementation detail)
plan.md   → how             (modules, data, interfaces, tests, risks)
tasks.md  → ordered steps   (small, verifiable, each names its tests)
```

Every spec traces to requirement IDs in [`docs/PROJECT_SCOPE.md`](../docs/PROJECT_SCOPE.md) §3–4.

## Planned features

| # | Feature | Requirements | Status |
|---|---|---|---|
| 000 | project-setup | M0, Docker, NFR-4, NFR-8 | In progress: T1–T15 done; T16 (on-device check) and T17 (sign-off) remain |
| 001 | track-import | LIB-1 to LIB-4, LIB-7 | Not started |
| 002 | track-metadata | LIB-5, LIB-6 | Not started |
| 003 | playback-service | PLAY-2 to PLAY-5, LIVE-1 to LIVE-5, NFR-1 | Not started |
| 004 | sets | SET-1, SET-2, SET-4 to SET-8 | Not started |
| 005 | grid-ordering | SET-3, PLAY-1, PLAY-7, PLAY-8 | Not started |
| 006 | stage-mode-settings | PLAY-6, SETT-1, NFR-5, NFR-7 | Not started |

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

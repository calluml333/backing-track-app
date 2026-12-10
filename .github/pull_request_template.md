<!-- Every PR into main needs exactly one spec:*, one type:* and one edition:* label. The labels check fails otherwise. -->

## Spec
<!-- Link the spec, for example specs/001-trackdeck-editions/spec.md -->
Spec:

## What this PR does
<!-- One or two sentences. -->

## Acceptance criteria covered
<!-- For example AC-3, AC-4. Say which are only partly covered. -->
-

## Tasks
<!-- For example T7, T8 from the spec's tasks.md -->
-

## Checklist
- [ ] Labels set: one `spec:*`, one `type:*`, one `edition:*`
- [ ] `docker compose run --rm build`, `test` and `lint` pass locally
- [ ] `scripts/verify-guardrails.sh` passes, if build logic, Docker or guard rails changed
- [ ] The spec's `tasks.md` has a Result line for each task in this PR
- [ ] No `INTERNET` permission, analytics or other network access added (NFR-8)

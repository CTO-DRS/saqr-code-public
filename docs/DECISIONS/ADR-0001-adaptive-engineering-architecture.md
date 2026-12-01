# ADR-0001: Adaptive Engineering Architecture as the engineering standard

- Status: Accepted
- Date: 2026-12-01

## Context · السياق

The owner adopted the "Adaptive Engineering Architecture" skill document for all of his projects. Saqr Code already follows most of its rules (thin Compose UI over pure-Kotlin logic, one feature per release, a test class per feature, CI verification, bilingual docs), but two practices were only informal: recording impactful decisions, and an explicit gate before creating new files or components.

## Decision · القرار

The skill's working cycle is the standard for every change: scope, inspect before touching anything, record a baseline, diagnose, plan, implement in small reviewable batches, verify each batch, and check the delivery checklist before calling work done. Impactful decisions are recorded here as ADRs. The contribution gates (feature ownership, shared components, new-element questions, stop-and-ask list) live in `CONTRIBUTING.md` at the repo root.

## Consequences · النتائج

- Batches stay small and CI-verified; nothing lands on main unverified.
- No dependency, library-version, storage-key, branding, or paid-infrastructure change without the owner.
- Existing structure is kept and improved incrementally; no wholesale restructure for style's sake.
- This ADR log grows only when a decision is worth recording.

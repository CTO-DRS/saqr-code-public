# Contributing · قواعد التطوير

Saqr Code follows the Adaptive Engineering Architecture standard (ADR-0001). This file is the short version contributors and automation apply on every change.

هذه القواعد المختصرة المطبقة على كل تغيير، وفق معيار الهندسة التكيفية المعتمد في [ADR-0001](docs/DECISIONS/ADR-0001-adaptive-engineering-architecture.md).

## Before you touch code

1. Read the request fully; separate analysis from execution.
2. Inspect before changing: the package that owns the behavior, its tests, its storage keys, its public surface. Never claim to have inspected what was not accessible.
3. Record the baseline: which tests pass, which failures pre-date the change, and which behaviors must not change.

## Ownership and structure

- A feature owns its screens, components, dialogs, settings, logic, and tests. Feature code stays in its package (`features/<name>/`, with shared engines in `core/`, `services/`, `data/` — see [ARCHITECTURE.md](ARCHITECTURE.md) at the repo root).
- A component moves to shared UI (`designsystem/components` for generic pieces, `shared/components` for app-specific ones) only when two or more features actually use it, and it stays neutral about feature logic.
- Feature settings live inside the feature's context; a general settings page links to them without owning them.
- Deciding logic (policies, codecs, parsers) is pure Kotlin with no Android types so it unit-tests on the JVM.
- No circular dependencies between packages; fix the structural cause, not the import.

## New-element gate

Before creating a file, component, or service, answer:

1. What is its single responsibility?
2. Which package owns it?
3. Does an existing element already do this?
4. Is it feature-private or genuinely shared?
5. Does it need its own layer, or can it stay simpler?
6. How will it be tested?
7. Does it add a dependency or complexity without a clear need?

## Existing-project guardrails

- Never delete a feature, screen, setting, route, or integration.
- Never rename storage keys or change data schemas without a safe, tested, reversible migration.
- Never change libraries or versions, branding, pricing, or authentication without the owner's explicit approval.
- Never add a paid service or costly infrastructure without presenting cost and alternatives first.
- Keep the user's unrelated changes intact.

## Per-batch verification gate

1. Code formatted and static-checked.
2. Affected unit tests pass; add a test class per new feature (`V0NNN*`).
3. Full suite and debug APK green on public-mirror CI (ADR-0002).
4. Diff reviewed for unintended changes; behavior-to-preserve re-checked.
5. If a check cannot run, say why; never substitute an assumption for a result.

## Definition of done

- Requirements verified, no functionality removed without approval, regressions fixed, available checks green (or documented why not), changes reviewable, docs updated to match reality: CHANGELOG entry (EN+AR), ROADMAP line, ARCHITECTURE when structure moved, and an ADR when a decision is worth recording.

## Stop and ask first

Deleting potentially-used data or files · storage schema or key changes · dependency or version changes · publishing, paid services, or authentication changes · irreversible migrations · behavior changes outside the request.

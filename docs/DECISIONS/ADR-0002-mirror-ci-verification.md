# ADR-0002: Public-mirror CI is the verification gate for main

- Status: Accepted (in force since v0.1.71)
- Date: 2026-12-01

## Context · السياق

Local Android builds are not viable in the development environment, and the private repo has a $0 Actions budget with no card. The public mirror `saqr-code-public` runs the full unit-test suite and builds the debug APK on the candidate branch `v0.1.25-widget`.

## Decision · القرار

Every Kotlin or resource change is pushed first as a candidate on the mirror's `v0.1.25-widget` branch. Only when that CI run is green does the same commit land on the mirror's main and the private main, followed by the debug-APK release. Docs-only changes may go straight to both mains. Old tags and releases are never deleted, and `versionCode` only rises.

## Consequences · النتائج

- Unverified Kotlin never reaches main; a failed candidate is fixed on the branch and re-run.
- Releases are debug-signed CI prereleases, clearly labelled, with the install link verified (HTTP 206) before announcement.
- Revisit if a funded private-CI budget or a local build machine appears.

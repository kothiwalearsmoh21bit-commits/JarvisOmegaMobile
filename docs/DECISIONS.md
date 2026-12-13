# Architecture Decision Log

## D-001 — Preserve history, develop on a clean branch
Decision: create a new development line while preserving main, source archive and historical PRs.
Reason: a fresh start should not destroy recoverable work.

## D-002 — Mobile and host are separate products
Decision: JARVIS Ω Mobile remains an Android client; JARVIS Ω Host remains a separately governed desktop/local runtime.
Reason: avoid misleading feature claims and keep heavy inference/orchestration outside the phone.

## D-003 — Owner authority and default-deny actions
Decision: model output is never authorization; privileged actions require typed allowlists and explicit owner approval.
Reason: least privilege and predictable behavior.

## D-004 — Evidence-based completion
Decision: track SPECIFIED, IMPLEMENTED, UNIT-TESTED, CI-VERIFIED, DEVICE-VERIFIED and RELEASED separately.
Reason: prevent roadmap or mock UI from being mistaken for working features.

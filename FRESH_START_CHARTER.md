# JARVIS Ω Mobile — Fresh Start v1

## Purpose
A clean, independently reviewable development line for the Android companion endpoint of JARVIS Ω. This branch does not replace or delete the historical main branch, original recovery archive, recovered v0.16.0 source, or open draft PR #5.

## Product boundaries
- This repository builds the Android mobile client only.
- The JARVIS Ω desktop/host runtime is a separate product and repository boundary.
- Mobile-to-host pairing is not considered implemented until protocol, cryptographic identity, replay protection, revocation, transport security, and device tests pass.
- The Android app must remain useful as a limited standalone client when no host is paired.

## Design principles
1. Owner authority: every privileged action has a clearly presented purpose, scope, and explicit approval.
2. Default deny: no arbitrary shell, code execution, background surveillance, privilege escalation, or hidden automation.
3. Local-first: prefer on-device storage and trusted local host routing; external providers are optional and must be clearly disclosed.
4. Privacy: minimize collection, encrypt sensitive local data, redact diagnostics, and provide deletion/export controls.
5. Reliable actions: never report an action as successful merely because an intent or request was dispatched; verify observable completion where possible.
6. Modular delivery: each capability is separately testable, permissioned, documented, and removable.
7. Evidence-led releases: planned, implemented, tested, device-verified, and released are distinct statuses.

## Fresh-start release gates
- F0 — Repository baseline: reproducible Android build, dependency/license inventory, CI, static checks, tests.
- F1 — Secure app shell: navigation, lifecycle, permission rationale, privacy controls, no credentials or secrets in logs.
- F2 — Chat client: provider abstraction, cancellation, bounded errors, explicit data-disclosure UI, encrypted local history.
- F3 — Voice and media: user-initiated microphone/camera, lifecycle-safe capture, explicit upload confirmation.
- F4 — Owner-controlled actions: typed allowlisted actions, confirmation per execution, sequential dispatch, failure handling and observable result verification.
- F5 — Host pairing design and implementation: reviewed threat model, authenticated pairing, key rotation/revocation, replay protection, TLS, fail-closed policy and instrumentation/device tests.
- F6 — Host integration: local-first JARVIS host routing, connection health, offline behavior and protocol compatibility tests.
- F7 — Release qualification: automated CI, dependency/SBOM and license review, privacy/security review, signed release build, physical-device acceptance and rollback plan.

## Engineering rules
- Do not add broad Android permissions without a documented user-facing requirement.
- Do not store provider credentials in plaintext or embed secrets in source/build configuration.
- Do not use cleartext network transport.
- Treat provider/model output, deep links, downloaded content, and imported files as untrusted input.
- Keep network calls bounded by timeouts, response-size limits and cancellation.
- Keep action schemas typed and allowlisted; validate all arguments before dispatch.
- Add regression tests for every security or reliability fix.
- No feature is marked complete on the basis of a screen, stub, prompt, interface, or design document.
- No automatic merging or production signing from an unreviewed branch.

## Evidence labels
- SPECIFIED: described in approved documentation.
- IMPLEMENTED: code exists.
- UNIT-TESTED: automated test passes.
- CI-VERIFIED: clean workflow run on the exact commit.
- DEVICE-VERIFIED: tested on a physical Android device with recorded evidence.
- RELEASED: signed artifact, provenance, release notes and rollback path exist.

## Initial baseline state
This branch is created from the source-recovery review branch so the recovered code remains accessible for comparison. The next work is a measured re-baselining: build from this branch, inspect CI and tests, audit dependencies and permissions, then replace or retain components only with evidence. This commit does not claim that any release gate is complete.

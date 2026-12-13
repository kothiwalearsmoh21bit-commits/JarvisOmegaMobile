# JARVIS Ω — Prioritized implementation backlog
Research basis: docs/research/GITHUB_AI_ECOSYSTEM_AUDIT_2026-12-13.md

This backlog is a proposal for phased implementation. Entries marked NOT IMPLEMENTED are research findings and acceptance criteria, not a statement that code exists.

## P0 — Recover the real source and establish reproducibility
- [ ] Decode .source parts using SHA256SUMS.
- [ ] Inspect archive paths, symlinks, file types and size limits before extraction.
- [ ] Restore ordinary source files in a dedicated branch and preserve the original encoded archive.
- [ ] Apply the existing CI hotfixes to canonical source or fix the source so CI requires no transformations.
- [ ] Make CI build only committed source.
- [ ] Add unit, instrumentation, dependency, license and secret scans.
- [ ] Publish debug artifacts separately from signed release artifacts.

Acceptance: identical source tree hash used locally and in CI; no temporary Kotlin/Maven source mutation; clean build from checkout.

## P0 — Gemini provider correctness (no unverified model pin)
- [ ] Recover and inspect the exact Gemini request implementation.
- [ ] Add a typed ProviderAdapter interface with model capability metadata.
- [ ] Query the official Google model list for the configured API key/project and cache the result.
- [ ] Allow explicit model selection; never silently choose a model not returned by model discovery.
- [ ] Validate endpoint construction and supported generateContent methods.
- [ ] Parse provider status into auth, permission, model-not-found, invalid-request, quota, rate-limit, server, TLS and timeout categories.
- [ ] Display redacted diagnostics with request ID, endpoint host, model ID and safe provider message; never log key or full authorization headers.
- [ ] Add contract tests for URL construction, request JSON, response parsing and error mapping.
- [ ] Add bounded timeout and retry with exponential backoff+jitter only for transient errors.
- [ ] Add optional secondary provider fallback; make fallback visible and user-configurable.
- [ ] Do not hard-code a guessed Gemini model ID. Model availability/free-tier status is account/project specific and must be verified with Google's live API.

Acceptance: test fixture suite passes; actual user project reports available model IDs; successful test generation is verified; 404 is differentiated from quota/auth/invalid request.

## P1 — secure mobile-host pairing
- [ ] Design protocol: one-time pairing code, host identity verification, device key, short-lived session, replay protection, revocation, TLS.
- [ ] Define versioned REST/WebSocket contract and compatibility negotiation.
- [ ] Keep model provider credentials on host by default.
- [ ] Add device inventory and revoke-session control.

## P1 — memory v1
- [ ] Separate transcript, episodic log, durable owner-approved facts and skills.
- [ ] Record provenance, confidence, observed_at, created_at, retention and visibility per memory.
- [ ] Add inspect/edit/delete/export and migration tests.
- [ ] Keep current encrypted storage; benchmark retrieval before vector/graph dependencies.

## P1 — agent runtime and governance
- [ ] Implement plan/authorize/execute/observe/evaluate/checkpoint states.
- [ ] Support cancel/pause/resume/replay.
- [ ] Declare risk and capability requirements per tool.
- [ ] Enforce deny-by-default in code outside the LLM.
- [ ] Apply per-task budgets and scoped context for subagents.
- [ ] Produce signed or hash-chained tool receipts.
- [ ] Test policy bypasses and prompt-injection scenarios.

## P2 — skill learning and improvement
- [ ] Skill draft generation from experience.
- [ ] Versioned manifests with declared capabilities.
- [ ] Static analysis and sandboxed test fixtures.
- [ ] Owner approval to promote skill into active registry.
- [ ] Rollback to known-good version and immutable audit trail.

## P2 — Android capability adapters
- [ ] Voice pipeline with interruption/barge-in and audio focus handling.
- [ ] Speech-to-text and TTS adapters with offline options.
- [ ] App launch/browser/notifications only through narrowly scoped APIs.
- [ ] Just-in-time runtime permission UX; never request broad permissions on first launch.
- [ ] Confirm before messaging, calling, posting, deleting or other external side effects.
- [ ] Battery-aware background schedule and Android process-death recovery.

## P3 — release quality
- [ ] Realme XT installation/upgrade/uninstall acceptance.
- [ ] Network loss/reconnect and host unavailable tests.
- [ ] Battery and memory profiling.
- [ ] Release signing, SBOM, dependency/license notices.
- [ ] Reproducible artifact hash and signed release notes.

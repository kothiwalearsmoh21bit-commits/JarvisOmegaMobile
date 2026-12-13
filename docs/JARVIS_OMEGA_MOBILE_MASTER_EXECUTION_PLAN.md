# JARVIS Ω Mobile — Master Product & Execution Plan

**Status:** Planning baseline / audit required before feature implementation  
**Target repository:** `kothiwalearsmoh21bit-commits/JarvisOmegaMobile`  
**Working branch:** `development/augma-informed-v0.17`  
**Protected baseline:** `main` (never merge without owner approval)  
**Target handset:** Realme XT, Android 11 (reported; verify exact build/device facts)  
**Product relationship:** Mobile client and trusted device endpoint for JARVIS Ω; not a separate intelligence silo.

> This document is the mobile programme's execution authority. It reconciles prior project vision and architecture documents but does not claim that proposed capabilities are implemented. Repository evidence, test evidence and device evidence determine status.

---

## 1. Product definition

Build a dependable, voice-first, multimodal personal assistant experience on Android that feels continuous and useful while remaining honest about Android restrictions, network availability, model limitations and permissions.

The phone is:
- the primary owner-facing conversational interface;
- a permissioned sensor and action endpoint (microphone, camera, notifications and supported Android intents);
- a local cache and offline-capable client for bounded functions;
- a secure client of the trusted JARVIS host when that host is available.

The trusted host / desktop runtime is the preferred home for:
- long-running missions and scheduling;
- durable cross-device memory and project knowledge;
- model routing and local inference where hardware permits;
- research, coding, browser/computer workflows and specialist tools;
- audit, evidence, recovery and controlled software development.

The wider CELESTIA Ω ecosystem remains a later integration target. It must not be conflated with the mobile app or implemented as fake entity/agent screens.

### North-star interaction

The owner can speak or type naturally, interrupt the assistant, attach an image/document, ask it to research or work on a project, see what it knows and what it is doing, and authorize bounded actions. Work persists across app restarts and, where configured, continues through the trusted host. Every material action has a visible status and verifiable result.

### Explicit non-goals

- No claim of sentience, perfect general intelligence or fictional-level omniscience.
- No covert microphone/camera/screen capture or hidden monitoring.
- No unrestricted Android control, lock-screen bypass, credential scraping or permission-dialog bypass.
- No generic shell or filesystem access from model output.
- No automatic financial, external-facing, destructive or irreversible actions.
- No self-granted permissions, self-approval or silent changes to governance.
- No mandatory paid API, hosted backend or subscription.
- No silent cloud fallback or hidden transmission of private data.
- No fake memory, simulated telemetry, fabricated background activity or unverified capability claims.
- No automatic deployment of model-generated source changes.

---

## 2. Product layers and responsibility boundaries

| Layer | Responsibility | Canonical home |
|---|---|---|
| Android experience | Chat, voice controls, camera/document intake, notifications, status, approvals | Android app |
| Mobile device adapter | Runtime permission state, Android intents, supported sensors, device capability reporting | Android app |
| Trusted connection | Pairing, device identity, TLS identity, signed requests, revocation | Mobile + host |
| Conversation gateway | Sessions, streaming, cancellation, provider abstraction, context assembly | Host-first; bounded offline/mobile mode |
| Intelligence runtime | Model routing, reasoning, planning, specialist pipelines | Trusted host |
| Memory and knowledge | Working/episodic/semantic/procedural memory, provenance, retention, inspect/correct/delete | Host canonical store; explicit sync/cache policy |
| Mission runtime | Durable tasks, dependencies, checkpoints, recovery, budgets | Trusted host |
| Tool runtime | Typed, scoped tool execution; single execution rail | Trusted host; Android exposes narrow device capabilities |
| Governance | Identity, authority, risk, policy, approvals, emergency stop | Host policy with mobile confirmation UI |
| Evidence and observability | Audit events, action evidence, capability proof, real health/resource status | Host; mobile renders verified state |
| Self-development | Research, proposal, sandbox, tests, review, approval, rollback | Development environment / trusted host |
| CELESTIA integration | Future specialist entities and shared coordination | Later, versioned integration |

No model may call Android or desktop APIs directly. It proposes typed intents; deterministic policy checks scope and authority; a capability adapter executes; observed results are verified and recorded.

---

## 3. Confirmed constraints and decisions to preserve

1. Android target is Realme XT / Android 11 as reported; verify exact device/build before qualification.
2. Preserve user data, credentials, existing app installations and original APKs. No casual uninstall, data wipe or signing-key replacement.
3. Keep `main` protected. Work on the development branch; use reviewable commits and a draft PR. Never merge without explicit owner approval.
4. No destructive Git operations or history rewrites.
5. Local-first and free/open-source by default. External APIs are optional, visible and owner-configured. No silent fallback.
6. Gemini Free Tier may remain an optional provider; it is not the architecture's only intelligence path. Never request or expose the owner's API key.
7. Owner authority is ultimate. Initial authority posture remains supervised; consequential, external, financial, privacy-sensitive, destructive and irreversible actions require explicit approval bound to the exact action.
8. Self-improvement may research, propose, test and measure; it cannot alter authority, policy, approval requirements or audit evidence without explicit owner approval.
9. Android stock-platform limits are real. Use official APIs, visible user grants, foreground work only where permitted, WorkManager for deferrable work, and desktop host for long-running cognition. Never promise unrestricted background execution.
10. Existing project architecture decisions for desktop JARVIS/CELESTIA (including local model strategy, Tailscale/WireGuard, zero-cost default, and staged physical-world expansion) remain authoritative for that programme. Mobile must integrate through stable contracts rather than duplicating those systems.

---

## 4. Evidence and status vocabulary

Every capability and milestone must use one of these statuses, scoped to an exact behavior and environment:

- `UNKNOWN`: not inspected or evidence unavailable.
- `PLANNED`: documented intention only.
- `SOURCE_PRESENT`: relevant source exists; runtime behavior not established.
- `UNIT_TESTED`: isolated tests passed.
- `INTEGRATION_TESTED`: connected components passed.
- `DEMONSTRATED`: bounded end-to-end behavior observed.
- `DEVICE_QUALIFIED`: demonstrated on the declared handset/Android build.
- `RELEASE_QUALIFIED`: security, reliability, upgrade, signing and release gates passed.
- `BLOCKED`, `FAILED`, `DEPRECATED`: explicit non-success states.

A class, permission, UI label, prompt, README, mock, successful HTTP response or passing static contract test is not proof of end-to-end capability.

Every claim must answer:
- What exact behavior is claimed?
- Which source version/build and environment?
- What test was performed and by whom?
- What was observed, not merely expected?
- What failed, was skipped or remains unknown?
- Where is the evidence retained?

UI states such as READY, BRAIN SYNCED and KEY SECURED must be computed from real subsystem health and clearly scoped. Never infer host pairing from provider connectivity, encryption from a label, or memory sync from a local UI state.

---

## 5. Baseline audit — mandatory before feature work

### 5.1 Repository and provenance
- Record repository URL, default branch, active branch, HEAD SHA, PRs, CI runs and working-tree state.
- Inventory every tracked file, source module, build script, dependency lock, workflow, test and generated artifact.
- Identify the actual Android module and exact package/version/minSdk/targetSdk.
- Trace the current source-to-APK relationship; distinguish recovered source, archive, decompiled code and current buildable source.
- Record original archive/APK hashes and signing identity where available.
- Inspect Git history and all relevant open PRs; do not duplicate or overwrite in-flight work.

### 5.2 Android source audit
Inspect and map:
- Manifest, exported components, permissions, backup/data-extraction rules, network security config.
- Activity/navigation/UI state and lifecycle.
- Chat repository/provider clients, streaming, tool-call parsing and cancellation.
- API-key vault and cryptographic implementation.
- Chat/session persistence, database schema, migrations and retention.
- Voice capture/STT/TTS state machines and lifecycle.
- Camera/document attachment and image processing.
- Notification, foreground-service, WorkManager, alarm and reboot behavior.
- Accessibility/default-assistant/overlay components, if any, and their exact policy and runtime constraints.
- Device actions, intent allowlists and result verification.
- Error handling, retries, rate limits, offline behavior and diagnostics.
- Logging/redaction, backup, export and deletion.
- Tests and actual CI coverage.

### 5.3 Trusted host audit
Inspect:
- Pairing code generation, expiry, challenge, P-256 proof-of-possession and owner approval.
- Token lifecycle, storage, revocation and scopes.
- TLS certificate provisioning and mobile pinning.
- Request authentication, timestamp window, nonce replay protection, body integrity and rate limiting.
- Host binding/firewall exposure and safe defaults.
- Authenticated chat/task/memory APIs (do not assume they exist).
- Model gateway and actual local inference health.
- Durable mission, memory, audit and recovery behavior.

### 5.4 Device qualification baseline
On the actual Realme XT, capture:
- Model/build fingerprint, Android release/API, security patch, app version and signing cert.
- Install/upgrade behavior and app data preservation.
- Permission prompts and actual granted state.
- Network/provider tests and offline behavior.
- Voice capture, interruption, TTS, camera and attachment behavior.
- Process death, force-stop, Doze, battery saver, reboot and OEM battery restrictions.
- Storage use, battery/thermal behavior and crash logs.
No device result may be inferred from emulator or CI success.

**Audit output:** a source-linked capability matrix, data-flow diagram, trust-boundary diagram, permission matrix, dependency inventory, threat model, test inventory, issue/risk register and exact baseline hashes. No feature expansion until this baseline is reconciled.

---

## 6. Target architecture contracts

### 6.1 Identity and secure connection
- Android Keystore P-256 device key; private key non-exportable where platform support permits.
- One-time short-lived pairing code, challenge-response and explicit owner approval.
- TLS with certificate/public-key pinning and pin rotation/recovery procedure.
- Per-device random credentials stored hashed on host and protected on device.
- Signed requests include protocol version, device ID, timestamp, unique nonce, method/path, body digest and signature.
- Reject stale timestamps, duplicate nonces, revoked devices, invalid signatures, wrong body hashes and out-of-scope operations.
- Pairing, revocation and recovery are inspectable and auditable.
- Never expose the host to public networks by default. Prefer private overlay connectivity such as the approved Tailscale/WireGuard approach.

### 6.2 Conversation
- Provider-neutral interface; Gemini is an optional adapter, not a hardwired system identity.
- Streaming response, cancellation, timeout, bounded retries and clear typed errors.
- Preserve multi-tool-call responses without overwriting calls.
- Separate model text from typed tool proposals and observations.
- Context assembled from current turn, authorized memory and active mission only.
- No secrets in prompts, URLs, logs or crash reports.
- Clear offline state and explicit user choice before using any remote provider.

### 6.3 Memory
- Separate conversation history, approved semantic facts, episodic events, procedural workflows and mission state.
- Every durable memory has owner/source, timestamp, provenance, sensitivity, confidence rationale, retention and correction/deletion semantics.
- No credentials, secrets or sensitive data by default.
- Inspect, search, correct, export and delete.
- Retrieval evaluated against a fixed query set; no ungrounded memory injection.
- Encryption at rest, migration and backup/restore tests.
- Host is canonical for cross-device memory; mobile cache/sync is explicit and conflict-safe.

### 6.4 Voice and multimodal
- Push-to-talk first; visible microphone state; explicit stop/cancel and interruption.
- STT/TTS adapters with measured latency and clear provider/locality disclosures.
- Camera and document capture only after visible user action and permission.
- Image/document inputs are treated as untrusted content, not policy instructions.
- No always-on wake word until separate privacy, battery, Android role and device qualification.
- Video/continuous perception is later and opt-in.

### 6.5 Android device capabilities
- Prefer native APIs and explicit intents.
- Each capability has a manifest permission, runtime grant, API contract, supported OS range, risk tier, result verifier and user-visible status.
- Accessibility is optional, user-enabled and constrained; it is not a generic backdoor.
- No silent toggling of protected settings, no lock-screen bypass, no hidden capture.
- Report unsupported actions accurately.

### 6.6 Missions and tools
- One canonical ToolRuntime and policy gate.
- Typed input/output schemas; allowlisted tools and path scopes.
- Mission states: DRAFT, READY, RUNNING, WAITING_APPROVAL, PAUSED, BLOCKED, VERIFYING, COMPLETED, FAILED, CANCELLED, RECOVERY_REQUIRED.
- Durable checkpoints, idempotency keys, bounded retries, deadlines and budgets.
- Approval binds exact payload, destination, expiry and one-time nonce.
- Verify actual postconditions before marking a step complete.
- Emergency stop and safe pause available.

### 6.7 Truthful UI and observability
- Every status badge maps to a named health check and timestamp.
- Distinguish local provider readiness, host connectivity, pairing, memory persistence and synchronization.
- Show stale/unavailable/unknown states honestly.
- Action timeline records proposal, policy, approval, execution, observation and verification.
- No fake activity feed or simulated resource metrics.

---

## 7. Ordered execution roadmap and gates

### Phase 0 — Freeze scope and establish baseline
**Work:** repository provenance, source-to-APK mapping, module inventory, data-flow, permissions, threat model, CI and device baseline.  
**Exit:** reproducible source/build path identified; current capabilities classified; no critical unknown hidden behind UI claims.  
**Do not:** add new features or rewrite architecture.

### Phase 1 — Stabilize the Android foundation
**Work:** lifecycle correctness, state handling, typed errors, network timeouts, cancellation, rate-limit behavior, safe retries, logging redaction, manifest/backup review, dependency and build reproducibility.  
**Exit:** deterministic unit/integration tests; malformed response, offline, timeout, 401/403/404/429 and cancellation cases handled; no secret leakage.

### Phase 2 — Establish secure host trust
**Work:** finish pairing client, certificate pinning, signed request protocol, replay protection, revocation, scopes, host firewall/bind defaults and recovery UX.  
**Exit:** real phone-to-host pairing and authenticated request test on private network; revoked/replayed/modified requests rejected.  
**Do not:** expose unauthenticated chat or arbitrary execution.

### Phase 3 — Conversation continuity and durable state
**Work:** local conversation store, schema/migrations, host session protocol, history sync, conflict policy, export/delete and restart recovery.  
**Exit:** conversation survives force-stop/restart; host reconnect resumes correct session; no duplicate/lost turns in tested failure cases.

### Phase 4 — Memory foundation
**Work:** owner-controlled memory types, provenance, retention, inspect/correct/delete/export, encryption, retrieval evaluation and explicit mobile/host sync.  
**Exit:** memory survives restart and host restart; retrieval returns source-linked facts; deletion and backup/restore tests pass.

### Phase 5 — Voice-first interaction
**Work:** robust push-to-talk, STT, TTS, streaming speech, interruption/barge-in, playback cancellation, permission and lifecycle handling.  
**Exit:** measured end-to-end voice turn on Realme XT; repeated turns, denied permissions, audio focus loss, network loss and app backgrounding handled.

### Phase 6 — Multimodal perception
**Work:** image/document intake, OCR/vision adapter, metadata/provenance, size limits and privacy controls.  
**Exit:** supported formats demonstrated on device; untrusted prompt-injection content cannot change policy; no silent upload.

### Phase 7 — Mission and tool orchestration
**Work:** typed mobile capability adapter, host mission API, task DAG, approvals, checkpoints, cancellation, idempotency and postcondition verification.  
**Exit:** bounded multi-step task demonstrated end-to-end; pause/restart/revoke/recovery tests pass; no unauthorized side effect.

### Phase 8 — Contextual awareness and notifications
**Work:** opt-in notification listener, selected Android events, app/device state and user-configured briefing schedule.  
**Exit:** each source is separately permissioned, visible, filterable and revocable; no hidden monitoring; notification data retention is controlled.

### Phase 9 — Local-first intelligence and model routing
**Work:** connect to trusted host Ollama/llama.cpp gateway; model capability registry; resource-aware routing; local speech/vision where feasible; explicit optional remote providers.  
**Exit:** measured latency/quality/resource matrix on actual host; no silent cloud fallback; host unavailable behavior is predictable.

### Phase 10 — Controlled autonomy and learning
**Work:** mission budgets, bounded retries, evidence ledger, outcome reflection, experiment registry, capability registry and owner-approved change proposals.  
**Exit:** system can complete a bounded mission, show evidence, explain limitations and propose an improvement without expanding authority.

### Phase 11 — Reliability and device qualification
**Work:** long-running soak tests, process death, Doze, reboot, storage pressure, network switching, thermal/battery, backup/restore, migration and security regression.  
**Exit:** repeatable Realme XT qualification report with exact build and logs.

### Phase 12 — Release and maintenance
**Work:** release signing/provenance, reproducible APK, SBOM/licenses, upgrade/rollback, crash reporting with redaction, backup and recovery docs.  
**Exit:** signed release artifact verified; clean install and upgrade tested; rollback and owner-data preservation demonstrated.

### Phase 13 — CELESTIA ecosystem integration
**Work:** versioned identity, memory-sharing and mission protocols; specialist entities only when their runtimes, isolation and evidence exist.  
**Exit:** authenticated, scoped cross-system task and memory exchange; no duplicate sources of truth.

### Phase 14 — Physical-world extension (separate programme)
**Work:** sensor/actuator gateways, simulator, hardware-in-loop, safety case, emergency stop and supervised trials.  
**Exit:** separate explicit owner decision and physical safety qualification. Digital qualification does not imply physical qualification.

---

## 8. Definition of done for every increment

1. One coherent problem and milestone identified.
2. Existing source and tests inspected before editing.
3. Exact files/interfaces and threat boundaries documented.
4. Smallest complete implementation made; no speculative feature padding.
5. Tests added for normal, invalid, adversarial and failure cases.
6. Relevant test commands actually run; logs/results retained.
7. Security, privacy, permission, resource and compatibility review performed.
8. Build artifact generated only from the recorded commit.
9. APK package/version/minSdk/targetSdk/signature/hash verified.
10. Device claims separated from CI/emulator claims.
11. Docs, roadmap and development log updated with exact evidence.
12. Draft PR contains reviewable diff; no merge without owner approval.

A test passing means only the tested behavior passed. Skipped tests remain skipped. Build success is not device qualification.

---

## 9. Initial work queue (dependency-ordered)

1. Reconcile this plan with current repository HEAD, PR #7, active CI and all existing roadmap/decision documents.
2. Produce a path-accurate source inventory and source-to-APK provenance report.
3. Complete Android data-flow and permission map.
4. Audit chat persistence and API-key vault; do not infer either from the encrypted agent archive.
5. Audit voice, camera and device action implementation end-to-end.
6. Audit trusted-host store/API and threat model; identify missing signed-request controls.
7. Create a capability evidence matrix with source links, tests, device status and unknowns.
8. Resolve architecture conflicts and record decisions before implementation.
9. Select the single highest-priority blocking defect and implement one tested increment.
10. Only after the baseline is stable, proceed through the ordered roadmap.

---

## 10. Required living project records

Keep these records current and cross-linked:
- `docs/JARVIS_OMEGA_MOBILE_MASTER_EXECUTION_PLAN.md` — this plan and milestone status.
- `docs/ARCHITECTURE.md` — actual architecture and data flows.
- `docs/CAPABILITY_EVIDENCE_MATRIX.md` — claims, source, tests, qualification and gaps.
- `docs/THREAT_MODEL.md` — assets, actors, trust boundaries, threats and mitigations.
- `docs/DECISION_REGISTER.md` — accepted/rejected decisions with rationale and owner approval.
- `docs/DEVELOPMENT_LOG.md` — chronological commits, commands, test outputs, artifacts and limitations.
- `docs/DEVICE_QUALIFICATION.md` — exact handset/build test results.
- `docs/RELEASE_PROVENANCE.md` — commit-to-build mapping, signing identity and hashes.

Do not create duplicate documents if equivalent current records already exist; reconcile and link them.

---

## 11. Immediate execution rule

The next action is a complete, path-accurate audit of the current repository and active PR/CI state against this plan. Do not start another isolated feature, rewrite the app, change the model provider, alter permissions, modify signing, or claim the plan is complete until the audit is recorded.

The owner has authorized autonomous routine project development. This permits bounded source, test and documentation work on the development branch. It does not authorize merging, public release, financial activity, external account changes, security-boundary weakening, destructive data operations or unrelated changes.

**Governing principle:** one coherent system, one source of truth per responsibility, evidence before claims, owner authority at every consequential boundary.

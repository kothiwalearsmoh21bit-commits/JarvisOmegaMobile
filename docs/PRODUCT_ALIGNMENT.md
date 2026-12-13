# JARVIS Ω Mobile — Product Alignment and Architecture Guardrails

**Status:** Architecture baseline / implementation gate  
**Target:** Android companion for the owner's JARVIS Ω system  
**Current app baseline inspected:** v0.16.0, package `com.brahma.omega`, versionCode 17  
**Target handset:** Realme XT  
**Principle:** The phone is a secure window and control surface into JARVIS Ω—not a second, disconnected chatbot and not an unrestricted autonomous agent.

## 1. Product north star

JARVIS Ω is intended to become a personal, developmental, general-purpose intelligence inspired by the MCU JARVIS concept. It should grow through experience, persistent memory, learning, research, and owner-directed self-improvement. The mobile app must support that long-term system rather than define its architecture around a single chat-provider API.

JARVIS Ω and CELESTIA Ω are separate projects/families. This repository is for the JARVIS Ω mobile companion; CELESTIA-specific architecture or milestones must not be silently imported as if they were JARVIS implementation decisions.

## 2. Evidence-based baseline assessment

The v0.16.0 APK was inspected at the packaged DEX/string level. This is a useful feature inventory, not a substitute for a full source-code audit or live device test.

Observed implementation indicators:
- Native Android application using Kotlin/Jetpack Compose.
- Chat UI and voice input controller.
- Encrypted local chat-history store.
- Configurable Gemini and OpenRouter provider paths, including model and API-key settings.
- Image attachment/camera flow with explicit image-consent state.
- An Evolution Lab with behavior candidates, plans, proposals, evaluation, and activation-confirmation concepts.
- Encrypted stores for behavior/evolution and agent-harness data.
- Owner-authority and immutable safety-rule language embedded in the application.

Important limitations of the evidence:
- DEX strings do not prove every screen or flow works at runtime.
- No successful install/first-launch test on the Realme XT has been recorded here.
- No verified live connection to the JARVIS Ω desktop/backend was established.
- The inspected network endpoints show direct Gemini and OpenRouter request paths. A local JARVIS backend connection, authenticated device pairing, and local-model routing have not yet been verified.
- A green CI build proves compilation and APK packaging checks, not product completeness.

## 3. Alignment verdict

**Current fit: promising prototype, not yet the closest complete expression of the JARVIS Ω vision.**

The strongest aligned parts are the native mobile shell, encrypted conversation history, voice/image interaction, and the early proposal/evaluation/owner-confirmation concepts in Evolution Lab.

The largest architectural mismatch is that the visible chat implementation is provider-centric (Gemini/OpenRouter) rather than demonstrably JARVIS-core-centric. A mobile app that mainly sends prompts directly to hosted providers risks becoming a generic chatbot with an Evolution-themed screen. JARVIS Ω must remain the intelligence and authority boundary; model providers are replaceable adapters.

## 4. Required target architecture

### 4.1 Mobile client
The Android app owns:
- Secure device pairing and session management.
- Chat, voice, image capture/attachment, notifications, and responsive mobile UX.
- A live view of JARVIS status, current tasks, research, memory activity, and approval requests.
- Explicit user intent and approval interactions.
- A small, encrypted local cache for offline continuity—not the authoritative long-term brain.

The mobile app must not hold unrestricted host credentials, shell access, or direct authority to modify the JARVIS source tree.

### 4.2 JARVIS Ω core / trusted host
The trusted JARVIS host remains authoritative for:
- Agent identity, orchestration, policy, task execution, and long-running work.
- Persistent memory and provenance.
- Model selection and routing (local Ollama/llama.cpp first where available; external providers optional and explicitly configured).
- Tool permissions, audit logs, budgets, and approval enforcement.
- Proposal generation, tests, rollback planning, and owner-authorized promotion of self-improvements.

The phone must not become a dependency for core operation. JARVIS should continue running when the phone is offline.

### 4.3 Secure transport
Use a private authenticated channel between paired mobile device and trusted JARVIS host (for example, the already-selected Tailscale/WireGuard network boundary where configured). Require:
- Explicit pairing initiated/approved by the owner.
- Short-lived, revocable device credentials; never embed a shared permanent secret in the APK.
- TLS even over private transport.
- Server-side authorization for every privileged action.
- Replay-resistant requests, rate limits, session expiry, and audit events.
- Clear disconnected/untrusted/permission-denied states; no silent fallback to a public endpoint.

Do not expose the host API directly to the public internet as a shortcut.

## 5. Non-negotiable governance

1. **Owner authority:** The owner is the final authority for external access, tool permissions, source changes, activation, and promotion.
2. **Deny by default:** New tools, device capabilities, network destinations, and automation permissions start disabled.
3. **Proposal before mutation:** The system may research, propose, design, and test changes in an isolated workspace. It must not silently modify or promote its own production source.
4. **Human confirmation:** Destructive, external, financial, account, device-control, or source-modifying actions require explicit approval at the point of action.
5. **Auditability:** Record task origin, model/provider, tool, permission decision, result, and relevant cost/latency metadata without leaking secrets.
6. **Privacy:** Encrypt local sensitive data; minimize retention; provide explicit export and deletion controls.
7. **Honest status:** Distinguish simulated, queued, running, completed, failed, and approval-required states.

## 6. Provider and cost policy

- Local inference through the trusted JARVIS host is the preferred default.
- Gemini/OpenRouter or other hosted services are optional adapters, never hard dependencies.
- Provider API keys should preferably remain on the trusted host, not be copied into the phone app.
- If a direct provider mode remains for bootstrap/testing, label it clearly as a fallback, require explicit opt-in, display the selected provider, and disclose that data leaves the device.
- No mandatory subscription, paid API, or cloud account may be required for core mobile-to-host operation.
- Do not claim a request is free when provider cost is unknown.

## 7. Mobile capability roadmap and acceptance gates

### Gate M0 — Recoverable, reproducible Android project
- Restore the complete source tree as normal version-controlled files; keep the compressed archive only as a checksum-verified backup if needed.
- Document build instructions, SDK/JDK/Gradle versions, package ID, versioning, and dependency licenses.
- CI builds APKs from the tracked source tree, not an opaque archive-only path.
- Add unit tests and static checks; retain APK checksum and build provenance.

**Exit:** A clean checkout builds the same installable APK in CI.

### Gate M1 — Realme XT installation and baseline UX
- Install on the target handset and record Android version, ABI, available storage, launch result, and crash logs.
- Verify first-run, navigation, keyboard/IME, screen sizing, camera/gallery permission denial and grant paths, microphone denial and grant paths, and encrypted-history persistence.
- Verify no sensitive permission is requested before the related feature is invoked.

**Exit:** Owner confirms stable install, launch, and core mobile interaction on the Realme XT.

### Gate M2 — Secure JARVIS host pairing
- Add an explicit Pair with JARVIS flow, QR/manual pairing code, server identity display, revocation, and session expiry.
- Add authenticated health/status endpoint and capability discovery.
- Test wrong host, invalid certificate, expired token, revoked device, replay, offline host, and network transition cases.

**Exit:** Phone can securely connect to the owner's JARVIS host and cannot perform privileged actions without server-side authorization.

### Gate M3 — One continuous JARVIS conversation
- Route chat through the JARVIS core API, not directly to a provider by default.
- Stream responses, cancel requests, preserve conversation identity, and expose source/provider metadata when useful.
- Local model is preferred; optional remote providers are routed by host policy.
- Persist canonical conversation state in the host memory system; mobile cache is encrypted and reconcilable.

**Exit:** A conversation started on mobile can continue from another JARVIS client without losing authoritative context.

### Gate M4 — Developmental intelligence dashboard
- Show memory updates, learning notes, research jobs, task queue, agent state, and experiment results.
- Separate observations, hypotheses, proposals, and verified facts.
- Show evidence/provenance and confidence; do not present generated claims as completed learning.

**Exit:** The owner can inspect what JARVIS learned, why it believes it, and what remains unverified.

### Gate M5 — Approval and controlled self-improvement
- Display proposed changes with diff, rationale, risk, tests, affected files, rollback plan, and required permissions.
- Provide approve/reject/revoke controls bound to exact proposal versions.
- Execute tests in isolation; promotion requires a fresh owner approval.
- Keep immutable audit records for proposal, approval, test, promotion, and rollback.

**Exit:** No self-modification or privilege escalation can be promoted without explicit owner authorization.

### Gate M6 — Reliable mobile companion
- Push notifications for approval requests and important task state changes, with privacy-preserving lock-screen content.
- Voice interaction and image sharing through the same JARVIS policy boundary.
- Offline queue only for safe, non-privileged intents; show queued status and require confirmation before executing sensitive work.
- Battery, data usage, accessibility, and background execution are measured on the actual handset.

**Exit:** The phone is a reliable companion, while JARVIS core remains independently operational.

## 8. Immediate next work

1. Recover the archive into ordinary tracked source files and inspect the complete source, Gradle configuration, manifests, dependency graph, tests, and permissions.
2. Produce a source-level architecture/security audit against this document.
3. Keep the current Gemini/OpenRouter direct mode as a clearly labeled temporary adapter; do not remove working behavior before the JARVIS host API is implemented and tested.
4. Define a small versioned JARVIS mobile API contract (pairing, health, capabilities, chat streaming, task status, approvals, audit references).
5. Implement M1 and M2 before broadening the Evolution Lab or adding autonomous device actions.

## 9. Release discipline

- Every release must identify source commit, build workflow, artifact checksum, package/version, minimum Android version, and tested device matrix.
- A successful CI build is not a device QA pass.
- Do not call a debug APK a production release.
- Do not advertise unimplemented backend pairing, local inference, persistent host memory, or autonomous capabilities.
- Keep source, tests, architecture docs, and build workflow in the same repository and release lineage.

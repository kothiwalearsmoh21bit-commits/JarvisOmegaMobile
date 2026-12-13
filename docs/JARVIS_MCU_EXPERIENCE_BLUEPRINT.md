# JARVIS Ω — MCU-Inspired Experience Blueprint

Status: product and engineering target; not a claim that these capabilities are implemented.
Target: evolve JARVIS Ω Mobile into the most convincing practical personal-assistant experience achievable on the existing Android phone + trusted-host architecture.

## Product principle

JARVIS should feel like a continuous, composed assistant rather than a chat screen. The phone is the always-available personal interface; the trusted host is the intelligence, memory, orchestration and execution centre. The assistant may be proactive, but it is never self-authorizing.

The MCU reference is an experience benchmark only. Do not copy protected dialogue, character likeness, logos, film assets, or imply affiliation with Marvel.

## The experience to build

### 1. Presence and conversation
- A persistent assistant home surface with a calm, responsive visual state: idle, listening, thinking, speaking, acting, waiting for approval, offline, and error.
- Push-to-talk first; optional wake-word mode only after explicit opt-in, visible microphone state, local processing where feasible, and a clear stop control.
- Natural turn-taking: interrupt speech, stop speech, resume a response, and preserve conversational context.
- Spoken responses with selectable voice, speaking rate, concise/expanded modes, and captions.
- Never pretend to be listening or speaking when the microphone/TTS service is not active.

### 2. Context and memory
- User-controlled memory with inspect, correct, export, pause, and delete workflows.
- Separate short-term conversation context from durable facts, preferences, projects, and task state.
- Every durable memory has provenance, timestamp, confidence, and a reason it was retained.
- Context is retrieved only when relevant; sensitive data is excluded by default and never inferred into memory.
- Show a compact "what I used" explanation for consequential recommendations.

### 3. Situational awareness
- A daily briefing assembled from explicitly connected sources: calendar, reminders, tasks, device state, and user-selected feeds.
- Show source freshness, last sync, permission state, and unavailable-source warnings.
- Notifications are opt-in, rate-limited, quiet-hours aware, and explain why they were triggered.
- No ambient surveillance, hidden screen scraping, microphone recording, or indiscriminate contact/message ingestion.

### 4. Multimodal understanding
- User-initiated camera/image input with preview and a clear destination disclosure before upload.
- Document and screenshot understanding with citations to the source item/page where possible.
- Optional speech transcription and audio summaries with a visible recording indicator.
- Future host-side vision should use bounded inputs and explicit retention settings.
- Never claim visual access to the live environment unless a supported sensor stream is actively enabled.

### 5. Tool orchestration
- A typed capability registry, not arbitrary shell access.
- Each capability declares input schema, required scopes, risk tier, data touched, reversibility, timeout, and audit event.
- Read-only low-risk actions may run within an owner-configured policy; external, destructive, financial, messaging, device-control, and code-changing actions require fresh approval.
- Approval binds to an exact action digest and expires; changing parameters invalidates approval.
- Every action has a preview, progress state, result, and audit record. Cancellation and rollback are first-class where possible.
- Model output is untrusted input. Validate all arguments and enforce policy outside the model.

### 6. Intelligence and planning
- Host-side model router prioritizes local Ollama/llama.cpp models and clearly labels any hosted-model use.
- No silent cloud fallback. The owner chooses whether a task may leave the device/host.
- Planner decomposes goals into inspectable steps, reports uncertainty, asks only for missing critical input, and checkpoints long-running work.
- Research results preserve source URLs, timestamps, quotations, and uncertainty.
- Learning/self-improvement is proposal-based: evaluate, explain, test in a sandbox, request owner approval, then apply with backup and rollback. No autonomous production self-modification.

### 7. Multi-device and resilience
- Pair devices using one-time codes, device-held private keys, host owner approval, TLS identity verification, and revocation.
- Signed requests use short timestamp windows and single-use nonces to prevent replay.
- Host unavailable: retain local UI and local-only features; show offline state. Never imply remote actions succeeded.
- Network changes, expired credentials, pin mismatch, revoked device, and partial task failure have explicit recovery paths.

## MCU-inspired interaction language

Use a restrained, original visual language: dark neutral surfaces, subtle cyan/amber status accents, precise typography, compact telemetry, and motion that communicates state. Avoid noisy sci-fi decoration and fake metrics.

The home screen should answer at a glance:
1. Is JARVIS available?
2. Is it connected to the trusted host?
3. What is it currently doing?
4. What needs the owner's attention?
5. What can I say or ask now?

A conversation should remain the primary interaction, but not the only one. The home surface should also expose briefings, active tasks, approvals, memory controls, and connection health.

## Delivery sequence and acceptance gates

### Gate A — Trusted connection
- Android Keystore P-256 key generation; private key never exported.
- Host certificate identity displayed and pinned with hostname/validity checks.
- Pairing uses the existing one-time-code + owner-approval protocol.
- Every authenticated request is signed; server verifies token, signature, timestamp, method, path, body hash, and nonce.
- Revocation and replay tests pass. Any identity or signature failure fails closed.

### Gate B — Real assistant presence
- Replace the chat-only landing screen with the assistant home surface and explicit state machine.
- Push-to-talk, interrupt/stop, captions, and TTS state are testable on the target Realme XT.
- Accessibility, battery use, microphone privacy, and offline states are tested.
- No decorative telemetry may be presented as real device/host measurements.

### Gate C — Host intelligence
- Authenticated capability/status endpoint and host-routed chat.
- Local model discovery and routing; explicit hosted-model consent per task/policy.
- Streaming, cancellation, bounded timeouts, and visible task status.
- No arbitrary code execution or broad host access.

### Gate D — Memory and briefings
- Inspectable memory store with provenance and lifecycle controls.
- Daily briefing from explicitly connected, permission-scoped sources.
- Notifications are opt-in and explainable.
- Export/delete/pause controls are verified.

### Gate E — Controlled action system
- Typed tools, per-device scopes, risk evaluation, action-digest approvals, audit log, and rollback strategy.
- Start with safe read-only and reversible actions; expand only after threat-model review.
- Deny-by-default tests cover malformed inputs, prompt injection, replay, revoked devices, and privilege escalation.

### Gate F — Reliability and release
- Realme XT acceptance suite: Android 11+, thermal/battery, network transitions, audio routing, permissions, accessibility, and upgrade/recovery.
- Threat model and privacy review; reproducible build and dependency inventory.
- Production signing, update channel, provenance, backup/restore, and rollback.
- No production release based only on CI or emulator tests.

## Non-goals and hard boundaries

- No fictional omniscience, guaranteed correctness, or unrestricted access.
- No hidden monitoring, stealth recording, bypassing Android permission controls, or covert data collection.
- No autonomous purchases, money movement, sending messages, public posting, deleting user data, changing security settings, or modifying production code without explicit approval.
- No mandatory paid API. Hosted inference is optional and disclosed.
- No pretending that the phone alone can run large models beyond its actual hardware limits.

## Current implementation truth

At the time this blueprint was added, the mobile app still uses direct Gemini/OpenRouter provider calls. The host module has initial one-time pairing, owner approval, P-256 proof-of-possession, a device registry, and revocation. The Android pairing client, TLS pinning, signed authenticated requests, host-routed chat, durable host memory, proactive briefings, and typed host tool runtime are not yet implemented. The blueprint is a target and acceptance plan, not a status report.

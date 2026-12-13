# JARVIS Ω — GitHub AI ecosystem research and architecture decision record
Research snapshot: 13 December 2026

## Executive decision
Do not replace JARVIS Ω with one upstream assistant. Keep JARVIS as the product and governance identity; adopt proven patterns as bounded components. Target a local-first, owner-governed personal intelligence system with a trusted host core and thin Android companion.

## Repository evidence snapshot
Live GitHub repository metadata retrieved on 13 December 2026. Stars are popularity signals, not quality or security evidence.

| Project | Stars | Language | License | Useful pattern | Decision |
|---|---:|---|---|---|---|
| openclaw/openclaw | 396,100 | TypeScript | MIT | Trusted gateway, channels, companion nodes, provider adapters | Study control plane and node protocol; do not inherit unsafe host-tool defaults |
| NousResearch/hermes-agent | 271,513 | Python | MIT (README) | Experience-to-skill learning loop, session recall, scheduler, subagents | Adopt skill lifecycle and learning concepts behind approval |
| bytedance/deer-flow | 86,412 | Python | MIT | Long-horizon research, subagents, sandboxes, memory, skills | Adopt task graph, isolated execution and checkpoint/replay |
| mem0ai/mem0 | 70,435 | Python | Apache-2.0 | Persistent memory layer | Evaluate extraction/retrieval; require provenance and owner controls |
| HKUDS/nanobot | 50,736 | Python | MIT | Lightweight personal agent runtime | Reference minimal modular agent loop |
| langchain-ai/langgraph | 46,271 | Python | MIT | Stateful resilient graph execution | Adopt explicit state/checkpoint patterns where justified |
| getzep/graphiti | 33,522 | Python | Apache-2.0 | Temporal knowledge graph | Evaluate later for time-aware memory |
| zeroclaw-labs/zeroclaw | 33,760 | Rust | MIT OR Apache-2.0 | Swappable runtime, provider fallback, supervised autonomy, tool receipts | Strong host-runtime reference; benchmark Windows hardware |
| nearai/ironclaw | 12,723 | Rust | MIT OR Apache-2.0 | WASM capability sandbox, secret boundary, prompt-injection defenses, endpoint allowlist | Strong security reference |
| moltis-org/moltis | 3,003 | Rust | MIT | Single-binary agent server, sandbox, providers, voice, memory, MCP | Packaging/server reference |
| sannabotdev/sannabotapp | 61 | TypeScript/Kotlin | Not confirmed | Voice-first Android, accessibility actions, background subagents | Mobile reference only; inspect permissions first |
| judejulius/jarvis | 32 | Kotlin | GPL-3.0 | Android voice control, offline speech, cloud/local models | Study interaction; legal review before code reuse |

## Synthesis: architecture patterns worth learning
Strong projects separate responsibilities:
1. Mobile/client surfaces: chat, voice, consent, approval, status.
2. Gateway/control plane: pairing, sessions, routing, events, device identity.
3. Agent runtime: plans, durable task state, retries, cancellation, checkpoints.
4. Memory: session history, episodic log, durable facts, semantic/temporal relations, provenance and retention.
5. Tools/skills: typed manifests, versioned releases, declared capabilities and authorization.
6. Execution boundary: task workspace, OS/container/WASM sandbox, network allowlist and budgets.
7. Governance/audit: policy engine independent of model output, owner approval, signed receipts and rollback.

## Project-by-project adoption decisions
- OpenClaw: gateway as the sole control plane; pluggable models/harnesses; companion-node protocol. Do not copy host execution defaults without sandboxing.
- ZeroClaw: provider abstraction, fallback routing, supervised autonomy, receipts, event-driven SOPs. Do not rewrite the system in Rust before hardware/maintenance proof.
- IronClaw: WASM sandbox, secrets injected only at trusted boundary, endpoint allowlist. Prompt-injection detection is not a security boundary by itself.
- Hermes: skill creation from experience, cross-session search, scheduler, isolated subagents. No autonomous promotion without tests and owner authorization.
- DeerFlow: long-running task graph, subagents, isolated workspaces, resumable checkpoints/replay. Avoid unnecessary heavy stack on the constrained laptop.
- LangGraph: explicit graph/state transitions and pause/resume; use selectively, not for every simple workflow.
- Mem0 / Letta / Graphiti: memory extraction, reflection, temporal relations; avoid opaque cloud dependency or unreviewable memory mutations.
- Moltis: integrated host packaging, voice/MCP/memory/sandbox.
- Sanna / Android Jarvis: phone action adapters, voice, accessibility/UI automation; do not enable broad Android privileges by default.

## Evidence-backed JARVIS gaps
### P0 — source and build reproducibility
The default branch exposes workflows and a twelve-part encoded source archive rather than a conventional source tree. README is stale and says source upload/build are still being prepared. CI makes temporary source mutations (Maven mirror insertion, import de-duplication and Dialog import correction) before compiling; the archive is therefore not identical to the code that produced the APK. Build checks do not demonstrate device tests, release signing qualification, SBOM, dependency/license scan or end-to-end integration tests.

### P0 — Gemini/provider layer
Previously inspected v0.16.0 APK contains static gemini-2.5-flash and direct Gemini/OpenRouter request paths. Model IDs must be configurable and verified against Google's official model listing. Error handling must distinguish 400 request schema, 401/403 auth, 404 model/endpoint, 429 quotas, 5xx outages and network/TLS timeouts. Add model discovery, health check, cancellation, bounded retry with jitter for retryable errors, provider failover and redacted diagnostics. Hosted providers remain opt-in; local-first host inference remains the target. Do not edit the embedded model ID until source recovery and request schema inspection.

### P1 — host pairing
A trusted authenticated mobile-to-host pairing protocol is not established. Design one-time challenge pairing, device identity, pinned/rotatable host key, TLS, revocation, session expiry, replay protection and explicit device inventory. Model output must never grant permissions.

### P1 — memory
Separate session transcript, episodic event log, user-approved durable facts, knowledge relations and learned skills. Every record needs provenance, confidence, timestamps, retention and owner edit/delete/export. Start with existing encrypted SQLite/FTS5-compatible approach; add embeddings/graphs only after retrieval benchmarks justify them.

### P1 — orchestration
Use a typed state machine: plan -> authorize -> execute -> observe -> evaluate -> checkpoint. Support pause/resume/cancel/replay. Subagents receive task-scoped context and capabilities, never parent secrets or unrestricted filesystem. Add time/token/network/tool/memory/concurrency budgets.

### P1 — execution security
Default deny. Tool manifests declare capabilities, resources, network destinations and risk. Keep secrets outside model context and tool process; inject scoped short-lived credentials at the trusted boundary. Use per-task workspaces, sandboxing, egress allowlists and auditable tool receipts. Prompt injection classifiers are defense in depth only.

### P2 — learning and skill lifecycle
Skills are versioned manifests, instructions/code and test fixtures. Experience may propose a draft; static checks, sandboxed regression tests and provenance are required; owner approves activation. Keep rollback. The model must not overwrite live policy/source directly.

### P2 — mobile capabilities
Use least-privilege adapters and just-in-time permissions. Accessibility, SMS, contacts, calls, notifications and all-files access stay opt-in per feature. Require confirmation for external side effects. Device previews, owner approves, bounded adapter executes, receipt returns to host.

### P2 — reliability
Structured redacted logs, request IDs, crash recovery, task replay, provider health, diagnostic export, build/unit/contract/security/instrumentation tests, Realme XT acceptance tests and battery-aware scheduling.

## Proposed target architecture
```text
Android companion: chat / voice / approvals / status
             | authenticated, encrypted, revocable pairing
             v
JARVIS gateway: sessions / devices / policy API / event stream
             |
             v
Governed agent runtime: durable state machine + planner
  |          |             |                |
  v          v             v                v
Memory     Model router   Skill registry   Scheduler
SQLite     local-first    signed versions  event/cron
FTS5       optional cloud owner promotion  budgets
  |          |             |                |
  +----------+-------------+----------------+
                         |
                     Tool broker
                         |
                 Capability/risk policy
                         |
                OS sandbox / workspace
                         |
                Tools / MCP / adapters
                         |
                 Audit / rollback ledger
```

## Milestones
1. M0 Source integrity: recover archive; verify checksums; inventory; conventional tracked source tree; build exact source without mutations; SBOM and license inventory.
2. M1 Provider recovery: official model discovery, provider interface, request/response contract tests, Gemini diagnostics, optional fallback; validate with user's actual project/key.
3. M2 Host boundary: authenticated pairing and mobile-host API; remove direct provider-key requirement from mobile except optional emergency mode.
4. M3 Memory v1: encrypted SQLite + FTS5, provenance, owner controls and migration tests.
5. M4 Runtime v1: state machine, checkpoints, budgets, tool broker, risk policy and audit receipts.
6. M5 Skill learning: draft, test, approve, promote and rollback.
7. M6 Voice/device capabilities: local wake/STT/TTS where feasible, Android capability adapters, just-in-time permissions.
8. M7 Release qualification: Realme XT tests, battery/network tests, signed release, SBOM and regression/security suite.

## Constraints
- Keep JARVIS Ω distinct from CELESTIA Ω.
- Host constraints: Windows 11, Python 3.12.10, i5 10th Gen, 20 GB RAM, GTX 1650 4 GB. Respect CPU/RAM/VRAM limits.
- Mobile target Realme XT; current APK minimum Android 11.
- Zero mandatory paid services; local-first. Cloud APIs opt-in.
- Never put secrets in source, prompts, logs or APK assets.
- Owner approval required for privileged actions, external access, policy/source changes, skill activation and permission grants.
- Do not merge to main or claim features implemented without build and test evidence.

## Research limits
This is a curated comparison of representative upstream projects, not every GitHub repository or proprietary AI service. README/metadata establish documented intent and activity, not feature correctness. Before code reuse inspect exact implementation, license, dependencies, security advisories, tests and hardware fit. The GPL-3.0 Android Jarvis project is research-only until license compatibility is decided.

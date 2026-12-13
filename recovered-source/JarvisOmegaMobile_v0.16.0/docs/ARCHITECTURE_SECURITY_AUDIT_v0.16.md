# JARVIS Ω Mobile — Source Architecture and Security Audit

Audit baseline: recovered v0.16.0 source tree on branch `recovered/source-v0.16.0`.
Scope: static source inspection and GitHub Actions build/test evidence. This is not a penetration test, device test, backend audit or production-release certification.

## 1. Executive result

The mobile app is a reasonably constrained Android companion prototype with encrypted local stores, a small compiled action allowlist, and explicit owner confirmation for skill execution. It is **not yet the trusted JARVIS Ω host/runtime**. Its live chat path sends requests directly from the phone to Gemini or OpenRouter.

The source includes an agent-harness archive and evolution UI, but the source contract explicitly states that memory rules, tool schemas, workflow definitions and routing configuration are versioned artifacts that are not wired into live runtime dispatch or memory/routing behaviour. Source patch proposals are export-only; the installed APK does not patch or execute generated code.

## 2. Verified architecture

### 2.1 Live chat path

`ChatViewModel` loads the selected provider/model and the saved API key, then calls `ChatRepository.sendDetailed` on an IO dispatcher. `ChatRepository` contains fixed HTTPS endpoints for:
- Gemini: `generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`
- OpenRouter: `openrouter.ai/api/v1/chat/completions`

There is no secure pairing client, host discovery, host authentication, or Ollama transport in this path. Provider API credentials are held on the phone and sent directly to the selected provider.

### 2.2 Android permission and network posture

The recovered manifest declares INTERNET, RECORD_AUDIO and CAMERA only; the camera hardware feature is optional. It sets `allowBackup=false` and `usesCleartextTraffic=false`. The activity is the launcher activity. These are useful least-privilege defaults, but they do not by themselves prove all runtime flows are safe.

### 2.3 Local encryption

- Provider credentials: AES-GCM with an Android Keystore key in `KeyVault`.
- Chat history: bounded AES-GCM encrypted SharedPreferences with a separate Android Keystore key and AAD.
- Behaviour profiles and agent-harness archive: separate AES-GCM encrypted stores with schema validation and bounded sizes.
- Brain Room payloads: field-level AES-GCM with context AAD.

The stores generally fail closed on decrypt/validation errors and preserve the existing encrypted record rather than silently replacing it.

### 2.4 Owner-authorized actions

The compiled capability registry exposes three skill actions:
1. OPEN_APP — exact installed launcher label.
2. OPEN_URL — validated HTTPS URL.
3. SET_TIMER — bounded duration, opens Android timer UI.

Each capability is marked as requiring owner confirmation. A skill is created disabled, activated separately, and each run previews its exact steps and requires fresh confirmation. Dispatch success means Android accepted the intent, not that the destination task completed.

### 2.5 Evolution and governance

The evolution flow separates proposal, deterministic evaluation, owner approval, activation and rollback. The white-box layer stores versioned artifacts, candidate hashes, diffs and bounded telemetry. The source contract correctly describes the deterministic filter as incomplete rather than a semantic proof of safety.

## 3. Findings and risks

### F-01 — No trusted-host integration (architecture gap, high priority)

Evidence: live chat is implemented by direct provider HTTP calls in `ChatRepository`; no pairing, host certificate pinning, authenticated transport or local model routing appears in the recovered mobile flow.

Impact: the app cannot currently use the user's separate trusted JARVIS host as the central authority for local inference, persistent memory and agent execution. API keys are managed on-device and cloud provider requests originate from the phone.

Required work:
- define host identity and owner-controlled pairing;
- use TLS with a pinned host identity or an equivalent authenticated key agreement;
- issue short-lived, revocable device credentials;
- bind every request to a paired device, owner and capability scope;
- support local-network and VPN/Tailscale routing without requiring public inbound exposure;
- provide pairing revocation, replay protection, expiry, audit events and explicit permission scopes.

Do not add unauthenticated LAN HTTP or accept a host address as proof of identity.

### F-02 — Versioned agent artifacts are not yet live runtime capabilities (functional gap, high priority)

Evidence: `EVOLUTION_ENGINE_SPEC.txt` section E.10 says tool schemas, workflow definitions, memory rules, few-shot examples and routing configuration are versioned but not wired to live runtime dispatch or memory/routing behaviour.

Impact: activating those artifact types updates the registry, not the real model router, memory engine or tool runtime. The UI can look more capable than the running app actually is.

Required work: add an explicit runtime adapter for each artifact type, or label it as registry-only until an adapter and integration test exist. Activation must remain separate from execution and preserve owner approval.

### F-03 — Plaintext workspace mirror duplicates encrypted artifacts (data-at-rest hardening, medium priority)

Evidence: `EncryptedAgentHarnessStore.save` commits an AES-GCM encrypted archive and then calls `AgentBrainWorkspace.mirror`. The workspace writes `content.txt` and active artifact content as plaintext under app-private `filesDir/jarvis/agent_brain`. The workspace comments correctly state that it is not an OS-level sandbox.

Impact: sensitive prompt profiles, memory rules, tool definitions and proposals have an additional plaintext copy. It remains inside the Android app's private storage and the manifest disables backup, but it does not receive the same app-level AES-GCM protection as the source archive.

Required work: decide whether the mirror is essential. Prefer removing automatic plaintext mirroring or encrypting each mirrored payload with a dedicated Keystore key and authenticated metadata. If removing it, preserve the encrypted archive as source of truth and provide an explicit owner export path. Do not silently delete existing mirror data during migration.

### F-04 — Provider error diagnostics were insufficient (fixed in this branch; CI verification pending)

Original source discarded the provider's HTTP error body and returned only a generic status message. This made 404, 403 and 429 failures difficult to distinguish.

Branch fix: read at most 8 KiB from the error stream, parse only provider error status/message fields, redact common credential patterns, bound displayed text, and retain a provider request ID when available. The request body and API key are not logged.

### F-05 — Gemini default model migration was missing (fixed in this branch; CI verification pending)

Original source defaulted to `gemini-2.5-flash` in the chat state, saved-preference fallback and Settings chip. The branch changes the default to `gemini-3.5-flash-lite` and migrates only the exact legacy Gemini default; custom model IDs and OpenRouter settings are retained.

This does not prove that a particular Google AI Studio project has access. The user-configurable model field remains available, and the provider response must be checked.

### F-06 — Device and production acceptance remain unverified

The CI pipeline builds a debug APK and runs source-contract and Android unit tests. It does not test a physical Realme XT, live Gemini credentials, camera/microphone permission flows, OEM battery/background behavior, or a production signing/update path.

Required work: install and test on the target phone, add instrumentation coverage, then create a protected release-signing process. Never publish a debug artifact as a production release.

## 4. Current capability truth table

| Capability | Current status |
|---|---|
| Gemini / OpenRouter chat | Implemented as direct phone-to-provider calls |
| Local Ollama inference | Not integrated in mobile chat |
| Secure pairing to trusted host | Not implemented |
| Encrypted chat history | Implemented |
| Encrypted provider credential storage | Implemented |
| Encrypted behaviour/evolution archive | Implemented |
| Agent artifact version registry | Implemented |
| Live memory-rules runtime | Not wired |
| Live model-routing artifact runtime | Not wired |
| Live tool-schema/workflow runtime | Not wired |
| Native skill execution | Three fixed Android intents, with confirmation |
| Arbitrary code execution / APK self-patching | Not implemented; intentionally excluded |
| Production-signed APK | Not verified |
| Realme XT device acceptance | Not verified |

## 5. Recommended engineering order

1. Complete and retain the provider diagnostics/model migration tests.
2. Decide and resolve the plaintext workspace mirror exposure.
3. Implement a host-pairing threat model and protocol contract before writing transport code.
4. Implement host pairing and authenticated request/response transport with replay protection and revocation.
5. Add a host-side API contract for chat, memory retrieval, task planning, task status, cancellation and owner approvals.
6. Wire versioned routing, memory and tool artifacts only through typed runtime adapters with integration tests.
7. Add device instrumentation and Realme XT acceptance.
8. Establish release signing, provenance, reproducible builds and rollback.

## 6. Evidence and limitations

Primary evidence is the recovered source tree:
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/brahma/omega/data/ChatRepository.kt`
- `app/src/main/java/com/brahma/omega/data/ChatViewModel.kt`
- `app/src/main/java/com/brahma/omega/security/KeyVault.kt`
- `app/src/main/java/com/brahma/omega/data/EncryptedChatHistoryStore.kt`
- `app/src/main/java/com/brahma/omega/evolution/EncryptedAgentHarnessStore.kt`
- `app/src/main/java/com/brahma/omega/evolution/AgentBrainWorkspace.kt`
- `app/src/main/java/com/brahma/omega/evolution/CapabilityRegistry.kt`
- `app/src/main/java/com/brahma/omega/evolution/SkillExecutionEngine.kt`
- `EVOLUTION_ENGINE_SPEC.txt`

This report is a static source review plus CI evidence. It does not claim penetration-test coverage, live provider verification, device acceptance or production readiness.

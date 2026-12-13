# JARVIS Ω Mobile — v0.17+ delivery roadmap

## v0.17 — secure storage and truthful companion foundation
- Stop automatic plaintext agent-brain mirroring.
- Preserve all legacy workspace files; no silent migration/deletion.
- Add tests for the encrypted archive being the only automatically written artifact store.
- Add a concise Augma product-pattern research report and gap analysis.
- Keep the app honest about host pairing/local model routing being unavailable until integrated.

Acceptance: Python source-contract suite passes; Android unit tests pass; debug APK builds; no new plaintext mirror writes in the save path; legacy paths are not deleted.

## v0.18 — authenticated host pairing
- Implement host identity and one-time pairing ceremony on trusted host and Android.
- Use Android Keystore device keys, TLS identity verification, owner approval, short expiry, single-use challenges and device revocation.
- Reject cleartext HTTP and unknown host identities.
- No provider-key transfer to the phone.

Acceptance: host + Android contract tests, replay tests, expiry/revocation tests, certificate mismatch tests, physical LAN/VPN integration test.

## v0.19 — host-routed chat and tasks
- Authenticated chat and stream ticket.
- Task proposal, status, cancellation and owner approval lifecycle.
- Explicitly disclose local model vs optional cloud provider route.
- No automatic fallback from failed host authentication to direct cloud provider.

Acceptance: end-to-end tests against actual host service; failure-mode tests; no simulated connected state.

## v0.20 — capability broker and memory adapters
- Typed capability catalogue with input schemas, scope, risk level and owner approval requirements.
- Wire registry artifacts only through reviewed runtime adapters.
- Memory search/update/export/delete with provenance and owner control.

Acceptance: contract tests for every adapter; unauthorized scope denied; approvals action-digest-bound and single-use; audit logs.

## v0.21 — daily workspace, voice and observability
- Original daily workspace for host state, tasks, approvals, recent memory and model route.
- Opt-in voice and configurable briefing.
- Truthful runtime observability with source/freshness labels.

Acceptance: accessibility checks, offline/permission-denied states, instrumentation coverage and Realme XT acceptance.

## Governance gates for every phase
- Deny by default; no unrestricted shell, arbitrary code execution, arbitrary intents or public inbound host exposure.
- Owner approval for sensitive permissions, external actions, data sharing, self-modification and irreversible operations.
- Proposal → risk evaluation → owner approval → execution → audit log → rollback.
- No mandatory paid services; local Ollama/llama.cpp preferred.
- No production release until signing, provenance, update and rollback controls are verified.

# JARVIS Ω Mobile ↔ Trusted Host Pairing Protocol

Status: design contract only — **not implemented** in v0.16.0.
Purpose: define the security boundary before adding a network client. This document does not authorize exposing a host on the public internet.

## 1. Security goals

- A phone connects only to the exact JARVIS host the owner paired.
- A LAN address, DNS name, QR code or mDNS result alone is never treated as proof of identity.
- Pairing requires a one-time challenge and explicit owner approval on the host.
- Each mobile installation has its own revocable device identity.
- Every request is authenticated, replay-resistant, scoped and auditable.
- Sensitive actions are denied by default and require fresh owner approval.
- Cloud model providers remain optional host-side adapters; the phone should not need provider keys for normal host-routed use.
- Local network and owner VPN/Tailscale transport use the same authentication and authorization rules.

## 2. Threat model

Protect against:
- an untrusted device on the same Wi-Fi;
- DNS spoofing, rogue DHCP, captive portals and endpoint substitution;
- copied or photographed pairing QR codes;
- replayed pairing and action requests;
- a stolen phone after pairing;
- malicious or compromised model output;
- prompt injection in user content, files, websites and tool results;
- accidental exposure of provider keys or host credentials in logs.

Out of scope for this protocol alone:
- a compromised/rooted host OS;
- a compromised/rooted Android OS;
- physical coercion of the owner;
- availability against a hostile network;
- proving that an external Android app completed an action after its intent was accepted.

## 3. Identity and key material

### Host
- Generate a stable random host UUID.
- Generate a host identity signing key and a TLS server key/certificate.
- Keep private keys in the host OS credential store or an equivalent protected key store.
- Display the host UUID and SHA-256 TLS SubjectPublicKeyInfo (SPKI) fingerprint in the host's local owner console.
- Support certificate/key rotation with an overlap window and explicit owner re-verification.

### Mobile device
- Generate a unique P-256 signing key pair in Android Keystore for each app installation.
- The private key must be non-exportable where the device supports it.
- Store the paired host UUID, endpoint, SPKI pin set, device ID, scopes and protocol version in app-private encrypted storage.
- Never reuse one phone's identity key on another device.
- Clearing app data or reinstalling creates a new device identity and requires pairing again.

Do not put a reusable bearer token, provider API key or long-lived host secret in the QR code.

## 4. Pairing ceremony

1. The owner opens the host's local Pair Device screen.
2. The host creates a cryptographically random one-time pairing secret (at least 128 bits), binds it to a short expiry (maximum five minutes), a single pairing attempt and the host UUID, then displays a QR code.
3. The QR contains only: protocol version, host UUID, HTTPS endpoint, TLS SPKI fingerprint, one-time pairing ID/secret and expiry. It contains no provider key and no long-lived device credential.
4. The mobile app scans the QR and validates its format, expiry and endpoint scheme. It must reject HTTP, embedded credentials, unexpected ports and malformed host identity.
5. The app establishes TLS and verifies the peer certificate against the SPKI fingerprint from the QR before sending the pairing secret.
6. The host returns a fresh challenge and a short human-verifiable code. The mobile displays the host identity and code.
7. The owner compares the code and approves the pairing on the host's local console. The host consumes the one-time pairing secret exactly once.
8. The mobile creates its Keystore key pair and sends the public key plus proof of possession over the pinned TLS channel.
9. The host stores the device public key, issues a device ID and a minimal default scope. The host and mobile record the pairing event.
10. The host invalidates the pairing secret and all pending challenges.

If the owner cannot verify the host identity or code, pairing is cancelled. Do not offer a "trust any certificate" bypass.

## 5. Authenticated request protocol

Use HTTPS with TLS 1.3 where available and certificate pinning to the paired host identity. The mobile signs each request using its Keystore private key over a canonical representation:

- protocol version;
- device ID;
- HTTP method;
- normalized path;
- timestamp;
- unique request nonce;
- content type;
- SHA-256 body digest;
- idempotency key for state-changing operations.

The host verifies the signature, device status, timestamp window, nonce uniqueness, request body digest, scope and rate limits before dispatch. Nonces are retained for a bounded replay-protection window. The host rejects stale, duplicated, malformed or unsigned requests.

For streaming, authenticate the WebSocket upgrade with a signed request and a short-lived, single-use socket ticket obtained over the authenticated HTTPS channel. Do not put long-lived credentials in URL query parameters.

## 6. Initial API contract

All endpoints are versioned under `/v1`. The exact schemas must be published and contract-tested before implementation.

| Endpoint | Purpose | Default access |
|---|---|---|
| `GET /.well-known/jarvis-host` | Host identity, protocol versions and supported capabilities | Read-only, pinned TLS |
| `POST /v1/pair/challenge` | Begin one-time pairing | Pairing secret + TLS pin |
| `POST /v1/pair/complete` | Complete owner-approved device pairing | Pairing challenge + proof of possession |
| `POST /v1/auth/challenge` | Obtain a fresh request challenge | Paired device signature |
| `GET /v1/capabilities` | Read host capability catalogue | Paired read-only scope |
| `POST /v1/chat/stream-ticket` | Obtain one-use stream ticket | Paired chat scope |
| `POST /v1/chat` | Submit chat turn to host orchestrator | Paired chat scope |
| `POST /v1/tasks` | Propose a task for host planning | Paired task-proposal scope |
| `GET /v1/tasks/{id}` | Read task state and progress | Owner-scoped task access |
| `POST /v1/tasks/{id}/cancel` | Request task cancellation | Owner-scoped task control |
| `GET /v1/approvals` | List pending approval requests | Owner-scoped approval read |
| `POST /v1/approvals/{id}/decision` | Approve or reject an exact action | Fresh owner re-authentication where required |
| `POST /v1/memory/search` | Search approved host memory | Explicit memory scope |
| `POST /v1/pair/revoke` | Revoke this device or another owner-selected device | Host owner console / strong owner auth |

No endpoint should accept arbitrary shell commands, raw executable code, unrestricted filesystem paths or arbitrary Android intents.

## 7. Authorization model

- Authentication answers "which paired device is this?" Authorization answers "what may this device do now?"
- New devices receive read-only status and chat proposal scopes only.
- Tool execution, memory mutation, external integrations, account access and sensitive data access are separate scopes.
- A model-generated plan is a proposal, never an approval.
- The host rechecks authorization at execution time; mobile UI confirmation alone is insufficient.
- Each sensitive approval binds to an immutable action digest, target, arguments, scope, expiry and task ID.
- Any change to the action after approval invalidates the approval.
- Approvals are single-use and expire quickly.
- Device revocation immediately invalidates sessions and pending approvals.
- Owner authentication and approval policy live on the trusted host, not in model-generated prompts.

## 8. Mobile presentation requirements

The phone must show:
- paired host name/UUID and a clear connected/disconnected state;
- host identity fingerprint and last successful authentication;
- device scopes and a revoke/unpair action;
- what data is sent to the host and whether the host will call a cloud provider;
- exact task/action summaries before approval;
- task progress, cancellation state and whether completion is verified or merely dispatched;
- clear errors for pin mismatch, revoked device, expired challenge, replay, scope denial and host unavailability.

If host authentication fails, the app must fail closed and must not silently fall back to direct cloud calls.

## 9. Network and privacy rules

- No unauthenticated mDNS auto-pairing.
- No public port forwarding requirement.
- Tailscale/WireGuard may provide reachability but does not replace application-level host authentication or authorization.
- No HTTP fallback, even on a private IP.
- Avoid logging prompts, image payloads, API keys, signing material, pairing secrets or raw authorization headers.
- Host logs should retain event metadata, request IDs, action digests and redacted outcomes only.
- Provider API keys stay on the host for host-routed inference; they are never sent back to the phone.
- The mobile app must explicitly show when a user chooses a direct-provider mode instead of host-routed mode.

## 10. Required tests and acceptance gates

Before enabling pairing:
1. Unit tests for QR parsing, expiry, one-time use and invalid endpoint rejection.
2. Certificate/SPKI pin success, mismatch and rotation tests.
3. Keystore key creation, signature verification and key-loss/re-pair tests.
4. Replay, duplicate nonce, stale timestamp, body-digest mismatch and idempotency tests.
5. Revocation and pending-approval invalidation tests.
6. Scope escalation and cross-device task access tests.
7. Host unavailable and authentication-failure tests proving no direct-provider fallback.
8. Integration tests on local LAN and owner VPN/Tailscale.
9. Android instrumentation tests on the target Realme XT.
10. Security review of the host implementation before enabling execution endpoints.

## 11. Implementation sequence

- H1: host identity endpoint and threat-model review.
- H2: one-time pairing ceremony and Keystore device identity.
- H3: signed request authentication, replay protection and revocation.
- H4: read-only capabilities/status API.
- H5: chat routing to host and streamed responses.
- H6: task proposal/status/cancel API.
- H7: approval exchange bound to immutable action digests.
- H8: memory retrieval and mutation with separate scopes.

Until H1–H4 are implemented and tested, the mobile app remains in its current direct-provider mode. This specification is not evidence that host pairing exists.

# Product Boundaries

## JARVIS Ω Mobile
Android-facing companion endpoint. Owns Android UI, Android lifecycle, local secure storage, user-initiated device permissions, mobile notifications, and the authenticated mobile-to-host client.

## JARVIS Ω Host
Separate desktop/local runtime. Owns model execution and routing, long-running missions, orchestration, research and software workflows, broader memory services, and host-side policy enforcement. Mobile must not pretend these capabilities run locally on the phone.

## Shared contract
The mobile client and host communicate through a versioned, authenticated protocol. The protocol must define identity, authorization scopes, request IDs, expiry, replay protection, cancellation, error taxonomy, audit events, schema compatibility and revocation.

## Non-goals for the mobile app
- Reimplementing the full host runtime.
- Executing arbitrary generated code or shell commands.
- Treating model-generated plans as authorization.
- Claiming screen automation, local LLM inference, autonomous research or host control before those capabilities are implemented and device-tested.

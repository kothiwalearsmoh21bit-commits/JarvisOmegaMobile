# Security Baseline

## Threats in scope
Lost or compromised phone; malicious or compromised host; network interception; replayed requests; malicious model/provider responses; untrusted links and imported files; accidental data disclosure through logs, backups or diagnostics; dependency compromise.

## Required controls
- Android Keystore-backed encryption for sensitive local data, with key separation by purpose.
- Explicit privacy disclosure and owner controls for export, deletion and provider use.
- TLS-only network communication; certificate and identity validation appropriate to the selected pairing design.
- Pairing codes/nonces with short expiry, cryptographic device/host identity, replay protection, revocation and rotation.
- Server-side authorization on every host request; mobile UI visibility is not an authorization control.
- Strict typed schemas and allowlists; validate all inputs and output sizes.
- No executable model output. No dynamic code loading.
- Redacted logs; never log credentials, tokens, private messages, or full attachment contents.
- Minimal Android permissions, requested just in time and tied to visible features.
- Backup/export behavior documented and tested for sensitive files.
- Network timeouts, cancellation, bounded retries and response-size limits.

## Security acceptance
A control is accepted only with code inspection, negative tests, relevant Android instrumentation tests and a documented residual-risk statement. A protocol document alone is not implementation evidence.

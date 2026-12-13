# JARVIS Ω Trusted Host — v0.18 development

This is the first host-side pairing foundation. It is intentionally not presented as a complete JARVIS runtime.

## Requirements

- Python 3.12+
- A dedicated virtual environment
- Install with `python -m pip install -r requirements-dev.txt`

## Start a local-only development server

```bash
python -m jarvis_host pair
python -m jarvis_host serve
```

The default server binds only to `127.0.0.1`. It is not reachable from the phone over Wi-Fi.

## Pairing workflow

1. The owner runs `python -m jarvis_host pair` on the trusted host.
2. The one-time code expires after five minutes by default and is stored only as a SHA-256 hash.
3. The mobile client submits its device ID, display name and Android Keystore P-256 public key.
4. The host consumes the pairing code and creates a 120-second challenge.
5. The owner inspects `python -m jarvis_host pending` and explicitly approves the exact challenge ID.
6. The phone signs the canonical challenge payload with its private key.
7. The host verifies proof-of-possession and issues a random bearer token. Only its hash is stored.
8. The owner can list and revoke devices using the CLI.

## Remote/LAN serving

Non-loopback binding is rejected unless both TLS certificate and private key are provided:

```bash
python -m jarvis_host serve --bind 0.0.0.0 --port 8765 --tls-cert host.crt --tls-key host.key
```

The Android client must independently pin the host certificate identity before pairing. The server does not enable mDNS, CORS, HTTP fallback, public tunnel exposure or unauthenticated tool execution.

## Current limits

- The Android pairing client is not implemented yet.
- TLS certificate provisioning/pinning UX is not implemented yet.
- Pair-issued tokens are not yet accepted by chat/task endpoints; authenticated request signatures, nonce replay protection and per-device scope enforcement are next.
- No Ollama/llama.cpp calls, memory access, shell execution, arbitrary file access or agent execution endpoints exist.
- This is a development foundation. Do not expose it to an untrusted network.

## Tests

```bash
python -m unittest discover -s tests -v
```

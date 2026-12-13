# JARVIS Ω Mobile

Android companion application for JARVIS Ω. The application is currently a native Kotlin/Jetpack Compose client with chat, optional voice input/output, explicit image upload, encrypted local chat history, provider settings, and owner-confirmed local app/timer/HTTPS intents.

## Current source

The recoverable v0.16.0 source tree is available at:

`recovered-source/JarvisOmegaMobile_v0.16.0/`

The original encoded archive remains under `.source/` and is checksum-verified. The recovered tree is being reviewed independently before it becomes the canonical source root.

## Engineering review

- [v0.16 source architecture and security audit](recovered-source/JarvisOmegaMobile_v0.16.0/docs/ARCHITECTURE_SECURITY_AUDIT_v0.16.md)
- [Secure mobile-to-host pairing protocol (design only)](recovered-source/JarvisOmegaMobile_v0.16.0/docs/SECURE_HOST_PAIRING_PROTOCOL.md)
- [Augma Imaginarium research and JARVIS product gap analysis](recovered-source/JarvisOmegaMobile_v0.16.0/docs/AUGMA_RESEARCH_AND_GAP_ANALYSIS.md)
- [v0.17+ engineering roadmap](recovered-source/JarvisOmegaMobile_v0.16.0/docs/ROADMAP_V0.17_PLUS.md)
- [Workspace storage hardening and legacy-data preservation](recovered-source/JarvisOmegaMobile_v0.16.0/docs/WORKSPACE_STORAGE_HARDENING.md)
- [Trusted-host pairing service (v0.18 development foundation)](host/README.md)

The pairing protocol is being implemented in stages. The new `host/` module contains an initial host-side pairing API, one-time code handling, owner approval, P-256 proof-of-possession, device registry and revocation CLI. The Android pairing client, TLS certificate pinning, authenticated request signing and host-routed chat are not yet implemented; the current APK cannot pair with this host service.

## Build

Requirements: JDK 17, Android SDK platform 35, Android build tools 35.0.0, and Gradle 8.9.

From the recovered source directory:

```bash
python -m unittest discover -s tools -p 'test_*.py' -v
gradle --no-daemon testDebugUnitTest
gradle --no-daemon assembleDebug
```

The repository's **JARVIS Omega Mobile APK and source validation** workflow runs these checks for recovered-source pull requests and builds a debug APK artifact. A passing Python source-contract suite alone is not proof of a working APK; Android compilation, unit tests, package validation and device testing are separate gates.

### Gemini API verification

The Android provider settings screen includes **Test Gemini API**. This sends a minimal, low-output-token `generateContent` request to the selected model; it does not merely list models, because a successful model-list response does not prove that the project can generate content. The test uses the entered key temporarily or the already encrypted saved key and does not save a newly entered key unless Save is pressed. A successful test confirms that the selected key/model can generate at test time; it does not guarantee future quota availability.

The default model is `gemini-3.5-flash-lite`. The retired `gemini-2.5-flash` default is migrated. Gemini requests omit custom temperature because current Flash-Lite documentation says custom temperature values are unsupported/ignored. A 401 indicates a rejected key; 403 indicates project/model access or account eligibility; 404 indicates model/path availability; 429 indicates quota/rate limiting. These account-side conditions cannot be repaired by changing Android code.

## Provider setup

The current mobile build supports Gemini and OpenRouter. Provider API keys are encrypted locally using Android Keystore-backed AES-GCM storage. Gemini uses the Google Generative Language API `v1beta/models/{model}:generateContent` endpoint with the `x-goog-api-key` header.

The current default Gemini model is `gemini-3.5-flash-lite`. The model ID remains editable in Settings. Existing saved `gemini-2.5-flash` settings are migrated to that default on load. This does not guarantee the configured Google AI Studio project has access: check the actual generation result and its HTTP status. The app now surfaces bounded, redacted provider error details and a provider request ID when available.

## Security boundaries

- Android minimum API: 30 (Android 11); target API: 35.
- Cleartext network traffic is disabled; Android backup is disabled.
- Chat history and provider credentials use separate Android Keystore-backed AES-GCM keys.
- Camera and microphone access are user initiated; images require a separate confirmation before upload.
- The mobile app does not execute arbitrary model-generated code or tools.
- Skill runs use a small fixed native capability registry and require explicit confirmation.
- Source-patch proposals are export-only; model-generated changes do not self-deploy.

## Current limitations

This is a **mobile companion**, not the complete JARVIS Ω host intelligence system. The current provider path is directly from the app to Gemini/OpenRouter; secure pairing to a separate trusted JARVIS host, local Ollama routing, a host-side autonomous agent runtime, full research crawling, and broader device automation are not established in this release. Do not treat roadmap documents or proposal screens as proof those capabilities are implemented.

A debug APK is for testing, not a production-signed release. Reinstalling a debug APK signed by a different CI runner may require uninstalling the prior debug build first. Realme XT device acceptance testing is still required.

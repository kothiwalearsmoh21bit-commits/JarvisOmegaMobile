# Gemini provider migration — JARVIS Ω Mobile

**Snapshot:** 13 December 2026  
**Observed defect:** JARVIS Ω Mobile v0.16.0 embeds `gemini-2.5-flash` as its default Gemini chat model. Google now marks that model deprecated and no longer selectable in AI Studio. Google's Gemini API deprecation page says requests to this ID automatically route to `gemini-3.5-flash-lite` effective 1 December 2026. Therefore, the old model ID is stale and should be migrated, but its retirement alone does **not** conclusively explain the user's HTTP 404. The detailed Google error body, API key/project, route and request must be inspected.

## What the Brahma Evo v1.0.1 APK contains

Static inspection of its DEX files found these Gemini-related model identifiers:

### Chat / text model identifiers
- `gemini-flash-lite-latest`
- `gemini-flash-latest`
- `gemini-2.5-flash`
- `gemini-2.5-flash-lite`
- `gemini-1.5-flash`
- `gemini-1.5-pro`

### Speech-related identifiers
- `gemini-3.8-flash-tts`
- `gemini-2.5-flash-preview-tts`

The APK contains the literal request path fragment:

```text
models/gemini-flash-lite-latest:generateContent?key=
```

This establishes that Brahma contains a Gemini Flash-Lite latest-alias request path. DEX strings do not establish which model is selected by default or prove that every listed legacy ID still works. Google's documentation says the `-latest` aliases track the newest model version in a family; rates, quotas and capabilities can change as the target changes.

Google's Gemini API deprecations page also distinguishes `gemini-2.5-flash` from `gemini-2.5-flash-lite`: the former is deprecated and auto-routed to Flash-Lite, while the latter remains available through the API for users with prior Gemini 2.5 model usage. Do not classify both as shut down.

## JARVIS model decision

| Setting | Model ID | Intended role | Free tier |
|---|---|---|---|
| Default | `gemini-3.5-flash-lite` | Cost-efficient chat, translation, extraction and routine subagent tasks | Listed free; quotas/project eligibility apply |
| Advanced | `gemini-3.8-flash` | Stronger coding, multi-step reasoning and agentic tasks | Listed free; quotas/project eligibility apply |
| Alias | `gemini-flash-lite-latest` | Optional convenience alias matching Brahma's observed path | Target and limits can change |
| Alias | `gemini-flash-latest` | Optional convenience alias | Target and limits can change |

The pinned `gemini-3.5-flash-lite` default is preferred for cost efficiency and predictable behavior. `gemini-3.8-flash` is the stronger candidate for demanding work. Both are currently listed with free-tier input/output pricing in Google's Gemini API pricing page, but free access is not unlimited and depends on project/account quotas and availability. Google's pricing page marks free-tier submissions as usable to improve its products. The app must disclose this before cloud use. The app must not silently enable billing or switch to a paid model.

## Correct API request

Use the Gemini Developer API `generateContent` endpoint:

```text
POST https://generativelanguage.googleapis.com/v1beta/models/{MODEL_ID}:generateContent
Content-Type: application/json
x-goog-api-key: <API_KEY>
```

Prefer the `x-goog-api-key` header over putting the key in the URL query string. Never log the key. Keep the key on the trusted JARVIS host where possible; the current mobile-only app encrypts its provider key with Android Keystore AES-GCM, but direct mobile provider calls are still an architectural compromise.

Example request body:

```json
{
  "contents": [
    {
      "role": "user",
      "parts": [
        { "text": "Hello JARVIS." }
      ]
    }
  ]
}
```

For Gemini 3.6 and later, Google says custom `temperature`, `topP` and `topK` values are ignored; unsupported penalty parameters can return an error. Do not carry old sampling configuration blindly into newer model requests.

## Model discovery and health checks

At setup or when the owner presses Refresh, call:

```text
GET https://generativelanguage.googleapis.com/v1beta/models
x-goog-api-key: <API_KEY>
```

Filter returned models by `supportedGenerationMethods` containing `generateContent`. A successful list response does not prove the project can generate content on every model or that its free tier is eligible. Cache the catalog with a timestamp and provide manual refresh. Do not probe continuously or make hidden paid requests.

## Error classification

| HTTP / API result | Interpretation | Client behavior |
|---|---|---|
| 400 INVALID_ARGUMENT | Invalid payload or unsupported parameter | Show Google's message; do not retry |
| 401 / 403 | Key, API enablement, project/account eligibility, region or policy issue | Diagnose key/project/free-tier state; changing the model alone may not fix it |
| 404 NOT_FOUND | Model ID, API route or resource not found | Show Google's error body; verify exact model ID and endpoint; do not assume retirement is the only cause |
| 429 RESOURCE_EXHAUSTED | Rate limit or quota exhausted | Show reset/limit information if available; bounded backoff |
| 500 / 502 / 503 / 504 | Transient provider/service failure | Bounded exponential backoff with jitter; then show failure |
| Network timeout / DNS / TLS | Connectivity or transport failure | Distinguish from model/API errors; allow manual retry |

For 403, include a specific diagnosis for the documented message that the Gemini API free tier is unavailable for the project. A new key in the same restricted project is not a reliable fix. Never turn billing on automatically.

## Required implementation and tests

- Remove the stale hard-coded `gemini-2.5-flash` default and migrate saved preferences to `gemini-3.5-flash-lite`.
- Preserve `gemini-2.5-flash-lite` as a legacy selectable ID where Google still permits it; do not label it retired.
- Offer `gemini-3.5-flash-lite`, `gemini-3.8-flash`, and optional latest aliases.
- Add provider/model configuration independent of the chat UI.
- Read a bounded error response from `HttpURLConnection.errorStream` and show useful status/message details without logging credentials or prompts.
- Add model-specific generation configuration; omit unsupported sampling fields for Gemini 3.6+ and moving aliases.
- Store provider secrets on the trusted host; if temporary direct-mobile mode remains, use Android Keystore-backed encrypted storage and never put keys in logs, crash reports, backups or exported diagnostics.
- Add fake-server contract tests for success, malformed JSON, 400, 403 free-tier unavailable, 404, 429 and 5xx.
- Add tests proving paid models/providers are never selected without owner consent.
- Never auto-fallback across providers if that changes privacy terms or incurs cost.

## Validation still required

The original Android source archive is stored as split base64 parts under `.source/`. The archive has now been checksum-verified and recovered through the source-recovery workflow. The v0.17.0 Gemini migration is prepared as a separate reviewable patch and still requires Android Gradle/Kotlin CI, a successful APK artifact and a real Gemini API request from the user's project. Do not claim the fix is installed or verified on the Realme XT until those checks pass.

## Primary Google references

- Gemini API deprecations: https://ai.google.dev/gemini-api/docs/deprecations
- Gemini API pricing: https://ai.google.dev/gemini-api/docs/pricing
- Gemini 3.8 Flash guide: https://docs.cloud.google.com/gemini/platform/models/guides/gemini-3-8-flash
- Gemini model lifecycle: https://docs.cloud.google.com/gemini/platform/models/model-versions

# Gemini provider migration — JARVIS Ω Mobile

**Snapshot:** 13 December 2026  
**Observed defect:** JARVIS Ω Mobile v0.16.0 embeds `gemini-2.5-flash` as its Gemini chat model. Google lists this model as retired on 20 October 2026. This is a strong, concrete explanation for the reported HTTP 404. The request must still be checked for endpoint, key, project and payload errors before calling the diagnosis conclusive.

## What the Brahma Evo v1.0.1 APK contains

Static inspection of its four DEX files found these Gemini-related model identifiers:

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

This establishes that Brahma has a Gemini Flash-Lite alias request path. The DEX string inventory does not prove the default selected model or the complete model-selection UI behavior. The presence of old model IDs in the APK does not make them currently supported.

## JARVIS migration decision

Use pinned, current model IDs as the defaults:

| Setting | Model ID | Role |
|---|---|---|
| Default lightweight | `gemini-3.5-flash-lite` | Routine chat, extraction, translation and low-cost agent substeps |
| Stronger option | `gemini-3.8-flash` | More complex reasoning, coding and agentic tasks |
| Optional alias | `gemini-flash-lite-latest` | User-selectable convenience alias; underlying target may change |
| Optional alias | `gemini-flash-latest` | User-selectable convenience alias; underlying target may change |

Do not silently switch between pinned model IDs and `-latest` aliases. Show the actual resolved model where the API exposes it. The free tier is account/project-dependent and subject to quotas. A model being listed or callable in AI Studio does not guarantee that the user's API project is eligible for free-tier generation.

Google's current pricing documentation lists Gemini 3.5 Flash-Lite and Gemini 3.8 Flash with free-tier input/output pricing. Free-tier submissions may be used to improve Google's products; paid-tier data handling differs. The app must disclose this before enabling a cloud provider. The app must not enable paid billing or route to paid models silently.

## Correct API request

Use the Gemini Developer API `generateContent` endpoint:

```text
POST https://generativelanguage.googleapis.com/v1beta/models/{MODEL_ID}:generateContent
Content-Type: application/json
x-goog-api-key: <API_KEY>
```

Example model ID:

```text
gemini-3.5-flash-lite
```

Prefer the `x-goog-api-key` header over putting the key in the URL query string. Never log the key. Keep the key on the trusted JARVIS host where possible, not in the Android companion.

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

Do not assume provider request parameters are interchangeable across model generations. Only send generation options supported by the selected model.

## Model discovery and health checks

At setup or when the owner presses Refresh, call:

```text
GET https://generativelanguage.googleapis.com/v1beta/models
x-goog-api-key: <API_KEY>
```

Filter returned models by `supportedGenerationMethods` containing `generateContent`. Do not assume that every listed model is available to the project or free tier. Cache the catalog with a timestamp and provide manual refresh. A low-cost health probe should be explicit and bounded.

## Error classification

| HTTP / API result | Interpretation | Client behavior |
|---|---|---|
| 400 INVALID_ARGUMENT | Invalid payload or unsupported parameter | Show actionable request detail; do not retry |
| 401 / 403 | Key, API enablement, project/account eligibility or policy issue | Diagnose key/project/free-tier state; never claim a model change fixes all 403s |
| 404 NOT_FOUND | Model ID, API route or resource not found; retired model is a likely cause here | Refresh catalog; migrate to a supported model; do not retry the retired ID |
| 429 RESOURCE_EXHAUSTED | Rate limit or quota exhausted | Show reset/limit information if available; bounded backoff |
| 500 / 502 / 503 / 504 | Transient provider/service failure | Bounded exponential backoff with jitter; then show failure |
| Network timeout / DNS / TLS | Connectivity or transport failure | Distinguish from model/API errors; allow manual retry |

For 403, include a specific diagnosis for the documented message that the Gemini API free tier is unavailable for the project. A new key in the same restricted project is not a reliable fix. The UI should link to AI Studio project/rate-limit/billing status, but must never turn on billing automatically.

## Required implementation and tests

- Remove the hard-coded `gemini-2.5-flash` default.
- Add provider/model configuration independent of the chat UI.
- Store provider secrets on the trusted host; if a temporary direct-mobile mode remains, use Android Keystore-backed encrypted storage and never put keys in logs, crash reports, backups or exported diagnostics.
- Add a model catalog with model ID, provider, supported methods, modalities, context/output limits, lifecycle status, cost tier, data terms and last health-check timestamp.
- Add a provider request adapter with correct header authentication, JSON body and timeout.
- Add streaming and non-streaming tests if both are supported.
- Add fake-server contract tests for success, malformed JSON, 400, 403 free-tier unavailable, 404 retired model, 429 and 5xx.
- Add tests proving paid models/providers are never selected without owner consent.
- Add UI status for provider, model, account tier, last successful check and clear error code.
- Never auto-fallback across providers if that changes privacy terms or incurs cost.

## Validation still required

The original Android source archive is stored as split base64 parts under `.source/`. This document is based on DEX inspection and current Google documentation. The source recovery workflow has been added on the review branch; source-level implementation and APK rebuild must follow successful source restoration. Do not claim the Gemini fix is in the APK until the restored source is modified, tests pass, a new APK is built, and the Realme XT runtime request is verified.

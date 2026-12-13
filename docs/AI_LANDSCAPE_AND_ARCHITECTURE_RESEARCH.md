# JARVIS Ω — AI landscape research and architecture decisions

**Research snapshot:** 13 December 2026. This is a structured survey of representative public AI systems, not a claim to have tested every model or product on the internet.

## Executive decision

JARVIS Ω should not become a clone of one chatbot or framework. It should be an owner-governed, local-first intelligence system with replaceable model providers, durable memory, explicit planning and execution, audited tools, a controlled learning loop and multiple clients.

Adopt ideas, not whole stacks:
1. OpenClaw: persistent host gateway, thin clients, sessions, channels, scheduler, skills and companion devices.
2. Hermes Agent: experience-to-skill learning loop, durable cross-session memory, reusable skills, routines and subagents. JARVIS must require owner approval before skill promotion or privilege changes.
3. LangGraph / Microsoft Agent Framework: explicit stateful workflows, checkpoints, durable resume, deterministic transitions, human approval and observability.
4. OpenAI Agents SDK / Pydantic AI: typed tools, schemas, validation, guardrails, handoffs and tracing, without provider lock-in.
5. Letta / Mem0: separate working, session and durable user/project memory; make it inspectable, editable, attributable and owner-controlled.
6. Goose / MCP: provider-neutral tool extensions and portable tool contracts behind an allowlisted capability broker.
7. OpenHands / coding agents: isolated execution workspaces, bounded file access, tests and reviewable patches.
8. Ollama / llama.cpp: local inference by default when hardware supports it; cloud APIs remain optional adapters.

Do not install every framework. Keep one authoritative orchestrator, one permission broker and one memory authority.

## 1. Foundation models and inference providers

| Provider / family | Useful role | Constraints and decision |
|---|---|---|
| Google Gemini | Multimodal cloud fallback, function calling, long context and free-tier options | Model IDs/access change; free-tier content may be used to improve Google products |
| OpenAI | General reasoning, structured output, tools and agent SDK | API use can cost money; keep optional |
| Anthropic Claude | Long-form reasoning, coding and tool use | Paid/cloud dependency; optional |
| DeepSeek | Reasoning/coding alternatives and open-weight options | Verify license, privacy, hosting and hardware |
| Qwen | Open-weight local general/coding models | Size/quantization matters on 4 GB VRAM |
| Meta Llama | Broad open-weight ecosystem | Check each model license and hardware |
| Mistral | Open-weight and hosted models | Select by benchmark and license |
| Cohere | Retrieval and reranking | Cloud dependency and cost |
| xAI and other hosted providers | Additional redundancy | Verify API compatibility, price and data policy |

**Decision:** a provider adapter interface. Keep provider, model ID, endpoint version, capabilities, quota, cost and fallback policy in configuration. Never bind JARVIS identity, memory or permissions to a provider.

## 2. Personal agents and assistant products

| System | Distinctive idea | JARVIS decision |
|---|---|---|
| OpenClaw | Long-lived host gateway, channels, agent loop, sessions, scheduler/heartbeat, skills, plugins and companion nodes | Strong reference for host/mobile separation; harden tool sandboxing |
| Hermes Agent | Learning loop, durable memory, skills created/improved from experience, subagents, schedules, many channels and MCP | Strong developmental reference; owner approves skill promotion and privileges |
| Goose | Local-first desktop agent with MCP extensions | Study extension boundary and local execution |
| Agent Zero | Multi-agent workspace, tools, code execution and project context | Study workspace isolation; avoid broad shell access |
| ZeroClaw | Lightweight Rust runtime, local deployment and provider/tool extensibility | Study efficiency and explicit tool boundary |
| Open-Sable | Modular personal assistant concepts | Audit source maturity, maintenance and security first |
| Thoth | Local-first assistant with knowledge graph, voice, vision, browser/shell tools and scheduled workflows | Useful feature map; verify license/dependencies/hardware |
| AnythingLLM / Open WebUI | Self-hosted model, document, RAG and agent interfaces | Useful operator UI, not the core identity |
| Dify / n8n / Activepieces | Visual workflows and integrations | Use for deterministic bounded workflows, not as sole cognition engine |

**Decision:** OpenClaw-like gateway plus Hermes-like learning loop is a close product-level pattern, but neither should be adopted uncritically. Audit source, security, license, dependencies and Windows compatibility first.

## 3. Agent frameworks and orchestration

| Framework | Main idea | JARVIS fit |
|---|---|---|
| LangGraph | Explicit state graph, persistence/checkpoints, resumable workflows and human approval | Strong reference for long-running auditable plans |
| Google ADK | Agents, sequential/parallel/loop workflow controllers, tools and callbacks | Study agent composition and lifecycle hooks |
| OpenAI Agents SDK | Small agent/tool/handoff/guardrail/session primitives and tracing | Study minimal interfaces; avoid provider lock-in |
| Microsoft Agent Framework | Agents, harness, graph/functional workflows, context providers, middleware and human review | Strong reference for durable orchestration |
| CrewAI | Role-based multi-agent teams | Useful for bounded specialists; avoid unmeasured role-play |
| AutoGen | Conversational multi-agent coordination | Study delegation; use deterministic boundaries for critical tasks |
| Pydantic AI | Typed model/provider abstraction, validation and dependency injection | Good fit for safe Python tool contracts |
| LlamaIndex Workflows | Event-driven document/data pipelines | Useful for research and ingestion |
| Agno / Strands / Mastra / smolagents | Different provider/orchestration ergonomics | Evaluate only against a concrete subsystem need |

**Decision:** retain one Python host orchestrator. Use graph/state-machine execution for durable tasks and typed schemas/policy middleware for every tool call. Do not run competing orchestrators in the same critical path.

## 4. Memory and knowledge

| System / pattern | Valuable idea | JARVIS adaptation |
|---|---|---|
| Letta | Persistent agent identity/state with shared memory across conversations | One owner-controlled identity with provenance |
| Mem0 | Separate session and long-term user memory | Working, episodic, semantic and project layers |
| Graphiti / knowledge graphs | Time-aware entities and relations | Add when provenance and contradiction handling are ready |
| SQLite FTS5 + vector search | Local keyword and semantic retrieval | Preferred local-first baseline |
| RAG / LlamaIndex / Haystack | Ground answers in indexed knowledge | Source-linked retrieval; retrieved documents never issue tool instructions |

Preserve the selected SQLite + FTS5 + vector + graph direction. Add source references, timestamps, confidence, retention, owner correction and contradiction handling. Avoid multiple memory databases without migration/consistency rules.

## 5. Tools, automation and execution

- MCP: portable tool discovery/invocation. Every server is an external capability with explicit scopes, auth and per-tool policy.
- n8n / Activepieces: deterministic workflows, webhooks and schedules.
- Playwright / Browser Use / Stagehand: browser automation in a dedicated sandbox with origin allowlists and approvals for consequential actions.
- OpenHands / SWE-agent / Aider: code patches and test-driven repair in disposable workspaces; owner reviews diffs.
- Docker / Windows sandbox / restricted processes: isolate shell and file operations; agents never inherit full desktop authority.
- OpenTelemetry / Langfuse / Phoenix-style tracing: record model/tool calls, approvals, errors, latency and token/cost use without secrets.

The model proposes; policy broker authorizes/denies; executor performs only approved operations; audit records results. The model never grants itself permissions.

## 6. Voice and device capabilities

Study Gemini Live, OpenAI Realtime, LiveKit Agents and Pipecat for streaming voice. For local speech, evaluate faster-whisper and Kokoro/Piper under license and hardware constraints. Android camera, microphone, notifications, accessibility and overlays must be separate opt-in adapters with least privilege.

Voice is an interaction transport, not a separate intelligence core. Android remains a thin, consent-driven client.

## 7. JARVIS baseline — evidence and gaps

The inspected v0.16.0 APK contains a native Android/Compose app, chat and voice controllers, encrypted chat history, image/camera flow, direct Gemini and OpenRouter request paths, and early evolution/proposal/approval stores and classes. These are binary-level observations, not proof every feature works.

The GitHub default branch contains encoded source archive parts and CI workflows rather than a conventional checked-in Android project. The README still describes source upload/build preparation. The APK workflow reconstructs the archive in a temporary directory and applies build-time Kotlin/repository edits. This is not a clean reproducible source-to-release pipeline.

The APK does not establish authenticated connection to the JARVIS host, local-first inference routing, device pairing or a production-qualified learning loop.

Critical gaps:
1. Mobile is provider-centric, not a verified thin client of the trusted host.
2. Gemini/OpenRouter are called directly from the chat repository; provider abstraction, capability negotiation and tested fallback are insufficient.
3. JARVIS APK includes gemini-2.5-flash and the user sees HTTP 404. Root cause still requires the response body and source-level request inspection.
4. Encrypted local chat history exists, but host-wide, inspectable, provenance-aware memory is not demonstrated.
5. Proposal/evolution classes exist, but the complete experience-to-skill lifecycle is not proven.
6. Only a narrow set of preview-and-confirm Android actions was observed.
7. CI compilation/alignment/signature checks are not device QA, integration tests or security qualification.
8. Source archive must be restored and made canonical; build-time patches must become tracked changes or reproducible patch steps.
9. Threat model, pairing, key storage, network boundaries, tool scopes, sandbox and audit integrity need qualification.
10. Keep Windows host / GTX 1650 4 GB VRAM constraints in acceptance criteria.

## 8. Target architecture

~~~text
Android / Desktop / CLI / Messaging clients
                 |
       Authenticated client gateway
                 |
      Session + identity + policy layer
                 |
       Durable orchestrator / task graph
                 |
       +---------+----------+
       |         |          |
   Memory     Research    Planning
       |         |          |
       +---------+----------+
                 |
       Typed tool/capability broker
                 |
       +---------+----------+-----------+
       |                    |           |
   Local inference       Sandboxed   External
   Ollama/llama.cpp      execution   connectors
       |                    |           |
       +--------------------+-----------+
                 |
       Evaluation + audit + rollback
                 |
       Owner approval for privileged
       actions, skill promotion and
       any self-modification
~~~

Authority model:
- Observe: read only explicitly permitted sources.
- Propose: create plans, patches, skills and permission requests.
- Test: execute in isolated fixtures/sandboxes with synthetic or approved data.
- Approve: owner authorizes promotion, external access, tools and permissions.
- Deploy: only approved artifacts/configuration are promoted.
- Recover: failures trigger rollback and audit.

Model-generated text is not authorization. A skill cannot silently expand its permissions. Model switching cannot change the authority model.

## 9. Model strategy

Use a provider-neutral ModelProvider contract with provider/model ID, API version, endpoint, modalities, context limits, tool calling, structured output, streaming, quotas, cost, data-use policy, health-check and fallback eligibility.

Routing:
1. Local model if available and adequate.
2. Optional free cloud model if owner enabled provider and accepts data policy.
3. Paid provider only if owner explicitly configured billing and approved.
4. If no route is available, fail clearly; never silently incur charges.

Do not send sensitive memory, credentials, private files or personal records to free cloud tiers. Google's Gemini API pricing page says Free-tier content may be used to improve products.

## 10. Gemini repair decision — uploaded APK and Google docs

### Brahma Evo v1.0.1: exact selector strings

| Display label | Model ID |
|---|---|
| Gemini 1.5 Pro | gemini-1.5-pro |
| Gemini 2.5 Flash (Recommended) | gemini-2.5-flash |
| Gemini 2.5 Flash Lite | gemini-2.5-flash-lite |

Other embedded identifiers: gemini-1.5-flash, gemini-2.5-flash-preview-tts, gemini-3.8-flash-tts, gemini-flash-latest and gemini-flash-lite-latest. The APK contains a literal GenerateContent URL using gemini-flash-lite-latest. This proves an embedded endpoint/fallback path, not that every ID is selectable or is the current default.

### JARVIS v0.16.0: exact observed configuration

The compiled APK contains gemini-2.5-flash, the base prefix https://generativelanguage.googleapis.com/v1beta/models/, and a direct chat method named sendGemini.

### Current Google API guidance, checked 13 December 2026

- Gemini API pricing lists gemini-4-hydrogen with free standard input and output. Google describes it for everyday coding and agentic workflows with 1M-token context. Free-tier content may be used to improve Google products.
- The same page lists gemini-3.8-flash with free standard input/output. It is described for long-horizon software engineering, autonomous agents and complex workflows; documented capabilities include function calling, structured output and code execution.
- gemini-3.5-flash-lite is also listed with free standard input/output for high-volume agentic tasks, translation and simple processing.
- Google's Gemini API deprecation guidance says access to Gemini 2.5 models is restricted to projects that actively used them previously; new projects should use newer models. Google support has specifically explained that a new project with no prior gemini-2.5-flash usage can receive HTTP 404 / NOT_FOUND on generateContent even when the model appears in model metadata. This closely matches the user's symptom and makes project-level 2.5 eligibility the leading explanation, although the app's final URL and raw response body still need inspection. Thus gemini-2.5-flash is a poor default for new projects. See https://discuss.ai.google.dev/t/batch-api-every-gemini-2-5-flash-request-fails-with-code-5-requested-entity-was-not-found/182956 and https://discuss.ai.google.dev/t/gemini-api-models-list-returns-gemini-2-5-flash-with-generatecontent-support-but-generatecontent-returns-404-not-found/184047.
- Do not confuse Gemini Platform/Vertex model retirement dates with Gemini Developer API lifecycle. Our URL uses the Gemini Developer API.

### Recommendation

- Primary free cloud candidate to test: gemini-4-hydrogen, if it appears in the owner's AI Studio project and passes API smoke test.
- Fallback: gemini-3.8-flash.
- Lightweight fallback: gemini-3.5-flash-lite.
- Do not ship Gemini 2.5/1.5 models as defaults for new projects.
- TTS IDs must never be used for text-generation endpoints.

Canonical REST shape:

~~~http
POST https://generativelanguage.googleapis.com/v1beta/models/{MODEL_ID}:generateContent?key={API_KEY}
Content-Type: application/json
~~~

~~~json
{
  "contents": [
    {
      "role": "user",
      "parts": [{ "text": "Reply with OK." }]
    }
  ]
}
~~~

A 404 alone does not prove the model ID is the only problem. Capture Google's JSON error body, HTTP method, final URL with API key redacted, API version, model ID, project eligibility and request path. Never log the key. Diagnostic categories: 400 request/schema; 401/403 key/project/permission/billing/access; 404 model/path/resource; 429 quota/rate limit; 5xx provider failure. These are categories, not exhaustive guarantees.

Required tests:
1. Validate model IDs against an allowlisted registry; reject TTS, embedding and image IDs in text-chat route.
2. Construct URL in one canonical function; test slash, model ID and :generateContent.
3. Redact API keys from logs, crash reports and diagnostics.
4. Add timeouts and bounded jittered retries for 429/5xx only; no blind retry on 400/401/403/404.
5. Parse Google's JSON error body and show safe actionable diagnostics.
6. Add a Test Connection button.
7. Support owner-selected primary/fallback models and report which answered.
8. Keep cloud provider opt-in and explain Free-tier data-use terms.
9. Unit-test URL construction/response parsing; live-test only with owner-provided key, never repository/CI secrets.

## 11. Iteration roadmap

| Gate | Work | Acceptance evidence |
|---|---|---|
| G0 Source recovery | Verify SHA256 parts, restore normal source tree, canonicalize build patches | Reproducible source artifact and clean build |
| G1 Provider reliability | Provider contract, Gemini Hydrogen/3.8 Flash/3.5 Flash-Lite registry, diagnostics/fallback | Unit tests and owner-approved live smoke test; no secret logs |
| G2 Host gateway | Authenticated pairing, private network boundary, revocation and device identity | Pair/revoke/reconnect, replay and unauthorized-client tests |
| G3 Memory | Working/session/episodic/semantic/project layers and provenance | Retrieval, correction/deletion and continuity tests |
| G4 Planning/execution | Durable task graph, typed tools, approvals, sandbox and recovery | Resume/rollback and denied-action tests |
| G5 Learning | Experience review, skill proposal, test harness, owner-approved promotion | Regression suite; no self-promotion |
| G6 Multimodal/mobile | Voice, camera, notifications and least-privilege adapters | Realme XT permission, battery, network and lifecycle tests |
| G7 Release | Observability, evaluation, supply-chain checks, signed release | Release checklist, device matrix and security review |

## 12. Explicit non-goals

- Do not copy Brahma Evo's broad Android permission footprint.
- Do not allow arbitrary shell commands on the owner's host.
- Do not merge JARVIS Ω and CELESTIA Ω identities/roadmaps.
- Do not install every framework or run competing orchestrators.
- Do not assume marketing or APK strings prove a feature works.
- Do not make paid APIs/subscriptions/cloud hosting mandatory.
- Do not ship Gemini 2.5 Flash as the new default.
- Do not merge or deploy unreviewed code, keys, permissions or self-modification changes.

## 13. Research sources

- Gemini API pricing: https://ai.google.dev/gemini-api/docs/pricing
- Gemini API deprecations: https://ai.google.dev/gemini-api/docs/deprecations
- Gemini 3.8 Flash: https://docs.cloud.google.com/gemini/platform/models/gemini/3-8-flash
- Google ADK: https://github.com/google/adk-docs
- OpenAI Agents SDK: https://openai.github.io/openai-agents-python/
- Microsoft Agent Framework: https://learn.microsoft.com/en-us/agent-framework/
- Hermes Agent: https://hermesagent.com/docs
- Letta: https://docs.letta.com/concepts/stateful-agents
- Mem0: https://github.com/mem0ai/mem0
- OpenClaw: https://github.com/openclaw/openclaw
- Goose: https://github.com/block/goose
- LangGraph: https://docs.langchain.com/oss/python/langgraph/overview
- OpenHands: https://github.com/All-Hands-AI/OpenHands
- Pydantic AI: https://ai.pydantic.dev/
- Ollama: https://ollama.com/
- llama.cpp: https://github.com/ggml-org/llama.cpp

Research caveat: project docs and repository descriptions identify ideas and advertised capabilities, not independent benchmark results. Before adopting a runtime, perform source-level audit, dependency/license review, threat model, hardware test and task-specific benchmark.

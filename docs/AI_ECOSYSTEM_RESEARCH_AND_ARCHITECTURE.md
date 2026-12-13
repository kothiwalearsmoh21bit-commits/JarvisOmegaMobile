# JARVIS Ω — AI ecosystem research and architecture decisions

**Research snapshot:** 13 December 2026  
**Scope:** JARVIS Ω and JARVIS Ω Mobile. This is a curated survey of leading public agent runtimes, orchestration frameworks, memory systems, research harnesses, workflow platforms, local inference engines, protocols, and model providers. It is not a claim to enumerate every AI project on the internet.

## Executive decision

Do not replace JARVIS Ω with a single third-party agent framework. Preserve the existing Python 3.12 core and its approved architecture. Adopt proven components and patterns behind stable internal interfaces. JARVIS Ω remains the owner-governed, local-first personal intelligence system; JARVIS Ω Mobile remains a companion/control surface.

The target architecture is:

1. **Identity and policy plane** — owner identity, consent, capability grants, deny-by-default policy, audit and emergency stop.
2. **Model gateway** — provider-neutral model registry, health checks, capability metadata, routing, quotas, lifecycle/deprecation awareness, and explicit cost policy.
3. **Cognitive runtime** — durable mission state machine with deterministic steps, model-driven steps, checkpoint/resume, cancellation and human approval interrupts.
4. **Memory fabric** — working, episodic, semantic, procedural and owner-profile memory with provenance, retention, correction and deletion workflows.
5. **Skill/tool fabric** — versioned skills and typed tools, manifests, capability scopes, sandbox execution, tests, approvals and rollback.
6. **Research and knowledge** — source collection, claim/evidence ledger, conflict detection, citations, synthesis and reproducible research artifacts.
7. **Execution adapters** — browser, files, code, desktop, Android, messaging, smart home and later robotics, each behind a permissioned adapter.
8. **Observability and evaluation** — event traces, budgets, test suites, failure analysis, benchmarks and regression gates.
9. **Surfaces** — desktop, mobile, voice and messaging clients connected to the trusted host through authenticated encrypted transport.

## Ecosystem survey

| Project / family | What it is good at | Architecture idea worth adopting | What not to copy blindly |
|---|---|---|---|
| OpenClaw | Always-on personal agent, gateway, channels, skills, schedules and device nodes | One authenticated host gateway; sessions; channel adapters; heartbeat/scheduler; portable skills | A permissive tool surface or cloud model dependency as the default |
| Hermes Agent (Nous Research) | Persistent user model, skill creation and refinement, cross-session recall, subagents, messaging gateway | Experience-to-skill learning loop; procedural memory; isolated bot profiles; provider independence | Unreviewed autonomous skill promotion or assuming low VPS cost equals local privacy |
| DeerFlow 2.x | Long-horizon research and execution, lead agent, subagents, memory, skills, sandbox and gateway | Supervisor/subagent pattern; per-thread sandbox; durable research artifacts; long-running task control | Adopting a whole super-agent stack where our core already exists |
| OpenHands | Software engineering agents and sandboxed coding workflows | Runtime/sandbox boundary; event-based execution; explicit workspace isolation; reproducible task evaluation | Giving a coding agent unrestricted host access |
| Agent Zero | Transparent agent loop, plugin tools, multi-agent delegation, project isolation and workspace snapshots | Inspectable prompts/tools; project-scoped state; snapshots and rollback | Treating prompt transparency as a substitute for OS-level security |
| LangGraph | Stateful agent/workflow orchestration, checkpointing, streaming and human-in-the-loop | Graph/state-machine execution; durable checkpoints; pause/inspect/edit/resume | Framework lock-in or adding graph machinery to simple deterministic functions |
| Microsoft Agent Framework | Agent/workflow orchestration, middleware, provider support, telemetry and HITL | Typed middleware; explicit workflow graphs; session state; observability | Azure/Foundry hosting assumptions or adding .NET rewrite pressure |
| Letta | Stateful agents and long-lived memory | Memory as an explicit editable system; agent state separated from chat transcript | Outsourcing the user's only copy of memory to a hosted service |
| Mem0 / Zep / Cognee family | Memory extraction, retrieval, temporal/user knowledge and graph-oriented recall | Modular memory extraction/retrieval interfaces and measured memory quality | Treating retrieved memories as trusted instructions; provenance and consent remain mandatory |
| Dify | LLM app platform, model management, RAG, agent workflows and observability | Admin-friendly workflow/RAG studio as an optional subsystem | Replacing JARVIS cognition with an app-builder product |
| n8n | Integration workflows, triggers, connectors and scheduled automation | Use as an optional integration/automation adapter behind policy checks | Letting an external workflow engine bypass JARVIS approvals |
| Ollama | Local model serving, streaming, tool calling and structured outputs | Simple local inference endpoint and model lifecycle adapter | Assuming every local model has equivalent tool-use quality |
| llama.cpp | Efficient GGUF inference and hardware-level control | Low-level local inference path with quantization/offload controls | Making mobile clients responsible for heavy inference |
| MCP | Standardized tool/resource/prompt integration | Typed tool discovery with allowlists and per-tool authorization | Treating tool metadata as proof that a tool is safe |
| A2A | Agent-to-agent interoperability | Explicit agent identity, task handoff and status contracts | Unauthenticated agent-to-agent execution |
| Agent Skills / SKILL.md ecosystem | Portable procedural instructions and task recipes | Versioned, portable skills with tests and manifests | Loading untrusted community skills without review |

### Important source distinctions

- OpenClaw describes a host gateway that serves channels and companion clients, with agent runtime, tools, sessions, skills and scheduled turns.
- Hermes documents a learning loop that creates reusable skills, persistent memory, cross-session search and provider switching.
- DeerFlow 2.0 describes a lead agent orchestrating subagents, memory, sandboxed execution and skills for tasks lasting minutes to hours.
- LangGraph emphasizes durable execution, state persistence and human-in-the-loop interrupts.
- Microsoft Agent Framework adds typed workflows, middleware, session state, telemetry and provider flexibility.
- Letta is explicitly focused on stateful agents with advanced memory.
- Dify and n8n are useful workflow/integration products, not a replacement for the JARVIS owner-governance core.
- Ollama provides local APIs with tool calling and structured outputs; model capabilities still need per-model qualification.

## Model strategy

JARVIS must not bind its identity or cognition to one model provider. Keep model selection separate from mission state, memory, tools and policy.

### Model gateway contract

Every model entry should record:

- provider and canonical model ID;
- display name and model family;
- lifecycle status, release date, deprecation/retirement date and replacement;
- modalities and maximum input/output context;
- tool/function calling, structured output, streaming and reasoning support;
- local/cloud classification and endpoint;
- cost class (local, verified-free-tier, paid, unknown);
- data handling/privacy terms and whether provider may use submitted content;
- project/account eligibility and last successful health check;
- supported API methods and provider-specific request options.

### Routing policy

1. Prefer qualified local models on the trusted host.
2. Use a verified free cloud model only when the owner has enabled that provider and accepted its data terms.
3. Never silently route to paid inference or a provider with unknown cost.
4. Keep provider credentials on the trusted host where possible; mobile stores pairing credentials, not long-lived provider API keys.
5. Route by task capability and evaluation score, not model branding.
6. Use bounded retries only for transient failures. Never repeatedly retry invalid credentials, retired models or malformed requests.
7. Keep a fallback chain, but require the same privacy and cost policy for every fallback.
8. Log provider/model/version and latency, but never log API keys or sensitive prompt contents by default.

## JARVIS-specific architecture choices

### Adopt

- **OpenClaw:** host gateway + companion-client boundary, channel/session routing, scheduled heartbeat concept.
- **Hermes:** closed learning loop from experience to candidate skill, procedural memory and cross-session user model.
- **DeerFlow:** long-horizon supervisor, subagents, isolated execution sandboxes and research task artifacts.
- **LangGraph / Microsoft Agent Framework:** durable state transitions, checkpoint/resume, typed workflow edges, interrupts, middleware and traces. Implement the smallest compatible pattern in the existing Python core; do not rewrite the core solely to adopt a framework.
- **Letta / memory systems:** explicit memory objects, editable memory, provenance, retrieval evaluation and separate episodic/semantic/procedural stores.
- **OpenHands / Agent Zero:** sandboxing, workspace isolation, snapshots, diff review and rollback for code or file operations.
- **MCP / A2A / Agent Skills:** protocol adapters at the edge, with local policy enforcement before any action.

### Reject or defer

- Unrestricted autonomous shell, file, SMS, call, browser or accessibility actions.
- Broad Android permissions granted by default.
- Cloud-only memory or cloud-only cognition.
- Automatic self-modification of the running core.
- Unbounded recursive agents or uncontrolled agent spawning.
- Silent model/provider fallback that can incur charges or disclose private data.
- A full rewrite in Rust, TypeScript, .NET or a new framework.
- UI/branding work ahead of core reliability, pairing, memory and execution safety.

## Required acceptance gates

A capability is not considered implemented merely because a class, screen, prompt or endpoint exists.

- **GOV:** owner identity, deny-by-default, least privilege, explicit approvals, revocation, emergency stop and tamper-evident audit.
- **MODEL:** provider contract tests, model lifecycle checks, capability probes, free/paid policy and fallback tests.
- **MISSION:** durable checkpoints, crash recovery, bounded budgets, cancellation and resumable approval waits.
- **MEMORY:** provenance, user correction, retention, search quality, export and verified deletion behavior.
- **SKILL:** manifest, declared permissions, static checks, sandbox tests, versioning, owner approval and rollback.
- **RESEARCH:** source traceability, claim-evidence mapping, conflict handling and reproducible reports.
- **EXECUTION:** isolated adapters, scoped capabilities, preview/dry-run, postcondition checks and rollback where possible.
- **MOBILE:** authenticated pairing, TLS, device revocation, minimal permissions, safe background behavior and real-device QA.
- **RELEASE:** reproducible source build, tests, dependency/license review, signed release artifact and SBOM.

## Phased iteration order

1. Restore the complete conventional source tree and make the APK build reproducible without CI-only source rewriting.
2. Fix and test the Gemini provider migration; build a provider/model registry and useful error taxonomy.
3. Keep the phone as a thin companion and implement authenticated encrypted pairing to the trusted JARVIS host.
4. Add durable mission execution and event traces to the existing core.
5. Unify memory into provenance-aware, user-editable memory services.
6. Introduce a signed/versioned skill format and isolated skill test runner.
7. Add long-horizon research and subagents with explicit budgets and approval gates.
8. Expand voice, vision, browser, desktop, Android and messaging adapters one permissioned capability at a time.
9. Establish automated evaluations, failure injection, recovery tests and release qualification.

## Research references

- OpenClaw runtime architecture: https://github.com/openclaw/openclaw/blob/main/docs/agent-runtime-architecture.md
- Hermes Agent: https://github.com/NousResearch/hermes-agent
- DeerFlow architecture: https://github.com/bytedance/deer-flow/blob/main/docs/ARCHITECTURE.md
- OpenHands: https://github.com/All-Hands-AI/OpenHands
- Agent Zero architecture: https://github.com/agent0ai/agent-zero/blob/main/knowledge/main/about/architecture.md
- LangGraph overview: https://github.com/langchain-ai/docs/blob/main/src/oss/langgraph/overview.mdx
- Microsoft Agent Framework: https://github.com/microsoft/agent-framework
- Letta: https://github.com/letta-ai/letta
- Dify: https://github.com/langgenius/dify
- Ollama API: https://github.com/ollama/ollama/blob/main/docs/api.md
- Gemini model lifecycle: https://docs.cloud.google.com/gemini/platform/models/model-versions
- Gemini API pricing: https://ai.google.dev/gemini-api/docs/pricing

## Evidence limitation

This document is an ecosystem and architecture synthesis based on public project documentation and the current JARVIS Ω Mobile APK/repository evidence. It does not claim that JARVIS already implements the proposed architecture, nor that every surveyed project has been exhaustively audited at source level. The encoded Android source archive must be recovered and inspected before code-level changes are proposed.


## Additional frontier-agent and protocol survey

The landscape is broader than open-source personal agents. The following proprietary/provider SDKs and open protocols provide useful design patterns, but JARVIS must retain a provider-neutral core.

| System | Distinctive capabilities | JARVIS use |
|---|---|---|
| OpenAI Agents SDK | Agent loop, tools, handoffs, guardrails, sessions, MCP, sandbox agents, human review and tracing | Reference for small agent primitives, policy guardrails and run tracing |
| Anthropic Claude Agent SDK | Claude Code harness exposed as a library; built-in file/shell/browser tools, hooks, permissions, sessions, subagents and MCP | Reference for hooks, permission modes and tool/session boundaries; do not couple JARVIS to Claude |
| Google ADK / Gemini CLI | LLM agents plus deterministic sequential/parallel/loop workflow agents; callbacks, evaluation, extensions, MCP, hooks, skills and policy engine | Reference for deterministic workflow agents and lifecycle hooks around model/tool calls |
| CrewAI | Flow-first stateful process control, with crews of role-specialized agents for complex subtasks; checkpointing and human triggers | Use explicit flows to control when agent collaboration is justified |
| Claude / GPT / Gemini hosted agent products | Managed execution and hosted sandboxes can reduce deployment burden | Optional remote execution only after data, cost, identity and policy review |
| Deep Agents / agent harnesses | Planning, subagents, filesystem tools and context management on top of orchestration runtimes | Reference for mission decomposition and context management |

### Protocol and memory standards

- **MCP** is a standardized host/client/server protocol for tools, resources and prompts. Its specification explicitly calls for user consent, clear tool visibility and a human ability to deny tool invocations. JARVIS should use MCP as an adapter protocol, never as its authorization system.
- **A2A** standardizes discovery and task collaboration between independent agents using agent cards, messages, tasks, artifacts, streaming and asynchronous status. JARVIS should add A2A only at a controlled inter-agent boundary with authenticated identities and least-privilege task scopes.
- **Mem0** demonstrates layered conversation/session/user memory, extraction and retrieval, entity linking, temporal signals and hybrid retrieval. JARVIS should implement a self-hosted equivalent only after evaluating memory quality, data provenance and deletion semantics.
- **Graphiti / temporal knowledge graphs** preserve when facts became valid and the episodes that produced them. This is a strong reference for JARVIS's long-lived project and evolving-world knowledge, provided every fact retains provenance and correction history.
- **Gemini CLI extensions** package MCP servers, context, commands, hooks, subagents and skills. Its hooks can validate or block tool arguments and record interactions. JARVIS should adopt lifecycle interception as a policy enforcement pattern.

## Model families and routing philosophy

The model market changes too quickly for a fixed "best model" list to be a durable architecture. JARVIS should qualify model families through a model registry and repeatable task evaluations.

Families to keep provider adapters for, when desired and permitted:
- Hosted frontier reasoning/coding: OpenAI GPT, Anthropic Claude, Google Gemini, xAI Grok, DeepSeek, Moonshot Kimi, Alibaba Qwen, Z.ai GLM and Mistral.
- Open-weight/local families: Qwen, Gemma, Llama, Mistral, DeepSeek, Phi and gpt-oss.
- Specialized models: speech recognition, text-to-speech, embeddings, rerankers, vision, image generation and real-time audio/video.

No family should be hard-wired as JARVIS identity. The chosen model is a replaceable reasoning engine; identity, memory, tools, permissions, mission state and user authority belong to JARVIS.

For every candidate model, run a fixed evaluation suite covering:
1. General instruction following and truthfulness.
2. Multi-step planning and recovery after tool failure.
3. Tool-call schema accuracy and refusal behavior.
4. Code generation, tests and patch quality.
5. Research synthesis with source attribution and uncertainty.
6. Memory extraction, conflict resolution and temporal recall.
7. Multimodal tasks required by the product.
8. Latency, memory footprint, context use and cost.
9. Prompt-injection resistance and policy compliance.
10. Local deployment feasibility and license/terms.

## Architecture decision records proposed by this survey

- **ADR-AI-01 — Model/provider independence:** accepted in principle. Use provider adapters and a versioned model catalog.
- **ADR-AI-02 — Durable mission runtime:** proposed. Implement resumable, checkpointed mission state transitions in the existing Python core before choosing a framework dependency.
- **ADR-AI-03 — Skills as governed procedural memory:** proposed. Portable SKILL.md plus a machine-readable manifest, permissions, tests, signature/hash, version, owner approval and rollback.
- **ADR-AI-04 — Memory provenance:** proposed. Every derived memory points to source episodes, extraction model/version, confidence, time interval, scope and correction/deletion state.
- **ADR-AI-05 — Protocol boundary:** proposed. MCP for tool/resource adapters; A2A for explicitly authorized agent-to-agent tasks; neither protocol grants permission by itself.
- **ADR-AI-06 — Execution sandbox:** proposed. Separate untrusted code/browser/file execution from the privileged host, with scoped workspace mounts, network policy, resource limits and snapshots.
- **ADR-AI-07 — Minimal agent count:** accepted as a design principle. Prefer one orchestrator and deterministic subroutines; spawn specialist agents only for genuinely parallel, bounded work.

## Further primary references

- OpenAI Agents SDK: https://openai.github.io/openai-agents-python/
- OpenAI agent orchestration: https://developers.openai.com/tracks/building-agents
- Anthropic Claude Agent SDK overview: https://code.claude.com/docs/en/agent-sdk/overview
- Google Agent Development Kit: https://github.com/google/adk-docs
- Gemini CLI extensions: https://github.com/google-gemini/gemini-cli/blob/main/docs/extensions/index.md
- Gemini CLI hooks: https://github.com/google-gemini/gemini-cli/blob/main/docs/hooks/index.md
- CrewAI: https://github.com/crewAIInc/crewAI
- Mem0: https://github.com/mem0ai/mem0
- Graphiti: https://github.com/getzep/graphiti
- MCP specification: https://github.com/modelcontextprotocol/modelcontextprotocol/tree/main/docs/specification
- A2A specification: https://github.com/a2aproject/A2A/blob/main/docs/specification.md

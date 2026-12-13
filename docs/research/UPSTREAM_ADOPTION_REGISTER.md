# JARVIS Ω Upstream Adoption Register

This register tracks ideas found during public GitHub research. A project is a reference, not an automatic dependency or endorsement.

| Source | Candidate subsystem | Adoption state | Gate before code reuse |
|---|---|---|---|
| openclaw/openclaw | Host gateway and companion protocol | Architecture reference | Review security model, network exposure, telemetry, license, current APIs |
| zeroclaw-labs/zeroclaw | Provider routing, fallback, tool receipts, SOP events | Architecture reference | Windows/i5/GTX1650 feasibility and sandbox compatibility benchmark |
| nearai/ironclaw | Capability-secured WASM tools, secret broker | Security reference | Threat model, WASM runtime size/performance, Windows support review |
| NousResearch/hermes-agent | Experience-to-skill learning, scheduler, cross-session retrieval | Research reference | Skill approval/rollback gate, inspect exact license and code |
| bytedance/deer-flow | Long-horizon task orchestration and resumable subagents | Research reference | Measure memory/storage/network overhead; keep only needed graph mechanisms |
| langchain-ai/langgraph | Durable graph state and interrupt/resume | Selective library candidate | Compare with small in-house state machine; avoid unnecessary framework lock-in |
| mem0ai/mem0 | Memory extraction and retrieval | Benchmark candidate | Verify local-only mode, privacy, provenance, migration/export, resource usage |
| getzep/graphiti | Temporal entity/relation memory | Later experiment | Requires meaningful chronology benchmark; not a v1 dependency |
| moltis-org/moltis | Integrated personal agent host | Architecture reference | Compare packaging, Windows service, single-user security and license |
| sannabotdev/sannabotapp | Voice-first Android interaction and UI actions | Mobile reference | Inspect permissions, data handling, upstream license, Android compatibility |
| judejulius/jarvis | Android speech/wake/barge-in patterns | Research only | GPL-3.0 compatibility review before code reuse |

## Adoption rule
No upstream code is copied merely because a README advertises a feature or a repository has many stars. Each adoption needs an exact source file/commit review, license and notice review, dependency/security scan, tests, a hardware benchmark and an integration/rollback plan.

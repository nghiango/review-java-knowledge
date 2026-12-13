# AI-Powered Development Track (`ai-apps`)

A **docs-first discipline track** for Java developers who build AI-powered software — using
models like Claude, Codex, Gemini, and agentic tools such as Devin, and integrating LLM
capabilities into Spring applications.

Unlike version tracks (`java25-boot4`, `kotlin`), this track teaches a *domain*, not a stack
delta: it assumes the Java/Spring baseline and covers the AI engineering surface a backend
developer actually needs — from calling an LLM API to running agentic workflows in production.

## Topics

| # | Topic | What it covers | Module |
|---|---|---|---|
| 40 | [LLM Integration](llm-integration/index.md) | Calling LLM APIs from Java/Spring: providers, auth, retries, streaming, cost control | `40-llm-integration` |
| 41 | [Prompt Engineering](prompt-engineering/index.md) | System/user prompts, few-shot, instruction design, output shaping | docs (uses 40) |
| 42 | [Context Engineering](context-engineering/index.md) | Context windows, token budgets, assembling relevant state per call | docs (uses 40) |
| 43 | [Embeddings](embeddings/index.md) | Embedding models, similarity, vector storage and search | `41-embeddings` |
| 44 | [RAG](rag/index.md) | Retrieval-augmented generation: chunking, retrieval, grounding, citations | `42-rag` |
| 45 | [Tool Calling](tool-calling/index.md) | Function calling, structured tool use, schemas, error handling | `43-tool-calling` |
| 46 | [MCP](mcp/index.md) | Model Context Protocol: servers, clients, Spring integration | docs (uses 43) |
| 47 | [AI Workflows](ai-workflows/index.md) | Chained LLM steps, pipelines, routing, deterministic orchestration | docs |
| 48 | [AI Agents](ai-agents/index.md) | Agent loops, planning, tool use, guardrails, human-in-the-loop | docs (uses 43) |
| 49 | [AI Design Patterns](ai-design-patterns/index.md) | Patterns for LLM features: routing, reflection, evaluator-optimizer | docs |
| 50 | [Production AI](production-ai/index.md) | Latency, cost, evals-in-prod, fallbacks, observability for LLM features | docs |
| 51 | [AI System Design](ai-system-design/index.md) | Designing AI-powered systems end-to-end for interviews and reviews | docs |

## Status

All 12 topics have full page sets. Runnable code lives in
`tracks/ai-apps/modules/` — a hexagonal `LlmPort`/`EmbeddingPort` with **Spring AI
(1.1.2), LangChain4j (1.23.0), and deterministic mock adapters** selected by
`lab.ai.provider` (default `mock`, so tests run with no API key):

- `40-llm-integration` — chat port, 3 adapters, `AssistantService`, plus the
  `naive-chat-client` broken example + `RefactoredAssistantService` fix
- `41-embeddings` — embedding port, 3 adapters, `Similarity` + `SemanticSearch`
- `42-rag` — `RagService` composing both ports (retrieve → ground → generate → cite)
- `43-tool-calling` — `Tool` registry + `ToolCallingService` bounded tool loop

Verify: `cd tracks/ai-apps && ../../gradlew build compileBrokenExamples`.

## Related

- [Tracks overview](../index.md)
- [AI Engineering track](../ai-engineering/index.md)
- [Curriculum — AI tracks](../../spec/curriculum.md#ai-tracks)

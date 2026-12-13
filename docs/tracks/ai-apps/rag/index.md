# Retrieval-Augmented Generation (RAG)

Grounding an LLM's answers in retrieved documents: chunk, embed, store, retrieve, cite —
and where each stage actually fails.

!!! info "Discipline track"
    This is an `ai-apps` track topic with a runnable module —
    `tracks/ai-apps/modules/42-rag/` — the capstone of the hexagonal pattern: it composes
    the `EmbeddingPort` (module 41) and `LlmPort` (module 40) into a grounded-answer service,
    fully testable against the two mock adapters with no API key.

- [Concepts](concepts.md) — the pipeline, grounding, citations, where RAG fails
- [Interview questions](questions.md)
- [Code review](code-review.md) · [Solutions](solutions.md)
- [Tests](tests.md) · [Production](production.md) · [Exercises](exercises.md)

## Related

- [Embeddings](../embeddings/index.md) — the retrieval half
- [LLM Integration](../llm-integration/index.md) — the generation half
- [Context Engineering](../context-engineering/index.md)
- [ai-apps track overview](../index.md)

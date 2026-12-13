# RAG — Solutions

!!! info "Discipline track (`ai-apps`)"

No broken example `SOLUTION.md` yet — the correct reference is `42-rag`'s `RagService`:

- **Retrieve** — `SemanticSearch.search` (batched `embedAll`, top-K cosine rank)
- **Ground** — sources delimited `<source N>`, numbered, system prompt says "ONLY the provided
  context / say you don't know / cite"
- **Generate** — `temperature 0.0`, answer returns `content` + `sources`
- **Testable** — the whole pipeline runs on `MockEmbeddingAdapter` + `MockLlmAdapter`, and
  `calls()` proves retrieved chunks reach the prompt

## Related

- [RAG overview](index.md)
- [Concepts](concepts.md)

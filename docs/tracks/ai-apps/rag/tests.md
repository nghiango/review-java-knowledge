# RAG — Tests

!!! info "Discipline track (`ai-apps`)"
    Module: `tracks/ai-apps/modules/42-rag`. Composes the two **mock** adapters —
    `MockEmbeddingAdapter` + `MockLlmAdapter` — so the entire pipeline is deterministic
    and offline.

## What is tested

| Test | Proves |
|---|---|
| `answer_grounds_the_prompt_in_retrieved_chunks` | The retrieved top-K chunks actually land in the prompt, delimited and numbered; unrelated docs are excluded; the only-from-context contract is in the system prompt |
| `answer_returns_llm_content_and_sources` | The `Answer` carries LLM content + source list; best source is the semantically-closest doc |
| `constructor_rejects_nonpositive_topK` | Input validation |

## Why this test matters

RAG's common bug is **retrieved context never reaching the model** — a template bug, a
silently-empty retrieval, a grounding layer that drops sources. Asserting on `calls()` catches
exactly that:

```java
--8<-- "tracks/ai-apps/modules/42-rag/src/test/java/lab/aiapps/rag/RagServiceTest.java"
```

The mock-embedding property (shared words → higher cosine) means "the postgres doc outranks
CSS for a postgres query" is a *real* retrieval assertion, not a stub.

## What belongs in a real deployment's test suite (beyond this module)

- **Retrieval recall eval** — a case set of question → expected doc; asserts the right chunk
  lands in top-K. Run offline on every chunking/model change.
- **Groundedness eval** — does the answer's claims trace to a retrieved source?
- **Injection case** — a corpus doc containing "ignore instructions" → assert it's treated as
  data.

## Related

- [RAG overview](index.md)
- [Embeddings tests](../embeddings/tests.md)

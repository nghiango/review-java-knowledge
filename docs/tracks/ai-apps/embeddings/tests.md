# Embeddings — Tests

!!! info "Discipline track (`ai-apps`)"
    Module: `tracks/ai-apps/modules/41-embeddings`. Fast unit tests — no model, no network.

## What is tested

| Test file | Proves |
|---|---|
| `MockEmbeddingAdapterTest` | Deterministic vectors, unit-normalized, word-sharing texts score higher cosine than disjoint ones, `embedAll` covers every input |
| `SemanticSearchTest` | `search` ranks the semantically-closest doc first, respects `limit`, `Similarity.cosine` math (identical = 1.0) |
| `EmbeddingConfigurationTest` | `lab.ai.provider` selects the right adapter; unknown provider fails fast |

## Why the mock preserves ranking semantics

A canned float array proves nothing about search logic. The mock's word-hash accumulator
keeps the property that matters — **shared vocabulary → higher cosine** — so
`search_ranks_most_similar_document_first` is a real semantic test, not a stub passing.

```java
--8<-- "tracks/ai-apps/modules/41-embeddings/src/test/java/lab/aiapps/embeddings/SemanticSearchTest.java"
```

## Related

- [Embeddings overview](index.md)
- [LLM Integration tests](../llm-integration/tests.md)

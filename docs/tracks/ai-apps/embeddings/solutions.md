# Embeddings — Solutions

!!! info "Discipline track (`ai-apps`)"

No broken example `SOLUTION.md` yet — the correct reference is `41-embeddings` itself:

- **Port** — `EmbeddingPort` keeps SDK types out of the domain (`float[]` in, `float[]` out)
- **Batching** — `embedAll` is the corpus-indexing path; `SemanticSearch` batches once per query
- **Mock** — `MockEmbeddingAdapter` preserves ranking semantics for real tests
- **Selection** — `lab.ai.provider` property, `mock` default
- **Math** — `Similarity.cosine` validates dimensions and handles zero vectors

## Related

- [Embeddings overview](index.md)
- [Concepts](concepts.md)

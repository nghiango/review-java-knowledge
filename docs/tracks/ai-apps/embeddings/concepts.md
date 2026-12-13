# Embeddings Concepts

!!! info "Discipline track (`ai-apps`)"
    Module: `tracks/ai-apps/modules/41-embeddings` (package `lab.aiapps.embeddings`).

## 1. What an embedding is

An embedding model maps text to a fixed-length vector of floats (OpenAI's `text-embedding-3-*`
→ 1536 or 3072 dims). The model is trained so that **semantically similar texts land in nearby
directions** — "postgres connection pool" and "database pool sizing" score high together even
though they share no words. That's the entire trick: *meaning becomes geometry*.

```mermaid
flowchart LR
    T1["'database connection pool'"] --> EM["embedding model"] --> V1["[0.12, -0.87, …] 1536 floats"]
    T2["'pool sizing for postgres'"] --> EM --> V2["[0.15, -0.81, …]"]
    T3["'css grid layout'"] --> EM --> V3["[0.91, 0.02, …]"]
    V1 & V2 --> C["cosine ≈ 0.85 (close)"]
    V1 & V3 --> C2["cosine ≈ 0.10 (far)"]
```

## 2. Similarity = cosine, almost always

```java
--8<-- "tracks/ai-apps/modules/41-embeddings/src/main/java/lab/aiapps/embeddings/app/Similarity.java"
```

- Cosine measures **direction**, not magnitude — text length doesn't distort it.
- Most embedding models return unit-normalized vectors, so cosine = dot product (cheaper).
- Euclidean distance is the alternative; for normalized vectors it ranks identically.
- Scores are *relative*, not absolute — a 0.9 threshold means nothing across models or corpora.
  Rank, don't threshold, unless you've calibrated.

## 3. The port — same hexagonal shape as the LLM

```java
--8<-- "tracks/ai-apps/modules/41-embeddings/src/main/java/lab/aiapps/embeddings/port/EmbeddingPort.java"
```

The domain sees `float[]`, never an SDK `Embedding`/`EmbeddingResponse`. Selection is the same
`lab.ai.provider` property — `mock` (default), `spring-ai`, `langchain4j`.

**The mock is genuinely useful here**, not just a stub: `MockEmbeddingAdapter` hashes each
word into a signed accumulator over 64 dimensions and normalizes. Texts sharing words score
high cosine; disjoint texts score near zero — so tests can assert *ranking semantics* (the
postgres doc beats the CSS doc for a postgres query) deterministically, with no key.

## 4. Batching is not optional

`embedAll` exists as a first-class method because per-text calls are the #1 embeddings mistake:

- **Round trips** — embedding a 10k-doc corpus one at a time is 10k HTTP calls vs ~50 batched.
- **Rate limits** — embedding endpoints count requests *and* tokens; batching halves the risk.
- **Cost** — same tokens either way, but batching avoids per-request overhead.

Corpus indexing is a **batch job**: embed once, store vectors, embed only the query at search
time. Never re-embed the corpus per query.

## 5. The semantic-search shape every feature shares

```java
--8<-- "tracks/ai-apps/modules/41-embeddings/src/main/java/lab/aiapps/embeddings/app/SemanticSearch.java"
```

Embed-once / embed-query / rank-by-cosine is the skeleton under dedup detection, "similar
tickets", doc search, recommendation, and the retrieval half of [RAG](../rag/index.md). The
in-memory list is a stand-in for a real vector index (pgvector, Qdrant, Redis vector sets) —
swap the store, keep the port.

## 6. Practical rules

- **Chunk before embedding.** Embeddings degrade on long, mixed-topic text; chunk docs at
  semantic boundaries (~200–500 tokens) with slight overlap.
- **Same model for corpus and query** — vectors from different models are not comparable.
- **Model swap = reindex** — a new model's vector space is unrelated; you can't mix vectors.
- **Dimensions are a cost dial** — OpenAI's `dimensions` param truncates vectors; fewer dims =
  less storage, slightly worse recall.
- **Metadata filters first** — pre-filter by tenant/date/type, then rank; don't rank the world.

## Related

- [Embeddings overview](index.md)
- [Questions](questions.md)
- [RAG concepts](../rag/index.md)

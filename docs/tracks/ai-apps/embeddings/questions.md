# Embeddings — Interview Questions

!!! info "Discipline track (`ai-apps`)"
    Answers reference [concepts](concepts.md) and `modules/41-embeddings`.

## Q1. What is an embedding, in one sentence, and why does it make "similar meaning" searchable?

**Basic** — [concepts](concepts.md#1-what-an-embedding-is)

??? answer "Reveal"

    A model maps text to a fixed-length float vector trained so that semantically similar
    texts point in similar directions. "Similar meaning" becomes a cosine-similarity
    computation — geometry you can index and rank — instead of keyword matching that misses
    synonyms and paraphrase.

    Follow-up: *"Why not just full-text search?"* — FTS matches tokens; embeddings match
    intent. "How do I scale Postgres connections" matches "connection pool tuning" with no
    shared words.

## Q2. Cosine similarity vs Euclidean distance for embeddings — which and why?

**Intermediate** — [concepts](concepts.md#2-similarity-cosine-almost-always)

??? answer "Reveal"

    Cosine — it measures direction, not magnitude, so document length and magnitude noise
    don't distort similarity. Most providers return unit-normalized vectors, reducing cosine
    to a dot product. For normalized vectors Euclidean ranks identically anyway; cosine is the
    convention and cheaper.

    Deeper point: scores are *relative*. There's no universal "similar enough" threshold —
    rank top-K and let downstream decide, or calibrate a threshold per model+corpus.

## Q3. How do you test embedding-dependent code without calling a model?

**Intermediate** — [concepts](concepts.md#3-the-port-same-hexagonal-shape-as-the-llm)

??? answer "Reveal"

    Put embeddings behind a port and use a **deterministic mock embedding**, not a canned
    response. `MockEmbeddingAdapter` hashes words into a fixed-dim signed accumulator —
    texts sharing words get high cosine, disjoint texts get near zero. That preserves
    *ranking semantics*: a test can assert "the postgres doc outranks the CSS doc for a
    postgres query," deterministically, offline, free.

    A canned-embedding mock only proves plumbing; a structured mock proves the search logic.

## Q4. Index 50,000 docs for semantic search — walk me through it, and what breaks if you embed per-query instead?

**Senior** — [concepts](concepts.md#4-batching-is-not-optional)

??? answer "Reveal"

    **Offline:** chunk docs (200–500 tokens, semantic boundaries, slight overlap) → `embedAll`
    in batches (provider max ~2048 inputs/call) → store `{vector, chunkId, docId, metadata}` in
    a vector index (pgvector `vector` column + HNSW index, or a dedicated store).

    **Query time:** embed *only the query* → ANN search top-K → optional rerank → return.

    Per-query corpus embedding is an N-request, N×token operation per search — the difference
    between ms and minutes, and a real bill. Other gotchas: same model for corpus and query;
    a model swap invalidates the whole index (reindex); metadata-filter before ranking.

## Q5. Semantic search quality dropped after a provider model update — what happened and how do you defend against it?

**Scenario** — [concepts](concepts.md#6-practical-rules)

??? answer "Reveal"

    Almost certainly a **model version change invalidated the vector space**: vectors from
    model v2 aren't comparable to stored v1 vectors, so ranking silently degrades even though
    nothing errors.

    Defends:

    - **Pin the model version** and record `model` alongside each stored vector.
    - **Version the index** — `embeddings_v3_bge_large` table/collection per model; cutover,
      not in-place mix.
    - **Reindex on model change** — a batch migration job, not lazy re-embedding.
    - **Eval set** — a few known query→expected-doc cases run on model/prompt/chunking changes
      catch regressions before prod does.

## Related

- [Embeddings overview](index.md)
- [Concepts](concepts.md)

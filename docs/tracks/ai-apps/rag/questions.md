# RAG — Interview Questions

!!! info "Discipline track (`ai-apps`)"

## Q1. What problem does RAG solve that prompting or fine-tuning don't?

**Basic** — [concepts](concepts.md#1-what-rag-is-for)

??? answer "Reveal"

    The model doesn't know your private/fresh data. RAG retrieves the relevant facts at query
    time and puts them in the context — the model reads, it doesn't have to remember.

    Prompting alone can't conjure facts the model lacks; fine-tuning teaches *behavior*, not
    *facts* — it's slow to update, expensive, and still hallucinates on specifics. RAG's index
    updates the moment a doc changes.

## Q2. Walk through the RAG pipeline at index time vs query time.

**Basic** — [concepts](concepts.md#2-the-pipeline)

??? answer "Reveal"

    **Index (offline):** docs → chunk (semantic boundaries, ~200–500 tok, small overlap) →
    `embedAll` in batches → store `{vector, chunkId, docId, metadata}` in a vector index.

    **Query (online):** embed *only the query* → top-K ANN search (+ metadata filters) →
    build grounded prompt (delimited, numbered sources) → generate at low temperature →
    return answer *with sources*.

    The asymmetry matters: the expensive embedding work happens once offline; query time is
    one embed call + one search + one generation.

## Q3. Why return sources with the answer instead of just the answer text?

**Intermediate** — [concepts](concepts.md#3-the-domain-shape-three-steps-in-ragservice)

??? answer "Reveal"

    Citations are the *verification contract*:

    - The user can check the claim against the actual chunk — the whole point of grounding.
    - You can debug retrieval vs generation separately (did the right chunk get retrieved but
      ignored? or never retrieved?).
    - A citation count/shape is a cheap eval signal: "answer with no sources" on a
      knowledge question is a flag.

    They also force the *prompt* to number sources, which nudges the model toward faithfulness.

## Q4. Your RAG answers are fluent but wrong, and retrieval logging shows the right chunk was fetched. What's the failure?

**Senior** — [concepts](concepts.md#4-where-rag-actually-fails)

??? answer "Reveal"

    Retrieval is fine — the **generation is ignoring the context** and answering from weights.
    Fixes, in order:

    - Strengthen the contract: "answer ONLY from the context; if it's not there, say so."
    - Lower temperature toward 0.
    - Check for context dilution — is the right chunk one of K=20, buried mid-window?
    - Check for competing instruction — a poisoned/verbose chunk can override the contract.
    - Consider a reranker so the *top* of the context is the most relevant.

    The debugging principle: **log the retrieved chunks per query** — "right chunk, wrong
    answer" and "wrong chunk" are different bugs with different fixes.

## Q5. Design RAG for an internal engineering-docs assistant — chunking, top-K, freshness, evaluation.

**Scenario** — [concepts](concepts.md#5-tuning-knobs-in-order-of-leverage)

??? answer "Reveal"

    - **Chunking** — split on markdown section boundaries, ~300 tok, ~15% overlap; keep
      doc title + path as metadata on every chunk.
    - **top-K** — start at 4–6; too many dilutes, too few misses cross-references; tune on the
      eval set, not vibes.
    - **Freshness** — re-embed on doc write (hook the save path), version the index by model;
      delete doc → delete its chunks by `docId`.
    - **Retrieval** — metadata pre-filter by doc space/team first, then vector rank; add hybrid
      BM25 for exact-term queries ("error E1003") where vectors do poorly.
    - **Grounding** — delimited numbered sources, answer-only-from-context, temperature ~0,
      return citations.
    - **Eval** — a set of real question→expected-doc cases; assert the right chunk is retrieved
      (retrieval recall) *and* the answer is grounded; run on any chunking/model/prompt change.
    - **Observability** — log query, retrieved docIds, scores, tokens; alert on
      "no good match" rate and answer-validation failures.

    Senior signal: separate *retrieval recall* from *answer faithfulness* in the metrics —
    you need to know which half is failing.

## Related

- [RAG overview](index.md)
- [Concepts](concepts.md)

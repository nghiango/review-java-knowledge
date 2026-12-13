# RAG — Production Concerns

!!! info "Discipline track (`ai-apps`)"

## Failure modes

| Failure | Cause | Mitigation |
|---|---|---|
| Retrieval miss | Answer fact never in top-K (bad chunking/query) | Log retrieved chunks per query; tune chunking/K on an eval set; hybrid BM25+vector |
| Grounded hallucination | Model ignores retrieved context | Strong "only-from-context" contract, temperature → 0, monitor ungrounded-answer rate |
| Injection via corpus | A doc contains adversarial instructions | Delimit sources, least-privilege tools, output validation |
| Staleness | Doc updated, chunks not | Re-embed on write keyed by `docId`; delete-doc → delete-chunks |
| Cross-tenant leak | User A's query retrieves tenant B's docs | Metadata filter by tenant **before** vector rank — enforced in the retriever, not the prompt |
| Cost/latency spike | top-K too high, oversized chunks, no caching | Budget context; cache query embeddings; cap K; record tokens per stage |
| Attribution errors | Citations point at wrong sources | Return the retrieved source list (don't let the model invent refs) |

## Observability

Per request, record: query, retrieved `docId`s + scores, per-stage tokens (retrieval prompt
vs output), citation count, validation outcome, latency split (embed/search/generate). The
two metrics that matter: **retrieval recall** (was the right doc in top-K on eval cases) and
**groundedness** (does the answer trace to retrieved text) — they fail independently.

## Related

- [RAG overview](index.md)
- [Context Engineering production](../context-engineering/production.md)

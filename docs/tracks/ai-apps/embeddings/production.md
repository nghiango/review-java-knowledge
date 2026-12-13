# Embeddings — Production Concerns

!!! info "Discipline track (`ai-apps`)"

## Failure modes

| Failure | Cause | Mitigation |
|---|---|---|
| Silent quality drop | Provider model update changes the vector space | Pin + record model version per vector; version the index; reindex on change |
| Cost blowup | Re-embedding the corpus per query, or per-doc calls in a hot path | Embed once at index time; batch with `embedAll`; cache query embeddings for repeat queries |
| Rate limit on backfill | Large corpus re-embed hits provider QPS | Batch + bounded concurrency + backoff on 429 |
| Staleness | Docs updated, vectors not | Re-embed on write (hook the doc mutation path), not on a schedule |
| Chunking regressions | Long/mixed-topic docs → mushy vectors | Chunk at semantic boundaries (~200–500 tok, small overlap); store chunk→doc mapping |
| Mixed vector spaces | New docs embedded with a different model than the corpus | Enforce one model per index; assert model id on write |

## Observability

Record: tokens per embed call, batch sizes, embedding latency, and on the search side —
top-score distribution (a collapse to ~equal low scores means the query/corpus vector spaces
drifted apart).

## Related

- [Embeddings overview](index.md)
- [LLM Integration production](../llm-integration/production.md)

# Embeddings — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending — the planned broken example is a naive search service that calls
`embed()` in a loop per document per query (no `embedAll`, no stored index), thresholds raw
cosine at 0.9, and embeds whole un-chunked documents. Review it against
[concepts](concepts.md).

## What to look for

- Per-document `embed()` calls in a request path instead of one `embedAll` at index time
- Corpus re-embedded per query
- Absolute similarity thresholds treated as universal ("> 0.8 = match")
- No chunking — whole multi-topic documents into one vector
- Vectors stored without the model/dimension that produced them
- SDK types (`Embedding`, `EmbeddingResponse`) leaking into domain code

## Related

- [Embeddings overview](index.md)
- [Concepts](concepts.md)

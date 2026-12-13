# Embeddings — Exercises

!!! info "Discipline track (`ai-apps`)"

Runnable against `41-embeddings`' `MockEmbeddingAdapter` — deterministic, no key.

## Exercise 1 — Prove the mock's ranking property

Embed "java garbage collection" and two distractors; assert cosine with a related phrase
("GC pause tuning") beats an unrelated one. Then try a text sharing *no* words and confirm
the score drops toward zero.

*Target:* the mock preserves real ranking semantics.

## Exercise 2 — Add chunking

Add a `chunk(text, maxTokens)` helper that splits a document into overlapping windows, embeds
each chunk, and picks the best-matching chunk for a query. Test that a long doc whose answer
is in paragraph 3 still ranks.

*Target:* chunking is where embedding quality actually lives.

## Exercise 3 — Swap the adapter

Set `lab.ai.provider=spring-ai` (or `langchain4j`) and run `SemanticSearch.search` against a
real embedding endpoint with a key. Compare the ranking to the mock's — do the *relative*
orderings agree?

*Target:* same port, different space — and why you can't mix stored vectors across models.

## Exercise 4 — Dimension mismatch guard

Construct a `float[]` of the wrong length and confirm `Similarity.cosine` throws
`IllegalArgumentException`. Then explain why storing vectors without their model/dimension
metadata produces exactly this bug in prod.

*Target:* vector-space compatibility is a schema concern.

## Related

- [Embeddings overview](index.md)
- [Concepts](concepts.md)

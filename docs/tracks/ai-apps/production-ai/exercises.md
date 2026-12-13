# Production AI — Exercises

!!! info "Discipline track (`ai-apps`)"

## Exercise 1 — Instrument the port

Add a decorator around `LlmPort` that records tokens + latency per call to a `MeterRegistry`
(or a simple counter). Assert in a test via `MockLlmAdapter` that usage is captured.

*Target:* cost/observability is a code concern, added once at the port.

## Exercise 2 — Build a tiny eval set

Write 5 question→expected-source cases for the `42-rag` corpus. A "pass" = the right source in
top-K. Now change the chunking (split corpus entries in half) — does recall change?

*Target:* evals measure *retrieval*, separable from generation.

## Exercise 3 — Cost tripwire

Wrap `SemanticSearch`+`RagService` so a request exceeding a token budget aborts before the
LLM call. Test the abort path with the mock.

*Target:* budgets enforced in code, not hoped for.

## Exercise 4 — Version the prompt

Move `RagService`'s `SYSTEM_PROMPT` into a versioned constant (`RAG_PROMPT_V2`); record the
version on the `Answer`. Write a test asserting which version produced each answer.

*Target:* `prompt × model → quality` needs both halves recorded.

## Related

- [Production AI overview](index.md)
- [Concepts](concepts.md)

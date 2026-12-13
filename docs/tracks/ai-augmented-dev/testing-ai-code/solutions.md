# Testing AI-Generated Code — Solutions

!!! info "Discipline track (`ai-augmented-dev`)"

No broken example. The reference practice from this very track's modules:

- `MockLlmAdapter.calls()` + `MockEmbeddingAdapter` exist so tests assert *behavior* (the
  constructed request, the ranking) — not the model's phrasing or internals.
- The `42-rag` test asserts the retrieved chunks land in the prompt — a *contract* check, not
  "did the model say the right words."

The rule: **green tests describe behavior you specified, and they'd fail if the impl were
wrong.**

## Related

- [Testing AI Code overview](index.md)
- [Concepts](concepts.md)

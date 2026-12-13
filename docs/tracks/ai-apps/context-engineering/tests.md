# Context Engineering — Tests

!!! info "Discipline track (`ai-apps`)"

Context assembly is deterministic code — test it like code. The mock adapter's `calls()` log
shows exactly what context reached the model.

## Layers

| Layer | How tested |
|---|---|
| Context assembly | Build the request through the domain + mock; assert `calls()` captured the intended system prompt, memory, retrieved chunks, and user message — *in order* |
| Budget enforcement | Assert the assembler truncates/summarizes when assembled context exceeds the token budget |
| Memory behavior | Scripted mock turns → assert which history was carried forward vs summarized vs dropped |
| Relevance | Offline eval: given a case set, does the assembled context contain the fact the answer needs? |

## What asserting on assembly catches

The bug in context engineering is rarely the model — it's **the wrong thing ending up in the
window**: stale memory, an unretrieved fact, a truncated system prompt, a poisoned chunk
included unescaped. `calls()` makes the window inspectable, so these are ordinary unit tests.

## Anti-patterns

- Testing the model's phrasing instead of the assembled request
- No test for the over-budget path (the common prod failure)
- Memory tested only for "it remembers" — not for "it forgets stale facts"

## Related

- [Context Engineering overview](index.md)
- [LLM Integration tests](../llm-integration/tests.md)

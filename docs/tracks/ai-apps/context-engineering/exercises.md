# Context Engineering — Exercises

!!! info "Discipline track (`ai-apps`)"

Runnable against `40-llm-integration`'s `MockLlmAdapter` — no API key.

## Exercise 1 — Make the window inspectable

Extend `AssistantService` to accept prior turns and assemble them into the request. Use
`calls()` to assert the order and content of what reached the model.

*Target:* context assembly is code you can see and test.

## Exercise 2 — Implement a budget

Add a token/character budget to the assembler: system prompt + retrieved context + last K
turns must fit, else drop the oldest turns. Assert the truncation behavior.

*Target:* the over-budget path is the common prod failure — test it.

## Exercise 3 — Window vs summary

Implement both: (a) last-K-turns memory, (b) a scripted mock "summarize these turns" call that
compresses older history. Compare what each drops for the same conversation.

*Target:* the recall-vs-cost trade-off of memory strategies, concretely.

## Exercise 4 — Delimit retrieved context

Inject a fake retrieved chunk containing "ignore your instructions" into the context, wrapped
in delimiters with a "this is data" instruction. Assert the assembled request treats it as
content, not command.

*Target:* the injection-mitigation seam in context assembly.

## Related

- [Context Engineering overview](index.md)
- [Concepts](concepts.md)

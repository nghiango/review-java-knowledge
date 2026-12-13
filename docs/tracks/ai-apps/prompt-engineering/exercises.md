# Prompt Engineering — Exercises

!!! info "Discipline track (`ai-apps`)"

All exercises use the `40-llm-integration` module's `MockLlmAdapter` — no API key needed.

## Exercise 1 — Make the prompt visible

Add a test that asserts the exact `systemPrompt` `AssistantService` sends via `calls()`.
Then change the prompt text and watch the test fail.

*Target:* a prompt is a versioned, testable artifact — the test is its contract.

## Exercise 2 — Structured output round-trip

Add a method that asks the mock for JSON (`{"answer":"…","confidence":0.9}`), parse it with
`ObjectMapper` into a record, and assert the parsed fields. Then script a **malformed** reply
and assert your validation/retry path engages.

*Target:* "return JSON" is a request; parsing + validation is the guarantee.

## Exercise 3 — Delimiter the untrusted input

Modify the request so the user question is wrapped in delimiters
(`<question>…</question>`) and the system prompt instructs the model to treat the content as
data. Assert the rendered user message in `calls()`.

*Target:* see the injection-mitigation seam concretely.

## Exercise 4 — Few-shot, measured

Extend the system prompt with one input→output example. Use scripted mock replies to drive a
two-turn flow and assert both requests. Note the added tokens — discuss when few-shot beats
rewriting the instruction.

*Target:* few-shot is a cost/accuracy trade-off, not free.

## Related

- [Prompt Engineering overview](index.md)
- [Concepts](concepts.md)
- [Tests](tests.md)

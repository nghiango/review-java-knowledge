# LLM Integration — Exercises

!!! info "Discipline track (`ai-apps`)"

## Exercise 1 — Swap the adapter (no code edits)

Set `lab.ai.provider=langchain4j` and `lab.ai.api-key=<key>` and run the service against a
real provider — then back to `mock`. Observe: **only configuration changed**; the domain,
service, and tests are untouched.

*Target:* prove the port actually decouples the SDK.

## Exercise 2 — Add a third option to `LlmOptions`

Add `topP` (nullable `Double`) to `LlmOptions`, thread it through `LlmRequest`, and map it
in *both* real adapters (`OpenAiChatOptions.topP` in Spring AI; request parameters in
LangChain4j). Run `compileExamples` + tests.

*Target:* feel the cost of port churn — every new option is a translation in N adapters, which
is why the port stays minimal.

## Exercise 3 — Break the contract

Make `AssistantService.answer` call a *concrete* adapter (`new SpringAiLlmAdapter(...)`)
instead of the port. Now try to write the same `AssistantServiceTest` with no real key and
no network. Document what's now unmockable/untestable.

*Target:* see concretely what the port buys — the test inverts from "mock one interface" to
"mock a fluent SDK chain or run a real client."

## Exercise 4 — Scripted conversation test

Use `MockLlmAdapter.scripted(...)` to drive a multi-turn service method (`chat` twice with
context carried forward) and assert both requests landed in `calls()` in order.

*Target:* the mock adapter's call log is the assertion surface for conversational flows.

## Related

- [LLM Integration overview](index.md)
- [Concepts](concepts.md)
- [Tests](tests.md)

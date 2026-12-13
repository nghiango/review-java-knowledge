# Prompt Engineering — Tests

!!! info "Discipline track (`ai-apps`)"

Prompt tests are about **what was sent**, not what came back. The mock adapter's `calls()`
log in `40-llm-integration` is the assertion surface: it records every `LlmRequest` the
domain constructed, so a test can assert the exact system prompt and user message — the
prompt is the code under test.

## Layers

| Layer | How tested |
|---|---|
| Prompt construction | `MockLlmAdapter.calls()` — assert the exact system prompt / delimiters / variables reached the port |
| Output handling | Scripted mock reply → assert the domain parsed/validated it (incl. the malformed-JSON retry path) |
| Prompt regressions | Eval set of input→expected cases run against the real model *offline*, not in unit tests |

## What asserting on the prompt catches

```java
var captured = llm.calls().get(0);
assertThat(captured.systemPrompt()).contains("concise backend-engineering assistant");
assertThat(captured.userMessage()).isEqualTo("What is a Java record?");
```

A prompt is a diffable, reviewable artifact only if a test pins what it *says*. Without this,
"improve the prompt" is an invisible change.

## Anti-patterns

- **Asserting on a live model's phrasing** — nondeterministic; assert on *structure*, or on the
  prompt that was sent.
- **Untested template substitution** — `PromptTemplate`/`format` bugs are ordinary bugs; test
  the rendered string, not the template in isolation.
- **No eval set** — a prompt change with no regression cases is an unreviewed behavior change.

## Related

- [Prompt Engineering overview](index.md)
- [LLM Integration tests](../llm-integration/tests.md)

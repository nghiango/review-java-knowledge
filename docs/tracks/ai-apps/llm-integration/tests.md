# LLM Integration — Tests

!!! info "Discipline track (`ai-apps`)"
    Module: `tracks/ai-apps/modules/40-llm-integration`. All tests are **fast unit tests —
    no network, no API key, no Docker**.

## What is tested

| Test file | Proves |
|---|---|
| `MockLlmAdapterTest` | Canned replies match by message; scripted replies serve in order; every request is recorded in `calls()` |
| `AssistantServiceTest` | Domain returns adapter content; the service's system prompt reaches the port |
| `LlmConfigurationTest` | `lab.ai.provider` selects the correct adapter (`mock`/`spring-ai`/`langchain4j`); unknown provider fails fast |

## The contract the tests pin down

```java
--8<-- "tracks/ai-apps/modules/40-llm-integration/src/test/java/lab/aiapps/llmintegration/config/LlmConfigurationTest.java"
```

## Why the mock adapter records calls

Asserting *"the service returned the canned string"* only proves plumbing. The `calls()`
log lets tests assert **what was sent** — the system prompt, the user message, call count —
which is where prompt-construction bugs actually live:

```java
--8<-- "tracks/ai-apps/modules/40-llm-integration/src/test/java/lab/aiapps/llmintegration/AssistantServiceTest.java"
```

## What is deliberately not tested here

- **Real provider calls** — nondeterministic output + cost + secrets; belongs in a WireMock
  integration test against the provider's endpoint, added when the WireMock adapter lands.
- **The SDK's fluent chain** — mocking `chatClient.prompt().system().user().call()` deeply
  proves nothing; the real adapters are thin translation layers verified by construction
  (config test) and by the WireMock boundary later.

## Related

- [LLM Integration overview](index.md)
- [Concepts](concepts.md)

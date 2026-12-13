# LLM Integration — Code Review

!!! info "Discipline track (`ai-apps`)"

## Review target 1: Naive ChatClient service

Review source:
`tracks/ai-apps/modules/40-llm-integration/broken-examples/naive-chat-client/BrokenAssistantService.java`
— REVIEW.md and SOLUTION.md live alongside it. Correct implementation:
`src/main/java/lab/aiapps/llmintegration/naive/RefactoredAssistantService.java`.

```java
--8<-- "tracks/ai-apps/modules/40-llm-integration/broken-examples/naive-chat-client/BrokenAssistantService.java"
```

**Review task** — how does the service obtain and use its model client? Check dependency
style, credential handling, failure handling against a rate-limited API, and what happens to
tests and providers when the SDK changes. Findings before opening SOLUTION.md.

<details><summary>Issues to find (9)</summary>

1. `Security issue` — API key hard-coded in source
2. `Security issue` — raw key printed to stdout/logs at startup
3. `Architecture issue` — domain depends on SDK `ChatClient`, not a port
4. `Testing issue` — field injection hides the dependency
5. `Maintainability issue` — system prompt literal duplicated
6. `Resilience issue` — unbounded `while(true)` retry, no backoff
7. `Reliability issue` — no timeouts on the model client
8. `Reliability issue` — broad `catch (Exception)` retries non-retryable failures
9. `Resource leak issue` — fresh `ChatClient`/`OpenAiChatModel` per `summarize` call

</details>

## What to look for in an LLM-integration review generally

- SDK types (`ChatClient`, `ChatResponse`, provider options) leaking into domain/service code
- No port → no seam for tests, no seam for provider swaps
- Missing timeouts / unbounded retries on a metered, rate-limited call
- API keys hard-coded or logged
- No token/cost tracking on the response path
- Asserting on model phrasing in tests

## Related

- [LLM Integration overview](index.md)
- [Concepts](concepts.md)
- [Solutions](solutions.md)

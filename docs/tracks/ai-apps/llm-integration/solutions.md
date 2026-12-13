# LLM Integration — Solutions

!!! info "Discipline track (`ai-apps`)"

## Naive ChatClient service

Annotated solution:
`tracks/ai-apps/modules/40-llm-integration/broken-examples/naive-chat-client/SOLUTION.md`;
correct implementation:
`src/main/java/lab/aiapps/llmintegration/naive/RefactoredAssistantService.java` —
constructor-injected `LlmPort`, one `SYSTEM_PROMPT` constant, no key handling (the adapter's
config concern), one bounded retry.

```java
--8<-- "tracks/ai-apps/modules/40-llm-integration/src/main/java/lab/aiapps/llmintegration/naive/RefactoredAssistantService.java"
```

Why it fixes each issue: the port removes SDK coupling (3) and enables mock-driven tests (4);
the constant kills prompt duplication (5); key material leaves the code entirely (1–2);
the bounded retry caps failure handling (6, 8); timeouts stay the adapter/client's job (7);
one shared injected client replaces per-call construction (9).

Trade-off to defend in review: the single in-line retry is *illustrative* — production backoff
and retry policy belong in a resilience layer (Resilience4j), not business code.

## Related

- [LLM Integration overview](index.md)
- [Code review](code-review.md)
- [Concepts](concepts.md)

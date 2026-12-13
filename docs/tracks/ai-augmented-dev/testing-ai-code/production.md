# Testing AI-Generated Code — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

| Failure | Cause | Mitigation |
|---|---|---|
| Green-but-untested | Tests describe impl, not contract | Test-first; fails-when-wrong check |
| Coverage theater | Happy-path tests only; edges untested | Explicit edge-case list in the prompt |
| Brittle suite | Internal/mocking-heavy assertions | Behavior assertions; contract tests on ports |
| False confidence | "100% pass" treated as correctness | Green + a *failing-when-broken* proof |

## Related

- [Testing AI Code overview](index.md)
- [Reviewing AI-Generated Code](../reviewing-ai-code/index.md)

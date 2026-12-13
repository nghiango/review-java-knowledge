# AI Workflows — Tests

!!! info "Discipline track (`ai-apps`)"

Workflows are deterministic orchestration — test them like integration tests, with
`MockLlmAdapter.scripted(...)` providing each step's reply and `calls()` verifying the
sequence.

## Layers

| Layer | How tested |
|---|---|
| Chaining | Script step replies; assert step N's prompt contains step N-1's output (from `calls()`) |
| Gates | Script a step reply that fails validation → assert the chain short-circuits, no later LLM calls made |
| Routing | Script classifier output → assert the right branch ran (which downstream prompts were sent) |
| Parallel | Scripted replies per branch; assert join logic (all results, vote outcome, partial-failure policy) |
| Eval loop | Script fail→feedback→pass; assert retry count and that feedback text reached the retry prompt |
| Bounds | Script infinite requests → assert the loop cap throws |

## The pattern

Each step is a pure `LlmPort` call, so one mock scripts the whole conversation — and the
**assertion is on the calls made**, not on model phrasing. A workflow that "skips the gate"
shows up as an extra entry in `calls()`.

## Related

- [AI Workflows overview](index.md)
- [LLM Integration tests](../llm-integration/tests.md)

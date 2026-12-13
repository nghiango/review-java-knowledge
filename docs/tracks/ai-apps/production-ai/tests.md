# Production AI — Tests

!!! info "Discipline track (`ai-apps`)"

"Testing production AI" = evals + operational assertions, layered on the unit tests each
module already has.

## Layers

| Layer | What it is |
|---|---|
| Unit (done) | Mock-driven port/service tests — structure, not phrasing |
| Offline eval | Known input→expected case set run against the real model **outside CI** (on prompt/model/index changes) |
| Contract | Output-validation tests — schema/shape assertions that become prod metrics |
| Ops tests | Timeout enforced, retry bounded, cost recorded — assert on `LlmResponse` usage fields |

## The rule

A behavior eval is a *periodic/regression* gate, not a per-commit unit test — it calls a real
model (cost + nondeterminism). Unit tests keep the structure pinned so the eval only has to
catch *model/prompt* regressions, not wiring bugs.

## Related

- [Production AI overview](index.md)
- [LLM Integration tests](../llm-integration/tests.md)

# Context Engineering — Production Concerns

!!! info "Discipline track (`ai-apps`)"

## Failure modes

| Failure | Cause | Mitigation |
|---|---|---|
| Cost blowup | Unbounded history + verbose retrieval × traffic | Token budget per context source; count + alert on `promptTokens` |
| Quality regression | Relevant fact buried / wrong chunk retrieved / stale memory | Log per-source context composition; eval set on assembly changes |
| Silent truncation | Window overflow drops critical context | Explicit budgeting; assert nothing essential is cut; monitor truncation events |
| Stale memory | Remembered facts outlive their truth | TTL/version memory; user correction path |
| Context injection | Poisoned retrieved doc or user turn | Delimit + least-privilege + output validation |
| Privacy leak | Sensitive data persisted in memory or sent in context | Memory retention policy; minimize what's retrieved; PII rules |

## Observability

Per request record: context composition (tokens per source — system, memory, retrieved, user),
which sources the answer actually used, truncation events, and validation outcome. The pair
that matters: **tokens-in per source** (cost) vs **source usefulness** (did the answer need it).

## Related

- [Context Engineering overview](index.md)
- [LLM Integration production](../llm-integration/production.md)

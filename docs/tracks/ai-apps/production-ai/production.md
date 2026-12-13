# Production AI — Production Concerns

!!! info "Discipline track (`ai-apps`)"

This page *is* the production page — see [concepts](concepts.md) for the model. The condensed
ops checklist:

## Go-live checklist

- [ ] Per-call timeouts + bounded retry + bulkheaded LLM client pool
- [ ] `maxTokens` and context budgets on every call
- [ ] Tokens/latency/outcome recorded per call, attributed per feature/tenant
- [ ] Model + prompt versions pinned and logged per response
- [ ] Eval set exists and runs on prompt/model/index changes
- [ ] Output validation as a metric (schema-failure rate)
- [ ] Auth + quota on any LLM-touching endpoint (it's a metered API)
- [ ] Injection mitigations on tool/RAG surfaces; least-privilege tools
- [ ] Degrade/fallback path defined per feature
- [ ] Runbook: provider outage, cost runaway, quality incident, version bump

## Related

- [Production AI overview](index.md)
- [Concepts](concepts.md)

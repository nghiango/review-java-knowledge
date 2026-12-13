# AI Workflows — Production Concerns

!!! info "Discipline track (`ai-apps`)"

## Failure modes

| Failure | Cause | Mitigation |
|---|---|---|
| Error compounding | Step 2 consumes step 1's bad output | Validate at each gate; fail fast; never feed unvalidated output forward |
| Latency stack | N serial LLM calls | Parallelize independent steps; cache stable sub-results; cheapest model per step |
| Fan-out 429 storm | Parallel branches hit provider limits | Bounded concurrency; per-call retry budget; bulkhead pool |
| Unbounded eval loop | Judge never satisfied | Round cap + give-up path; prefer programmatic validators |
| Partial fan-out failure | One branch dies, join hangs or drops silently | Explicit partial-failure policy: quorum, best-effort, or fail |
| Undebuggable runs | "The pipeline said X" with no trace | Log step id, prompt version, tokens, latency, outcome per step |
| Cost creep | Retries + fan-out + long contexts multiply | Per-step token budgets; end-to-end spend metric per workflow run |

## Observability

Tag every LLM call with `workflowId` + `stepId`. The dashboard: per-step latency/error rate,
end-to-end run cost, and gate-failure rate (a gate that always fails means step 1's prompt
is broken — not a flapping model).

## Related

- [AI Workflows overview](index.md)
- [Production AI](../production-ai/index.md)

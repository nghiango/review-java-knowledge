# AI Workflows — Solutions

!!! info "Discipline track (`ai-apps`)"

No broken example `SOLUTION.md` yet. The reference posture for the planned review target:

- **Gates** — validate each step's output before the next; fail fast
- **Bounds** — every loop (eval retries, fan-out) has a cap and a give-up path
- **Per-step resilience** — timeout/retry per step; bulkhead pool for parallel branches
- **Partial failure** — explicit join policy for parallel steps
- **Traceability** — `workflowId` + `stepId` on every call; tokens/latency logged per step

## Related

- [AI Workflows overview](index.md)
- [Concepts](concepts.md)

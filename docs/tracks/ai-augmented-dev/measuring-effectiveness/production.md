# Measuring Effectiveness — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

| Failure | Cause | Mitigation |
|---|---|---|
| False productivity signal | Vanity metrics (lines, drafts, PRs) | Net throughput per task class |
| Rework debt | Review skipped under velocity pressure | Count rework in the ledger; see [reviewing-ai-code](../reviewing-ai-code/index.md) |
| Delegating the wrong work | No per-class measurement | Task-class × net-gain map drives delegation |
| Trusting self-report | "Feels faster" ≠ faster | Instrumented ledger over anecdote |
| Latent-defect blindness | Bugs surfacing weeks later uncharged | Charge defects back to the delegating task |

## Related

- [Measuring Effectiveness overview](index.md)
- [Concepts](concepts.md)

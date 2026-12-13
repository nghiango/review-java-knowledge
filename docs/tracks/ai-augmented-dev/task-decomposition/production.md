# Task Decomposition — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

| Failure | Cause | Mitigation |
|---|---|---|
| Merge collisions | Overlapping ownership across agents | Strict per-unit file ownership; worktrees |
| Inconsistent half-migration | Mega-task split mid-way | Pilot unit first; template the spec + check |
| Delegated-and-forgotten | No review at the join | Pipeline shape: generate → verify → human judge |
| Effort inversion | Speccing costs more than doing | Right-size: skip delegation below the spec-cost threshold |

## Related

- [Task Decomposition overview](index.md)
- [Concepts](concepts.md)

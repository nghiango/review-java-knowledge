# Reviewing AI-Generated Code — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

| Failure | Cause | Mitigation |
|---|---|---|
| Confident-wrongness merged | Reviewed for plausibility, not spec | Spec-vs-diff checklist; hunk-by-hunk scope check |
| Tests that can't fail | Agent wrote tests asserting impl internals | Review tests as "would this fail if the code were wrong?" |
| Convention erosion | Each AI diff is generic-pattern | Conventions in [agent-context](../agent-context/index.md); flag drift |
| Knowledge gap | Code nobody understands merged | Same "can I maintain this?" bar as human code |
| Slop accumulation | Review skipped under velocity pressure | Velocity-without-review is rework debt — measure rework |

## Related

- [Reviewing AI Code overview](index.md)
- [Measuring Effectiveness](../measuring-effectiveness/index.md)

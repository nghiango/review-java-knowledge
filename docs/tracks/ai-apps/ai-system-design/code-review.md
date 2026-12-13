# AI System Design — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending — this topic reviews *designs*, not just diffs. Run a proposed AI
feature against [the six questions](concepts.md#1-the-design-framework-six-questions-in-order)
and the [decisions that bite](concepts.md#5-decisions-that-bite-if-skipped).

## What to look for

- "Use an agent" where the path is enumerable — workflow suffices
- No abstention/escalation path — the system must be able to say "I don't know"
- Actions with no permission/confirmation layer
- No retrieval — model asked to answer from data it doesn't have
- Provider SDK types in domain code — no port seam
- No usage/version recording — undebuggable in prod
- Citations/verification missing on any grounded answer
- No eval set — "we'll see" as the quality plan

## Related

- [AI System Design overview](index.md)
- [Concepts](concepts.md)

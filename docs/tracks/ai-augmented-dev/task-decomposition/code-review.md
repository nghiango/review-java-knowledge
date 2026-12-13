# Task Decomposition — Code Review

!!! info "Discipline track (`ai-augmented-dev`)"

The artifact under review is the **delegation plan**, not code.

## Checklist

- Is each unit verifiable on its own — or does "done" need a human to eyeball it?
- Are ownership boundaries disjoint — or will units collide?
- Is anything delegated that needs judgment (design, security) rather than execution?
- Is the pilot pattern proven before fan-out?
- Is there a join/review plan, or does "done" = "all agents finished"?

## Related

- [Task Decomposition overview](index.md)
- [Concepts](concepts.md)

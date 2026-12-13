# Task Decomposition — "Tests"

!!! info "Discipline track (`ai-augmented-dev`)"

The test of a decomposition is whether each unit is independently verifiable.

## Checklist per unit

- **Boundary** — does it own a closed set of files, disjoint from other units?
- **Checkable** — is there a command that proves it done?
- **Right-sized** — could you review its output in one sitting?
- **Joinable** — do you know how it merges back?

## The meta-test

If two units can't run in parallel without touching the same files, the decomposition is
wrong — the boundary, not the agents, is at fault.

## Related

- [Task Decomposition overview](index.md)
- [Agentic Workflows](../agentic-workflows/index.md)

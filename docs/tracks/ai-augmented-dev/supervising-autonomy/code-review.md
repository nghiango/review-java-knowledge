# Supervising Autonomy — Code Review

!!! info "Discipline track (`ai-augmented-dev`)"

The artifact under review is the **run configuration** — sandbox, approvals, isolation.

## Checklist

- Is the sandbox the *tightest that can do the job* — or default-loose?
- Is the work contained (worktree/branch) so blast radius is revertible?
- Is there a real checkpoint — diff/trace review — not just per-command yes-fatigue?
- Are irreversible steps (push, prod, shared state) human-gated or out of scope?
- Is the trace captured for anything above trivial?

## Related

- [Supervising Autonomy overview](index.md)
- [Concepts](concepts.md)

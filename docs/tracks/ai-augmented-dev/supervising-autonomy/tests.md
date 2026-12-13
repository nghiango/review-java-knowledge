# Supervising Autonomy — "Tests"

!!! info "Discipline track (`ai-augmented-dev`)"

The supervision test: **does the checkpoint actually catch the bad outcome?**

- **Is there a gate where a bad change gets stopped?** (worktree diff review before merge —
  not after `main` is broken)
- **Would you notice?** — `--json` trace shows what it ran; would you see a `rm`/network call?
- **Is the sandbox real?** — confirm the mode actually blocks what you think (try a write in
  `read-only`, a network call in `workspace-write`).

## Related

- [Supervising Autonomy overview](index.md)
- [Concepts](concepts.md)

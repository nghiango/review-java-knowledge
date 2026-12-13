# Agent Context — Solutions

!!! info "Discipline track (`ai-augmented-dev`)"

No broken example. The reference shape is this repo's own `AGENTS.md` — the load-bearing
parts:

```markdown
# Project — Agent Operating Manual
Short manual; normative spec lives in docs/spec/ — read the relevant spec first.

## Stack — versions, banned libs, structural rules
## Layout — where things go (never: broken code in the build, secrets, ...)
## Non-negotiables — numbered, unambiguous
## Verification — the exact commands that prove "done"
## Workflow — pointers to skills (procedure), not inline how-tos
```

Design notes:

- **Pointers over prose** — delegates detail to `docs/spec/` instead of duplicating it
- **Rules** steer conventions; **skills** (`.agents/skills/`) encode procedure; **hooks** would
  enforce the must-not-violate ones

## Related

- [Agent Context overview](index.md)
- [Concepts](concepts.md)

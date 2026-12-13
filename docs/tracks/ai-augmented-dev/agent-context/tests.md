# Agent Context — "Tests"

!!! info "Discipline track (`ai-augmented-dev`)"

You can't unit-test instructions, but you **can test whether context changes behavior** — the
context file is only load-bearing if removing or changing it alters what the agent does.

## Checking context actually works

| Check | How |
|---|---|
| Is it being read? | Ask a fresh session "what conventions does this repo use?" — if the answer doesn't reflect AGENTS.md, the context isn't reaching the model |
| Is a rule followed? | Give a task that would violate the rule; a real rule changes the output |
| Still needed? | Delete the rule for a session — if output doesn't degrade, the rule was decoration |
| Hooks fire? | A hook that never triggers is unenforced guidance — test the trigger path |

## This repo's own example

`AGENTS.md` here is the operating manual, delegating to `docs/spec/` — and §6 encodes the
workflow as **skills** (`.agents/skills/`), which the agent invokes rather than re-deriving.
That's the pattern in action: rules point, skills encode procedure.

## Related

- [Agent Context overview](index.md)
- [Concepts](concepts.md)

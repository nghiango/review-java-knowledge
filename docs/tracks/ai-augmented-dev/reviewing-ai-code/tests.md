# Reviewing AI-Generated Code — "Tests"

!!! info "Discipline track (`ai-augmented-dev`)"

The review process is itself testable — the check is whether it catches the AI-specific bugs.

## What makes the review real

- **Scope check** — does the diff touch only what the task asked? Any hunk outside scope is a
  flag.
- **Intent check** — does the behavior match the prompt's goal, or just look right?
- **API reality** — do referenced methods/params actually exist with these semantics?
- **Test honesty** — do the tests assert *behavior* (would they fail if the impl were wrong)?

## Meta-check

If a review can't say *what specifically to look for*, it's a skim — and a skim of AI code
finds nothing, because AI code always *looks* right.

## Related

- [Reviewing AI Code overview](index.md)
- [Testing AI-Generated Code](../testing-ai-code/index.md)

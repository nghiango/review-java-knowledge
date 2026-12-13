# Agentic Workflows — Exercises

!!! info "Discipline track (`ai-augmented-dev`)"

## Exercise 1 — Headless run

`codex exec -s workspace-write --json "add a unit test for X following the existing test
style"` — capture the JSONL, identify the tool calls it made.

## Exercise 2 — Worktree isolation

Run a change with `--worktree`; inspect the diff in the worktree, merge it, then compare to
running the same in your working tree.

## Exercise 3 — Parallel fan-out

Pick 3 independent small tasks; run three `codex exec --worktree` in parallel; verify each,
merge in order. Note where specs collided.

## Exercise 4 — Trace debugging

Deliberately run an under-specified exec that goes wrong. Debug it *from the `--json` trace*
alone — find the step where it drifted.

## Related

- [Agentic Workflows overview](index.md)
- [Concepts](concepts.md)

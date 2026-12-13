# Supervising Autonomy — Exercises

!!! info "Discipline track (`ai-augmented-dev`)"

## Exercise 1 — Feel the sandbox

Run `codex exec -s read-only "add a line to file X"` — watch it correctly refuse/fail to write.
Then `workspace-write` — same task, it edits. Then reason about what `danger-full-access`
would additionally permit.

## Exercise 2 — Blast-radius sort

List 6 tasks (read code, fix a test, run a migration, update deps, deploy, refactor a module).
Assign each a sandbox + approval level and justify by *reversible blast radius*.

## Exercise 3 — The gate placement

For a risky task, run it with per-command approvals, note the friction; then in a worktree
with post-hoc diff review. Where was the gate actually informative vs theater?

## Exercise 4 — Trace audit

Run an exec with `--json`; afterward, list every command/tool call it made from the trace
alone. Would you have caught a dangerous step?

## Related

- [Supervising Autonomy overview](index.md)
- [Concepts](concepts.md)

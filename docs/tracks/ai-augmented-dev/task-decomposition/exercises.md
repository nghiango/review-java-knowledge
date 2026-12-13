# Task Decomposition — Exercises

!!! info "Discipline track (`ai-augmented-dev`)"

## Exercise 1 — The delegation matrix

Take your last week's work; put each task on the verifiable/reversible matrix. Which did you
do by hand that you should have delegated (and vice versa)?

## Exercise 2 — Split a mega-task

Take "migrate all X to Y" from your backlog. Decompose into units each with boundary +
interface + verification + join plan. Which are parallel-safe?

## Exercise 3 — Pilot first

Pick one unit from Exercise 2, write its spec, run it with `codex exec --worktree`, verify,
then write the *template* spec for the remaining units.

## Exercise 4 — The collision

Decompose a task two ways: by file-count split vs by directory ownership. Show why the first
breaks under parallel agents.

## Related

- [Task Decomposition overview](index.md)
- [Concepts](concepts.md)

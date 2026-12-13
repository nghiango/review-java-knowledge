# Agent Context — Exercises

!!! info "Discipline track (`ai-augmented-dev`)"

## Exercise 1 — Audit this repo

Read `AGENTS.md` and `.agents/skills/` here. Classify each piece: rule, skill, or hook? What's
the precedence? Where does the "no field injection" rule live — and could you violate it?

## Exercise 2 — Write a real AGENTS.md

For a project you know, write a tight AGENTS.md: stack, commands, conventions, pointers (not
prose). Then test it — does a fresh session follow it?

## Exercise 3 — Soft to hard

Take a convention you keep re-explaining. Move it into context; then design the *hook* that
enforces it deterministically (e.g. a pre-commit grep).

## Exercise 4 — Dilution drill

Take an over-long instructions file (yours or an example). Cut it to only load-bearing rules.
Verify behavior doesn't degrade.

## Related

- [Agent Context overview](index.md)
- [Concepts](concepts.md)

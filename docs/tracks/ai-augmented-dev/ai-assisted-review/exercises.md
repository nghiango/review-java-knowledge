# AI-Assisted Review — Exercises

!!! info "Discipline track (`ai-augmented-dev`)"

## Exercise 1 — Run it

`codex review` on a real PR. Classify each finding: true positive / false positive / bikeshed.
Compute precision.

## Exercise 2 — The residual human job

Take the same PR: what did the bot miss that a human reviewer should catch (intent, design,
domain correctness)?

## Exercise 3 — Tune for precision

Adjust the review config/context to cut the false-positive categories you saw. Re-run; did
precision improve without losing real findings?

## Exercise 4 — Bot as first pass

Design the flow: bot runs first, posts findings; human reviews *after* with the bot's findings
triaged. Write the criteria for which findings gate vs inform.

## Related

- [AI-Assisted Review overview](index.md)
- [Concepts](concepts.md)

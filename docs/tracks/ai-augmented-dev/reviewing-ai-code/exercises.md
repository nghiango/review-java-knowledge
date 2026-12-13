# Reviewing AI-Generated Code — Exercises

!!! info "Discipline track (`ai-augmented-dev`)"

## Exercise 1 — Spec-vs-diff

Have an agent make a change. Review the diff with the prompt in hand — find the hunk(s)
outside the requested scope.

## Exercise 2 — Find the slop

Get an agent to implement a feature; hunt specifically for: hallucinated API, over-engineering,
convention drift, and a test that asserts internals. Score how many you found vs missed.

## Exercise 3 — The lying test

Take an agent-written test. Answer: "would this fail if the implementation were wrong?" If no,
rewrite it to assert behavior.

## Exercise 4 — Build the checklist

Distill this repo's review needs into a 6-item AI-diff checklist (scope, intent, API,
convention, test honesty, hidden changes). Use it on the next real AI PR.

## Related

- [Reviewing AI Code overview](index.md)
- [Concepts](concepts.md)

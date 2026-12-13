# Testing AI-Generated Code — Exercises

!!! info "Discipline track (`ai-augmented-dev`)"

## Exercise 1 — The collusion

Have an agent write an impl *and* its tests in one session. Audit each test: does it assert
behavior or internals? Then deliberately break the impl — which tests actually catch it?

## Exercise 2 — Test-first

Same feature: prompt for *failing tests* against a contract you write, then have the impl
generated against them. Compare the test quality to Exercise 1.

## Exercise 3 — Split contexts

Generate tests in one `codex exec` session, the impl in another. Does the separation change
whether the tests could have caught a wrong impl?

## Exercise 4 — Property over example

Pick a domain function (e.g. `Similarity.cosine` in this repo). Write a *property* test
(symmetric, in [-1,1], cosine(x,x)=1) instead of examples. What does it catch that examples
don't?

## Related

- [Testing AI Code overview](index.md)
- [Concepts](concepts.md)

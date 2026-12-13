# Prompting for Code — Exercises

!!! info "Discipline track (`ai-augmented-dev`)"

## Exercise 1 — Weak vs strong

Take a task you recently did. Write the weak prompt ("add pagination"). Now rewrite it with
goal + constraints + pointers + verification. Run both with `codex exec`; diff the outputs.

*Target:* feel the constraint delta concretely.

## Exercise 2 — The missing constraint

Get an agent to produce code you *know* is wrong (e.g. "refactor OrderService") — find which
missing constraint caused the wrongness, add it, re-run.

*Target:* bad output = spec bug; debug the prompt.

## Exercise 3 — Verification-first

Write a prompt that ends with the exact build/test command and expected result. Run it; note
whether the agent self-corrected when the check failed.

*Target:* a checkable prompt produces checked code.

## Exercise 4 — Restart vs iterate

Take a task and deliberately give an under-specified prompt. Iterate twice in-session, noting
the drift; then restart with a rewritten prompt. Compare output and effort.

*Target:* know when to stop arguing and re-spec.

## Related

- [Prompting for Code overview](index.md)
- [Concepts](concepts.md)

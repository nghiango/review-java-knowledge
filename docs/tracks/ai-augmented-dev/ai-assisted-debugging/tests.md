# AI-Assisted Debugging — "Tests"

!!! info "Discipline track (`ai-augmented-dev`)"

The debugging process is verified by whether it finds the *cause*, not silences the symptom.

## Checks

- **Repro exists** — a test/script that triggers the bug before the fix.
- **Mechanism stated** — a causal explanation, not "this makes it pass."
- **Fix at the source** — the change is where the bad value originates, not the crash site.
- **Regression test** — the bug's repro becomes a test that stays green.

## Related

- [AI-Assisted Debugging overview](index.md)
- [Concepts](concepts.md)

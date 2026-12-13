# AI-Assisted Debugging — Exercises

!!! info "Discipline track (`ai-augmented-dev`)"

## Exercise 1 — Mechanism before fix

Take a real bug. Give the agent only the trace + relevant code; ask for *hypotheses and a
mechanism*, not a fix. Then pick the discriminating experiment yourself.

## Exercise 2 — The fix-spray trap

Ask an agent to fix a bug whose cause is upstream of the crash. Count how many rounds it takes
before it fixes the *source* vs the *site* — note what prompt gets it there.

## Exercise 3 — Trace digestion

Feed a `--json` agent trace or a long log to an agent; have it isolate the causal frames from
the cascade noise. Verify against the real cause.

## Exercise 4 — Repro first

Have the agent build a minimal reproducer for a flaky/concurrent bug (Awaitility-style).
No fix until the repro reliably triggers.

## Related

- [AI-Assisted Debugging overview](index.md)
- [Concepts](concepts.md)

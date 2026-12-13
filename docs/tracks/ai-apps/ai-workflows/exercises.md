# AI Workflows — Exercises

!!! info "Discipline track (`ai-apps`)"

Runnable on `MockLlmAdapter.scripted(...)` — each scripted reply is one workflow step.

## Exercise 1 — Chain with a gate

Build `extract → summarize`: step 1 must reply with JSON `{"facts": [...]}` (mock it); a gate
rejects non-JSON before step 2 runs. Test both the happy path and the gate-rejection path —
assert the second `chat()` never happens on rejection.

*Target:* gates between steps are code, not hope.

## Exercise 2 — A router

Script a classifier reply of `"billing"` and route to a billing-specialist prompt vs a
general one. Assert via `calls()` that the routing prompt and the specialist prompt were the
two requests made.

*Target:* classification + dispatch in two calls.

## Exercise 3 — Evaluator loop with a real validator

Generate "Java code" (scripted), validate it with a regex (`class \w+ \{` present); script
fail → retry-with-feedback → pass. Assert the retry prompt contains the feedback.

*Target:* programmatic evaluator > judge-LLM.

## Exercise 4 — Parallel with a failure

Two scripted branches via `CompletableFuture` over `chat`; make one branch throw. Decide and
implement a partial-failure policy (best-effort vs fail), and test it.

*Target:* fan-out needs an explicit join policy.

## Related

- [AI Workflows overview](index.md)
- [Concepts](concepts.md)

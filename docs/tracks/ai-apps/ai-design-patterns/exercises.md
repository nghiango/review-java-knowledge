# AI Design Patterns — Exercises

!!! info "Discipline track (`ai-apps`)"

## Exercise 1 — Name the pattern

For each of the track's modules (40, 41, 42, 43), name which patterns it implements and which
it *deliberately omits* — e.g., why does 42 have no Tool Registry?

*Target:* recognizing patterns in real code, not just definitions.

## Exercise 2 — Apply the wrong pattern on purpose

Replace `RagService`'s grounded template with a tool-calling loop (`search_docs` as a tool).
Run the tests; discuss what got worse (latency, unboundedness, lost citation contract).

*Target:* feel why Grounded Prompt beats a general loop for this job.

## Exercise 3 — Compose three patterns

Build `answerTicket`: Pipeline (classify → retrieve → draft) + Grounded Prompt (the retrieve
step) + Bounded Loop (a cite-validation retry). Drive it fully on mocks.

*Target:* patterns compose — real features are stacks of small ones.

## Exercise 4 — Spot the missing bound

Review a loop (real or written) with no `maxRounds`, no token budget, and a judge-LLM as the
only evaluator. List every way it can burn money; add the bounds.

*Target:* the Bounded Loop is non-negotiable.

## Related

- [AI Design Patterns overview](index.md)
- [Concepts](concepts.md)

# AI System Design — Exercises

!!! info "Discipline track (`ai-apps`)"

## Exercise 1 — Apply the six questions

Take a feature you know (your team's search, triage, code review, onboarding). Answer the
six design questions for it in a table like the worked examples — especially "workflow or
agent?" and "how is it verified?"

*Target:* the framework applied to a real case.

## Exercise 2 — Workflow or agent?

For each: docs Q&A, refund processing, codebase exploration, log triage, report generation —
say which control flow and why, in one line each. Where did you almost over-engineer?

*Target:* the default-to-workflow instinct.

## Exercise 3 — Assemble a minimal RAG+tool service

Compose `RagService` (42) + `ToolCallingService` (43): a query first retrieves docs, then may
call `create_ticket` if the answer isn't found. Drive it entirely on mocks.

*Target:* the skeleton is just composed ports.

## Exercise 4 — Write the runbook entry

For the service in Exercise 3, write the one-page runbook: what metrics, what alerts, what
degrades when the provider is down, and how a prompt/model change is rolled out.

*Target:* prod shape is part of the design, not an afterthought.

## Related

- [AI System Design overview](index.md)
- [Concepts](concepts.md)

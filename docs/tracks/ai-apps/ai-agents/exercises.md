# AI Agents — Exercises

!!! info "Discipline track (`ai-apps`)"

## Exercise 1 — Drive the real agent

Run: `codex exec -s read-only --json "list the modules in this repo and summarize what each covers"`.
Save stdout; find the "agent picked an action → observed result → next action" rhythm in the
JSONL. Identify which events are the *think* vs the *act* vs the *observe*.

*Target:* see the loop concretely in a production agent's event stream.

## Exercise 2 — The autonomy flag

Compare `codex exec -s read-only "add a README"` (refuses/can't write) vs `-s workspace-write`.
Explain in one paragraph why the sandbox flag — not a prompt — is the enforcement.

*Target:* blast-radius control is a mechanism, not an instruction.

## Exercise 3 — Build the loop

Extend module 43's `ToolCallingService` into a tiny agent: `agentLoop(goal, tools)` — model
emits `{"tool":...,"args":...}` or `{"done":"..."}`; loop with a max-iteration cap and a
stuck detector (same tool+args twice → abort). Script `MockLlmAdapter` to drive it.

*Target:* an agent is the tool loop + a goal + stop conditions.

## Exercise 4 — Wrap the CLI behind a port

Write an `AgentRunner` with `String run(String task, Duration timeout)` using
`ProcessBuilder("codex","exec","--json","-s","read-only","-o",...,task)` — bounded wait,
forcible kill on timeout, output from `-o`. Then a fake implementation for tests.

*Target:* a subprocess agent behind a testable seam.

## Related

- [AI Agents overview](index.md)
- [Concepts](concepts.md)
- [Tool Calling exercises](../tool-calling/exercises.md)

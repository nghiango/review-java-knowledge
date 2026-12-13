# AI Agents — Tests

!!! info "Discipline track (`ai-apps`)"

An agent loop is the [tool-calling loop](../tool-calling/tests.md) (module 43) under a goal —
the same scripted-mock approach applies, plus agent-specific properties.

## What to test

| Property | How |
|---|---|
| Termination | Script repeated tool requests forever → the iteration cap throws |
| Stop-on-done | Script tool-request → final-answer → assert exactly 2 LLM calls |
| Stuck detection | Script identical tool calls → assert the stuck detector aborts before cap |
| Goal check | Assert the "done" condition is evaluated, not assumed |
| Audit | Assert every action/result landed in the trace, in order |
| Gate | Script a request for a confirm-required action → assert the loop pauses for approval |

## Testing a subprocess agent (Codex CLI)

Wrap `codex exec` behind a small `AgentRunner` class; unit tests swap in a fake runner
returning canned `--json` events — the same mock-at-the-boundary discipline as
`MockLlmAdapter`. Assert: timeout enforced, `-s` flag set, output read from `-o`, failure
degrades. Never spawn a real agent in unit tests.

## Related

- [AI Agents overview](index.md)
- [Tool Calling tests](../tool-calling/tests.md)

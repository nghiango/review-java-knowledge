# AI Agents — Production Concerns

!!! info "Discipline track (`ai-apps`)"

## Failure modes

| Failure | Cause | Mitigation |
|---|---|---|
| Runaway loop | Goal uncheckable / stuck cycling | Iteration cap + token/time budget + stuck detector + "ask human" stop |
| Compounding error | Each step's small miss multiplies over a long horizon | Checkpoints, human review on long tasks, keep horizons short |
| Unauthorized action | Agent reached a tool it shouldn't | Tool allowlist + per-action permission + confirm gate on irreversible |
| Sandbox escape | Agent's effect exceeded intended scope | Real sandboxing (process/container/filesystem scope — Codex's `-s` model) |
| Undebuggable run | No trace of what it did or why | Full event log (Codex `--json` style); the trace is the audit |
| Cost blowup | A looping agent burns tokens | Token + wall-clock budgets per run; alert on spend-per-task |
| Silent wrongness | Agent "finished" with a bad answer | Goal-check / verifier step; treat "completed" ≠ "correct" |

## Observability

Per run: task id, iterations, tools invoked, tokens, wall-clock, stop reason
(done / cap / stuck / aborted). The metric that predicts problems: **stop-reason
distribution** — a rising "cap hit" rate means agents aren't converging.

## Related

- [AI Agents overview](index.md)
- [Tool Calling production](../tool-calling/production.md)

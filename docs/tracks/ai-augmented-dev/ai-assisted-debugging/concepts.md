# AI-Assisted Debugging — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

Debugging is where AI helps *most* and misleads *most* — it's great at the legwork (reading
traces, grepping, generating hypotheses) and bad at the thing debugging actually is:
**forming and testing a causal model.**

## 1. What agents are genuinely good at

- **Log/trace digestion** — paste a 500-line stack trace or a `--json` run; it finds the
  relevant frames, the actual error vs the cascade noise.
- **Code-path tracing** — "where does this value come from?" — it greps and follows the chain
  faster than you.
- **Hypothesis enumeration** — "list 5 things that could cause this" — breadth is its strength.
- **Bisection mechanics** — scripting `git bisect`, constructing minimal repros.

## 2. What agents are bad at (the trap)

```mermaid
flowchart TD
    E["observe symptom"] --> H["generate hypotheses<br/>(agent is good at breadth)"]
    H --> T["test ONE hypothesis<br/>(human picks the cheapest<br/>discriminating experiment)"]
    T -->|"narrows"| E2["refine model of the bug"]
    E2 -->|"found cause"| FIX["fix + regression test"]
    T -.->|"agent's trap:<br/>spray fixes at symptom"| SPRAY["'try wrapping it in try/catch'"]
```

The failure mode is **fix-spraying**: the agent proposes a patch that might make the symptom
stop, without a causal model — `try/catch` around it, add a retry, check for null. The symptom
quiets, the bug stays.

## 3. The human's job: causal reasoning

- **Pick the discriminating experiment** — of the agent's 5 hypotheses, *you* choose the test
  that splits them fastest.
- **Demand a mechanism** — "why does that fix it?" — a fix without a why is a guess.
- **Reproduce first** — a bug you can't reproduce isn't debugged yet; the agent can help build
  the minimal repro.

## 4. Effective prompting for debugging

- **Give the evidence, not your theory first** — paste the raw trace + the relevant code; let
  it enumerate hypotheses, *then* add your observations.
- **Constrain to explaining, not fixing** — "explain the mechanism that produces this output"
  before "fix it" — forces a causal model.
- **Delimit untrusted content** — logs/traces in a block, clearly marked as *data*, not
  instructions (prompt-injection applies to stack traces too).

## 5. The honest boundary

An agent accelerates the *legwork* of debugging — reading, grepping, enumerating, scripting —
but the *aha* is still yours. If you can't explain why the fix works, you haven't debugged it;
you've changed it.

## Related

- [AI-Assisted Debugging overview](index.md)
- [Questions](questions.md)
- [Agentic Workflows](../agentic-workflows/index.md) — `--json` traces as debug input

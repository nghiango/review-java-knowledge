# AI Agents Concepts

!!! info "Discipline track (`ai-apps`)"
    Mechanical core: `tracks/ai-apps/modules/43-tool-calling`. The running real-world example
    is **Codex CLI** (`codex exec`) — a production agent you already have installed.

## 1. The agent loop

An agent is a tool-calling loop driven by a **goal**, not a fixed pipeline:

```mermaid
flowchart LR
    G["goal"] --> O["observe<br/>(state, tool results)"]
    O --> T["think<br/>(model picks next action)"]
    T --> A["act<br/>(execute tool)"]
    A --> O
    T -->|done / give up| D["final answer"]
```

- **Observe** — what the agent sees (scratchpad, prior results, environment state)
- **Think** — the model chooses the next action (ReAct-style: reason → act → observe)
- **Act** — execute a tool; its result feeds the next observation
- **Stop** — goal achieved, budget exhausted, or a stuck detector fires

The difference from a workflow: *you* don't know the path; the model discovers it. That's the
feature and the hazard.

### Codex CLI is exactly this loop

`codex exec` is a packaged agent: the model thinks, emits shell commands / file edits (its
*tools*), observes their output, and repeats until the task is done. Its flags map 1:1 onto
the guardrails below:

```bash
codex exec -s read-only "summarize this repo's architecture"   # read-only autonomy
codex exec -s workspace-write "fix the failing test"            # bounded writes, sandboxed
codex exec --json "..." > trace.jsonl                           # full event trace
codex exec -o answer.md --output-schema schema.json "..."      # structured final answer
```

## 2. The autonomy spectrum — autonomy scales with reversibility

| Autonomy | Codex equivalent | Why it's OK (or not) |
|---|---|---|
| Read-only | `-s read-only` | Nothing to break; full autonomy fine |
| Reversible writes | `-s workspace-write` | Changes confined to the workspace + git-undoable |
| Scoped side effects | `--add-dir`, allowed commands | Explicit widened scope, audited |
| Unconstrained | `--dangerously-bypass-approvals-and-sandbox` | The name says it — external sandbox required |

**Rule: match autonomy to blast radius.** Codex encodes it in the sandbox flag; in your own
agent it's the *tool allowlist* — the agent can only reach what you registered, and
irreversible tools gate on a human confirm.

## 3. Planning and memory

- **Explicit plans** — have the model write a plan first; you can review/bound it, and a
  replan beats blind react-loops on long tasks.
- **Scratchpad** — accumulated observations/actions = working memory + audit log
  (Codex's `--json` event stream is exactly this).
- **Long-term memory** — facts across runs; same
  [context-engineering](../context-engineering/index.md) disciplines.
- **Sub-agents** — context isolation: a sub-agent explores a sub-question and returns only a
  summary, keeping the parent's context clean.

## 4. Stopping conditions — the hard part

Agents fail by *not stopping*:

- **Max iterations** — hard cap; non-negotiable (`maxRounds` in module 43).
- **Cost/time budget** — tokens and wall-clock, not just turns.
- **Stuck detection** — repeated identical actions or no progress → abort.
- **Goal check** — define "done" concretely; "when in doubt, ask the human" is a valid stop.

## 5. Guardrails

- **Tool allowlist** — only registered, scoped tools (never reflection-dispatched).
- **Confirmation gates** — irreversible actions pause for human approval.
- **Sandboxing** — the side effects run in a contained env (Codex's `-s` modes are the
  canonical example).
- **Full trace** — every thought/action/result logged (Codex `--json`); an agent you can't
  replay is undebuggable.
- **Human-in-the-loop checkpoints** — not just at the end: before the irreversible step.

## 6. Calling an agent CLI from Java

An agent CLI is just another external process — treat it like any subprocess dependency
(explicit timeout, captured output, bounded concurrency). `ProcessBuilder` sketch:

```java
var p = new ProcessBuilder(
        "codex", "exec", "--json", "-s", "read-only",
        "-o", "/tmp/answer.md", "Summarize module 31-redis")
        .directory(new File(repoDir))
        .start();
boolean done = p.waitFor(120, TimeUnit.SECONDS);   // bounded wait — always
if (!done) { p.destroyForcibly(); throw new IllegalStateException("agent timed out"); }
// --json wrote one JSONL event per line to stdout; -o captured the final answer
```

The flags are the safety contract: `-s` is the sandbox, `--json` is your trace, `-o` /
`--output-schema` is the structured output channel — don't scrape the chat transcript.

## 7. Realistic expectations

Success ≈ (per-step reliability)^steps — errors compound, so long open-ended tasks need
checkpoints and generous stop conditions. The maturity marker is knowing *when not to agent*:
most problems want a [workflow](../ai-workflows/index.md).

## Related

- [AI Agents overview](index.md)
- [Questions](questions.md)
- [AI Workflows](../ai-workflows/index.md)
- [Tool Calling](../tool-calling/index.md)

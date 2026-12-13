# Agentic Workflows — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

The difference between "chatting with a model" and a **workflow**: a workflow runs the agent
as a process — non-interactive, scripted, isolated, and inspectable. Codex CLI's `exec`
subcommand is the concrete shape.

## 1. The headless agent: `codex exec`

```bash
codex exec -s workspace-write "implement the change described in TASK.md"
```

- **Non-interactive** — runs to completion in a shell/CI, no chat loop.
- **`-s <mode>`** — sandbox: `read-only` | `workspace-write` | `danger-full-access`
  (see [supervising-autonomy](../supervising-autonomy/index.md)).
- **`--json`** — emits a JSONL event stream (turns, tool calls, results) → the trace is
  *data*, pipeable into logs/eval.
- **`cd <dir>`** — run scoped to a directory/worktree.

This is the building block: an agent as a composable command with a sandbox + a trace.

## 2. Sessions & resume

`codex resume` / sessions let you continue a prior run rather than re-explaining. Use it to
**iterate on a result** — but note the [prompting-for-code](../prompting-for-code/index.md)
rule: resume to refine, *restart* when the approach is wrong.

## 3. Worktrees — isolation that scales

```bash
codex exec --worktree "..."     # agent works in an isolated git worktree
```

- The agent edits a **throwaway copy** — your working tree stays clean.
- Parallel agents each get their own worktree → no cross-clobbering.
- Review the worktree's diff, then merge or discard — the *blast radius is the branch*.

## 4. Parallel fan-out

```mermaid
flowchart LR
    SPEC["decompose into<br/>independent units"] --> A & B & C
    A["codex exec --worktree<br/>unit A"] --> VA["verify A"]
    B["codex exec --worktree<br/>unit B"] --> VB["verify B"]
    C["codex exec --worktree<br/>unit C"] --> VC["verify C"]
    VA & VB & VC --> JOIN["human review<br/>+ merge"]
```

The pattern this very track was built with: 12 independent page-sets, each verified by
`mkdocs build --strict`, merged under human review. Requirements — disjoint ownership,
per-unit verification, a join plan (see [task-decomposition](../task-decomposition/index.md)).

## 5. Agents in CI

`codex exec` is a shell command, so it slots into CI:

- **`codex review`** — machine review of a diff in the pipeline (see [ai-assisted-review](../ai-assisted-review/index.md)).
- **Scheduled/triggered exec** — "update the lockfile and open a PR" as a cron-shaped agent job.
- **`--json` traces in CI** — capture the agent's event stream as a build artifact for audit.

Rule for CI agents: **tightest sandbox + no secrets** — a CI agent is untrusted code with
credentials; see [agent-security](../agent-security-secrets/index.md).

## 6. The workflow is inspectable

`--json` turns "what did the agent do" into answerable data: which files it read, which
commands it ran, how many turns, where it looped. That trace is your debugging surface when
output disappoints — read the trace before re-prompting.

## Related

- [Agentic Workflows overview](index.md)
- [Questions](questions.md)
- [Supervising Autonomy](../supervising-autonomy/index.md)

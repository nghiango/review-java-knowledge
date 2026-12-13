# Supervising Autonomy — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

"Should the agent be autonomous?" is the wrong question — autonomy is a **dial**, not a
switch. The skill is setting it correctly per task: enough freedom to be useful, tight enough
that a mistake stays contained.

## 1. The sandbox levels (Codex CLI as the concrete example)

```mermaid
flowchart LR
    RO["read-only<br/>can read + answer;<br/>cannot change anything"]
    WW["workspace-write<br/>can edit the repo;<br/>no network / limited side effects"]
    FA["danger-full-access<br/>full system;<br/>highest capability + blast radius"]
    RO -->|"more capability<br/>more risk"| WW --> FA
```

| Mode | Use for | Never for |
|---|---|---|
| `read-only` | Questions, exploration, review, "find where X" | Anything that must write |
| `workspace-write` | Real code changes, tests, refactors | Untrusted content / broad creds |
| `danger-full-access` | Rare, deliberate, supervised | Anything you can't audit after |

**Default to the tightest mode that can do the job.** `workspace-write` covers almost all
real delegation; `danger-full-access` should require a reason.

## 2. Approvals — the human gate granularity

Codex's `--ask-for-approval` / approval modes control *how often the agent pauses for you*:

- **Untrusted / on-failure** — agent asks before risky commands; you approve each.
- **On-request / never** — it decides; you review *after* via the diff + trace.

The trade: **frequent approvals** = tight control, kills flow; **post-hoc review** = fast,
requires you to actually review. Choose by blast radius, not by vibe.

## 3. Blast radius is the sizing input

```mermaid
flowchart TD
    Q{"worst case if the agent<br/>does exactly the wrong thing?"}
    Q -->|"reads only"| RO2["read-only + no approval needed"]
    Q -->|"edits one module,<br/>revertible"| WW2["workspace-write + post-hoc review"]
    Q -->|"touches creds, prod,<br/>shared state"| H["human-gated: approvals on,<br/>maybe don't delegate"]
```

Match the sandbox to the *reversible blast radius*, not the task's size:

- **Reversible + small** (edit + test in a worktree) → loose supervision.
- **Irreversible or wide** (push, prod, secrets, shared infra) → approvals on, or don't delegate.

## 4. Where the checkpoints go

Cheap checkpoints, placed deliberately:

- **Before side effects** — approve the *plan* before the agent runs destructive/network calls.
- **At the diff** — the worktree diff is the natural checkpoint; review before merge.
- **At the trace** — `--json` tells you what it *did*; read it for anything above trivial.
- **Not per-keystroke** — approving every read is supervision theater.

## 5. Anti-patterns

- **Max-autonomy-by-default** — `danger-full-access` "because it's faster" until it isn't.
- **Approval fatigue** — gating everything → you stop reading → no real gate.
- **Trust without a check** — loose sandbox *and* no review = hope as a strategy.
- **Delegating the irreversible** — "apply the migration to prod" is not a workspace-write task.

## Related

- [Supervising Autonomy overview](index.md)
- [Questions](questions.md)
- [Agent Security & Secrets](../agent-security-secrets/index.md)

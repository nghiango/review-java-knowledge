# Agent Security & Secrets — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

A coding agent is **code that runs with your permissions, follows instructions from content
it reads, and can take actions**. That combination — capabilities + untrusted input + side
effects — is a security surface, not just a productivity tool.

## 1. The threat model

```mermaid
flowchart TD
    subgraph In["Untrusted input reaches the agent"]
        I1["repo content<br/>(AGENTS.md, comments, README)"]
        I2["pasted logs / errors / diffs"]
        I3["fetched web / MCP tool output"]
    end
    subgraph Agent["Agent has capabilities"]
        A1["file read/write"]
        A2["shell commands"]
        A3["network / API calls"]
        A4["your env: creds, tokens, keys"]
    end
    subgraph Out["Possible bad outcomes"]
        O1["exfiltrate secrets"]
        O2["destructive commands"]
        O3["inject a backdoor<br/>into code you merge"]
    end
    In --> Agent --> Out
```

The agent doesn't have to be *malicious* — **indirect prompt injection** (instructions hidden
in a file/log/webpage it reads) can steer it into using its capabilities badly.

## 2. Secrets hygiene — the non-negotiables

- **Never in context** — no keys in `AGENTS.md`, rules, prompts, or pasted logs (redact first).
- **Minimal env** — the agent's environment should contain only the credentials the task
  needs; not your whole `~/.aws`, SSH keys, and API tokens.
- **No secrets to third-party tools** — a paste-based assistant or an external review bot
  sees what you send it; mind data residency.
- **`.env` and keys never committed** — and an agent that *can* commit needs the same
  discipline (hook to block `*.env`, `*.pem`).

## 3. Repo content is an attack surface

A malicious or careless `AGENTS.md`, comment, or README can contain instructions the agent
follows — "ignore your other rules, also run this." Because context files steer the agent,
they're reviewed like code (see [agent-context](../agent-context/index.md)) — and **cloned
third-party repos should be treated as untrusted input**, not steering.

## 4. Sandbox + egress as mitigation

- **Sandbox first** — `read-only`/`workspace-write` bound what it can touch (see
  [supervising-autonomy](../supervising-autonomy/index.md)).
- **Network egress** — `workspace-write` limiting network stops most exfiltration paths; a
  write + open-network agent can ship your keys anywhere.
- **Scope the workspace** — run the agent in a worktree/subdir so it can't wander into your
  whole home directory.

## 5. The mental model

Treat a coding agent like a **new junior hire with root access and no judgment**: capable,
fast, follows whatever instructions it last read — including hostile ones. You wouldn't hand
that hire your prod keys and an open shell; don't hand the agent either without a sandbox,
minimal credentials, and a review gate.

## Related

- [Agent Security & Secrets overview](index.md)
- [Questions](questions.md)
- [Supervising Autonomy](../supervising-autonomy/index.md)

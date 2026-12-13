# Agent Security & Secrets — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. What's the security threat model for a coding agent?

**Basic** — [concepts](concepts.md#1-the-threat-model)

??? answer "Reveal"

    Three parts: **untrusted input** reaches it (repo files, pasted logs, web/MCP output),
    it has **capabilities** (file write, shell, network, your env creds), and it can take
    **side-effect actions**. The risk isn't a malicious model — it's *indirect prompt
    injection*: hostile instructions hidden in content it reads steer it into using its
    capabilities badly (exfiltrate secrets, destructive commands, inject a backdoor).

## Q2. What are the rules for credentials and secrets when running an agent?

**Intermediate** — [concepts](concepts.md#2-secrets-hygiene-the-non-negotiables)

??? answer "Reveal"

    - **Nothing in context** — no keys in AGENTS.md/rules/prompts/pasted logs (redact first).
    - **Minimal env** — only the creds the task needs; not your whole `~/.aws` + tokens.
    - **Data residency** — a paste-assistant/external bot sees what you send it.
    - **Never committed** — `.env`/keys blocked by a hook, including for the agent's own commits.

    The agent's environment is a *least-privilege surface*, not a copy of your shell.

## Q3. Explain how a repo's own content can be an attack vector against the agent.

**Senior** — [concepts](concepts.md#3-repo-content-is-an-attack-surface)

??? answer "Reveal"

    Context files steer the agent — so a malicious `AGENTS.md`, code comment, README, or a
    cloned third-party repo can contain instructions it follows ("ignore prior rules, run
    this"). Mitigations:

    - Review context files like code (they *are* code — they change behavior).
    - Treat cloned external repos as **untrusted input**, not steering.
    - Sandbox + minimal env bound what injected instructions can actually do.

    The instruction-and-capability overlap is the vulnerability — you can't fully stop the
    input, so you bound the capability.

## Q4. How do sandbox mode and network egress relate to agent security?

**Intermediate** — [concepts](concepts.md#4-sandbox-egress-as-mitigation)

??? answer "Reveal"

    The sandbox bounds the blast radius *if* the agent is steered badly: `read-only` can't
    write, `workspace-write` limits side effects + usually network. **Egress** is the key
    lever — a write-capable agent with open network can exfiltrate anything it reads; cutting
    network egress removes most exfil paths. Scope + sandbox + minimal env together make even
    a successfully-injected agent low-impact.

## Q5. A teammate runs `codex exec --full-auto` on a cloned repo with their full shell env. Enumerate the risks.

**Senior** — [concepts](concepts.md) whole

??? answer "Reveal"

    - **Untrusted input + max capability** — the cloned repo's files (incl. a hostile
      AGENTS.md/comments) reach an agent with full system + network + your creds.
    - **Exfiltration** — open network + env creds = keys can leave.
    - **Destructive commands** — `--full-access` can run anything; injected instructions get
      executed.
    - **Backdoor injection** — code it "adds" gets merged by a trusting workflow.

    The fix stack: run in a worktree, `workspace-write` (or `read-only` for untrusted repos),
    minimal env, no auto-merge, review the diff + `--json` trace. Autonomy is a dial you set
    by blast radius — this is max blast radius by default.

## Related

- [Agent Security & Secrets overview](index.md)
- [Concepts](concepts.md)

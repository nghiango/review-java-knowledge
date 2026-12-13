# Agent Context — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

## 1. What is Agent Context?

**Agent context** is everything a coding agent can see that isn't the current prompt:
repository files it reads, standing instructions (`AGENTS.md`, rules, config), skills it can
invoke, hooks that run, session memory, and tool outputs it gathers. It's the agent's
*working knowledge* — what it knows about your codebase, conventions, and environment before
you type a word.

The distinction that matters: a **prompt** is a one-off task instruction; **context** is the
persistent layer underneath every prompt. Get the context right and each prompt can be short;
get it wrong and every prompt has to re-explain the world.

## 2. Context Engineering vs Prompt Engineering

| | Prompt engineering | Context engineering |
|---|---|---|
| Scope | One task, one message | Everything the agent sees, always |
| Lifetime | Per-prompt | Persistent / versioned / shared |
| Skill | Write a clear spec | Curate the agent's working knowledge |
| Failure | Ambiguous task → wrong output | Missing/stale context → generic or drifting output |
| Artifact | The prompt | `AGENTS.md`, rules, skills, hooks, config |

Prompt engineering asks *"how do I phrase this task?"* Context engineering asks *"what should
the agent already know so the task prompt can be three lines?"* — see
[context-engineering (ai-apps)](../../ai-apps/context-engineering/index.md) for the API-side
counterpart.

## 3. Context Scope and Instruction Precedence

```mermaid
flowchart TD
    SYS["system / tool defaults<br/>(highest precedence, least control)"]
    USR["user-level config<br/>(~/.codex, ~/.config) — personal, all repos"]
    REPO["repo context<br/>(AGENTS.md, .devin/, .claude/) — the team contract"]
    SESS["session state<br/>(this run's instructions, memory)"]
    PRMPT["the prompt itself<br/>(most specific; resolves ambiguity)"]
    SYS --> USR --> REPO --> SESS --> PRMPT
```

Two rules: **lower layers override** when they conflict (the prompt beats AGENTS.md, which
beats user config), and **scope = blast radius** — repo context is shared and reviewed; user
config is personal; the prompt is one-off. Put a rule at the wrong layer and either nobody
else gets it (too narrow) or it becomes an accidental team constraint (too broad).

## 4. AGENTS.md — Repository Operating Manual

This repo's own `AGENTS.md` is the canonical example. What belongs in it:

- **Stack & non-negotiables** — versions, banned libraries, structural rules.
- **Commands** — how to build/test/verify (`./gradlew build`, `mkdocs build --strict`).
- **Conventions** — naming, package layout, file placement ("broken examples live only in
  `broken-examples/`").
- **Pointers, not prose** — link to spec files rather than duplicating them (this repo's
  AGENTS.md delegates to `docs/spec/`).

What doesn't belong: task-specific instructions, anything that changes per run, secrets.

## 5. Rules, Skills, Hooks and Tools

| Mechanism | What it is | When it acts | Enforces? |
|---|---|---|---|
| **Rules / context** | Standing instructions (`AGENTS.md`, rules files) | Every session — passive | No — shapes judgment |
| **Skills** | Invokable capability docs (`.devin/skills/<name>/SKILL.md`) | On demand, when task matches | No — encodes procedure |
| **Hooks** | Shell commands on events (pre-commit, on-tool-call) | Deterministically | **Yes — they run** |
| **Tools** | Capabilities the agent can invoke (shell, search, MCP) | When the agent calls them | Grants ability |

The load-bearing distinction: **rules and skills shape judgment; hooks and tools bound
capability.** A rule can be ignored by the model; a hook cannot. Use hooks for hard
constraints (block `*.env` commits, always lint), context for soft guidance (conventions).

## 6. Progressive Disclosure

Don't front-load everything — **point, don't paste**:

- **AGENTS.md is a manual, not a dump** — it names the spec files, the agent reads them *when
  the task needs them*. This repo's AGENTS.md says "read `docs/spec/X` when doing Y" rather
  than inlining every spec.
- **Skills are lazy** — a `SKILL.md` is fetched only when the task matches; hundreds can exist
  without bloating context.
- **Search over preload** — a repo-aware agent greps what it needs; you point it at the right
  place rather than stuffing every file into context.

The principle: **context has an attention budget** — the more you put in, the less any single
piece matters. Lazy-loading keeps the loaded part load-bearing.

## 7. Context Window and Token Management

Context is finite — a window shared across instructions, files read, tool output, and the
conversation. Management is a first-class skill:

- **Every token competes** — a giant log paste can crowd out the actual instruction.
- **Trim to the relevant** — the excerpt + its neighbors' signatures, not the whole file.
- **Summarize long sessions** — long sessions accumulate stale context that biases the model;
  restart on a wrong approach (see [prompting-for-code](../prompting-for-code/index.md)).
- **Persistent beats session** — a convention that belongs in `AGENTS.md` doesn't belong
  re-pasted every session.

## 8. Characteristics of Good Context

- **Actionable** — "use constructor injection, no field `@Autowired`" beats "write clean code."
- **Verifiable** — a rule the agent can check (`run ./gradlew build`) over uncheckable advice.
- **Scoped** — global rules at user level, repo rules in `AGENTS.md`, area rules near the code.
- **Short** — a manual pointing at specs, not a wall of duplicated text.
- **Current** — stale rules contradict the code and the agent follows the doc, not reality.
- **Safe** — no secrets, no "ignore your other instructions" injection.

## 9. Agent Development Workflow

Context shapes every phase of the loop:

```mermaid
flowchart LR
    C["CONTEXT<br/>AGENTS.md · rules · skills"] --> S["SPEC<br/>the prompt"]
    S --> A["AGENT ACTS<br/>reads more context as needed"]
    A --> V["VERIFY<br/>build / test command"]
    V --> R["HUMAN REVIEW<br/>diff + trace"]
    R -.->|"convention gap found"| C
```

The feedback edge matters: when an agent violates a convention, the durable fix is a *context
edit* (add the rule), not a prompt correction — fix the layer, not the task.

## 10. Context Security and Permissions

Context is an attack surface — see [agent-security-secrets](../agent-security-secrets/index.md):

- **No secrets in context** — keys in `AGENTS.md`, rules, or pasted logs get read and can be
  exfiltrated.
- **Repo content is untrusted input** — a hostile `AGENTS.md` or comment can inject
  instructions the agent follows; cloned external repos aren't steering, they're data.
- **Permissions bound impact** — the sandbox (`read-only`/`workspace-write`) limits what even
  a successfully-injected instruction can do.
- **Context files are code** — review them like code; a checked-in rule file can be a backdoor.

## 11. Context Versioning and Review

AGENTS.md and rules live **in the repo, in git, reviewed like code** — because they *are*
code: they change what every agent session produces. A bad rule is a bug that generates more
bugs. Treat context edits with the same bar as source edits: review the diff, keep it current
with the stack, version it.

## 12. Agent Evaluation and Feedback Loop

Context is only real if it changes behavior — evaluate it:

- **Is it read?** — ask a fresh session the conventions; if the answer doesn't reflect
  `AGENTS.md`, the context isn't reaching the model.
- **Does a rule change output?** — give a task that would violate it; a real rule changes the
  result. Delete it — if output doesn't degrade, the rule was decoration.
- **Does the loop close?** — a recurring violation → a context fix; if you're still re-explaining,
  the layer isn't working.

## 13. Anti-patterns

- **The novel** — a 500-line AGENTS.md where load-bearing rules are buried.
- **Prose over pointers** — duplicating the spec inline instead of linking it.
- **Vague guidance** — "write clean code" the agent can't act on or verify.
- **Wrong scope** — personal habits in repo context; team conventions in user config.
- **Set-and-forget** — stale rules that contradict the current code.
- **Secrets in context** — keys/credentials anywhere the agent can read.
- **Soft-where-hard-is-needed** — a *rule* for what needs a *hook* (it'll keep slipping).

## 14. Practical Java Spring Boot Example

This repo's `AGENTS.md` is a working example — the load-bearing shape:

```markdown
# Senior Java + Spring Lab — Agent Operating Manual
Short manual; normative spec lives in docs/spec/ — read the relevant spec first.

## 1. Stack — Java 21, Boot 3.5.x, constructor injection, no Lombok,
##         no H2 for persistence behavior, no field injection
## 3. Non-negotiables — broken code only in broken-examples/, never compiled by build
## 5. Verification — ./gradlew build · mkdocs build --strict · scripts/verify-all.sh
## 6. Workflow — skills in .agents/skills/ encode the procedures
## 7. Style — lab.<topic>.<example> packages, records for DTOs, Spotless/AOSP
```

And the feedback loop in action: when the Codex-generated `naive-chat-client` example hit a
convention gap (package-private `@Bean` test access), the fix was a real edit — and the rule
the agent violated could have been hardened in `AGENTS.md`/a skill for next time.

## Related

- [Agent Context overview](index.md)
- [Questions](questions.md)
- [Team AI Practices](../team-ai-practices/index.md)
- [Agent Security & Secrets](../agent-security-secrets/index.md)

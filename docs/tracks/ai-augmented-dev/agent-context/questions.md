# Agent Context — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. What is an AGENTS.md and why does it beat repeating instructions in every prompt?

**Basic** — [concepts](concepts.md#4-agentsmd-repository-operating-manual)

??? answer "Reveal"

    A repo-root file agents read that holds the project's operating manual: stack, commands,
    conventions, constraints. It beats per-prompt repetition because it's **versioned,
    shared, and reviewed** — the whole team and every agent session get the same steering,
    and a convention change is one edit, not a hundred re-prompts. It's context as code.

## Q2. Rules vs skills vs hooks — what's the difference, and when do you use each?

**Intermediate** — [concepts](concepts.md#5-rules-skills-hooks-and-tools)

??? answer "Reveal"

    - **Rules/context** — advisory standing instructions; guide behavior; can be ignored.
    - **Skills** — reusable procedures the agent invokes when a task matches (e.g. "how to
      write a broken example"); advisory.
    - **Hooks** — automated event-driven actions; *conditional* — they run, but can be
      bypassed (`git commit --no-verify`) and don't by themselves *enforce*.
    - **Tools** — executable capabilities; permission-dependent.
    - **Enforcement** lives in permissions, sandbox, and *required* CI gates + human approval —
      not in "the check ran."

    Use rules for guidance, skills for procedure, hooks to automate checks — and required
    gates/permissions for actual boundaries.

## Q3. A teammate's agent keeps committing code that violates conventions — what's the durable fix?

**Intermediate** — [concepts](concepts.md#5-rules-skills-hooks-and-tools)

??? answer "Reveal"

    Not a better prompt — a better **steering layer**:

    1. Put the convention in `AGENTS.md` so it's in every session (advisory).
    2. If it's recurring procedure, a **skill**.
    3. If it must *not slip*, a **required gate** — a CI check that's required to merge, or
       sandbox/permissions, not just a local hook (`--no-verify` bypasses it).

    The escalation rule: prompt fixes the task, AGENTS.md fixes the convention — but a
    *boundary* needs enforcement, and enforcement is required gates and permissions, not an
    advisory or a bypassable check.

## Q4. Where should a rule live — user config, AGENTS.md, or a scoped rules file?

**Senior** — [concepts](concepts.md#3-context-scope-and-instruction-precedence)

??? answer "Reveal"

    By **scope** — where the rule should apply, which is also its blast radius:

    - **Repo-wide, team-shared** → `AGENTS.md` (versioned, reviewed).
    - **Personal preference across repos** → user config (`~/.config/…`).
    - **Scoped to one area** → a per-directory rules file if the tool supports it.
    - **One-off** → the prompt itself.

    Wrong scope is the bug: a personal habit in AGENTS.md becomes a team constraint; a team
    convention in user config reaches nobody else.

    Note this is a *scope* question, not a *precedence* one — where a rule applies ≠ which
    instruction wins on conflict (system policy can outrank a prompt regardless of scope).

## Q5. Your AGENTS.md grew to 500 lines of detailed instructions and agent behavior got *worse*. Why?

**Senior** — [concepts](concepts.md#8-characteristics-of-good-context)

??? answer "Reveal"

    Context dilution — a wall of instructions where the load-bearing rules are buried, so the
    model attends to the loudest, not the most important. Fix it like code hygiene:

    - **Pointers over prose** — link to `docs/spec/…` instead of inlining it (this repo's
      AGENTS.md delegates to the spec for exactly this reason).
    - **Actionable only** — cut anything the agent can't act on or verify.
    - **Split by scope** — general rules at root, area-specific near the code.
    - **Test it** — a context file that doesn't change behavior is decoration.

## Related

- [Agent Context overview](index.md)
- [Concepts](concepts.md)

# Supervising Autonomy — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. Explain the difference between `read-only`, `workspace-write`, and `danger-full-access`. Which do you reach for by default?

**Basic** — [concepts](concepts.md#1-the-sandbox-levels-codex-cli-as-the-concrete-example)

??? answer "Reveal"

    - `read-only` — agent can read/answer, change nothing → questions, exploration, review.
    - `workspace-write` — edits the repo, limited/no network → almost all real delegation.
    - `danger-full-access` — full system, network → rare, deliberate, audited.

    Default to `workspace-write` (or `read-only` for pure Q&A). The rule: *tightest mode that
    can still do the job* — you escalate for a reason, not by default.

## Q2. When do you use pre-approval gates vs post-hoc diff review?

**Intermediate** — [concepts](concepts.md#2-approvals-the-human-gate-granularity)

??? answer "Reveal"

    By **blast radius and reversibility**:

    - **Approvals on** when steps are risky or irreversible — network calls, shared state,
      anything you can't cleanly revert.
    - **Post-hoc review** when the change is contained and revertible — code in a worktree;
      the *diff* is the checkpoint, so gate at merge, not per-command.

    The failure mode of always-approving is approval fatigue — you stop actually reading and
    the gate becomes theater.

## Q3. How do you decide the right autonomy level for a task?

**Intermediate** — [concepts](concepts.md#3-blast-radius-is-the-sizing-input)

??? answer "Reveal"

    Ask: *"what's the worst case if it does exactly the wrong thing, and can I revert it?"*
    Match the sandbox to the reversible blast radius, not task size — a tiny irreversible
    task (push to prod) needs more gating than a big reversible one (whole-module refactor in
    a worktree).

## Q4. A teammate runs every agent with full access "because approvals slow me down." What's the argument against?

**Senior** — [concepts](concepts.md#5-anti-patterns)

??? answer "Reveal"

    Speed is real, but they're buying it with an unbounded blast radius *and* no real gate —
    "approvals slow me down" usually means "I don't review either." The fix isn't per-command
    approval (that's the fatigue trap), it's **containment + a real checkpoint**: keep the
    work in a worktree/sandbox so the blast radius is bounded, and gate at the diff — which
    is the point where you'd pay attention anyway. Fast *and* bounded beats fast and hoping.

## Q5. Design the supervision plan for an agent that must (a) explore the codebase, (b) make changes, (c) run migrations.

**Scenario** — [concepts](concepts.md) whole

??? answer "Reveal"

    Split by phase, because blast radius differs:

    - **(a) Explore** → `read-only`, no approvals needed — nothing to break.
    - **(b) Change code** → `workspace-write` in a worktree, post-hoc diff review — revertible.
    - **(c) Migrations** → *not* delegated blind: approvals on or human-run, against a
      disposable/Staging copy first; prod migrations are a human-with-assist task.

    The mistake is one flat autonomy level for all three — the supervision should track the
    risk of the *phase*, not the task as a whole.

## Related

- [Supervising Autonomy overview](index.md)
- [Concepts](concepts.md)

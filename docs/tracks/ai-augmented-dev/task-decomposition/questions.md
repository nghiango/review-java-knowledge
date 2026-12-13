# Task Decomposition — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. How do you decide whether a task should go to an AI agent or be done yourself?

**Basic** — [concepts](concepts.md#1-the-delegation-decision)

??? answer "Reveal"

    Two questions: **(a) can I write a check that proves it worked?** (build, test, readable
    diff) and **(b) how costly is it if it's wrong?** Delegate when verifiable + reversible —
    boilerplate, tests, mechanical refactors, doc sets. Keep in hand when "correct" is a
    judgment call or the blast radius is large — core design, security logic, novel logic.

    The honest edge: if speccing it takes longer than doing it, do it yourself.

## Q2. An agent half-finished a large refactor — was the model bad, or the task?

**Intermediate** — [concepts](concepts.md#2-sizing-what-an-agent-can-hold)

??? answer "Reveal"

    The task — it was too big. An agent's reliable span is about one focused PR. "Migrate the
    module" has no checkable boundary, so it drifts. Fix: decompose into units each with a
    boundary, an interface, and a verification ("update X following Y's pattern; run
    `:x:test`"), then run them — sequentially if dependent, in parallel if independent.

## Q3. How do you decompose work for *parallel* agents safely?

**Senior** — [concepts](concepts.md#3-decomposition-shapes) + [agentic-workflows](../agentic-workflows/index.md)

??? answer "Reveal"

    - **Independence is the requirement** — units must not touch each other's files or
      state; shared files = merge collisions and cross-talk.
    - **Isolation** — separate worktrees/branch per agent (Codex `--worktree`) so they can't
      clobber each other.
    - **Explicit ownership** — each unit's spec names the dirs it may write.
    - **Verification per unit** — each runs its own check; a green unit merges independently.
    - **Join plan** — review units separately; merging N half-correct units is worse than one.

    The classic trap: two agents editing the same file or the same shared spec — decompose by
    *ownership boundary*, not just "split the work."

## Q4. A teammate delegates everything to agents and reviews nothing. What's the failure mode?

**Intermediate** — [concepts](concepts.md#5-anti-patterns)

??? answer "Reveal"

    They became the test suite's *skip* button: unverified, unreviewed code merges, and the
    compounding cost shows up later — convention drift, subtle bugs, code nobody understands.
    The pipeline shape exists for a reason: agent generates, a mechanical check verifies,
    *a human judges*. Removing the last step is how AI-assisted velocity becomes AI-assisted
    technical debt.

## Q5. You have a 200-file migration. Design the delegation plan.

**Scenario** — [concepts](concepts.md) whole

??? answer "Reveal"

    - **Decompose by module/package**, not by file — ownership boundaries are directories.
    - **Pilot first** — delegate ONE representative unit, verify it, and turn the prompt+check
      into a template; don't run 200 units on an untested spec.
    - **Parallelize** the independent units across worktrees; serialize anything that touches
      shared config/infrastructure (do that by hand or last).
    - **Verify per unit** — the build/test command is part of each spec.
    - **Human gate at the join** — review the pattern on a few units, spot-check the rest;
      merge in order, keep the mechanical part (formatting, import fixes) automated.

    The skill is the *plan*, not the 200 prompts.

## Related

- [Task Decomposition overview](index.md)
- [Concepts](concepts.md)

# Agentic Workflows — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. What's the difference between `codex` interactive mode and `codex exec`?

**Basic** — [concepts](concepts.md#1-the-headless-agent-codex-exec)

??? answer "Reveal"

    `codex` is the interactive chat loop — you steer turn by turn. `codex exec` is **headless**:
    one prompt, runs to completion, designed for scripts and CI. The important parts of exec:
    `-s` picks the sandbox, `--json` gives a machine-readable event trace, `--worktree`
    isolates it. Exec is what turns an agent into a composable workflow step.

## Q2. How do you run several agents in parallel without them clobbering each other?

**Intermediate** — [concepts](concepts.md#4-parallel-fan-out)

??? answer "Reveal"

    Two requirements: **disjoint ownership** (each unit spec names files the others won't
    touch) and **isolation** (`--worktree` per agent so they edit separate checkouts). Then
    verify each unit independently and join under human review. Without worktrees, two agents
    editing the same tree corrupt each other's state; without disjoint specs, their diffs
    collide at merge.

## Q3. How would you put a coding agent in a CI pipeline safely?

**Senior** — [concepts](concepts.md#5-agents-in-ci) + [agent-security](../agent-security-secrets/index.md)

??? answer "Reveal"

    - `codex exec` non-interactive; **tightest sandbox** (`read-only` unless it must write),
      **no secrets in env** it doesn't need.
    - Capture `--json` trace as a build artifact — you need an audit trail of what it ran.
    - It produces a *diff/PR a human approves* — never auto-merge agent output.
    - Treat the agent's egress like untrusted code (it's running model output).

    The principle: a CI agent is automation, and automation + credentials + write access =
    blast radius to minimize.

## Q4. The agent finished but the change is wrong. Debug the *workflow*, not the prompt.

**Senior** — [concepts](concepts.md#6-the-workflow-is-inspectable)

??? answer "Reveal"

    Read the `--json` trace first — it's the flight recorder:

    - Did it *read* the right files, or guess? → context/spec gap
    - Did it run the verification command you gave it? → it didn't self-check
    - Where did it loop or retry? → the spec hit an unstated constraint

    The trace turns "it didn't work" into a located failure — fix the spec/context at that
    step instead of re-prompting blind.

## Q5. Design a workflow: "nightly agent that keeps dependencies updated and opens PRs."

**Scenario** — [concepts](concepts.md) whole

??? answer "Reveal"

    - `codex exec --worktree` on a schedule, sandbox `workspace-write` on the isolated tree.
    - Spec: bump deps in catalog, run `./gradlew build`, open a PR *with the diff + build
      result*.
    - `--json` trace archived; failure → alert, not silent retry.
    - Human reviews the PR — the agent proposes, never merges.
    - Decompose: independent modules could be separate units, but lockfile/catalog conflicts
      usually force a *serial* run — parallelize only if ownership is truly disjoint.

    Key: it's an *automation with a human gate*, not an autonomous merge bot.

## Related

- [Agentic Workflows overview](index.md)
- [Concepts](concepts.md)

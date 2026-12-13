# Task Decomposition — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

The highest-leverage skill in AI-assisted development isn't prompting — it's **deciding what
to ask for**. Most agent failures are decomposition failures: too big, too vague, or the
wrong kind of task entirely.

## 1. The delegation decision

Two axes decide whether a task belongs to an agent:

| | **Reversible / verifiable** | **Irreversible / unverifiable** |
|---|---|---|
| **Well-specified** | **Delegate** — boilerplate, tests, mechanical refactors, doc page sets | Human-gated — you spec it, agent drafts, you approve |
| **Fuzzy / exploratory** | Agent explores, you decide — "find where X is handled" | **Do it yourself** — core design, security logic, novel algorithm |

The quick test: **can you write a check that proves it worked?** If yes (build passes, test
green, diff reads right) — delegate. If "correct" is a judgment call — keep your hands on it.

## 2. Sizing: what an agent can hold

An agent's reliable span is roughly "one PR's worth of focused work":

- **Too big:** "migrate the module to the new API" — it will half-do it, inconsistently.
- **Right-sized:** "update `OrderRepository` to the new query API, following `UserRepository`'s
  pattern; run the repository tests."
- **Too small:** tasks faster done by hand than specced (don't spend 90 seconds writing a
  prompt to save 30 seconds of typing).

Rule of thumb: if you can't write a one-paragraph spec + a verification command for it, it's
not ready to delegate.

## 3. Decomposition shapes

```mermaid
flowchart TD
    subgraph Seq["Sequential — dependent steps"]
        S1["step 1"] --> S2["step 2"] --> S3["step 3"]
    end
    subgraph Par["Parallel — independent units"]
        P1["unit A"] & P2["unit B"] & P3["unit C"]
    end
    subgraph Pipe["Pipeline — generate then verify"]
        G["agent writes code"] --> T["run tests / build"] --> R["human or agent reviews"]
    end
```

- **Sequential** — when step N needs N-1's output. Don't parallelize dependents.
- **Parallel** — independent units (per-module tests, per-topic docs) → the natural fit for
  [parallel agents / worktrees](../agentic-workflows/index.md).
- **Pipeline** — generate → verify → review is the universal shape: agent produces, *something
  mechanical* checks, *you* judge.

## 4. The handoff surface

Each delegated unit needs the same four things a prompt has — but at task granularity:

- **Boundary** — which files/modules it owns (and may *not* touch).
- **Interface** — the contract its output must satisfy (a signature, a test, a doc format).
- **Verification** — the command that proves it done.
- **Merge plan** — how units join back (separate branches, sequential commits, review order).

## 5. Anti-patterns

- **The mega-task** — "implement the feature" → agent wanders, you babysit.
- **Delegation without a check** — no verification step = you're the test suite.
- **Delegating the hard part** — the novel bit is where your judgment is worth most; delegate
  the *boring* parts.
- **Serializing the parallelizable** — doing per-topic docs one at a time by hand when 12
  agents could run in parallel.

## Related

- [Task Decomposition overview](index.md)
- [Questions](questions.md)
- [Agentic Workflows](../agentic-workflows/index.md) — parallel agents & worktrees

# AI-Assisted Review — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

Two different activities share the word "review": **you reviewing AI output**
([reviewing-ai-code](../reviewing-ai-code/index.md)) and **an agent reviewing *your* code**.
This topic is the latter — a reviewer that's tireless, fast, and doesn't mean what it says.

## 1. What machine review is good for

- **First-pass screening** — before a human spends attention: obvious bugs, null/empty cases,
  API misuse, style drift, missing tests.
- **Consistency** — applies the *same* bar to PR #1 and PR #200; humans get tired.
- **Breadth** — reads the whole diff + surrounding code without ego; doesn't skip the boring
  file.
- **Always-on** — `codex review` in CI means *every* PR gets a pass, even the ones reviewers
  would skim.

## 2. What machine review misses — the human's residual job

```mermaid
flowchart LR
    subgraph M["Machine review catches"]
        M1["obvious bugs / null cases"]
        M2["API misuse / typos"]
        M3["style & convention drift"]
        M4["missing test for a change"]
    end
    subgraph H["Human still owns"]
        H1["does it solve the right problem?"]
        H2["is the design right for *us*?"]
        H3["subtle intent mismatches"]
        H4["the AI-reviewer's false positives"]
    end
    M -->|first pass| PR["PR"] -->|final pass| H
```

The machine can't judge *intent, design fit, or correctness-under-domain-knowledge* — and it
**hallucinates findings** (flags a "bug" that isn't). Machine review is a *filter*, not a verdict.

## 3. `codex review` / review bots in practice

```bash
codex review            # review the current diff/PR
```

- As a **pre-human pass** — clears the obvious stuff so reviewers focus on design.
- As a **CI check** — posts findings on the PR; treats them as *comments*, not gate criteria
  (a noisy bot that blocks gets disabled).
- Scoped by config — what to check, which findings matter.

## 4. Tuning signal-to-noise

The failure mode is **noise → the bot gets ignored**:

- Constrain to *actionable* findings; suppress style-bikeshed categories.
- Calibrate against your codebase — a review config/AGENTS.md that states *your* conventions
  reduces false "violations."
- Track accepted-vs-dismissed findings — a bot that's 80% false-positive is net-negative.

## 5. The trust asymmetry

- A machine *flag* is a hint to investigate, not a bug report — verify before acting.
- **"LGTM from the bot" means nothing** — absence of findings ≠ absence of problems;
  the human review still happens.

## Related

- [AI-Assisted Review overview](index.md)
- [Questions](questions.md)
- [Reviewing AI-Generated Code](../reviewing-ai-code/index.md)

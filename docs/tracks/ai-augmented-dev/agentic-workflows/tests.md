# Agentic Workflows — "Tests"

!!! info "Discipline track (`ai-augmented-dev`)"

The workflow's tests are its **verification gate** — the command each unit must pass before
the human sees the diff.

## What makes a workflow checkable

- **Per-unit check** — a command that proves the unit done (`mkdocs build --strict`,
  `./gradlew :m:build`). No check = no trust.
- **Trace capture** — `--json` output archived so "what did it do" is answerable.
- **Join check** — after merge, the whole build/site still passes — units green alone isn't
  the same as green together.
- **Failure surfaces** — a failing unit blocks merge and reports; it doesn't get
  auto-retried into a different wrong answer.

## Related

- [Agentic Workflows overview](index.md)
- [Task Decomposition](../task-decomposition/index.md)

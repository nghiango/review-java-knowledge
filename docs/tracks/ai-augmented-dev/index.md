# AI-Augmented Developer Track (`ai-augmented-dev`)

A **docs-first discipline track** for Java developers who use AI tools day-to-day — Claude,
Codex, Gemini, Devin, Copilot — to write, review, debug, and ship code. This track is about
the *workflow*: how to get reliable output from coding agents and assistants, not how to
build AI features into applications (that's [ai-apps](../ai-apps/index.md)).

The core skill loop: **decompose well → give the agent context → supervise at the right
autonomy → verify the output → measure honestly.**

## Topics

| # | Topic | What it covers |
|---|---|---|
| — | [Prompting for Code](prompting-for-code/index.md) | Effective prompts for generation, debugging, refactoring |
| — | [Task Decomposition](task-decomposition/index.md) | What to delegate to an agent vs do yourself; sizing work |
| — | [Agent Context](agent-context/index.md) | AGENTS.md, rules, skills, hooks — the steering layer |
| — | [Agentic Workflows](agentic-workflows/index.md) | exec loops, sessions, worktrees, parallel agents, CI |
| — | [Supervising Autonomy](supervising-autonomy/index.md) | Approvals, sandboxes, blast radius |
| — | [Reviewing AI Code](reviewing-ai-code/index.md) | Reading generated diffs; slop & hallucination detection |
| — | [Testing AI Code](testing-ai-code/index.md) | TDD with agents, evals, when generated tests lie |
| — | [AI-Assisted Debugging](ai-assisted-debugging/index.md) | Triage, bisection, log analysis with agents |
| — | [AI-Assisted Review](ai-assisted-review/index.md) | `codex review`-style machine review of human code |
| — | [Agent Security & Secrets](agent-security-secrets/index.md) | Credentials, repo-content injection, permissions |
| — | [Measuring Effectiveness](measuring-effectiveness/index.md) | Honest throughput-vs-rework evaluation |
| — | [Team AI Practices](team-ai-practices/index.md) | Shared prompts/configs, agent-work conventions |

## Status

Complete — all 12 topics filled with the standard 8-page set (concepts, graded questions,
tests, production, exercises, review, solutions). Docs-only track (workflow discipline, no
stack); examples ground in real CLI behavior (`codex exec -s <sandbox>`, `--json` traces,
`--worktree`, `codex review`).

## Related

- [Tracks overview](../index.md)
- [ai-apps track](../ai-apps/index.md) — building AI *features*; this track is the *workflow*
- [AI Engineering track](../ai-engineering/index.md)
- [Curriculum — AI tracks](../../spec/curriculum.md#ai-tracks)

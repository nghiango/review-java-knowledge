# Agent Security & Secrets — "Tests"

!!! info "Discipline track (`ai-augmented-dev`)"

Security controls are testable — verify the boundary actually holds.

## Checks

- **Sandbox blocks** — confirm `read-only` can't write and `workspace-write` can't reach
  outside the workspace / network.
- **No secrets in context** — grep AGENTS.md/rules/prompts/logs for key-shaped strings.
- **Hook blocks secrets** — a pre-commit hook rejects `.env`, `*.pem` (including agent commits).
- **Untrusted content stays data** — a log/file containing instructions isn't followed.
- **Trace audit** — `--json` shows no network calls or writes beyond the workspace.

## Related

- [Agent Security & Secrets overview](index.md)
- [Supervising Autonomy](../supervising-autonomy/index.md)

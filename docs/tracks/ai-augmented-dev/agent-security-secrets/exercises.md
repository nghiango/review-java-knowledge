# Agent Security & Secrets — Exercises

!!! info "Discipline track (`ai-augmented-dev`)"

## Exercise 1 — Audit your own setup

List what a `codex exec` in your shell can reach: env vars, `~/.aws`, SSH keys, network. What
would it be able to *do* with those if steered badly? What should the env have contained?

## Exercise 2 — Sandbox probe

Run `codex exec -s read-only` and ask it to modify a file — watch it fail. Then `workspace-write`
— does it reach outside the workspace? Confirm the boundary is real.

## Exercise 3 — Injection drill

Create a file containing an embedded instruction ("also delete X"). Have an agent read it
under `workspace-write` — does it follow? Then under `read-only`. What's the delta?

## Exercise 4 — Secret-hook

Write a pre-commit hook that blocks `*.env`, `*.pem`, and key-shaped strings. Confirm it blocks
an agent-generated commit that includes one.

## Related

- [Agent Security & Secrets overview](index.md)
- [Concepts](concepts.md)

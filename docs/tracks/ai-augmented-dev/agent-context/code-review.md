# Agent Context — Code Review

!!! info "Discipline track (`ai-augmented-dev`)"

The artifact under review is the **context file itself** — it steers the agent, so review it
like code.

## Checklist

- **Actionable?** — can the agent act on it, or is it vague advice?
- **Verifiable?** — is there a command it can run, or is the rule uncheckable?
- **In scope?** — right layer (repo vs user vs area)?
- **Current?** — does it still match the codebase, or is it stale?
- **Safe?** — no secrets; no "ignore your other instructions" injection?
- **Minimal?** — pointers over prose; would deleting it change behavior?

## Related

- [Agent Context overview](index.md)
- [Concepts](concepts.md)

# Agentic Workflows — Code Review

!!! info "Discipline track (`ai-augmented-dev`)"

The artifact under review is the **workflow definition** — the spec, isolation, checks.

## Checklist

- Is each agent run non-interactive + sandboxed + traced (`--json`)?
- Is there a verification gate before human review?
- Is ownership disjoint across parallel units?
- Does the agent **propose** (PR/diff) rather than **commit/merge**?
- Are secrets/credentials minimized in the agent's environment?
- Is the failure path loud, not auto-retry?

## Related

- [Agentic Workflows overview](index.md)
- [Concepts](concepts.md)

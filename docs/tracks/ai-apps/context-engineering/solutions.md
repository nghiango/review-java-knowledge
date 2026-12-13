# Context Engineering — Solutions

!!! info "Discipline track (`ai-apps`)"

No broken example `SOLUTION.md` yet. The reference discipline for the planned review target:

- **Budget** — a token budget allocated across system/memory/retrieval/user; nothing critical
  truncated silently
- **Assembly** — retrieved + user content delimited as data; system prompt always preserved
- **Memory** — hybrid (recent verbatim + summary + structured facts), with expiry/correction
- **Observability** — per-source token counts + truncation events logged per request
- **Tests** — `calls()` asserts the assembled context, including the over-budget path

## Related

- [Context Engineering overview](index.md)
- [Concepts](concepts.md)

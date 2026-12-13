# Reviewing AI-Generated Code — Code Review

!!! info "Discipline track (`ai-augmented-dev`)"

The artifact under review is the **agent's diff** — the checklist *is* the topic.

## The 6-question AI-diff checklist

1. **Scope** — is every hunk inside the requested task? Flag creep.
2. **Intent** — does behavior match the spec, or just look plausible?
3. **API reality** — do referenced methods/params exist with these semantics?
4. **Convention** — does it match codebase patterns or generic defaults?
5. **Test honesty** — do tests assert behavior, not impl internals?
6. **Hidden change** — any "also fixed"/refactor you didn't ask for?

## Related

- [Reviewing AI Code overview](index.md)
- [Concepts](concepts.md)

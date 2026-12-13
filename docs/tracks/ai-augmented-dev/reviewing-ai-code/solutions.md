# Reviewing AI-Generated Code — Solutions

!!! info "Discipline track (`ai-augmented-dev`)"

No broken example (the *agent's* diff is the review artifact). The distilled review rule:

> Review AI diffs **against the spec**, not for plausibility. Human bugs are local; AI bugs
> are confident and systemic — so you check *intent, scope, API reality, and whether the tests
> could fail*, not whether it reads cleanly.

This session produced a live example: the Codex-generated `naive-chat-client` example was
reviewed for convention-fit before integration (a package-private `@Bean` test access issue
caught on review → test moved into the `config` package).

## Related

- [Reviewing AI Code overview](index.md)
- [Concepts](concepts.md)

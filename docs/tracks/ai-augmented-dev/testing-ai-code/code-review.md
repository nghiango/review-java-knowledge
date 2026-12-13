# Testing AI-Generated Code — Code Review

!!! info "Discipline track (`ai-augmented-dev`)"

The artifact under review is the **generated test suite**.

## Checklist

- Does each test assert **behavior/outcome**, not internals?
- Would it **fail if the impl were wrong** — or only on refactor?
- Are the **edges** present (empty/null/boundary/concurrent), not just happy path?
- Was the impl written to satisfy tests, or tests to describe the impl?
- Is there a **regression test** for the specific bug/case that motivated the change?

## Related

- [Testing AI Code overview](index.md)
- [Concepts](concepts.md)

# Prompting for Code — Solutions

!!! info "Discipline track (`ai-augmented-dev`)"

No broken artifact yet. The reference shape for a coding prompt — a template to reuse:

```text
<GOAL: one sentence, the outcome>
Context: <the 1-2 files/patterns to look at>
Constraints: <conventions, don'ts, versions>
Verify: <exact command + expected result>
```

This track's modules were largely built this way — e.g. "write a broken example with these
9 issues, no comments marking them" is a constraints-dense prompt that produced exactly the
intended output on first run.

## Related

- [Prompting for Code overview](index.md)
- [Concepts](concepts.md)

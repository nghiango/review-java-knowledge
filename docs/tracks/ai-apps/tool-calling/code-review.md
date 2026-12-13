# Tool Calling — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending — the planned broken example is a tool loop that executes any name
the model emits by reflection, has no round bound, interpolates args straight into SQL, and
crashes on malformed replies. Review it against [concepts](concepts.md).

## What to look for

- Tool names dispatched without a registry allowlist (reflection = remote code execution)
- No `maxRounds` — an unbounded model-driven loop
- Args interpolated into SQL/shell instead of validated + parameterized
- Unknown/malformed tool request → exception at the user instead of an error result fed back
- Side-effecting tools with no confirmation or permission check
- No trace/audit of executed calls
- Static hard-coded catalog instead of registry-generated

## Related

- [Tool Calling overview](index.md)
- [Concepts](concepts.md)

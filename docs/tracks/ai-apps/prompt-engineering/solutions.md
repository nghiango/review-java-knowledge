# Prompt Engineering — Solutions

!!! info "Discipline track (`ai-apps`)"

No broken example `SOLUTION.md` yet. The reference discipline lives in
`40-llm-integration`: `SYSTEM_PROMPT` is a named constant, the system/user boundary is
explicit in `LlmRequest`, and `MockLlmAdapter.calls()` makes the sent prompt assertable.

The correct pattern for the planned review target:

- **Prompt** — versioned constant or template, role + contract stated
- **Untrusted input** — delimited, treated as data
- **Output** — constrained mode → parse → schema-validate → retry/fail
- **Tests** — assert the constructed prompt via `calls()`

## Related

- [Prompt Engineering overview](index.md)
- [Concepts](concepts.md)

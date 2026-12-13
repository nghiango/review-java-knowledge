# Prompt Engineering — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending — the planned broken example is a naive `PromptService` that
`String.format`s user input straight into the instruction string, returns raw `.content()`
as a "JSON" field, and has no prompt constant or test. Review it against
[concepts](concepts.md).

## What to look for

- User input interpolated into instructions without delimiters (injection + ambiguity)
- Prompt as a scattered magic string, not a versioned constant/template
- `.content()` trusted as structured data with no parse/validate step
- "Return JSON" with no constrained-output mode and no validation-failure path
- No test asserting the constructed prompt; no eval cases
- Secrets or business logic living in the system prompt

## Related

- [Prompt Engineering overview](index.md)
- [Concepts](concepts.md)

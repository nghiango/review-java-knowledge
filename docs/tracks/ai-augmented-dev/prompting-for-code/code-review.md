# Prompting for Code — Code Review

!!! info "Discipline track (`ai-augmented-dev`)"

Review target: **the prompt itself** — the artifact under review is your spec, not the output.

## Prompt review checklist

- **Goal** — is the *outcome* stated, or a vague verb ("improve", "fix")?
- **Constraints** — are conventions, versions, and "don't"s named?
- **Pointers** — does it name the file/class/test to imitate, or assume the agent knows?
- **Verification** — is there a command that proves it works?
- **Scope** — one task or three crammed together? (see [task-decomposition](../task-decomposition/index.md))
- **Untrusted content** — pasted error/logs delimited, not merged with instructions?

## Related

- [Prompting for Code overview](index.md)
- [Concepts](concepts.md)

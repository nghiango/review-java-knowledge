# Prompting for Code — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

"Production" for a prompting discipline is *the team's daily output* — the failure modes are
workflow failures:

| Failure mode | What it looks like | Mitigation |
|---|---|---|
| Convention drift | Generated code fits no codebase style | Constraints + pointers in every prompt; shared AGENTS.md/rules |
| Silent wrongness | Plausible code that compiles but is subtly wrong | Always include a verification step; never merge unrun output |
| Prompt tribal knowledge | One person's good prompts live in their history | Shared prompt library in the repo/wiki |
| Over-trust | Generated code merged unreviewed | Same review bar as human code — see [reviewing-ai-code](../reviewing-ai-code/index.md) |
| Prompt rot | A prompt that worked breaks on a model/tool update | Version the prompt; re-run periodically; treat as code |

## Related

- [Prompting for Code overview](index.md)
- [Concepts](concepts.md)

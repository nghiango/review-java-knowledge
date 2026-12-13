# Prompt Engineering

Designing the inputs an LLM sees so output is predictable: system prompts, delimiters, few-shot
examples, structured output, and treating prompts as versioned, testable code — not magic strings.

!!! info "Discipline track"
    This is an `ai-apps` track topic. Code references use the
    [`40-llm-integration` module](../llm-integration/index.md), whose `LlmRequest` already
    separates `systemPrompt` from `userMessage` — the basic unit of prompt engineering.

- [Concepts](concepts.md) — anatomy of a prompt, techniques, structured output, prompt-as-code
- [Interview questions](questions.md)
- [Code review](code-review.md) · [Solutions](solutions.md)
- [Tests](tests.md) · [Production](production.md) · [Exercises](exercises.md)

## Related

- [LLM Integration](../llm-integration/index.md) — the port these prompts flow through
- [ai-apps track overview](../index.md)

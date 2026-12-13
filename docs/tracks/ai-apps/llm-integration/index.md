# LLM Integration

Calling a language model from a Java backend: providers, hexagonal ports, SDK choice
(Spring AI vs LangChain4j), retries, streaming, cost control, and testing without a real model.

!!! info "Discipline track"
    This is an `ai-apps` track topic — there is no baseline counterpart. The reference code lives
    in `tracks/ai-apps/modules/40-llm-integration/` and is organized **hexagonally**: the domain
    depends on a small port, and Spring AI / LangChain4j / mock adapters satisfy it.

- [Concepts](concepts.md) — the port/adapters architecture, SDK comparison, and reliability concerns
- [Interview questions](questions.md)
- [Code review](code-review.md) · [Solutions](solutions.md)
- [Tests](tests.md) · [Production](production.md) · [Exercises](exercises.md)

## Related

- [ai-apps track overview](../index.md)
- [Curriculum — AI tracks](../../../spec/curriculum.md#ai-tracks)

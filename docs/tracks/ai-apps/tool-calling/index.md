# Tool Calling (Function Calling)

Letting the model *act*: advertise tools, parse tool requests, execute them, feed results
back — the loop that turns a chatbot into something that can do things.

!!! info "Discipline track"
    This is an `ai-apps` track topic with a runnable module —
    `tracks/ai-apps/modules/43-tool-calling/` — a tool-calling loop built on `LlmPort`
    (module 40), where the model's tool request is a JSON reply, so the whole loop is
    testable against `MockLlmAdapter`.

- [Concepts](concepts.md) — the loop, the tool contract, transport options, safety
- [Interview questions](questions.md)
- [Code review](code-review.md) · [Solutions](solutions.md)
- [Tests](tests.md) · [Production](production.md) · [Exercises](exercises.md)

## Related

- [LLM Integration](../llm-integration/index.md) — the port this rides on
- [MCP](../mcp/index.md) — standardized tool servers
- [AI Agents](../ai-agents/index.md) — tool calling in a planning loop
- [ai-apps track overview](../index.md)

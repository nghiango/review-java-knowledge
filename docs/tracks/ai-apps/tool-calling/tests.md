# Tool Calling — Tests

!!! info "Discipline track (`ai-apps`)"
    Module: `tracks/ai-apps/modules/43-tool-calling`. Scripted `MockLlmAdapter` drives the
    loop — a scripted `{"tool":…,"args":…}` reply *is* a tool request.

## What is tested

| Test | Proves |
|---|---|
| `run_executes_tool_then_returns_final_answer` | Handler got the parsed args; final answer returned; tool result fed back into the next request; catalog advertised in the system prompt; trace recorded |
| `run_unknown_tool_feeds_error_back_not_crash` | Unknown tool name → `"error: unknown tool"` fed back, model recovers |
| `run_plain_text_reply_returns_immediately_without_tools` | Non-JSON reply short-circuits — no handler invocation, one LLM call |
| `run_unbounded_tool_loop_is_cut_off` | `maxRounds` terminates an infinite tool-request loop |

## The key assertions

```java
assertThat(seenCity.get()).isEqualTo("SF");                    // handler ran with model's args
assertThat(llm.calls().get(1).userMessage()).contains("sunny, 22C");  // result fed back
assertThat(llm.calls().get(0).systemPrompt()).contains("get_weather"); // catalog advertised
```

Asserting *what went back to the model* (`calls().get(1)`) is the regression test for the
feedback loop — the part that actually makes tool calling work.

## Related

- [Tool Calling overview](index.md)
- [LLM Integration tests](../llm-integration/tests.md)

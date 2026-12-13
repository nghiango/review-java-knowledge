# AI Design Patterns Concepts

!!! info "Discipline track (`ai-apps`)"

These are the patterns that recur across LLM-powered features — most are classic patterns
reapplied to a nondeterministic, metered, external dependency. Each maps to a module in this
track.

## 1. Model Port (Adapter) — *the foundational one*

Wrap every model call behind a domain-defined interface; adapters per SDK/provider.

```mermaid
flowchart LR
    D["domain"] --> P["LlmPort / EmbeddingPort"]
    A1["SpringAi adapter"] -.-> P
    A2["LangChain4j adapter"] -.-> P
    A3["Mock adapter"] -.-> P
```

- Demonstrated by [`LlmPort`](../llm-integration/concepts.md) and [`EmbeddingPort`](../embeddings/concepts.md).
- Buys: testability, provider reversibility, contained SDK churn.
- The [Adapter pattern](../../../topics/design-patterns/concepts.md) classic, applied where
  the adaptee is nondeterministic and billed per call.

## 2. Mock-as-Contract (Deterministic Test Double)

The mock adapter isn't a canned stub — it preserves the *semantic property under test*:

- `MockLlmAdapter` records `calls()` → tests assert the *prompt constructed*.
- `MockEmbeddingAdapter`'s word-hash vectors preserve *ranking order*.

Rule: **the mock models the property, not the API.** A mock that returns `"ok"` proves
plumbing; a mock that preserves ranking proves the feature.

## 3. Tool Registry + Dispatch Loop

Advertise a catalog, parse the model's request, look the tool up by name, execute, feed back:

```mermaid
flowchart LR
    M["model"] -->|"{tool,args}"| L["loop"] --> R["registry<br/>name → Tool"] --> T["execute"]
    T -->|"result"| L
```

- Demonstrated by [`ToolCallingService`](../tool-calling/concepts.md).
- The registry is the **safety boundary**: only registered tools are reachable, unknown names
  get error results — never reflection, never eval.

## 4. Grounded Prompt Template

Retrieve → delimit + number sources → contract ("answer only from context, cite, say you
don't know") → low-temperature generate:

- Demonstrated by [`RagService`](../rag/concepts.md).
- Pattern essence: *context is data, sources are addressable, abstention is allowed.*

## 5. Bounded Loop

Every model-driven iteration gets a cap: `maxRounds`, token budget, stuck detector,
give-up path. Demonstrated in tool calling (43) and every workflow/agent loop.
**There is no correct unbounded model loop.**

## 6. Pipeline / Gate (Chain of Responsibility, reapplied)

Sequential LLM steps with a *programmatic* validator between each — see
[AI Workflows](../ai-workflows/concepts.md). The chain-of-responsibility insight transferred:
each step either passes its gate or the chain short-circuits.

## 7. Evaluator-Optimizer

Generate → verify (ideally mechanically) → feedback → retry, bounded. The verifier is a
strategy: compile/parse when possible, judge-LLM only when not.

## 8. Facade over the Agent

Expose an agent (in-process loop or a subprocess like `codex exec`) behind a narrow method —
`AgentRunner.run(task, timeout)` — so callers see an operation, not a loop. Demonstrated in
[AI Agents](../ai-agents/concepts.md).

## Pattern selection cheat sheet

| You need… | Reach for |
|---|---|
| Provider independence / testability | Model Port + Mock-as-Contract |
| Model to take an action | Tool Registry + Dispatch Loop (+ Bounded Loop) |
| Model to answer from your data | Grounded Prompt Template (RAG) |
| Multi-step deterministic logic | Pipeline / Gate |
| Output that must satisfy a checker | Evaluator-Optimizer |
| Open-ended exploration | Agent facade + Bounded Loop |

## Related

- [AI Design Patterns overview](index.md)
- [Questions](questions.md)
- [Design Patterns baseline](../../../topics/design-patterns/index.md)

# Context Engineering Concepts

!!! info "Discipline track (`ai-apps`)"

If a prompt is the function signature, **context is the argument list** — everything the model
can see for one call. Context engineering is deciding what earns space in a finite, expensive,
attention-diluting window.

## 1. The context budget

A model's context window is shared across everything:

```mermaid
flowchart LR
    subgraph W["Context window (N tokens)"]
        S["System prompt"]
        C["Retrieved context"]
        M["Memory / history"]
        T["Tool schemas + results"]
        U["User message"]
        R["Reserved for output"]
    end
```

Every token in is a token of headroom the answer doesn't get, money spent, and — critically —
**attention diluted**. Bigger windows don't remove the problem: models attend poorly to the
middle of very long contexts ("lost in the middle"), so stuffing the window degrades, not
helps, quality.

## 2. Sources of context — and their trust levels

| Source | Owner | Trust | Examples |
|---|---|---|---|
| System prompt | Developer | Trusted instruction | Persona, rules, output contract |
| Conversation memory | App + user history | Partially trusted | Prior turns, preferences, facts learned |
| Retrieved context | External data | Untrusted data | RAG chunks, search results, tool output |
| User message | Caller | Untrusted | Current request |
| Tool schemas/results | Code | Trusted shape, untrusted content | Function signatures, call results |

Same rule as prompt engineering: only the system prompt is *instruction*; everything else is
*data to be delimited and validated*.

## 3. The four strategies — and when each fits

| Strategy | What it is | Use when | Cost |
|---|---|---|---|
| **Selection** | Retrieve only relevant context (RAG, query, top-K) | Knowledge the model doesn't have | Retrieval infra; the [RAG topic](../rag/index.md) |
| **Compression** | Summarize history/context into less space | Long conversations, long documents | One summarization call + fidelity loss |
| **Memory** | Persist facts across turns/sessions | Continuity, personalization | Storage + staleness + what-to-remember policy |
| **Isolation** | Split context across agents/subtasks | Complex multi-step tasks | Orchestration complexity |

Real systems combine them — e.g. RAG for knowledge + summarization for history + memory for
user facts, all inside one budget.

## 4. Conversation memory — the tractable form

For a chat feature the common shape is:

- **Window memory** — keep the last K turns verbatim. Cheap, but drops older context entirely.
- **Summarizing memory** — periodically compress old turns into a running summary. Keeps
  continuity; can drift and lose specifics.
- **Hybrid** — recent K verbatim + summary of older + retrieved facts about the user.

In the lab the `AssistantService` is deliberately stateless (one `LlmRequest`, no history) —
memory is what you'd add next: carry prior turns into the request and watch the token count
become the constraint.

## 5. Measuring context

Two numbers govern every decision:

- **Tokens used** — record `promptTokens` (the `LlmResponse` carries usage) per request; this
  is both cost and headroom.
- **Relevance** — of the context sent, how much did the answer actually use? Stuffing low-value
  context is paying to make the model worse.

The metric pair: cost per request ↑ with context size; quality often **↓** past the point the
context stops being relevant.

## 6. Failure modes

| Failure | Cause | Fix |
|---|---|---|
| "Lost in the middle" | Relevant fact buried in a long stuffed window | Select, don't stuff; put key info at the ends |
| Stale/wrong memory | Remembered facts outlive their truth | TTL/version memory; let users correct it |
| Context injection | Retrieved data contains adversarial instructions | Delimit retrieved context; least-privilege tools |
| Token blowup | Unbounded history + verbose docs | Budget per source; summarize; count tokens |
| Silent truncation | Window overflow drops the system prompt or recent turns | Explicit budgeting; validate nothing critical was cut |

## Related

- [Context Engineering overview](index.md)
- [Questions](questions.md)
- [RAG](../rag/index.md) — retrieval as a context source
- [AI Agents](../ai-agents/index.md) — multi-agent context isolation

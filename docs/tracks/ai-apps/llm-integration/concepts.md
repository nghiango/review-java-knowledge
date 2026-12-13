# LLM Integration Concepts

!!! info "Discipline track (`ai-apps`)"
    No baseline counterpart — this is new domain content. Module code lives at
    `tracks/ai-apps/modules/40-llm-integration` (package `lab.aiapps.llmintegration`).

## 1. Why a port, not a direct SDK dependency

An LLM call is an external dependency with unusual properties: nondeterministic output,
metered cost, aggressive rate limits, and SDK churn (Spring AI 1.x→2.x, LangChain4j's monthly
releases). Depending on an SDK class inside business logic couples every test and migration
to it. The hexagonal answer: **the domain defines a minimal port; adapters translate.**

```mermaid
flowchart LR
    App["AssistantService<br/>(domain)"] -->|"LlmRequest → LlmResponse"| Port["LlmPort"]
    SA["SpringAiLlmAdapter"] -.->|implements| Port
    LC["LangChain4jLlmAdapter"] -.->|implements| Port
    Mock["MockLlmAdapter<br/>(scripted, records calls)"] -.->|implements| Port
    SA --> OAI["Spring AI ChatClient"]
    LC --> LC4J["LangChain4j ChatModel"]
```

The domain vocabulary is tiny on purpose:

```java
--8<-- "tracks/ai-apps/modules/40-llm-integration/src/main/java/lab/aiapps/llmintegration/port/LlmPort.java"
--8<-- "tracks/ai-apps/modules/40-llm-integration/src/main/java/lab/aiapps/llmintegration/port/LlmRequest.java"
```

- **`LlmRequest`** carries `systemPrompt`, `userMessage`, and `LlmOptions` (`maxTokens`,
  `temperature`, null = provider default) — the subset every chat API shares.
- **`LlmResponse`** normalizes `content`, `model`, and token usage — the fields billing
  and observability need.
- Nothing provider-specific leaks: no `ChatResponse`, no `AiMessage`, no SDK options types.

## 2. The three adapters

**Spring AI** — wraps `ChatClient`; `OpenAiChatOptions` maps the port's options:

```java
--8<-- "tracks/ai-apps/modules/40-llm-integration/src/main/java/lab/aiapps/llmintegration/adapters/springai/SpringAiLlmAdapter.java"
```

**LangChain4j** — wraps `ChatModel`; messages are built explicitly:

```java
--8<-- "tracks/ai-apps/modules/40-llm-integration/src/main/java/lab/aiapps/llmintegration/adapters/langchain/LangChain4jLlmAdapter.java"
```

**Mock** — deterministic, credential-free, and *records every request*, so tests assert on
what was sent (prompts included), not just the canned reply:

```java
--8<-- "tracks/ai-apps/modules/40-llm-integration/src/main/java/lab/aiapps/llmintegration/adapters/mock/MockLlmAdapter.java"
```

## 3. Adapter selection is a property, not a code change

`lab.ai.provider = mock | spring-ai | langchain4j` picks the bean:

```java
--8<-- "tracks/ai-apps/modules/40-llm-integration/src/main/java/lab/aiapps/llmintegration/config/LlmConfiguration.java"
```

`mock` is the **default** — every test and local run works with zero credentials, and the
unit suite exercises the whole domain through the real port. Swapping providers is a config
diff, which is exactly what you want when a provider deprecates a model or a price changes.

## 4. Spring AI vs LangChain4j — how to choose

| Dimension | Spring AI | LangChain4j |
|---|---|---|
| Fit | Native Spring idiom (`ChatClient`, Boot auto-config, `spring-ai-starter-model-*`) | Framework-agnostic, provider-neutral `ChatModel` |
| Surface | ChatClient + Advisors (logging, memory, RAG), `ChatModel`/`EmbeddingModel` interfaces | ChatModel + AI Services (declarative interfaces w/ tool/memory wiring) |
| Release cadence | Aligned to Spring releases | Fast monthly cadence, frequent API changes |
| MCP support | First-class (Spring AI MCP starters) | First-class (`langchain4j-mcp`) |
| Pick when | You're already a Spring shop and want Boot auto-config + advisors | You want thinner SDK coupling, non-Spring code, or its AI-Services model |

The hexagonal port makes this a **reversible decision** — the lab ships both so the delta is
concrete, not theoretical.

## 5. Reliability concerns the port doesn't remove

The port isolates the SDK, not the failure modes of LLM calls:

- **Timeouts** — always set request/idle timeouts on the underlying client; an LLM call can
  hang for tens of seconds.
- **Rate limits & 429s** — retry with backoff + jitter; budget retries per caller, not globally.
- **Nondeterminism** — identical prompts can yield different output; tests must not assert on
  model phrasing (assert on structure/intent — that's what the mock adapter is for).
- **Cost** — tokens are metered per call; record usage from `LlmResponse` and bound `maxTokens`.
- **Streaming** — `call()` is blocking; `stream()` variants exist in both SDKs for latency, at
  the price of more complex consumption and error handling.

## 6. Testing strategy without a live model

| Layer | How tested |
|---|---|
| Domain (`AssistantService`) | `MockLlmAdapter` — assert content + that the system prompt was sent |
| Port contract | `MockLlmAdapter` canned/scripted replies and `calls()` log |
| Adapter selection | `LlmConfigurationTest` — property → correct adapter type, unknown → fail fast |
| Real HTTP | Later: WireMock against the provider's OpenAI-compatible endpoint |

The rule: **unit tests never hit a real LLM** — deterministic, free, and offline.

## Related

- [LLM Integration overview](index.md)
- [Questions](questions.md)
- [Tests](tests.md)
- [Production](production.md)

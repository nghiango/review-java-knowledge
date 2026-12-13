# LLM Integration — Interview Questions

!!! info "Discipline track (`ai-apps`)"
    Module: `tracks/ai-apps/modules/40-llm-integration`. Answers reference
    [concepts](concepts.md) and the module code.

## Q1. Why would you put an LLM call behind a hexagonal port instead of calling Spring AI directly?

**Basic** — [concepts](concepts.md#1-why-a-port-not-a-direct-sdk-dependency)

??? answer "Reveal"

    Three reasons, in increasing importance:

    1. **Testability without a model.** The domain depends on `LlmPort`; tests inject the
       mock adapter and assert on *what was sent* — deterministic, free, offline. Testing a
       business service wired directly to `ChatClient` forces either a real API key or heavy
       mocking of a fluent SDK chain.
    2. **SDK churn is contained.** Spring AI and LangChain4j both move fast; a version bump or
       provider swap touches one adapter class, not every service.
    3. **The port is the contract.** `LlmRequest`/`LlmResponse` express exactly what the domain
       needs — no `ChatResponse`, no provider options leaking upward.

    Interview line: *"An LLM is an external dependency with nondeterministic output and metered
    cost — I treat it like any other external service: a port in the domain, adapters at the edge."*

## Q2. What belongs in the port — and what deliberately stays out?

**Intermediate** — [concepts](concepts.md#1-why-a-port-not-a-direct-sdk-dependency)

??? answer "Reveal"

    **In:** everything the domain needs to express a chat request portably —
    `systemPrompt`, `userMessage`, `LlmOptions` (`maxTokens`, `temperature`), and a normalized
    `LlmResponse` (content, model, token usage for billing/observability).

    **Out:** anything provider-specific or strategy-specific — streaming (`stream()` variants
    differ too much to normalize cheaply), tool/function calling (that's its own port — see
    `tool-calling`), embeddings (`embeddings` topic), retries (resilience concern, handled by
    the adapter or a resilience layer, not the port signature).

    The smell test: if an option would force the domain to know which provider is behind the
    port, it doesn't belong in the signature.

## Q3. How do you test LLM-backed code without a real model or API key?

**Intermediate** — [concepts](concepts.md#6-testing-strategy-without-a-live-model)

??? answer "Reveal"

    Layer it:

    - **Domain tests** — `MockLlmAdapter` with canned or scripted replies; assert the content
      the service returns *and* the request it sent (`calls()` records system prompt + user
      message). This verifies prompt construction, not just plumbing.
    - **Wiring tests** — the provider property selects the right adapter type; unknown values
      fail fast.
    - **Contract tests** — the same assertions run against every adapter implementation.
    - **Real HTTP** — only at the edge, later: WireMock against the provider's endpoint, never
      a live model in unit tests.

    Anti-patterns: asserting on a real model's phrasing (nondeterministic), calling a real API
    in CI (cost + flakiness + secret management), mocking the SDK's fluent chain so deeply that
    the test only proves Mockito works.

## Q4. Spring AI or LangChain4j — how would you choose for a Spring Boot service?

**Senior** — [concepts](concepts.md#4-spring-ai-vs-langchain4j-how-to-choose)

??? answer "Reveal"

    Frame it as reversible, then give the heuristic:

    - **Spring AI** when you want Boot auto-configuration, `ChatClient`'s fluent API, Advisors
      (logging/memory/RAG middleware), and alignment with the Spring release train — the path
      of least resistance for a Spring shop. (Note: Spring AI 2.x requires Boot 4; on the
      baseline Boot 3.5.x you stay on the 1.x line.)
    - **LangChain4j** when you want thinner coupling, non-Spring code, its AI-Services
      declarative model, or features that land there first — it releases monthly.
    - Either way, **put the choice behind a port** so the decision is a property change, not
      a refactor — the lab implements both adapters against the same `LlmPort`.

    A senior answer also names the hidden cost: whichever you pick, you inherit its abstraction
    leaks (options types, response shapes) — the port is what keeps the leak at the adapter.

## Q5. A model call hangs for 45 seconds then 429s on retry — walk me through making this production-safe.

**Scenario** — [concepts](concepts.md#5-reliability-concerns-the-port-doesnt-remove)

??? answer "Reveal"

    In order:

    1. **Timeout first.** Explicit connect/read/idle timeouts on the client — an unbounded
       LLM call is a thread-pool exhaustion attack on yourself.
    2. **Bounded retries.** `Retry` with exponential backoff + jitter on 429/5xx only
       (don't retry 4xx other than 429, or non-idempotent calls blindly); cap attempts and
       total elapsed time.
    3. **Fallback.** Decide the degraded path up front — cached answer, smaller/cheaper model,
       or a graceful error; don't let the LLM's availability become your availability.
    4. **Cost & observability.** Record `promptTokens`/`completionTokens` per call, alert on
       spend and error rate, and bound `maxTokens` so a runaway prompt can't blow the bill.
    5. **Bulkhead.** Isolate the LLM client's thread/connection pool from request threads so
       a provider outage doesn't cascade.

    The port doesn't remove these — it's what lets you add them once at the adapter instead
    of everywhere the model is called.

## Related

- [LLM Integration overview](index.md)
- [Concepts](concepts.md)

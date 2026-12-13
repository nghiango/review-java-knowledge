# Production AI — Interview Questions

!!! info "Discipline track (`ai-apps`)"

## Q1. How is running an LLM-backed feature different from a normal external-API dependency?

**Basic** — [concepts](concepts.md#1-cost-is-an-engineering-metric)

??? answer "Reveal"

    Four properties compound: **nondeterministic** output (can't unit-test behavior by
    assertion), **metered** per token (usage is a cost, not just a call), **rate-limited**
    (429s are normal load, not exceptional), and **versioned by the provider** (behavior can
    change under you with no deploy). Plus: quality can regress with **no error** — you need
    evals, not just health checks.

## Q2. Your AI feature's bill doubled in a week — how do you find the cause?

**Intermediate** — [concepts](concepts.md#1-cost-is-an-engineering-metric)

??? answer "Reveal"

    Cost = calls × tokens-in × tokens-out. Instrument first: token counts per call, attributed
    per feature/tenant. Likely culprits, in order: unbounded context (history/retrieval grew),
    a retry/eval loop multiplying calls, a model-tier regression (everything routed to the
    expensive model), per-request corpus re-embedding, or abuse (an unauthenticated endpoint is
    a metered API someone can spend). Defenses: `maxTokens`, context budgets, per-tenant
    quotas, caching, model tiering.

## Q3. How do you catch a silent quality regression — no errors, just worse answers?

**Senior** — [concepts](concepts.md#3-quality-is-a-regression-surface)

??? answer "Reveal"

    Health checks can't see it; you need evals:

    - **Offline eval set** — known input→expected cases; run on every prompt/model/chunking
      change, and on provider model version bumps (which you pin + record).
    - **Online sampling** — grade a sample of real production outputs; track the score over
      time, not just error rate.
    - **Output validation metrics** — rising schema-validation / "I don't know" / low-citation
      rates are early warnings.
    - **Correlation** — record `prompt version × model version` per response so you can bisect
      *what changed* when quality moves.

## Q4. Design the operational setup for a customer-facing RAG assistant — cost, latency, quality, safety.

**Scenario** — [concepts](concepts.md) whole

??? answer "Reveal"

    - **Cost:** context budget on retrieval (top-K capped, chunked), `maxTokens` on answers,
      per-tenant quota, cached query embeddings, cheap model for the classify step.
    - **Latency:** streaming to the user, per-call timeouts, bulkheaded client pool, retrieval
      + LLM in parallel where independent.
    - **Quality:** retrieval-recall + groundedness eval sets run on every index/prompt/model
      change; production sampling; validation-failure-rate metric.
    - **Safety:** delimited sources, least-privilege tools, output validation, human-escalation
      path, citations so users can verify.
    - **Ops:** every call tagged `feature × model × prompt-version`; alerts on spend, 429 rate,
      eval-score drop; provider-swap rehearsed via the port.

## Q5. What belongs in the "AI feature" runbook that a normal service runbook doesn't have?

**Senior** — [concepts](concepts.md#6-observability-what-to-actually-record)

??? answer "Reveal"

    - **Provider incident response** — 429/5xx spikes → is it us or them; failover/degrade path.
    - **Cost runaway** — kill-switch/throttle per feature; who to page on a spend alert.
    - **Quality incident** — bad-answer reports → pull the `model × prompt × corpus` versions,
      replay, eval; rollback = config, not code.
    - **Injection/abuse** — flagged outputs, tool-call anomalies, per-tenant spend spikes.
    - **Version change procedure** — how to bump a model or prompt safely (eval-gate, canary,
      rollback).

    The theme: the failure modes are *behavioral* (wrong-but-200), not just up/down.

## Related

- [Production AI overview](index.md)
- [Concepts](concepts.md)

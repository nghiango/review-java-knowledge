# Production AI Concepts

!!! info "Discipline track (`ai-apps`)"

An LLM call is an external dependency that's nondeterministic, metered per token, rate-limited,
and versioned by someone else. Production AI is mostly applying existing ops discipline to
those four properties — plus one new one: *quality can silently regress with no error at all.*

## 1. Cost is an engineering metric

- **Tokens are money** — record `promptTokens`/`completionTokens` per call (the port carries
  them), attribute to feature/tenant, alert on spend.
- **Bound the input** — context budgets; truncate deliberately; never send an unbounded history.
- **Bound the output** — `maxTokens` per call; a runaway completion is a bill.
- **Tier models** — cheap model for classification/extraction, strong model only where needed
  (routing is a cost pattern, not just quality).
- **Cache** — identical prompts/embeddings can be cached; RAG query embeddings especially.

## 2. Latency budgets

- LLM calls are the *slowest* hop in most requests — never put an unbounded one on a request
  path; prefer streaming for perceived latency or async for batch.
- Per-call timeouts + bounded retries + a bulkheaded client pool — see the
  [resilience baseline](../../../topics/resilience/index.md) — unchanged, just more important.

## 3. Quality is a regression surface

The unique production risk: **the model can silently get worse** — provider model update, prompt
drift, corpus change — with zero errors thrown.

- **Eval set** — known input→expected cases run on every prompt/model/chunking change; a
  *regression suite for behavior*, not just code.
- **Production evals** — sample real outputs and grade them (judge-LLM or human review);
  "looks fine" is not monitoring.
- **Pin + record versions** — model id, prompt version, index/model version for RAG; quality
  correlates against `prompt × model` pairs.
- **Output validation** — schema checks turn silent quality loss into a metric.

## 4. Model & version management

- Pin the model version; a provider-side bump is a dependency upgrade — treat it like one.
- Roll out prompt/model changes like code: version, canary where possible, eval-gate, rollback.
- Keep the provider swap rehearsed (the port makes it a property — use that).

## 5. Security & compliance in prod

- **Prompt injection** — live threat on any tool/RAG surface; mitigations from
  [prompt-engineering](../prompt-engineering/concepts.md#5-prompt-injection-the-security-boundary) apply.
- **Data leaving the perimeter** — prompts carry user data to a third party; classification,
  minimization, and legal/compliance review are features of the design.
- **Abuse as cost** — an open LLM endpoint is a metered API someone else can spend against;
  auth, quotas, per-tenant budgets.

## 6. Observability — what to actually record

Per request: provider/model, prompt version, tokens in/out, latency, outcome
(success/timeout/429/5xx), validation result, cost estimate, and per-feature attribution.
Dashboards: spend/day, p95 latency, error+validation-failure rate, eval score trend.

## Related

- [Production AI overview](index.md)
- [Questions](questions.md)
- [LLM Integration production](../llm-integration/production.md)
- [RAG production](../rag/production.md)

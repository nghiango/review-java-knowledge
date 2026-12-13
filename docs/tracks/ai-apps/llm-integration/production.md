# LLM Integration — Production Concerns

!!! info "Discipline track (`ai-apps`)"

The port isolates the SDK — it does not make an LLM call reliable or cheap. These are the
failure modes that show up in production.

## Failure modes and mitigations

| Failure mode | What it looks like | Mitigation |
|---|---|---|
| Hung call | Thread blocked 45–90s on a slow completion | Explicit connect/read/idle timeouts on the client; never the HTTP default |
| Rate limit (429) | Spiky traffic hits provider QPS | Bounded retry with backoff + jitter; per-caller budget, not global retry storm |
| Provider outage | 5xx across the board | Fallback path: cached answer, cheaper/smaller model, or graceful degradation — chosen per feature, not accidentally |
| Cost blowup | Metered tokens × traffic × long prompts | Bound `maxTokens`; record `promptTokens`/`completionTokens`; alert on spend and per-request cost |
| Nondeterminism | Same prompt, different output | Don't assert phrasing in prod checks; keep temperature low for structured tasks; validate output shape |
| Secret handling | API key in env, config, logs | Never log keys; scope provider keys per environment; rotate; treat the key like a DB credential |
| PII leakage | User data sent to a third-party model | Data-classification policy for prompts; redact/minimize; legal review for regulated data |

## Bulkheading

Put the LLM client on its **own** executor/connection pool — a provider stall must not
exhaust request-handling threads. This is the same resilience discipline as any slow
external dependency; see the baseline `resilience` module for timeouts, bulkheads, and
bounded retries.

## Observability

Record per call: provider/adapter used, model, prompt + completion tokens, latency, outcome
(success/timeout/429/5xx), and cost estimate. These metrics are how you catch a silent
quality regression or a runaway bill before the invoice does.

## Related

- [LLM Integration overview](index.md)
- [Concepts](concepts.md)

# Production AI — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending — the planned broken example is an "AI feature" that calls the model
with no timeouts, no token caps, no usage logging, an eval-free prompt change history, and an
unauthenticated endpoint. Review it against [concepts](concepts.md) and the
[go-live checklist](production.md).

## What to look for

- No timeouts/retries/bulkhead on the LLM path
- No `maxTokens` or context budget — spend unbounded
- No usage/cost recording — the bill is the first signal
- Model/prompt unversioned and unrecorded per response
- No eval set; "we'll watch it" as the quality plan
- Public endpoint on a metered API
- No degrade path — provider down = feature down

## Related

- [Production AI overview](index.md)
- [Concepts](concepts.md)

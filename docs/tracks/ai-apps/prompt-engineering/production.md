# Prompt Engineering — Production Concerns

!!! info "Discipline track (`ai-apps`)"

## Failure modes

| Failure mode | What it looks like | Mitigation |
|---|---|---|
| Model version drift | Provider bumps the model; same prompt, worse output | Pin model version where possible; run the eval set on version changes; monitor output metrics |
| Input distribution shift | Real user input ≠ your test phrasing | Record (PII-safe) prompt/response samples; expand the eval set from real failures |
| Prompt injection | User content hijacks instructions | Delimiters + instruction, least-privilege tools, output validation — see [concepts](concepts.md#5-prompt-injection-the-security-boundary) |
| Context-length blowup | Long context truncates or balloons cost | Bound context size; truncate deliberately; track token usage per request |
| Format drift | Occasionally invalid JSON / off-contract output | Constrained output mode + schema validation + bounded retry/repair |
| Prompt as tribal knowledge | Nobody knows which prompt version is live or why it changed | Prompt in source control, versioned; record prompt + model version on each response for correlation |

## Observability

Per request, record: prompt version/template id, model, tokens in/out, validation outcome,
latency. The correlation that matters is **prompt version × model version → quality** —
that's what a silent provider upgrade or a prompt regression breaks.

## Related

- [Prompt Engineering overview](index.md)
- [LLM Integration production](../llm-integration/production.md)

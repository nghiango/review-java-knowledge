# AI System Design — Production Concerns

!!! info "Discipline track (`ai-apps`)"

The aggregate view — each component contributes its failure mode:

| Component | Failure it brings | Covered in |
|---|---|---|
| Provider/SDK | Timeouts, 429s, version drift, cost | [llm-integration](../llm-integration/production.md) |
| Retrieval | Misses, stale index, tenant leak | [rag](../rag/production.md) |
| Context | Window blowup, injection via data | [context-engineering](../context-engineering/production.md) |
| Tools/actions | Unauthorized side effects, hangs | [tool-calling](../tool-calling/production.md) |
| Agent loops | Non-termination, compounding error | [ai-agents](../ai-agents/production.md) |
| Whole feature | Silent quality regression, spend | [production-ai](../production-ai/index.md) |

System-design-specific: **the composition multiplies risk** — every added model call is
another nondeterministic, metered hop; prefer the smallest pattern that solves the problem.

## Related

- [AI System Design overview](index.md)
- [Concepts](concepts.md)

# AI System Design — Tests

!!! info "Discipline track (`ai-apps`)"

System-design testing = the assembled seams: each component (port, retrieval, tools, loop) is
unit-tested per its module; the *composition* gets a scripted end-to-end test on mocks, plus
the offline eval.

## Layers

| Layer | What proves |
|---|---|
| Component | Per-module mock tests (40–43) — ports, ranking, grounding, tool loop |
| Composition | A scripted `MockLlmAdapter`+`MockEmbeddingAdapter` run of the whole flow — assert call sequence, gating, abstention |
| Regression | The offline eval set on prompt/model/index changes |
| Contract | Output validation + citations present |

## Related

- [AI System Design overview](index.md)
- [Production AI tests](../production-ai/tests.md)

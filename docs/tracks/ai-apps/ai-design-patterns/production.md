# AI Design Patterns — Production Concerns

!!! info "Discipline track (`ai-apps`)"

Each pattern carries its own production liability — collect them:

| Pattern | Its production failure |
|---|---|
| Model Port | Adapter drift after an SDK bump — contract tests pin behavior |
| Mock-as-Contract | Mock diverges from the real model's behavior — eval sets catch it |
| Tool Registry | A registered tool is a reachable capability — permission-check handlers |
| Grounded Prompt | Poisoned/stale corpus docs → grounded hallucination — source hygiene + citations |
| Bounded Loop | Cap silently masks non-convergence — alert on cap-hit rate |
| Pipeline/Gate | Gates that always fail mean step 1 is broken — monitor gate-failure rate |
| Agent facade | Subprocess/agent stall — timeouts + forced kill + degraded fallback |

## Related

- [AI Design Patterns overview](index.md)
- [Production AI](../production-ai/index.md)

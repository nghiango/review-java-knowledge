# AI Design Patterns — Tests

!!! info "Discipline track (`ai-apps`)"

Each pattern has its own test seam — all demonstrated in the track's modules:

| Pattern | Test seam | Module |
|---|---|---|
| Model Port | Mock adapter proves contract + `calls()` asserts prompts | 40 |
| Mock-as-Contract | Mock preserves the property (ranking, not just "returns") | 41 |
| Tool Registry | Scripted JSON tool requests drive the loop; unknown names → error results | 43 |
| Grounded Prompt | `calls()` asserts retrieved chunks reached the prompt, delimited | 42 |
| Bounded Loop | Scripted infinite requests → cap throws | 43 |
| Agent facade | Fake `AgentRunner` behind a port — no real subprocess | — |

## The meta-rule

**Test the structure, not the phrasing.** Every pattern's test asserts on what was *sent*,
*which* branch ran, or *whether the bound held* — never on a real model's wording.

## Related

- [AI Design Patterns overview](index.md)
- [Tests across topics](../llm-integration/tests.md)

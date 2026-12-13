# Tool Calling — Solutions

!!! info "Discipline track (`ai-apps`)"

No broken example `SOLUTION.md` yet — the correct reference is `43-tool-calling`:

- **Registry** — `Tool` records dispatched by name; unknown names get an error fed back
- **Contract** — strict `{"tool","args"}` parse; anything else is the final answer
- **Bound** — `maxRounds` throws `IllegalStateException` on loop runaway
- **Trust** — handler validates `JsonNode args`; errors return as results, not crashes
- **Audit** — `trace` records every call's name/args/result

## Related

- [Tool Calling overview](index.md)
- [Concepts](concepts.md)

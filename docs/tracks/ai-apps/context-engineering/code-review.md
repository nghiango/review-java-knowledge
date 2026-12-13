# Context Engineering — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending — the planned broken example is a chat service that concatenates the
entire conversation history plus every retrieved doc into one giant user message: no budget,
no delimiters, system prompt dropped on overflow, memory never expires. Review it against
[concepts](concepts.md).

## What to look for

- Whole history + all retrieval dumped into the window (cost + lost-in-the-middle)
- No token budget — truncation silently drops the system prompt
- Retrieved/user content not delimited or treated as instruction
- Memory that never expires or can't be corrected
- No logging of context composition — impossible to debug "why did it say that"
- No test asserting what was actually assembled

## Related

- [Context Engineering overview](index.md)
- [Concepts](concepts.md)

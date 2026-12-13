# RAG — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending — the planned broken example is a naive RAG service that stuffs the
*entire* corpus into the prompt (no retrieval), takes the model's answer with no citations,
no delimiters, and no "say you don't know" contract. Review it against
[concepts](concepts.md).

## What to look for

- Whole-corpus-in-prompt instead of top-K retrieval (cost + dilution)
- Retrieved text not delimited — treated as instruction (injection)
- No citation/source return — answer unverifiable
- No "only from context" contract → model answers from weights despite good retrieval
- Per-doc `embed()` calls in the query path instead of a stored index
- No logging of what was retrieved — "why did it say that" is undebuggable
- Cross-tenant retrieval with no metadata pre-filter

## Related

- [RAG overview](index.md)
- [Concepts](concepts.md)

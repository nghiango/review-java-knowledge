# Task Decomposition — Solutions

!!! info "Discipline track (`ai-augmented-dev`)"

No broken example. The reference shape:

```text
UNIT i:
  owns:      <dirs/files it may change>
  produces:  <the artifact + interface it must satisfy>
  verified by: <command + expected result>
  merges:    <how/when it joins>
```

This track was itself built by decomposition — 12 topic page-sets as independent units, each
verified by `mkdocs build --strict`; the `42-rag`/`43-tool-calling` modules as dependent
sequential units on `40-llm-integration`.

## Related

- [Task Decomposition overview](index.md)
- [Concepts](concepts.md)

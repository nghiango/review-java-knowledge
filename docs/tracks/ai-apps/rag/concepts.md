# RAG Concepts

!!! info "Discipline track (`ai-apps`)"
    Module: `tracks/ai-apps/modules/42-rag` (package `lab.aiapps.rag`), composing
    `EmbeddingPort` + `LlmPort`.

## 1. What RAG is for

An LLM knows what was in its training data — not your internal docs, your last deploy, or
anything past its cutoff. **RAG retrieves the relevant facts at query time and puts them in
the prompt**, so the model answers from *your* data instead of from memory it doesn't have.
It's the standard fix for hallucination on private/fresh knowledge: cheaper and more current
than fine-tuning, which teaches *behavior* but not *facts*.

## 2. The pipeline

```mermaid
flowchart LR
    subgraph Offline["Offline — index time"]
        D["docs"] --> CH["chunk<br/>(~200-500 tok, overlap)"]
        CH --> E["embedAll"]
        E --> VS["vector store<br/>+ metadata"]
    end
    subgraph Online["Online — query time"]
        Q["query"] --> QE["embed query"]
        QE --> R["top-K retrieval<br/>(+ metadata filters)"]
        R --> G["grounded prompt<br/>(delimited, numbered sources)"]
        G --> LLM["LLM<br/>(low temperature)"]
        LLM --> A["answer + sources"]
    end
    VS --> R
```

## 3. The domain shape — three steps in `RagService`

```java
--8<-- "tracks/ai-apps/modules/42-rag/src/main/java/lab/aiapps/rag/app/RagService.java"
```

- **Retrieve** — the *deterministic* half. Quality lives or dies here: a perfect generator
  on wrong chunks gives a confidently wrong answer.
- **Ground** — chunks are *data*: delimited (`<source N>`), numbered for citations, and the
  system prompt instructs "answer ONLY from the context, say you don't know, cite sources."
  That's three of the prompt-engineering levers (contract, delimiters, refusal) at once.
- **Generate** — `temperature 0.0`: you want faithfulness to sources, not creativity.

The answer returns **`sources`** alongside `content` — citations are part of the contract,
not a post-hoc nicety: they're how the user verifies the answer and how you debug retrieval.

## 4. Where RAG actually fails

In rough order of frequency:

| Stage | Failure | Symptom |
|---|---|---|
| Retrieval | Relevant chunk never retrieved (bad chunking, weak query, wrong top-K) | Correct-sounding answer that's "I don't know" or hallucinated |
| Chunking | Answer split across two chunks; neither half retrieved | Partial or hedged answers |
| Grounding | Retrieved text contains instructions (injection) or stale facts | Model follows doc text, not yours; outdated answers |
| Generation | Model ignores the context, answers from weights | Fluent hallucination *despite* correct retrieval |
| Attribution | Citations point at the wrong source | Looks verified, isn't |

**The hard lesson: the LLM is the easy part.** Most RAG debugging is retrieval and chunking
debugging — log the retrieved chunks per query before blaming the model.

## 5. Tuning knobs, in order of leverage

1. **Chunking** — size, overlap, boundaries (split on headers/sections, not raw chars).
2. **top-K** — too few misses the answer; too many dilutes attention and inflates cost.
3. **Retrieval quality** — metadata pre-filters (tenant/doc-type/date), hybrid BM25+vector,
   query rewriting ("expand 'the latest incident' into concrete terms").
4. **Reranking** — a cross-encoder or a second LLM pass over the top-K, when precision matters.
5. **Prompt** — last resort, not first.

## 6. What RAG is not

- **Not a substitute for context budgeting** — retrieved chunks still have to fit the window;
  see [context engineering](../context-engineering/index.md).
- **Not fine-tuning** — RAG injects *facts*; it doesn't teach *style/behavior*. Confusing the
  two is a classic design error.
- **Not free of trust boundaries** — retrieved docs are untrusted input; the
  [injection mitigations](../prompt-engineering/concepts.md#5-prompt-injection-the-security-boundary)
  apply verbatim.

## Related

- [RAG overview](index.md)
- [Questions](questions.md)
- [Embeddings](../embeddings/index.md)
- [Context Engineering](../context-engineering/index.md)

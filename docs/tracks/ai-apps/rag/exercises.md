# RAG — Exercises

!!! info "Discipline track (`ai-apps`)"

Runnable against `42-rag` + the two mock adapters — no key.

## Exercise 1 — Break grounding

Remove the `<source N>` delimiters and the "answer only from context" line from
`RagService`, rerun `answer_grounds_the_prompt_in_retrieved_chunks`, watch it fail.
Explain *which* assertion catches which protection.

*Target:* the delimiters + contract are load-bearing, not decoration.

## Exercise 2 — Retrieval miss

Craft a query whose correct answer is in the corpus but shares *no* words with it
(e.g. ask about "heap settings" when the doc says "JVM -Xmx"). Observe the mock retrieve a
wrong chunk. Then add a keyword-synonym expansion step and fix it.

*Target:* retrieval is the failure point — and a real lexical/vector mismatch.

## Exercise 3 — Tune top-K

Run the same query at topK = 1, 3, 5 and assert which sources appear. At what K does the
relevant doc get crowded out? (With the mock, "crowded out" shows as the right doc dropping
below topK.)

*Target:* K is a cost/accuracy dial, not a bigger-is-better knob.

## Exercise 4 — Sources are part of the contract

Add a check that `answer.sources()` contains no duplicate sources and each maps back to a
corpus entry. Then simulate a "hallucinated citation" — script the mock LLM to return
"see source 9" when only 2 exist — and add validation that flags it.

*Target:* citations are verifiable data, not decorative text.

## Related

- [RAG overview](index.md)
- [Concepts](concepts.md)

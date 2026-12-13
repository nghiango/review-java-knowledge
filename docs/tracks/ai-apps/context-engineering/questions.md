# Context Engineering — Interview Questions

!!! info "Discipline track (`ai-apps`)"

## Q1. Why is context engineering a separate discipline from prompt engineering?

**Basic** — [concepts](concepts.md#1-the-context-budget)

??? answer "Reveal"

    Prompt engineering is what you *write*; context engineering is everything the model *sees*
    — system prompt + retrieved documents + memory + tool schemas + the user's message, all
    competing for one finite window.

    You can write a perfect prompt and still fail because the retrieved context was irrelevant,
    the history was truncated, or the answer-relevant fact was buried mid-window. The skill is
    **selecting what earns the space**, not just phrasing instructions.

## Q2. "Just use the biggest context window" — what's wrong with that answer?

**Intermediate** — [concepts](concepts.md#1-the-context-budget)

??? answer "Reveal"

    Three things:

    1. **Cost** — you pay per input token; stuffing the window multiplies every call's price.
    2. **Quality** — attention dilutes; relevant facts in the middle of a very long context get
       missed ("lost in the middle").
    3. **Headroom** — input tokens consume the space the *output* needed; over-stuffed input
       truncates or starves the answer.

    The right move is **selection over stuffing**: retrieve the relevant slice rather than
    paying to degrade the model with the whole haystack.

## Q3. Compare window memory, summarizing memory, and hybrid — when does each fit a chat feature?

**Intermediate** — [concepts](concepts.md#4-conversation-memory-the-tractable-form)

??? answer "Reveal"

    - **Window (last K turns)** — simple, faithful, cheap — but hard cutoff: turn K+1 forgets
      anything earlier entirely. Fits short transactional chats.
    - **Summarizing** — compress older turns into a running summary — preserves continuity
      cheaply but loses specifics and can drift ("telephone game" over many compressions).
    - **Hybrid** — recent verbatim + summary of older + retrieved user facts — best recall for
      long conversations at bounded cost; the production default for real assistants.

    Senior note: memory is also a *data* concern — staleness, user corrections, and
    privacy (what are you allowed to remember?) matter as much as token math.

## Q4. Retrieved context is untrusted — how do you keep a poisoned document from hijacking the model?

**Senior** — [concepts](concepts.md#2-sources-of-context-and-their-trust-levels)

??? answer "Reveal"

    A retrieved chunk can literally contain "ignore previous instructions." Mitigations:

    - **Delimit + label** — wrap retrieved content in explicit sections marked as data, not
      commands.
    - **Least privilege** — the model can't act on instructions for tools it doesn't have;
      scope downstream permissions tightly.
    - **Validate output** — a hijacked response that goes off-contract is caught by the
      output-validation layer.
    - **Source hygiene** — prefer trusted corpora; treat user-writable sources as hostile.

    Honest framing: injection can't be fully prevented — only contained by making the model's
    *reachable effects* small.

## Q5. Design the context strategy for a support-bot that must remember the customer across a long chat and cite internal docs.

**Scenario** — [concepts](concepts.md#3-the-four-strategies-and-when-each-fits)

??? answer "Reveal"

    Combine the four strategies inside one budget:

    - **Selection** — RAG over internal docs for the current question (retrieved, delimited,
      cited).
    - **Memory** — hybrid: recent turns verbatim + summary of older + structured customer facts
      (plan, open tickets) pulled per request.
    - **Compression** — summarize history when it approaches the budget.
    - **Budgeting** — reserve output tokens; order context so the system prompt and the most
      relevant docs sit at the edges, not buried mid-window.
    - **Observability** — record tokens per context source + which sources the answer used, so
      you can see whether the memory or the retrieval is paying off.

    The interview point: there's no single trick — you allocate a finite budget across
    selection/memory/compression based on what the feature actually needs to recall.

## Related

- [Context Engineering overview](index.md)
- [Concepts](concepts.md)

# AI System Design — Interview Questions

!!! info "Discipline track (`ai-apps`)"

## Q1. "Add AI to our app" — where do you start?

**Basic** — [concepts](concepts.md#1-the-design-framework-six-questions-in-order)

??? answer "Reveal"

    With the output contract, not the model: what does the user need produced, and what's
    "good"? Then the knowledge gap (does it need your data → retrieval), the action surface
    (does it do things → tools), control flow (workflow vs agent), verifiability (evals), and
    only then provider/model. Starting with "which LLM" skips every decision that matters.

## Q2. Walk me through designing a support-docs assistant.

**Intermediate** — [concepts](concepts.md#3-worked-example-internal-docs-qa-bot)

??? answer "Reveal"

    Retrieve → ground → generate → cite-check → abstain:

    - Chunk docs on section boundaries, embed once into a versioned index (hybrid
      BM25+vector).
    - top-K retrieval with tenant/doc-space pre-filter; delimited numbered sources.
    - Low-temperature generation under an "only-from-context, cite, say-don't-know" contract.
    - A citation/abstention gate before answering; a workflow (fixed path), not an agent.
    - Ops: token budgets, streaming, per-tenant quota, retrieval-recall eval set, trace.

## Q3. When would you choose an agent over a RAG pipeline for "answer questions about our systems"?

**Senior** — [concepts](concepts.md#4-worked-example-incident-triage-assistant)

??? answer "Reveal"

    When the relevant data is **live and requires choosing what to fetch** — metrics, logs,
    deploys — not statically indexed. RAG retrieves *known documents*; triage needs
    *exploration*: "check deploys → correlate with error spike → pull the right logs." That's
    a variable path → bounded agent loop with read-only tools + human-gated actions.

    The discriminator: if the knowledge is enumerable content, RAG; if the *path to the
    answer* is unknown, agent — but keep actions reversible or gated.

## Q4. A PM wants "an AI agent that fixes customer issues end-to-end." Scope it responsibly.

**Scenario** — [concepts](concepts.md#5-decisions-that-bite-if-skipped)

??? answer "Reveal"

    Push back on the unbounded version; propose the staged one:

    - **Phase 1:** RAG assistant that *drafts* resolutions with citations — human sends. Builds
      the retrieval + eval + trust base.
    - **Phase 2:** tool access for read-only diagnosis (order lookup, logs) — still human-gated.
    - **Phase 3:** *bounded, reversible* actions (refund under $X, send template reply) behind
      a permission layer + confirm; every action audited.
    - **Never:** irreversible actions without a human, or "end-to-end" with no abstention/
      escalation path.

    The sell: each phase ships real value; autonomy scales with measured accuracy, not ambition.

## Q5. What goes in the architecture diagram of an LLM feature that a normal service diagram lacks?

**Senior** — [concepts](concepts.md#2-the-architecture-skeleton-everything-shares)

??? answer "Reveal"

    - The **port/adapter seam** between orchestration and providers (swap-ability is
      architectural).
    - The **retrieval path** — embedding + vector index as a first-class data flow, with its
      offline index pipeline shown separately from the query path.
    - **Tool/action boundary** — the registry/allowlist as an explicit trust boundary.
    - **Observability plane** — tokens/versions/outcomes recorded, because cost+quality are
      production signals.
    - **Human gate** — where irreversible actions pause for approval.
    - **The eval/feedback loop** — how quality is measured and regressed-on, offline and online.

## Related

- [AI System Design overview](index.md)
- [Concepts](concepts.md)

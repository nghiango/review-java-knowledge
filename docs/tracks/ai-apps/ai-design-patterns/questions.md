# AI Design Patterns — Interview Questions

!!! info "Discipline track (`ai-apps`)"

## Q1. Name the structural pattern you reach for first in LLM code, and why.

**Basic** — [concepts](concepts.md#1-model-port-adapter-the-foundational-one)

??? answer "Reveal"

    **Model Port (Adapter)** — the domain defines a minimal interface (`LlmPort`,
    `EmbeddingPort`); adapters per SDK satisfy it. Because the dependency is nondeterministic,
    metered, and fast-churning, the port buys testability (mock adapter), reversibility
    (property swap), and containment (SDK churn touches one file). It's the classic Adapter
    pattern where the adaptee is unusually hostile.

## Q2. What should a mock LLM adapter actually model?

**Intermediate** — [concepts](concepts.md#2-mock-as-contract-deterministic-test-double)

??? answer "Reveal"

    The *property under test*, not the API surface. `MockLlmAdapter` records every request so
    tests assert the constructed prompt; `MockEmbeddingAdapter` preserves ranking order so a
    search test is real. A mock that returns a canned string proves plumbing only. Ask: "what
    invariant does my code rely on?" — the mock must preserve exactly that.

## Q3. Why is the tool registry a security boundary and not just a map?

**Intermediate** — [concepts](concepts.md#3-tool-registry-dispatch-loop)

??? answer "Reveal"

    Because it's the complete enumeration of what the model is allowed to cause. Dispatch by
    lookup means unknown/hallucinated tool names get an error result; dispatch by
    reflection/namespace means the model can reach arbitrary code. The registry converts
    "the model suggested X" into "X is allowed" — allowlist by construction.

## Q4. You're asked to "add retries until the model gets it right." Push back — what's the correct shape?

**Senior** — [concepts](concepts.md#5-bounded-loop) + [#7-evaluator-optimizer](concepts.md#7-evaluator-optimizer)

??? answer "Reveal"

    "Until right" needs (a) a *checker* that defines right and (b) a *bound*. That's
    Evaluator-Optimizer: generate → verify → retry *with feedback*, capped at N rounds, with
    a give-up/degrade path. Prefer a programmatic validator (parse/schema/compile) over a
    judge-LLM — deterministic, free, and produces feedback not just verdicts. An unbounded
    "retry until good" is a cost bomb that still may not converge.

## Q5. A feature needs "an agent that explores our docs and answers questions" — walk me through the pattern choices.

**Scenario** — [concepts](concepts.md#pattern-selection-cheat-sheet)

??? answer "Reveal"

    Decompose before reaching for "agent":

    - **Grounded Prompt Template (RAG)** covers the base case — retrieve docs, cite sources,
      abstain on misses. Most "explore docs" asks are this.
    - Add **Tool Registry** if it needs actions beyond reading (open a ticket, fetch a ticket
      status) — tools behind the registry, bounded loop.
    - **Pipeline/Gate** if the flow is fixed (classify → retrieve → draft → cite-check → send).
    - Only if paths are genuinely open-ended does the **Agent facade** apply — with
      `maxRounds`, token budget, trace, and a human gate on side effects.

    Senior move: name the *smallest* pattern that solves it — "agent" is the fallback, not
    the default.

## Related

- [AI Design Patterns overview](index.md)
- [Concepts](concepts.md)

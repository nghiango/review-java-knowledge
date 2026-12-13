# Reviewing AI-Generated Code — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. How is reviewing AI-generated code different from reviewing a colleague's PR?

**Basic** — [concepts](concepts.md#1-whats-different-about-ai-diffs)

??? answer "Reveal"

    Different failure distribution. Human bugs tend to be local (typos, missed edge cases);
    AI bugs are **confident and systemic** — hundreds of consistent lines built on a wrong
    assumption, hallucinated APIs, hidden changes outside the task scope, tests that assert
    the implementation rather than the contract. You read AI diffs *against the spec*, not
    just for correctness — the question is "did it do what I asked," not "does this look
    reasonable."

## Q2. What is "slop" in generated code — give concrete examples.

**Intermediate** — [concepts](concepts.md#2-the-slop-checklist-what-to-actually-look-for)

??? answer "Reveal"

    Plausible code that's subtly wrong or unnecessary:

    - **Hallucinated API** — `OpenAiEmbeddingModel.builder()` that doesn't exist (this repo
      hit exactly that — the API is a constructor, not a builder).
    - **Hidden scope creep** — "also fixed" adjacent code you didn't ask for.
    - **Convention drift** — a generic pattern where the codebase has its own (field
      injection instead of constructor, wrong error style).
    - **Over-engineering** — abstractions, config, generality nobody asked for.
    - **The lying test** — asserts internals, can't fail.

## Q3. The agent's PR compiles and all tests pass. Is it done?

**Intermediate** — [concepts](concepts.md#3-it-compiled-is-not-a-check)

??? answer "Reveal"

    No. Green checks only prove it *runs*, not that it does *the intended thing* — the tests
    may be ones the agent wrote to assert its own (possibly wrong) assumptions. The check
    that matters is behavior-vs-intent, and only the reviewer holds the intent. Trust
    mechanical verification, distrust the agent's own summary of what it did.

## Q4. You reviewed an AI PR quickly and it merged a subtle bug. What's the systemic fix?

**Senior** — [concepts](concepts.md#4-review-like-its-a-junior-with-infinite-confidence)

??? answer "Reveal"

    Not "review harder" — a checklist that targets AI-specific failure modes:

    1. Diff **against the spec**, not for plausibility.
    2. Check **every hunk is in scope** — flag anything outside the task.
    3. Verify **APIs exist** and semantics match, not just compile.
    4. Check the **tests assert behavior**, not implementation internals.
    5. Read **the diff, not the agent's summary** of it.

    The systemic lesson: AI review is a *different skill*, so the checklist is different —
    you're checking for confident wrongness, not sloppiness.

## Q5. A teammate says "I merge AI PRs after a skim — tests pass, it's faster." Respond.

**Senior** — [concepts](concepts.md) whole

??? answer "Reveal"

    "Tests pass" is exactly when AI code is most dangerous — the agent *wrote* those tests to
    describe its own behavior. Skimming catches nothing; you're merging unreviewed code that
    *looks* reviewed. The cost isn't immediate — it's the accumulated codebase nobody fully
    understands and the subtle-wrongness debt.

    The honest framing: AI velocity shifts the bottleneck to *verification*, it doesn't
    remove it. Skim-merge is how fast output becomes slow rework — the time you "saved" is
    spent later debugging code nobody wrote carefully.

## Related

- [Reviewing AI Code overview](index.md)
- [Concepts](concepts.md)

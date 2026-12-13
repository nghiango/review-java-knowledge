# Testing AI-Generated Code — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. The agent wrote code and tests; everything passes. Why might you still distrust the tests?

**Basic** — [concepts](concepts.md#1-the-lying-test-problem)

??? answer "Reveal"

    Because the impl and tests come from the *same* context and tend to collude — the tests
    describe what the code does, not what it should do. A wrong-but-consistent implementation
    gets a passing test that encodes its wrongness. The check: "would this test fail if the
    impl were wrong?" If not, it tests internals, not behavior.

## Q2. How do you get generated tests that actually constrain the implementation?

**Intermediate** — [concepts](concepts.md#2-break-the-impltest-collusion-test-first)

??? answer "Reveal"

    **Test first.** Have the agent write *failing* tests against a contract/spec you provide,
    then have the impl written to make them pass — now the tests constrain rather than
    describe. Even better: generate tests and impl in *separate* sessions so the tests can't
    see the impl they're supposed to catch being wrong. And list the edge cases explicitly —
    models under-test edges unless prompted.

## Q3. What do you look for when reviewing a generated test?

**Intermediate** — [concepts](concepts.md#5-the-review-rule-for-generated-tests)

??? answer "Reveal"

    One question per test: **"what would make this fail?"**

    - Asserts **behavior/outcome** → good — it fails if the logic is wrong.
    - Asserts **internals** (which method was called, field values, mock interactions) →
      brittle; it only fails on refactor, not on a wrong result.
    - Only covers the happy path → missing the edges that matter.

    The goal: each test names a *contract*, so a bug makes it red.

## Q4. When is "generate the tests" the wrong approach entirely?

**Senior** — [concepts](concepts.md#4-stronger-than-examples-properties-contracts)

??? answer "Reveal"

    When the contract matters more than the examples — the interesting question isn't "does
    it pass these cases" but "does it satisfy the invariant." There, generate a **property**
    or **contract test** instead: "output idempotent for all inputs," or a shared `LlmPort`
    contract test run against every adapter. A property can't encode impl internals by
    construction — it removes the collusion failure mode rather than mitigating it.

## Q5. Design a TDD-with-agents workflow for a real feature.

**Scenario** — [concepts](concepts.md) whole

??? answer "Reveal"

    1. **You** write the contract — the signatures + the invariants + the edge cases that
       define "correct."
    2. Agent writes **failing tests** against that contract (asserting behavior, not internals).
    3. Agent writes **the impl** (ideally a fresh context) to make the tests green.
    4. You verify the tests fail without the impl and pass with it — the "fails-when-wrong"
       check.
    5. You **review the tests as strictly as the impl** — they're the load-bearing part.

    The human role shifts to *defining correctness*; the agent does the mechanical assertion
    and implementation.

## Related

- [Testing AI Code overview](index.md)
- [Concepts](concepts.md)

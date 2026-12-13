# Testing AI-Generated Code — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

The subtle risk of generated tests: **a test the model writes about its own code tends to
describe the code, not the contract.** Green tests ≠ tested code.

## 1. The lying-test problem

An agent that wrote both impl and tests will, left to itself, write tests that:

- assert the implementation's *internals* (method calls, field values) → brittle, can't catch
  a wrong-but-consistent impl,
- assert *what the code does* rather than *what it should do* → a wrong impl gets a
  passing test that describes its wrongness,
- cover the happy path and the cases it *happened* to handle — not the edge cases it didn't.

The tell: **"would this test fail if the implementation were wrong?"** If no, it's a
specification of the impl, not of the requirement.

## 2. Break the impl↔test collusion: test first

```mermaid
flowchart TD
    A["❌ prompt: 'implement X' + 'and tests'" --> B["impl + tests from<br/>same context → collude"]
    C["✅ prompt: 'write failing tests<br/>for the X contract'"] --> D["human/agent writes impl<br/>to make them pass"]
    D --> E["tests constrain the impl,<br/>not describe it"]
```

- **TDD-with-agents** — ask for the failing test *first* (against a spec/contract you give),
  then have the impl written to satisfy it. The test now *constrains* rather than *describes*.
- **Different context helps** — generate tests in one session, impl in another, so the tests
  can't see the impl they should catch being wrong.
- **You own the contract** — the failing assertion of intent is the part that needs human
  judgment; the model fills in mechanics.

## 3. What to actually ask for

- **Behavior, not internals** — "assert `extract()` returns the right entity for these inputs,"
  not "verify `repo.findById` was called."
- **Edge cases explicitly** — models under-test edges; *list* them (empty, null, boundary,
  concurrent, the known bug input).
- **The regression case** — the exact input that motivated the change must be a named test.
- **Failing-first** — "this test must fail before your impl and pass after" is a real check.

## 4. Stronger than examples: properties & contracts

Where the domain allows, generated *property* tests beat example tests:

- "for all inputs, output is non-empty and idempotent" — the model supplies the property, the
  framework supplies the cases.
- **Contract tests** against a port (the repo's `LlmPort` adapter tests) — same contract,
  every implementation — a test that *can't* be about internals.

## 5. The review rule for generated tests

Read each generated test as a question: **"what would make this fail?"** If the answer is
"only cosmetic refactors," it doesn't test anything that matters.

## Related

- [Testing AI Code overview](index.md)
- [Questions](questions.md)
- [Reviewing AI-Generated Code](../reviewing-ai-code/index.md)

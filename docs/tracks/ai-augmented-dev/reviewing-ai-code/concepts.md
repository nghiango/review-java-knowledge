# Reviewing AI-Generated Code — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

AI code has a *different failure distribution* than human code — and reviewing it like human
code is the mistake. A tired human writes sloppy logic; a model writes **confident, clean-looking,
plausibly-wrong** code. You review for different bugs.

## 1. What's different about AI diffs

```mermaid
flowchart LR
    subgraph Human["Human code failure modes"]
        H1["typos / off-by-one"]
        H2["missed edge case"]
        H3["style inconsistency"]
    end
    subgraph AI["AI code failure modes"]
        A1["plausible-but-wrong logic"]
        A2["hallucinated API / behavior"]
        A3["hidden behavior change<br/>outside the task"]
        A4["test that encodes the impl,<br/>not the contract"]
        A5["dead / over-engineered code"]
    end
```

Human bugs are often *local*; AI bugs are often **confident and systemic** — it'll happily
write 200 consistent lines implementing a subtly wrong assumption.

## 2. The slop checklist — what to actually look for

- **The contract, not the impl** — does it do the *specified* thing, or the thing it decided
  the task meant? Re-read the prompt against the diff.
- **Hidden behavior changes** — AI loves to "also fix" adjacent code; check every hunk for
  changes *outside* the requested scope.
- **Hallucinated API** — methods that look right but don't exist / differ subtly (`builder()`
  that isn't a builder, wrong arg order) — the compiler catches many, but semantic lookalikes
  survive.
- **Convention violation** — does it match the codebase's patterns, or a generic pattern?
  (field injection, Lombok, a different error-handling style)
- **Dead/over-engineered code** — unused abstractions, premature generality, config nobody
  asked for.
- **The test that lies** — tests asserting the implementation's internals rather than behavior;
  a test that can't fail is worse than none (see [testing-ai-code](../testing-ai-code/index.md)).

## 3. "It compiled" is not a check

Compiles + tests pass ≠ correct. The agent optimizes for *plausible completion* — the check
that matters is whether the **behavior matches the intent**, and only *you* hold the intent.
Verification (a run, a real assertion) beats green checkmarks.

## 4. Review like it's a junior with infinite confidence

- **Read the diff hunks, not the summary** — the agent's self-description of what it did is
  not evidence.
- **Re-derive the edge cases** — the agent won't have thought about the empty/null/concurrent
  case unless prompted.
- **Trust mechanical checks, distrust prose** — a green build and a passing test are data; the
  agent's explanation is marketing.

## 5. The asymmetry

You spend your judgment where the model is weakest: *intent, context, correctness under edge
cases*. You spend *less* on what it's good at — syntax, boilerplate, local consistency. A good
AI-code review is faster *and* catches different things than a human-code review.

## Related

- [Reviewing AI Code overview](index.md)
- [Questions](questions.md)
- [Testing AI-Generated Code](../testing-ai-code/index.md)

# Measuring Effectiveness — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. Why are "lines generated" and "time-to-first-draft" bad metrics for AI productivity?

**Basic** — [concepts](concepts.md#1-the-vanity-metrics)

??? answer "Reveal"

    Both measure *output volume*, not *outcome*. Lines are trivially inflated by generation;
    time-to-first-draft ignores the review-and-rework tail that often dominates. They count
    the cheap part and skip the expensive part — an agent can produce a wrong 200-line draft
    in seconds whose review+rework costs more than writing it yourself.

## Q2. How would you actually measure whether delegation to an agent is net-positive?

**Intermediate** — [concepts](concepts.md#2-net-throughput-is-the-real-metric)

??? answer "Reveal"

    Track **net throughput**, not activity:

    ```text
    net gain = drafting-time saved
             − (prompting + review + rework) time
             − latent defects that surface later
    ```

    Per unit: `prompt + review + rework` vs estimated manual time, bucketed by *task class*
    (boilerplate/tests vs design/subtle logic). The meaningful finding is *which classes* are
    net-positive — not a single "AI is X% faster" number.

## Q3. A team reports "30% velocity increase" from AI tools. What questions do you ask?

**Senior** — [concepts](concepts.md#4-the-measurement-traps)

??? answer "Reveal"

    - **Velocity of what** — PRs merged, or correct-and-stayed-merged? Output ≠ outcome.
    - **Does it count the rework tail?** — bugs found later, defects, reverts charged back?
    - **Is it averaged across task classes?** — a boilerplate win can mask a design loss.
    - **Is review time counted?** — AI shifts cost to verification; if review isn't in the
      denominator, the "gain" is displaced work.

    A real claim needs net throughput per task class, not a blended velocity number.

## Q4. When is AI delegation a net *loss*, and how would measurement reveal it?

**Senior** — [concepts](concepts.md#3-where-the-gains-actually-concentrate)

??? answer "Reveal"

    Net loss on **high-judgment, low-verifiability** tasks — novel design, subtle correctness,
    "correct" is a judgment call. There prompt+review+rework+latent-defects exceed manual time.

    Measurement reveals it if you bucket by task class: boilerplate/tests/migrations show a
    clear win; design/subtle tasks show the tail dominating. Averaging hides this — the win
    and the loss cancel into a false "modest gain."

## Q5. Design an experiment to honestly measure AI impact on your team's throughput.

**Scenario** — [concepts](concepts.md) whole

??? answer "Reveal"

    - **Per-task ledger**, not aggregate "velocity": for each delegated unit record prompt-time,
      review-time, rework-time, defect/revert — vs estimated manual time.
    - **Bucket by task class** — the answer is *where* it pays, not *whether*.
    - **Long enough horizon** — latent defects take weeks to surface; a 3-day trial misses
      the rework tail.
    - **Control where feasible** — same task class with and without delegation.
    - Output: a task-class × net-gain map that *changes what you delegate* — measurement that
      doesn't change behavior is trivia.

## Related

- [Measuring Effectiveness overview](index.md)
- [Concepts](concepts.md)

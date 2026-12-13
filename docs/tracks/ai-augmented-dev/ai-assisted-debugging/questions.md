# AI-Assisted Debugging — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. Where do AI agents genuinely help in debugging, and where do they hurt?

**Basic** — [concepts](concepts.md#1-what-agents-are-genuinely-good-at)

??? answer "Reveal"

    **Help:** digesting logs/traces, tracing code paths, enumerating hypotheses, scripting
    bisection/repro — the legwork. **Hurt:** fix-spraying — proposing patches that suppress
    the symptom without a causal model (`try/catch` it, add a retry, null-check). The
    debugging skill — forming and testing a causal model — stays human.

## Q2. The agent "fixed" a bug but you suspect it just suppressed the symptom. How do you check?

**Intermediate** — [concepts](concepts.md#2-what-agents-are-bad-at-the-trap)

??? answer "Reveal"

    Demand the mechanism: **"explain why the original code produced that behavior and why this
    change prevents it."** If the answer is vague or the fix is a `try/catch`/retry/null-check
    that just swallows the symptom, it's a guess. Also: the fix must come with a *repro* +
    regression test — a bug without a reproducing test isn't fixed, it's hidden.

## Q3. How do you prompt an agent effectively for a debugging task?

**Intermediate** — [concepts](concepts.md#4-effective-prompting-for-debugging)

??? answer "Reveal"

    - Give the **raw evidence** (trace, repro, code) — let it enumerate hypotheses rather than
      anchoring it with your theory.
    - Ask for the **mechanism before the fix** — "explain what produces this" before "fix it."
    - **Delimit the evidence** as data, not instructions — a stack trace can carry
      prompt-injection.
    - Then **you** pick the cheapest discriminating experiment among its hypotheses.

## Q4. A teammate pasted a giant log, the agent said "add a null check," and the NPE moved elsewhere. What went wrong?

**Senior** — [concepts](concepts.md) whole

??? answer "Reveal"

    Classic fix-spray: the agent treated the *symptom location*, not the *cause*. The null
    came from somewhere upstream; guarding at the crash site moved the crash. Correct
    approach: have the agent **trace where the null originates** (the legwork it's good at),
    then fix the *source* — and add a regression test that reproduces the original null path.
    The discipline: symptom ≠ cause; suppress ≠ fix.

## Q5. Design a debugging session with an agent for a flaky production failure.

**Scenario** — [concepts](concepts.md) whole

??? answer "Reveal"

    1. **Repro first** — agent helps construct a minimal reproducer (or Awaitility-style
       stress test) — a flaky bug you can't trigger isn't debuggable.
    2. **Agent digests evidence** — logs/metrics/trace correlation; enumerate hypotheses.
    3. **You pick** the discriminating experiment (the cheapest check that splits them —
       a targeted log, a controlled toggle).
    4. Iterate observe→hypothesize→test until a **mechanism** emerges.
    5. Fix at the cause + regression test.

    Agent = the parallel evidence-reader + experiment-runner; you = the causal reasoner that
    chooses which experiment matters.

## Related

- [AI-Assisted Debugging overview](index.md)
- [Concepts](concepts.md)

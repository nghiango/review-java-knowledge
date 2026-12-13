# AI Workflows — Interview Questions

!!! info "Discipline track (`ai-apps`)"

## Q1. Workflow vs agent — how do you draw the line, and which do you reach for first?

**Basic** — [concepts](concepts.md#1-workflow-vs-agent-the-load-bearing-distinction)

??? answer "Reveal"

    Who controls the loop: in a **workflow** your code owns the control flow and the model
    fills judgment-shaped holes; in an **agent** the model picks the next action until a goal
    is met.

    Default to workflows — cheaper, testable, auditable, predictable. Agents only when the
    path can't be enumerated ahead of time. Most production "agents" are actually workflows
    with a small model-decision inside — and that's the right architecture.

## Q2. When does prompt chaining beat a single big prompt?

**Intermediate** — [concepts](concepts.md#prompt-chaining-sequential-steps)

??? answer "Reveal"

    When the task decomposes into steps with different failure modes: extract → transform →
    verify. Each call stays simple (better accuracy per call), gets its own programmatic gate
    (fail fast before errors compound), and its own retry/timeout.

    Cost: latency — N serial calls. If one well-formed prompt reliably does it, chain only
    where the intermediate gate adds real validation value.

## Q3. Your generator produces occasionally-broken output — evaluator-optimizer or better prompting?

**Senior** — [concepts](concepts.md#evaluator-optimizer-generate-judge-repeat)

??? answer "Reveal"

    Depends whether a *programmatic* check exists:

    - If output can be verified mechanically (compiles, validates, parses) — build the
      evaluator-optimizer with the real checker. It's deterministic, free, and produces
      actionable feedback for the retry prompt.
    - If only taste distinguishes good from bad — a judge-LLM helps but it's noisy; first
      exhaust better prompting (few-shot, clearer contract), and bound the retry loop.

    Trap: an unbounded eval loop is a cost bomb and still can converge to "judge is lenient."
    Always cap rounds and have a give-up path.

## Q4. Design a support-ticket pipeline: classify, draft a reply for easy ones, escalate hard ones, never send something wrong.

**Scenario** — combines routing + chaining + evaluation

??? answer "Reveal"

    - **Route:** LLM classifies ticket → `easy | hard | urgent`. Cheap/small model suffices.
    - **Easy:** chain — retrieve relevant doc (RAG) → draft reply → *programmatic* gate
      (has a citation? under length cap? no PII leak regex?) → auto-send only if all pass,
      else fall through to human review.
    - **Hard:** orchestrator pattern — LLM breaks into sub-questions, workers gather context,
      synthesizer drafts *for a human*, never auto-sends.
    - **Urgent:** straight to human, LLM only summarizes + attaches context.
    - **Guards:** every step's output validated before the next; reply confidence/citation
      gate decides auto-send vs review; full trace logged (ticket → route → drafts → decision).
    - **Why a workflow, not an agent:** the paths are enumerable — autonomy only inside
      "gather context," never in "should we send."

## Q5. What breaks first when you fan out 50 parallel LLM calls in a parallelization step?

**Senior** — [concepts](concepts.md#parallelization-fan-out-join)

??? answer "Reveal"

    Rate limits — 50 concurrent calls hit provider QPS, 429s cascade, retries multiply load.
    Then: timeouts without bounds (one slow call stalls the join), thread-pool exhaustion if
    calls share the request executor, and cost spikes.

    Fix: bounded concurrency (semaphore ~5–10), per-call timeout + bounded retry, a bulkhead
    pool dedicated to LLM calls, and fail-partial handling — decide whether one failed branch
    kills the join or degrades to partial results.

## Related

- [AI Workflows overview](index.md)
- [Concepts](concepts.md)

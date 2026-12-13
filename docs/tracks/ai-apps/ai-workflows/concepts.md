# AI Workflows Concepts

!!! info "Discipline track (`ai-apps`)"

## 1. Workflow vs agent — the load-bearing distinction

**Workflow:** *you* write the control flow — a fixed sequence/graph of LLM calls, tool calls,
and code. **Agent:** the *model* decides what to do next until a goal is met. The line is
**who controls the loop.**

Default to workflows. They're cheaper, testable, auditable, and predictable. Reach for an
agent only when the path genuinely can't be known ahead of time.

## 2. The five patterns

### Prompt chaining — sequential steps

```mermaid
flowchart LR
    I["input"] --> L1["LLM: extract"] --> V{"valid?"} -->|yes| L2["LLM: transform"] --> O["output"]
    V -->|no| X["reject"]
```

Each step's output feeds the next, with **programmatic gates between them**. Break a complex
task into fixed steps so each call is simple, checkable, and independently retryable.
*Cost:* latency adds up. *Use for:* extract → transform → verify pipelines.

### Routing — classify then dispatch

```mermaid
flowchart LR
    I["input"] --> R["LLM: classify"] --> A["handler A"] & B["handler B"] & C["handler C"]
```

An LLM (or cheap heuristic) classifies input, and code dispatches to a specialized path —
different prompt, model, or downstream process per class. *Use for:* support triage, model
tiering (cheap model for easy asks, strong for hard).

### Parallelization — fan out, join

```mermaid
flowchart LR
    I["input"] --> L1["LLM: aspect A"] & L2["LLM: aspect B"] & L3["LLM: aspect C"]
    L1 & L2 & L3 --> J["join / vote / merge"] --> O["output"]
```

Two flavors: **sectioning** (independent subtasks in parallel) and **voting** (same task N
times, take consensus — cheap accuracy for high-stakes judgments). In Java this is
`StructuredTaskScope`/`CompletableFuture` over `LlmPort.chat` calls.

### Orchestrator-workers — model decomposes, workers execute

```mermaid
flowchart LR
    O["orchestrator LLM<br/>breaks task into subtasks"] --> W1["worker 1"] & W2["worker 2"]
    W1 & W2 --> S["synthesizer LLM"] --> R["result"]
```

An LLM plans the subtasks dynamically; workers (LLM or tool calls) execute; a synthesizer
merges. The orchestration is model-driven but *bounded by your loop* — the bridge between
workflow and agent. *Use for:* tasks where you can't pre-enumerate subtasks (e.g. "update
every file that references this API").

### Evaluator-optimizer — generate, judge, repeat

```mermaid
flowchart LR
    G["generator LLM"] --> E["evaluator LLM<br/>or programmatic check"] -->|pass| O["output"]
    E -->|feedback + retry (bounded)| G
```

A second model (or better: a programmatic check — compiler, schema validator, test) critiques
the output; loop until it passes or hits a round cap. *Use for:* translation, draft quality,
code generation where a real validator exists.

## 3. Design rules

- **Code owns control flow; the model owns judgment.** Loops, branches, and retries are code;
  "is this good?" is the model.
- **Gates between steps** — validate each step's output (parse, schema, sanity) before
  feeding it forward; errors compound down a chain.
- **Each step is its own retry/timeout unit** — don't retry the whole pipeline for a flaky
  step 2.
- **Prefer programmatic evaluators** — a compiler beats a judge-LLM: deterministic, free,
  and can produce *feedback*, not just a verdict.
- **Cap every loop** — evaluator retries and orchestrator fan-outs both need bounds.

## 4. Testing workflows

Each step is a pure function of `LlmPort` → the mock adapter scripts each step's reply, and
`calls()` verifies the *sequence* and *prompt content* per step. Workflow tests read like
integration tests: "given step 1 replies X, step 2 must receive prompt containing X."

## Related

- [AI Workflows overview](index.md)
- [Questions](questions.md)
- [AI Agents](../ai-agents/index.md)

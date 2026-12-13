# Measuring Effectiveness — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

"It feels faster" is not a measurement — and the easy metrics are the misleading ones. Honest
measurement is about **net throughput**, not lines produced or time-to-first-output.

## 1. The vanity metrics

```mermaid
flowchart TD
    subgraph Vanity["Looks like productivity"]
        V1["lines of code generated"]
        V2["time-to-first-draft"]
        V3["tasks 'completed' by agent"]
        V4["PRs merged"]
    end
    subgraph Real["Actual net effect"]
        R1["net throughput:<br/>merged + correct / total time<br/>(incl. review + rework)"]
        R2["rework:<br/>time fixing agent output"]
        R3["defect / revert rate"]
        R4["your attention:<br/>time spent reviewing vs saved"]
    end
    Vanity -->|"misleading"| Real
```

- **Lines/drafts** are trivially inflated — an agent produces volume.
- **"Tasks completed"** counts output, not *correct* output.
- **Time-to-first-draft** ignores the review-and-rework tail.

## 2. Net throughput is the real metric

The honest number:

```text
net gain = time saved on drafting
         − time spent prompting/re-spec'ing
         − time reviewing the diff
         − rework fixing agent output
         − defects that slip through and surface later
```

If the review+rework tail eats the drafting gain, it's not a win — it's *displaced* work, and
often *slower* net once latent defects count.

## 3. Where the gains actually concentrate

Honest measurement reveals a pattern:

- **Big wins** — boilerplate, tests, mechanical refactors, doc skeletons, migration fan-out —
  verifiable, low-judgment work (see [task-decomposition](../task-decomposition/index.md)).
- **Marginal** — medium-complexity features where review effort ≈ authoring effort.
- **Negative** — the "delegate the hard part" case: novel design, subtle correctness — agent
  time + review + rework exceeds doing it.

So the *real* measurement question is **which task classes** are net-positive — not "is AI
faster?"

## 4. The measurement traps

- **Counting output, not outcome** — "agent did 12 tasks" vs "12 tasks merged and stayed merged."
- **Ignoring the rework tail** — the bug found 2 weeks later doesn't get charged to the agent.
- **Self-reporting** — "feels faster" correlates poorly with actual net throughput.
- **Averaging across task classes** — a 3x win on boilerplate and a 0.7x loss on design
  averages to a meaningless "1.4x."

## 5. A lightweight honest measurement

Track per delegated unit: `prompt-time + review-time + rework-time` vs `estimated-manual-time`,
bucketed by task class. After ~20 units you have a real picture of *where* delegation pays —
which is the input to better task selection.

## Related

- [Measuring Effectiveness overview](index.md)
- [Questions](questions.md)
- [Task Decomposition](../task-decomposition/index.md)

# AI Agents — Interview Questions

!!! info "Discipline track (`ai-apps`)"

## Q1. What makes a loop an "agent" rather than a workflow?

**Basic** — [concepts](concepts.md#1-the-agent-loop)

??? answer "Reveal"

    Who picks the next action. A workflow's path is written in code; an agent's loop lets the
    *model* choose the next tool/action each round based on what it observed, until a goal is
    met. Observe → think → act → observe → stop.

    `codex exec` is the pattern packaged: the model emits shell commands/edits, observes
    output, repeats — and its `-s` sandbox flag encodes the blast-radius contract.

## Q2. How do you decide how much autonomy an agent gets?

**Intermediate** — [concepts](concepts.md#2-the-autonomy-spectrum-autonomy-scales-with-reversibility)

??? answer "Reveal"

    By **blast radius and reversibility**, per action type. Codex CLI's sandbox flag is the
    spectrum made literal: `read-only` (full autonomy), `workspace-write` (sandboxed writes),
    `danger-full-access` / bypass-approvals (only under external sandboxing). In your own
    agent the same lever is the tool allowlist + confirmation gates on irreversible actions.

    Anti-pattern: one global "autonomous" flag — autonomy is earned per action, not granted
    to the agent.

## Q3. An agent looped 40 times and never finished — causes and fixes?

**Intermediate** — [concepts](concepts.md#4-stopping-conditions-the-hard-part)

??? answer "Reveal"

    Causes: goal uncheckable, repeated identical calls (stuck), tools "succeed" but make no
    progress, or the task needs a human the agent won't ask for.

    Fixes — layered: hard iteration cap + token/time budget; stuck detection (repeat
    tool+args → abort); explicit goal-check/checkpoint every K rounds; "ask the human" as a
    stop state; and often the real fix — an explicit plan step, since looping agents are
    usually agents with a bad plan.

## Q4. When should you NOT use an agent?

**Senior** — [concepts](concepts.md#7-realistic-expectations)

??? answer "Reveal"

    Most of the time. Skip the agent when the path is enumerable (workflow: cheaper, testable,
    auditable), when steps must be reliable (errors compound as reliability^steps), when the
    action is irreversible and frequent (a confirm gate per action negates the autonomy), or
    when deterministic code could just do it.

    Agents earn their complexity on open-ended, exploratory, variable-path work — codebase
    exploration, multi-source diagnosis, research. That's why `codex exec` exists as a tool,
    not as the architecture of every feature.

## Q5. You want your Java service to delegate a codebase-Q&A task to Codex CLI — design the call safely.

**Scenario** — [concepts](concepts.md#6-calling-an-agent-cli-from-java)

??? answer "Reveal"

    Treat the agent as an external subprocess with a contract:

    ```java
    new ProcessBuilder("codex", "exec", "--json", "-s", "read-only",
                       "-o", out.toString(), "-C", repoDir, question).start()
    ```

    - **Scope** — `-s read-only` (it's a Q&A task; nothing to write) and `-C` pins the root.
    - **Bound** — `waitFor` with a timeout; `destroyForcibly` on expiry. An unbounded agent
      call is a hung thread.
    - **Output** — read `-o` for the answer (or `--output-schema` for JSON); `--json` event
      stream is the audit log — don't parse the human transcript.
    - **Concurrency** — pool/bound how many agent processes run at once (each is heavyweight).
    - **Trust** — the agent's output is untrusted text downstream; validate like any model
      output.
    - **Fallback** — agent timeout/failure → degrade (partial answer + "agent unavailable"),
      never propagate a crash.

## Related

- [AI Agents overview](index.md)
- [Concepts](concepts.md)

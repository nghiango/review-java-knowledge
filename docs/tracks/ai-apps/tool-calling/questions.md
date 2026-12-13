# Tool Calling — Interview Questions

!!! info "Discipline track (`ai-apps`)"

## Q1. Walk me through what happens when a model "calls a function."

**Basic** — [concepts](concepts.md#1-what-tool-calling-is)

??? answer "Reveal"

    The model never executes anything — it emits a *tool request* (name + args). The loop:

    1. App advertises the tool catalog (names + descriptions) with the request.
    2. Model replies with a tool request instead of an answer.
    3. **Your code** looks up the tool, validates args, executes it.
    4. The result is fed back as context; the model sees it and produces the final answer —
       or requests another tool.

    The split that matters: the model decides *when and with what args*; your code decides
    *whether it's allowed*.

## Q2. What stops a runaway model from calling a tool forever?

**Intermediate** — [concepts](concepts.md#2-the-loop-the-modules-whole-job)

??? answer "Reveal"

    A bounded loop — `maxRounds`. The model can legitimately chain calls, but it can also
    oscillate or loop forever; after N rounds you cut it off (throw or degrade). Also feed
    *errors back* rather than throwing — an unknown tool name becomes a `"error: unknown
    tool"` result the model can recover from, not a crash.

    Production adds: a total-time budget, dedup of repeated identical calls, and per-call
    timeouts — a bounded count isn't enough if each call can hang.

## Q3. Why treat tool args as untrusted input, and what does that look like in code?

**Intermediate** — [concepts](concepts.md#4-tool-args-are-untrusted-input)

??? answer "Reveal"

    The model produced the args — they're as trustworthy as a form submission from the
    internet. Concretely: validate required fields/types/ranges inside the handler; run
    tools with least privilege (a `query_db` tool on a read-only connection); and gate
    side-effecting tools (send, charge, deploy) behind confirmation or policy.

    Rule: the model proposes, code disposes — the trust boundary is the handler, not the model.

## Q4. JSON-in-prompt tool calling vs the provider's native function-calling API — trade-offs?

**Senior** — [concepts](concepts.md#3-two-transports-same-feature)

??? answer "Reveal"

    - **JSON via prompt** — model emits `{"tool","args"}` as text, you parse. Pros: works on
      any model/port, trivially mockable offline, no SDK lock-in. Cons: parse drift (model
      may emit prose around the JSON), no constrained-decoding guarantee, you own the contract.
    - **Native function calling** — SDK `tools` param / `@Tool` beans / AI Services. Pros:
      constrained decoding = structurally valid calls, arg schema enforced by the provider,
      less prompt surface. Cons: provider-specific, harder to unit-test without a real model.

    Senior answer: same loop either way — it's a transport choice. JSON-prompt for maximal
    portability/testability; native when you want the parser+schema guarantees for free.

## Q5. A tool-calling feature ran `send_email` on a request it misunderstood — design the safeguards.

**Scenario** — [concepts](concepts.md#4-tool-args-are-untrusted-input) + [production](production.md)

??? answer "Reveal"

    Layers, cheapest first:

    1. **Contract** — system prompt states tools requiring confirmation and their arg shapes.
    2. **Arg validation** — handler rejects missing/invalid recipients etc.
    3. **Policy gate** — side-effecting tools check a permission layer: is this caller allowed
       to send email? Whose address book? Rate-limited?
    4. **Human confirmation** — irreversible actions get a "proposed action → confirm" step;
       the model *proposes* `send_email`, the user *approves*.
    5. **Audit** — every call's name+args+result+who-approved logged (the module's `trace`).
    6. **Blast radius** — dry-run/draft mode: `send_email` creates a draft, not a send, until
       the feature is trusted.

    The interview line: *"I'd make the model's job to draft the action and mine to authorize
    it — autonomy scales with reversibility."*

## Related

- [Tool Calling overview](index.md)
- [Concepts](concepts.md)

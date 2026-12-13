# Tool Calling Concepts

!!! info "Discipline track (`ai-apps`)"
    Module: `tracks/ai-apps/modules/43-tool-calling` (package `lab.aiapps.toolcalling`).

## 1. What tool calling is

The model can't query your DB, call your API, or read your files — it only emits text.
**Tool calling** is the contract that closes the gap: you advertise a catalog of callable
functions; when the model needs one, it replies with a *tool request* instead of an answer;
your code executes it and feeds the result back; the model then produces the final answer.
The model decides *when* and *with what args*; your code decides *whether it's allowed*.

```mermaid
sequenceDiagram
    participant U as User
    participant S as ToolCallingService
    participant M as Model
    participant T as Tool (your code)
    U->>S: "weather in SF?"
    S->>M: system + catalog + question
    M-->>S: {"tool":"get_weather","args":{"city":"SF"}}
    S->>T: get_weather({city:"SF"})
    T-->>S: "sunny, 22C"
    S->>M: transcript + [tool result]
    M-->>S: "It's sunny and 22C in SF."
    S-->>U: final answer
```

## 2. The loop — the module's whole job

```java
--8<-- "tracks/ai-apps/modules/43-tool-calling/src/main/java/lab/aiapps/toolcalling/app/ToolCallingService.java"
```

Three properties make it production-shaped:

- **Unknown/failed tool → feed the error back**, don't crash. The model can recover or
  explain; an exception thrown at the user is a dead end.
- **Bounded loop (`maxRounds`)** — a model can request tools forever (or oscillate);
  `IllegalStateException` after N rounds is the safety valve every agent loop needs.
- **Trace** — each call's name/args/result is recorded; that's your audit log and your
  debug surface.

## 3. Two transports, same feature

| Transport | How | Trade-off |
|---|---|---|
| **JSON-via-prompt** (this module) | Model emits `{"tool":…,"args":…}` as text; you parse | Works on *any* `LlmPort` incl. mock; needs a strict contract + lenient parse |
| **Native function calling** | SDK tool APIs (Spring AI `@Tool`/`MethodToolCallback`, LangChain4j AI Services, provider `tools` param) | Provider *constrains* output to valid calls — no parse drift; but SDK-specific and harder to mock offline |

Same loop either way: advertise → model requests → execute → feed back → repeat until final.
The JSON transport keeps the lab's tests credential-free; swap to native function calling in
production where constrained decoding beats prompt discipline.

## 4. Tool args are untrusted input

The model generated the args — they are *not* validated parameters:

```java
--8<-- "tracks/ai-apps/modules/43-tool-calling/src/main/java/lab/aiapps/toolcalling/app/Tool.java"
```

- **Validate inside the handler** — treat `JsonNode args` like a request body: required
  fields, types, ranges.
- **Least privilege** — a `get_weather` tool can't delete anything; a `run_sql` tool that
  executes raw model SQL is a loaded gun (read-only connection, row limits, allowlist).
- **Side effects need confirmation** — "send email", "charge card", "deploy" should gate on
  a human confirm or a policy check, not run on the model's word.

## 5. Multi-call and parallel tools

Real flows chain calls: `search_docs` → `read_doc` → answer. The loop handles that naturally —
each round can emit another tool request. Parallel calls (the model emits several at once)
just mean executing a list instead of one. Production additions: run independent tools
concurrently, cap total tool time, and dedupe repeated identical calls.

## 6. When tool calling turns into an agent

The moment the loop's *goal* is open-ended ("fix this bug", "plan this trip") rather than
"answer this question," it's an agent — see [AI Agents](../ai-agents/index.md). The mechanics
are identical; what changes is stopping criteria, planning, and blast radius.

## Related

- [Tool Calling overview](index.md)
- [Questions](questions.md)
- [MCP](../mcp/index.md)
- [AI Agents](../ai-agents/index.md)

# Tool Calling — Exercises

!!! info "Discipline track (`ai-apps`)"

Runnable on `MockLlmAdapter.scripted(...)` — no key.

## Exercise 1 — Add a real tool

Register a `get_time` tool (args `{}`, returns `Instant.now().toString()`). Script the mock
to request it, then answer. Assert the handler ran and the timestamp was fed back.

*Target:* the full advertise → request → execute → feedback loop.

## Exercise 2 — Chain two tools

Script: `search_docs({"q":"pool"})` → result → `read_doc({"id":7})` → result → final answer.
Assert the transcript carries both results in order and both handlers ran.

*Target:* multi-round tool use.

## Exercise 3 — Malformed request

Script a reply where the model wraps the tool JSON in prose ("Sure! {"tool":…}"). Observe the
lenient parser miss it. Improve `parseCall` to find a JSON object anywhere in the reply —
then argue in a comment why you might *not* want that leniency.

*Target:* the JSON-transport's parse-drift trade-off.

## Exercise 4 — Policy gate

Add a `requiresConfirmation` flag to `Tool`; when set, the service returns a
`"pending: <name>"` result instead of executing, and only runs it when the next message
contains a confirmation token. Test both paths.

*Target:* the model proposes, code disposes.

## Related

- [Tool Calling overview](index.md)
- [Concepts](concepts.md)

# MCP — Exercises

!!! info "Discipline track (`ai-apps`)"

## Exercise 1 — Model the protocol

Write a `McpServer` record: `name`, `transport` (stdio/http enum), `tools` (list of
name+description+schema). Write the `initialize` handshake and `tools/list` response a
minimal fake would return as JSON — then parse it into `Tool` records from module 43.

*Target:* MCP discovery is just JSON-RPC → your existing tool loop.

## Exercise 2 — The trust boundary

Take a filesystem MCP server spec (`read_file(path)`, `write_file(path)` rooted at `/work`).
Write the validation that rejects `path = "../../etc/passwd"`. Then explain why that check
lives *server-side*, not in the model's prompt.

*Target:* the server enforces scope; the model only proposes.

## Exercise 3 — stdio vs HTTP

For three scenarios, pick the transport and say why: (a) a git helper for one developer's
IDE, (b) a shared company JIRA tool server, (c) a database tool for a multi-tenant SaaS
assistant. What auth does (c) need that (a) doesn't?

*Target:* transport = trust model.

## Exercise 4 — Failure injection

Your MCP client calls a server that (a) returns `isError: true`, (b) times out, (c) returns
a new tool list mid-session. For each, write what the tool-calling loop should do and a test
that proves it.

*Target:* MCP failures are external-service failures — degrade, don't crash.

## Related

- [MCP overview](index.md)
- [Concepts](concepts.md)
- [Tool Calling exercises](../tool-calling/exercises.md)

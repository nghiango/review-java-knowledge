# MCP — Tests

!!! info "Discipline track (`ai-apps`)"

No dedicated module yet — MCP's client half is the [tool-calling loop](../tool-calling/tests.md)
(module 43, fully tested). What an MCP client/server implementation should test:

## Client side

| Layer | How tested |
|---|---|
| Catalog merge | Fake `tools/list` JSON-RPC response → assert tools become `Tool` records callable through the same loop |
| Call dispatch | `tools/call` request → assert the JSON-RPC envelope + schema-shaped arguments; `isError` results feed back as error results |
| Lifecycle | Re-`tools/list` after server restart picks up added/removed tools |

## Server side

| Layer | How tested |
|---|---|
| Schema validation | Args failing `inputSchema` → protocol error, handler never invoked |
| Scope enforcement | `../../` and out-of-root paths rejected |
| Auth (HTTP) | Unauthenticated request rejected; identity proxied per-tenant |

The unit test seam: drive the client with a **canned JSON-RPC transport** (a `send(msg) →
msg` fake) — same "mock at the port boundary" discipline as `MockLlmAdapter`, no live server.

## Related

- [MCP overview](index.md)
- [Tool Calling tests](../tool-calling/tests.md)

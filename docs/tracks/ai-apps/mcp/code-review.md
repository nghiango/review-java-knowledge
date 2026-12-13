# MCP — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending — the planned broken example is an MCP client that executes any
tool name the model emits against a remote server with no schema validation, no auth, and no
timeout, and a server that trusts model-supplied paths. Review against
[concepts](concepts.md).

## What to look for

- `tools/call` args passed through without schema validation (client or server side)
- Filesystem/command tools with no root/scope enforcement
- HTTP transport without authentication
- No timeout on `tools/call` — a hung server stalls the loop
- Sampling enabled without gating (server can reach into your context)
- Third-party servers run with full ambient privileges
- Catalog cached forever — never re-listed after server changes

## Related

- [MCP overview](index.md)
- [Concepts](concepts.md)

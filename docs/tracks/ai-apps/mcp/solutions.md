# MCP — Solutions

!!! info "Discipline track (`ai-apps`)"

No broken example `SOLUTION.md` yet. The correct posture for the planned review target:

- **Validate** — `inputSchema` enforced on both sides; model args are untrusted
- **Scope** — server enforces its root/permissions; proxies *user* identity, not service creds
- **Authenticate** — OAuth + TLS on any HTTP transport; stdio is the local/trusted case
- **Bound** — timeout on `tools/call`; failures degrade like any external dependency
- **Gate** — sampling and capability grants are opt-in and auditable
- **Audit** — every call logged with server/tool/caller/latency

## Related

- [MCP overview](index.md)
- [Concepts](concepts.md)

# MCP — Production Concerns

!!! info "Discipline track (`ai-apps`)"

## Failure modes

| Failure | Cause | Mitigation |
|---|---|---|
| Server unreachable | Subprocess died / remote endpoint down | Health check at initialize; treat `tools/call` failure like any external call — timeout + degrade |
| Catalog drift | Server updated; tools changed shape | Re-`tools/list` on reconnect/version change; validate args client-side too |
| Malicious/vulnerable server | Third-party code with your privileges | Vet + pin versions; sandbox; least-privilege credentials; gate sampling |
| Scope escape | Args traverse outside allowed root/scope | Server-side path/scope validation; proxy user identity not service creds |
| Unauthenticated remote tools | stdio-shaped trust over HTTP | OAuth + TLS + per-tenant scoping on any HTTP transport |
| Slow tool stalls the loop | `tools/call` blocks | Per-call timeout; the agent loop can't wait on a hung server |
| Audit gap | Tool calls happen off the record | Log every call: server, tool, args hash, latency, isError |

## Observability

Per `tools/call`, record: server id, tool name, latency, result size, error flag. Alert on
call-failure rate per server (one bad server looks like model failure) and on arg-validation
rejections (model/contract drift).

## Related

- [MCP overview](index.md)
- [Tool Calling production](../tool-calling/production.md)

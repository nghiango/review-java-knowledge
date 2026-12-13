# MCP — Interview Questions

!!! info "Discipline track (`ai-apps`)"

## Q1. What is MCP and what problem does it solve?

**Basic** — [concepts](concepts.md#1-what-mcp-is)

??? answer "Reveal"

    An open JSON-RPC protocol standardizing how LLM apps connect to external capability
    providers. It turns the N-apps × M-tools integration problem into N+M: a tool exposed as
    an MCP *server* plugs into any MCP *client* (IDE, agent, chat app) without bespoke glue.

    The analogy to land: USB-C — a standard port for capabilities.

## Q2. Tools, resources, prompts — what's the difference, and who drives each?

**Basic** — [concepts](concepts.md#2-the-three-primitives-a-server-exposes)

??? answer "Reveal"

    - **Tools** — callable functions (model decides to invoke them)
    - **Resources** — readable data by URI (app/user picks, model reads)
    - **Prompts** — reusable templates/workflows (user/app selects)

    The axis is *who initiates*: model-driven (tools), app/user-driven (resources, prompts).
    Sampling is the odd one — the *server* asks the client's model for a completion.

## Q3. stdio vs HTTP transport for an MCP server — when each, and what's the security difference?

**Intermediate** — [concepts](concepts.md#4-transports)

??? answer "Reveal"

    - **stdio** — client spawns the server as a subprocess, JSON-RPC on stdin/stdout. Right
      for local, per-user tools (filesystem, git, local db). Trust is implicit: you launched it.
    - **Streamable HTTP** — remote server, HTTP POST + SSE. Right for shared/central tool
      servers. Trust is *not* implicit — needs real auth (OAuth 2.1 per spec), TLS, and
      per-tenant scoping.

    The trap: running a server designed for stdio's trust model over HTTP — suddenly anyone
    who can reach the port can call your tools.

## Q4. Why is an MCP server a bigger security surface than an in-process tool?

**Senior** — [concepts](concepts.md#5-security-the-part-that-bites)

??? answer "Reveal"

    - It's **third-party code with privileges** — installing a random MCP server is like
      running an unvetted binary.
    - **Confused deputy** — the server holds credentials and acts on model-produced args;
      it must proxy *user* identity and validate, not elevate.
    - **Scope escape** — a filesystem server must enforce its root; model args like `../../`
      are attack input.
    - **Sampling/prompts are injection channels** — a hostile server can inject text into
      your model's context.
    - **Lifecycle** — discovery (`tools/list`) is dynamic; a server can change its tool
      contract between runs.

    Mitigations: pin/vet servers, run them sandboxed and least-privilege, validate all args
    server-side, gate sampling, auth on HTTP.

## Q5. You want your team's internal DB-lookup tool usable by everyone's IDE agents — MCP server or shared library?

**Scenario** — [concepts](concepts.md#6-mcp-vs-direct-tool-calling-vs-sdk-native-function-calling)

??? answer "Reveal"

    MCP server. The requirement is *shareability across hosts* — a library only helps apps
    that embed your SDK; an MCP server works for any MCP-capable client.

    Design it: HTTP transport (it's shared, not local), OAuth with per-user identity so the
    query tool runs as *the caller* not a service account, `inputSchema` enforced server-side,
    read-only DB role, row/timeout limits, audit log of every `tools/call` with caller
    identity. Roll out behind a versioned endpoint.

    The senior point: MCP's win is the *ecosystem contract*, not the tool itself — you'd
    write the same `query` function either way; what you get is any client can find and call it.

## Related

- [MCP overview](index.md)
- [Concepts](concepts.md)

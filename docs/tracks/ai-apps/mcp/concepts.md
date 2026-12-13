# MCP Concepts

!!! info "Discipline track (`ai-apps`)"

## 1. What MCP is

The Model Context Protocol is an **open JSON-RPC protocol** that standardizes how an LLM
application (the *client*, usually a host like an IDE, agent, or chat app) connects to
external *servers* that expose capabilities. Before MCP, every tool integration was bespoke —
N apps × M tools. MCP makes it N+M: a server written once plugs into any client.

"USB-C for AI" is accurate: a standard port for capabilities, so tools, data sources, and
prompts ship as services rather than embedded code.

## 2. The three primitives a server exposes

| Primitive | What it is | Who drives it |
|---|---|---|
| **Tools** | Callable functions with a JSON-schema arg contract | The *model* decides to call them |
| **Resources** | Readable data (files, DB rows, URLs) addressable by URI | The *app/user* picks them, model reads |
| **Prompts** | Reusable prompt templates/workflows | The *user/app* selects them |

Plus **sampling** (server can ask the client's model for a completion — the unusual one) and
**roots** (client tells the server what filesystem/workspace it may see).

## 3. Anatomy of a connection

```mermaid
sequenceDiagram
    participant C as MCP Client (host app)
    participant S as MCP Server (tool provider)
    C->>S: initialize (protocol version, capabilities)
    S-->>C: capabilities: tools, resources, prompts
    C->>S: tools/list
    S-->>C: [{name, description, inputSchema}, ...]
    Note over C: catalog merged into model's tool list
    C->>S: tools/call {name, arguments}
    S-->>C: {content: [...], isError?}
```

Key points:

- **Capability negotiation at `initialize`** — each side declares what it supports; neither
  assumes.
- **Discovery is a query, not a config** — `tools/list`, `resources/list` return the live
  catalog; a restarted server with new tools is picked up on next list.
- **Calls are JSON-RPC** — `tools/call` with schema-validated `arguments`, content-blocks
  back (text, image, resource links), `isError` flag for tool-side failures.

## 4. Transports

| Transport | Mechanism | Use when |
|---|---|---|
| **stdio** | Client spawns the server as a subprocess; JSON-RPC over stdin/stdout | Local tools — the default for "give my assistant filesystem/git/db access" |
| **Streamable HTTP** | HTTP POST + SSE stream, remote server, auth | Shared/remote tool servers, multi-tenant hosts |

stdio is *local and trusted-ish* (you spawned it); HTTP is *remote and must be authenticated*
(OAuth 2.1 in the spec). Don't expose a stdio-shaped trust model over HTTP.

## 5. Security — the part that bites

- **A tool server is code the model can reach.** Treat `tools/call` arguments as untrusted —
  the server validates; the model just proposes.
- **Capability scoping** — a filesystem server rooted at `/work` must not resolve `../../etc`.
- **Confused-deputy risk** — the server acts with *its* credentials on the model's say-so;
  proxy user identity, don't elevate.
- **Sampling is a prompt-injection vector** — a hostile server can ask your client to send
  requests containing your context. Gate sampling.
- **Pin what you install** — an MCP server is third-party code running with your privileges.

## 6. MCP vs direct tool calling vs SDK-native function calling

| | Direct tool loop ([module 43](../tool-calling/index.md)) | MCP |
|---|---|---|
| Tools live | In your process | In a separate server/process |
| Contract | Your prompt/SDK convention | Standard protocol + schemas |
| Shareability | Yours alone | Any MCP client can use it |
| Ops | None | A server lifecycle to manage |

**Rule:** own tools stay in-process (fast, simple); tools you want to *share* across apps or
*reuse from the ecosystem* go through MCP.

## Related

- [MCP overview](index.md)
- [Questions](questions.md)
- [Tool Calling](../tool-calling/index.md)
- [AI Agents](../ai-agents/index.md)

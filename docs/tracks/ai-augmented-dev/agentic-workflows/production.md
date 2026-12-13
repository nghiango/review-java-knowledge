# Agentic Workflows — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

| Risk | Cause | Mitigation |
|---|---|---|
| Runaway agent | No turn/cost bound on exec | Sandboxed scope; bounded task; monitor `--json` turn count |
| Credential exposure | Agent in CI with broad env | Minimal env; read-only where possible; see [agent-security](../agent-security-secrets/index.md) |
| Auto-merged wrongness | Human gate removed "for speed" | Agent proposes, human merges — always |
| Trace loss | No `--json` capture; can't audit | Archive event stream as a build artifact |
| State corruption | Agents sharing a working tree | Worktrees; disjoint ownership |

## Related

- [Agentic Workflows overview](index.md)
- [Supervising Autonomy](../supervising-autonomy/index.md)

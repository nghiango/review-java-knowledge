# Agent Security & Secrets — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

| Threat | Vector | Control |
|---|---|---|
| Secret exfiltration | Broad env + open network egress | Minimal env; cut egress; `read-only`/`workspace-write` |
| Prompt injection | Malicious repo file / log / web content | Untrusted content delimited as data; sandbox bounds impact |
| Destructive commands | `--danger-full-access` + autonomy | Tight sandbox; approvals; worktrees |
| Backdoor in merged code | Injected instruction writes a "fix" | Diff + `--json` review; human merge gate |
| Secrets committed | Agent (or human) commits `.env`/keys | Pre-commit hook; never in context |
| Data residency | Code/logs pasted to third-party tool | Know where it goes; redact |

## Related

- [Agent Security & Secrets overview](index.md)
- [Concepts](concepts.md)

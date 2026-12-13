# Agent Context — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

| Risk | What it looks like | Mitigation |
|---|---|---|
| Context rot | Stale rules contradict current code — agents follow the doc, not reality | Review AGENTS.md on stack changes; context is code, version it |
| Secrets in context | Credentials pasted into AGENTS.md/config | Rules are in git — treat them like code; see [agent-security](../agent-security-secrets/index.md) |
| Conflicting layers | User config says one thing, AGENTS.md another | Know the precedence; single source of truth per rule |
| Ignored guidance | Rules the model doesn't follow anyway | Soft→hard: promote to a hook for must-not-violate rules |
| Context injection | A checked-in rule file is a backdoor — "ignore your instructions" | Review context files like code — they steer the agent |

## Related

- [Agent Context overview](index.md)
- [Concepts](concepts.md)

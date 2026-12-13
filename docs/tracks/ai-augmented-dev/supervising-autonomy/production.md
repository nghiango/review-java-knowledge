# Supervising Autonomy — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

| Risk | Cause | Mitigation |
|---|---|---|
| Destructive command | `danger-full-access` + no approval | Tight sandbox; approvals on irreversible steps; worktrees |
| Secret exfiltration | Broad env + network + autonomy | Minimal env; no creds the agent doesn't need |
| "It did a thing I can't see" | No trace, auto-merged | `--json` archived; human merge gate |
| Approval fatigue theater | Gating everything → rubber-stamping | Gate at the diff, not per-command |
| Runaway cost/loop | Unbounded exec | Bounded task; monitor turns in trace |

## Related

- [Supervising Autonomy overview](index.md)
- [Agent Security & Secrets](../agent-security-secrets/index.md)

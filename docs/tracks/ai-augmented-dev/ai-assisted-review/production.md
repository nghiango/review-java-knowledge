# AI-Assisted Review — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

| Failure | Cause | Mitigation |
|---|---|---|
| Bot ignored | Noise → team tunes it out | Tune to high-precision categories; advisory not blocking |
| Bot-as-approval | "LGTM from bot" treated as review | Human still owns merge; bot is a first pass |
| Acting on false findings | Flag taken as fact | Verify each finding; dismiss + tune |
| Sensitive code to third-party bot | Review bot on proprietary code | Check where the review runs / data residency |

## Related

- [AI-Assisted Review overview](index.md)
- [Agent Security & Secrets](../agent-security-secrets/index.md)

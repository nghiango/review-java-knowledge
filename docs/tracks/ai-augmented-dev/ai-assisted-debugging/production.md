# AI-Assisted Debugging — Production Concerns

!!! info "Discipline track (`ai-augmented-dev`)"

| Failure | Cause | Mitigation |
|---|---|---|
| Symptom-suppression merges | Fix-spraying instead of root cause | Require mechanism + repro + regression test |
| Secret/PII in pasted logs | Traces pasted to an external tool | Redact before pasting; keep logs delimited as data |
| Wrong-fix confidence | Agent's plausible explanation accepted | Test the causal claim, don't just believe it |
| Debugging prod via agent writes | Agent applies "fix" to live system | Debugging is read-only until the cause is proven |

## Related

- [AI-Assisted Debugging overview](index.md)
- [Agent Security & Secrets](../agent-security-secrets/index.md)

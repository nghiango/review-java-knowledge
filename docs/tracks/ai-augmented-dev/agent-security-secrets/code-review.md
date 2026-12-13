# Agent Security & Secrets — Code Review

!!! info "Discipline track (`ai-augmented-dev`)"

The artifact under review is the **agent run environment + config**.

## Checklist

- Is the sandbox the tightest that works — and is egress limited?
- Is the env minimal — only the creds the task needs?
- Are secrets absent from all context (AGENTS.md, rules, prompts, logs)?
- Is untrusted content (cloned repos, logs, web) treated as data, not instructions?
- Is there a human gate on merges/commits — and a `--json` trace to audit?

## Related

- [Agent Security & Secrets overview](index.md)
- [Concepts](concepts.md)

# AI Agents — Solutions

!!! info "Discipline track (`ai-apps`)"

No broken example `SOLUTION.md` yet. The reference posture:

- **Bounded loop** — max iterations + token/time budget + stuck detection (module 43's
  `maxRounds` is the kernel)
- **Allowlisted tools** — registry dispatch only; irreversible tools gate on confirmation
- **Sandboxed effects** — scope the blast radius (Codex's `-s` is the model to copy)
- **Full trace** — every think/act/observe logged; the trace is the audit
- **Testable** — loop driven by `MockLlmAdapter` scripts; subprocess agents behind an
  `AgentRunner` fake

## Related

- [AI Agents overview](index.md)
- [Concepts](concepts.md)

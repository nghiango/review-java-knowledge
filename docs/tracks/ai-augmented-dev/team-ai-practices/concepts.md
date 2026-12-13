# Team AI Practices — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

Individual AI skill is a multiplier; *shared* AI practice is a compounding one. The difference
between "one person is fast with Claude" and "the team is fast" is whether the steering and
norms are shared artifacts instead of private habits.

## 1. The shared steering layer

The context that steers agents should be **team-owned, versioned, reviewed** — this is
[agent-context](../agent-context/index.md) at team scale:

- **`AGENTS.md` in the repo** — one file every agent + every teammate reads; conventions
  written once, applied by everyone.
- **Shared rules/skills** — `.devin/skills/`, `.agents/skills/` — the team's *procedures*
  (how to write a broken example, the module checklist) encoded once.
- **Shared config** — sandbox defaults, approval norms, which tools are sanctioned.

## 2. The prompt library

Good prompts are **reusable assets** — the "generate a lab-style test," "write the SOLUTION.md
issue table," "make a broken example of X" prompts get refined once and reused. A curated
`prompts/` dir or wiki:

- Versioned like code; reviewed like code.
- Captures the *team's* conventions, not a generic prompt.
- Onboards new members faster — the prompt *is* documentation of how we do the task.

## 3. Norms for agent-produced work

The practices that keep a mixed human/agent codebase coherent:

- **Same review bar** — agent PRs get the same scrutiny as human PRs; no "the AI wrote it" pass
  (see [reviewing-ai-code](../reviewing-ai-code/index.md)).
- **Disclose provenance** — know which work came from an agent; it affects how you review.
- **Verification mandatory** — a run command that proves it, not "looks right."
- **Conventions over defaults** — flag generated code that drifts from codebase patterns.

## 4. Shared measurement

[measuring-effectiveness](../measuring-effectiveness/index.md) at team scale: a shared
task-class × net-gain picture answers "what should *we* delegate" — and prevents the
individual-optimism trap where everyone *feels* faster while rework accumulates.

## 5. The rollout failure mode

Adopting AI tools by **announcing "use them more"** fails — no shared steering, no norms, no
measurement; each person reinvents prompts and the codebase fills with unreviewed generic-pattern
code. The adoption is *of the shared practices*, not the tool licenses.

## Related

- [Team AI Practices overview](index.md)
- [Questions](questions.md)
- [Agent Context](../agent-context/index.md)

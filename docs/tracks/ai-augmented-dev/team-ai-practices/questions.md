# Team AI Practices — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. What's the difference between individual AI skill and a *team* AI practice?

**Basic** — [concepts](concepts.md#1-the-shared-steering-layer)

??? answer "Reveal"

    Individual skill is a personal multiplier; team practice is a shared one. The difference
    is whether the **steering is shared artifacts** — AGENTS.md, shared rules/skills, a prompt
    library, review norms — or private habits each person reinvents. A team practice means
    conventions written once apply to every agent session and every member.

## Q2. What should live in a team's shared prompt library?

**Intermediate** — [concepts](concepts.md#2-the-prompt-library)

??? answer "Reveal"

    The **recurring, refined prompts** — the task specs that took iteration to get right:
    "generate a lab-style test," "write a broken example with these 9 issues," "the module
    checklist." Each is versioned, reviewed, encodes the *team's* conventions. It's also
    onboarding material — the prompt documents how the team does that task.

## Q3. How do you keep code quality consistent when some PRs are human and some are agent-authored?

**Intermediate** — [concepts](concepts.md#3-norms-for-agent-produced-work)

??? answer "Reveal"

    **Same bar, different checks**: agent PRs get identical review scrutiny — plus the
    AI-specific ones (scope-creep, hallucinated API, convention drift, tests that can't fail).
    Norms: disclose provenance, mandatory verification (a run command), flag convention drift.
    The mistake is a "the AI wrote it, probably fine" pass — that's where quality erodes.

## Q4. "We'll just buy licenses and let everyone figure it out" — why does this AI-adoption plan fail?

**Senior** — [concepts](concepts.md#5-the-rollout-failure-mode)

??? answer "Reveal"

    It gives people *tools*, not a *practice* — so each reinvents prompts privately, agents
    get un-steered (no AGENTS.md → generic code), review norms are absent → slop accumulates,
    and there's no measurement so no one knows it's failing. Adoption is of the **shared
    layer**: AGENTS.md + prompt library + review norms + measurement. The license is the easy
    part; the practice is the work.

## Q5. Design the AI-adoption rollout for a 20-person Java team.

**Scenario** — [concepts](concepts.md) whole

??? answer "Reveal"

    1. **Steering first** — AGENTS.md + shared rules/skills for your conventions *before*
       broad rollout, so agents produce codebase-shaped code from day one.
    2. **Prompt library seeded** — the common tasks' prompts, refined and shared.
    3. **Norms** — same review bar, provenance disclosure, mandatory verification.
    4. **Measurement** — shared task-class × net-gain picture; adjust what gets delegated.
    5. **A champion pattern** — one person's refined workflow becomes the shared practice, not
       20 private ones.

    Rollout = spreading the *shared practices*, not distributing accounts.

## Related

- [Team AI Practices overview](index.md)
- [Concepts](concepts.md)

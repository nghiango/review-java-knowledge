# AI-Assisted Review — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. What does a review bot actually catch vs what still needs a human?

**Basic** — [concepts](concepts.md#1-what-machine-review-is-good-for)

??? answer "Reveal"

    **Bot:** the systematic, tireless first pass — obvious bugs, null/empty edge cases, API
    misuse, style/convention drift, missing tests, the same bar on every PR.

    **Human:** intent ("does this solve the right problem?"), design fit, correctness under
    domain knowledge, and triaging the bot's *false positives*. The bot filters; the human
    judges — `bot → human`, never `bot → merge`.

## Q2. A review bot is noisy and the team has started ignoring it. Fix it.

**Intermediate** — [concepts](concepts.md#4-tuning-signal-to-noise)

??? answer "Reveal"

    Noise kills bots — once ignored, it reviews nothing. Fix:

    - **Restrict to actionable categories** — cut the style-bikeshed it can't win.
    - **Ground it in your conventions** — a review config/AGENTS.md reduces false "violations."
    - **Track precision** — accepted-vs-dismissed findings; tune toward high signal.
    - **Make it advisory** — comments, not a hard gate; a blocking noisy bot gets disabled.

    Goal: a bot whose findings are *mostly* worth reading.

## Q3. The bot flagged a "bug" that's actually intentional. What do you do?

**Intermediate** — [concepts](concepts.md#5-the-trust-asymmetry)

??? answer "Reveal"

    Treat the flag as a *hypothesis*, not a finding — verify it, and if it's a false positive,
    dismiss it (and note the pattern; repeated false flags on the same idiom → tighten the
    bot's config or add the convention to context so it stops flagging it). Never act on a
    machine finding you haven't confirmed — it can be confidently wrong.

## Q4. Should `codex review` block merges, or comment?

**Senior** — [concepts](concepts.md#3-codex-review-review-bots-in-practice)

??? answer "Reveal"

    **Comment, not block** — for two reasons:

    1. It has false positives; a blocking bot with a false rate becomes a gate people route
       around or disable.
    2. Blocking conflates *advisory* with *authoritative* — the merge decision needs the
       human's design/intent judgment anyway.

    Use it as a mandatory **first pass** that informs the human review; the human owns the
    merge. A bot can be a required *step* without being a required *approval*.

## Q5. Your team wants the bot to "do the review so humans don't have to." Push back.

**Senior** — [concepts](concepts.md) whole

??? answer "Reveal"

    That's confusing a filter for a verdict. A review bot:

    - **Can't judge intent/design** — whether the change solves the right problem or fits the
      codebase's direction.
    - **Has false positives AND false negatives** — "LGTM from the bot" proves nothing; missed
      domain bugs are invisible to it.
    - **Optimizes for what it can check** — it will pass subtly-wrong code and flag harmless
      idioms.

    The honest framing: the bot *changes* the human's review (frees them from the mechanical
      pass so they focus on design) — it doesn't *replace* it. "Humans don't have to review"
    is how you get a codebase reviewed by nobody who understands it.

## Related

- [AI-Assisted Review overview](index.md)
- [Concepts](concepts.md)

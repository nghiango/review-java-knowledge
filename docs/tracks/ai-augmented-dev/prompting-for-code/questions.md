# Prompting for Code — Interview Questions

!!! info "Discipline track (`ai-augmented-dev`)"

## Q1. "The AI keeps generating code that doesn't fit our codebase" — what's wrong with your prompts?

**Basic** — [concepts](concepts.md#1-anatomy-of-a-good-coding-prompt)

??? answer "Reveal"

    Almost always missing *constraints + pointers*, not model quality. Fix by adding:
    - the conventions to follow ("constructor injection, no Lombok, Java 21, lab style"),
    - a pointer to a file/pattern to imitate,
    - the invariant the code must preserve.

    A generic prompt gets generic code. The model can't see your conventions — you have to
    put them in the spec (or in [agent context](../agent-context/index.md), where they live
    permanently).

## Q2. When do you correct in-session vs restart with a new prompt?

**Intermediate** — [concepts](concepts.md#4-iterating-vs-starting-over)

??? answer "Reveal"

    **Correct in-session** for close-but-wrong output: one concrete correction is cheaper
    than a re-prompt. **Restart** when the *approach* is wrong — you can't polish a bad
    foundation, and context now contains the wrong path, which biases the next attempt.

    Signal you should restart: you're on your second "no, not like that" — the prompt
    under-specified; rewrite it with the missing constraint instead of arguing.

## Q3. Is it better to paste lots of context or let the agent search?

**Intermediate** — [concepts](concepts.md#2-context-what-the-agent-knows-vs-doesnt)

??? answer "Reveal"

    Depends on the tool. Repo-aware agents (Codex, Devin) grep and read — give *pointers*,
    not pastes; let them gather. Paste-based assistants: give the relevant excerpt + the
    signatures of what it calls, not the whole file.

    Over-contexting is a real failure: irrelevant code dilutes attention and the model
    anchors on it. The discipline is *minimal sufficient* context plus a named invariant.

## Q4. What single change to your prompts improves output quality the most?

**Intermediate** — [concepts](concepts.md#3-constraints-are-the-highest-leverage-lever)

??? answer "Reveal"

    Naming **what not to do** — constraints. "Add caching using the existing RedisTemplate,
    no new deps, don't change the public signature" removes whole failure classes. Followed
    closely by **verification**: "run X, expect Y" makes the agent check its own work instead
    of handing you unverified code.

    Roughly: goal gets you *a* result; constraints + verification get you the *right* one.

## Q5. A colleague says "prompting is just trial and error, no skill." Make the counter-argument.

**Senior** — [concepts](concepts.md) whole

??? answer "Reveal"

    Prompting *is* a skill — it's spec-writing for a colleague with zero context:

    - There's a **structure** (goal / constraints / pointers / verification), not guesswork.
    - It has **reusable artifacts** — a refined prompt is a team asset, like a snippet.
    - It's **debuggable** — bad output maps to a missing constraint or pointer; you fix the
      spec, not luck.
    - The expertise transferred: knowing *which* constraints matter IS knowing the codebase
      and the failure modes — that's senior knowledge made explicit.

    Trial-and-error prompting is what prompting looks like *before* you treat it as spec
    writing.

## Related

- [Prompting for Code overview](index.md)
- [Concepts](concepts.md)

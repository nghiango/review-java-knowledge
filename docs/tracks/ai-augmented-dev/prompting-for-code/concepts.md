# Prompting for Code — Concepts

!!! info "Discipline track (`ai-augmented-dev`)"

Prompting a coding agent is not "describe what you want" — it's **writing a task spec for a
competent colleague who can't see your screen, doesn't know your codebase, and will do
literally what you asked**. Most bad output is a spec problem, not a model problem.

## 1. Anatomy of a good coding prompt

```mermaid
flowchart TD
    G["GOAL — the outcome, not the implementation<br/>'make order export idempotent'"]
    C["CONSTRAINTS — the contract<br/>'no new deps · constructor injection · match lab style'"]
    P["POINTERS — where to look<br/>'see OrderExportService, OrderRepository, test patterns in X'"]
    V["VERIFICATION — how to know it's right<br/>'run :modules:13: build · add a test for the retry case'"]
    G --> C --> P --> V
```

- **Goal** — say *what outcome* you want, not the exact code. "Add pagination" invites a
  guess at the API; "list endpoints must be paginated, default 50" is unambiguous.
- **Constraints** — the non-negotiables: no new dependencies, match existing conventions,
  "don't change the public signature", Java 21, no Lombok. Whatever you'd say in review.
- **Pointers** — name the file/class/test to imitate. Agents search, but a pointer is cheaper
  and more reliable than hoping they find the right pattern ("use `lab.redis` package style,
  see `MockLlmAdapter`").
- **Verification** — tell it how to check its own work: build command, test command, expected
  behavior. A prompt without a check produces code you'll have to check yourself.

## 2. Context: what the agent knows vs doesn't

A coding agent starts cold. Close the gap deliberately:

- **Repo-aware agent (Codex/Devin/etc.):** it can grep/read — point it at the right files and
  let it gather. Don't paste the whole file; name it.
- **Paste-based assistant:** give the *relevant* excerpt + its neighbors' signatures, not the
  whole file or the whole class. Over-pasting dilutes attention and drags in irrelevant code.
- **Always state the invariant** the code must preserve ("the cache key must include the
  tenant id") — agents can't infer your intent.

## 3. Constraints are the highest-leverage lever

The single biggest quality delta: prompts that name *what not to do*.

| Weak | Strong |
|---|---|
| "add caching" | "add caching using the existing `RedisTemplate` — no new dependencies" |
| "fix the test" | "fix the assertion; don't weaken it to make it pass" |
| "refactor this" | "extract the retry logic to a method; keep behavior identical; public API unchanged" |

Every constraint is a failure mode removed. Review your own prompt like you'd review a diff.

## 4. Iterating vs starting over

- **Iterate** when the output is *close but wrong* — one concrete correction ("the retry
  should be bounded, max 2") beats re-prompting from scratch.
- **Start over** when the *approach* is wrong — don't polish a bad foundation; a fresh
  session on a clearer prompt beats arguing with a wrong implementation.
- **Iterate the prompt, not the session** — if you'd have to say "no, not like that" twice,
  the prompt under-specified; rewrite it with the missing constraint.

## 5. Prompts are reusable artifacts

A good prompt belongs in your team's shared material ([team-ai-practices](../team-ai-practices/index.md)):
the "generate a test for X in lab style," "write the SOLUTION.md issue table," "make a broken
example of Y" prompts get refined once and reused — a shared prompt library is a real
productivity artifact.

## 6. Anti-patterns

- **The novel** — three paragraphs of background, one line of task. Lead with the goal.
- **The gist** — "improve this" with no criteria — you get plausible-looking churn.
- **Implicit context** — assuming it knows your conventions ("obviously use the port").
- **No verification** — "write code" without "and here's how to prove it."
- **Arguing with a bad approach** — iterate the *prompt*, don't fight the session.

## Related

- [Prompting for Code overview](index.md)
- [Questions](questions.md)
- [Agent Context](../agent-context/index.md) — persistent steering vs per-prompt

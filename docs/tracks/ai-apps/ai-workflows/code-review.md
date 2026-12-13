# AI Workflows — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending — the planned broken example is a three-step chain with no gates
(step 2 blindly embeds step 1's raw text), an unbounded eval loop, and parallel branches on
the request thread with no timeout. Review it against [concepts](concepts.md).

## What to look for

- Step outputs fed forward without validation — errors compound silently
- Unbounded retry/eval loops (cost bomb)
- Parallel calls on request threads / unbounded fan-out
- One giant try/catch around the whole pipeline — can't tell which step failed
- The whole pipeline retried when one step flakes
- No per-step logging — a wrong final answer is undebuggable
- Agent-shaped autonomy where the path was enumerable (workflow would suffice)

## Related

- [AI Workflows overview](index.md)
- [Concepts](concepts.md)

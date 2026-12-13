# Prompting for Code — "Tests"

!!! info "Discipline track (`ai-augmented-dev`)"

There's no unit test for a prompt — but prompts are **evaluable**. The discipline:

## What "testing a prompt" means

| Check | How |
|---|---|
| Output matches contract | The verification step in the prompt — build/test command actually runs |
| Prompt is portable | Run it on a *fresh* session/agent — does it still work without your session's context? |
| Constraint coverage | After a failure, identify which missing constraint caused it — the fix is a prompt edit |
| Regression | Keep the prompt; re-run when the model/tool updates — prompt+model is the versioned pair |

## The transferable test instinct

The same `calls()`-log trick from [ai-apps](../../ai-apps/llm-integration/tests.md) applies in
spirit: assert on **what the agent was told** (the prompt/context), not just its output.
When output disappoints, inspect the prompt before blaming the model.

## Related

- [Prompting for Code overview](index.md)
- [Measuring Effectiveness](../measuring-effectiveness/index.md)

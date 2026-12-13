# AI Agents — Code Review

!!! info "Discipline track (`ai-apps`)"

Review exercises pending — the planned broken example is an agent loop that dispatches any
tool by reflection, has no iteration cap, no sandbox around side effects, and no trace —
plus a `ProcessBuilder("codex","exec","--dangerously-bypass-approvals-and-sandbox",...)` call
with no timeout. Review it against [concepts](concepts.md).

## What to look for

- Unbounded loop — no iteration cap / token budget / stuck detection
- Any-tool dispatch (reflection, eval) — the allowlist is the safety boundary
- Irreversible actions without a human gate
- No sandbox on side-effecting tools
- No trace — can't answer "what did it do"
- Subprocess agent calls with no timeout or no `-s` scope
- Goal that can't be checked — no definition of "done"
- Using an agent where a [workflow](../ai-workflows/index.md) would do

## Related

- [AI Agents overview](index.md)
- [Concepts](concepts.md)

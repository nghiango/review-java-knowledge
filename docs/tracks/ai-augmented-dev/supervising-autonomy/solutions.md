# Supervising Autonomy — Solutions

!!! info "Discipline track (`ai-augmented-dev`)"

No broken example. The reference decision table:

| Task | Sandbox | Human gate |
|---|---|---|
| Explore / answer | `read-only` | none |
| Code change | `workspace-write` + `--worktree` | diff review before merge |
| Shared/prod/credentials | out of scope for autonomy | human-with-assist |

The rule that generalizes: **sandbox tracks the reversible blast radius; the gate sits at the
diff, not the keystroke.**

## Related

- [Supervising Autonomy overview](index.md)
- [Concepts](concepts.md)

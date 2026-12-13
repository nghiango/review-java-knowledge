# Agentic Workflows — Solutions

!!! info "Discipline track (`ai-augmented-dev`)"

Reference shape — a supervised exec:

```bash
codex exec \
  --worktree \
  -s workspace-write \
  --json \
  "TASK: ... | Context: <files> | Constraints: ... | Verify: <command>" \
  2>&1 | tee run.jsonl
```

Then: `grep` the JSONL for the commands it ran, review the worktree diff, merge on green.

This track's page-sets were produced under exactly this shape: independent units, each gated
by `mkdocs build --strict`, human-reviewed at the join.

## Related

- [Agentic Workflows overview](index.md)
- [Concepts](concepts.md)

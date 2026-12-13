# Tool Calling — Production Concerns

!!! info "Discipline track (`ai-apps`)"

## Failure modes

| Failure | Cause | Mitigation |
|---|---|---|
| Infinite tool loop | Model oscillates between calls | `maxRounds` bound + total-time budget + repeated-call dedup |
| Unauthorized side effect | Model proposes, code executes blindly | Arg validation + permission check + human confirm for irreversible tools |
| Malformed tool request | Model emits prose around the JSON | Lenient parse (leading `{`); feed "unparseable" back as an error result |
| Tool hangs | Handler blocks on a slow API | Per-tool timeout; a hung tool shouldn't hang the loop |
| Arg injection | Args carry a payload (SQL, path, command) | Validate + parameterize — never interpolate args into SQL/shell |
| Audit gap | No record of what the model did | Trace every call: name, args, result, caller, approver |
| Stale catalog | Tools added/removed but prompt cached | Generate the catalog from the registry at request time |

## Observability

Log per round: tool name, args hash/size, result size, latency, error. Alert on: loop-bound
hits (model couldn't converge), unknown-tool rate (prompt/catalog drift), and error-result
rate per tool (a flaky tool looks like model failure).

## Related

- [Tool Calling overview](index.md)
- [AI Agents production](../ai-agents/index.md)

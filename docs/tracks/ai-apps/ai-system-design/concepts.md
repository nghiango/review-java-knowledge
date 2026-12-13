# AI System Design Concepts

!!! info "Discipline track (`ai-apps`)"

## 1. The design framework — six questions, in order

Every LLM feature is designed by answering these; each maps to a topic:

```mermaid
flowchart TD
    Q1["1. What decision/output does the user need?"] --> Q2["2. What knowledge does the model lack? → retrieval/RAG"]
    Q2 --> Q3["3. What actions should it take? → tools/agents"]
    Q3 --> Q4["4. How is the path controlled? → workflow vs agent"]
    Q4 --> Q5["5. How do you know it works? → evals/validation"]
    Q5 --> Q6["6. What does it cost & how does it fail? → prod concerns"]
```

1. **Output contract** — what exactly is produced, for whom, and what does "good" mean?
   (Prompt engineering territory.)
2. **Knowledge gap** — does it need your data? → retrieval/RAG + context engineering. No →
   just prompting.
3. **Action surface** — read-only or does it *do* things? → tool calling, MCP.
4. **Control flow** — enumerable path (workflow) or open-ended (agent)? Default workflow.
5. **Verifiability** — is there a programmatic check? an eval set? who reviews output?
6. **Production shape** — cost/latency/security/observability from the start, not after.

## 2. The architecture skeleton everything shares

```mermaid
flowchart LR
    UI["client"] --> API["API layer<br/>(auth, quota, validation)"]
    API --> OR["orchestration<br/>(workflow/agent)"]
    OR --> R["retrieval<br/>(embedding + store)"]
    OR --> T["tools<br/>(registry, MCP)"]
    OR --> L["LLM port → adapter → provider"]
    OR --> OBS["observability<br/>(tokens, versions, outcomes)"]
    R --> V["vector store"]
```

The ports sit between orchestration and providers — the track's hexagonal shape *is* the
reference architecture.

## 3. Worked example — "internal docs Q&A bot"

| Question | Answer | Topic |
|---|---|---|
| Output? | Cited answer or "don't know" | prompt-engineering |
| Knowledge? | Internal docs → RAG, chunk by section, hybrid search | rag, embeddings |
| Actions? | Read-only — no tools needed | — |
| Control? | Fixed: retrieve → ground → generate → cite-check | ai-workflows |
| Verify? | Retrieval-recall eval + citation gate + abstention rate | production-ai |
| Prod? | Context budget, streaming, per-tenant quota, trace | production-ai |

## 4. Worked example — "incident triage assistant"

| Question | Answer | Topic |
|---|---|---|
| Output? | Diagnosis + evidence + recommended action | prompt-engineering |
| Knowledge? | Metrics/logs/deploys/runbooks — *live* data via tools, not static RAG | tool-calling |
| Actions? | Read-only queries; remediation is a **proposal**, human-approved | ai-agents |
| Control? | Open-ended exploration → bounded agent loop | ai-agents |
| Verify? | Trace = audit; goal-check; "escalate to human" stop | ai-agents |
| Prod? | Iteration/token caps, least-privilege read tools, full event log | production-ai |

The contrast is the lesson: same components, different control-flow + autonomy answers.

## 5. Decisions that bite if skipped

- **Workflow vs agent chosen lazily** — "make it an agent" for an enumerable path buys
  nondeterminism and cost for nothing.
- **No abstention path** — a system that can't say "I don't know" hallucinates confidently.
- **Citations/verification as an afterthought** — they're the trust contract, not polish.
- **Provider coupling** — one vendor's SDK types everywhere; a port makes swap a config.
- **Ops deferred** — no usage recording, no evals, no budgets → the first incident is
  undebuggable and the first invoice is a surprise.

## Related

- [AI System Design overview](index.md)
- [Questions](questions.md)
- [Production AI](../production-ai/index.md)

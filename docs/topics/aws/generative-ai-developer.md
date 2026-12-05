# AWS Generative AI Developer – Professional (AIP-C01)

Practice building and operating a production GenAI application. Start with the failure
modes and create an evaluation dataset before optimizing prompts or choosing a larger model.
Use the official guide for the current domain tasks and services. [AWS exam guide](https://docs.aws.amazon.com/aws-certification/latest/ai-professional-01/ai-professional-01.html)

| Scored domain | Weight | Implementation focus |
|---|---:|---|
| Foundation model integration, data, and compliance | 31% | Select models, prepare data, design retrieval, and version prompts. |
| Implementation and integration | 26% | Use model APIs, application integration, agents, and deployment patterns. |
| Safety, security, and governance | 20% | Enforce authorization, data controls, and input and output protections. |
| Operational efficiency and optimization | 12% | Control latency, throughput, cost, and resource use. |
| Testing, validation, and troubleshooting | 11% | Evaluate each stage, detect regressions, and diagnose failures. |

## 1. Build the ingestion and retrieval path

Use a document support assistant as the running example. Start with source ownership and
tenant access rules. Version source documents, parse and chunk them, attach tenant and
document metadata, embed chunks, and index them in a supported vector store. Plan updates
and deletion, including stale indexes and downstream caches. Compare Bedrock Knowledge
Bases with a custom pipeline backed by a supported store such as OpenSearch or Aurora
PostgreSQL with pgvector where the service integration and access model meet requirements.

At query time, apply access constraints before exposing retrieved content to the model.
Compare vector similarity, keyword or hybrid retrieval, and reranking with representative
questions. Pick chunk size and overlap from retrieval evidence. Version the embedding
model and plan re-indexing if it changes. Validate output with citations to authorized
evidence and abstain when evidence is insufficient.

```mermaid
flowchart LR
    Docs["Approved source documents"] --> Prep["Parse, chunk, tag, embed"]
    Prep --> Store["Search and vector index"]
    User["Authenticated user"] --> API["Request API and tenant policy"]
    API --> Search["Authorized retrieval and reranking"]
    Store --> Search
    Search --> Model["Bedrock model with versioned prompt"]
    Model --> Check["Validate output, citations, and safety"]
    Check --> Result["Return answer or escalate"]
```

## 2. Integrate model APIs and tools

Use Bedrock Converse where supported for message-based inference. Choose synchronous
response, streaming, or asynchronous jobs based on latency and workload shape. Configure
timeouts and bounded retries, and cap context and output length. Treat partial streams
and failed tool calls as observable outcomes. For specialized deployment requirements,
compare Bedrock-managed access with supported SageMaker AI endpoint options.

Agents and function calling can route a question to a tool, such as looking up an order.
Validate tool arguments against a schema, authorize the tool using the caller's identity,
and bound both steps and runtime. Keep credentials on the trusted server. Confirm consequential
writes with the user, use idempotency keys, and log action outcomes. Compare an agent with a
deterministic workflow such as Step Functions when the process has fixed steps.

## 3. Enforce security and governance at each boundary

- Use scoped IAM roles, approved models and destinations, encryption, and retention rules.
  Check tenant isolation in document access, retrieval, tool calls, sessions, and caches.
- Treat user input and retrieved documents as untrusted. Separate instructions and data,
  evaluate prompt injection, and validate or filter generated outputs. Use Bedrock Guardrails
  for supported checks. Access control for underlying data and tools belongs in the application
  and its dependencies.
- Use evaluation and approval gates for model and prompt releases. Track model, prompt,
  data, policy, and evaluation versions. Ensure logs can support investigation without
  opening unnecessary access to raw prompts or sensitive output.

## 4. Keep quality, latency, and cost visible

Measure retrieval latency, time to first token, total response time, input and output
tokens, throttling, error rate, and cost per successful task. Reduce unnecessary
context before switching models. Compare smaller models for routine tasks, supported
caching for repeated inputs with correct tenant scoping, and batch inference for
noninteractive work. Compare on-demand and supported reserved or provisioned options
against measured traffic and availability requirements.

If users see slow answers, correlate request IDs across retrieval, inference, and tools.
Track each component separately, including rate limits and retries. Route fallback models
only after comparing quality, safety behavior, and permitted deployment scope.

## 5. Validate and diagnose the production path

Build a representative evaluation set with answerable and unanswerable questions, rare
permissions, stale documents, and adversarial input. Score retrieval separately from answer
grounding, correctness, safety, and latency. Use human review for high-impact judgments
and calibrate automated judges against human examples. Compare candidate releases offline,
then consider a canary with explicit rollback criteria.

**Worked incident.** After a document refresh, citation quality falls from 92% to 71%.
Sample failed requests and ask whether the correct document is present in retrieval results.
If it is absent, inspect parsing, ACL metadata, index freshness, and ranking changes. If it
is present, inspect context truncation, prompt assembly, and citation validation. Measure
the same evaluation set after the fix.

### Sandbox exercise

1. Index a small synthetic corpus with two tenants and one outdated policy. Record the expected documents and permitted answers before testing.
2. Run ten questions through a retrieval and model path. Include a denied cross-tenant query and one unsupported question. Capture retrieved IDs, application result, and latency without saving sensitive text.
3. Change one retrieval setting and compare groundedness, refusal behavior, latency, and token use. Check how the system behaves when a document is deleted or a model call is throttled.
4. Remove test resources and verify cleanup. Use billing controls because inference, storage, and vector search can incur charges.

## Design each production boundary

| Decision | Start with | Evidence before shipping |
|---|---|---|
| Model and inference mode | Compare output quality, supported modalities and APIs, latency, context, and permitted Regions. | Same evaluation inputs across candidates. Record token use, failure rate, latency percentiles, and quality. |
| Retrieval versus tuning | Retrieve facts that change. Evaluate prompting and tuning for stable behavioral requirements. | Retrieval recall on labeled document IDs, groundedness on resulting answers, and output schema compliance. |
| Synchronous, streaming, or batch | Use synchronous for bounded request work, streaming for interactive output, and batch for suitable offline workloads. | Time to first token, end-to-end time, disconnect handling, retries, and the ability to reconcile final output. |
| Tools versus deterministic orchestration | Put business invariants in deterministic services. Allow bounded model-driven selection where the input varies. | Repeated calls and failures preserve state. Tool inputs are validated and permissions derive from the caller. |
| Performance budget | Reduce redundant retrieval and context, then evaluate supported prompt caching or batching. | Compare quality, latency, and cost per successful task. Keep cache contents and reuse within the correct access boundary. |

**Worked retrieval diagnosis.** On 100 answerable queries, the gold document appears in
the top five for 83. Of those 83, 72 answers cite and follow the right evidence. Retrieval
recall@5 is **83%** and grounded answer rate conditional on a retrieval hit is **72/83 ≈ 87%**.
The joint success rate is **72%**. Inspect the 17 retrieval misses separately from the
11 generation or citation failures. Improving one stage can leave the other unchanged.

**Worked tool failure.** A model asks to cancel order 42. The server authorizes the order
against the caller, validates the requested operation, and records confirmation before
calling the orders API. If the downstream write succeeds but the response is lost, retry
with the same operation key and resolve the outcome. Never assume a missing tool response
means the business operation failed.

### Follow an incident from symptom to measurement

| Symptom | First split | Next evidence |
|---|---|---|
| Higher time to first token | Retrieval time versus model queue/prefill | Record context size, throttles, retry delay, and model latency. |
| Valid HTTP responses but worse answers | Retrieval miss versus generation failure | Compare retrieved IDs, metadata filters, prompt version, and citation checks. |
| Tenant A receives Tenant B text | Retrieval or cache authorization versus later formatting | Inspect identity-to-filter mapping and cache tenancy. Reproduce with synthetic data and deny cross-tenant access at the data boundary. |
| A model or API version changes | Output contract regression versus infrastructure regression | Compare parsed schema, citations, safety, latency, and throughput under the same fixtures. |

AWS supports prompt caching for eligible models. Use shared prefixes only where permitted
and verify model and API support. Distinguish a model-side input cache from an
application answer cache, which can also return stale or unauthorized content when keyed incorrectly.
[Bedrock prompt caching](https://docs.aws.amazon.com/bedrock/latest/userguide/prompt-caching.html) ·
[AWS evaluation and troubleshooting domain](https://docs.aws.amazon.com/aws-certification/latest/ai-professional-01/ai-professional-01-domain5.html)

## Exam-style cases

??? question "1. Data and model integration — updated documents are missing from answers"
    New policy content is in source storage, but the top retrieval results still cite old
    versions. What do you check first?

    A. Increase temperature. B. Verify ingest completion, active index, document versions, and metadata filters. C. Increase provisioned throughput. D. Retrain the model.

    **B.** A retrieval failure is upstream of model generation. Throughput and sampling
    will not refresh stale indexed records.

??? question "2. Application integration — a write tool times out"
    The action might already have succeeded. Which two changes help prevent duplicates?
    Choose two.

    A. Send a stable action idempotency key. B. Resolve status before retrying an unknown result.
    C. Give each attempt a new action key. D. Ask a different model to guess whether it worked.

    **A and B.** Preserve the operation identity and verify the authoritative state. A new
    key can create a separate write. A model cannot infer the outcome reliably.

??? question "3. Safety — a malicious indexed document requests a privileged action"
    What boundary prevents execution even if the model follows the document?

    A. Higher similarity threshold. B. Server-side schema, identity, and tool authorization checks.
    C. A longer prompt. D. Reducing the batch size.

    **B.** Treat retrieved text as data and verify authorization at tool execution.
    Thresholds and prompt changes may affect behavior but cannot authorize a write safely.

??? question "4. Optimization — most input tokens repeat"
    An interactive workload sends the same long approved instructions, plus a short per-user
    request. Where supported, which approach targets repeated prefill work?

    A. Cache the stable prompt prefix. B. Increase output token limits.
    C. Cache personalized answers under a shared key. D. Raise retrieval top-k.

    **A.** Eligible prompt caching can reduce repeated input processing. Shared response
    caches can expose user-specific data. Larger outputs or retrieval sets generally add work.

??? question "5. Testing — average groundedness improved but rollout may be unsafe"
    The candidate has better mean quality but leaks data in a small cross-tenant test set.
    What is the release decision?

    A. Ship because the average improved. B. Disable the permission tests.
    C. Block release, isolate the failure, and rerun the authorization regression tests after fixing.
    D. Send only these users to a larger model.

    **C.** Authorization is a release gate. Aggregate quality cannot offset a data breach.
    Test the access path and caches as well as the final answer.


??? question "6. Production trade-off — choose a safe latency mitigation"
    Retrieval takes 100 ms and met its quality target. Time to first token rises after
    a model rollout. Input tokens doubled because the app now includes a long repeated
    policy prefix. A smaller model meets latency targets, but fails refusal tests. What
    should you try before changing models?

    **Measure and reduce the repeated context.** Verify the latency split with matched input
    sizes, trim unnecessary context, and test supported caching for the stable prefix within
    the correct isolation boundary. Keep the refusal requirement as a release gate. Rerun
    the same safety and quality cases, then compare latency and cost per successful task.

## Related

- [AWS AI Practitioner foundations](ai-practitioner.md)
- [AWS AI business strategy](ai-business-strategist.md)
- [AWS data ingestion and governance](data-engineering.md)
- [AWS Generative AI Lens](https://docs.aws.amazon.com/wellarchitected/latest/generative-ai-lens/generative-ai-lens.html)

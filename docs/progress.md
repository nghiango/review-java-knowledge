# Progress

`⬜` Not started · `🟨` In progress · `✅` Complete · `—` Not applicable

## Documentation follow-up

Concept pages now receive a default search boost of 2 through `scripts/search_boost.py`,
registered as a MkDocs hook. This covers current and future `concepts.md` pages in topics and
tracks while preserving explicit page-level overrides. Strict MkDocs build passed; generated
search-index checks confirmed 1,595 boosted entries across 65 concept pages and no boost on
7,905 other entries. Hook checks covered track pages, overrides, and existing search metadata.
Java builds were not run for this search-only change. Existing informational docs notices remain.

Added observability Q36 (Intermediate), a predict-the-log interaction showing missing MDC on a
fresh worker, stale job IDs on a reused worker, and submit-time propagation with guaranteed
cleanup. Its dedicated Logback example compiles on JDK 21 via
`:modules:22-observability:compileExamples`; executing the main produced all four documented
log lines, including the post-cleanup empty job ID. Strict MkDocs build also passed (existing
informational notices remain). Full baseline, Docker, and track verification were not run for
this focused addition.

Added Spring Security intermediate interaction Q36 on request identity across async boundaries:
ThreadLocal context loss, deliberately contaminated pool reuse, explicit delegating propagation,
principal-argument trade-offs, inheritable-context hazards, and the custom TaskDecorator pattern.
The dedicated Java 21 example compiled via `:modules:11-spring-security:compileExamples` and its
main printed the documented null / previous-admin / alice / null outcomes. Full repository,
integration, and track verification were not run for this focused addition.

Added focused concurrency Q39–Q45: basic atomic check-then-act; intermediate ThreadLocal
internals/retention, async context propagation, parallel-stream workload fit, and concurrent-map
comparison; plus a symptom-first tenant-isolation scenario. Existing CAS, map-invariant,
ThreadLocal/ScopedValue, async-loss, and observability MDC answers are cross-linked rather than
replaced. Added two compact concept sections and extended the coverage map to 24 headings.
All seven dedicated JDK-only examples compile on JDK 21 and were executed with output matching
their result comments. Verification was scoped to `:modules:03-concurrency:compileExamples`
and these example mains; no full build, integration tests, or strict docs build was run.

Expanded Core Java streams with bounded versus unbounded stateful operations, sequential-state
costs, incremental emission versus full buffering, infinite-stream termination traps, stage-order
trade-offs, and ordered-parallel buffering caveats. Clarified that not every stateful stage is a
full barrier. This is concept documentation, not new executable-example or question coverage.

Added eight user-supplied scenario questions across distributed data patterns (2), distributed
systems (2), resilience, Kafka, REST API, and observability. Each collapsed answer contains
`TODO: Answer pending.` for later authoring; these are pending prompts, not completed answer
or executable-example coverage. Existing scenario snippet includes surface the additions in the
global question pages.

Expanded concurrency interview coverage with a 22-heading before/current matrix and eight
focused Q&As (Q31–Q38), each with a dedicated executable example: coordination failure lifecycles,
queue admission, future failure/deadline policy, AQS conditions, liveness/fairness, virtual-thread
admission, per-key metrics consistency, and monitor contracts. Clarified related answers on JMM,
CAS/hardware, future composition, preview API scope, and true versus false sharing. Existing global
question snippets include the additions automatically; study checklist updated. Verified JDK 21
example compilation and execution of all eight new classes, module unit-test task, broken-example
compilation, and strict MkDocs build. Integration-test task has no sources. Existing older-demo
formatting blockers listed below remain; full-repository and track verification were not run.
Examples assert API outcomes, not scheduler fairness, preview API execution, hardware layout,
or benchmark speedups.

Expanded concurrency exercises from two to eleven with a 22-heading current-coverage matrix.
Moved the pasted SPSC buffer and token-bucket answers into compiled source, validated their
contracts, and added 29 fast reference tests for ordering/refill, publication/process isolation,
locks/ABA, coordination, executor queues, futures, virtual-thread cancellation/context cleanup,
and ForkJoin decomposition. Reused existing stock, metrics, transfer, and dashboard solutions.
Exercises distinguish behavioral tests from liveness/hardware/pinning diagnosis and Java 21
preview-API migration design; no preview flags or dependencies were added. Verified all 37
module unit tests (29 new), example and broken-example compilation, clean formatter output scoped
to the eight new Java files, and strict MkDocs build. The integration-test task has no sources.
Full module build remains blocked by pre-existing formatting violations in BlockingQueueDemo,
BoundedConcurrencyDemo, CarrierPinningDemo, CoordinationDemo, and HappensBeforeDemo; those files
are unchanged. Full-repository/track verification and actual preview-API/pinning/performance
experiments were not run. Existing unrelated docs anchor notices remain.

Expanded the JVM question matrix with ten intermediate Q&As (Q31–Q40) and dedicated
Java examples: stack frames/overflow, Code Cache, JIT/AOT deployment choices and startup
alternatives, five-collector selection, reference strengths/Cleaner, safe diagnostics,
tri-color marking/barriers, promotion, compressed oops, and specification versus HotSpot.
All 34 mapped concept headings now have interview-level question coverage. Examples clearly
distinguish deterministic models/API assertions from JVM observations and unexecuted native-image
experiments. The global JVM question page includes the additions through its existing snippets;
checklist links are updated. Corrected related concept claims about native-image compilation,
reference processing, G1 humongous reclamation, compressed-reference thresholds, and static-field
storage. Verified JDK 21 example/broken-example compilation, module unit-test task, execution of
all ten additions, clean formatter output scoped to new examples, and strict MkDocs build.
The module integration-test task has no sources. Full module build hits pre-existing formatting
violations in MemoryLeaksDemo.java; that file is unchanged. Full-repository and track verification
were not run; existing unrelated docs anchor notices remain.

Added an explicit current-status column to the Core Java concept-to-question matrix,
preserving the historical audit. All 143 mapped headings now show Covered at the matrix's
interview-level scope; the summary distinguishes question coverage from personal study progress.

Registered two docs-first AI discipline tracks — `ai-apps` (12 topics: LLM integration
through AI system design, for Java developers building AI-powered software) and
`ai-engineering` (11 topics: ML/DL through AI system design & business applications, for
the AI SWE/architect path) — with track skeletons, curriculum entries, registry rows,
nav, and per-topic index stubs. Content and Java examples pending a stack decision.

Started `ai-apps` content: `llm-integration` is now a real Gradle track
(`tracks/ai-apps/` included build with its own build-logic, catalog pinning
Spring AI 1.1.2 + LangChain4j 1.23.0, and test-support) plus module
`40-llm-integration` — a hexagonal `LlmPort` with Spring AI, LangChain4j, and
scripted mock adapters, property-driven selection (`lab.ai.provider`, default
`mock`), and unit tests proving the port contract and adapter wiring with no
API keys or network. Full docs page set for the topic (concepts with
port/adapters diagram + SDK comparison + reliability guidance, 5 Q&As, tests,
production, exercises) and expanded nav.

Filled the second `ai-apps` topic — `prompt-engineering` — as a docs page set
grounded in the `40-llm-integration` module: prompt anatomy (system/context/
user layers), technique table (role+contract, delimiters, few-shot, structured
output, CoT, decomposition), structured-output pipeline diagram, prompts-as-code
discipline, and prompt-injection mitigations; 5 Q&As (basic→scenario), tests
(assert the constructed prompt via the mock `calls()` log), production concerns,
and 4 exercises runnable against the mock adapter. Nav updated.

Filled the third `ai-apps` topic — `context-engineering`: context-budget diagram
and lost-in-the-middle guidance, source trust levels, the four strategies
(selection/compression/memory/isolation), memory shapes (window/summary/hybrid),
token accounting, and failure modes; 5 Q&As incl. a support-bot design scenario;
tests framed around asserting assembled context via the mock `calls()` log.
Nav updated.

Filled the fourth `ai-apps` topic — `embeddings` — with a runnable module
`41-embeddings`: `EmbeddingPort` (embed/embedAll), Spring AI, LangChain4j, and a
deterministic word-hash mock adapter that preserves ranking semantics (shared
words → higher cosine), `Similarity.cosine` domain math, a `SemanticSearch`
domain service, property-driven selection, and unit tests proving ranking and
adapter wiring. Full docs page set (cosine geometry, batching, chunking,
vector-store rules, model-version invalidation scenario). Nav updated.

Filled the fifth `ai-apps` topic — `rag` — with module `42-rag`, the capstone of
the hexagonal pattern: `RagService` composes `EmbeddingPort`/`SemanticSearch`
(module 41) with `LlmPort` (module 40) — retrieve top-K, ground via delimited
numbered sources + only-from-context contract, generate at temperature 0, return
`Answer(content, sources)`. Tests run the full pipeline on both mock adapters.
Docs page set: pipeline diagram, the five real failure stages, tuning knobs in
leverage order, eval/observability guidance; 5 Q&As incl. a docs-assistant
design scenario. Nav updated.

Filled the eighth `ai-apps` topic — `ai-workflows` (docs-first): the
workflow-vs-agent line (who controls the loop), the five patterns with Mermaid
diagrams (chaining, routing, parallelization, orchestrator-workers,
evaluator-optimizer), design rules (code owns control flow, gates, per-step
retry, programmatic evaluators, bounded loops), and a support-ticket design
scenario; tests framed as scripted-mock integration tests asserting call
sequences. Nav updated.

Filled the ninth `ai-apps` topic — `ai-agents` (docs-first, using Codex CLI as
the concrete running example): observe-think-act loop, autonomy spectrum mapped
to Codex's `-s` sandbox flags, planning/memory/stop conditions, guardrails, and
a `ProcessBuilder` recipe for driving `codex exec --json` from Java with
timeouts and structured output. 5 Q&As incl. a Java→Codex delegation scenario.
Nav updated.

Added the first ai-apps broken example (drafted via `codex exec`, then reviewed
and wired in): `40-llm-integration/broken-examples/naive-chat-client/` — a
plausible junior-dev service with 9 issues (hardcoded+logged API key, SDK
`ChatClient` in domain code, field injection, duplicated prompt, unbounded
`while(true)` retry, no timeouts, broad catch, per-call client construction),
REVIEW.md + SOLUTION.md, correct `RefactoredAssistantService` under
`src/main/java/.../naive` with tests, catalogue entries in
security/resilience/reliability/maintainability/performance, and the
code-review/solutions pages updated from "planned" to the real target.
`compileBrokenExamples` + module build pass.

Registered a third docs-first discipline track — `ai-augmented-dev` — for the
*developer-workflow* angle the user flagged (distinct from `ai-apps`'s
build-AI-features focus): 12 topics covering prompting for code, task
decomposition/delegation, agent context (AGENTS.md/rules/skills), agentic
workflows, supervising autonomy, reviewing/testing AI-generated code,
AI-assisted debugging & review, agent security & secrets, measuring
effectiveness, and team practices. Skeleton + registry/curriculum/nav wired.

Filled all 12 `ai-augmented-dev` topics with the standard 8-page set. Content
grounds in real Codex CLI behavior (`codex exec -s read-only|workspace-write|
danger-full-access`, `--json` event traces, `--worktree` isolation, `codex
resume`, `codex review`) rather than generic AI prose: prompting-for-code (goal/
constraints/pointers/verification prompt anatomy), task-decomposition (the
verifiable/reversible delegation matrix + parallel-safe units), agent-context
(rules vs skills vs hooks — guidance vs enforcement), agentic-workflows
(headless exec, worktrees, parallel fan-out, CI), supervising-autonomy (sandbox
levels, approval granularity, blast-radius-driven gating), reviewing-ai-code
(AI-specific failure distribution: confident systemic wrongness, scope creep,
hallucinated API, tests that can't fail), testing-ai-code (impl↔test collusion,
test-first, fails-when-wrong), ai-assisted-debugging (agents do legwork, humans
do causal reasoning; fix-spray trap), ai-assisted-review (machine first-pass
filter, human owns verdict), agent-security-secrets (threat model: untrusted
input × capabilities × side effects; injection via repo content; egress),
measuring-effectiveness (net throughput per task class, not vanity metrics), and
team-ai-practices (shared AGENTS.md/skills/prompt library/norms/measurement).
Nav expanded to full 8-page-per-topic shape.

Completed the `ai-apps` track: all 12 topics now have full page sets. Final
three — `ai-design-patterns` (names the recurring structures the modules show:
Model Port, Mock-as-Contract, Tool Registry, Grounded Prompt, Bounded Loop,
Pipeline/Gate, Evaluator-Optimizer, Agent facade), `production-ai` (cost/
latency/evals/versioning/security/observability + go-live checklist), and
`ai-system-design` (capstone: six-question framework + two worked examples —
docs Q&A vs incident triage — showing where each prior topic plugs in). Nav
updated for all three.

Filled the sixth `ai-apps` topic — `tool-calling` — with module
`43-tool-calling`: `Tool` records (name/description/handler) and a
`ToolCallingService` loop on `LlmPort` where the model's tool request is a JSON
reply — unknown tools feed errors back instead of crashing, `maxRounds` bounds
runaway loops, `trace` audits every call. Tests drive the whole loop on scripted
`MockLlmAdapter` replies. Docs cover the JSON-vs-native-function-calling
transport trade-off and args-as-untrusted-input. Nav updated.

Filled the seventh `ai-apps` topic — `mcp` — docs-first (a real client needs a
live server): protocol anatomy (tools/resources/prompts, initialize → tools/list
→ tools/call), stdio vs HTTP transports and their trust models, the
confused-deputy / sampling / scope-escape security surface, and MCP vs direct
tool-calling guidance; 5 Q&As incl. an internal-tool-server design scenario.
Nav updated.

Added a Mermaid sequence diagram to each of the 11 Redis use-case examples in
`topics/redis/concepts.md`, showing the application flow and interactions with Redis,
PostgreSQL, other replicas, and external actors (webhooks, driver apps, dashboards).

Expanded the Redis Lua guide with a source-backed Spring Data Redis lease example, a
local CLI walkthrough, and corrected guidance on Lua types, serializers, cluster keys,
script errors, and retries.

Promoted the Lua basics subsection into a dedicated Redis Lua Scripting reference page
(execute wiring, KEYS/ARGV contract, return-type mapping, EVALSHA caching, atomicity
boundaries, Lua vs WATCH decision matrix, anti-patterns), with a pointer left in concepts
and the page added to nav.


Added a "Lua basics for Java developers" subsection covering the execute -> EVAL wiring,
KEYS vs ARGV rules (counts independent; keys for slot checking), List-vs-varargs mistakes,
return-type mapping and the Lua-false-nil gotcha.


Annotated all four Lua scripts in RedisUseCases with -- comments explaining the
KEYS[n]/ARGV[n] mapping (execute keys/args wiring) and the per-line intent, so the
embedded snippets teach the Java-to-Lua parameter contract. Updated all line-range
snippet includes after the shift.


Added a "Reading the four Lua scripts" walkthrough to the Redis check-then-act section —
line-by-line explanations of CART (capacity-guarded insert + TTL renewal), INCREMENT
(first-use TTL), RELEASE (compare-and-delete), and SCORE (write + expiry inseparable), plus
the KEYS-in-Lua anti-pattern and Lua mechanics (redis.call, KEYS/ARGV, return values). Also
annotated the sliding-window rate limiter script on the Redis exercises page.


Added a slow-Redis-operations review exercise (KEYS scan, per-key round trips, synchronous
DEL, SMEMBERS on large sets, KEYS inside Lua) with the `SessionOps` correct implementation
(SCAN, MGET batches, UNLINK, SSCAN streaming, pipelined ZADD), five performance-catalogue
entries, and three real-Redis integration tests proving the fixes.


Added a Redis Performance Engineering section (throughput/RTT amortization, encodings and
memory overhead, slow-command hazards, hot-key strategies, tail-latency causes with INFO
evidence) plus three Q&As (Q31 pipelining benchmark, Q32 OBJECT ENCODING demo, Q33 INFO/SLOWLOG
triage) with dedicated compilable examples. Cleaned duplicate snippet markers left in the
split questions pages. Curriculum cover line updated.


Split the combined Caching/Redis topic into two modules and two docs topics:
`13-caching` (package `lab.caching`) keeps cache patterns, Spring Cache, failure modes,
dual-write, and six review exercises; new `31-redis` (package `lab.redis`) takes data
structures, 11 use cases, check-then-act lease review exercise, internals, and Redis-native
questions (15 of 30 Qs + 1 practice item). Split `docs/topics/` pages, `docs/questions/`,
nav, issue catalogue links, and curriculum rows. Verified both module builds, all
integration tests, broken-example/example compilation, and `mkdocs build --strict`.

Fixed the distributed-data dual-write Mermaid diagram by quoting the edge label containing
kafkaTemplate.send() parentheses. Reproduced the syntax failure with Mermaid 11.4.1 before
the change and confirmed all five diagrams on the concepts page parse afterward.

Added a Redis check-then-act section with a forced two-worker ordering and Broken/Correct
Spring source tabs. Added a clean refresh-lease review target, annotated solution, three
categorized issue explanations and catalogue entries; reused the existing conditional-SET
and compare-and-delete implementation. Extended real-Redis tests with the acquisition race,
separate-expiry gap, and eight concurrent fixed claims (12 use-case integration tests total).
The lease explanation distinguishes command atomicity from task lifetime, failover, rollback,
and external database invariants. Verified module unit tests, example/broken-example
compilation, all 12 use-case integration tests, clean/annotated source parity, rendered code
tabs and links, and strict docs build. The previously recorded legacy formatting blocker
and full-suite verification limits remain unchanged.

Added a Redis use-case guide covering caching, sessions/carts, rate limiting, deduplication,
leases, leaderboards, counters/analytics, presence, Pub/Sub, Streams, and geospatial lookup.
Each entry defines the use case, gives a concrete application example, explains Redis's fit,
and identifies failure modes or alternatives. Included a selection table and memory-policy
isolation caveat. Each of the 11 entries now embeds compiled Spring source: existing cache/Streams
implementations plus a RedisUseCases service and shared Spring wiring for the remaining cases.
Added nine real-Redis integration tests for carts, shared rate limits, receipt caching, owner-checked
leases, rankings, counters, presence, Pub/Sub delivery, and geospatial lookup. The temporary-cart
example is not a custom login-session implementation; receipt caching relies on authoritative
database idempotency rather than claiming exactly-once business effects. Verified module unit
tests, example/broken-example compilation, all nine new Testcontainers integration tests,
format checks scoped to the three new Java files, source ranges/links, and strict docs build.
The unscoped module build remains blocked by existing formatting violations in older question
examples and LocalWriteBehindPrices; those files were left unchanged. Full-repository and
pre-existing Redis integration suites were not run in this follow-up.

Explained resource ownership (who closes) and deterministic cleanup (when closure happens)
in the Core Java cleanup question. Corrected the blanket rejection of finally: explicit
cleanup there can be deterministic, while final only restricts reassignment. Added a
comparison table and an interview-ready summary without changing the question anchor.

Expanded sequenced-collection concepts with the Java 21 interface contracts, encounter order,
a bidirectional reverse-view walkthrough, map end placement, snapshots, optional operations,
and concurrency/empty-collection caveats. Corrected the interview answer's claim that
Collections.reverse allocates a copy and linked it to the precise concept section. The
existing executable example now asserts live-view mutations, snapshot independence, and
unmodifiable-view behavior.

Expanded the pattern-switch interview answer with an explicit cast failure demonstration,
record-pattern binding, and a step-by-step sealed-hierarchy exhaustiveness exercise. The
example asserts runtime results for each branch, guards, and null input. Clarified that
missing switch-expression coverage is a compile error, while a default fallback can hide
missing dedicated handling of a new subtype.

Clarified comparator consistency with equality in Core Java concepts and its interview answer.
Replaced the unrelated concurrent-map snippet with a dedicated executable product example showing
sorted-set duplicate rejection and membership, sorted-map replacement, an equality-consistent
tie-breaker, and list sorting without deduplication. Extended the coverage map to this clarification.
Simplified the answer to lead with TreeSet keeping only one tied product, contrasted with list
sorting retaining both, while retaining the TreeMap key-replacement caveat.

Core Java question rendering fix: wrapped Java generic types in inline code to prevent
`ArrayList<Object>` and similar prose from creating unclosed HTML elements inside reveals.
Preserved existing question anchors and checked both the topic and global question pages
for raw generic tags and section/question headings nested under reveal containers.

Core Java follow-up audited 142 substantive concept headings and published their primary
question mappings in the existing question page. Added 30 focused Q&As (22 intermediate,
6 senior, 2 scenario) and dedicated executable examples for the previously partial or missing
mechanisms. This is interview-level coverage, not a claim to exhaust every Java API or to
repair legacy Practice Q&A formatting. Updated checklist links; global question snippets
include the new level-based entries automatically. Verified the JDK 21 module build/unit
checks, example and broken-example compilation, and execution of all 30 additions. Final
format checking was scoped to the new examples to leave unrelated legacy formatting untouched.
Strict MkDocs build, all matrix/answer links, and level reveal counts pass. Full-repository
and Docker integration verification were not run; existing unrelated anchor notices remain.

Core Java concept coverage expanded with 12 dedicated interview Q&As and executable examples:
runtime tooling, pass-by-value, static dispatch, local inference, cleanup boundaries, bridge
methods, wildcards, access order, Optional fallback evaluation, stream ownership, interruption,
and DST scheduling. Added within existing level snippets so the global Java question page
includes them automatically; updated the study checklist. Verified the scoped module build,
unit tests, example and broken-example compilation on JDK 21; executed all 12 new examples.
Strict MkDocs build and all new concept anchors pass. Full-repository and Docker integration
verification were not run for this question expansion.

Caching concepts review corrected read-through consistency claims, Redis Cluster slot and
pipeline constraints, L1 invalidation ownership, hash encoding terminology, Spring key
generation, and Redis command complexity/I/O threading qualifications. Consolidated overlapping
pattern diagrams while retaining explicit read/write flows and deployment examples.

Kubernetes supplementary concepts expanded from a quick start into a backend-focused guide:
reconciliation/lifecycle, Service/DNS/gateway paths, rollout and termination boundaries, placement,
JVM resource failures, configuration/secret rotation, RBAC/Pod security/NetworkPolicy, persistent
storage, HPA/dependency budgets, Helm/Kustomize/GitOps, incident diagnosis, and sandbox exercises.
Added source-backed ConfigMap, runtime-hardening patch, HPA/PDB, NetworkPolicy, and Kustomization
examples alongside the existing orders manifest; expanded the interview checklist. Local
`kubectl kustomize modules/24-docker/examples/kubernetes` renders the baseline/configuration/patch
composition successfully; whitespace checks are clean. Optional scaling and network policy were
reviewed but not cluster-tested or server-schema-validated. No manifests were applied and no
cluster behavior is claimed as measured. Strict docs build remains blocked by missing `mkdocs`.

AWS DEA-C01 guide expanded with Glue/Spark execution and tuning, bookmark/replay and CDC
correctness, streaming checkpoints/partial failures, Athena layout, Iceberg maintenance,
Redshift loading/tuning, pipeline publication/recovery, analytical correctness, and layered
IAM/S3/KMS/Lake Formation diagnosis. Added eight original multiple-choice scenarios with
alternative-choice explanations, six sandbox lab extensions with expected outcomes, a study
route, and readiness checks. Labs are proposed exercises, not executed AWS deployments or
benchmarks. Navigation already includes the guide. Whitespace and document structure were
checked; `python3 -m mkdocs build --strict` remains blocked by missing `mkdocs`. No Java or
infrastructure files changed for this expansion.

Spring MVC front-controller chart now includes interceptor callbacks, argument resolvers,
request/response message conversion, and return-value handling, with a matching REST request trace.
Rendering remains unverified.

Spring Boot concepts expanded with entry-point/scanning behavior, profiles and config imports,
startup diagnostics, probe semantics, local infrastructure integration, and Boot 3.5 corrections.
Spring Core concepts expanded with bean registration/selection, lifecycle extension points, AOP
advice, event delivery boundaries, conditions/Environment, and circular-dependency corrections.
Spring Transactions isolation now includes separate two-transaction timelines for all four levels,
PostgreSQL-specific outcomes, and write-skew/retry explanations. All seven propagation behaviors
include caller-present/absent examples, selection guidance, and suspension/savepoint trade-offs.
Added source-backed JDBC propagation methods for all seven modes and a two-connection isolation
harness for all four levels. Targeted example compilation and module unit-test task succeeded;
PostgreSQL scenario execution remains unverified and strict docs verification is blocked by missing
MkDocs.
Transaction annotation/proxy boundaries now have source-backed examples for self-invocation,
manual construction, private/final methods, and startup callbacks. Six focused Spring-context tests
passed using a probe transaction manager; they verify interception, not database commit/rollback.
Each propagation mode now places its source snippet, demonstrated call, Mermaid sequence flow, and
expected row outcomes together, plus a seven-mode result comparison. Mermaid rendering unverified.
Isolation section rewritten PostgreSQL-first: actual per-level behavior, MVCC/snapshot/`40001`
rules, and five two-connection scenarios (dirty read, reread, phantom, lost update with atomic fix,
write skew with retry). `PostgresIsolationIntegrationTest` (15 cases, `postgres:17-alpine`) passes
and backs every documented outcome; module `check`, `integrationTest`, and `compileBrokenExamples`
pass. Strict docs build still blocked by missing MkDocs.
`@TransactionalEventListener` section now shows what triggers it (published events, not SQL) with
a source-backed `transactionalevents` service/listener covering no-event, commit, rollback,
multiple events, and no-transaction fallback; `TransactionalEventListenerIntegrationTest` (5 cases,
PostgreSQL) passes.
Mermaid parse fix: removed unquoted `;` (Mermaid's statement separator) from sequence messages,
notes, and state-transition labels across 10 pages; a scan finds no remaining unquoted `;` inside
Mermaid blocks. Rendering itself still unverified locally.
JPA fetch plans, N+1, and pagination now have source-backed examples (lazy traversal, fetch join,
`@EntityGraph`, batch fetching, DTO projection, row-limit trap, fail-on-in-memory-pagination,
two-step ID pagination) with SQL statement counts measured by `FetchPlanIntegrationTest`
(8 cases, PostgreSQL, Hibernate statistics). Module 08 `check`, `integrationTest`, and
`compileBrokenExamples` pass.
Open EntityManager in View expanded with a request-lifecycle diagram, true/false decision table,
migration guidance, and `OpenInViewIntegrationTest` (7 cases, real
`OpenEntityManagerInViewInterceptor`, PostgreSQL, Hikari): lazy loading after the service,
connection held until request end, controller changes flushed by a later transaction (including
entities loaded read-only), and the DTO fix.
Relationship ownership and DTO boundaries now have source-backed examples verified by
`RelationshipAndDtoIntegrationTest` (8 cases, PostgreSQL): inverse-only/owning-only/helper writes,
inverse-only removal, JSON recursion on entities vs DTO, leaked `passwordHash`, and mass-assignment
binding; added `Author.removeBook`. Module 08 `check`, `integrationTest` (23 cases), and
`compileBrokenExamples` pass.
Optimistic/pessimistic locking now has a `locking` package (`InventoryItem` with `@Version`,
`InventoryService`, `OptimisticRetryingReserver`) and `LockingIntegrationTest` (8 cases,
PostgreSQL, real concurrent threads): stale-version failure, contention with and without retry,
lock waiting observed via `pg_stat_activity`, `NOWAIT`, no overselling, atomic update, and the stale
persistence-context trap. Stable across 6 consecutive runs; module 08 `integrationTest` now 31 cases.
Auditing, bulk operations, and large batches now have source-backed examples (`auditing` and
`batching` packages) verified by `AuditingBulkBatchIntegrationTest` (8 cases, PostgreSQL): insert and
update audit values with a controllable clock/auditor, bulk updates bypassing auditing, stale vs
flushed-and-cleared persistence context, chunked flush/clear import (0 managed, 8–9 statements for
200 rows), and IDENTITY disabling batching (200 statements). Added `spring-aspects` (Spring
Framework version, required by `@EnableJpaAuditing`) to the catalog and module 08, as approved.
Module 08 `check`, `integrationTest` (39 cases), and `compileBrokenExamples` pass.
Multiple data sources added as Spring Transactions section 9 (canonical), with pointers from Spring
Boot, JPA (new section 12), and the routing/`ChainedTransactionManager` questions. New
`multidatasource` and `readwriterouting` packages; `MultipleDataSourcesIntegrationTest` (7 cases,
three real PostgreSQL databases): unqualified vs qualified `@Transactional`, nested independent
commits, a failed second commit via a deferred constraint, compensation, routing ignored without
`LazyConnectionDataSourceProxy`, routing with it, and replica staleness. Q16 example now uses the
real routing decision. Module 07 `check`, `integrationTest` (27 cases), and `compileBrokenExamples`
pass.
Dynamic data sources (database-per-tenant) added as Spring Transactions section 10, with pointers
from architecture §11, JPA §12, and the architecture Q25 question (whose snippet was also missing
its code fence). New `multitenancy` package (`TenantContext`, `TenantDataSourceRegistry`,
`TenantRoutingDataSource`, `MultiTenancyConfiguration`, `TenantNoteService`);
`MultiTenantDataSourceIntegrationTest` (9 cases, tenant databases created and registered at
runtime): physical isolation, runtime onboarding, offboarding closes connections, failed migration
not registered, missing/unknown tenant fail closed, context restored after exceptions, no tenant
switch inside a transaction, executor propagation. Stable across 4 runs; module 07 `check`,
`integrationTest` (36 cases), and `compileBrokenExamples` pass.
JPA "Fix 3: batch fetching" now shows four Spring/Hibernate ways with measured statement counts:
global `default_batch_fetch_size` (Boot property + Spring factory bean, 11 → 3), `@BatchSize` on a
collection (3), `@BatchSize` on an entity class for lazy to-one proxies (3), and
`@Fetch(FetchMode.SUBSELECT)` (2). New `batchfetch` package (catalog entities, Spring Data
repositories, `CatalogReportService`) and `BatchFetchingIntegrationTest` (3 cases, PostgreSQL).
Module 08 `check`, `integrationTest` (42 cases), and `compileBrokenExamples` pass.
Locking section now shows every strategy as Spring Data JPA (primary tab) and `EntityManager`
tabs: `InventoryItemRepository` (`@Lock`, lock-timeout `@QueryHints`, `@Modifying` update),
`SpringDataInventoryService`, Resilience4j retry (`ResilientInventoryReserver`, added
`resilience4j-retry` from the catalog), client-version (`ETag`/`If-Match`) check, and
`InventoryConflictAdvice` mapping lock failures to 409 `ProblemDetail`.
`SpringDataLockingIntegrationTest` (7 cases, PostgreSQL) is stable across 5 runs; module 08 `check`,
`integrationTest` (49 cases), and `compileBrokenExamples` pass.
Auditing now explains `AuditingEntityListener` (callbacks, `AuditingHandler`, why `spring-aspects`
is required, consequences) and "set up once, opt in per entity": `Auditable` `@MappedSuperclass`
with `Invoice`/`Comment` subclasses, plus `NoteWithoutListener` showing silent nulls. Two new cases
in `AuditingBulkBatchIntegrationTest` (now 10); module 08 `integrationTest` (51 cases) passes.
Bulk operations: two more measured cases. Changing a stale entity after a bulk update silently
writes the old `status` back (archive undone, no error); after `clearAutomatically` the stale
reference is detached, so the bulk change survives and the unreloaded rename is lost.
`AuditingBulkBatchIntegrationTest` now 12 cases; module 08 `check`, `integrationTest` (53 cases),
and `compileBrokenExamples` pass.
Spring Transactions concepts expanded with proxy/default boundaries, propagation outcomes,
isolation scenarios, read-only/timeouts, async/template boundaries, event durability, and corrected
propagation/completion diagrams. Strict documentation verification remains pending in this environment
until MkDocs is available.
Spring Security concepts expanded with chain selection/defaults, sessions and OAuth2/OIDC,
JWT lifecycle/authority mapping, method security, async identity propagation, production defenses,
and negative-test guidance. Corrected password-hashing and CSRF/context explanations; strict docs
verification remains pending.

## Baseline

| # | Topic | Type | Theory | Q&A | Broken | Correct | Tests | Scenario | Docs |
|---|---|---|---|---|---|---|---|---|---|
| 01 | Core Java | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 02 | JVM | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 03 | Concurrency | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 04 | Spring Core | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 05 | Spring Boot | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 06 | Spring MVC | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 07 | Spring Transactions | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 08 | JPA / Hibernate | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 09 | Database / SQL | code | ✅ ([normalization examples](topics/database-sql/concepts.md#1-relational-modeling-and-normalization), [pagination examples](topics/database-sql/concepts.md#6-pagination-patterns-offset-vs-keyset)) | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 10 | REST API | code | ✅ ([design guide](topics/rest-api/design-guide.md)) | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 11 | Spring Security | code | ✅ ([code and OAuth examples](topics/spring-security/concepts.md)) | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 12 | Testing | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 13 | Caching | code | ✅ ([Single-JVM and distributed caching examples](topics/caching/concepts.md)) | ✅ (15) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 31 | Redis | code | ✅ ([Redis use cases and check-then-act](topics/redis/concepts.md)) | ✅ (16) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 14 | Kafka | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 15 | RabbitMQ | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 16 | AWS Messaging | doc | ✅ | ✅ (30) | ✅ | ✅ | — | ✅ | ✅ |
| 17 | Distributed Systems | doc | ✅ | ✅ (30) | ✅ | ✅ | — | ✅ | ✅ |
| 18 | Resilience | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 19 | Distributed Data Patterns | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 20 | Spring Cloud | doc | ✅ | ✅ (30) | ✅ | ✅ | — | ✅ | ✅ |
| 21 | WebClient / WebFlux | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 22 | Observability | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 23 | Performance | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 24 | Docker | doc | ✅ | ✅ (30) | ✅ | ✅ | — | ✅ | ✅ |
| 25 | AWS | doc | ✅ ([certification guides and exam-style practice](topics/aws/concepts.md#aws-certification-study-guides), [SAA-C03 domain chapters](topics/aws/solutions-architect-associate.md)) | ✅ (30) | ✅ | ✅ | — | ✅ | ✅ |
| 26 | CI/CD | doc | ✅ | ✅ (30) | ✅ | ✅ | — | ✅ | ✅ |
| 27 | System Design | doc | ✅ | ✅ (30) | ✅ | ✅ | — | ✅ | ✅ |
| 28 | Architecture | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 29 | Design Patterns | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 30 | Senior Engineering | doc | ✅ | ✅ (30) | ✅ | ✅ | — | ✅ | ✅ |

## Canonical Question Expansion (Target: 30 Qs per module)

| Batch | Modules | Target | Questions Added | Status |
|---|---|---|---|---|
| **Batch 1** | 01 Core Java, 02 JVM, 03 Concurrency, 04 Spring Core, 05 Spring Boot | 150 (30 each) | +35 (+7 each) | ✅ Complete (30/30 each) |
| **Batch 2** | 06 Spring MVC, 07 Spring Transactions, 08 JPA/Hibernate, 09 Database/SQL, 10 REST API | 150 (30 each) | +35 (+7 each) | ✅ Complete (30/30 each) |
| **Batch 3** | 11 Spring Security, 12 Testing, 13 Caching/Redis, 14 Kafka, 15 RabbitMQ | 150 (30 each) | +35 (+7 each) | ✅ Complete (30/30 each) |
| **Batch 4** | 16 AWS Messaging, 17 Distributed Systems, 18 Resilience, 19 Distributed Data Patterns, 20 Spring Cloud | 150 (30 each) | +35 (+7 each) | ✅ Complete (30/30 each) |
| **Batch 5** | 21 WebClient/WebFlux, 22 Observability, 23 Performance, 24 Docker, 25 AWS | 150 (30 each) | +35 (+7 each) | ✅ Complete (30/30 each) |
| **Batch 6** | 26 CI/CD, 27 System Design, 28 Architecture, 29 Design Patterns, 30 Senior Engineering | 150 (30 each) | +25 (+7, +7, +2, +7, +7) | ✅ Complete (30/30 each) |

## GitHub Pages Deployment

The MkDocs deployment workflow is configured in `.github/workflows/docs.yml`: strict build,
Pages artifact upload, and environment-scoped deployment on relevant `docs-release` branch updates.
Normal `main` updates, pull requests, and manual dispatch do not trigger this workflow. Publishing
is batched by merging `main` into `docs-release`; a branch rule is needed to prohibit direct pushes.
MkDocs uses the configured Pages base URL, with the project URL as a local-build default.
**Publication is pending:** enable GitHub Actions under repository Settings → Pages, allow
`docs-release` in the `github-pages` environment, publish the committed configuration to that branch,
and confirm the first successful deployment. A local release branch has been created; it is not
pushed and does not yet contain the uncommitted publishing configuration. Local verification does
not establish that the public site is live. Setup steps are in the root README.

## Senior Practice Expansion

The supplied `interview-prep.md` remains unchanged as raw input. Its Q&As are distributed by
primary topic, with repeated follow-ups folded into their primary question. Answers add mechanisms,
failure diagnosis, fixes, trade-offs, and senior follow-ups; case-study claims are distinguished
from verified lab implementations. Canonical `questions.md` banks are unchanged by this expansion.

System design uses **eight expanded case-first interview walkthroughs: 126 rounds total**.
URL shortener, payments, orders, notifications, rate limiting, file processing, and booking each
have **15 progressive rounds**; flash sale has **21**. Every case follows the approved deeper format:
explicit assumptions, guided reasoning, concrete failure histories, calculations/comparisons,
recovery tables, diagrams, spoken interview answers, follow-ups, and a final review gate.
The questions are case-specific rather than repeated generic architecture checklists.
Flash sale additionally integrates the supplied guide into a continuing interviewer–candidate
dialogue: first attempt, counterexample, revised design, build/verification checkpoint, and
carried-forward decision in every round. A staged implementation roadmap and source-section map
connect the conversation to concrete design artifacts; the reference guide remains unchanged.
Core Java includes explicit loop/stream, sequential/parallel/executor, and benchmarking comparisons.
The three pre-existing JPA practice questions remain intact.

| Topic | Practice questions | Source / merged coverage |
|---|---:|---|
| Core Java | 25 | §2, §17; modern Java variants merged; senior comparisons added |
| JVM | 5 | §3 + §19 memory/CPU diagnosis merged |
| Concurrency | 12 | §2, §3, §15, §17; future/deadline and virtual-thread variants merged |
| Spring Core | 3 | §4 injection, lifecycle, scopes |
| Spring Boot | 5 | §4 auto-configuration, configuration, scheduling, lifecycle |
| Spring MVC | 1 | §4 filter ordering |
| Spring Transactions | 5 | §4 + §15 + §18 rollback/propagation/boundary variants merged |
| JPA / Hibernate | 5 | 3 existing + §4 persistence comparison + §10 N+1 |
| Database / SQL | 12 | §8, §10, §14, §15, §18, §19; pool/failover variants merged |
| REST API | 2 | §7 idempotency; §4 + §18 error-contract variants merged |
| Spring Security | 3 | §12; security gaps from §14 |
| Testing | 8 | §8 chaos, §11 testing, §18 slices |
| Caching / Redis | 12 | §5 + §15 failure/invalidation variants; §17 LRU |
| Kafka | 13 | §6, §15, §18, §19; ack/retry/rebalance/lag variants merged |
| Distributed Systems | 1 | §7 CAP/PACELC |
| Resilience | 3 | §7 + §15 + §17 rate-limiter variants, shedding, pattern composition |
| Distributed Data Patterns | 9 | §7 + §14 + §15 outbox/CQRS/saga/effect variants merged |
| Observability | 13 | §9 + §19 incident, latency, data-flow, intermittent-error investigation |
| Performance | 4 | §8 + §11 + §15 capacity, HPA, load tests, extreme tails |
| Docker / runtime operations | 3 | §8 topology; §19 bad-pod/startup investigation |
| CI/CD | 2 | §8 rolling deployment + §19 post-release failure |
| System Design | 126 | §8 + §13 commerce scenarios; eight expanded walkthroughs: 21 flash-sale rounds plus 7 × 15 rounds |
| Architecture | 2 | §1 architecture explanation + §10 schema ownership |
| Senior Engineering | 7 | §14 gaps, §16 behavioral answers, §19 postmortem |
| **Total** | **281** | **278 added; 3 pre-existing JPA questions preserved** |

Navigation and topic overviews link the practice pages. Verification results are reported with
the change; these documentation additions do not re-qualify baseline or track implementations.

## Track: java25-boot4

Java 25 LTS + Spring Boot 4.0.x. Delta modules reuse the baseline number and slug and implement only
the differences; the baseline remains the canonical explanation of each topic.

| # | Topic | Type | Delta docs | Q&A | Broken | Correct | Tests | Migration Q | Docs |
|---|---|---|---|---|---|---|---|---|---|
| 01 | Core Java | code | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| 03 | Concurrency | code | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| 06 | Spring MVC | code | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| 07 | Spring Transactions | code | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| 10 | REST API | code | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| 11 | Spring Security | code | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| 12 | Testing | code | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| 18 | Resilience | code | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| 40 | What's New (track-only) | code | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |

Track-level pages complete: [overview](tracks/java25-boot4/index.md),
[Java delta](tracks/java25-boot4/whats-new-java.md),
[Boot delta](tracks/java25-boot4/whats-new-spring-boot.md),
[migration guide](tracks/java25-boot4/migration.md).

Core Java delta questions now have a concept-to-question coverage map, like the baseline's.
Before this change, 11 concept headings were mapped: 7 covered, 3 partial and 1 missing.
Seven new questions (Q14–Q20) fill those gaps. They cover `mapConcurrent`, assigning fields
before `super(...)`, writing a custom gatherer and its finisher, nested scoped-value rebinding,
which threads inherit a scoped value, migrating batching loops to `windowFixed`, and a
missing-rows scenario. Each has a runnable example whose trailing comments match its actual
output. Level counts are now 5/8/5/2.

## Track: kotlin

No delta modules started.

## Related

- [Roadmap](roadmap.md)
- [Definition of Done](spec/module-conventions.md#11-definition-of-done-code-module)

## Supplementary topics

- [Kubernetes for Spring Boot Services](topics/kubernetes/concepts.md) covers cluster architecture, Pod networking and volume mounts, workload design, Service routing, deployment, and troubleshooting.
- [Kubernetes and Helm templates](topics/kubernetes/templates.md) covers workload templates, storage and device claims, and manifest rendering.

- [Kubernetes resource kinds](topics/kubernetes/resource-kinds.md) explains which manifests to use and how the objects fit together.

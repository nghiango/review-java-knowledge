# Progress

`⬜` Not started · `🟨` In progress · `✅` Complete · `—` Not applicable

## Documentation follow-up

Spring Boot concepts expanded with entry-point/scanning behavior, profiles and config imports,
startup diagnostics, probe semantics, local infrastructure integration, and Boot 3.5 corrections.
Spring Core concepts expanded with bean registration/selection, lifecycle extension points, AOP
advice, event delivery boundaries, conditions/Environment, and circular-dependency corrections.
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
| 09 | Database / SQL | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 10 | REST API | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 11 | Spring Security | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 12 | Testing | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
| 13 | Caching / Redis | code | ✅ | ✅ (30) | ✅ | ✅ | ✅ | ✅ | ✅ |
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
| 25 | AWS | doc | ✅ | ✅ (30) | ✅ | ✅ | — | ✅ | ✅ |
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

## Track: kotlin

No delta modules started.

## Related

- [Roadmap](roadmap.md)
- [Definition of Done](spec/module-conventions.md#11-definition-of-done-code-module)

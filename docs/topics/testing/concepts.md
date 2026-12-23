# Testing Concepts

## 1. The testing pyramid is a statement about cost, not frameworks

The pyramid prescribes *distribution*: many fast in-process tests, fewer tests that cross a process
boundary, very few end-to-end tests. The shape exists because each level pays a startup cost and a
per-test cost, and because a failure at a higher level is harder to localise.

```mermaid
flowchart TD
    E2E["End-to-end — few, slow, every boundary real"] --> Contract["Contract — both sides verify the wire format"]
    Contract --> Integration["Integration / component — real database, broker, stub server"]
    Integration --> Unit["Unit — many, fast, in-process, no Docker"]
```

| Level | Crosses a process boundary | Typical share | Feedback | What it can catch |
|---|---|---|---|---|
| Unit | No | ~86 % | milliseconds | Logic, arithmetic, validation, edge cases |
| Component / slice | Maybe (DB, HTTP) | ~10 % | seconds | Wiring, mapping, persistence semantics |
| Contract | Yes | ~3 % | seconds | Wire-format drift between consumer and provider |
| End-to-end | Yes, all of them | ~1 % | minutes | Deployment, configuration, cross-service flow |

```java title="Q01TestingPyramidAndLevels.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q01TestingPyramidAndLevels.java"
```

The same 486 tests arranged as an inverted pyramid take roughly four times as long to give an answer.
That is the whole argument: the shape buys *fast feedback*, not moral superiority.

!!! warning "Failure"
    An inverted pyramid — hundreds of `@SpringBootTest` classes, six unit tests — turns a one-minute
    change into a twenty-minute wait, so engineers stop running the suite locally and CI becomes the
    only signal.

**Fix:** push each assertion to the lowest level that can observe it; keep one or two end-to-end tests
for the critical path. **Trade-off:** some defects (transaction boundaries, container configuration,
cross-service routing) are only observable above the unit level, so the pyramid is a default, not a law.

??? question "Interview question"
    Why does the pyramid exist if a slow test catches the same defect as a fast one? What does a test's
    position in the pyramid actually predict about the defect it can observe?

---

## 2. Test levels: unit, component, contract, E2E

| Level | Subject | Collaborators | Fails when |
|---|---|---|---|
| Unit | One class or one pure function | All replaced except pure value collaborators | The logic is wrong |
| Component / slice | One layer of the application | Real framework wiring, one real dependency | The layer is mis-wired or mis-mapped |
| Contract | The boundary between two services | A stub server or a contract broker | The two sides disagree on the wire format |
| End-to-end | The deployed system | Everything real | Configuration, deployment or integration is wrong |

A component test asserts that the layer is wired the way production wires it; a unit test asserts the
rule. Confusing the two produces suites that are simultaneously slow and blind: a mocked repository
makes a service test fast but proves nothing about the constraint the database enforces.

```java title="Q02UnitVsIntegrationVsComponentVsE2e.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q02UnitVsIntegrationVsComponentVsE2e.java"
```

!!! warning "Failure"
    A repository test that runs against an in-memory substitute is labelled "integration" but never
    crosses a boundary — it verifies the substitute's semantics. See
    [exercise 5](code-review.md#embedded-substitute-hides-postgres-semantics).

**Fix:** name each test for what it actually crosses, and choose the level by the *risk* being covered.
**Trade-off:** the higher the level, the more realistic and the slower and more brittle it is.

??? question "Interview question"
    You need confidence that a new `NOT NULL` column will not break registration. Which level do you
    test it at, and why is a mocked repository the wrong answer?

---

## 3. Assert behaviour, not implementation

A behaviour assertion describes what a caller can observe; an implementation assertion describes how
the result was produced. Both pass today; only the first survives a behaviour-preserving refactor.

=== "Broken — asserts the call structure"

    ```java
    --8<-- "modules/12-testing/broken-examples/asserting-implementation-not-behaviour/CheckoutServiceTest.java"
    ```

=== "Correct — asserts the observable amount"

    ```java
    --8<-- "modules/12-testing/src/test/java/lab/testing/pricing/CheckoutServiceBehaviourTest.java"
    ```

The broken test mocks the pure `PricingCalculator`, so the pricing rule under test never runs. It
verifies argument lists, call counts and `InOrder`, so it fails on any refactor and passes even when
the discount is wrong. The correct test exercises the real calculator, doubles only the remote
`PaymentGateway` boundary, and asserts the amount returned *and* the amount charged.

```java title="Q03BehaviourVsImplementationAssertions.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q03BehaviourVsImplementationAssertions.java"
```

!!! warning "Failure"
    Assertions coupled to internal call structure fail on refactors and stay green on real defects —
    a false negative that is worse than no test, because the suite is trusted.

**Fix:** assert returned values and observable side effects; verify interactions only where the
interaction *is* the contract (an outbound call at a boundary). **Trade-off:** a behaviour assertion
needs an observable result, so a service with no return value and no observable effect must be
redesigned before it can be tested honestly.

??? question "Interview question"
    A test mocks the collaborator that owns the business rule. What has it stopped testing, and how
    would you notice?

---

## 4. Test doubles: dummy, stub, spy, mock, fake

| Double | Purpose | Fails when |
|---|---|---|
| Dummy | Fills a required parameter, never used | It is used |
| Stub | Returns canned answers to calls made during the test | The stubbed answer drifts from reality |
| Spy | Records how it was called, real behaviour by default | The recording is asserted as if it were behaviour |
| Mock | Pre-programmed expectations, verified after the fact | It replaces a collaborator whose behaviour *is* the subject |
| Fake | A working but simplified implementation | Its semantics diverge from production (see exercise 5) |

The rule that keeps suites honest: double only at *boundaries you cannot run locally* (remote HTTP,
clock, randomness, third-party SDKs). Replace a collaborator that owns the rule under test and the
test proves nothing.

!!! warning "Failure"
    A hand-written `Map`-backed fake repository is a *working* implementation, so it silently supplies
    case-insensitive matching, insertion-order results and no constraint enforcement — none of which
    PostgreSQL provides.

**Fix:** keep fakes for pure, well-specified collaborators; use a real container for anything whose
semantics you are actually asserting. **Trade-off:** fakes make tests fast and deterministic but are a
second implementation that must be maintained and can drift.

??? question "Interview question"
    When is a fake the right double and when does it become a liability? What is the difference between
    a fake and a stub that returns a hard-coded list?

---

## 5. Mockito strictness and argument captors

`MockitoExtension` opens a `MockitoSession` with `STRICT_STUBS` before each test and calls
`finishMocking()` after it. An unused stub then fails the test with `UnnecessaryStubbingException`,
and an argument mismatch is reported immediately instead of quietly returning `null`.

| Strictness | Detects | Cost |
|---|---|---|
| `STRICT_STUBS` (extension default) | Unused stubs, argument mismatch, stubbing misuse | A shared stub in `@BeforeEach` that one test does not use must be `lenient()` |
| `LENIENT` | Nothing extra | Dead stubs accumulate silently |
| `WARN` | Reports without failing | Easy to ignore |

The mechanism — the bytecode proxy, the invocation container and the `finishMocking()` check — is
traced with a worked example in [Internals §2](concepts.md#2-mockito-bytecode-proxies-and-strict-stub-detection).

An `ArgumentCaptor` captures the argument a collaborator received so the test can assert on it after
the call — useful when the collaborator returns `void` and the value passed *is* the observable effect.

!!! warning "Failure"
    Capturing every argument and asserting call counts turns a captor into an implementation assertion
    in disguise: the test breaks when the collaborator's API changes, not when behaviour changes.

**Fix:** prefer an observable return value; use a captor for a genuine side effect at a boundary;
use `verify(mock, timeout(...))` or Awaitility for asynchronous interactions. **Trade-off:** captors
couple the test to the collaborator's method signature; keeping them at the boundary limits the blast
radius.

??? question "Interview question"
    Why does an unused stub fail the test rather than being ignored? What does that tell you about the
    stub, and when is `LENIENT` the honest answer?

---

## 6. AssertJ: assertions that explain the failure

AssertJ's fluent assertions carry the actual and expected values into the failure message, and the
collection/exception families remove the hand-rolled loops that hide what was checked.

| Need | Assertion |
|---|---|
| Equality with a diff | `assertThat(actual).isEqualTo(expected)` |
| Exception contract | `assertThatThrownBy(() -> ...).isInstanceOf(X.class).hasMessageContaining("...")` |
| Collection content | `containsExactly(...)`, `containsExactlyInAnyOrder(...)`, `extracting(...)` |
| Several checks, all reported | `assertSoftly(softly -> { ... })` |
| Domain-specific | `satisfies(...)`, `usingRecursiveComparison()` |

```java title="OrderTotalsTest.java (correct)"
--8<-- "modules/12-testing/src/test/java/lab/testing/orders/OrderTotalsTest.java"
```

!!! warning "Failure"
    `assertThat(list).hasSize(3)` proves a count, not the content or the order. `isEqualTo` on a
    collection that is compared by identity passes for the wrong reason.

**Fix:** assert content and order explicitly (`containsExactly`), and assert the exception type *and*
message. **Trade-off:** `usingRecursiveComparison` is convenient but can hide an unintended change to
the object graph.

??? question "Interview question"
    What does `containsExactlyInAnyOrder` assert that `containsExactly` does not, and which one do you
    want when the production code returns a `Set`?

---

## 7. JUnit 5: parameterized tests, nesting and extensions

| Mechanism | What it does |
|---|---|
| `@ParameterizedTest` | A `TestTemplate` extended by `ParameterizedTestExtension`; each row becomes one invocation with its own lifecycle |
| `@Nested` | Groups tests under an outer instance, sharing the outer lifecycle and adding its own `@BeforeEach`/`@AfterEach` |
| `@ExtendWith` | Registers an `Extension` the engine calls back at each lifecycle point it implements |
| `@TestInstance(PER_CLASS)` | One instance per class instead of per method — needed for non-static `@BeforeAll` |

```java title="Q10Junit5ExtensionsAndParameterizedTests.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q10Junit5ExtensionsAndParameterizedTests.java"
```

JUnit creates a fresh test instance per method by default, which is why instance fields are per-test
state. The extension callback model is how Mockito, Spring and Testcontainers hook in without the test
doing anything — traced in [Internals §1](concepts.md#1-junit-platform-engines-discovery-and-the-extension-callback-flow).

!!! warning "Failure"
    A static field (or a `PER_CLASS` instance) used as per-test state leaks between invocations, and a
    parameterized test that mutates shared data fails only on some rows.

**Fix:** keep per-test state in instance fields, use `@MethodSource` for non-trivial rows, and assert
the row's own expectation. **Trade-off:** nesting and parameterization improve diagnosis but multiply
the number of test invocations to read in a report.

??? question "Interview question"
    Why is `@ParameterizedTest` not a kind of `@Test`? What does each row of `@CsvSource` actually
    produce, and why does the default per-method instance matter?

---

## 8. Spring test slices: `@WebMvcTest`, `@DataJpaTest`, `@SpringBootTest`

A slice is a narrowed application context: Spring Boot applies a fixed list of auto-configurations and
excludes everything else, so the test starts in a fraction of the time of a full context.

| Slice | Loads | Does not load | Use for |
|---|---|---|---|
| `@WebMvcTest` | MVC infrastructure, `@Controller`/`@RestControllerAdvice`, JSON | `@Service`, `@Repository` | Request mapping, validation, error contract |
| `@DataJpaTest` | JPA/Hibernate, repositories, an embedded or real `DataSource` | Web layer, other services | Mapping, derived queries, persistence semantics |
| `@JsonTest` | Jackson and the configured `ObjectMapper` | Everything else | Serialization contract |
| `@RestClientTest` | The client under test plus a `MockRestServiceServer` | Server side | Client-side request/response mapping |
| `@SpringBootTest` | The whole application context | Nothing | Cross-layer flows, end-to-end-in-JVM |

```java title="Q07SpringBootTestVsSliceTests.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q07SpringBootTestVsSliceTests.java"
```

!!! warning "Failure"
    `@DataJpaTest` replaces the configured `DataSource` with an embedded one by default, so a test that
    believes it runs against PostgreSQL is actually running against H2 — the divergence is invisible
    until production. A slice that excludes the bean under test fails at startup instead.

**Fix:** `@AutoConfigureTestDatabase(replace = Replace.NONE)` plus a real container (see §9), and
`@Import` the beans the slice does not scan. **Trade-off:** every distinct context configuration is a
new entry in the context cache; a bespoke `@MockitoBean` combination costs a full context rebuild.

??? question "Interview question"
    Which auto-configurations does `@DataJpaTest` apply, and which does it exclude? Why does a slice
    sometimes need `@Import`, and what does that do to the context cache?

---

## 9. Testcontainers: real infrastructure with a managed lifecycle

Testcontainers starts a real dependency (PostgreSQL, Kafka, RabbitMQ, Redis) in Docker for the
duration of a test. The lifecycle choice decides the CI bill:

| Lifecycle | Declaration | Container starts |
|---|---|---|
| Per test method | instance `@Container` field | Once per test method — the most expensive |
| Per test class | `static @Container` field | Once per class |
| Per JVM (singleton) | hand-started, published as a `@ServiceConnection` bean | Once for the whole suite |

```java title="Q12TestcontainersLifecycleAndServiceConnection.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q12TestcontainersLifecycleAndServiceConnection.java"
```

`@ServiceConnection` is the second half: Spring Boot reads the running container's JDBC URL,
credentials and driver and configures the `DataSource`, so no test hand-writes
`@DynamicPropertySource`. The shared singleton and the configuration that publishes it are traced in
[Internals §6](concepts.md#6-testcontainers-lifecycle-and-ryuk).

!!! warning "Failure"
    Starting a container per test method turns a 30-second suite into minutes; an embedded substitute
    instead of a container hides collation, constraint and ordering semantics (exercise 5). Annotating
    a hand-started singleton with `@Testcontainers` tries to manage a second lifecycle and breaks it.

**Fix:** one singleton container per JVM, published as a `@ServiceConnection` bean; keep
`./gradlew build` Docker-free and put container tests in `integrationTest`. **Trade-off:** Docker
becomes a build prerequisite for integration tests, and the singleton means tests must not assume a
clean database unless they clean it themselves.

??? question "Interview question"
    Compare per-method, per-class and per-JVM container lifecycles. What does `@ServiceConnection`
    remove from the test, and what does it not cover?

---

## 10. Contract tests with WireMock

Mocking the HTTP client removes the contract from the suite: the request path, the `Accept` header and
the JSON field names are never exercised, so a provider change keeps the suite green. A stub server
replaces the *provider*, not the client, and lets the test assert both sides.

=== "Broken — mocks the client away"

    ```java
    --8<-- "modules/12-testing/broken-examples/mocking-away-the-integration/OrderFulfilmentServiceTest.java"
    ```

=== "Correct — a real client against a stub server"

    ```java
    --8<-- "modules/12-testing/src/integrationTest/java/lab/testing/fulfilment/OrderFulfilmentWireMockIT.java"
    ```

| WireMock concept | Meaning |
|---|---|
| Stub (`stubFor`) | A matching rule — method, URL pattern, headers, body — plus the response to return |
| Near miss | A request matching no stub gets `404` with "Request was not matched", so a wrong path fails loudly |
| Verify (`verify(getRequestedFor(...))`) | Counts the recorded requests that match a request pattern |
| Dynamic port | `dynamicPort()` avoids a fixed port that collides in parallel CI |

!!! warning "Failure"
    A mocked `InventoryClient` returns a hand-written map, so a renamed endpoint and a renamed JSON
    field both stay green — the defect ships and surfaces as a production 404 or a `null` field.

**Fix:** test the boundary against a stub server and verify the request path, headers and body;
configure explicit connect/read timeouts on the real client. **Trade-off:** the stub must track the
provider's real schema, which is exactly the problem consumer-driven contracts (§17) formalise.

??? question "Interview question"
    What does mocking the HTTP client stop the suite from verifying? How would you detect provider
    drift without a shared stub definition?

---

## 11. Awaitility: bounded polling instead of sleeps

`Thread.sleep` encodes an assumption about machine speed: too short and the test is flaky, too long and
the suite is slow, and neither tells the difference between "not finished yet" and "failed". Awaitility
polls the condition you actually assert and stops as soon as it holds.

| Option | Meaning |
|---|---|
| `atMost(Duration)` | The ceiling; the wait is not a delay |
| `pollInterval(Duration)` | Gap between evaluations (100 ms by default) |
| `pollDelay(Duration)` | Wait before the first evaluation |
| `untilAsserted(...)` | Re-runs the assertion chain, swallowing `AssertionError` between polls |
| `ignoreExceptions()` | Tolerates a named exception during polling |
| `failFast(...)` | Aborts early on a condition that can no longer become true |

=== "Broken — a fixed delay and an unbounded loop"

    ```java
    --8<-- "modules/12-testing/broken-examples/sleep-based-async-assertions/AsyncReportJobTest.java"
    ```

=== "Correct — bounded polling on the asserted condition"

    ```java
    --8<-- "modules/12-testing/src/test/java/lab/testing/async/AsyncReportJobTest.java"
    ```

!!! warning "Failure"
    `Thread.sleep(500)` passes on a laptop and fails on a loaded CI box; a `while` loop with no deadline
    hangs the build instead of reporting a failure; neither test ever exercises the failure path.

**Fix:** `await().atMost(...).pollInterval(...).untilAsserted(...)` on the exact condition, plus a test
for the failing state. **Trade-off:** polling adds a little latency on the fast path and requires the
state being polled to be observable.

??? question "Interview question"
    Why is `atMost` a ceiling rather than a delay? What does `untilAsserted` swallow, and which
    exceptions abort the wait?

---

## 12. Database integration tests

A persistence test is worth running only if it asserts the *database's* semantics: constraints,
collation, default values, transaction isolation and row ordering. An in-memory substitute reproduces
none of these.

=== "Broken — an in-memory substitute"

    ```java
    --8<-- "modules/12-testing/broken-examples/embedded-substitute-hides-postgres-semantics/InMemoryAccountRepository.java"
    ```

=== "Correct — the real store, through a slice and a container"

    ```java
    --8<-- "modules/12-testing/src/integrationTest/java/lab/testing/accounts/AccountRepositoryIT.java"
    ```

What the correct test proves that the substitute cannot: the unique index is *case-sensitive*, so two
addresses differing only by case both persist and case-insensitive uniqueness is an application rule
that `AccountService` must state explicitly; `findByEmail` is case-sensitive; row order is only defined
when a `Sort` asks for it; and `balance` reflects persisted state across a flush/clear boundary.

!!! warning "Failure"
    A `Map`-backed repository makes the suite fast and green while the production database rejects a
    duplicate the application logic did not expect, or returns rows in a different order.

**Fix:** `@DataJpaTest` + `@AutoConfigureTestDatabase(replace = Replace.NONE)` + a real container; use
`@TestConstructor` for constructor injection and flush/clear when asserting persisted state.
**Trade-off:** Docker in the integration suite, and container startup amortised with a singleton.

??? question "Interview question"
    Name three PostgreSQL semantics an in-memory substitute cannot reproduce. Which of them is the
    application's job to enforce, and where should that be asserted?

---

## 13. Messaging integration tests

A broker is a boundary like any other: mock it and you test the mock. The same rules apply — a real
broker (Testcontainers Kafka/RabbitMQ), a bounded wait for the consumer, and assertions on the effect
rather than on internal calls.

| Risk | How it is tested |
|---|---|
| Serialization contract | Publish a real record and assert the consumer's mapped value |
| Consumer idempotency | Deliver the same message twice and assert one effect |
| Ordering / partitioning | Assert per-key ordering, not global ordering |
| Poison message | Deliver a malformed payload and assert the dead-letter/retry path |
| Consumer lag | Await the effect with a bounded timeout, never a sleep |

The mechanics of Kafka and RabbitMQ belong to their own modules; this module fixes the testing pattern —
real broker, bounded wait, effect assertion, no mocked producer or consumer. The broker failure modes
are catalogued in the [messaging issues](../../issues/messaging.md).

!!! warning "Failure"
    A mocked `KafkaTemplate` verifies that `send` was called with a topic and a payload the test itself
    constructed; it never exercises serialization, partitioning, retry or the consumer.

**Fix:** run the broker in a container, publish through the real template, and await the consumer's
observable effect. **Trade-off:** broker containers are the slowest to start, so they are shared per
JVM like the database container.

??? question "Interview question"
    How do you test consumer idempotency without depending on a fixed delivery count? Why is asserting
    a call on a mocked `KafkaTemplate` not a test of the messaging contract?

---

## 14. Determinism and flaky tests

A test is deterministic when its result depends only on the code under test, not on the clock, the
machine, the execution order or another test's residue.

| Symptom | Cause | Fix |
|---|---|---|
| Passes locally, fails in CI | Fixed delay tuned to a fast machine | Awaitility with a bounded ceiling |
| Fails only in a full run | Shared static fixture or order dependence | Per-test builders, instance state |
| Fails on some days | `LocalDate.now()`, `UUID.randomUUID()`, locale, default time zone | `Clock.fixed`, injected `Clock`, explicit locale/zone |
| Fails under parallel execution | A shared database row, a fixed port, a shared directory | Unique data per test, dynamic ports, isolated resources |
| Fails once, then passes on retry | A real race or resource leak | Reproduce with repetition and thread dumps; fix the race |

=== "Broken — order dependence hidden by @TestMethodOrder"

    ```java
    --8<-- "modules/12-testing/broken-examples/order-dependent-test-suite/SequenceAllocatorTest.java"
    ```

=== "Correct — each test owns its allocator"

    ```java
    --8<-- "modules/12-testing/src/test/java/lab/testing/sequence/SequenceAllocatorTest.java"
    ```

!!! warning "Failure"
    `@TestMethodOrder` documents an order but does not create the state the assertions depend on; the
    suite passes in the declared order, fails when a method runs alone, and cannot run in parallel.

**Fix:** construct the subject per test, assert relative rather than absolute values, and fix the
clock/randomness at the boundary. **Trade-off:** deterministic tests need seams (an injected `Clock`,
an injected executor) that a small service may not otherwise have.

??? question "Interview question"
    A suite is green locally and red in CI twice a week. What is your triage order, and why is retrying
    the job the wrong first response?

---

## 15. Fixtures and test data builders

A builder is the whole fixture: `anOrder("ORD-1001").withLine(...).build()` hands each test its own
data, so no test can observe or change another test's input and no order is required.

=== "Broken — a static mutable fixture"

    ```java
    --8<-- "modules/12-testing/broken-examples/shared-mutable-test-fixtures/OrderFixture.java"
    ```

=== "Correct — a fresh builder per test"

    ```java
    --8<-- "modules/12-testing/src/test/java/lab/testing/orders/OrderTestData.java"
    ```

The correct suite has no `@TestMethodOrder`, no static state and no shared fixture: each test builds the
order it needs through `OrderTestData`, and `Order` copies its line list so a shared *value* is safe
where a shared *builder* is not.

!!! warning "Failure"
    A shared static fixture that one test mutates makes every other test's input depend on execution
    order; the failure appears as an unrelated test breaking after a new test is added.

**Fix:** a builder per test, immutable value types, and a naming convention that makes the input
visible in the test. **Trade-off:** builders add test-only code, and an over-abstracted fixture can hide
what a test actually asserts on.

??? question "Interview question"
    Why is a shared immutable value safe but a shared builder not? What does the failure look like when
    a fixture leaks between tests?

---

## 16. ArchUnit: architecture as executable rules

Behavioural tests cannot see an import. ArchUnit imports the compiled classes and evaluates rules over
the dependency graph, so a rule reads as a sentence: "no classes that reside in a package `..pricing..`
should depend on classes that reside in a package `..accounts..`".

| Rule family | Catches |
|---|---|
| `noClasses().that()...should().dependOnClassesThat()...` | An import that quietly couples two packages |
| `layeredArchitecture()` | A dependency in the wrong direction across layers |
| `slices()` | Cycles between feature slices |
| `classes().that()...should().beAnnotatedWith(...)` | A missing boundary annotation |
| `FreezingArchRule.freeze(rule)` | Records today's violations so a legacy codebase fails only on new ones |

How the import and the rule evaluation work is traced in
[Internals §9](concepts.md#9-archunit-bytecode-import-and-rule-evaluation).

!!! warning "Failure"
    Architecture decays one import at a time; no behavioural test notices, and by the time the coupling
    is visible it is expensive to unwind. A rule that is too broad fails on intentional change and gets
    deleted.

**Fix:** a small set of rules that encode real decisions, `FreezingArchRule` for adoption, and rules
that fail with a package and a class name. **Trade-off:** structural rules are assertions about design,
so they need review when the design intentionally changes.

??? question "Interview question"
    How does ArchUnit know about a dependency that no test exercises? What does `FreezingArchRule`
    store, and why is that a pragmatic compromise?

---

## 17. Mutation testing: coverage's honest counterpart

Coverage says a line was executed; a mutation score says the suite *noticed* when the line's behaviour
changed. PIT mutates the bytecode — flipping conditionals, changing return values, removing calls — and
counts how many mutants the tests kill.

| Metric | Question it answers | Failure mode |
|---|---|---|
| Line/branch coverage | Was this code executed? | A test that runs code and asserts nothing |
| Mutation score | Would the suite catch a defect here? | Weak assertions; equivalent mutants as noise |

```java title="Q20MutationTestingWithPit.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q20MutationTestingWithPit.java"
```

!!! warning "Failure"
    A method with 100 % coverage and no assertion on its result scores near zero: the mutation is
    executed and survives. Coverage as a target rewards tests that exist, not tests that check.

**Fix:** use mutation testing on the critical, small modules — a pricing or authorisation class — and
treat surviving mutants as missing assertions. **Trade-off:** mutation testing is computationally
expensive, so it is a targeted gate, not a whole-repository CI step.

??? question "Interview question"
    What does a surviving mutant tell you that a missed branch does not? Why is a mutation score a poor
    whole-repository gate?

---

## 18. Consumer-driven contracts

A consumer-driven contract is generated from the consumer's expectations and verified against the
provider, so a breaking change fails the provider's build instead of the consumer's production traffic.

```mermaid
sequenceDiagram
    autonumber
    participant Consumer as Consumer test
    participant Broker as Contract store
    participant Provider as Provider build
    Consumer->>Consumer: exercise the real client against a stub
    Consumer->>Broker: publish the recorded interaction
    Provider->>Broker: fetch the contracts it must satisfy
    Provider->>Provider: replay each interaction against the real provider
    Provider-->>Broker: pass or fail the provider build
```

| Approach | Who defines the contract | Detects drift when |
|---|---|---|
| Hand-written stub (WireMock) | The consumer, privately | The consumer's own stub is updated |
| Consumer-driven contract | The consumer, published | The provider's build verifies it |
| Provider schema (OpenAPI) | The provider | The consumer regenerates its client |

```java title="Q21ConsumerDrivenContractsInMicroservices.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q21ConsumerDrivenContractsInMicroservices.java"
```

!!! warning "Failure"
    Each consumer keeps a private WireMock stub that drifts from the provider's real schema; every
    suite is green and the fleet is not contract-checked at all.

**Fix:** publish the consumer's expectations and verify them in the provider's build, with a versioned
contract store. **Trade-off:** contracts add a broker or contract store to maintain and require
provider-side buy-in; they verify structure, not business semantics.

??? question "Interview question"
    What does a consumer-driven contract detect that a shared OpenAPI schema does not? Who owns the
    contract, and what breaks when the provider changes a field?

---

## 19. Mockito `@Spy` and `@InjectMocks`: partial doubles and reflection wiring

`@Mock` builds a proxy that answers only from its stubbing list; `@Spy` builds a proxy that delegates
to a real instance first. `@InjectMocks` asks Mockito to construct the system under test itself.

| Annotation | What runs | When it is the right choice |
|---|---|---|
| `@Mock` | Proxy only; unstubbed calls answer the type's default | Collaborating through a boundary port |
| `@Spy` | The real method, unless stubbed; interactions recorded | Rarely — mostly legacy code you cannot split yet |
| `@InjectMocks` | The SUT, built by Mockito from declared mocks | Almost never — hand-wiring is clearer and checked by javac |

Two mechanics bite in practice. Stubbing a spy with `when(spy.size()).thenReturn(9)` *executes* the
real `size()` while stubbing — use `doReturn(9).when(spy).size()`. And `@InjectMocks` picks the
*largest* constructor, resolves parameters by type from the declared mocks, and silently injects
`null` for unresolvable types — a SUT with a `String` parameter gets a null field, not an error.

!!! warning "Failure"
    A spy used to "calm down" half of a god-class so the other half can be tested: the test now
    asserts the stubbed half's script, not the class's behaviour. The smell is the spy, not the test.

**Fix:** hand-wire the SUT with `new` so a missing collaborator is a compile error; reach for a spy
only while a legacy class is being carved up. **Trade-off:** `@InjectMocks` saves two lines and hides
the constructor it picked; the explicit constructor documents the real dependency graph.

??? question "Interview question"
    Why does `doReturn().when(spy)` exist at all? If `@InjectMocks` picks the largest constructor,
    what happens to a parameter type you did not declare a mock for?

---

## 20. Testing concurrent code: barriers, invariants and what repetition cannot prove

A race test has two jobs: make the bad interleaving *happen*, and make the *invariant* visible. The
first is choreography, the second is the assertion — and they are independent problems.

| Technique | What it gives you | What it cannot prove |
|---|---|---|
| `CountDownLatch` start gate | Contenders released into the same window | That the bad interleave is picked |
| Two latches / `Phaser` choreography | A scripted interleaving (read, read, write, write) — deterministic | Interleavings you did not script |
| Repeated randomized runs | Explores many schedules | Anything — a green loop only means the scheduler never chose badly *this run* |
| Delay points / injected faults | Opens a specific crash window | Coverage of other windows |
| `jcstress` (OpenJDK) | Enumerates JMM interleavings under real JIT | Application-level races (locks, DB rows) |
| Property-based + model checking | Invariants over generated command sequences | Requires a written model to check against |

The assertion target is always the invariant — "the sum is conserved", "exactly one thread wins the
key" — because the schedule belongs to the scheduler, not the test. Awaitility then bridges the
observation side: await the durable effect, *then* assert ([§ 11](#11-awaitility-bounded-polling-instead-of-sleeps)).

!!! warning "Failure"
    The masked race: the test's own setup serialises access — a single-thread executor, one JDBC
    connection, or a test-wide wrapping transaction — so contenders can never interleave and the
    suite stays green while production races on shared rows. Debugging a suspected deadlock works the
    same way: `jstack` thread dumps name the blocked threads and the monitors they hold.

**Fix:** script the known hazard with latches, keep it as a regression, and use stress runs to hunt —
not to prove. **Trade-off:** scripted interleavings are exact but narrow; stress is broad but
probabilistic; suites need both.

??? question "Interview question"
    Why is "run it a thousand times" not evidence a race is fixed? What does `jstack` show that a
    test log cannot?

---


## Internals

This page traces the machinery behind the libraries the module uses. Each section answers "what is
actually running when this annotation or assertion executes?", because that is the level at which a
green suite can be lying.

### 1. JUnit Platform: engines, discovery and the extension callback flow

JUnit 5 is three layers: the **Platform** (launcher, engines, discovery), the **Jupiter** engine that
runs `@Test` methods, and the **extensions** the engine calls back. A test class is never "run by
JUnit"; the launcher asks each registered engine to discover descriptors, then executes the tree.

```mermaid
sequenceDiagram
    autonumber
    participant Launcher as JUnit Platform Launcher
    participant Engine as JupiterTestEngine
    participant Tree as TestDescriptor tree
    participant Registry as ExtensionRegistry
    participant Instance as Test instance
    participant Method as @Test method

    Launcher->>Engine: discover(EngineDiscoveryRequest)
    Engine->>Tree: build descriptors from @Test, @Nested, @ParameterizedTest
    Launcher->>Engine: execute(ExecutionRequest)
    Engine->>Registry: BeforeAllCallback (per class)
    Engine->>Instance: create instance (PER_METHOD by default)
    Engine->>Registry: BeforeEachCallback
    Engine->>Registry: BeforeTestExecutionCallback
    Engine->>Method: invoke
    Method-->>Engine: return or throw
    Engine->>Registry: TestExecutionExceptionHandler on failure
    Engine->>Registry: AfterTestExecutionCallback
    Engine->>Registry: AfterEachCallback
    Engine->>Registry: AfterAllCallback
```

| Extension callback | Fires | Used by |
|---|---|---|
| `BeforeAllCallback` / `AfterAllCallback` | Once per class | `@Testcontainers` starting a static container |
| `BeforeEachCallback` / `AfterEachCallback` | Around every test | `MockitoExtension` opening and finishing a `MockitoSession` |
| `BeforeTestExecutionCallback` / `AfterTestExecutionCallback` | Inside `@BeforeEach` | Timing, logging |
| `TestExecutionExceptionHandler` | On a thrown exception | Retry, exception translation |
| `TestInstancePostProcessor` | After the test instance is created | `MockitoExtension` injecting `@Mock` fields |
| `ParameterResolver` | Before each parameter is injected | `@Mock` method parameters, Spring's `@Autowired` in tests |
| `TestTemplateInvocationContextProvider` | Once per template | `ParameterizedTestExtension` producing one invocation per row |
| `InvocationInterceptor` | Around the invocation | Spring's `@Transactional` test support |
| `ExecutionCondition` | Before anything runs | `@EnabledIf`, `@Disabled` |

`@ParameterizedTest` is not a kind of `@Test`: it is annotated `@TestTemplate` and extended by
`ParameterizedTestExtension`, which implements `TestTemplateInvocationContextProvider`. Each row of a
`@CsvSource` or `@MethodSource` becomes its own dynamic descriptor with its own lifecycle, which is why
a fresh instance is created per invocation. `MockitoExtension` is a `TestInstancePostProcessor` (it
injects `@Mock` fields), a `ParameterResolver` (it injects `@Mock` parameters) and a
`BeforeEachCallback`/`AfterEachCallback` (it opens and finishes the session).

The extension and parameterized shapes are worked through in
[Concepts §7](concepts.md#7-junit-5-parameterized-tests-nesting-and-extensions).

??? question "Interview question"
    Where does `@Mock` get its value, and which extension callback finishes the `MockitoSession`? Why
    does each `@ParameterizedTest` row get its own instance?

---

### 2. Mockito: bytecode proxies and strict-stub detection

`mock(X.class)` does not create a Java proxy: the inline mock maker uses ByteBuddy to generate a
subclass (or an interface implementation) whose every method routes through a `MockMethodInterceptor`.
That interceptor records the invocation, looks up a matching stubbing, and returns the stubbed value or
the type's default.

```mermaid
flowchart TD
    Mock["mock(X.class)"] --> Maker["ByteBuddy inline mock maker"]
    Maker --> Proxy["Generated subclass / interface proxy"]
    Proxy --> Interceptor["MockMethodInterceptor"]
    Interceptor --> Container["InvocationContainerImpl"]
    Container --> Match{"Stubbing matches the arguments?"}
    Match -->|"yes"| Value["Return stubbed value, mark the stubbing used"]
    Match -->|"no"| Default["Return null / 0 / false"]
    Interceptor --> Journal["Record the invocation for verify()"]
    Session["MockitoSession.finishMocking"] --> Unused{"Any stubbing never used?"}
    Unused -->|"STRICT_STUBS"| Fail["UnnecessaryStubbingException"]
    Unused -->|"LENIENT"| Silent["No failure"]
```

| Strictness | What it checks | When it fails |
|---|---|---|
| `STRICT_STUBS` (extension default) | Unused stubbings, argument mismatch, stubbing misuse | `finishMocking()` after the test |
| `WARN` | Same checks, reported as warnings | Never fails |
| `LENIENT` | Nothing | Never fails |

Two consequences follow from the mechanism. First, a stubbing is *used* only if a call reaches it, so a
stub set up in `@BeforeEach` and needed by only one test fails the others. Second, because the proxy
returns the type's default when nothing matches, a typo in an argument matcher silently returns `null`
under `LENIENT` — the argument-mismatch detection is what makes it loud under `STRICT_STUBS`. A `spy`
is the same proxy wrapping a real instance: unmatched calls are delegated to the real object, which is
why a spy's real method still runs.

```java title="Q06MockitoStrictStubs.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q06MockitoStrictStubs.java"
```

??? question "Interview question"
    Why does Mockito generate a subclass instead of using `java.lang.reflect.Proxy`? What makes a
    stubbing count as "used", and when does an argument mismatch become a failure rather than `null`?

---

### 3. Spring `TestContext` framework: caching and the context key

Spring does not start an application context per test class by accident — it caches contexts keyed by
their configuration. `TestContextManager` drives each phase, and `TestContext` looks the configuration
up in the `ContextCache`.

```mermaid
flowchart TD
    Class["Test class annotations"] --> Manager["TestContextManager.beforeTestClass"]
    Manager --> Context["TestContext"]
    Context --> Key["MergedContextConfiguration as cache key"]
    Key --> Lookup{"Key already in ContextCache?"}
    Lookup -->|"hit"| Reuse["Reuse the cached ApplicationContext"]
    Lookup -->|"miss"| Build["Build a new context, store it"]
    Reuse --> Customizer["ContextCustomizer before each test"]
    Build --> Customizer
    Customizer --> Inject["Dependency injection into the test instance"]
    Inject --> Run["Run the test"]
    Run --> Dirty{"@DirtiesContext?"}
    Dirty -->|"yes"| Evict["Remove the context from the cache"]
```

| Cache key component | Changed by |
|---|---|
| `locations` / `classes` | `@ContextConfiguration`, `@SpringBootTest(classes = ...)` |
| `activeProfiles` | `@ActiveProfiles` |
| `propertySourceLocations` / `propertySourceProperties` | `@TestPropertySource`, `properties = ...` |
| `contextInitializerClasses` | `@ContextConfiguration(initializers = ...)` |
| `contextCustomizers` | `@MockitoBean`/`@MockBean`, `@DynamicPropertySource`, `@Import`ed test configurations, slice annotations |
| `parent` | A `@Nested` class reusing the outer context |

The cache is bounded (32 contexts by default) and keyed by *equality* of that merged configuration.
Two test classes that declare the same annotations share one context; add a single `@MockitoBean` to
one of them and the key differs, so a second full context is built. `@DirtiesContext` evicts the entry,
and a cached context keeps whatever state the previous test left behind — which is why a test that
mutates the context is both slow and order-dependent.

```java title="Q11SliceTestContentsAndAutoConfiguration.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q11SliceTestContentsAndAutoConfiguration.java"
```

??? question "Interview question"
    What exactly is the context cache key? Why does adding one `@MockitoBean` to a test class build a
    second context, and what does `@DirtiesContext` cost?

---

### 4. Slice auto-configuration: how a slice decides what to load

A slice is an annotation that declares a fixed list of auto-configurations and excludes the rest.
`@DataJpaTest`, for example, imports `@AutoConfigureDataJpa`, `@AutoConfigureTestDatabase` and
`@AutoConfigureTestEntityManager`, and the `@ImportAutoConfiguration` mechanism applies only those.

```mermaid
flowchart TD
    Slice["@DataJpaTest / @WebMvcTest"] --> ImportAuto["@ImportAutoConfiguration list"]
    ImportAuto --> Filter["TypeExcludeFilter removes non-slice beans"]
    Filter --> AutoConfig["AutoConfigurationImportSelector"]
    AutoConfig --> Beans["Slice beans registered"]
    Beans --> Replace{"@AutoConfigureTestDatabase?"}
    Replace -->|"default NON_TEST"| Embedded["Replace the DataSource with an embedded one"]
    Replace -->|"Replace.NONE"| Real["Keep the configured DataSource"]
    Beans --> Import["@Import adds the beans the slice does not scan"]
```

| Slice | Auto-configurations that matter | Excluded |
|---|---|---|
| `@WebMvcTest` | MVC, Jackson, `@ControllerAdvice`, security filters | `@Service`, `@Repository`, JPA |
| `@DataJpaTest` | DataSource, JPA/Hibernate, Spring Data repositories, transaction manager | Web layer, services |
| `@JsonTest` | Jackson auto-configuration and `JacksonTester` | Everything else |
| `@RestClientTest` | `RestTemplate`/`RestClient` builder, `MockRestServiceServer` | Server side |
| `@SpringBootTest` | Every auto-configuration; the slice's `@ImportAutoConfiguration` narrowing is not applied | Nothing |

Two details decide whether a slice test is honest. `@DataJpaTest` defaults to
`@AutoConfigureTestDatabase(replace = Replace.NON_TEST)`, which swaps the configured `DataSource` for
an embedded one — but not when that `DataSource` already connects to a test database: in Boot 3.4.x a
container published as a `@ServiceConnection` bean is recognised as one, so `NON_TEST` would keep it.
A test that believes it runs on PostgreSQL should therefore set `Replace.NONE` and supply a real
container; with a test service connection `NONE` is defensive rather than mandatory, but it makes the
intent explicit and independent of Boot's detection. And a slice does not component-scan the
application, so the service under test must be `@Import`ed; each such import changes the context key
and can cost a context rebuild.

??? question "Interview question"
    Which annotation narrows the auto-configurations a slice applies? Why does `@DataJpaTest` replace
    the `DataSource` by default, and what do you add to keep the real one?

---

### 5. Property resolution: `@DynamicPropertySource` vs `@ServiceConnection`

Both make a test's configuration depend on a running resource, but at different points and with
different amounts of glue.

```mermaid
flowchart TD
    Boot["TestContext bootstrap"] --> Choice{"How is the resource published?"}
    Choice -->|"@DynamicPropertySource"| Dynamic["Invoke the static method before context refresh"]
    Dynamic --> Sources["Add a PropertySource at highest precedence"]
    Sources --> DataSourceProps["DataSourceProperties reads the properties"]
    Choice -->|"@ServiceConnection"| Factory["ServiceConnectionFactory inspects the container bean"]
    Factory --> Details["Derive ConnectionDetails: url, user, password, driver"]
    Details --> DataSourceProps
    DataSourceProps --> DataSource["DataSource configured by Boot"]
```

| Aspect | `@DynamicPropertySource` | `@ServiceConnection` |
|---|---|---|
| Invocation | A static method, called before the context refreshes | A bean post-processor on the container bean |
| What the test writes | Every property key and value by hand | Nothing — Boot derives them from the container |
| Supported resources | Anything | Containers with a registered `ConnectionDetailsFactory` (JDBC, Kafka, RabbitMQ, Redis) |
| Effect on the context key | Adds a `ContextCustomizer` | Adds a `ContextCustomizer` |

The module's container is hand-started as a JVM singleton (so its lifecycle is not managed by
`@Testcontainers`) and published as a `@ServiceConnection` bean, which is why the test never writes a
JDBC URL:

```java title="SharedPostgresContainer.java"
--8<-- "modules/test-support/src/main/java/lab/testsupport/SharedPostgresContainer.java"
```

```java title="TestingJpaConfiguration.java"
--8<-- "modules/12-testing/src/integrationTest/java/lab/testing/accounts/TestingJpaConfiguration.java"
```

??? question "Interview question"
    What does `@ServiceConnection` derive that `@DynamicPropertySource` makes the test write? Why must a
    hand-started singleton *not* carry `@Testcontainers`?

---

### 6. Testcontainers lifecycle and Ryuk

`new PostgreSQLContainer<>(...)` constructs an object; `start()` contacts the Docker daemon, creates
and starts the container, waits for the configured wait strategy, and reads the mapped ports. Ryuk, a
small reaper container started by the Testcontainers client, removes every labelled container when the
JVM's session ends — including when the JVM is killed.

```mermaid
sequenceDiagram
    autonumber
    participant Test as Test JVM
    participant Client as Testcontainers client
    participant Docker as Docker daemon
    participant Ryuk as Ryuk reaper container
    participant DB as postgres container

    Test->>Client: container.start()
    Client->>Docker: start Ryuk with a session label
    Client->>Docker: create + start postgres:17-alpine
    Client->>DB: apply wait strategy (log / port / healthcheck)
    Docker-->>Client: mapped host port
    Client-->>Test: container is ready, @ServiceConnection reads it
    Test->>DB: run the test
    Test->>Client: JVM shutdown hook / reaper
    Ryuk->>Docker: remove every container with the session label
```

| Lifecycle | Declared by | Container started | Cost |
|---|---|---|---|
| Per test method | instance `@Container` field + `@Testcontainers` | Once per method | Highest; a container per test |
| Per test class | `static @Container` field + `@Testcontainers` | Once per class | Moderate |
| Per JVM (singleton) | Hand-started, published as a bean | Once per JVM | Lowest; shared by every class |

Container startup dominates a Docker-backed suite, so the module uses the singleton: one
`postgres:17-alpine` for the whole JVM, with `start()` guarded by a `synchronized` accessor so parallel
classes cannot start two. The trade-off is that tests share database state, so each test must own the
data it asserts on.

```java title="Q19TestcontainersInCiAtScale.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q19TestcontainersInCiAtScale.java"
```

??? question "Interview question"
    What does Ryuk do, and what happens to the containers if the test JVM is killed with `kill -9`?
    Why is a per-JVM singleton cheaper than a per-class container, and what does it cost you?

---

### 7. WireMock: stub matching and verification

WireMock is a real HTTP server: a request arrives at its Jetty listener, the stub request handler walks
the registered stub mappings in priority order, and the first mapping whose request pattern matches
produces the response. Every request is also appended to a journal, which is what `verify` counts.

```mermaid
flowchart TD
    Client["Real HTTP client"] --> Jetty["WireMock Jetty listener"]
    Jetty --> Handler["StubRequestHandler"]
    Handler --> Journal["Append to the request journal"]
    Handler --> Walk["Match stubs by priority"]
    Walk --> Found{"Any stub matches method, URL, headers, body?"}
    Found -->|"yes"| Response["Return the stubbed response"]
    Found -->|"no"| NearMiss["404 with the nearest-miss diff"]
    Verify["verify(getRequestedFor(...))"] --> Journal
    Journal --> Count["Count matching requests, fail if not met"]
```

A stub is a *matching rule*, not a function call: `get(urlEqualTo("/inventory/A-1"))` matches the
method and the exact path, `withHeader("Accept", equalTo(...))` adds a header condition, and the body
is compared only when a body matcher is supplied. A near miss — a case-different path, a missing
header — matches nothing and returns `404 Request was not matched`, which is why a wrong endpoint fails
the test loudly instead of returning an empty body. Verification is the mirror image: it counts the
journal entries matching a request pattern, so
`verify(getRequestedFor(urlEqualTo(...)).withHeader("Accept", equalTo(...)))` is what proves the client
sent the request the contract describes.

```java title="Q14WiremockStubbingAndVerification.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q14WiremockStubbingAndVerification.java"
```

??? question "Interview question"
    How does WireMock decide which stub answers a request, and what happens when none matches? What
    does `verify` read, and why does that make it a contract assertion rather than a mock interaction?

---

### 8. Awaitility: the polling loop and condition evaluation

`await()` returns a `ConditionFactory`, and a terminal condition turns it into a `ConditionAwaiter`
that polls until the condition holds or the ceiling is reached.

```mermaid
flowchart TD
    Factory["await().atMost(2s).pollInterval(100ms)"] --> Awaiter["ConditionAwaiter"]
    Awaiter --> Delay["Wait the poll delay"]
    Delay --> Evaluate["Evaluate the condition"]
    Evaluate --> Result{"Holds?"}
    Result -->|"yes"| Success["Return immediately"]
    Result -->|"no"| Deadline{"Deadline reached?"}
    Deadline -->|"no"| Interval["Wait one poll interval"]
    Interval --> Evaluate
    Deadline -->|"yes"| Timeout["Throw ConditionTimeoutException"]
```

`untilAsserted(...)` wraps the whole assertion chain in a `ThrowingRunnable`: between polls an
`AssertionError` is swallowed and the wait continues, while any other exception aborts the wait
immediately unless `ignoreExceptions()` names it. That is why a failing assertion is re-evaluated
rather than reported on the first poll, and why `atMost` is a ceiling — the fast path costs one poll
delay plus a poll interval, not the full two seconds. `pollDelay` defaults to the poll interval
(100 ms) and `pollInterval` defaults to 100 ms; `failFast(...)` short-circuits when the condition can
no longer become true.

```java title="Q13AwaitilityPollingMechanics.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q13AwaitilityPollingMechanics.java"
```

??? question "Interview question"
    Why is `atMost` not a delay? What does `untilAsserted` swallow between polls, and which exceptions
    abort the wait?

---

### 9. ArchUnit: bytecode import and rule evaluation

ArchUnit never runs the application: it imports the compiled `.class` files with ASM, builds a graph of
`JavaClass` nodes and their dependencies, and evaluates a rule over that graph.

```mermaid
flowchart TD
    Analyze["@AnalyzeClasses(packages = ...)"] --> Importer["ClassFileImporter"]
    Importer --> ASM["ASM reads each class constant pool"]
    ASM --> Graph["JavaClasses: classes, fields, methods, dependencies"]
    Graph --> Rule["ArchRule.evaluate(JavaClasses)"]
    Rule --> Condition["ArchCondition checks each element"]
    Condition --> Events["ConditionEvents: violations and satisfied rules"]
    Events --> Report["AssertionError with package and class names"]
    Freeze["FreezingArchRule.freeze(rule)"] --> Store["Violation store: baseline per rule"]
    Store --> Report
```

Because the dependency graph comes from the constant pool, ArchUnit sees a dependency that no test
exercises — an unused import, a field type, a method signature. A rule is a sentence built from
`noClasses().that()...should().dependOnClassesThat()...`, `layeredArchitecture()` for a direction
between layers, or `slices()` for cycles between feature slices. `FreezingArchRule` records the
violations a rule produces today in a store and fails only on *new* ones, which lets a legacy codebase
adopt a rule without a big-bang fix.

```java title="Q16ArchunitRulesAndPackageDependencies.java"
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q16ArchunitRulesAndPackageDependencies.java"
```

??? question "Interview question"
    Where does ArchUnit get the dependency information, and why can it catch a coupling that no
    behavioural test exercises? What does `FreezingArchRule` store between runs?


## Related

- [Testing internals](concepts.md)
- [Testing overview](index.md)
- [Code review](code-review.md)
- [Solutions](solutions.md)
- [Production](production.md)
- [Reliability issues](../../issues/reliability.md)
- [Database and JPA issues](../../issues/database.md)
- [Maintainability issues](../../issues/maintainability.md)

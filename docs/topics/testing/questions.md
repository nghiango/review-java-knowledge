# Testing Interview Questions

Four levels of interview questions covering the testing pyramid and test levels, behaviour versus implementation assertions, test doubles and Mockito strictness, `@Mock`/`@Spy`/`@InjectMocks` mechanics, JUnit 5 extensions and parameterized tests, Spring test slices, Testcontainers and the mock-versus-container decision, WireMock, Awaitility, fixtures and builders, ArchUnit, mutation testing with PIT, consumer-driven contracts, race-condition testing with barriers and invariants, and the triage of a flaky suite, a parallel-execution state leak and a post-upgrade production failure.

<!-- --8<-- [start:basic] -->
## Basic

### What is the testing pyramid actually prescribing?

??? question "Reveal answer"
    **Short Answer:** A distribution of cost, not a choice of framework: many fast in-process tests, fewer tests that cross a process boundary, very few end-to-end tests. The same 486 tests arranged as an inverted pyramid take almost four times as long to answer. [Concept](/topics/testing/concepts.md#1-the-testing-pyramid-is-a-statement-about-cost-not-frameworks)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q01TestingPyramidAndLevels.java"
        ```

### Unit, component, integration or end-to-end — what does each level observe?

??? question "Reveal answer"
    **Short Answer:** The levels differ by how much real machinery is in the test, not by the framework used: unit tests one class or pure function, component tests real service logic with the boundary stubbed, integration tests the service plus real PostgreSQL or a broker, end-to-end tests the deployed system through its public API. A defect should be owned by the cheapest level that can observe it. [Concept](/topics/testing/concepts.md#2-test-levels-unit-component-contract-e2e)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q02UnitVsIntegrationVsComponentVsE2e.java"
        ```

### Why should a test assert behaviour instead of implementation?

??? question "Reveal answer"
    **Short Answer:** A behaviour assertion describes what a caller can observe — the amount returned, the amount the customer is charged. An implementation assertion describes how the result was produced — the step count, which collaborator ran. Both pass today; only the behaviour assertion survives a behaviour-preserving refactor. [Concept](/topics/testing/concepts.md#3-assert-behaviour-not-implementation) · [Review](/topics/testing/code-review.md#asserting-implementation-not-behaviour)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q03BehaviourVsImplementationAssertions.java"
        ```

### Why is `Thread.sleep` banned in a test?

??? question "Reveal answer"
    **Short Answer:** A sleep is a guess about how long work takes. Guess low and the assertion runs against unfinished work, so the test flakes on a loaded CI agent; guess high and every run pays the guess. Five hundred async assertions wasting 300 ms each is 150 seconds of suite time, and "just sleep longer" turns it into 900. [Concept](/topics/testing/concepts.md#11-awaitility-bounded-polling-instead-of-sleeps) · [Review](/topics/testing/code-review.md#sleep-based-async-assertions)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q04WhySleepInTestsIsHarmful.java"
        ```

### What are the test doubles — dummy, stub, spy, mock and fake?

??? question "Reveal answer"
    **Short Answer:** The names describe roles in a test, not framework types: a dummy fills a parameter, a stub answers with canned data, a spy wraps a real object and records calls, a mock is a stub whose interactions the test also verifies, and a fake is a hand-written implementation with real behaviour. Only a fake has behaviour the production code actually exercises. [Concept](/topics/testing/concepts.md#4-test-doubles-dummy-stub-spy-mock-fake)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q05TestDoublesTaxonomy.java"
        ```

### What does Mockito strict stubs actually check?

??? question "Reveal answer"
    **Short Answer:** `MockitoExtension` opens a `MockitoSession` with `STRICT_STUBS` before the test and calls `finishMocking()` after it, so a stub that nothing used fails the test with `UnnecessaryStubbingException` even though every assertion passed. An argument mismatch is reported immediately instead of quietly returning `null`. [Concept](/topics/testing/concepts.md#5-mockito-strictness-and-argument-captors) · [Internals](/topics/testing/concepts.md#2-mockito-bytecode-proxies-and-strict-stub-detection)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q06MockitoStrictStubs.java"
        ```

### `@SpringBootTest` versus a test slice — what does each load?

??? question "Reveal answer"
    **Short Answer:** `@SpringBootTest` loads the whole application: every bean and a real DataSource, with a mock web environment by default (`webEnvironment = MOCK`, so no embedded server starts unless you ask for `RANDOM_PORT`). A slice loads a curated auto-configuration — `@WebMvcTest` the web layer with the service replaced by a mock bean, `@DataJpaTest` JPA plus a DataSource, `@JsonTest` only the Jackson testers. Spring caches one context per context key, so slices are cheap only when the test classes share a key. [Concept](/topics/testing/concepts.md#8-spring-test-slices-webmvctest-datajpatest-springboottest)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q07SpringBootTestVsSliceTests.java"
        ```

### What makes a test deterministic, and what makes it flaky?

??? question "Reveal answer"
    **Short Answer:** Every input the test depends on must be a constant or injected. The clock, generated identifiers, iteration order and parallelism are the four usual leaks: inject a `Clock` instead of reading the wall clock, assert a property of an id (distinct) instead of its value, request ordering explicitly instead of assuming it. [Concept](/topics/testing/concepts.md#14-determinism-and-flaky-tests)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q08DeterministicAndFlakyTests.java"
        ```
<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate

### When do you need an argument captor rather than a plain verification?

??? question "Reveal answer"
    **Short Answer:** `verify(mock).charge(new Money(3798))` proves the argument equals an expected value. An `ArgumentCaptor` hands the argument to the test when the expected value is not known up front — a generated id, a timestamp, a computed amount — and `getAllValues()` returns every captured argument in invocation order.

    **Internal Mechanism:** A mock records its invocations in an `InvocationContainer`; a verification mode reads that record and matches it against a `Verification` with argument matchers. A captor is a matcher whose `capture()` appends the actual value to a list and returns a placeholder, so `verify(gateway, times(2)).charge(captor.capture())` both asserts the cardinality and collects the arguments.

    **Common Mistake:** Capturing an argument the test could have asserted directly, or verifying interactions on every collaborator. A captor on each dependency turns the test into a description of the implementation instead of a statement about the outcome. [Concept](/topics/testing/concepts.md#5-mockito-strictness-and-argument-captors) · [Internals](/topics/testing/concepts.md#2-mockito-bytecode-proxies-and-strict-stub-detection)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q09MockitoArgumentCaptorsAndVerification.java"
        ```

### How do JUnit 5 extensions and parameterized tests work?

??? question "Reveal answer"
    **Short Answer:** `@ParameterizedTest` is not a kind of `@Test`: it is a `@TestTemplate` extended by `ParameterizedTestExtension`, and each row of its source becomes one test invocation with its own lifecycle. An extension is a class the engine calls back at whichever lifecycle points it implements.

    **Internal Mechanism:** The engine discovers a template once, then asks every registered `TestTemplateInvocationContextProvider` for invocation contexts — that is why a four-row `@CsvSource` is four tests, each with its own `@BeforeEach`. Extensions registered by `@ExtendWith` or `@RegisterExtension` are composed into a chain and invoked around each invocation, which is how Mockito, Spring and Testcontainers hook in without the test doing anything.

    **Common Mistake:** Writing the rows as a loop inside a single `@Test`. A failure then names the method rather than the failing row, and state from one row leaks into the next because there is only one invocation. [Concept](/topics/testing/concepts.md#7-junit-5-parameterized-tests-nesting-and-extensions) · [Internals](/topics/testing/concepts.md#1-junit-platform-engines-discovery-and-the-extension-callback-flow)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q10Junit5ExtensionsAndParameterizedTests.java"
        ```

### What does a Spring test slice contain, and how is that decided?

??? question "Reveal answer"
    **Short Answer:** A slice is `@OverrideAutoConfiguration(enabled = false)` plus a curated list of auto-configurations, so it is defined as much by what it leaves out as by what it loads. `@WebMvcTest` brings controllers, filters and advice with the service replaced by `@MockitoBean`; `@DataJpaTest` brings JPA plus a DataSource and is transactional.

    **Internal Mechanism:** Each slice annotation carries `@ImportAutoConfiguration` naming the auto-configurations to apply; the import selector filters them and disables the rest, and the resulting context is cached under the context key — the configuration classes, properties and active profile. `@AutoConfigureTestDatabase(replace = NONE)` keeps the container-backed DataSource instead of swapping in an embedded one.

    **Common Mistake:** Assuming a slice is "the web layer" without checking what it left out. A missing bean inside a slice is the slice boundary, not a broken application — and a `@DataJpaTest` that keeps its default `replace = NON_TEST` silently tests a different database. [Concept](/topics/testing/concepts.md#8-spring-test-slices-webmvctest-datajpatest-springboottest) · [Internals](/topics/testing/concepts.md#4-slice-auto-configuration-how-a-slice-decides-what-to-load)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q11SliceTestContentsAndAutoConfiguration.java"
        ```

### How does the Testcontainers lifecycle work, and what does `@ServiceConnection` do?

??? question "Reveal answer"
    **Short Answer:** The lifecycle question is how many containers the suite starts: `@Testcontainers` with an instance `@Container` field starts one around every test, a static field starts one per class, and a hand-started singleton published as a bean starts one per JVM. `@ServiceConnection` lets Boot derive the DataSource URL, credentials and driver from the running container, so no test hand-writes `@DynamicPropertySource`.

    **Internal Mechanism:** `TestcontainersExtension` starts and stops each `@Container` field at the lifecycle point its modifier implies — `beforeAll` for a static field, `beforeEach` for an instance field. `@ServiceConnection` is resolved by a `ConnectionDetailsFactory` that matches the container type and publishes connection details as properties before the DataSource bean is created, which is why the two mechanisms are alternatives rather than complements.

    **Common Mistake:** Constructing a container and assuming it started. Construction and image-name parsing are pure string work; only `start()` touches Docker. The other mistake is a container per test method, which multiplies the startup and migration cost by the number of tests. [Concept](/topics/testing/concepts.md#9-testcontainers-real-infrastructure-with-a-managed-lifecycle) · [Internals](/topics/testing/concepts.md#6-testcontainers-lifecycle-and-ryuk) · [Internals](/topics/testing/concepts.md#5-property-resolution-dynamicpropertysource-vs-serviceconnection)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q12TestcontainersLifecycleAndServiceConnection.java"
        ```

### How does Awaitility's polling loop actually work?

??? question "Reveal answer"
    **Short Answer:** `await().atMost(2, SECONDS).pollInterval(100, MILLISECONDS).untilAsserted(...)` is a bounded loop: wait the poll delay, evaluate, wait one poll interval, evaluate again, and stop the moment the condition holds or the ceiling is reached. `atMost` is a ceiling, not a delay, so the fast path costs a couple of poll intervals.

    **Internal Mechanism:** `await()` only builds a `ConditionFactory`; nothing is polled until a condition is supplied. The condition then runs a `ConditionAwaiter` that polls on a scheduled executor and re-runs the whole assertion chain, swallowing `AssertionError` between polls. Any other exception aborts the wait unless `ignoreExceptions()` says otherwise.

    **Common Mistake:** Reading `atMost` as "the wait" and pairing it with a sleep, or awaiting a condition that cannot distinguish "not yet" from "never" — a permanently broken path then simply consumes the whole ceiling before failing. [Concept](/topics/testing/concepts.md#11-awaitility-bounded-polling-instead-of-sleeps) · [Internals](/topics/testing/concepts.md#8-awaitility-the-polling-loop-and-condition-evaluation) · [Review](/topics/testing/code-review.md#sleep-based-async-assertions)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q13AwaitilityPollingMechanics.java"
        ```

### How does WireMock match stubs and verify requests?

??? question "Reveal answer"
    **Short Answer:** A stub is a matching rule — method, URL pattern, headers, body — and a request that matches no stub gets `404 Request was not matched`, so a near miss fails loudly instead of returning an empty body. Verification is the mirror image: it counts the recorded requests that match a request pattern.

    **Internal Mechanism:** Every stub is a `StubMapping` carrying a `RequestPattern`; the server matches an incoming request against the registered stubs and returns the first match's response, so the URL matcher decides what "the same path" means. Verification builds the same `RequestPattern` type and counts the journal entries it matches, which is why `getRequestedFor(urlEqualTo(...)).withHeader("Accept", equalTo(...))` proves the client sent what the contract describes.

    **Common Mistake:** Stubbing a URL and calling it a contract test while the client's path, `Accept` header or JSON field names are never checked. A near miss such as `/inventory/a-1` is a different matcher result, and a mocked client never sends a request at all. [Concept](/topics/testing/concepts.md#10-contract-tests-with-wiremock) · [Internals](/topics/testing/concepts.md#7-wiremock-stub-matching-and-verification) · [Review](/topics/testing/code-review.md#mocking-away-the-integration) · [Solution](/topics/testing/solutions.md#mocking-away-the-integration)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q14WiremockStubbingAndVerification.java"
        ```

### How do test data builders keep fixtures isolated?

??? question "Reveal answer"
    **Short Answer:** The builder is the whole fixture: `anOrder("ORD-1001").withLine(...).build()` hands each test its own data, so no test can observe or change another test's input and no execution order is required. An immutable value can safely be shared where a shared builder cannot.

    **Internal Mechanism:** A builder owns a mutable list until `build()` hands a copy to an immutable value. Reusing one builder instance across two tests appends to the same list, so the second test silently builds on the first test's lines — the leak only becomes visible when the tests run in a different order. A static fixture field shared by a class has exactly the same failure at class scope.

    **Common Mistake:** A `@BeforeAll` or static fixture that tests mutate, or a builder stored in a field because it "reads nicely". Both leak state between tests and make the suite order-dependent. [Concept](/topics/testing/concepts.md#15-fixtures-and-test-data-builders) · [Review](/topics/testing/code-review.md#shared-mutable-test-fixtures) · [Solution](/topics/testing/solutions.md#shared-mutable-test-fixtures)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q15TestDataBuildersAndFixtureIsolation.java"
        ```

### How do ArchUnit rules express package dependencies?

??? question "Reveal answer"
    **Short Answer:** ArchUnit imports the compiled classes and evaluates rules over the resulting graph, so a rule reads as a sentence: `noClasses().that().resideInAPackage("..pricing..").should().dependOnClassesThat().resideInAPackage("..accounts..")`. A layered rule states the allowed direction once instead of one rule per package pair.

    **Internal Mechanism:** The import reads each class file's constant pool with ASM, so every referenced type becomes a dependency edge — including a type used only in a field signature. `@AnalyzeClasses` declares the import and each `@ArchTest` field is evaluated against it. `FreezingArchRule` records today's violations as a baseline so a legacy codebase can adopt a rule and fail only on new ones.

    **Common Mistake:** Writing a rule nothing can violate (it passes and teaches nothing), or freezing a rule before fixing the violations it was written to catch — the baseline then silently blesses the coupling. [Concept](/topics/testing/concepts.md#16-archunit-architecture-as-executable-rules) · [Internals](/topics/testing/concepts.md#9-archunit-bytecode-import-and-rule-evaluation)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q16ArchunitRulesAndPackageDependencies.java"
        ```

### How do AssertJ custom assertions and `SoftAssertions` improve failure diagnostic clarity compared to chained multiple assertions?

??? question "Reveal answer"

    **Short Answer:** Standard chained assertions stop executing on the first failure, obscuring whether subsequent fields or invariants were also broken. `SoftAssertions` collects all assertion failures within a block and reports them together when `assertAll()` is called. Custom domain assertions encapsulate complex invariant verification into clear, domain-specific failure messages.

    **Internal Mechanism:** `SoftAssertions` intercepts assertion calls, catches `AssertionError` instances, and appends them to an internal error collector list. When `assertAll()` is called, it formats all collected errors into a structured composite error string, enabling developers to diagnose multifaceted payload mismatches in a single CI run.

    **Common Mistake:** Forgetting to call `softly.assertAll()` at the end of the test method, which causes the test to pass green unconditionally even when every assertion inside the block failed.

    ??? example "Example"

        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q24AssertJCustomAndSoftAssertions.java"
        ```

### How does `@Transactional` test rollback differ from explicit database cleanup (truncation), and why does `@Transactional` mask production commit and connection leaks?

??? question "Reveal answer"

    **Short Answer:** `@Transactional` rolls back the test transaction at method end without committing to the database. While fast, it never triggers database commit hooks, skips Hibernate dirty-checking flush execution, masks constraint/trigger violations, and fails to test multi-threaded code. Explicit truncation commits real transactions and cleans tables between tests.

    **Internal Mechanism:** `@Transactional` on a test method binds a transaction to the test thread. When the test exits, the TestContext framework issues a SQL `ROLLBACK`. Because Hibernate delays DML flushes until transaction commit, un-flushed entity mutations and SQL foreign key constraint violations are never sent to PostgreSQL, resulting in false-positive test passes.

    **Common Mistake:** Relying on `@Transactional` in integration tests that invoke real HTTP endpoints via `TestRestTemplate` or test asynchronous messaging workers; because the worker runs on a separate thread, it cannot see uncommitted data from the test thread.

    ??? example "Example"

        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q25TransactionalRollbackVsTruncationCleanup.java"
        ```

### What is the difference between Mockito's `@Mock`, `@Spy` and `@InjectMocks`?

??? question "Reveal answer"
    **Short Answer:** A `@Mock` is a pure proxy with no behaviour — every unstubbed call answers the return type's default. A `@Spy` wraps a real instance so real methods run until stubbed. `@InjectMocks` asks Mockito to build the system under test and fill its dependencies from the declared mocks. None of them is the SUT's real wiring; hand-wiring `new Service(mockA, mockB)` usually is.

    **Internal Mechanism:** A mock records invocations in an `InvocationContainer` and answers from its stubbing list — it shares machinery with a spy, but a spy delegates to the real instance first, which is why `when(spy.size()).thenReturn(9)` *calls* the real `size()` while stubbing (use `doReturn(9).when(spy).size()` instead). `@InjectMocks` picks the *largest* constructor, resolves parameters from the declared mocks by type, and passes `null` for types with no matching mock — no error, just a null field discovered later. The rare case: a class with both a no-arg and a two-arg constructor gets the two-arg one, and a `String` parameter it cannot resolve becomes a silent null rather than a failure. With `@ExtendWith(MockitoExtension.class)`, the extension also opens the strict-stubs `MockitoSession`, so an unused declared stub fails the test.

    **Common Mistake:** Reaching for a spy to partially stub a collaborator whose behaviour is the subject of the test — a spy on production code usually means a god-class needs splitting, not stubbing. And trusting `@InjectMocks` in a suite where the SUT's constructors change: the picked constructor is an implementation detail Mockito does not tell you about, while a hand-wired `new` turns a missing collaborator into a compile error. [Concept](/topics/testing/concepts.md#4-test-doubles-dummy-stub-spy-mock-fake) · [Concept](/topics/testing/concepts.md#19-mockito-spy-and-injectmocks-partial-doubles-and-reflection-wiring) · [Internals](/topics/testing/concepts.md#2-mockito-bytecode-proxies-and-strict-stub-detection)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q31MockitoMockSpyAndInjectMocks.java"
        ```

### When should you reach for Testcontainers instead of a Mockito mock?

??? question "Reveal answer"
    **Short Answer:** Mockito when the assertion is about the collaboration through a port — that `charge` was called once with this amount. Testcontainers when the defect lives in infrastructure semantics the port cannot express: the SQL dialect, a unique index, transaction isolation, serializer round-trips, or the broker's ack and offset behaviour.

    **Internal Mechanism:** A mock answers the test's own assumption, so it can never be evidence about the engine behind the port — a stubbed `findByEmail` proves the service calls it, nothing about how PostgreSQL compares text. The container runs the same image production runs, so the collation, the index and the wire format under test are the real objects. A hand-written fake sits in the same trap as the mock: its map permits a duplicate `save` that a unique index would reject. This is the focused version of the boundary question — see [Where do you draw the line between mocking, integration and contract tests?](#where-do-you-draw-the-line-between-mocking-integration-and-contract-tests).

    **Common Mistake:** Mocking a repository and concluding "persistence works" — the mock proves the call, not the store — or the mirror image: paying for a container to test a rounding rule. The decision is per-defect, not per-class. [Concept](/topics/testing/concepts.md#9-testcontainers-real-infrastructure-with-a-managed-lifecycle) · [Concept](/topics/testing/concepts.md#12-database-integration-tests)

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q32TestcontainersVsMockito.java"
        ```
<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior

### A suite is green on a laptop and red in roughly one CI run in seven. How do you triage it?

??? question "Reveal answer"
    **Short Answer:** Rank the tests by measured failure rate, group them by cause, and fix the cause rather than the symptom.

    **Deep Explanation:** The cause decides the fix: a fixed port needs a dynamic port and a container shared per JVM, a sleep needs a bounded awaited condition, an assumed row order needs an explicit `Sort`. A test with no failure in the measurement window stays untouched — triage is a ranking exercise, not a sweep. Blast radius matters more than rate: one test failing 1% of the time makes a 500-test suite red in roughly 99% of runs, so "rare" flakes are not rare at suite level.

    **Internal Mechanism:** Rerun the failing class many times with the same forks and parallelism, then record the attribute that separates red runs from green ones — parallel execution, a co-tenant job on the agent, ordering, time of day. Test each attribute on its own before believing the combination, because "fails when parallel and on a shared agent" is a far more useful finding than "CI is flaky": it names the resource and therefore the fix.

    **Example:** [Review](/topics/testing/code-review.md#sleep-based-async-assertions) — a wait that is a guess about how long work takes.

    **Common Mistake:** Marking the test `@Disabled`, adding a retry, or reducing parallelism, all of which hide the defect the suite was supposed to catch and leave the rate in the suite for the next agent to rediscover.

    **Production Consideration:** Track flake rate as a metric with an owner and a budget, quarantine with an expiry date rather than silently, and keep the parallel reproduction in CI after the fix so the verification is meaningful. [Concept](/topics/testing/concepts.md#14-determinism-and-flaky-tests)

    **Follow-up Questions:** How do you attribute a failure to infrastructure rather than to the test? What is the smallest reproduction you can keep in CI without slowing every build?

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q17FlakySuiteTriageAndDeterminismStrategy.java"
        ```

### Where do you draw the line between mocking, integration and contract tests?

??? question "Reveal answer"
    **Short Answer:** Double only at the boundary, and verify the boundary against something that speaks the protocol.

    **Deep Explanation:** A mock answers whatever the test told it to answer, so it can observe defects only in the code the test itself drives — never the request the client builds or the response it binds. A stub server can: the client really opens a connection, so a renamed path, a missing `Accept` header or a renamed JSON field fails the test. A container-backed test adds the store's semantics, and an end-to-end test adds the deployment.

    **Internal Mechanism:** A mocked `InventoryClient` returns the test's own assumption, so it catches none of the three wire-level defects — endpoint rename, field rename, status-code change. A WireMock server catches all three because the real client serialises and sends the request. Nothing about the mock is wrong; it is simply not a protocol, so it cannot be evidence about one.

    **Example:** [Review](/topics/testing/code-review.md#mocking-away-the-integration) and the corrected client in [Solution](/topics/testing/solutions.md#mocking-away-the-integration).

    **Common Mistake:** Reading the rule as "mock less" and replacing every unit test with a container test, which buys the same confidence at many times the cost and hides the pricing rule behind infrastructure.

    **Production Consideration:** Contract tests do not replace integration tests: they say nothing about the store's semantics or the deployment. Keep the pyramid and let each defect be owned by the cheapest level that can observe it — unit for a rounding rule, contract for a wire rename, integration for a dropped index, end-to-end for a missing bean in a profile. [Concept](/topics/testing/concepts.md#10-contract-tests-with-wiremock) · [Concept](/topics/testing/concepts.md#18-consumer-driven-contracts)

    **Follow-up Questions:** Which defects can only an end-to-end test observe? When is a mocked collaborator still the right double?

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q18MockingVsIntegrationAndContractTesting.java"
        ```

### How do you run Testcontainers in CI at scale?

??? question "Reveal answer"
    **Short Answer:** Decide how many containers the suite starts, then how the work is sharded; those two numbers set the CI bill.

    **Deep Explanation:** A container per test class on a 24-class suite starts 24 PostgreSQL instances in one job — about 12 GB of memory on a 4 GB runner, which is an OOM kill rather than a slow build. One singleton container per job plus eight shards starts eight containers in total and cuts the wall clock from about five minutes to under half a minute, because the shards run in parallel and each pays for exactly one container.

    **Internal Mechanism:** A hand-started singleton published as a `@ServiceConnection` bean is started once per JVM; `TestcontainersExtension` starts a static `@Container` once per class and an instance `@Container` once per test. Ryuk reaps leftovers, but it needs the Docker socket, so an agent that hides the socket must disable it and clean up per job instead.

    **Example:** [Internals](/topics/testing/concepts.md#6-testcontainers-lifecycle-and-ryuk).

    **Common Mistake:** Adding shards without sharing the container, which multiplies container startups by the shard count, or disabling Ryuk without a per-job cleanup and leaking containers until the agent runs out of disk.

    **Production Consideration:** Budget container memory and startup as first-class CI resources, pin the image tag so an upstream change cannot silently alter test semantics, and treat a warm agent with a reused container as the target state rather than the exception. [Concept](/topics/testing/concepts.md#9-testcontainers-real-infrastructure-with-a-managed-lifecycle) · [Concept](/topics/testing/concepts.md#12-database-integration-tests)

    **Follow-up Questions:** How do you keep a sharded suite's database state isolated? What breaks when the image tag floats?

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q19TestcontainersInCiAtScale.java"
        ```

### How does mutation testing with PIT expose weak assertions?

??? question "Reveal answer"
    **Short Answer:** It rewrites the bytecode one small mutation at a time and asks whether the suite notices; a mutant the suite still passes has survived.

    **Deep Explanation:** A survivor means either the assertion was too weak to notice the change or no test reached the code, and coverage cannot tell the two apart — a line can be executed by a test that asserts nothing about it. The score is `killed / (generated - noCoverage)`; the useful output is the list of survivors, not the percentage.

    **Internal Mechanism:** PIT instruments the classes under test and generates mutants — drop the `+ 50` half-up rounding term, flip a comparison, remove a call — then runs the suite against each one. Dropping the rounding term turns 838 cents into 837, which an assertion on the exact amount kills and a "the amount is not negative" assertion does not, so the suite stays green with the bug in place.

    **Example:** [Concept](/topics/testing/concepts.md#17-mutation-testing-coverages-honest-counterpart).

    **Common Mistake:** Chasing a score instead of reading the survivors, or running PIT over the whole codebase on every commit — it multiplies suite time by the number of generated mutants.

    **Production Consideration:** Run PIT on the changed packages per pull request, or nightly over the domain layer, and treat a new survivor in changed code as a review finding with an owner.

    **Follow-up Questions:** When is a surviving mutant acceptable? How do equivalent mutants distort the score?

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q20MutationTestingWithPit.java"
        ```

### How do consumer-driven contracts stop a provider change from breaking its consumers?

??? question "Reveal answer"
    **Short Answer:** The consumer publishes the interactions it relies on, and the provider verifies them in its own pipeline before either side is allowed to deploy.

    **Deep Explanation:** The broker stores one contract per consumer and version and answers `can-i-deploy`: a provider version may be promoted only if every consumer contract it must satisfy has been verified against it. A rename on the provider side therefore fails before the consumer breaks. A provider-side schema test cannot do this, because only the consumer knows which fields it actually reads.

    **Internal Mechanism:** Each interaction is a request plus the response the consumer needs. Verification replays the interaction against the provider build and records a result per contract version, so the deploy gate is a query over stored results rather than a test living inside either service. The contract is versioned and published from the consumer, which is what makes the direction of the guarantee explicit.

    **Example:** [Review](/topics/testing/code-review.md#mocking-away-the-integration) — the interaction the consumer really depends on.

    **Common Mistake:** Publishing "contracts" from the provider, which is a schema test under another name, or gating deploys on the provider's own suite rather than on the consumers' contracts.

    **Production Consideration:** Keep the contracts in the consumers' repositories so a provider can see its real consumers, version them, and make `can-i-deploy` the actual gate. Contract tests do not replace integration tests: they say nothing about the store's semantics. [Concept](/topics/testing/concepts.md#18-consumer-driven-contracts)

    **Follow-up Questions:** How do you handle a consumer that is not in the broker? What happens when a breaking change is intended?

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q21ConsumerDrivenContractsInMicroservices.java"
        ```

### How does Spring TestContext Framework cache `ApplicationContext` across test classes, and why does `@DirtiesContext` destroy CI suite performance?

??? question "Reveal answer"

    **Short Answer:** Spring caches initialized `ApplicationContext` instances in a static context cache keyed by a composite of configuration locations, active profiles, property overrides, and context customizers (`MergedContextConfiguration`). Annotating tests with `@DirtiesContext` evicts the cached context, forcing a cold Spring restart on subsequent test classes that balloons CI execution times by 10x–20x.

    **Deep Explanation:** In a large microservice test suite with 100 test classes, spinning up an `ApplicationContext` takes 3–8 seconds per cold start. With context caching, the context is created once in ~5 seconds and reused across all classes with identical configuration (total suite time ~15 seconds). If a developer marks tests with `@DirtiesContext` or introduces minor ad-hoc `@MockBean` variations, Spring creates a new context for every variant, turning a 1-minute suite into a 15-minute bottleneck.

    **Internal Mechanism:** `DefaultContextCache` maps `MergedContextConfiguration` to `ApplicationContext`. When `@DirtiesContext` is encountered, `DirtiesContextTestExecutionListener` closes and evicts the context from the cache immediately after the test method or class completes.

    **Example:** [Spring context caching mechanics](/topics/testing/concepts.md).

    **Common Mistake:** Using `@DirtiesContext` as a blunt hammer to clean up dirty database rows or reset mocks between tests, instead of using transactional rollbacks, database truncation, or `Mockito.reset()`.

    **Production Consideration:** Keep integration test configurations unified. Group test slices with identical base classes or shared meta-annotations, and monitor context cache size via JVM logs (`logging.level.org.springframework.test.context.cache=DEBUG`).

    **Follow-up Questions:**
    - How does `@MockBean` fragment the Spring TestContext cache? See [Testing: Test Slices](#what-does-a-spring-test-slice-contain-and-how-is-that-decided)
    - How does Spring Boot 3.4+ `@MockitoBean` integrate with context caching? See [Testing: Modern Slices](/tracks/java25-boot4/testing/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q26ApplicationContextCachingAndDirtiesContext.java"
        ```

### How does property-based testing differ from example-based unit testing in discovering edge cases, shrinking failures, and verifying invariants?

??? question "Reveal answer"

    **Short Answer:** Example-based testing checks fixed, hand-crafted inputs ($1+1=2$); property-based testing (e.g. jqwik, QuickCheck) generates hundreds of randomized, adversarial inputs to verify universal invariants (e.g. conservation of money, idempotency, serialization round-trips). When a failure is found, it automatically **shrinks** the counterexample to the minimal reproducible case.

    **Deep Explanation:** Developers suffer from confirmation bias and rarely test bizarre boundary values: negative zeros, empty strings, integer overflows (`Integer.MAX_VALUE`), extreme unicode surrogates, or unnormalized line breaks. Property-based tests state mathematical or domain properties: "For any list $L$, `reverse(reverse(L)) == L`", and let generator engines throw thousands of pseudo-random edge cases at the system.

    **Internal Mechanism:** The engine generates parameterized inputs. Upon identifying an `AssertionError`, it initiates a binary search shrinking phase: systematically simplifying inputs (shortening strings, reducing numbers toward zero) until it isolates the exact minimal boundary input that triggers the defect.

    **Example:** [Invariant-based verification](/topics/testing/concepts.md).

    **Common Mistake:** Asserting exact hardcoded outputs in a property test instead of mathematical or behavioral invariants (e.g. conservation of mass/money, commutativity, round-trip equality).

    **Production Consideration:** Use property-based testing for high-risk core algorithmic domains: financial fee allocations, cryptography, custom protocol parsers, and distributed state machine transitions.

    **Follow-up Questions:**
    - How do mutation tests (PIT) evaluate whether property-based tests have strong assertion boundaries? See [Testing: Mutation Testing](#how-does-mutation-testing-with-pit-expose-weak-assertions)
    - How do fuzz testing tools integrate with property generators in CI? See [CI/CD: Security Pipelines](/topics/ci-cd/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q27PropertyBasedTestingWithInvariants.java"
        ```

### How do you implement custom ArchUnit rules enforcing domain isolation (hexagonal architecture, zero cyclic dependencies, constructor injection only)?

??? question "Reveal answer"

    **Short Answer:** Define executable architectural fitness functions using ArchUnit's fluent DSL. Import compiled bytecode via `ClassFileImporter`, declare structural invariants (e.g. `classes().that().resideInAPackage("..domain..").should().onlyDependOnClassesThat()...`), and execute them in standard CI test suites to prevent architectural erosion.

    **Deep Explanation:** Architectural rules documented in wiki pages or PR reviews erode over time: a junior engineer accidentally imports a Spring framework class or JPA entity into a pure domain aggregate, or injects a dependency via `@Autowired` field injection. ArchUnit compiles architecture rules into JUnit 5 tests that fail the build immediately upon introducing cyclic dependencies or boundary leaks.

    **Internal Mechanism:** ArchUnit uses ASM to parse compiled `.class` files into a rich metamodel (`JavaClasses`, `JavaPackage`, `JavaField`). Rules traverse the dependency graph, asserting predicate conditions against imports, accessors, annotations, and inheritance hierarchies.

    **Example:** [ArchUnit rules and package dependencies](#how-do-archunit-rules-express-package-dependencies).

    **Common Mistake:** Setting package predicates too broadly or freezing architectural violations with `FreezingArchRule` permanently without scheduling technical debt remediation.

    **Production Consideration:** Run ArchUnit as part of standard unit test execution (`./gradlew test`). Because it operates solely on in-memory bytecode, an extensive suite of 30 architectural rules evaluates in under 1.5 seconds.

    **Follow-up Questions:**
    - How does Spring Modulith verify module boundaries compared to ArchUnit? See [Architecture: Modular Monoliths](/topics/architecture/questions.md)
    - How do you enforce zero cyclic dependencies between Maven/Gradle modules? See [Build Tools: Multi-Module Architecture](/topics/ci-cd/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q28ArchUnitFitnessFunctionsInCi.java"
        ```

### How do you test a race condition or other concurrent code?

??? question "Reveal answer"
    **Short Answer:** Force the interleaving with a barrier, then assert the invariant that must hold under every schedule — never the schedule itself.

    **Deep Explanation:** A plain "two threads hammer a counter" test is ambient: the OS scheduler decides whether the unlucky interleave happens, so a green run is weak evidence and a loop of a hundred green runs is only slightly stronger — the failing order may simply never be picked on this machine. A `CountDownLatch` start gate at least releases contenders into the same window; two latches or a `Phaser` let the test *script* the interleave (A reads, B reads, A writes, B writes) so the lost update is deterministic rather than lucky. For the suspected gap you cannot choreograph, inject an artificial delay point at the hazard. Then move up a level for the observation: Awaitility awaits the durable effect before the invariant is checked — see [How does Awaitility's polling loop actually work?](#how-does-awaitilitys-polling-loop-actually-work). Where the defect lives in the memory model rather than the schedule — visibility, reordering — unit tests cannot observe it at all; `jcstress` (OpenJDK) enumerates interleavings under real JIT compilation, and property-based tests assert invariants over generated command sequences for state machines.

    **Internal Mechanism:** The rare case an interviewer probes: a test that *masks* the race because its own setup serialises access — a single-thread executor, one JDBC connection, or a test-wide transaction — stays green forever while production races on shared rows; the parallel suite is the honest reproduction. When the suspected race is a deadlock, `jstack` thread dumps name the BLOCKED threads and the monitors they hold, which is the difference between "it hangs sometimes" and "two threads hold opposite locks".

    **Common Mistake:** Asserting an interleaving ("A must run before B") instead of an invariant — the assertion couples the test to a scheduler — or trusting repetition count as proof of safety.

    **Production Consideration:** Keep the barrier choreography around the *known* hazard in the regression suite after the fix, and treat deterministic interleaving tests and exploratory stress runs as complements: the first proves a specific defect stays dead, the second hunts for ones you have not imagined. [Concept](/topics/testing/concepts.md#20-testing-concurrent-code-barriers-invariants-and-what-repetition-cannot-prove) · [Concept](/topics/testing/concepts.md#14-determinism-and-flaky-tests)

    **Follow-up Questions:** What can jcstress prove that a unit test cannot? How do you test "exactly one winner" on a shared key across transactions?

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q33TestingRaceConditions.java"
        ```

### A `@Transactional` test triggers an asynchronous save on another thread (executor/`@Async`), then asserts the row — does the test see it, and does rollback clean it up?

```java
--8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q35TransactionalTestAsyncThreadCommit.java"
```

??? question "Reveal answer"
    **Short Answer:** The row commits — rollback doesn't apply, and the assertion races. The async work runs on a different thread with a different connection and a different transaction, so it sits completely outside the test's rollback scope.

    **Deep Explanation:** `@Transactional` on a test binds one JDBC connection to the *test thread*; every write through it is rolled back at method end. An `@Async` method or `executor.submit(...)` checks out a *different* connection from the pool and opens its own transaction, which commits for real when the unit of work completes. The test's rollback therefore discards only the test thread's writes — the async row survives and leaks into the shared database for the next test to trip over. Whether the test's assertion sees the row at all is a separate question: under READ_COMMITTED the test cannot see the worker's write until the worker commits, so the assertion has to await the durable effect (Awaitility) *and* still only ever sees it post-commit — ordering races either way.

    **Internal Mechanism:** Two transactions, two connections, two visibility windows. The test tx sees its own uncommitted writes plus everything committed; the worker tx sees only committed data. The rare case an interviewer probes: on an in-memory single-connection database the worker never gets a second connection, so the whole mechanism is invisible — the suite stays green until it runs against a real container or under a parallel suite. The worse rare case runs the other way: if the async thread reads rows the *test* tx wrote uncommitted, it sees nothing under READ_COMMITTED — or blocks on the test's row locks, producing deadlock-ish hangs that only appear in CI. For the rollback-versus-explicit-cleanup trade-off itself, see [How does `@Transactional` test rollback differ from explicit database cleanup (truncation)?](#how-does-transactional-test-rollback-differ-from-explicit-database-cleanup-truncation-and-why-does-transactional-mask-production-commit-and-connection-leaks).

    **Common Mistake:** Adding Awaitility and declaring victory — the await fixes the *observation* race, but the committed row still leaks past rollback and pollutes every test that shares the database. The complementary mistake is fixing the leak with a broader `@Transactional`, which cannot reach the other thread's connection no matter how it is scoped.

    **Production Consideration:** Don't combine `@Transactional` rollback with cross-thread writes: run the async boundary on a direct/synchronous executor in tests (same thread, same tx), or let the worker commit and clean up explicitly — `JdbcTestUtils`/`DELETE` in `@AfterEach` — verified by a second test asserting the table is empty. The same rule covers `@Async`, `CompletableFuture`, `@EventListener` async dispatch, and real HTTP requests through `WebTestClient`/random-port servers: anything on another thread is another transaction. [Concept](/topics/testing/concepts.md#12-database-integration-tests) · [Concept](/topics/testing/concepts.md#14-determinism-and-flaky-tests)

    **Follow-up Questions:** Why does a random-port `WebTestClient` call also escape the test's rollback? How do you test an `@Async` method's transactional semantics — including rollback on failure — when the direct executor removes the async boundary?

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q35TransactionalTestAsyncThreadCommit.java"
        ```
<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Scenarios

### A test class is green locally but red in 3 of 20 CI runs, always with `Address already in use`. How do you diagnose and fix it?

??? question "Reveal answer"
    **Short Answer:** Find the attribute that separates the red runs from the green ones, then remove the shared resource rather than the reproduction.

    **Deep Explanation:** The failure is resource contention, not an assertion: 3 of 20 runs fail and the log carries `Address already in use` rather than an assertion message. The failing runs are the ones that ran with parallelism while another job landed on the same agent, because the stub server or container was bound to a fixed port. Test each attribute on its own first — parallelism alone and a shared agent alone do not explain all 20 runs; only the combination does.

    **Internal Mechanism:** A fixed port is a process-global resource, so any parallel fork or co-tenant job can take it first. A dynamic port (WireMock's `dynamicPort()`, Testcontainers' random mapped port) removes the collision, and a fixture created per test removes the second half of the leak. Keeping the parallel reproduction in place after the fix is what makes the verification honest.

    **Example:** [Review](/topics/testing/code-review.md#sleep-based-async-assertions) — a wait that is a guess, the same class of ambient assumption.

    **Common Mistake:** Rerunning the job until it goes green, or pinning the suite to a single fork. Both hide the contention and leave it for a busier agent, where it will look like a new problem.

    **Production Consideration:** After the fix, verify with 200 runs at 0 failures while `forks = 4` is still enabled, and record the flake rate as a metric so a regression is visible. [Concept](/topics/testing/concepts.md#14-determinism-and-flaky-tests) · [Internals](/topics/testing/concepts.md#6-testcontainers-lifecycle-and-ryuk)

    **Follow-up Questions:** How would you find the process that owns the port from the CI log? Which other process-global resources can a parallel suite collide on?

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q22CiIntermittentFailureIncident.java"
        ```

### Integration tests are green, but one account lookup fails in production after a PostgreSQL upgrade. What went wrong, and how do you prevent it?

??? question "Reveal answer"
    **Short Answer:** The test asserted the substitute's semantics instead of the store's contract, so the suite was green about a database that does not exist.

    **Deep Explanation:** The suite ran against an embedded substitute that answered case-insensitively and in insertion order. PostgreSQL compares `text` case-sensitively and returns rows in whatever order it likes, so an address typed with a capital letter stopped matching after the upgrade. The test was not wrong about the code — it was wrong about the database. The schema diverged too: the slice built it from the entity mappings while production was migrated by Flyway, so the collation and the unique index were never the same objects.

    **Internal Mechanism:** The unique index and the derived query are case-sensitive objects on PostgreSQL, and a map with a case-insensitive comparator cannot reproduce either. The fix belongs in the service, not the database: normalise the address before the query, which is what the module's `AccountService` already does. Note that the substitute was forgiving in only one dimension — whitespace defeats it too, which shows normalisation was always the application's job.

    **Example:** [Review](/topics/testing/code-review.md#embedded-substitute-hides-postgres-semantics) and the corrected suite in [Solution](/topics/testing/solutions.md#embedded-substitute-hides-postgres-semantics).

    **Common Mistake:** Adding `LOWER(email)` to the query or changing the collation to rescue production while the test keeps asserting the substitute, so the next divergence is just as invisible.

    **Production Consideration:** Run the slice against a real container with `@ServiceConnection` and `replace = NONE`, and migrate the test schema with the same Flyway scripts production uses, so the collation, the index and the types under test are the objects that run in production. [Concept](/topics/testing/concepts.md#12-database-integration-tests) · [Internals](/topics/testing/concepts.md#5-property-resolution-dynamicpropertysource-vs-serviceconnection)

    **Follow-up Questions:** Which other semantics does an embedded substitute get wrong? How would you catch a collation change before production?

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q23PostUpgradeProductionFailureIncident.java"
        ```

### Production Incident: H2 in-memory test database passes, but production fails with PostgreSQL syntax error

??? question "Reveal answer"

    **Short Answer:** A continuous integration suite ran with `spring.datasource.url=jdbc:h2:mem:testdb;MODE=PostgreSQL`. The test suite passed 100% green, but production failed immediately on startup with `org.postgresql.util.PSQLException: ERROR: syntax error at or near "->>"` when executing a repository query that utilized PostgreSQL JSONB operators and `ON CONFLICT` clauses.

    **Deep Explanation:** H2's `MODE=PostgreSQL` is an incomplete emulator that mimics basic SQL syntax but does not implement PostgreSQL's native engine features: JSONB operators (`->`, `->>`, `?|`), recursive CTE semantics, specific locking modes (`FOR UPDATE SKIP LOCKED`), and custom collations. Furthermore, H2 silently ignores certain unsupported constraint types, allowing malformed schema migrations to succeed in CI while failing catastrophically in production.

    **Internal Mechanism:** H2 parses queries with its own SQL parser. When presented with dialect-specific operators or complex constraints, it either falls back to generic text matching or throws syntax errors. In contrast, Testcontainers runs the identical PostgreSQL Docker image and version used in production.

    **Example:** [H2 hiding PostgreSQL behavior](/topics/testing/code-review.md#embedded-substitute-hides-postgres-semantics).

    **Common Mistake:** Relying on in-memory databases like H2 because "Testcontainers is too slow", ignoring that Testcontainers reusable containers and singleton patterns execute in milliseconds after initial startup.

    **Production Consideration:** Banish H2 for database integration testing. Use Testcontainers with `@ServiceConnection` and execute real Flyway migrations against real PostgreSQL instances in CI.

    **Follow-up Questions:**
    - How does `@ServiceConnection` automatically inject dynamic JDBC URLs into Spring Boot? See [Testing: Testcontainers Lifecycle](#how-does-the-testcontainers-lifecycle-work-and-what-does-serviceconnection-do)
    - How do you optimize Testcontainers startup time in CI using reuse flags? See [Testing: Testcontainers in CI](#how-do-you-run-testcontainers-in-ci-at-scale)

    ??? example "Example"

        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q29H2DialectMaskingPostgresSyntaxIncident.java"
        ```

### Production Incident: Concurrent test suite deadlocks due to shared mutable database fixtures

??? question "Reveal answer"

    **Short Answer:** After enabling parallel test execution (`junit.jupiter.execution.parallel.enabled=true`) to speed up CI, the build intermittently hung for 20 minutes before timing out. Thread dumps revealed multiple test threads blocked waiting on PostgreSQL row locks on a shared static customer record (`ID = 42L`).

    **Deep Explanation:** When running tests sequentially, sharing hardcoded fixture records (e.g. `customer_id = 42L`) across multiple test classes works by coincidence. When tests run in parallel across CPU cores, multiple transactions attempt concurrent updates or deletions on the identical database rows, triggering PostgreSQL row-level exclusive locks and circular transaction deadlocks.

    **Internal Mechanism:** Test A executes `UPDATE customers SET balance = 100 WHERE id = 42` inside a transaction; concurrently, Test B executes `SELECT ... FOR UPDATE WHERE id = 42`. Test B blocks on Test A's lock. If Test A subsequently attempts to modify a row held by Test B, PostgreSQL detects a deadlock or waits indefinitely until the connection timeout expires.

    **Example:** [Shared mutable fixtures in tests](/topics/testing/code-review.md).

    **Common Mistake:** Disabling JUnit parallel test execution instead of fixing the root cause: shared mutable test data.

    **Production Consideration:** Enforce strict fixture isolation: each test must generate unique entities with random UUIDs or distinct sequences using Test Data Builders. Avoid static IDs in test fixtures, and isolate concurrent tests using randomized tenant schemas or table truncation.

    **Follow-up Questions:**
    - How do Test Data Builders generate realistic, isolated domain entities? See [Testing: Test Data Builders](#how-do-test-data-builders-keep-fixtures-isolated)
    - How do you configure JUnit 5 resource locks (`@ResourceLock`) for tests that must share physical state? See [Testing: JUnit 5 Extensions](#how-do-junit-5-extensions-and-parameterized-tests-work)

    ??? example "Example"

        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q30ParallelTestDeadlockSharedFixturesIncident.java"
        ```

### A formatter test is green run alone but fails under parallel CI execution — expecting `1,234.56`, seeing `1.234,56`. What leaked, and how do you prove it?

??? question "Reveal answer"
    **Short Answer:** A test in another class mutated a process-global static — here `Locale.setDefault(Locale.GERMANY)` in a `@BeforeAll` that never restored it — and parallel forks let the two classes overlap. Sequential runs were saved by alphabetical ordering, not by isolation.

    **Deep Explanation:** The failure value *is* the diagnosis: `1.234,56` is German formatting, so some other test set the JVM-default locale and it leaked across the fork boundary. The same leak family covers `TimeZone.setDefault`, `System.setProperty`, the logging MDC, a static cache or a shared `ObjectMapper` — every one a mutable global one test can change and every other test silently reads. Proving it means reproducing the concurrency: run the suite with the same fork count and record which classes overlapped the red run, then grep for the mutation. The rare relatives an interviewer probes are the leaks that flake *without* parallelism: test-order dependence (a `@FixMethodOrder` or discovery order that shifts after a rename), `Instant.now()` reads that fail at midnight or DST boundaries, randomised fixtures whose seed was never logged (a red run nobody can replay), and bean-creation order that classpath scanning leaves unstable.

    **Internal Mechanism:** `NumberFormat.getNumberInstance()` reads the *default* locale — an ambient input the method signature hides. `Locale.setDefault` writes a JVM-global static, so the leak crosses class boundaries inside the fork but not across forks, which is why one fork is red and its neighbours stay green. Holding the polluter's mutation open while the victim asserts is exactly the race that parallel execution occasionally creates by accident.

    **Common Mistake:** Retrying the job, or "fixing" the formatter to match German output — both treat the assertion as the defect. The fix is to stop touching the global: take the locale as an explicit parameter, restore any mutated global in `@AfterEach`, and give genuinely shared resources a JUnit `@ResourceLock`.

    **Production Consideration:** After the fix, keep the parallel fork count in CI — it is the honest reproduction — and treat an unexplained default-locale/timezone/property read in review as a flake being planted. [Concept](/topics/testing/concepts.md#14-determinism-and-flaky-tests) · [Concept](/topics/testing/concepts.md#15-fixtures-and-test-data-builders)

    **Follow-up Questions:** Which other process-global resources can a parallel suite collide on besides ports? How do you make a seeded-random test replayable after a red run?

    ??? example "Example"
        ```java
        --8<-- "modules/12-testing/src/examples/java/lab/testing/questions/Q34ParallelCiSharedStateIncident.java"
        ```
<!-- --8<-- [end:scenarios] -->

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### How do you choose unit, integration, contract, architecture, and end-to-end tests?

??? question "Reveal answer"
    - **Place each assertion at the cheapest layer that faithfully exercises its risk.**
    - **Mechanism:** units check local decisions; slices check framework boundaries; real infrastructure verifies persistence/broker semantics; contracts check wire compatibility; end-to-end tests check selected journeys.
    - **Failure:** mocks prove configured interactions, not unique constraints or offset/commit behavior. A giant Spring context for every rule slows feedback and obscures failures.
    - **Fix:** map invariants and failure windows to explicit tests; enforce dependency boundaries through ArchUnit; retain a small critical journey suite.
    - **Trade-off:** coverage percentage does not measure semantic confidence; infrastructure tests cost more but are indispensable where correctness lives there.
    - **Follow-up:** Which single missing test could permit a duplicate charge?
    - **Takeaway:** Test the risk at its real boundary.

### Why use PostgreSQL/Kafka Testcontainers rather than substitutes?

??? question "Reveal answer"
    - **Use the actual engine when isolation, SQL dialect, or broker semantics determine correctness.**
    - **Mechanism:** containers exercise constraints, JSONB, locking, upserts, and acknowledgment behavior. Service connections can supply supported connection details to Boot auto-configuration.
    - **Failure:** another database may support similarly named syntax with different semantics; mocked clients cannot reveal crash windows. Custom DataSources may ignore automatically supplied details.
    - **Fix:** pin supported image versions, run real migrations, verify effective connection wiring, and separate fast tests from Docker-dependent tests.
    - **Trade-off:** matching an engine version does not reproduce production storage, topology, load, or failover; retain additional qualification tests.
    - **Follow-up:** How do shared containers avoid test state and lifecycle leakage?
    - **Takeaway:** Similar APIs are not equivalent infrastructure semantics.

### How do you verify asynchronous flows without sleeps?

??? question "Reveal answer"
    - **Await durable observable effects with bounded deadlines and useful failure diagnostics.**
    - **Mechanism:** Awaitility repeatedly checks eventual conditions; unique identities isolate each test's records. Assert final state, emitted events, and dedup outcomes rather than internal call counts alone.
    - **Failure:** the first successful assertion can pass before an erroneous second effect; a timeout alone does not explain which hop stalled.
    - **Fix:** include duplicate, reorder, crash-after-commit, broker outage, poison message, and failed recovery-publication cases. Use consistency assertions over an observation window where needed.
    - **Trade-off:** longer deadlines reduce false failures but slow diagnosis; deadlines should reflect a bounded test environment, not hide stuck logic.
    - **Follow-up:** How do you prove exactly one durable effect after duplicate delivery?
    - **Takeaway:** Await behavior, then verify its invariant.

### How do you reproduce an idempotency race reliably?

??? question "Reveal answer"
    - **Coordinate contenders at the vulnerable boundary and inspect committed state.**
    - **Mechanism:** latches/barriers release independent transactions against the same scoped key; database constraints resolve ownership across connections.
    - **Failure:** a single connection or test-wide wrapping transaction serializes access unintentionally; stress repetition alone may never hit the crash gap.
    - **Fix:** use separate sessions, start gates, deterministic fault hooks where available, and assertions for one business operation plus compatible responses. Test same key/different payload and different tenants too.
    - **Trade-off:** deterministic interleavings target known bugs; repeated stress explores others but cannot prove all schedules. JVM memory-model risks need specialized reasoning/testing beyond DB races.
    - **Follow-up:** What happens when the winning connection dies during commit?
    - **Takeaway:** Force the interleaving and verify the durable invariant.

### What contract tests are missing when services share Java event records?

??? question "Reveal answer"
    - **Shared source types do not prove independently deployed wire compatibility.**
    - **Mechanism:** producer serialization and consumer deserialization vary with defaults, naming, enum handling, nullability, and library versions.
    - **Failure:** the current monorepo compiles while an old deployed consumer rejects a new payload. Structural compatibility can still change business meaning.
    - **Fix:** retain historical golden payloads, test old/new combinations, and enforce schema or consumer-driven contracts where appropriate; include malformed and unknown-field cases.
    - **Trade-off:** shared contracts simplify development but encourage lockstep upgrades; explicit compatibility policy supports independent releases at extra test cost.
    - **Follow-up:** How do retained events from three versions ago deserialize today?
    - **Takeaway:** Test the wire contract across time.

### How do you remove flakiness without weakening assertions?

??? question "Reveal answer"
    - **Control time, state, ordering, and dependencies instead of retrying tests blindly.**
    - **Mechanism:** inject Clock, isolate topics/keys/schemas, seed randomness, bound waits, and own executor/container lifecycle.
    - **Failure:** parallel tests share counters, fixed ports, or mutable fixtures; automatic retries make genuine races appear green.
    - **Fix:** capture seeds, container output, thread dumps, and last observed state; reproduce the failure and fix the underlying nondeterminism. Quarantine only with tracked ownership and preserved coverage.
    - **Trade-off:** deterministic tests are easier to diagnose but still need separate concurrency and fault qualification.
    - **Follow-up:** Which test assumptions change when CI runs suites concurrently?
    - **Takeaway:** A flaky test is a reliability defect, not harmless noise.

### How do you design a safe and informative chaos experiment?

??? question "Reveal answer"
    - **Define steady state, a falsifiable hypothesis, blast radius, and stop conditions first.**
    - **Mechanism:** introduce one controlled fault such as broker unavailability or dependency delay, then observe both user SLIs and durable business invariants through recovery.
    - **Failure:** claiming no loss because HTTP stayed green ignores missing projections or compensation. Multiple uncontrolled faults make causality unclear.
    - **Fix:** rehearse in isolated environments, constrain duration, record accepted operation identities, and reconcile after recovery. Obtain separate approval for disruptive production actions.
    - **Trade-off:** realistic topology improves evidence but raises cost and risk; a single-node container outage cannot prove multi-node failover safety.
    - **Follow-up:** How much recovery headroom is required to drain the backlog while new work continues?
    - **Takeaway:** Chaos testing must prove recovery and correctness, not only survival.

### When does `assertThrows(RuntimeException.class, () -> service.run())` fail the test?

```java
assertThrows(RuntimeException.class, () -> service.run());
```

??? question "Reveal answer"
    - **Fails when `run()` completes normally — or throws the wrong type.**
    - Passes when the executable throws `RuntimeException` **or any subclass** (`IllegalStateException`, etc.).
    - Fails when nothing is thrown: "expected RuntimeException, but nothing was thrown".
    - Fails when a non-matching `Throwable` escapes — e.g. an `Error` or a checked exception sneaks out (then it propagates, not a clean assertion failure).
    - **Rare case:** a passing `assertThrows` still verifies nothing about *why* it failed — assert on the returned throwable's message/type (`assertThrows(...)` returns it) so the test can't be satisfied by an unrelated bug.
    - **Fix:** keep the executable to the single call under test; verify `ex.getMessage()`/cause on the returned instance.
    - **Takeaway:** `assertThrows` proves *that* it threw — you must still prove *what* threw.

### How should web slices and full integration tests divide responsibility?

??? question "Reveal answer"
    - **Use slices for HTTP contracts and full infrastructure tests for transactional workflows.**
    - **Mechanism:** `@WebMvcTest` focuses MVC wiring with explicit collaborators; `@SpringBootTest` can exercise the complete app plus container-backed dependencies.
    - **Failure:** mocking the service proves validation but not outbox atomicity; replacing security accidentally makes an authorization test meaningless.
    - **Fix:** assert invalid body/status/Problem Details in slices, with intentional security configuration. Test commit, broker delivery, and recovery separately through durable effects.
    - **Trade-off:** full contexts cost startup time; excessive slicing can omit custom filters or advice unless imported. Supported service-connection integration must be verified for custom wiring.
    - **Follow-up:** Why should a transactional test not hide the real commit boundary?
    - **Takeaway:** Framework scope should match the assertion's promise.


### How do you test a service that depends on an unreliable third-party API?

??? question "Reveal answer"
    - **Test the failure modes, not just the happy path: WireMock for HTTP behavior, contract tests for the schema, chaos-style fault injection for the rest.**
    - **WireMock / MockServer:** stub real HTTP — assert *your* request shape (headers, body, auth), simulate 500s, timeouts, malformed bodies, slow responses — a Mockito-mocked client can't produce these.
    - **What to verify per failure:** timeout → your timeout applies and cleans up; 5xx → retry policy (count attempts, verify backoff); poison response → parse error surfaces as your domain error; circuit breaker → trips after N failures and recovers.
    - **Contract tests:** provider-side schema drift is the silent killer — consumer-driven contracts (Pact/Spring Cloud Contract) catch it before deploy.
    - **Don't mock what you don't own blindly:** mock the *port/adapter boundary*, keep one sandbox/smoke test against the real API (scheduled, not in CI gate).
    - **Takeaway:** unreliable-dependency testing = stub the transport, verify your resilience policy, contract-test the schema.

### Is 100% code coverage desirable?

??? question "Reveal answer"
    - **No — coverage measures which lines ran, not whether behavior was verified; chasing 100% produces assertion-free tests.**
    - **What coverage hides:** a line can execute with no assertion (coverage without verification); edge cases (empty, null, boundary, concurrency) don't need more lines, they need more cases.
    - **Real cost:** to hit the last 20% you test getters/framework code/DTOs — low-value tests that add maintenance weight; teams game the metric.
    - **Better targets:** critical-path and mutation testing (do tests actually catch injected bugs?), risk-based coverage (100% on money paths, less on plumbing), and mutation score > line %.
    - **Reasonable gate:** ~70–85% enforced on *changed* code (diff coverage) — catches the "no tests at all" PR without rewarding junk tests.
    - **Takeaway:** coverage is a floor-check for untested code, not a quality metric — assert behavior, don't decorate lines.

## Related

- [Testing concepts](/topics/testing/concepts.md)
- [Testing internals](/topics/testing/concepts.md)
- [Testing code review](/topics/testing/code-review.md)
- [Testing solutions](/topics/testing/solutions.md)

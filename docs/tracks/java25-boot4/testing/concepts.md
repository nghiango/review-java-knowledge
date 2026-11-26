# Testing Concepts in Spring Boot 4 & Java 25

!!! info "Delta from baseline"
    Baseline module [`modules/12-testing`](../../../topics/testing/concepts.md) covers classical test slice boundaries, mocking strategies, and containerized fixtures.
    This page covers modern testing patterns introduced by Spring Boot 4.0, Spring Framework 7, and Java 25 concurrency primitives.

---

## 1. Unified REST Endpoint Verification

Historically, Spring test suites suffered from architectural fragmentation:
- **`MockMvc`**: Designed exclusively for Spring MVC dispatching without a live network socket.
- **`WebTestClient`**: Introduced for WebFlux reactive pipelines, often repurposed to test MVC endpoints with an artificial client wrapper.
- **`TestRestTemplate`**: Real HTTP socket client lacking modern fluent assertion APIs.

Spring Boot 4 / Framework 7 unifies endpoint testing patterns by enabling fluent, declarative assertions across both simulated dispatch and real network servers. Tests assert:
1. HTTP status codes and headers (e.g., `Content-Type: application/problem+json`).
2. Schema conformity of response bodies.
3. RFC 9457 `ProblemDetail` structures (`type`, `title`, `status`, `detail`, `instance`) and custom extension properties.

---

## 2. Deterministic Virtual Thread Testing

With Java 21+ and Java 25 virtual threads, testing asynchronous workflows requires re-evaluating traditional testing assumptions:
- **`Thread.sleep` anti-pattern**: Using arbitrary `Thread.sleep(500)` in tests creates non-deterministic flakiness in CI pipelines when CPU load spikes, while simultaneously inflating overall build times.
- **Awaitility synchronization**: Tests must use active polling with bounded timeouts (`await().atMost(...).until(...)`) to check condition predicates immediately upon state transition.
- **Structured Concurrency verification**: Workflows executed within `StructuredTaskScope` guarantee that child virtual threads are bounded by lexical scope. Tests can safely verify subtask termination, exception propagation (`FailedException`), and short-circuit cancellation.

---

## 3. RFC 9457 ProblemDetail Assertions

In production microservices, client SDKs rely strictly on RFC 9457 JSON structures for error recovery. Modern test suites verify error contracts explicitly:

```java
mockMvc.perform(get("/api/v2/orders/unknown"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.title").value("Order Not Found"))
        .andExpect(jsonPath("$.type").value("https://api.example.com/errors/order-not-found"));
```

By testing the error structure directly, engineers prevent client-facing regressions where an unhandled internal exception leaks raw stack traces or breaks JSON schema expectations.

---

## 4. ArchUnit Rules for Java 25 & JSpecify Invariants

Architectural fitness tests prevent architectural erosion before code enters pull request reviews:
- **Package and Layer boundaries**: Enforce that production modules do not accidentally import test harness or review-target packages.
- **JSpecify Nullness Contracts**: Audit that all packages in production source trees declare `@NullMarked` in `package-info.java`.
- **Virtual Thread Safety**: Ensure no blocking synchronized blocks wrap long-running I/O operations that could pin carrier threads.


## Internals

!!! info "Delta from baseline"
    Baseline module [`modules/12-testing`](../../../topics/testing/concepts.md) explains JUnit 5 test lifecycle, TestContext framework execution listeners, and Spring bean mocking internals.
    This page dives into the runtime mechanics of virtual thread scheduling during test execution and RFC 9457 error response generation.

---

### 1. Virtual Thread Scheduling in Test Environments

Virtual threads in Java 25 execute on top of a `ForkJoinPool` of carrier threads (defaulting to available CPU cores). Understanding how test executors interact with this scheduler is critical:

```mermaid
sequenceDiagram
    participant TestRunner as JUnit 5 Carrier Thread
    participant Scope as StructuredTaskScope
    participant VT1 as Virtual Thread 1 (Inventory)
    participant VT2 as Virtual Thread 2 (Fraud)
    participant Poll as Awaitility Poller

    TestRunner->>Scope: open(awaitAllSuccessfulOrThrow())
    TestRunner->>Scope: fork(task1), fork(task2)
    Scope->>VT1: unpark on Carrier Thread
    Scope->>VT2: unpark on Carrier Thread
    TestRunner->>Scope: join() (carrier yields/blocks)
    VT1-->>Scope: complete
    VT2-->>Scope: complete
    Scope-->>TestRunner: join resumes
    TestRunner->>Poll: await().until(predicate)
    Poll-->>TestRunner: condition satisfied (instant resume)
```

#### The Pitfall of `Thread.sleep` vs Polling
When a test thread calls `Thread.sleep(200)`:
1. The test runner thread yields for an arbitrary fixed wall-clock interval regardless of whether the background virtual thread completed in 2ms.
2. In resource-constrained CI agents with CPU throttling, 200ms may expire before the virtual thread gets scheduled on a carrier thread, leading to intermittent test failures.
3. Conversely, Awaitility executes an active loop with exponential backoff or tight intervals (e.g. 10ms), resuming immediately once the condition is met and cutting test suite execution time by up to 90%.

---

### 2. Spring WebMvc ProblemDetail Serialization Internals

When a controller throws an exception mapped to `ProblemDetail`:
1. Spring's `HandlerExceptionResolver` intercepts the exception.
2. `ResponseEntityExceptionHandler` or custom `@ExceptionHandler` produces a `ResponseEntity<ProblemDetail>`.
3. The Jackson `ObjectMapper` serializes standard RFC 9457 fields (`type`, `title`, `status`, `detail`, `instance`) and flattens any entries added via `ProblemDetail.setProperty(key, value)` into top-level JSON keys.
4. Test frameworks (like `MockMvc` with `jsonPath`) evaluate expressions directly against this flattened payload, guaranteeing end-to-end format compliance.

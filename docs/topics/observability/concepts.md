# Observability Concepts

## 1. The Three Pillars of Observability

Modern telemetry categorizes system visibility into three distinct pillars, each serving a unique diagnostic purpose:

```mermaid
flowchart TD
    subgraph ThreePillars["The Telemetry Triad"]
        Metrics["Metrics\n(Aggregable Numerics)"]
        Traces["Distributed Traces\n(Request Graphs)"]
        Logs["Structured Logs\n(Discrete Context Events)"]
    end

    Metrics -->|Tells you| Question1["'Is the system healthy?'\n(Rate, Errors, Saturation)"]
    Traces -->|Tells you| Question2["'Where is the delay or failure?'\n(Service A -> DB -> Service B)"]
    Logs -->|Tells you| Question3["'Why did this specific call fail?'\n(Root cause exception & payload)"]
```

| Dimension | Metrics | Traces | Logs |
|---|---|---|---|
| **Data Model** | Numeric time-series counters, gauges, histograms | Directed Acyclic Graph (DAG) of spans | Structured timestamped JSON events |
| **Storage Cost** | Very low (independent of request volume) | Medium (requires 1–10% head/tail sampling) | High (scales linearly with event volume) |
| **Diagnostic Power** | System health, alerting, SLA tracking | Network bottlenecks, distributed causality | Exact failure details, stack traces |

## 2. Structured Logging & Mapped Diagnostic Context (MDC)

### Why Plaintext Logging Fails
Traditional plaintext logs format arbitrary strings:
```text
2026-09-21 14:02:11.124 INFO [order-service,tr-123] c.e.OrderService : Processed order ord-999 for user usr-42 in 45ms
```
Extracting `orderId` or `duration` in Elasticsearch requires complex regular expressions. If an engineer changes whitespace or rephrases the message, log ingestion rules break.

### Structured JSON Logging
In production, log appenders (such as Logstash Logback Encoder) format log events as machine-readable JSON:
```json
{
  "@timestamp": "2026-09-21T14:02:11.124Z",
  "level": "INFO",
  "service": "order-service",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "spanId": "00f067aa0ba902b7",
  "correlationId": "corr-ord-999",
  "message": "Order processed successfully",
  "orderId": "ord-999",
  "userId": "usr-42",
  "durationMs": 45
}
```

### Mapped Diagnostic Context (MDC)
SLF4J's `MDC` stores contextual key-value pairs in `ThreadLocal` memory. Once set at the HTTP ingress filter, every log statement emitted on that thread automatically inherits those contextual keys (`traceId`, `userId`, `clientIp`).

**The ThreadLocal Invariant**: Because thread pools reuse worker threads, any value placed in MDC **must** be cleared in a `finally` block before the thread returns to the pool:
```java
MDC.put("correlationId", correlationId);
try {
    processRequest();
} finally {
    MDC.clear();
}
```

### Parameterized Logging & Lazy Evaluation
`log.debug("x={}", v)` is not merely prettier than `"x=" + v` — the `{}` placeholder lets SLF4J check the level *first* and skip message formatting entirely when the level is disabled. Concatenation allocates the string and runs `toString()` unconditionally.

**The eager edge cases**: parameterized calls still allocate the varargs `Object[]` on every invocation, and when the level *is* enabled the argument's `toString()` runs for real — an entity `toString()` can trigger lazy JPA loading mid-request. For expensive arguments at possibly-disabled levels, SLF4J 2.x fluent logging defers them behind a `Supplier`:

```java
log.atDebug().addArgument(() -> expensiveLookup()).log("x={}"); // supplier only resolved if DEBUG enabled
```

## 3. Sensitive Data Privacy & PII Redaction

Log aggregators are shared across teams, third-party analytics, and security tools. Logging sensitive data violates regulatory frameworks (GDPR, PCI-DSS, HIPAA):

1. **Passwords & Secrets**: Raw passwords, API keys, and private tokens must never enter log statements.
2. **Bearer & JWT Tokens**: Full authentication tokens allow unauthorized session replay. Log only token presence or truncated footprints (`eyJhb...7890`).
3. **PCI-DSS Requirement 3.2**: Primary Account Numbers (PAN) must be masked so only the last 4 digits are visible (`****-****-****-1234`). Card Verification Values (CVV) must **never** be logged under any circumstances.

## 4. Micrometer Core Meter Types

Micrometer is the dimensional instrumentation facade for Spring Boot, translating application metrics into Prometheus, Datadog, or InfluxDB formats:

- **`Counter`**: A monotonically increasing numeric counter. Used for tracking event counts (requests received, items sold, errors encountered).
- **`Timer`**: Measures both short-duration event latency and throughput rate. Internally records call count, total time, and maximum latency.
- **`Gauge`**: An instantaneous snapshot of a variable's current value. Used for current queue depth, active database connections, and memory utilization.
- **`DistributionSummary`**: Tracks the distribution of non-time events (HTTP payload byte sizes, batch sizes).

## 5. Metric Cardinality Explosion

The cardinality of a metric is the total number of unique time series generated by all combinations of its tag (label) keys and values:

$$\text{Total Series} = \prod_{i=1}^{n} |V_i|$$

If a developer tags an HTTP metric with `user_id` ($100,000$ active users) and `order_id` ($1,000,000$ orders):
```java
// Anti-pattern: High-cardinality explosion
meterRegistry.counter("orders.created", "user_id", userId, "order_id", orderId).increment();
```
The application allocates over $10^{11}$ meter entries in memory:
1. `MeterRegistry`'s internal concurrent hash map balloons, consuming all tenured heap memory and triggering a JVM `OutOfMemoryError`.
2. Prometheus scraper requests to `/actuator/prometheus` take tens of seconds to serialize millions of lines, timing out and crashing TSDB indexing.

**The Golden Rule**: Metric tags must be strictly bounded, low-cardinality categorical enums (e.g. `status="SUCCESS|FAILURE"`, `method="GET|POST"`, `tier="STANDARD|PREMIUM"`). Specific entity identifiers belong in structured logs and tracing spans.

## 6. Percentiles vs Arithmetic Averages

Arithmetic means ($\bar{x} = \frac{\sum x_i}{N}$) are notoriously misleading for latency monitoring because software latency distributions are heavily skewed with fat tails:

```mermaid
flowchart LR
    Dist["100 Requests:\n- 99 requests take 10ms\n- 1 request stalls for 10,000ms"]
    Dist --> Avg["Arithmetic Average:\n~109.9ms\n(Appears 'Fast')"]
    Dist --> P99["p99 Percentile:\n10,000ms\n(Exposes Catastrophic Outage)"]
```

Production SLAs and SLOs must be monitored using percentiles:
- **p50 (Median)**: Experience of the typical user.
- **p95 / p99**: Experience of users encountering disk stalls, lock contention, or slow external services.
- **p999**: Extreme tail outliers and JVM Garbage Collection pauses.

Micrometer `Timer.builder("http.requests").publishPercentiles(0.5, 0.95, 0.99)` computes quantile approximations, while `serviceLevelObjectives(...)` exports fixed histogram buckets for Prometheus `histogram_quantile()` queries.

## 7. Distributed Tracing & W3C TraceContext

Distributed tracing follows a transaction as it hops across network microservices:

```mermaid
sequenceDiagram
    autonumber
    participant Gateway as API Gateway (Span 1)
    participant OrderSvc as Order Service (Span 2)
    participant PaymentSvc as Payment Service (Span 3)

    Gateway->>OrderSvc: HTTP GET /orders (Header: traceparent: 00-4bf92...-00f06...-01)
    Note over OrderSvc: Adopts traceId 4bf92...<br/>Creates Child Span 2 (Parent: 00f06...)
    OrderSvc->>PaymentSvc: HTTP POST /charges (Header: traceparent: 00-4bf92...-a1b2c...-01)
    Note over PaymentSvc: Adopts traceId 4bf92...<br/>Creates Child Span 3
```

### W3C TraceContext Specification
The standard propagation header `traceparent` uses a formatted 4-part string:
```text
traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01
             │  │                                │                │
      version┘  └─ trace-id (32 hex chars)       └─ span-id       └─ trace-flags
                                                    (16 hex chars)   (01 = sampled)
```

- **`trace-id`**: Stays identical across all services for the lifetime of the distributed transaction.
- **`span-id`**: Regenerated uniquely for each individual unit of work or remote hop.
- **`tracestate`**: Vendor-specific opaque routing metadata.
- **Baggage**: Key-value pairs propagated across network boundaries alongside trace context.

### Correlation ID vs Trace ID vs Span ID
Three request-scoped identifiers with different owners:

| Identifier | Standard | Generated by | Lifetime | Lives in |
|---|---|---|---|---|
| **Correlation ID** | None — business convention (`X-Correlation-ID`, `X-Request-ID`) | Edge proxy or first service (UUID or business key) | Whole business transaction, incl. replays and batch hops tracing misses | Logs/MDC, custom headers |
| **Trace ID** | W3C TraceContext | Tracing infrastructure at trace start | Constant across all spans of one distributed trace | `traceparent`, spans, MDC |
| **Span ID** | W3C TraceContext | Each service/operation | Single unit of work; regenerated per hop | `traceparent`, one span |

The correlation ID survives where tracing does not (unsampled traces, batch jobs, non-instrumented partners); the trace ID can be dropped by sampling; span IDs are meaningless outside the trace graph. Propagating `traceparent` is automatic in Spring Boot; propagating a correlation ID always requires explicit filters/interceptors.

## 8. Micrometer Observation API

Introduced in Spring Framework 6 and Spring Boot 3, the `Observation` API unifies metrics and distributed tracing into a single programming model:

```java
Observation.createNotStarted("order.payment", observationRegistry)
    .lowCardinalityKeyValue("payment.method", "CARD")   // Exported to BOTH Metrics AND Tracing
    .highCardinalityKeyValue("order.id", orderId)       // Exported ONLY to Tracing (preserves metric cardinality!)
    .observe(() -> paymentClient.charge(orderId, amount));
```

Developers no longer need separate instrumentation for timers and spans; Micrometer Observation orchestrates registered `ObservationHandler` implementations automatically.

## 9. Monitoring Methodologies: RED vs USE

Different system layers require distinct monitoring approaches:

### The RED Method (Request-Driven Architectures)
Applied to HTTP APIs, gRPC services, and messaging consumers:
1. **Rate**: Requests received per second.
2. **Errors**: Requests failing per second.
3. **Duration**: Time taken by requests (percentile distributions).

### The USE Method (Resource / Infrastructure Architecture)
Applied to hardware and container infrastructure (CPU, Memory, Disks, Network, HikariCP, ThreadPools):
1. **Utilization**: Average percentage of time the resource was busy performing work.
2. **Saturation**: Extra work queued waiting for the resource when capacity is exceeded.
3. **Errors**: Count of error events or dropped work items.


## Internals

### 1. Micrometer Observation Lifecycle

The Micrometer Observation API abstracts telemetry through a strict lifecycle state machine. When an application wraps execution in an `Observation`, the following sequence executes:

```mermaid
sequenceDiagram
    autonumber
    actor App as Business Code
    participant Obs as Observation
    participant Reg as ObservationRegistry
    participant Handlers as Registered ObservationHandlers (Metrics & Tracing)

    App->>Obs: Observation.start()
    Obs->>Handlers: onStart(context)
    Note over Handlers: TracingHandler creates OpenTelemetry Span
    App->>Obs: observation.openScope()
    Obs->>Handlers: onScopeOpened(context)
    Note over Handlers: Activates Span in ThreadLocal & MDC
    App->>App: Executes Business Logic
    App->>Obs: scope.close()
    Obs->>Handlers: onScopeClosed(context)
    Note over Handlers: Deactivates Span from ThreadLocal
    App->>Obs: observation.stop()
    Obs->>Handlers: onStop(context)
    Note over Handlers: Timer records duration in MeterRegistry,<br/>TracingHandler ends and exports Span
```

#### Contextual Key-Value Partitioning
The core mechanism protecting against cardinality explosion is the distinction between low and high cardinality tags in `Observation.Context`:

```java
// Low-cardinality KeyValues:
// Stored in MeterRegistry tags AND Span tags
context.addLowCardinalityKeyValue(KeyValue.of("http.status_code", "200"));

// High-cardinality KeyValues:
// Ignored by MeterRegistry; stored ONLY in Span tags and Logback MDC
context.addHighCardinalityKeyValue(KeyValue.of("order.id", "ord-98765-xyz"));
```

When `onStop()` runs:
1. `TimerObservationHandler` queries `context.getLowCardinalityKeyValues()` and registers/updates the Prometheus `Timer`. High-cardinality tags are omitted, ensuring Prometheus memory stays strictly bounded.
2. `TracingObservationHandler` queries both `getLowCardinalityKeyValues()` and `getHighCardinalityKeyValues()`, attaching the full set of attributes to the distributed tracing span.

### 2. Logback Appender Architecture & Async Buffering

When an application calls `log.info("Message {}", arg)`, Logback executes a structured filtering and dispatch pipeline:

```mermaid
flowchart TD
    LogCall["log.info(...)"] --> Turbo["1. TurboFilters\n(Fast global level / MDC filter)"]
    Turbo --> Event["2. Instantiate LoggingEvent\n(Captures Thread, Timestamp, MDC Map, CallerData)"]
    Event --> AppenderFilters["3. Appender Filters\n(ThresholdFilter, EvaluatorFilter)"]
    AppenderFilters --> Async["4. AsyncAppender Buffer\n(ArrayBlockingQueue)"]
    Async --> Worker["5. Worker Thread\n(Drains queue in background)"]
    Worker --> Encoder["6. Encoder / Layout\n(LogstashEncoder serializes to JSON)"]
    Encoder --> Output["7. Destination\n(Stdout, File, Socket)"]
```

#### Synchronous vs Asynchronous Appenders
Standard `ConsoleAppender` or `FileAppender` writes log lines synchronously on the calling business thread:
- If stdout or disk I/O blocks, the business thread stalls.
- Heavy logging under high concurrency causes intense lock contention on the log stream.

`AsyncAppender` decouples the business thread:
1. When `doAppend()` is called, the event is offered to an internal `ArrayBlockingQueue` (default capacity 256).
2. A single dedicated daemon thread drains the queue and executes encoding and I/O.
3. **Queue Saturation Invariant**: By default, when the queue reaches 80% capacity (`discardingThreshold=20`), `AsyncAppender` drops events of level `TRACE`, `DEBUG`, and `INFO`, retaining only `WARN` and `ERROR` to prevent thread stalls.

### 3. Prometheus Scraper & OpenMetrics Exposition

When Prometheus scrapes the Spring Boot Actuator endpoint (`GET /actuator/prometheus`), the following engine executes:

```mermaid
flowchart TD
    Scrape["Prometheus Scraper (HTTP GET)"] --> ActuatorEndpoint["PrometheusScrapeEndpoint"]
    ActuatorEndpoint --> Writer["PrometheusTextFormatWriter"]
    Writer --> Iterate["Iterate over MeterRegistry.getMeters()"]
    Iterate --> MetricFamilies["Convert Meters to MetricFamilySamples"]
    MetricFamilies --> OpenMetrics["Format OpenMetrics Lines:\n# HELP\n# TYPE\nmetric_name{tag1=val1} value timestamp"]
    OpenMetrics --> HTTPStream["Write to HTTP Response Body"]
```

#### The Cost of High Cardinality
If an application contains $500,000$ meter series due to unconstrained tags:
1. `MeterRegistry.getMeters()` allocates millions of temporary sample objects.
2. The endpoint executes multi-megabyte string serialization in memory.
3. The HTTP scrape duration exceeds the Prometheus server's `scrape_timeout` (typically 10s), causing Prometheus to mark the instance as `DOWN` (`up == 0`) and miss scraping windows.

### 4. OpenTelemetry Context & Carrier Propagation

In distributed tracing, context propagation relies on `TextMapPropagator` implementations that inject and extract trace metadata into carrier payloads.

#### Outbound HTTP Injection
When making an outbound HTTP call via `RestClient` or `WebClient`:
1. The tracing instrumentation queries the current active `Span` from `Tracer.currentSpan()`.
2. The `W3CTraceContextPropagator` formats the span context into the standard string:
   $\displaystyle \text{00-}\{\text{traceId}\}\text{-}\{\text{spanId}\}\text{-}\{\text{traceFlags}\}$
3. The propagator sets the HTTP header:
   ```text
   traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01
   ```

#### Inbound Ingress Extraction
When the downstream microservice receives the HTTP request:
1. `TraceFilter` invokes `propagator.extract(carrier, getter)`.
2. If `traceparent` is present, it parses the remote `traceId` and parent `spanId`.
3. It creates a new local `Span` that shares the remote `traceId` and registers the incoming `spanId` as its `parentId`.
4. The local span is activated in `ThreadLocal` storage, updating Logback MDC so that logs emitted by the downstream service automatically carry the same `traceId`.


## Related

- [Code Review](code-review.md) — Analyzing common observability anti-patterns
- [Solutions](solutions.md) — Production implementations and trade-offs
- [Questions](questions.md) — Senior interview questions on metrics, logs, and tracing

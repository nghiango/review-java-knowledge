# Observability Interview Questions

<!-- --8<-- [start:basic] -->
## Basic Questions (10)

### What are the three pillars of observability, and how do their data models and trade-offs differ?

??? question "Reveal answer"
    **Short Answer:**
    The three pillars are:
    1. **Metrics**: Aggregable numeric time-series data (counters, gauges, timers); cheapest to store; alerts on system health but lacks individual request context.
    2. **Traces**: Directed acyclic graphs of spans tracking request journeys across microservices; reveals network latency bottlenecks; requires sampling at scale.
    3. **Logs**: Timestamped structured JSON events; richest contextual payload and stack traces; highest storage and ingestion costs.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q01ThreePillarsOfObservabilityExample.java"
        ```

---

### What is Mapped Diagnostic Context (MDC) in SLF4J, and how does it correlate log lines?

??? question "Reveal answer"
    **Short Answer:**
    MDC is an SLF4J abstraction backed by `ThreadLocal` storage that holds contextual key-value pairs (`traceId`, `userId`, `clientIp`). Logback automatically extracts these pairs and appends them to every log statement executed on that thread, allowing distributed log aggregators to query all log events belonging to a single request.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q02Slf4jMdcBasicsExample.java"
        ```

---

### What are the core meter types in Micrometer?

??? question "Reveal answer"
    **Short Answer:**
    The four primary Micrometer meter types are:
    1. `Counter`: Monotonically increasing value tracking occurrences (requests, errors).
    2. `Timer`: Measures short-duration latency distributions and execution rates.
    3. `Gauge`: Instantaneous sample of variable state (queue depth, active pool connections).
    4. `DistributionSummary`: Measures distributions of non-time numeric quantities (payload sizes, batch item counts).

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q03MicrometerCoreMetersExample.java"
        ```

---

### How does Spring Boot Actuator expose health, metrics, and application information?

??? question "Reveal answer"
    **Short Answer:**
    Actuator exposes production-ready HTTP and JMX endpoints (`/actuator/health` for Kubernetes probes, `/actuator/prometheus` for Prometheus scraping, `/actuator/metrics` for dimensional inspection). Sensitive endpoints (`/actuator/env`, `/actuator/beans`, `/actuator/heapdump`) must be secured via Spring Security or bound to an internal management port (`management.server.port`).

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q04ActuatorEndpointsBasicsExample.java"
        ```

---

### What is structured logging, and why is it superior to human-readable plaintext logs in production?

??? question "Reveal answer"
    **Short Answer:**
    Structured logging formats log lines as machine-parsable JSON with discrete top-level attributes (`timestamp`, `level`, `traceId`, `message`, `userId`). Unlike plaintext logs that require fragile, CPU-heavy regular expression parsing in Logstash/FluentBit, structured JSON logs are indexed instantly and reliably by Elasticsearch, Datadog, or ClickHouse with zero ingestion loss.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q05StructuredJsonLoggingExample.java"
        ```

---

### What is the difference between a trace ID and a span ID in the W3C TraceContext standard?

??? question "Reveal answer"
    **Short Answer:**
    A **Trace ID** (32 hex characters) is a globally unique identifier assigned to an end-to-end user request at ingress that remains unchanged across all microservice hops. A **Span ID** (16 hex characters) identifies a single contiguous segment or operation within a specific service, linking to its caller via a parent span ID.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q06W3cTraceContextBasicsExample.java"
        ```

---

### What is the RED method, and where does it apply?

??? question "Reveal answer"
    **Short Answer:**
    The RED method (Tom Wilkie) applies to request-driven services (HTTP REST, gRPC, GraphQL):
    1. **Rate**: Throughput in requests per second.
    2. **Errors**: Number of failed requests per second.
    3. **Duration**: Distribution of time taken by requests (percentiles p50, p95, p99).

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q07RedMethodMonitoringExample.java"
        ```

---

### What is the USE method, and where does it apply?

??? question "Reveal answer"
    **Short Answer:**
    The USE method (Brendan Gregg) applies to hardware and system resources (CPU, Memory, Disks, Network, HikariCP, Thread Pools):
    1. **Utilization**: Average percentage of time the resource was busy performing work.
    2. **Saturation**: Volume of queued work waiting because capacity is exceeded.
    3. **Errors**: Count of error events or dropped operations.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q08UseMethodMonitoringExample.java"
        ```
---

### Why is parameterized logging (`log.info("x={}", v)`) better than string concatenation?

??? question "Reveal answer"
    **Short Answer:**
    Parameterized logging defers message formatting until after the level check passes. With `log.debug("x={}", v)` on an INFO-level logger, SLF4J discards the event before ever calling `v.toString()` or building the final message string, whereas `log.debug("x=" + v)` concatenates unconditionally — allocating the message string and invoking `toString()` even when nothing is emitted.

    **Internal Mechanism:**
    SLF4J checks the effective level first; only then does the backend (Logback `MessageFormatter`) substitute `{}` placeholders. This removes `isDebugEnabled()` guard boilerplate for the *formatting* cost. However, evaluation is not fully lazy: the varargs call still allocates `new Object[]{v}` on every invocation, and if the level *is* enabled (e.g. logging at `INFO`), the argument's `toString()` runs for real — an entity `toString()` can trigger lazy JPA loading and hit the database.

    **Common Mistake:**
    Assuming parameterized logging makes expensive arguments free. For genuinely expensive values at possibly-disabled levels use the fluent API (`log.atDebug().addArgument(() -> expensive()).log("x={}")`, SLF4J 2.x) whose `Supplier` is only resolved when enabled, or keep an explicit `if (log.isDebugEnabled())` guard.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q31ParameterizedLoggingVsConcatenationExample.java"
        ```

---

### What is the difference between a correlation ID, a trace ID, and a span ID?

??? question "Reveal answer"
    **Short Answer:**
    All three are request-scoped identifiers but differ in ownership and standardization. A **correlation ID** is a business-level convention (e.g. `X-Correlation-ID` header, often a UUID or business key) agreed between systems; it lives in logs/MDC and custom headers. A **trace ID** (32 hex chars) is generated once by tracing infrastructure at trace start and stays constant across all hops. A **span ID** (16 hex chars) is regenerated for every individual operation/hop. See the [trace vs span question](#what-is-the-difference-between-a-trace-id-and-a-span-id-in-the-w3c-tracecontext-standard) for the W3C format.

    **Internal Mechanism:**
    `traceparent` carries only `traceId` + `spanId` + flags — the correlation ID travels in a separate, non-standardized header (`X-Correlation-ID`, `X-Request-ID`). The correlation ID survives replays, batch jobs, and async hops that tracing may not cover; the trace ID is dropped or resampled by the tracing pipeline, and span IDs are meaningless outside the trace graph.

    **Common Mistake:**
    Reusing the trace ID as the business correlation ID: head-based sampling or an absent tracer then produces gaps, and business support tools cannot rely on an ID that only exists inside sampled telemetry.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q32CorrelationIdVsTraceIdVsSpanIdExample.java"
        ```
<!-- --8<-- [end:basic] -->

---

<!-- --8<-- [start:intermediate] -->
## Intermediate Questions (12)

### How does the Micrometer Observation API unify metrics and distributed tracing?

??? question "Reveal answer"
    **Short Answer:**
    The Micrometer Observation API provides a single instrumentation lifecycle (`Observation.start() -> openScope() -> stop()`). Registering `ObservationHandler` listeners allows a single observation block to simultaneously update a Prometheus `Timer` and manage an OpenTelemetry distributed tracing `Span` without duplicated code.

    **Internal Mechanism:**
    Observations separate `lowCardinalityKeyValues` (exported to both metrics tags and trace tags) from `highCardinalityKeyValues` (exported only to trace spans). This dual routing preserves Prometheus TSDB stability while ensuring rich diagnostic attribution in distributed traces.

    **Common Mistake:**
    Creating separate manual calls to `Timer.record()` and `Tracer.nextSpan()` in business services, leading to inconsistent naming, mismatched tag keys, and redundant boilerplate.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q09MicrometerObservationApiExample.java"
        ```

---

### How do you propagate trace context across HTTP boundaries?

??? question "Reveal answer"
    **Short Answer:**
    Distributed trace context is propagated across HTTP boundaries via standardized headers. The modern standard is W3C TraceContext (`traceparent: 00-{traceId}-{spanId}-{flags}`), replacing legacy Zipkin B3 headers (`X-B3-TraceId`, `X-B3-SpanId`). HTTP clients inject active span headers; downstream servers extract them to create child spans.

    **Internal Mechanism:**
    `TextMapPropagator.inject()` reads the active span from `Tracer.currentSpan()` and writes formatted headers into outbound HTTP request metadata. The downstream server's filter runs `TextMapPropagator.extract()`, setting the remote trace ID and parent span ID into the local thread's tracing context and MDC.

    **Common Mistake:**
    Failing to configure `RestClient.Builder` or `WebClient.Builder` with Spring Boot's auto-configured tracing interceptors, causing outbound HTTP calls to drop trace headers and break distributed call trees.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q10TracePropagationHttpHeaderExample.java"
        ```

---

### How do you propagate distributed trace headers across Apache Kafka record headers?

??? question "Reveal answer"
    **Short Answer:**
    Kafka producers inject W3C trace context into `ProducerRecord` headers as UTF-8 byte arrays (header key: `traceparent`). Kafka consumers extract the header before invoking the `@KafkaListener` method, restoring the trace context so downstream processing logs share the originating trace ID.

    **Internal Mechanism:**
    Spring Kafka provides `KafkaTemplate.setObservationEnabled(true)` and `ContainerProperties.setObservationEnabled(true)`. The framework's interceptors automatically write `traceparent` bytes on publish and parse them on consumption, establishing parent-child span links across asynchronous brokers.

    **Common Mistake:**
    Publishing raw records using un-instrumented native `KafkaProducer` instances without passing record headers, causing consumers to generate unrelated root trace IDs that fracture distributed call graphs.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q11TracePropagationKafkaHeadersExample.java"
        ```

---

### How does metric cardinality explosion occur in Prometheus / Micrometer, and how do you prevent it?

??? question "Reveal answer"
    **Short Answer:**
    Metric cardinality explosion occurs when dynamic, high-cardinality attributes (UUIDs, user IDs, emails, timestamps) are added as metric tags. Every distinct combination creates a permanent `Meter` object in the registry. Prevent it by restricting metric dimensions to small, static enums ($< 100$ combinations) and routing dynamic identifiers to structured logs or tracing spans.

    **Internal Mechanism:**
    `MeterRegistry` stores registered meters in a `ConcurrentHashMap` keyed by `Meter.Id(name, tags)`. In Prometheus, each meter becomes an independent time-series entry. Hundreds of thousands of dynamic meters exhaust JVM tenured heap and cause Prometheus scraper timeouts on `/actuator/prometheus`.

    **Common Mistake:**
    Tagging HTTP request timers with `order_id` or `customer_id` thinking it will enable customer-specific metrics in Grafana, only to crash production instances with `OutOfMemoryError`.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q12MetricCardinalityPreventionExample.java"
        ```

---

### Why does arithmetic average latency mislead engineering teams, and how do percentiles solve this?

??? question "Reveal answer"
    **Short Answer:**
    Arithmetic means ($\frac{\sum \text{latency}}{N}$) mask bimodal latency spikes because the massive volume of fast requests dilutes rare, severe delays. Percentiles (p50, p95, p99, p999) sort all observed latencies to report the exact maximum response time experienced by 50%, 95%, or 99% of users, directly revealing tail latency stalls and GC pauses.

    **Internal Mechanism:**
    Micrometer `Timer.publishPercentiles()` maintains a decay-biased histogram (such as HdrHistogram) that bins observations into logarithmic buckets without retaining raw sample objects, allowing bounded-memory quantile estimations.

    **Common Mistake:**
    Setting SLA breach alerts on average latency. An average of 100ms can easily conceal a 10-second hang experienced by 1% of checkout transactions.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q13PercentilesVsAverageLatencyExample.java"
        ```

---

### How do you propagate MDC context across Java thread pools?

??? question "Reveal answer"
    **Short Answer:**
    Because SLF4J MDC relies on `ThreadLocal`, submitting tasks to `ExecutorService` pools leaves worker threads with empty MDC contexts. Propagate context using a `TaskDecorator` or wrapping runnable that captures `MDC.getCopyOfContextMap()` prior to dispatch, sets it on the worker thread, and guarantees `MDC.clear()` in a `finally` block.

    **Internal Mechanism:**
    Spring's `ThreadPoolTaskExecutor.setTaskDecorator(TaskDecorator)` wraps every submitted `Runnable`. The decorator snapshots caller MDC, applies it inside the worker thread prior to `run()`, and clears it upon completion, preventing cross-tenant context leakage in pooled threads.

    **Common Mistake:**
    Setting values in MDC inside an asynchronous worker without a `finally { MDC.clear(); }` block, causing subsequent unrelated tasks executed on that thread to inherit stale correlation IDs.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q14MdcContextTaskDecoratorExample.java"
        ```

---

### How does Micrometer Tracing integrate with OpenTelemetry (OTel) and Brave bridges in Spring Boot 3?

??? question "Reveal answer"
    **Short Answer:**
    Micrometer Tracing acts as a vendor-neutral facade. In Spring Boot 3, adding `micrometer-tracing-bridge-otel` or `micrometer-tracing-bridge-brave` automatically configures the underlying tracer implementation while preserving unified Micrometer Observation annotations (`@Observed`) and OpenTelemetry exporter protocols (OTLP).

    **Internal Mechanism:**
    The bridge translates Micrometer's `TraceContext`, `Span`, and `Tracer` contracts to native OpenTelemetry SDK objects. Spans are batched by an `OtlpHttpSpanExporter` and pushed to an OpenTelemetry Collector daemon over gRPC or HTTP/protobuf.

    **Common Mistake:**
    Mixing both Brave and OpenTelemetry bridge dependencies on the classpath, which causes conflicting auto-configuration beans and duplicate span emissions.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q15OpenTelemetryBridgeIntegrationExample.java"
        ```

---

### How do you configure Logback masking rules to prevent PII and secrets from leaking into log aggregators?

??? question "Reveal answer"
    **Short Answer:**
    PII and secret masking in Logback is enforced using custom `CompositeConverter` or `PatternLayout` extensions that evaluate regular expressions against formatted messages prior to appender output, replacing matching patterns (credit card PANs, SSNs, API tokens) with masked placeholders (`****-****-****-1234`).

    **Internal Mechanism:**
    The custom converter overrides `transform(ILoggingEvent event, String in)`. It executes pre-compiled `Pattern` matchers against the message string, substituting sensitive capture groups before the log event is passed to `AsyncAppender` or serialized into JSON.

    **Common Mistake:**
    Compiling regex patterns dynamically inside the `transform()` method on every log invocation, causing massive CPU contention and GC pressure under high logging throughput.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q16LogbackMaskingPatternExample.java"
        ```

---

### How does Micrometer's `ObservationFilter` customize and sanitize key-values, and when should it be used?

??? question "Reveal answer"
    **Short Answer:**
    `ObservationFilter` intercepts every `Observation.Context` before telemetry signals (meters, spans, logs) are exported, allowing engineers to append global metadata (such as environment, deployment region, or cloud availability zone) or strip high-cardinality/PII values dynamically.

    **Internal Mechanism:**
    When registered with `ObservationRegistry.observationConfig().observationFilter(...)`, all observations pass through `ObservationFilter.map(context)`. The mutated context determines the final low-cardinality key-values exported to Prometheus metrics and high-cardinality key-values attached as span tags.

    **Common Mistake:**
    Mutating context state inside an observation filter in a non-thread-safe manner or re-adding high-cardinality tags that cause Prometheus series explosion.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q24ObservationFilterKeyValuesCustomizationExample.java"
        ```

---

### How do OpenTelemetry Collector pipelines organize Receivers, Processors, and Exporters for resilient telemetry delivery?

??? question "Reveal answer"
    **Short Answer:**
    An OpenTelemetry Collector pipeline processes telemetry data (traces, metrics, logs) through a directed graph of components:
    1. **Receivers**: Ingest data over protocols like OTLP (gRPC/HTTP), Jaeger, Zipkin, or Prometheus scrape.
    2. **Processors**: Transform data in-memory: `memory_limiter` (drops/backpressures when host memory exceeds threshold), `batch` (buffers signals for network efficiency), and `filter`/`attributes` (strips PII or unwanted tags).
    3. **Exporters**: Push batched telemetry to downstream backends (Tempo, Prometheus, Loki, Datadog) with retry and queued buffer support.

    **Internal Mechanism:**
    Processors execute sequentially in the exact order declared under `service.pipelines.<signal>.processors`. Placing `memory_limiter` first is critical so the collector drops or throttles incoming data before allocating memory in downstream batch buffers.

    **Common Mistake:**
    Placing the `batch` processor before `memory_limiter`, causing the collector to crash with OOM under load spikes before the memory limiter can enforce dropping.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q25OtelCollectorPipelinesConfigExample.java"
        ```
---

### How do you propagate correlation IDs between microservices?

??? question "Reveal answer"
    **Short Answer:**
    End-to-end correlation ID propagation has four stages:
    1. **Inbound**: a servlet filter/`WebFilter` reads `X-Correlation-ID` (or `X-Request-ID`); if absent it mints a UUID. The value goes into MDC inside a `try`/`finally { MDC.remove(...) }` so pooled threads never leak it.
    2. **Outbound**: `RestClient`/`WebClient` interceptors and Kafka producer headers re-inject `MDC.get("correlationId")` so downstream services see the same ID. For Kafka, write it as a record header alongside `traceparent` (see the [Kafka trace propagation question](#how-do-you-propagate-distributed-trace-headers-across-apache-kafka-record-headers)).
    3. **Async handoff**: thread pools need a `TaskDecorator` or wrapped executor that snapshots `MDC.getCopyOfContextMap()` at submit time and restores it on the worker (see the [MDC thread-pool question](#how-do-you-propagate-mdc-context-across-java-thread-pools)).
    4. **Response**: optionally echo the ID back so callers can quote it in support tickets.

    **Internal Mechanism:**
    Unlike `traceparent` (W3C-standardized, owned by tracing infrastructure), the correlation ID is a business convention: there is no standard name, format, or sampling semantics. Teams must agree on the header name contractually. Tracing auto-configuration propagates `traceparent` for free; correlation IDs always require explicit filter/interceptor code (or a shared library) because no framework injects them automatically.

    **Common Mistake:**
    Relying on tracing instrumentation to carry the correlation ID — Spring Boot propagates `traceparent` automatically but does nothing for custom business headers, so the ID silently dies at the first service hop.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q33CorrelationIdPropagationMicroservicesExample.java"
        ```

---

### You call `MDC.put("jobId", "42")` on the request thread, then submit work to a pooled `ExecutorService` — what appears in the worker's log line?

Predict the output with Logback's `jobId=%X{jobId}%n` layout:

```java
--8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q36MdcPooledWorkerOutputExample.java:predict"
```

??? question "Reveal answer"
    ```text
    jobId=
    ```

    **Short Answer:** The fresh worker logs an empty/missing `jobId`, not `42`.
    MDC is a `ThreadLocal` map: the request thread and pooled worker have their own maps;
    submitting a task does not copy the caller's context.

    **Internal Mechanism and rare cases:** A long-lived pool can be worse than a fresh one.
    If a previous task left `jobId=previous-job` on the reused worker, it logs that **stale value**
    instead: silent mis-correlation, where the log looks plausible but points at the wrong job.
    The runnable verification below deterministically demonstrates fresh, reused, decorated,
    and post-cleanup execution, in that order:

    ```text
    jobId=
    jobId=previous-job
    jobId=42
    jobId=
    ```

    A second-order ambiguity: Logback's `%X{jobId}` prints an empty string for absent keys,
    so a missing key and an explicitly empty value are indistinguishable in this log layout.

    **Fix / Common Mistake:** Use a `TaskDecorator` (configured on Spring's
    `ThreadPoolTaskExecutor`) or wrapped executor: capture `MDC.getCopyOfContextMap()` on the
    submitting thread, apply `MDC.setContextMap()` inside the worker (or clear for a null snapshot),
    and always `MDC.clear()` in `finally`. Capturing inside the worker is too late; propagation
    without cleanup contaminates the next task. This demo owns the worker task boundary;
    nested wrappers or caller-runs execution should instead restore the previous context in
    `finally` so they do not erase an enclosing scope.

    See [MDC concepts](/topics/observability/concepts.md#mapped-diagnostic-context-mdc),
    [the existing MDC-pool question](/topics/observability/questions.md#how-do-you-propagate-mdc-context-across-java-thread-pools),
    and [async propagation with `@Async` / `CompletableFuture`](/topics/concurrency/questions.md#q42).

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q36MdcPooledWorkerOutputExample.java"
        ```

---

<!-- --8<-- [end:intermediate] -->

---

<!-- --8<-- [start:senior] -->
## Senior Questions (9)

### How do you architect a multi-window multi-burn-rate alerting strategy based on Service Level Objectives (SLOs) and Error Budgets?

??? question "Reveal answer"
    **Short Answer:**
    Google SRE multi-window, multi-burn-rate alerting replaces naive error-rate thresholds by calculating how rapidly the application is consuming its contractual Error Budget across multiple rolling time windows (e.g. 1 hour, 6 hours, 3 days). Critical pages fire only when burn rate is high enough to exhaust budget within days, while slow burns trigger ticketing.

    **Deep Explanation:**
    For an SLO of 99.9% availability over 30 days, the Error Budget is 0.1% of all requests. A burn rate of 1.0 means the budget will be exactly exhausted in 30 days. Alerting requires multiple windows:
    - **14.4x burn rate (1h window)**: Consumes 2% of monthly budget in 1 hour; requires an immediate page to on-call engineers.
    - **6x burn rate (6h window)**: Consumes 5% of budget in 6 hours; requires a high-priority page.
    - **1x burn rate (3-day window)**: Consumes 10% of budget over 3 days; creates a Jira bug ticket for daytime review without waking on-call staff.
    Evaluating both a short window (e.g. 5 minutes) and a long window (e.g. 1 hour) prevents alert flapping from transient spikes.

    **Internal Mechanism:**
    Prometheus evaluates PromQL expressions computing error ratios over duration ranges:
    `rate(http_requests_total{status=~"5.."}[1h]) / rate(http_requests_total[1h]) > (14.4 * 0.001)`.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q17SloErrorBudgetMultiBurnRateExample.java"
        ```

    **Common Mistake:**
    Setting alerts on static error counts (e.g. `errors > 10`), which causes alert fatigue during peak traffic and completely misses outages during low-traffic night hours.

    **Production Consideration:**
    Automate freeze policies: when 100% of the monthly error budget is burned, automated CI/CD gating halts feature deployments until reliability is restored.

    **Follow-up Questions:**
    1. How do you define an SLI (Service Level Indicator) for an asynchronous Kafka consumer?
    2. What is the difference between an SLA, an SLO, and an SLI?

---

### How do you manage trace sampling rates (head-based vs tail-based sampling) in high-throughput distributed architectures?

??? question "Reveal answer"
    **Short Answer:**
    Head-based sampling makes the sampling decision at the ingress edge proxy when the root span begins (e.g. 1% random). Tail-based sampling collects 100% of spans in an OpenTelemetry Collector memory buffer until the trace finishes, ensuring 100% of error traces and p99 high-latency traces are retained while sampling down redundant 200 OK traffic.

    **Deep Explanation:**
    At 100,000 requests per second, storing 100% of distributed traces generates petabytes of trace data and overwhelms storage backends. Head-based sampling is computationally cheap and memory-efficient, but a 1% sample rate misses 99% of rare production errors. Tail-based sampling buffers all spans for a request in the OpenTelemetry Collector cluster for 10–30 seconds. Once the final root span reports an error status or latency $> 2\text{s}$, the entire trace DAG is retained; otherwise, happy-path traces are sampled down to 0.1%.

    **Internal Mechanism:**
    The OpenTelemetry Collector `tail_sampling` processor buffers spans in an LRU trace cache keyed by `traceId`. Rules evaluate span attributes (`error=true`, `http.status_code >= 500`, `duration > 1500ms`) to decide whether to forward the batch to Jaeger/Tempo or discard it.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q18HeadVsTailSamplingStrategiesExample.java"
        ```

    **Common Mistake:**
    Attempting to perform tail-based sampling inside application JVM processes, which consumes vast heap memory and risks garbage collection pauses under traffic spikes.

    **Production Consideration:**
    Route all spans for a given `traceId` to the same OpenTelemetry Collector instance using load-balancer trace-ID hashing, ensuring the collector sees the complete distributed call graph.

    **Follow-up Questions:**
    1. How does W3C TraceContext propagate the `trace-flags` sampled bit?
    2. What happens if a child span emits an error in a trace that was not sampled at the head?

---

### How do you diagnose and troubleshoot production thread pool starvation and deadlocks using thread dumps and Actuator metrics?

??? question "Reveal answer"
    **Short Answer:**
    Diagnose thread pool starvation by monitoring Actuator thread pool metrics (`executor.active`, `executor.queued`) and capturing sequential JVM thread dumps via `jcmd <pid> Thread.dump_to_file` or `GET /actuator/threaddump`. Inspect thread states (RUNNABLE vs WAITING/BLOCKED) and identify lock contention on database connections or synchronized blocks.

    **Deep Explanation:**
    When thread pool starvation occurs, incoming requests queue in memory, latency spikes, and timeouts cascade. A thread dump reveals what threads are actually doing:
    - Many threads in `WAITING (parking)` inside `LinkedBlockingQueue.take()` indicate an idle pool waiting for work.
    - Many threads in `TIMED_WAITING` inside `HikariPool.getConnection()` indicate database connection pool exhaustion.
    - Threads in `BLOCKED` on monitor locks indicate synchronized method contention.
    Taking 3 consecutive thread dumps spaced 10 seconds apart allows identifying threads that are stuck in the exact same call stack versus threads that are actively making progress.

    **Internal Mechanism:**
    `ThreadMXBean.dumpAllThreads(true, true)` invokes JVM native safepoint mechanics to capture thread execution frames, monitor locks (`ObjectMonitor`), and owned synchronizers (`ReentrantLock`).

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q19ThreadDumpDiagnosticsStarvationExample.java"
        ```

    **Common Mistake:**
    Increasing thread pool maximum size when starvation occurs, which worsens database connection contention and increases OS context switching overhead.

    **Production Consideration:**
    Automate thread dump capture: trigger an automated thread dump script when the p99 latency alert fires before Kubernetes restarts or terminates the pod.

    **Follow-up Questions:**
    1. How do thread dumps differ between platform OS threads and Java 21 Virtual Threads?
    2. What Actuator endpoint generates thread contention and CPU profiling data?

---

### How do you design an audit logging architecture that satisfies PCI-DSS, SOC2, and GDPR without impacting hot-path latency?

??? question "Reveal answer"
    **Short Answer:**
    An audit logging architecture decouples audit emission from transaction commit using asynchronous, bounded in-memory queues (LMAX Disruptor or Kafka) and writes events to immutable, append-only Write-Once-Read-Many (WORM) storage (AWS S3 Object Lock) with KMS envelope encryption and cryptographic hash chaining.

    **Deep Explanation:**
    Regulatory compliance mandates strict auditability:
    1. **Immutability & Integrity**: Audit records must not be modifiable or deletable by database administrators. Cryptographic HMAC chaining ($H_n = \text{HMAC}(H_{n-1}, \text{event}_n)$) detects tampering.
    2. **Attribution**: Every event records `actorId`, `timestamp`, `action`, `resourceId`, `clientIp`, and `correlationId`.
    3. **Performance Isolation**: Audit I/O must never block transactional payment or checkout threads. Events are placed onto a non-blocking ring buffer and dispatched asynchronously by background workers.

    **Internal Mechanism:**
    Audit log events are serialized to JSON with encrypted payload segments using AES-256-GCM. Log shipping agents stream events directly to an immutable S3 bucket protected with Object Lock in Compliance Mode.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q20CompliantAuditLoggingArchitectureExample.java"
        ```

    **Common Mistake:**
    Writing audit records synchronously to the primary relational database inside business transactions, multiplying database lock durations and risking audit record loss during transaction rollbacks.

    **Production Consideration:**
    Implement a separate emergency disk-spill buffer so audit events are never dropped even if the centralized logging cluster experiences a network partition.

    **Follow-up Questions:**
    1. How does GDPR "Right to be Forgotten" apply to immutable audit logs?
    2. Why must audit logging occur even when authorization checks fail (403 Forbidden)?

---

### How do you implement zero-overhead observability in high-frequency trading or sub-millisecond systems without GC allocation pressure?

??? question "Reveal answer"
    **Short Answer:**
    Zero-overhead telemetry eliminates heap object allocations on the hot path: using lock-free striped primitives (`LongAdder`), reusable thread-local telemetry buffers, pre-allocated off-heap memory, and compile-time log level gating (`if (log.isDebugEnabled())`) to achieve sub-microsecond recording latency without GC churn.

    **Deep Explanation:**
    In ultra-low-latency architectures, allocating objects (`new String()`, boxed `Double`, `HashMap$Node`) on every transaction generates Young Generation memory churn that triggers garbage collection pauses. Zero-overhead telemetry achieves observability through:
    1. **Zero-Allocation Metrics**: Counters and gauges use `LongAdder` or pre-allocated off-heap arrays.
    2. **Lock-Free Ring Buffers**: Events are published to pre-allocated ring buffers (LMAX Disruptor) without locks or synchronization.
    3. **Binary Serialization**: Encoders serialize fields directly into pre-allocated `ByteBuffer` slices using Chronicle Queue or SBE (Simple Binary Encoding).

    **Internal Mechanism:**
    `LongAdder` maintains a table of cell variables updated using `Unsafe.compareAndSwapLong()`. Threads hash to different cells, completely eliminating CPU cache-line bouncing and lock contention.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q21ZeroOverheadTelemetryMemoryExample.java"
        ```

    **Common Mistake:**
    Using Java `String.format()` or string concatenation inside high-frequency trading loops, allocating millions of ephemeral strings per second.

    **Production Consideration:**
    Pin telemetry worker threads to isolated CPU cores to prevent telemetry I/O from descheduling time-critical trading threads.

    **Follow-up Questions:**
    1. What is Java Flight Recorder (JFR) event recording overhead compared to user-space logging?
    2. How does `Striped64` minimize cache false sharing?

---

### How do Exemplars in Prometheus and OpenTelemetry bridge metrics and distributed traces, and how are they scraped?

??? question "Reveal answer"
    **Short Answer:**
    An **Exemplar** is a reference to data outside the MetricSet—specifically attaching a `trace_id` and `span_id` to a specific metric measurement (such as a latency histogram bucket). In Grafana, clicking on a high-latency spike in a Prometheus chart directly opens the corresponding distributed trace in Tempo/Jaeger without searching through billions of spans.

    **Internal Mechanism:**
    OpenMetrics format defines exemplars using comments appended to metric values: `http_server_requests_seconds_bucket{le="0.5"} 1.0 # {trace_id="4bf92f..."} 1600000000`. When Prometheus scrapes `/actuator/prometheus` with `Accept: application/openmetrics-text`, it parses and stores exemplars in a dedicated TSDB in-memory ring buffer with configurable retention.

    **Common Mistake:**
    Scraping using standard Prometheus text format instead of OpenMetrics (`application/openmetrics-text; version=1.0.0`), which silently strips exemplar comments.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q26PrometheusExemplarTraceCorrelationExample.java"
        ```

---

### How do Exponential Buckets (OpenTelemetry / Prometheus Native Histograms) improve memory efficiency over classic explicit bucket histograms?

??? question "Reveal answer"
    **Short Answer:**
    Classic explicit bucket histograms define static boundary thresholds (e.g. 10–25 buckets). Each bucket creates an independent time series in Prometheus TSDB, multiplying cardinality ($N \text{ series} \times \text{tag combinations}$). Exponential (native) histograms use a dynamic exponential scale formula ($2^{2^{-\text{scale}}}$) stored as a single sparse, compact array, reducing TSDB storage footprint by up to 80% while providing dynamic, high-resolution quantile approximations across wide latency ranges.

    **Internal Mechanism:**
    The bucket index is determined logarithmically: $\text{index} = \lfloor \log_2(\text{value}) \cdot 2^{\text{scale}} \rfloor$. Instead of serializing 20 distinct lines of text per scrape, native histograms serialize zero-count buckets, positive buckets, and negative buckets into a single protobuf payload with run-length encoding.

    **Common Mistake:**
    Setting exponential histogram `scale` too high (e.g. scale > 8), creating hundreds of fine-grained buckets that exceed network scrape bandwidth under burst traffic.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q27ExponentialHistogramMemoryEfficiencyExample.java"
        ```

---

### How does the W3C Baggage API propagate business context across distributed microservices, and how do you protect against security/PII leaks?

??? question "Reveal answer"
    **Short Answer:**
    The W3C Baggage specification (`baggage` HTTP header) propagates user-defined key-value pairs (e.g. `tenant_id`, `client_version`, `feature_flags`) across distributed service hops alongside trace context (`traceparent`). Unlike span attributes (which remain local to one span), baggage travels downstream across every RPC/HTTP hop. Security protection requires an outbound gateway filter or baggage sanitizer that whitelists permitted metadata keys and strips PII, authentication tokens, and oversized headers.

    **Internal Mechanism:**
    Baggage is stored in OpenTelemetry / Micrometer `BaggageManager` context. When an HTTP client issues a request, the `BaggagePropagator` serializes entries into comma-separated `key=value;property=val` pairs according to RFC 7230. A sanitizing interceptor evaluates entries against a strict allowlist before serialization.

    **Common Mistake:**
    Putting sensitive tokens (e.g. bearer JWTs, SSNs, credit card numbers) or high-cardinality unbounded strings into baggage, leaking credentials to third-party downstream APIs and blowing up HTTP header limits (431 Request Header Fields Too Large).

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q28BaggagePropagationSecuritySanitizationExample.java"
        ```
---

### Regex masking is in place, yet PII still reaches the log aggregator. What rare leak paths remain, and how do you close them?

??? question "Reveal answer"
    **Short Answer:**
    Pattern masking (see the [Logback masking question](#how-do-you-configure-logback-masking-rules-to-prevent-pii-and-secrets-from-leaking-into-log-aggregators)) only scrubs the *formatted message*. The rare leak paths it cannot see:
    1. **Exception messages/stack traces**: `throw new IllegalArgumentException("invalid card " + pan)` embeds raw input; the throwable field bypasses message converters entirely.
    2. **Entity `toString()`**: logging a JPA entity dumps lazy-loaded PII fields (and triggers a DB fetch); Lombok/data-class generated `toString()` includes every field by default.
    3. **Error-path arguments**: `catch` blocks that log raw request DTOs/payloads for debugging.
    4. **Tainted MDC**: a filter that puts attacker-controlled values (`password`, `Authorization`) into MDC pollutes every line on the thread.
    5. **Debug left on in prod**: a `DEBUG`-enabled package or `logging.level.*` override re-enables verbose payload logging.
    6. **Client-side logs / raw payload sampling**: browser consoles, mobile log SDKs, and full-payload trace sampling capture data outside server-side masking.

    **Deep Explanation:**
    Fixes that address the *cause* rather than the pattern:
    - **Structured argument allowlists**: log dedicated view records (`UserLogView(id)`) instead of entities; never pass domain objects to a `Logger`.
    - **Exception sanitization**: map exception types to safe message templates; keep the cause chain server-side but never interpolate user input into `getMessage()`.
    - **MDC key allowlist**: scrub `MDC.getCopyOfContextMap()` against permitted keys before events reach appenders.
    - **Process controls**: security review of log statements in PRs, CI checks for `System.out`/raw payload logging, and immutable per-environment log-level config.

    **Common Mistake:**
    Believing a masking converter makes `log.info("user={}", userEntity)` safe — the regex may catch a PAN shape but will not catch a free-form address field or an exception message built upstream.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q34SensitiveDataLeakEdgeCasesExample.java"
        ```

    **Follow-up Questions:**
    1. Why does logging `e.getMessage()` without the stack trace fail *both* security and diagnosability goals?
    2. How do you audit which log statements existed when a leak is discovered retrospectively?
<!-- --8<-- [end:senior] -->

---

<!-- --8<-- [start:scenarios] -->
## Scenario Questions (5)

### Incident: Prometheus scraper crashes with OutOfMemoryError and Grafana alerts go dark during high-traffic flash sale. How do you triage and resolve?

??? question "Reveal answer"
    **Short Answer:**
    The root cause is metric cardinality explosion caused by a developer adding a dynamic tag (e.g. `order_id` or `customer_email`) to a high-frequency metric. Hundreds of thousands of unique series overwhelmed the `MeterRegistry` and caused Prometheus scrape timeouts. Immediately apply a `MeterFilter` to drop the rogue metric tags at runtime, remove the tag in code, and clear Prometheus scrape buffers.

    **Deep Explanation:**
    During the flash sale, 500,000 customers created orders. A newly deployed feature tagged `orders.created.total` with `customer_email`. Each order registered a new `Counter` in `MeterRegistry`. Generating `/actuator/prometheus` scrape output required serializing 500,000 lines of OpenMetrics text (over 80 MB per scrape). The scrape timed out after 10s, Prometheus marked the target as down, and Grafana alert evaluation stopped because metrics were missing.

    **Internal Mechanism:**
    Heap dumps show `MeterRegistry`'s `ConcurrentHashMap` holding millions of `Meter.Id` and `Tag` objects in Tenured Space.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q22IncidentPrometheusCardinalityOomExample.java"
        ```

    **Common Mistake:**
    Restarting pods without configuration changes, which temporarily alleviates heap pressure but crashes again within 10 minutes as customers continue purchasing.

    **Production Consideration:**
    Configure a global `MeterFilter` with maximum meter limits (`MeterFilter.maximumAllowableTags()`) to reject rogue series automatically before they exhaust heap memory.

    **Follow-up Questions:**
    1. How do you configure Prometheus `relabel_configs` to drop high-cardinality metrics at scrape time?
    2. What Micrometer metric tracks total registered meter count?

---

### Incident: Asynchronous payment processing fails silently for 10,000 customers while Grafana error dashboards report 0% failure rate. How do you identify the defect and remediate?

??? question "Reveal answer"
    **Short Answer:**
    The defect is swallowed exceptions in the payment consumer service: code caught `Exception`, logged only `e.getMessage()` without a stack trace, and returned `false` without incrementing an error metric counter. Remediate by tracking operations symmetrically (`status="success|failure"`), passing full `Throwable` objects in log statements, and propagating domain exceptions.

    **Deep Explanation:**
    The payment execution pipeline offloaded transactions to an asynchronous worker thread pool. When a downstream bank API changed its SSL certificate, socket connections threw `SSLHandshakeException`. The application caught `Exception`, printed `log.error("Payment failed: " + e.getMessage())`, and returned `false`. Because `successCounter.increment()` was placed in the try block, it never fired, while no failure counter existed. Grafana dashboards calculating `errors / total` saw 0 errors and evaluated the error rate as 0.00%.

    **Internal Mechanism:**
    Because MDC was not propagated to the worker threads, log lines lacked `correlationId` and were disconnected from the original user checkout requests in Kibana.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q23IncidentSilentFailureMdcLossExample.java"
        ```

    **Common Mistake:**
    Assuming that because error rate dashboards are green, the business process is operating successfully.

    **Production Consideration:**
    Implement end-to-end synthetic transaction probes (canary transactions) that verify business completion through the entire pipeline and alert if completion count drops below baseline.

    **Follow-up Questions:**
    1. How does Micrometer Observation handle exception recording automatically?
    2. Why must failure metrics record the exception class name as a tag?

---

### Incident: High cardinality metrics (raw URL paths with dynamic path variables) crashed Prometheus with OutOfMemoryError. How do you identify the offending meter and remediate?

??? question "Reveal answer"
    **Short Answer:**
    The root cause is instrumenting HTTP endpoints with unparameterized, raw request URIs (e.g. `/api/v1/orders/a1b2-c3d4-e5f6` instead of `/api/v1/orders/{orderId}`) as a metric tag. Every unique order ID created a distinct time series, exploding Prometheus TSDB memory and JVM heap. Immediate remediation: register a `MeterFilter` that replaces raw path values with parameterized templates or applies `MeterFilter.maximumAllowableTags()`, followed by fixing Spring MVC route instrumentation.

    **Deep Explanation:**
    Prometheus TSDB allocates inverted index postings and memory chunks per unique label combination. When an application processes 2 million orders per day with raw URI tags, 2 million unique series are retained in memory. During scrapes, serializing millions of lines of text causes heap exhaustion on both the Spring Boot app and the Prometheus server.

    **Internal Mechanism:**
    Under the hood, `MeterFilter.replaceTagValues("uri", patternReplacer)` mutates meter tags at creation time. If the tag already exists, the counter lookup returns the shared existing meter instance, consolidating millions of ephemeral paths into a single static series.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q29IncidentMetricCardinalityCrashExample.java"
        ```

    **Common Mistake:**
    Attempting to restart Prometheus or scale up RAM without filtering the metric at the application source; cardinality immediately re-accumulates and crashes the server again.

    **Production Consideration:**
    Enforce architectural linting or CI tests verifying that all custom metrics use low-cardinality enum values or parameterized route patterns.

    **Follow-up Questions:**
    1. How does `MeterFilter.maximumAllowableTags()` protect registries against sudden rogue tags?
    2. How does Prometheus `metric_relabel_configs` drop high-cardinality labels at scrape time?

---

### Incident: Asynchronous tasks submitted via thread pools dropped MDC logging and distributed trace spans, breaking trace continuity across microservice calls. How do you diagnose and fix thread context loss?

??? question "Reveal answer"
    **Short Answer:**
    Distributed tracing and SLF4J MDC rely on `ThreadLocal` storage. When tasks are offloaded to an asynchronous executor (`@Async`, `CompletableFuture`, or `ExecutorService`), worker threads execute in a separate thread context where `ThreadLocal` values are unset (`null`). Logs show empty trace/span IDs, and downstream HTTP calls send blank `traceparent` headers. Remediate by decorating thread pool executors with Spring's `TaskDecorator` or Micrometer's `ContextExecutorService` to capture, snapshot, and restore context.

    **Deep Explanation:**
    Modern tracing frameworks snapshot the active `TraceContext` or `ObservationThreadLocalAccessor` when a task is submitted to an executor. The wrapper copies the snapshot to the target worker thread right before `Runnable.run()` executes, and clears the context in a `finally` block to prevent thread contamination in pooled threads.

    **Internal Mechanism:**
    Spring Boot provides `ThreadPoolTaskExecutor.setTaskDecorator(new ContextPropagatingTaskDecorator())`. During task dispatch, `ContextRegistry.getInstance().snapshot()` captures all registered thread locals (SecurityContext, Tracing, MDC) and mounts them on the worker thread for the duration of the task.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q30IncidentAsyncContextLossTraceDropExample.java"
        ```

    **Common Mistake:**
    Using `InheritableThreadLocal` as a naive workaround; `InheritableThreadLocal` copies state only when a *new thread is spawned*, not when tasks are reused across worker threads in a pre-warmed thread pool.

    **Production Consideration:**
    Enable automatic context propagation via `Hooks.enableAutomaticContextPropagation()` for reactive pipelines and set global task decorators for all Spring task executors.

    **Follow-up Questions:**
    1. Why does `InheritableThreadLocal` cause memory leaks and stale data in pooled thread environments?
    2. How does Java 21+ Scoped Values (`java.lang.ScopedValue`) address thread-local propagation across structured virtual threads?

---

### Incident: Users report intermittent payment failures that vanish whenever engineers add logging; the errors only appear under load and cannot be reproduced in staging. How do you investigate without knowing the root cause?

??? question "Reveal answer"
    **Short Answer:**
    This is a Heisenbug signature: the act of observing (extra logging, breakpoints, reduced traffic) perturbs timing enough to hide the defect — usually a race condition, pool-exhaustion window, or timing-dependent cache check. Do not raise log volume globally. Instead: ensure every request event carries a correlation ID, capture 100% of error traces via tail-based sampling or exemplars, emit a structured error event with bounded attributes (node, revision, payload class), and group failures by cohort to find the discriminating dimension.

    **Deep Explanation:**
    1. **Correlation IDs first**: without a per-request ID you cannot join the failing request's logs across services after the fact.
    2. **Sampling that keeps errors**: head-based sampling at 1% discards exactly the rare traces you need; tail-based sampling in the OTel Collector retains every trace whose root span reports an error, and exemplars link the error metric spike directly to a stored trace (see the [sampling question](#how-do-you-manage-trace-sampling-rates-head-based-vs-tail-based-sampling-in-high-throughput-distributed-architectures) and the [exemplar question](#how-do-exemplars-in-prometheus-and-opentelemetry-bridge-metrics-and-distributed-traces-and-how-are-they-scraped)).
    3. **Cohort analysis**: group errors by node/pod, deploy revision, payload size/shape, tenant class, and wall-clock timing around scheduled jobs. A fleet-wide 0.5% error rate that is 100% on `pod-3` running a canary revision turns a ghost into a rollback decision.
    4. **Traffic replay**: once a cohort is isolated, replay the failing inputs (with approved redaction) against a staging instance on the same revision — reproducing the *conditions*, not guessing the cause.
    5. **Rare cohorts to check**: a single bad node (failed deploy, corrupted local cache, clock skew breaking token expiry comparisons) or a single input shape (oversized payload, unicode edge case) are the classic "works everywhere except..." cases.

    **Internal Mechanism:**
    Adding a synchronous log line inside a hot synchronized/lock region lengthens the hold time and can serialize contenders, hiding a race; `AsyncAppender` backpressure can similarly stall threads past the window where the bug triggers. Prefer bounded, pre-sized instrumentation (counters, ring buffers, JFR events) that adds nanoseconds, not I/O.

    ??? example "Example"
        ```java
        --8<-- "modules/22-observability/src/examples/java/lab/observability/questions/Q35IncidentHeisenbugIntermittentErrorsExample.java"
        ```

    **Common Mistake:**
    Turning on `DEBUG` for the whole service "to catch it in the act" — the extra allocation and I/O both hides the bug and degrades production, while the flood of unfiltered logs buries the evidence.

    **Production Consideration:**
    Time-box and scope temporary diagnostics: enable targeted detail on one canary node or one tenant cohort behind a flag, with automatic expiry and an access-controlled path for the captured payloads.

    **Follow-up Questions:**
    1. Why can `InheritableThreadLocal` or synchronized logging perturb timing enough to hide a race condition?
    2. How do error exemplars shorten the path from a Prometheus alert to a concrete failing trace?

### How would you implement distributed tracing to identify which microservice contributes the maximum latency to a single user request?

??? question "Reveal answer"

    **TODO:** Answer pending.

<!-- --8<-- [end:scenarios] -->

---

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### How does observability differ from monitoring?

??? question "Reveal answer"
    - **Monitoring checks known conditions; observability supports new questions about behavior.**
    - **Mechanism:** metrics summarize trends, logs record discrete context, traces connect causality, and profiles explain resource cost. RED and USE organize service and resource signals.
    - **Failure:** many dashboards without correlation or bounded labels still cannot explain one slow request. More logs can obscure evidence and increase cost.
    - **Fix:** instrument critical boundaries, latency distributions, queue waits, and business outcomes; link requests, events, and transitions through safe identifiers.
    - **Trade-off:** sampling, storage, and privacy constrain detail. Define what must remain measurable when exporters or backends fail.
    - **Follow-up:** Which unknown production question can your current telemetry answer without a redeploy?
    - **Takeaway:** Optimize investigative capability, not telemetry volume.

### What should a commerce service measure through Micrometer and Prometheus?

??? question "Reveal answer"
    - **Cover user outcomes, asynchronous progress, and shared resource saturation.**
    - **Mechanism:** HTTP count/duration/error histograms, Hikari acquisition/pending, outbox age/rate, consumer lag, compensation outcomes, and cache loads explain critical paths.
    - **Failure:** a successful HTTP response can hide a stuck order; raw URIs or user IDs create unbounded series. A gauge without a live strongly retained source may disappear.
    - **Fix:** choose bounded label sets and units, register metrics predictably, and verify actual scraped names; distinguish empty backlog from absent telemetry.
    - **Trade-off:** histograms multiply series by buckets and label combinations; budget cardinality before adding dimensions.
    - **Follow-up:** Which metrics still reveal stalled processing when no client instance is alive?
    - **Takeaway:** Measure the business pipeline, not only the web server.

### How do SLOs and burn-rate alerts improve on short static thresholds?

??? question "Reveal answer"
    - **Page on user-impacting budget consumption with fast and slow confirmation windows.**
    - **Mechanism:** define eligible events, good outcomes, target, and window; burn rate compares bad-event ratio to the allowed error ratio. Latency SLOs can classify requests at a fixed threshold.
    - **Failure:** a one-minute p95 alert is not a monthly availability SLO; low traffic and missing data can give misleading ratios.
    - **Fix:** use multi-window alerts, explicit no-data behavior, actionable runbooks, and ownership. Separate asynchronous freshness SLOs from HTTP success.
    - **Trade-off:** symptom alerts reduce noise but need cause dashboards for diagnosis; test quiet and low-volume cases too.
    - **Follow-up:** How are 429/503 responses and planned maintenance counted?
    - **Takeaway:** Define the denominator before promising reliability.

### Why can you not average pod p95 values?

??? question "Reveal answer"
    - **Quantiles are not additive and averaging loses traffic weighting and distribution shape.**
    - **Mechanism:** for compatible classic histograms, aggregate bucket rates across relevant pods, retaining `le`, then compute the quantile; preserve route/service dimensions as needed.
    - **Failure:** averaging a low-traffic slow pod and a high-traffic fast pod invents a percentile. Incompatible bucket layouts or sparse samples distort interpretation.
    - **Fix:** use histogram-based aggregation and inspect sample volume, tails, errors, and saturation together. Prefer SLO-aligned bucket boundaries for threshold SLIs.
    - **Trade-off:** histograms approximate values; more buckets improve resolution but increase series cost.
    - **Follow-up:** Why does an arrival-rate load test still need dropped-iteration accounting?
    - **Takeaway:** Aggregate observations before calculating percentiles.

### How do you detect an alert that queries a nonexistent metric?

??? question "Reveal answer"
    - **Test telemetry and rules as a contract, including missing-series behavior.**
    - **Mechanism:** PromQL often returns an empty vector for missing data instead of a failing alert. Exported names can differ from registration names through naming conventions.
    - **Failure:** dashboards and runbooks refer to different backlog gauges, so a critical failure is invisible; a configured alert depends on an instrumentation feature that is disabled.
    - **Fix:** scrape a representative application, validate expected names/labels, exercise alert rules with fixtures, and add appropriately scoped absence checks and scrape-health alerts.
    - **Trade-off:** absence can be normal for lazy metrics or empty workloads; initialize or model that state deliberately.
    - **Follow-up:** How do you test the notification path as well as the rule expression?
    - **Takeaway:** An alert that never fires may be broken, not reassuring.

### Is propagating trace IDs equivalent to distributed tracing?

??? question "Reveal answer"
    - **Correlation without exported spans is useful but does not provide a searchable trace graph.**
    - **Mechanism:** observations create spans; propagation carries context; a configured exporter and collector deliver retained data. Async outbox publication requires persisted context or a deliberate span link.
    - **Failure:** IDs appear in logs but no exporter is active; sampling drops all interesting failures; baggage carries secrets or unbounded values.
    - **Fix:** verify HTTP/message propagation, exporter connectivity, sampling, and queue delays in an end-to-end trace. Prefer bounded metadata and appropriate links for long-lived asynchronous work.
    - **Trade-off:** head sampling is cheap but may miss errors; tail sampling needs collector capacity and delayed decisions. This lab's bridge differs from the case study's Brave example.
    - **Follow-up:** Should a replayed historical event become a child of a months-old request span?
    - **Takeaway:** Creation, propagation, export, and retention are separate checks.

### What makes structured logs useful without leaking data?

??? question "Reveal answer"
    - **Record decisions and safe context once at the boundary with stable fields.**
    - **Mechanism:** JSON and scoped MDC support filtering by service, version, trace, operation, and bounded outcome. Async boundaries require explicit context handling.
    - **Failure:** raw payloads expose PII; repeated exception logging multiplies noise; attacker-controlled fields permit log injection or storage abuse.
    - **Fix:** redact allowlisted fields, cap lengths, restore context in finally, and avoid logging credentials or authorization tokens. Preserve causes and suppressed failures in protected server logs.
    - **Trade-off:** sampling reduces cost but must retain meaningful counts elsewhere; parameterized logging avoids formatting costs, not eager evaluation of expensive arguments.
    - **Follow-up:** How is sensitive diagnostic access audited and retention limited?
    - **Takeaway:** Good logs explain decisions without reproducing the user's secrets.

### Orders are missing and the outbox is aging: where do you look?

??? question "Reveal answer"
    - **Locate the first durable hop that stopped progressing.**
    - **Diagnosis:** confirm the command row and outbox identity, compare oldest unpublished age and drain rate, then inspect claim locks/leases, scheduler progress, broker acknowledgments, and ISR errors.
    - **Fix:** repair the failed dependency or worker, then drain within database and broker limits. Increasing batch size or replicas before understanding claims can amplify duplicates and pressure.
    - **Verify:** reconcile event identities and business effects, not only backlog depth; confirm the oldest age and user freshness recover.
    - **Trade-off:** deleting stuck rows hides symptoms and loses intent. Preserve evidence and use reviewed repair/replay tools.
    - **Follow-up:** How would you distinguish a stopped relay from a relay that publishes but cannot mark completion?
    - **Takeaway:** Follow durable evidence before tuning throughput.

### A read endpoint's p95 regresses: how do you narrow it down?

??? question "Reveal answer"
    - **Split by revision, pod, route, and dependency while preserving the timeline.**
    - **Diagnosis:** compare cache-hit distributions, connection wait, replica fallback, SQL plans, CPU throttling, GC, and ingress retries. A single trace shows path cost; distributions show prevalence.
    - **Fix:** roll back a correlated change if safe, reduce harmful traffic, then repair the measured bottleneck. Do not scale the app into a saturated DB.
    - **Verify:** replay the representative workload and compare p50/p95/p99 plus errors and saturation at the same offered rate.
    - **Trade-off:** warm caches or reduced traffic can conceal a regression; record both offered and completed requests.
    - **Follow-up:** Why might p99.9 be terrible while p99 appears healthy?
    - **Takeaway:** Correlation narrows hypotheses; controlled evidence establishes cause.

### Something is wrong in production: what is your incident method?

??? question "Reveal answer"
    - **Scope impact, stabilize service, test hypotheses, and preserve evidence.**
    - **Mechanism:** establish incident ownership and timeline; compare changes and dimensions; follow one concrete request across edge, app, queues, and dependencies.
    - **Failure:** random restarts erase evidence; concurrent uncoordinated changes make results uninterpretable. Correlation with a deploy is evidence, not proof.
    - **Fix:** prefer reversible mitigations, record actions and expected outcomes, communicate uncertainty, and collect minimally invasive diagnostics before disruptive actions when safe.
    - **Trade-off:** urgent mitigation can precede full diagnosis, but requires an impact-aware rollback plan and verification of business correctness.
    - **Follow-up:** Which observation would falsify your leading hypothesis?
    - **Takeaway:** Run an evidence-driven incident, not a guessing contest.

### Latency is high but CPU is low: what does that suggest?

??? question "Reveal answer"
    - **Look for queueing or waiting rather than assuming insufficient CPU.**
    - **Diagnosis:** compare repeated thread dumps, pool pending, dependency timing, locks, scheduler delays, and network waits. Thread state alone does not identify the responsible resource.
    - **Failure:** more threads deepen connection queues; retries turn slow dependencies into overload; a blocked event loop may show little overall CPU usage.
    - **Fix:** bound waiting, shorten transaction/resource hold time, isolate dependencies, and remove the observed bottleneck before scaling.
    - **Trade-off:** fail-fast rejection lowers successful throughput during overload but can preserve latency and recovery for admitted work.
    - **Follow-up:** What distinguishes low load from a system stalled before it can accept requests?
    - **Takeaway:** Waiting time is often the missing latency budget.

### An accepted order is missing from GET: how do you investigate its data flow?

??? question "Reveal answer"
    - **Trace one operation identity through durable state, publication, projection, and cache.**
    - **Diagnosis:** verify the committed command, outbox row and publication outcome, topic/partition/offset, DLQ, consumer progress, read-model version, replica visibility, and each cache tier.
    - **Failure:** replay before finding the missing hop can create external duplicates; reading a lagging replica can falsely suggest data loss.
    - **Fix:** repair the failed hop and use audited idempotent replay/reconciliation. Clear only the affected cache scope after confirming authoritative state.
    - **Trade-off:** broad cache flushes and consumer rewinds are quick but impose load and replay effects; prefer targeted recovery.
    - **Follow-up:** How does the client distinguish projection pending from an order that never committed?
    - **Takeaway:** Prove where progress stopped before restarting the pipeline.

### How do you diagnose intermittent errors that cannot be reproduced?

??? question "Reveal answer"
    - **Improve discrimination before increasing log volume indiscriminately.**
    - **Diagnosis:** group by revision, pod/node, endpoint, payload size, tenant class, and timing around scheduled work. Compare latency spikes with configured deadline values and retry activity.
    - **Failure:** averages hide a rare bad pod; sampling drops the only useful trace; logs expose high-cardinality or personal data while adding little causal evidence.
    - **Fix:** add bounded targeted instrumentation, preserve failing inputs through approved redaction, capture slow/error traces, and reproduce the minimal conditions in staging.
    - **Trade-off:** temporary diagnostics require expiry, access control, overhead monitoring, and a rollback path.
    - **Follow-up:** Could shared dependency failover or shutdown races explain the timing?
    - **Takeaway:** Turn an intermittent symptom into a testable cohort.

### What runs when `log.debug("Processing user: " + user.getName())` executes with DEBUG disabled?

```java
public void process(User user) {
    log.debug("Processing user: " + user.getName());
}
```

Canonical: [Parameterized logging](#why-is-parameterized-logging-loginfox-v-better-than-string-concatenation)

??? question "Reveal answer"
    - **Nothing is logged — but the concatenation still runs.**
    - `user.getName()` and the string build happen **before** `debug()` checks the level; the cost is paid on every call.
    - **Rare case:** if `getName()` is expensive (lazy JPA load), a disabled debug line can still hit the database.
    - **Fix:** `log.debug("Processing user: {}", user.getName())` defers formatting; `log.atDebug().addArgument(() -> expensive())` defers even the argument.
    - **Takeaway:** guards belong around expensive arguments, not around the log call you already paid for.

### What `jobId` do pooled workers log when `MDC.put` happens only on the submitting thread?

```java
ExecutorService pool = Executors.newFixedThreadPool(2);

for (int i = 0; i < 3; i++) {
    MDC.put("jobId", "JOB-" + i);
    pool.submit(() -> log.info("Processing"));
}

MDC.clear();
```

Merged from: scratch Q5 + Q7
Canonical: [MDC across thread pools](#how-do-you-propagate-mdc-context-across-java-thread-pools) · [Predict-the-output interaction](#you-call-mdcputjobid-42-on-the-request-thread-then-submit-work-to-a-pooled-executorservice-what-appears-in-the-workers-log-line)

??? question "Reveal answer"
    - **Workers log `jobId=` empty — not `JOB-0/1/2`.**
    - MDC is a `ThreadLocal` map: the `put` calls update the **main** thread; each worker reads its own MDC.
    - **Rare case:** a reused worker can log a **stale** `jobId` from an earlier task that forgot `clear()` — a plausible-looking wrong value is worse than an empty one.
    - `MDC.clear()` on main does not touch worker threads.
    - **Fix:** capture `MDC.getCopyOfContextMap()` at submit time, `setContextMap` inside the task, `MDC.clear()` in `finally` — or a `TaskDecorator`/wrapped executor.
    - **Takeaway:** correlation context must be carried to the worker; it never follows the task.


## Related

- [Concepts](concepts.md) — Three pillars, structured logging, and metric dimensions
- [Code Review](code-review.md) — Broken examples demonstrating context loss and cardinality bugs
- [Solutions](solutions.md) — Production solutions for context propagation and histograms

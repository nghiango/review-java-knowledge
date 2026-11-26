# Resilience Concepts

Resilience is not merely error handling; it is the deliberate containment of blast radius in distributed systems. When dependencies fail, resilient systems shed load, fail fast, and degrade gracefully.

## 1. Timeout Hierarchy

A robust microservice establishes a clear timeout hierarchy:

```mermaid
flowchart TD
    subgraph ExecutionDeadline["End-to-End Execution Deadline: TimeLimiter (3000ms)"]
        subgraph Attempt1["Attempt 1"]
            C1["Connect Timeout (500ms)"] --> R1["Socket Read Timeout (1000ms)"]
        end
        Backoff["Backoff + Jitter (200ms)"]
        subgraph Attempt2["Attempt 2"]
            C2["Connect Timeout (500ms)"] --> R2["Socket Read Timeout (1000ms)"]
        end
        Attempt1 --> Backoff --> Attempt2
    end
```

- **Connect Timeout**: Maximum time spent completing the TCP 3-way handshake (SYN, SYN-ACK, ACK) or TLS session negotiation. Typical value: $200\text{ms} - 1000\text{ms}$.
- **Socket Read Timeout**: Maximum time of inactivity between two consecutive data packets received across the established TCP connection. Typical value: $1\text{s} - 3\text{s}$.
- **Execution / Overall Timeout (TimeLimiter)**: End-to-end deadline capping total elapsed wall-clock time across all retry attempts, backoffs, and execution steps.

## 2. Retries, Amplification, and Jitter

### The Danger of Retry Amplification
If three tiers of microservices each retry 3 times upon failure:

$$\text{Total Requests} = 3_{\text{Tier 1}} \times 3_{\text{Tier 2}} \times 3_{\text{Tier 3}} = 27\times \text{ load}$$

This multiplier transforms a modest 10% traffic spike into a crushing 270% overload on the deepest dependency.

### Jitter Algorithms
When hundreds of concurrent requests fail simultaneously (e.g. during a network blip), deterministic exponential backoff synchronizes retries into periodic spikes. Jitter introduces stochastic delay to break synchronization.

```mermaid
xychart-beta
    title "Deterministic Backoff vs Full Jitter Traffic Distribution"
    x-axis ["0s", "0.5s", "1.0s", "1.5s", "2.0s", "2.5s", "3.0s"]
    y-axis "Concurrent Requests" 0 --> 1000
    bar [0, 950, 0, 900, 0, 850, 0]
    line [100, 180, 150, 140, 160, 130, 120]
```

- **No Jitter (Deterministic)**: $t = \text{base} \times 2^{\text{attempt}-1}$ (generates thundering herds).
- **Full Jitter**: $t = \text{random}(0, \min(\text{cap}, \text{base} \times 2^{\text{attempt}-1}))$. AWS architecture research proves Full Jitter delivers the lowest downstream contention and shortest recovery times.
- **Equal Jitter**: $t = \frac{\text{temp}}{2} + \text{random}(0, \frac{\text{temp}}{2})$, preserving a guaranteed minimum backoff floor.
- **Decorrelated Jitter**: $t = \min(\text{cap}, \text{random}(\text{base}, t_{\text{prev}} \times 3))$, where each sleep depends on the prior sleep without fixed exponential multipliers.

## 3. Circuit Breaker States & Transitions

A Circuit Breaker acts as an electrical fuse for network calls:

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN : Failure rate >= threshold OR Slow call rate >= threshold
    OPEN --> HALF_OPEN : After waitDurationInOpenState elapsed
    HALF_OPEN --> CLOSED : Probe calls success rate >= threshold
    HALF_OPEN --> OPEN : Probe calls failure rate >= threshold
```

- **CLOSED**: Normal operation. Remote calls pass through. Invocations are recorded in a sliding window.
- **OPEN**: Downstream is failing. Calls fail fast immediately with `CallNotPermittedException` without touching the network, preserving worker threads.
- **HALF_OPEN**: Recovery trial state. A small, configured number of trial requests (`permittedNumberOfCallsInHalfOpenState`) are allowed through to probe downstream health.

## 4. Sliding Window Types

Resilience4j implements two sliding window formats:
1. **Count-Based**: Evaluates the outcome of the last $N$ calls (e.g. last 50 calls). Best for steady, high-throughput traffic.
2. **Time-Based**: Evaluates outcomes across the last $N$ seconds, bucketing calls into ring segments. Best for bursty or low-frequency traffic where 50 calls might span hours.

## 5. Bulkhead Concurrency Isolation

Bulkheads prevent failure in one compartment of a ship from sinking the entire vessel:
- **Semaphore Bulkhead**: Limits concurrent execution count using a thread-local counter (`AtomicInteger` or `Semaphore`). Does not spawn threads; blocks the calling thread if saturated. Best for Virtual Threads (Project Loom) and low-overhead microservices.
- **ThreadPool Bulkhead**: Executes calls asynchronously on dedicated bounded thread pools with bounded task queues. Provides full CPU and thread isolation; if the thread pool fills up, calling threads are rejected without blocking.

## 6. Rate Limiting vs Load Shedding

- **Rate Limiting**: Protects downstream APIs from client abuse based on tokens or fixed intervals (Token Bucket, Leaky Bucket). Rate limiters are **client-centric** contracts.
- **Load Shedding**: Protects the server itself when resources (CPU, heap, garbage collection pause, queue latency) breach critical saturation thresholds. Load shedders reject low-priority or non-essential traffic to prioritize critical checkout and payment requests.

## 7. Fallback & Graceful Degradation

When calls fail or circuits open, resilience decorators intercept the exception:
- **Cached Stale Value**: Return data from a local read-through cache (e.g. Caffeine).
- **Default Stub**: Return sensible defaults (e.g. empty recommendation list, generic greeting).
- **Asynchronous Compensating Queue**: Enqueue the mutation to a local dead-letter store or transactional outbox for background reconciliation.


## Internals

Understanding how Resilience4j operates under the hood enables engineers to optimize performance, eliminate race conditions, and correctly tune production metrics.

### 1. Resilience4j Decorator Pipeline Order

Resilience4j provides Spring AOP aspects and functional functional composition. When multiple annotations are stacked on a Spring bean method, the default Spring AOP order is:

```mermaid
flowchart TD
    MethodCall["Client Method Call"] --> RetryAspect["1. RetryAspect (Order = LOWEST_PRECEDENCE - 3)"]
    RetryAspect --> CBAspect["2. CircuitBreakerAspect (Order = LOWEST_PRECEDENCE - 2)"]
    CBAspect --> RLAspect["3. RateLimiterAspect (Order = LOWEST_PRECEDENCE - 1)"]
    RLAspect --> TLAspect["4. TimeLimiterAspect (Order = LOWEST_PRECEDENCE)"]
    TLAspect --> BHAspect["5. BulkheadAspect (Order = HIGHEST_PRECEDENCE)"]
    BHAspect --> TargetMethod["Target Business Execution"]
```

#### Why This Order Matters
1. **Retry is Outermost**: If a call fails or times out, the `Retry` aspect catches the exception and re-executes the inner pipeline.
2. **CircuitBreaker is Inside Retry**: The circuit breaker records **each individual attempt** rather than the overall user invocation. If an operation fails 3 times across retries, the circuit breaker window records 3 separate failures.
3. **RateLimiter is Inside CircuitBreaker**: When the circuit is `OPEN`, calls are rejected immediately before consuming rate limiter permits.
4. **TimeLimiter Wraps Bulkhead**: The execution timeout cancels the task and releases the bulkhead semaphore or thread pool worker.

### 2. Sliding Window Data Structures

Resilience4j uses lock-free ring buffers to compute failure and slow-call rates with minimal memory overhead:

#### Count-Based Sliding Window: RingBitSet
A `FixedSizeSlidingWindow` allocates an internal `RingBitSet` represented as a `long[]` array:
- Each call result is encoded as a single bit: `0` for SUCCESS, `1` for FAILURE.
- An atomic index `head` tracks the current insertion position via bit-masking:
  ```java
  int index = (int) (head.getAndIncrement() % size);
  ```
- Failure rate computation is $O(1)$: it maintains an atomic `totalFailures` counter by subtracting the overwritten bit and adding the new bit upon ring wrap-around.

#### Time-Based Sliding Window: Epoch Bucketing
The `TimeBasedSlidingWindow` divides the window of $N$ seconds into discrete 1-second buckets arranged in a circular array:
- Each bucket contains two atomic integers: `successCount` and `failureCount`.
- When an invocation completes, the epoch second calculates the active bucket index:
  ```java
  int bucketIndex = (int) (epochSecond % windowSize);
  ```
- Buckets older than $N$ seconds are lazily cleared when written to.

### 3. Bulkhead Concurrency Mechanics

#### SemaphoreBulkhead
The `SemaphoreBulkhead` uses a lock-free atomic state machine rather than `java.util.concurrent.Semaphore`:
- It packs available permits and waiting thread counters into a single `AtomicReference` or `AtomicInteger`.
- Threads call `tryAcquirePermission()` with an optional timeout duration. If permits are exhausted, caller threads wait using `LockSupport.parkNanos()`.

#### ThreadPoolBulkhead
The `ThreadPoolBulkhead` wraps an isolated `ThreadPoolExecutor`:
- Calls must return a `CompletionStage<T>`.
- Invocations are submitted to a bounded `ArrayBlockingQueue`. If the queue is full, the task is rejected immediately with a `BulkheadFullException`.

### 4. Virtual Threads (Project Loom) Interaction

In JDK 21+, virtual threads make thread pool bulkheads largely obsolete:
- Virtual threads are ultra-lightweight ($<1\text{KB}$ memory) and can be created per request without pool limits.
- Wrapping virtual threads in a `ThreadPoolBulkhead` forces carrier threads to switch contexts and introduces unnecessary queueing overhead.
- **Best Practice for Java 21+**: Use `SemaphoreBulkhead` with virtual threads to cap concurrent downstream socket connections without thread-pool bottlenecks.

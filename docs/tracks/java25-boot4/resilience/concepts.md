# Modern Resilience Concepts: Spring Boot 4 & Java 25

!!! info "Delta from baseline"
    Baseline resilience concepts in [`modules/18-resilience`](../../../topics/resilience/concepts.md) focus on Resilience4j annotations (`@Retry`, `@CircuitBreaker`, `@RateLimiter`) and thread pool bulkheads.
    This page covers modern retry mechanics, carrier thread safety, and jittered backoffs under Spring Boot 4 and Java 25.

---

## 1. Native Functional Resilience vs Heavy Decorator AOP

In traditional Spring Boot 3 architectures, resilience was predominantly added via external libraries such as Resilience4j:
- Required heavy annotations (`@Retry(name = "backendA")`, `@CircuitBreaker(name = "backendA")`).
- Relied on Spring AOP proxy interception, creating multiple nested proxy layers around every bean invocation.
- Required external configuration hierarchies in `application.yml` coupled to third-party metric binders.

In Spring Boot 4 and Spring Framework 7, resilience is increasingly embraced as a composable functional pipeline:
- Lightweight programmatic engines can wrap `Supplier<T>` or `Runnable` actions directly.
- Avoids bytecode manipulation and proxy overhead.
- Integrates seamlessly with Virtual Threads without context-loss across proxy boundaries.

---

## 2. Virtual Threads and Bulkheads: Semaphore vs Thread Pools

In Java 21+ and Java 25, Virtual Threads dramatically alter the economics of concurrency:
- **Legacy ThreadPool Bulkheads**: Dedicated `ExecutorService` pools with 20 platform threads were historically used to isolate slow downstreams. On Virtual Threads, maintaining fixed platform thread pools re-introduces thread exhaustion bottlenecks and adds context-switch overhead between virtual and platform threads.
- **Semaphore Bulkheads**: A simple `Semaphore` or atomic counter acts as a non-blocking gate. When thousands of virtual threads invoke a downstream service, the semaphore limits concurrent in-flight calls to the external resource (e.g. 50 calls) while remaining threads park cleanly without consuming OS carrier threads.

```text
[10,000 Virtual Threads]
          │
          ▼
   [Semaphore(50)]  <--- Parks virtual threads cheaply when exhausted
          │
          ▼
 [Downstream Resource]
```

---

## 3. Exponential Backoff and Full Jitter

When a downstream service experiences an outage or temporary latency spike, naive retry algorithms with fixed intervals (e.g. retry every 500ms) produce synchronized retry waves:
- All failed clients retry at the exact same moment.
- The recovering downstream service is hit by a massive thundering herd spike, causing it to crash immediately again.

The solution is **Full Jitter**:
$$\text{delay} = \text{random}(0, \min(\text{maxBackoff}, \text{baseBackoff} \times 2^{\text{attempt}-1}))$$

```java
public static long calculateJitteredBackoff(int attempt, Duration baseBackoff, Duration maxBackoff) {
    long baseMillis = baseBackoff.toMillis();
    long maxMillis = maxBackoff.toMillis();
    long exponential = baseMillis * (1L << Math.min(attempt - 1, 10));
    long capped = Math.min(exponential, maxMillis);
    return ThreadLocalRandom.current().nextLong(capped + 1);
}
```

Full Jitter guarantees that retries are uniformly distributed across the interval, flattening the request rate and allowing the downstream service to recover gracefully.

---

## 4. Carrier Thread Safety in Resilience Decorators

When a virtual thread executes inside a `synchronized` block and encounters blocking I/O or a sleeping backoff (`Thread.sleep`), the virtual thread **pins** its underlying OS carrier thread:
- Other virtual threads waiting to run on that carrier thread are starved.
- If all carrier threads in the ForkJoinPool (typically equal to the number of CPU cores) are pinned, the entire JVM stalls.

To ensure carrier thread safety:
- Never use `synchronized` methods or monitors in circuit breakers, rate limiters, or retry loops.
- Use lock-free primitives: `AtomicReference`, `AtomicInteger`, `LongAdder`.
- When mutual exclusion is necessary, use `java.util.concurrent.locks.ReentrantLock`, which parks virtual threads without pinning carrier threads.


## Internals

!!! info "Delta from baseline"
    Baseline internals in [`modules/18-resilience`](../../../topics/resilience/concepts.md) dissect Resilience4j sliding window arrays and ring buffer counters.
    This page examines the internal mechanics of lock-free circuit breaker state machines, carrier unpinning in concurrency limiters, and retry backoff scheduling.

---

### 1. Lock-Free Circuit Breaker State Transitions

A robust circuit breaker operates across three states:
- `CLOSED`: Normal operation; downstream calls execute and failures are recorded.
- `OPEN`: Failure threshold exceeded; downstream calls fail fast immediately.
- `HALF_OPEN`: Open duration elapsed; a single trial request is permitted to probe recovery.

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN: consecutiveFailures >= failureThreshold
    OPEN --> HALF_OPEN: Duration >= openDuration (CAS transition)
    HALF_OPEN --> CLOSED: Trial call succeeds (CAS transition)
    HALF_OPEN --> OPEN: Trial call fails (CAS transition)
```

In traditional implementations, state transitions and failure recording were protected with `synchronized (this)`:
```java
// Anti-pattern: carrier pinning monitor
public synchronized void recordFailure() {
    consecutiveFailures++;
    if (consecutiveFailures >= threshold) {
        state = State.OPEN;
    }
}
```

In modern high-concurrency environments, this is replaced by atomic compare-and-swap (`AtomicReference<CircuitState>`) and lock-free atomic counters:
```java
private void checkState() {
    while (true) {
        CircuitState current = state.get();
        if (current == CircuitState.CLOSED || current == CircuitState.HALF_OPEN) {
            return;
        }
        if (current == CircuitState.OPEN) {
            Instant lastChanged = lastStateChange.get();
            if (Duration.between(lastChanged, Instant.now()).compareTo(openDuration) >= 0) {
                if (state.compareAndSet(CircuitState.OPEN, CircuitState.HALF_OPEN)) {
                    lastStateChange.set(Instant.now());
                    return;
                } else {
                    continue; // Lost race to another virtual thread; re-evaluate
                }
            }
            throw new CircuitBreakerOpenException("Circuit breaker is currently OPEN");
        }
    }
}
```

This guarantees zero carrier thread pinning and minimal contention under thousands of concurrent virtual threads.

---

### 2. Virtual Thread Parking vs Carrier Pinning

When a virtual thread executes `Thread.sleep(millis)` during an exponential backoff retry:
- Under Java 21+ and Java 25, `Thread.sleep` unmounts the virtual thread from its carrier OS thread.
- The carrier thread immediately executes other waiting virtual threads.
- However, if the sleep occurs **inside a synchronized block**, the Java runtime is forced to pin the carrier thread, preventing unmounting.
- In `ModernResilientExecutionEngine`, retries execute outside synchronized scopes, allowing carrier threads to maintain 100% throughput even while hundreds of virtual threads are backing off.

---

### 3. Concurrency Limiter Mechanics: Atomic vs Queued Semaphore

To prevent downstream service saturation:
- **Atomic Execution Tracker**: Fast path using `AtomicInteger.incrementAndGet()` and `decrementAndGet()`. If `current > maxConcurrency`, it immediately throws `ConcurrencyLimitExceededException` (shedding load without queueing).
- **Fair/Non-fair Semaphore**: When queueing is desired, `Semaphore(permits, fair)` parks virtual threads in a wait queue until a permit is returned.
- Both mechanisms avoid allocating OS threads, making them orders of magnitude more resource-efficient than traditional `ThreadPoolExecutor` bulkheads.

# Concepts: Java 25 & Spring Boot 4 Delta

!!! info "Delta from baseline"
    Baseline modules 01–30 establish production patterns on Java 21 LTS and Spring Boot 3.5.
    This page covers the core conceptual shifts introduced between **Java 22 → 25** and **Spring Boot 3.5 → 4.0**, highlighting what senior backend architects need to leverage and what migration risks to guard against.

---

## 1. Stream Gatherers (`Stream::gather`)

Before Java 24/25, Java Streams had a rigid structural limitation:
- `map` is strictly $1 \to 1$.
- `filter` is strictly $1 \to \{0, 1\}$.
- `flatMap` is $1 \to N$ stateless expansions.
- Terminal reduction (`collect`, `reduce`) processes all elements and ends the stream.

Intermediate operations had no clean, standard way to maintain state, chunk into windows, or emit values across element boundaries without writing parallel-unsafe collectors or relying on mutable state holders outside the pipeline.

```mermaid
flowchart LR
    A["Elements [1, 2, 3, 4, 5]"] --> SG["Stream::gather(Gatherers.windowFixed(2))"]
    SG --> B["Batches [1, 2], [3, 4], [5]"]
```

**Stream Gatherers (JEP 473/485)** introduce user-defined intermediate stream operations:
- **`windowFixed(int windowSize)`**: Chunks the stream into fixed-size lists (e.g. batching database queries or Kafka sends). The final partial window is safely emitted upon stream termination.
- **`windowSliding(int windowSize)`**: Emits overlapping sliding windows (e.g. moving averages, trend analysis, rate-limit evaluation).
- **`scan(Supplier<R> initial, BiFunction<R, T, R> scanner)`**: Emits incremental running aggregates (e.g. running totals, event accumulation) without terminating the stream.
- **`fold(Supplier<R> initial, BiFunction<R, T, R> folder)`**: Aggregates the stream into a single downstream element as an intermediate step.
- **`mapConcurrent(int maxConcurrency, Function<T, R> mapper)`**: Concurrently processes elements up to a bounded concurrency ceiling using virtual threads.

---

## 2. Foreign Function & Memory (FFM) API vs. `sun.misc.Unsafe`

Off-heap memory allocation is critical for low-latency caching, zero-copy serialization, and cross-process IPC. Historically, backend libraries used `sun.misc.Unsafe` because direct `ByteBuffer` allocation lacked deterministic, immediate deallocation and had severe performance overhead.

### The Problem with `sun.misc.Unsafe`
1. **No Memory Bounds Checking**: Raw pointer arithmetic (`putLong(address + offset, value)`) allows writes to arbitrary native process memory. Off-by-one errors cause silent heap corruption, SIGSEGV crashes, or security vulnerabilities.
2. **No Ownership or Deterministic Lifetime**: Once allocated via `allocateMemory(bytes)`, the memory is completely untracked. If a pointer is dropped or an exception escapes, the memory leaks for the life of the OS process.
3. **Deprecation for Removal (JEP 498)**: In Java 23+, `sun.misc.Unsafe` memory-access methods emit stern compiler warnings and JVM runtime warnings. In subsequent releases, these methods throw `UnsupportedOperationException` and are removed.

### The Solution: FFM API (`java.lang.foreign`)
Finalized in Java 22 (JEP 454), the FFM API provides safe, structured off-heap access:
- **`Arena`**: Governs the lifecycle and deallocation of off-heap memory. 
  - `Arena.ofConfined()` bounds allocations to a single thread; deallocates immediately upon `arena.close()`.
  - `Arena.ofShared()` allows multi-threaded access while guaranteeing coordinated, deterministic release.
  - `Arena.ofAuto()` links memory lifecycle to GC garbage collection (similar to `ByteBuffer.allocateDirect`).
- **`MemorySegment`**: A safe view of a contiguous region of native or heap memory. All reads and writes (`get()`, `set()`) require explicit `ValueLayout` types (e.g., `ValueLayout.JAVA_LONG`) and automatically enforce spatial (bounds) and temporal (liveness) checks.

---

## 3. Permanent Removal of `SecurityManager` (JEP 486)

The `java.lang.SecurityManager` and `java.security.AccessController` APIs originated in the browser applet era (1995) to sandbox untrusted downloaded code. In modern containerized and microservice backends, JVM-internal code-level sandboxing is ineffective and incurs substantial runtime overhead:

```text
Java 17: SecurityManager deprecated for removal (-Djava.security.manager=allow)
Java 21: SecurityManager warning on startup
Java 25: SecurityManager permanently disabled (JEP 486)
         System.getSecurityManager() ALWAYS returns null.
         AccessController.checkPermission() is a NO-OP.
```

### The Migration Hazard: Fail-Open Authorization
Legacy Java libraries frequently implemented authorization gates like this:
```java
SecurityManager sm = System.getSecurityManager();
if (sm == null) {
    return true; // BUG: fail-open! On Java 25, sm is ALWAYS null!
}
```
When upgraded to Java 25, such gates become complete security bypasses. Security must be managed at application and network boundaries:
1. **Network/Infrastructure:** Linux namespaces, non-root Docker containers, Kubernetes network policies.
2. **Application:** Explicit, fail-closed principal-based authorization using Spring Security or domain authorization guards.

---

## 4. Virtual Thread `synchronized` Unpinning

In Java 21, when a virtual thread blocked on I/O or lock acquisition inside a `synchronized` block or method, it **pinned** its underlying carrier platform thread (`ForkJoinPool-worker`). Under high concurrency, this caused carrier starvation and service-wide deadlock.

In Java 25, HotSpot's `ObjectMonitor` implementation was re-engineered:
- When a virtual thread blocks inside `synchronized`, it yields its continuation cleanly.
- The carrier thread is immediately returned to the pool to service other virtual threads.
- When lock contention resolves, the virtual thread is rescheduled on any available carrier.

!!! tip "Refactoring Guidance"
    Defensive refactorings that converted `synchronized` to `ReentrantLock` solely to prevent Java 21 carrier pinning are now unnecessary. Reverting to `synchronized` or atomic primitives (`AtomicLong`) eliminates lock object allocations and avoids catastrophic lock leaks caused by missing `try-finally` blocks.

---

## 5. Spring Boot 4.0 / Spring Framework 7 Core Shifts

### Jakarta EE 11 Baseline
Spring Boot 4 baselines on Jakarta EE 11:
- Servlet 6.1 (virtual-thread native request processing).
- Persistence 3.2 / Hibernate 7.
- Validation 3.1.

### Configuration Properties Validation Strictness
In Spring Boot 3.5, unknown or renamed properties were frequently ignored silently during relaxed binding:
- If `notifications.outbound.topic` was renamed in Boot 4, a configuration bean with a `topic` field remained `null` at runtime.
- In Spring Boot 4, services must pair `@ConfigurationProperties` with `@Validated` and Jakarta validation constraints (`@NotBlank`, `@NotNull`, `@Positive`). This guarantees the application fails fast at startup if configuration keys do not match.

### JSpecify Nullness Standard
Spring Framework 7 transitions its null-safety annotations from JSR-305 / Spring-specific annotations to the standard **JSpecify** specification (`org.jspecify.annotations.*`).
- `@NullMarked` applied at class or package level declares that every reference is non-null by default.
- `@Nullable` explicitly marks opt-in nullability for parameters and return types, enforced by static analysis tools and IDEs.

### Native API Versioning & RestTestClient
- **Native Versioning:** Spring MVC and WebFlux introduce declarative, first-class API versioning via `@RequestMapping(version = "1.1")` and dedicated `ApiVersionResolver` strategies (header, query parameter, or media type).
- **`RestTestClient`:** A unified HTTP testing client replacing disparate MockMvc and WebTestClient assertions with a single, fluent assertion API that works seamlessly against mock environments or live HTTP servers.


## Internals

!!! info "Delta from baseline"
    Baseline modules 01–30 describe Java 21 HotSpot internals and Spring Boot 3.5 bean lifecycles.
    This page examines the lower-level mechanics introduced in **Java 25** and **Spring Boot 4.0**, detailing how memory safety, stream coordination, virtual thread unpinning, and configuration validation work under the hood.

---

### 1. Foreign Function & Memory (FFM) Internals

The `java.lang.foreign` API is designed to deliver raw off-heap performance comparable to C/C++ while enforcing the Java Virtual Machine's type, temporal, and spatial safety guarantees.

```mermaid
flowchart TD
    subgraph ArenaScope["Arena Lifetime Scope (Temporal Safety)"]
        direction TB
        A["Arena.ofConfined()"] --> S["MemoryScope (Alive)"]
        S --> |"arena.close()"| D["MemoryScope (Closed / Freed)"]
    end

    subgraph MemoryAccess["MemorySegment (Spatial & Type Safety)"]
        direction TB
        MS["NativeMemorySegmentImpl<br/>[base address: 0x7FFF1234, length: 32 bytes]"]
        MS --> |"bounds check [0 <= offset + size <= length]"| RAW["Native Page Memory"]
    end

    ArenaScope -. "owns" .-> MemoryAccess
```

#### Spatial Safety (Bounds Checking)
When a segment is allocated via `arena.allocate(long byteSize, long byteAlignment)`:
1. HotSpot invokes the OS native allocator (e.g., `posix_memalign` or `aligned_alloc`), returning a native 64-bit base address.
2. An instance of `NativeMemorySegmentImpl` is constructed containing:
   - `long min`: The absolute memory address.
   - `long length`: The exact bounded allocation size.
   - `MemoryScope scope`: A reference to the owning arena's scope.
3. Every access via `segment.get(ValueLayout.JAVA_LONG, offset)` executes an intrinsic bounds check:
   $$\text{offset} \ge 0 \quad \land \quad (\text{offset} + \text{sizeof(Type)}) \le \text{length}$$
   If violated, the JVM throws `IndexOutOfBoundsException` before any memory load/store instruction is issued, preventing buffer overruns and memory corruption.

#### Temporal Safety (Liveness Checking)
Each `MemoryScope` maintains an atomic state flag:
- While open, operations on segments belonging to the scope proceed with negligible synchronization overhead.
- When `arena.close()` is invoked:
  1. For confined arenas (`Arena.ofConfined()`), the JVM verifies that the calling thread is the owner thread; if not, an `WrongThreadException` is thrown.
  2. The scope state transitions atomically from `ALIVE` to `CLOSED`.
  3. The underlying memory is freed immediately via native `free(address)`.
  4. Subsequent read/write operations on any segment derived from that arena immediately throw `IllegalStateException: Already closed`.

---

### 2. Stream Gatherer Execution Protocol

A `Gatherer<T, A, R>` defines how elements are consumed, buffered, transformed, and emitted:
- `T`: Upstream element type.
- `A`: Intermediate state (accumulator) type.
- `R`: Downstream element type.

```mermaid
sequenceDiagram
    participant Upstream
    participant Gatherer as Gatherer Integrator
    participant State as Accumulator (State A)
    participant Downstream

    Upstream->>Gatherer: push(element T)
    Gatherer->>State: update / buffer(T)
    alt Window Full or Condition Met
        Gatherer->>Downstream: downstream.push(window R)
    end
    Note over Upstream, Downstream: Stream terminates
    Gatherer->>Gatherer: finisher(State, Downstream)
    Gatherer->>Downstream: downstream.push(remaining R)
```

The protocol comprises four core functions:
1. **`initializer()`**: Returns a `Supplier<A>` that instantiates the internal state object (e.g., a buffer list for `windowFixed`).
2. **`integrator()`**: A `Gatherer.Integrator<A, T, R>` accepting `(state, element, downstream)`.
   - Returns `true` to request the next element from upstream.
   - Returns `false` to signal early termination (short-circuiting).
3. **`combiner()`**: Merges two intermediate state accumulators `(A, A) -> A` during parallel stream execution. If a gatherer is non-parallelizable, the combiner is omitted.
4. **`finisher()`**: Invoked exactly once when upstream terminates. Allows emitting any lingering buffered elements (such as the trailing incomplete window in `windowFixed`).

---

### 3. HotSpot `ObjectMonitor` Loom Unpinning

In Java 21, the Loom virtual thread runtime integrated with system calls (sockets, pipes) by delegating blocking calls to the continuation scheduler. However, entering a `synchronized` block locked an internal HotSpot `ObjectMonitor` structure tied to the OS pthread:

```text
Java 21 Monitor Entry:
VirtualThread -> ObjectMonitor::enter -> thread->set_pinned(true)
Blocking in monitor -> Carrier thread blocks on OS mutex (PINNED)
```

In Java 25, the HotSpot monitor acquisition path was rewritten:

```mermaid
flowchart TD
    A["VirtualThread calls synchronized method"] --> B{"ObjectMonitor available?"}
    B -- "Yes" --> C["Acquire monitor & proceed"]
    B -- "Contended" --> D["Enqueue VirtualThread on Monitor WaitQueue"]
    D --> E["Yield Loom Continuation"]
    E --> F["Carrier Thread unmounts VirtualThread"]
    F --> G["Carrier executes other VirtualThreads in ForkJoinPool"]
    H["Monitor Released by Owner"] --> I["Reschedule VirtualThread to Carrier Pool"]
```

When a virtual thread encounters contention on an `ObjectMonitor`:
1. It is enqueued onto the monitor's unmounted wait list.
2. HotSpot triggers `Continuation.yield()`, saving the virtual thread's register state and call frames into heap continuation chunks.
3. The carrier thread (`ForkJoinWorkerThread`) completely detaches from the virtual thread and returns to its work-stealing loop.
4. When the lock becomes free, the waking virtual thread is placed onto the carrier pool's task queue, resuming execution on any available carrier thread.

---

### 4. Spring Boot 4 Binder Engine & Validation Lifecycle

Spring Boot 4 refines the `@ConfigurationProperties` binding pipeline to support immutable records and strict fail-fast validation.

#### Binding Phases
```mermaid
flowchart LR
    YML["application.yml"] --> CSP["ConfigurationPropertySources"]
    CSP --> BINDER["org.springframework.boot.context.properties.bind.Binder"]
    BINDER --> REC["Record Constructor Call<br/>(Immutable Properties)"]
    REC --> VAL["ConfigurationPropertiesValidator<br/>(Jakarta Bean Validation)"]
    VAL --> |"Violations Found"| ERR["BindValidationException<br/>(ContextRefreshed Startup Abort)"]
```

1. **ConfigurationPropertySources Loading**: Environment sources (properties files, environment variables, system properties) are normalized into `ConfigurationPropertyName` tokens (canonical hyphenated lower-case format).
2. **Constructor-Driven Binding**: If the target class is a Java record or has a single parameterized constructor, the `Binder` maps property tokens directly to constructor parameters. No mutable setters or zero-argument constructors are required.
3. **Validation Interception**: If the class is annotated with `@Validated`, Spring Boot registers a `ConfigurationPropertiesValidator` BeanPostProcessor.
4. **Startup Halt**: Immediately prior to `ApplicationReadyEvent`, all bound properties are evaluated against Jakarta Validation annotations (`@NotBlank`, `@NotNull`, `@Positive`). Any violation creates a `ConfigurationPropertiesBindException` wrapping the validation constraint failures, immediately aborting the startup sequence before the container accepts traffic.

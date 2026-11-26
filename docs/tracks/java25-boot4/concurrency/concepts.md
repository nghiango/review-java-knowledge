# Concepts: Concurrency Evolution in Java 25

!!! info "Delta from baseline"
    Baseline concepts in [`docs/topics/concurrency/concepts.md`](../../../topics/concurrency/concepts.md) cover Threads, Race Conditions, Thread Pools, and Java 21 Virtual Thread basics.
    This page details the **Java 25 Concurrency mechanisms**: Structured Concurrency, Scoped Values, and ObjectMonitor unmounting.

---

## 1. Structured Concurrency (`StructuredTaskScope`)

In unstructured concurrency (e.g. `CompletableFuture.supplyAsync()` or thread pools), concurrent subtasks have completely decoupled lifecycles:

```mermaid
graph TD
    Parent[Parent Request Thread] -->|Fork async| SubtaskA[Subtask A - Inventory]
    Parent -->|Fork async| SubtaskB[Subtask B - Payment]
    SubtaskA -.->|Fails! Throws Exception| Parent
    SubtaskB -->|Keeps running unnoticed - ORPHAN!| SubtaskB
```

If Subtask A throws an exception, Subtask B continues running in the background unaware of the failure, consuming database connections, thread capacity, and computing resources.

### Structured Task Scope Lifetime

Java 25 Structured Concurrency treats parent and child tasks as a single, coordinated lexical scope:

```mermaid
sequenceDiagram
    participant Main as Parent Scope
    participant Scope as StructuredTaskScope
    participant A as Subtask A (Inventory)
    participant B as Subtask B (Payment)

    Main->>Scope: open(Joiner.awaitAllSuccessfulOrThrow())
    Scope->>A: fork()
    Scope->>B: fork()
    A-->>Scope: Fails with Exception!
    Note over Scope,B: Joiner cancels all remaining subtasks
    Scope--xB: Interrupt signal sent!
    Scope-->>Main: join() propagates failure fast
```

### Key Joiners

1. **`Joiner.awaitAllSuccessfulOrThrow()`**: All subtasks must succeed. If any subtask fails, remaining subtasks are immediately cancelled and the failure is thrown from `join()`.
2. **`Joiner.anySuccessfulResultOrThrow()`**: Short-circuits on the first successful result. Cancels all slower subtasks and returns the winning value.
3. **`Joiner.awaitAll()`**: Waits for all subtasks to terminate regardless of whether they succeed or fail.

---

## 2. Scoped Values (`ScopedValue`)

While `ThreadLocal` allows attaching contextual state to a thread, it has severe drawbacks with virtual threads:
- **Unbounded Lifetime**: Must be manually removed via `try ... finally { tl.remove(); }` or context leaks across requests.
- **Heavy Memory Footprint**: `InheritableThreadLocal` clones hash tables into every child thread. Under 100,000 virtual threads, this causes multi-gigabyte heap bloat.
- **Mutability**: Any code in the call stack can mutate the `ThreadLocal` value.

### ScopedValue Semantics

`ScopedValue` binds an immutable value to the current dynamic execution scope:

```java
ScopedValue.where(CORRELATION_ID, "req-1234").run(() -> {
    // CORRELATION_ID is accessible here
    processOrder();
});
// Automatically unbound and cleaned up upon exit of the block!
```

Key features:
- **Immutable**: Values cannot be mutated once bound.
- **Stack-Bounded**: The value ceases to exist the moment the enclosing `run` or `call` completes.
- **Zero Cleanup Boilerplate**: No `try-finally` or `remove()` required.
- **Inherited Across Virtual Threads**: Subtasks forked inside a `StructuredTaskScope` automatically inherit enclosing scoped values with zero map-cloning overhead.

---

## 3. Virtual Thread ObjectMonitor Unpinning

In Java 21, when a virtual thread executed a `synchronized` block or method and encountered a blocking operation (e.g., socket read, `LockSupport.park()`, `Thread.sleep()`), the virtual thread could not unmount from its underlying OS carrier thread. This was known as **carrier thread pinning**:

- In Java 21, widespread `synchronized` blocks in third-party libraries (e.g., database drivers, connection pools) caused carrier thread pool exhaustion.
- In Java 25, the JVM ObjectMonitor implementation has been redesigned to support virtual thread unmounting during blocking monitor acquisition and synchronization.

!!! note "Remaining Pinning Cases in Java 25"
    Virtual threads still pin carrier threads when:
    1. Executing inside a **native method or JNI frame**.
    2. Executing inside a class initializer `<clinit>`.


## Internals

!!! info "Delta from baseline"
    Baseline internals in [`docs/topics/concurrency/concepts.md`](../../../topics/concurrency/concepts.md) explain the Java 21 Loom ForkJoinPool carrier architecture and parking mechanism.
    This page covers the **Java 25 internal state transitions**: `StructuredTaskScope` coordination, `ScopedValueCache`, and the redesigned `ObjectMonitor` lock unmounting.

---

### 1. `StructuredTaskScope` Internal State & Joiner Lifecycle

`StructuredTaskScope` implements `AutoCloseable`. When child tasks are spawned via `scope.fork(...)`, they run as virtual threads tied directly to the parent scope's coordinate lifecycle:

```mermaid
stateDiagram-v2
    [*] --> OPEN: StructuredTaskScope.open(Joiner)
    OPEN --> FORKED: fork(Callable/Runnable)
    FORKED --> JOINING: join() called by owner thread
    JOINING --> COMPLETED: Joiner.onComplete() evaluates finish criteria
    JOINING --> CANCELLED: Failure / Joiner short-circuits -> interrupt siblings
    COMPLETED --> CLOSED: close() (scope exited)
    CANCELLED --> CLOSED: close() (ensures all subtasks terminate)
    CLOSED --> [*]
```

#### Joiner Hook Mechanics

Every `fork()` or subtask state transition triggers hooks in the active `Joiner`:

1. `onFork(Subtask)`: Called when a subtask is scheduled.
2. `onComplete(Subtask)`: Returns `boolean` (`true` if joining is satisfied and remaining tasks should be cancelled, `false` to continue waiting).
3. `result()`: Invoked upon completion of `join()` to supply the final result value or throw a `FailedException`.

---

### 2. `ScopedValue` Cache & Frame Representation

Unlike `ThreadLocal`, which attaches a `ThreadLocalMap` to every `Thread` object instance:

- `ScopedValue` bindings are held in an immutable linked carrier list (`ScopedValue.Carrier`) associated with the current execution slice.
- When calling `ScopedValue.where(KEY, value).run(...)`, a new lightweight stack frame snapshot is pushed.
- Upon scope return, the previous pointer is restored immediately—**eliminating all risk of memory retention or thread-local leaks across reused threads**.
- When `scope.fork(...)` is invoked within a `ScopedValue` block, child virtual threads share the parent snapshot with zero copy allocation.

---

### 3. The Java 25 ObjectMonitor Unpinning Architecture

In Java 21, the HotSpot JVM's `ObjectMonitor` was tightly coupled to OS threads:
- Acquiring `synchronized` entered `ObjectMonitor::enter`.
- If blocking occurred (contention or `wait()`), the underlying native thread was parked, preventing the virtual thread scheduler from detaching the continuation.

In Java 25:
- HotSpot `ObjectMonitor` has been refactored to support lightweight virtual thread unmounting:
  - If a virtual thread blocks on a monitor, it yields its continuation back to the carrier's `ForkJoinPool` work-stealing queue.
  - Another virtual thread immediately mounts onto the carrier.
  - When the monitor lock becomes available, the virtual thread is re-queued and resumes on any available carrier.
- **JNI Native Frame Barrier**: Native C/C++ frames on the call stack still cannot be captured or restored by Loom continuations, which is why JNI operations remain the sole source of carrier pinning.

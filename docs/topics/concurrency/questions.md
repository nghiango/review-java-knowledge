# Concurrency Interview Questions

Four levels of interview questions covering memory consistency, synchronization primitives, thread pools, asynchronous pipelines, deadlock prevention, and modern Java 21 virtual threads.

## Concept coverage map

All **24 mapped substantive concept headings** are now **Covered** at interview level.
Focused additions ([Q31](#q31)–[Q46](#q46)) fill mechanism gaps and strengthen operational
reasoning, including thread-local lifecycle, context propagation, and parallel-stream workload fit. Related headings may share a question; this does not certify every API overload or
personal study progress. Structural headings inherit their topic's mapping.

**Covered** = a focused question addresses the concept; **Partial** = only a broad answer,
follow-up, or incomplete mechanism; **Missing** = no focused treatment. **Before** records the
pre-expansion question audit; **Current status** reflects the linked questions now. Practice Q&A
remains supplementary; its legacy formatting is not certified by this map. Preview APIs and
hardware/scheduler internals are explained with explicit limits, not claimed as executed proofs.

??? note "Expand the concept-to-question matrix"

    | Concept subsection | Before | Current status | Question to study now |
    |---|---|---|---|
    | [Processes vs Threads](/topics/concurrency/concepts.md#1-processes-vs-threads) | Covered | Covered | [Process/thread isolation](#what-is-the-difference-between-a-process-and-a-thread-in-java) |
    | [Core Concurrency Hazards](/topics/concurrency/concepts.md#2-core-concurrency-hazards) | Covered | Covered | [Race/data-race/atomicity](#what-is-the-difference-between-a-race-condition-a-data-race-and-an-atomicity-violation) |
    | [JMM & Happens-Before](/topics/concurrency/concepts.md#3-java-memory-model-jmm-happens-before) | Covered | Covered | [Happens-before rules](#what-is-the-java-memory-model-jmm-happens-before-relationship-and-what-are-its-primary-rules) |
    | [Synchronization & Lock-Free Primitives](/topics/concurrency/concepts.md#4-synchronization-lock-free-primitives) | Covered | Covered | [Atomics/ABA](#how-do-atomic-variables-and-compare-and-swap-cas-work-and-how-is-the-aba-problem-prevented), [optimistic reads](#how-does-stampedlock-improve-read-performance-over-reentrantreadwritelock), [condition protocol](#q34) |
    | [Deadlock, Livelock & Starvation](/topics/concurrency/concepts.md#5-deadlock-livelock-starvation) | Partial | Covered | [Liveness diagnosis and bounded outcomes](#q35) |
    | [Deadlock — problem and fix](/topics/concurrency/concepts.md#deadlock-problem-and-fix) | Covered | Covered | [Coffman conditions](#what-are-the-four-coffman-conditions-for-deadlock-and-how-are-they-prevented) |
    | [Livelock — problem and fix](/topics/concurrency/concepts.md#livelock-problem-and-fix) | Partial | Covered | [Retry symmetry and progress](#q35) |
    | [Starvation — problem and fix](/topics/concurrency/concepts.md#starvation-problem-and-fix) | Partial | Covered | [Fairness versus scheduling](#q35) |
    | [Coordination Utilities](/topics/concurrency/concepts.md#6-coordination-utilities) | Partial | Covered | [Barrier/phaser/exchanger lifecycle](#q31) and [resource permits](#q36) |
    | [Thread Pools & Executors](/topics/concurrency/concepts.md#7-thread-pools-executors) | Covered | Covered | [Executor parameters/rejection](#what-are-the-core-parameters-of-threadpoolexecutor-and-how-do-its-4-rejection-policies-work), [admission](#q36) |
    | [Rejection Policies](/topics/concurrency/concepts.md#rejection-policies) | Covered | Covered | [Four policies](#what-are-the-core-parameters-of-threadpoolexecutor-and-how-do-its-4-rejection-policies-work) and [saturation](#q32) |
    | [BlockingQueue flavors](/topics/concurrency/concepts.md#blockingqueue-flavors-the-queue-choice-changes-pool-semantics) | Missing | Covered | [Queue/pool interaction](#q32) |
    | [Asynchronous Pipelines](/topics/concurrency/concepts.md#8-asynchronous-pipelines-with-completablefuture) | Covered | Covered | [Composition](#how-do-thenapply-thencompose-and-thencombine-differ-in-completablefuture) and [failure/deadline policy](#q33) |
    | [Error handling](/topics/concurrency/concepts.md#error-handling-required-by-curriculum-frequently-forgotten) | Partial | Covered | [Recovery versus observation](#q33) |
    | [Virtual Threads & Structured Concurrency](/topics/concurrency/concepts.md#9-virtual-threads-structured-concurrency-java-21) | Covered | Covered | [Virtual execution/pinning](#how-do-java-21-virtual-threads-work-and-what-causes-carrier-thread-pinning), [structured ownership](#what-is-structured-concurrency-and-how-does-it-prevent-thread-leaks-during-subtask-failure), [admission](#q36) |
    | [Bounded vs Unbounded Concurrency](/topics/concurrency/concepts.md#10-bounded-vs-unbounded-concurrency-senior-view) | Partial | Covered | [Finite admission versus active-call permits](#q36) |
    | [Intrinsic Monitors & Object Headers](/topics/concurrency/concepts.md#1-intrinsic-monitors-object-headers) | Partial | Covered | [Monitor ownership and implementation limits](#q38) |
    | [AQS Architecture](/topics/concurrency/concepts.md#2-abstractqueuedsynchronizer-aqs-architecture) | Missing | Covered | [State, condition queues, and parking](#q34) |
    | [Lock-Free CAS & Hardware Primitives](/topics/concurrency/concepts.md#3-lock-free-cas-hardware-primitives) | Covered | Covered | [CAS/ABA](#how-do-atomic-variables-and-compare-and-swap-cas-work-and-how-is-the-aba-problem-prevented) and [contention versus false sharing](#why-does-longadder-outperform-atomiclong-under-high-write-contention-across-multiple-cpu-sockets) |
    | [ConcurrentHashMap Internals](/topics/concurrency/concepts.md#4-concurrenthashmap-internals) | Covered | Covered | [Map internals](#how-is-concurrenthashmap-implemented-internally-in-modern-java) and [per-key consistency](#q37) |
    | [ForkJoinPool & Work-Stealing](/topics/concurrency/concepts.md#5-forkjoinpool-work-stealing) | Covered | Covered | [Work-stealing versus executor queues](#how-does-forkjoinpool-work-stealing-differ-from-standard-threadpoolexecutor-task-scheduling) |
    | [VT Scheduler & Continuations](/topics/concurrency/concepts.md#6-java-21-virtual-thread-scheduler-continuation-mechanism) | Covered | Covered | [Carriers and unmounting](#how-do-java-21-virtual-threads-work-and-what-causes-carrier-thread-pinning) and [resource limits](#q36) |
    | [ThreadLocal lifecycle and context](/topics/concurrency/concepts.md#11-threadlocal-lifecycle-and-context) | Partial | Covered | [Internals](#q40), [retention](#q41), [propagation](#q42), [tenant isolation](#q45), [pool visibility](#q46) |
    | [Parallel streams: workload fit](/topics/concurrency/concepts.md#12-parallel-streams-workload-fit) | Missing | Covered | [When to avoid parallel streams](#q43) |

<!-- --8<-- [start:basic] -->
## Basic

### What is the difference between a process and a thread in Java?

??? question "Reveal answer"
    A **process** is an execution instance created and managed by the operating system with its own isolated address space, file handles, and security context. A **thread** is the smallest unit of execution scheduled within a process.
    
    All threads within a JVM process share the common heap and metaspace memory, allowing fast data exchange but introducing data races, while each thread maintains a private program counter and call stack.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q01ProcessVsThreadExample.java"
        ```

### What are the six thread lifecycle states in Java?

??? question "Reveal answer"
    `java.lang.Thread.State` defines:
    1. **NEW**: Instantiated but `start()` has not been invoked.
    2. **RUNNABLE**: Executing in the JVM or ready and waiting for OS CPU scheduling.
    3. **BLOCKED**: Waiting to acquire an intrinsic monitor lock (`synchronized`).
    4. **WAITING**: Waiting indefinitely for another thread via `Object.wait()`, `Thread.join()`, or `LockSupport.park()`.
    5. **TIMED_WAITING**: Waiting for a specified time via `Thread.sleep()`, timed `wait()`, `join()`, or `parkNanos()`.
    6. **TERMINATED**: Execution run loop completed or terminated due to an uncaught exception.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q02ThreadLifeCycleExample.java"
        ```

### What is the difference between a race condition, a data race, and an atomicity violation?

??? question "Reveal answer"
    - **Race Condition**: A semantic flaw where the final program output depends on unpredictable thread execution timing or interleaving.
    - **Data Race**: A memory-level occurrence where two or more threads concurrently access the same memory location without synchronization, and at least one access is a write.
    - **Atomicity Violation**: When an operation that must execute as an indivisible unit (such as `count++` or check-then-act) gets interleaved with other thread actions.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q03RaceConditionVsDataRaceExample.java"
        ```

### What does the `volatile` keyword guarantee in Java, and what does it NOT guarantee?

??? question "Reveal answer"
    - **Guaranteed**: Visibility and ordering defined by the JMM: a volatile write happens-before subsequent reads of that variable. Earlier payload writes are published through that edge; this is not a portable promise to flush all CPU caches to RAM.
    - **NOT Guaranteed**: Atomicity for compound operations (such as `count++`, `i = i + 1`, or check-then-act sequences).

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q04VolatileGuaranteesExample.java"
        ```

### How does a `synchronized` block differ from a `synchronized` method?

??? question "Reveal answer"
    A synchronized instance method implicitly locks `this`. A synchronized static method implicitly locks the class's `Class` object (`Target.class`).
    
    A synchronized block allows specifying an explicit private lock object (`synchronized(lock)`), narrowing the critical section scope, avoiding accidental lock contention with external callers, and protecting class invariants.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q05SynchronizedMonitorsExample.java"
        ```

### What is the difference between `Thread.sleep()`, `Object.wait()`, and `LockSupport.park()`?

??? question "Reveal answer"
    - `Thread.sleep(ms)`: Suspends execution for a duration; does **not** release acquired monitor locks.
    - `Object.wait()`: Must be called inside a `synchronized` block on that object; releases the object's monitor and suspends the thread until `notify()` or `notifyAll()`.
    - `LockSupport.park()`: Low-level primitive that suspends the thread using permit-based mechanics without requiring monitor ownership. `unpark()` can precede `park()` without losing the permit.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q06SleepWaitParkExample.java"
        ```

### How does thread interruption work in Java, and why should `InterruptedException` never be swallowed?

??? question "Reveal answer"
    Thread interruption is a cooperative signaling mechanism. Calling `thread.interrupt()` sets a boolean flag on the target thread. If the thread is blocked in a method like `sleep()`, `wait()`, or `join()`, the blocking call clears the flag and throws `InterruptedException`.
    
    Swallowing the exception without restoring the flag (`Thread.currentThread().interrupt()`) destroys the cancellation signal, preventing graceful thread pool and container shutdowns.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q07InterruptionHandlingExample.java"
        ```

### What are the differences between `Runnable`, `Callable`, and `Future`?

??? question "Reveal answer"
    - `Runnable`: Single `run()` method returning `void` and unable to declare checked exceptions.
    - `Callable<V>`: Single `call()` method returning type `V` and permitted to throw checked exceptions.
    - `Future<V>`: Represents the lifecycle and eventual result of an asynchronous computation, providing methods to check completion (`isDone`), cancel (`cancel`), or block for the result with optional timeouts (`get(timeout, unit)`).

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q08RunnableCallableFutureExample.java"
        ```

### How do you make a concurrent check-then-act operation atomic? { #q39 }

??? question "Reveal answer"

    **Short Answer:** Protect the whole invariant with one shared `synchronized` monitor or lock, not separate checks and writes.
    For one atomic state use [CAS (Q10)](#how-do-atomic-variables-and-compare-and-swap-cas-work-and-how-is-the-aba-problem-prevented); for one map key use `compute`, `merge`, or `putIfAbsent` ([Q37](#q37)).
    **Common Mistake:** `volatile` or individually thread-safe methods do not compose into a transaction; multiple keys need a shared protocol.
    **Concept:** [Atomicity](/topics/concurrency/concepts.md#2-core-concurrency-hazards).

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q39AtomicCheckThenActExample.java"
        ```

<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate

### What is the Java Memory Model (JMM) happens-before relationship and what are its primary rules?

??? question "Reveal answer"
    The happens-before relationship guarantees that memory writes performed by one action are visible to another action without data races.
    
    Key rules include:

    1. **Program Order**: Each action in a single thread happens-before later actions in that thread.

    2. **Monitor Lock**: Releasing a lock happens-before any subsequent acquisition of the same lock.

    3. **Volatile Variable**: A write to a `volatile` field happens-before every subsequent read of that field.

    4. **Thread Start/Join**: Calling `start()` happens-before actions in the new thread; actions in a thread happen-before a caller's successful `join()`.

    5. **Transitivity**: If $A \to_{hb} B$ and $B \to_{hb} C$, then $A \to_{hb} C$.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q09HappensBeforeRulesExample.java"
        ```

### How do atomic variables and Compare-And-Swap (CAS) work, and how is the ABA problem prevented?

??? question "Reveal answer"
    Atomic classes expose compare-and-set: update only if the observed value/reference still matches the expectation. Generated instructions depend on the CPU/JVM; x86 CMPXCHG is not a portable Java requirement.

    The **ABA problem** matters when $A \to B \to A$ invalidates a protocol despite matching identity. `AtomicStampedReference` compares a reference and version together; correct version management is required, and a finite stamp can wrap. Retrying CAS does not guarantee per-thread fairness.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q10AtomicVariablesCasExample.java"
        ```

### How does `ReentrantLock` differ from intrinsic `synchronized` locks?

??? question "Reveal answer"
    `ReentrantLock` provides advanced synchronization capabilities:
    1. **Timed and Polled Acquisition**: `tryLock(timeout, unit)` prevents indefinite deadlock waiting.
    2. **Interruptible Locking**: `lockInterruptibly()` responds immediately to interruption while waiting.
    3. **Fairness**: A fair lock favors queued waiters under its contract; untimed tryLock can barge and OS scheduling is not guaranteed.
    4. **Multiple Condition Variables**: Supports multiple `Condition` objects (`await()` / `signal()`) per lock rather than a single wait set.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q11ReentrantLockConditionExample.java"
        ```

### How does `StampedLock` improve read performance over `ReentrantReadWriteLock`?

??? question "Reveal answer"
    `ReentrantReadWriteLock` read locks still perform atomic CAS operations on the shared lock state, causing cache line invalidation under high concurrent read loads.
    
    `StampedLock` provides **optimistic reading** (`tryOptimisticRead()`) which acquires no locks and performs zero write operations to memory. It returns a numeric stamp that can be validated with `validate(stamp)` after reading fields, falling back to a pessimistic read lock only if an intervening write occurred.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q12ReadWriteStampedLockExample.java"
        ```

### Compare `CountDownLatch`, `CyclicBarrier`, `Semaphore`, and `Phaser`.

??? question "Reveal answer"
    - **CountDownLatch**: One-shot gate where threads wait until a counter reaches zero. Cannot be reset.
    - **CyclicBarrier**: Reusable barrier where a fixed number of threads wait for each other to reach a common barrier point before proceeding.
    - **Semaphore**: Manages a set of permits to throttle concurrent access to a shared resource pool.
    - **Phaser**: Dynamic reusable barrier that allows variable numbers of registered parties across multiple phased stages.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q13CoordinationUtilitiesExample.java"
        ```

### What are the core parameters of `ThreadPoolExecutor` and how do its 4 rejection policies work?

??? question "Reveal answer"
    Parameters: `corePoolSize`, `maximumPoolSize`, `keepAliveTime`, `workQueue`, `threadFactory`, `rejectedExecutionHandler`.
    
    When pool + queue are saturated:
    - `AbortPolicy`: Throws `RejectedExecutionException`.
    - `CallerRunsPolicy`: Runs the task on the submitting caller thread, providing automatic backpressure.
    - `DiscardPolicy`: Drops task silently.
    - `DiscardOldestPolicy`: Discards the oldest unhandled task from the queue head.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q14ThreadPoolRejectionPoliciesExample.java"
        ```

### How is `ConcurrentHashMap` implemented internally in modern Java?

??? question "Reveal answer"
    Modern `ConcurrentHashMap` uses **fine-grained bucket-level synchronization**:
    - Empty buckets are populated using lock-free `CAS` (`compareAndSetObject`).
    - Occupied buckets synchronize exclusively on the head node of that single bucket list or red-black `TreeBin`.
    - Reads are completely lock-free via `volatile` node `val` and `next` pointers.
    - Resizing is distributed across concurrent writer threads using `ForwardingNode` references.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q15ConcurrentHashMapInternalsExample.java"
        ```

### How do `thenApply`, `thenCompose`, and `thenCombine` differ in `CompletableFuture`?

??? question "Reveal answer"
    - `thenApply(fn)`: Maps a successful result ($T \to U$); a non-async continuation may run on a completing/calling thread.
    - `thenCompose(fn)`: Flattens a dependent stage ($T \to CompletableFuture<U>$); it does not itself promise a new thread or parallel execution.
    - `thenCombine(other, biFn)`: Combines two successful results ($T, U \to V$); the operations must already have been started to overlap. Async variants use their executor/default execution facility.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q16CompletableFutureCompositionExample.java"
        ```

### What is Structured Concurrency and how does it prevent thread leaks during subtask failure?

??? question "Reveal answer"

    **Short Answer:** Structured concurrency gives related subtasks an owner and a nested lifetime, with an explicit join/failure policy. It is not an atomic business transaction and does not roll back side effects.

    **Internal Mechanism:** Java 21's preview `StructuredTaskScope.ShutdownOnFailure` requests sibling shutdown on a failed child. Joining/closing the owned scope coordinates lifetimes, but cancellation is cooperative: a child that ignores interruption can delay exit. The owner still needs a deadline, failure propagation, and client timeouts. API shape changes across JDK previews.

    **Common Mistake:** Treating `CompletableFuture.allOf` or `thenCombine` as an automatic fail-fast sibling-cancellation scope. The existing example below demonstrates successful future composition using stable APIs; it does **not** execute StructuredTaskScope or test cancellation. [The lifecycle exercise](/topics/concurrency/exercises.md#exercise-9) provides tested stable-API cancellation plus an explicitly unexecuted preview migration design. [Concepts](/topics/concurrency/concepts.md#9-virtual-threads-structured-concurrency-java-21).

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q24StructuredConcurrencyExample.java"
        ```

### How do VarHandle memory access modes (plain, opaque, acquire/release, volatile) differ?

??? question "Reveal answer"

    **Short Answer:** VarHandle exposes memory-ordering semantics, not portable machine-instruction recipes. Plain follows ordinary-field rules; opaque adds coherent access ordering for that variable; acquire/release supports directional publication; volatile adds the stronger volatile ordering contract.

    **Internal Mechanism:** A release store orders earlier actions before publication; a matching acquire read that observes it orders later actions after observation. Correct publication needs both sides and the appropriate observed value. Exact barriers and performance depend on the JVM/architecture.

    **Common Mistake:** Weakening access modes without a complete ownership/publication argument, or assuming release/acquire is always faster. Start with a correct volatile/atomic protocol and measure before optimizing. [Concepts](/topics/concurrency/concepts.md#3-java-memory-model-jmm-happens-before).

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q25VarHandleAccessModesExample.java"
        ```

### A batch worker disappears between rounds: how do latch, barrier, phaser, and exchanger failure rules differ? { #q31 }

??? question "Reveal answer"

    **Short Answer:** CountDownLatch counts one-shot events; CyclicBarrier rendezvous has fixed
    parties per generation; Phaser tracks phases with dynamic registration; Exchanger swaps values
    between two partners. A missing participant needs an explicit timeout/cancellation policy.

    **Internal Mechanism:** A latch does not reset after zero. A barrier action runs once per
    completed generation; interrupt, timeout, or reset can break a generation for other waiters.
    A worker exception outside await does **not** by itself notify the barrier. Phaser workers must
    arrive/deregister on their owned lifecycle paths; use arrive plus awaitAdvanceInterruptibly
    for deadline-aware waits, and forceTermination when the owner abandons the group. Exchanger
    transfers partner values at a rendezvous; a timed-out exchange does not silently hand off data.
    Semaphore is different: it counts resource slots and requires release only after acquisition.

    **Common Mistake:** Treating every synchronizer as a resettable latch, losing a phaser party
    during failure, or relying on a vanished worker to break a barrier. Always bound waits and
    propagate worker exceptions to the owner. Resetting live participants without a generation
    protocol can mix unrelated batches. The example asserts two barrier rounds, worker deregistration,
    a two-party exchange, and explicit missing-party outcomes; it does not prove scheduler fairness.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q31CoordinationLifecycleExample.java"
        ```

    **Links:** [Coordination concepts](/topics/concurrency/concepts.md#6-coordination-utilities) ·
    [Rendezvous exercises](/topics/concurrency/exercises.md#exercise-6) · [Permit admission](#q36).

### Why can changing only an executor's queue change worker growth, rejection, and memory use? { #q32 }

??? question "Reveal answer"

    **Short Answer:** ThreadPoolExecutor grows to core size, then tries to enqueue, then grows
    toward max only when enqueue fails, then rejects. Queue choice is therefore part of capacity
    and overload policy, not just an implementation detail.

    **Internal Mechanism:** An effectively unbounded LinkedBlockingQueue normally prevents growth
    past core and turns overload into retained work/latency. ArrayBlockingQueue has finite capacity.
    SynchronousQueue holds no tasks and needs a direct handoff, often forcing growth/rejection sooner.
    PriorityBlockingQueue orders waiting work but is unbounded by default; lower-priority work can
    starve. ScheduledThreadPoolExecutor has a delayed queue; cancel removal needs an explicit policy.
    Priority does not preempt already-running tasks. The example holds one admitted task behind a
    latch, fills a bounded slot, forces rejection, then drains and removes a cancelled delayed task.

    **Common Mistake:** Assuming maxPoolSize caps the total queued work or that CallerRuns always
    guarantees delivery. CallerRuns can block an event loop or run while the caller holds a lock;
    after shutdown its standard handler discards. Discard/DiscardOldest can leave a submitted Future
    incomplete forever unless the application explicitly completes/cancels dropped work. Choose a
    documented rejection response and observe queue wait, depth, expired work, and rejection rate.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q32QueueAdmissionExample.java"
        ```

    **Links:** [Queue flavors](/topics/concurrency/concepts.md#blockingqueue-flavors-the-queue-choice-changes-pool-semantics) ·
    [Unbounded-thread review](/topics/concurrency/code-review.md#unbounded-thread-creation) ·
    [Bounded executor fix](/topics/concurrency/solutions.md#bounded-executor-job-processor).

### When should a CompletableFuture pipeline recover, observe, time out, or cancel its underlying work? { #q33 }

??? question "Reveal answer"

    **Short Answer:** exceptionally recovers failures; handle transforms either outcome;
    whenComplete observes an outcome and normally preserves it. A future deadline controls what
    the caller waits for, not whether a supplier, socket, or database operation has stopped.

    **Internal Mechanism:** Exceptions thrown by stages are captured in dependent futures. join
    surfaces CompletionException; get commonly wraps failures in ExecutionException. Inspect causes
    and cancellation separately rather than assuming every callback sees identical wrappers.
    An observer that throws can fail its dependent stage, so whenComplete is not a harmless recovery
    stage. orTimeout and completeOnTimeout complete the target future; use copy when callers need
    separate deadline views. The example times out a copy, then completes the original successfully,
    demonstrating lifecycle separation without starting any real I/O.

    **Common Mistake:** Assuming allOf cancels siblings or fails fast as soon as one dependency
    fails, or assuming CompletableFuture.cancel(true) interrupts its supplier. Configure transport
    timeouts and pass the remaining end-to-end budget to clients. Own task handles and cooperative
    cancellation when necessary; late results must not mutate abandoned request state. Typed
    unavailable results may be safer than fabricated zero prices. Recovery changes business meaning,
    so classify eligible failures rather than swallowing all exceptions.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q33FutureFailureExample.java"
        ```

    **Links:** [Failure APIs](/topics/concurrency/concepts.md#error-handling-required-by-curriculum-frequently-forgotten) ·
    [Unhandled-join review](/topics/concurrency/code-review.md#completablefuture-unhandled-join) ·
    [Service solutions](/topics/concurrency/solutions.md) · [Deadline exercise](/topics/concurrency/exercises.md#exercise-8).

### How does AQS coordinate state, parked waiters, and Condition signalling without granting a lock immediately? { #q34 }

??? question "Reveal answer"

    **Short Answer:** AbstractQueuedSynchronizer separates a synchronizer's state policy from
    queued waiting. A Condition has its own wait protocol: await releases the associated lock;
    signal makes a waiter eligible to compete again; await returns only after lock reacquisition.

    **Internal Mechanism:** AQS subclasses define exclusive/shared state acquisition and release.
    ReentrantLock uses state for hold count/ownership; semaphore state represents permits; latch
    state counts remaining events. Contended acquisition uses queued waiters and parking/unparking,
    with state rechecks because a wake-up is not ownership. Condition waiting releases the full
    reentrant hold and reacquires it before returning/throwing as specified. Signalled waiters move
    toward synchronization-queue acquisition while the signalling thread still owns the lock.
    Exact queue-node fields and wake-up mechanics are JDK implementation details, not API promises.

    **Common Mistake:** Using if instead of while around a predicate, signalling without holding
    the associated lock, or assuming park cannot return spuriously. Protect both predicate and
    payload with the same protocol, use interruptible/deadline-aware waits, and unlock in finally.
    The example coordinates entry into await and checks publication/reacquisition; it cannot inspect
    or prove internal AQS node layout, FIFO scheduling, or absence of every possible starvation case.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q34ConditionProtocolExample.java"
        ```

    **Links:** [AQS architecture](/topics/concurrency/concepts.md#2-abstractqueuedsynchronizer-aqs-architecture) ·
    [Lock protocols](/topics/concurrency/exercises.md#exercise-5) · [Monitor contract](#q38).

### Threads are active but requests do not finish: how do you distinguish livelock, starvation, and deadlock? { #q35 }

??? question "Reveal answer"

    **Short Answer:** Deadlock is a dependency cycle preventing progress; livelock is repeated
    state changes/retries without useful completion; starvation denies one participant progress
    while others may continue. CPU utilization alone cannot reliably distinguish them.

    **Internal Mechanism:** Correlate completed work, retry counts, queue waits, owners, and repeated
    stack samples. JVM deadlock detection covers some monitor/ownable-synchronizer cycles, not every
    executor, database, or distributed dependency. Global ordering breaks circular wait for ordered
    resources. Retrying symmetric tryLock failures can create livelock; bound attempts/deadlines,
    release partial acquisitions, use jitter or a coordinator, and define a terminal failure response.
    Fair ReentrantLock reduces barging under its contract, but untimed tryLock can barge and the OS
    still controls scheduling. Fairness is not an unconditional deadline or throughput guarantee.

    **Common Mistake:** Raising pool size, assigning thread priorities, or adding infinite jittered
    retries instead of changing the dependency graph. A timeout must not leave partially applied
    effects or leaked locks. The example forces another thread's timed acquisition to fail while
    the owner holds the lock, then verifies cleanup; it deliberately does not create a permanent
    deadlock or pretend one finite run proves universal starvation freedom.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q35BoundedLockAttemptExample.java"
        ```

    **Links:** [Liveness failures](/topics/concurrency/concepts.md#5-deadlock-livelock-starvation) ·
    [Lock-order review](/topics/concurrency/code-review.md#lock-ordering-deadlock) ·
    [Ordered-transfer fix](/topics/concurrency/solutions.md#deadlock-free-account-transfer).

### If virtual threads are cheap, why bound admission separately from downstream concurrency? { #q36 }

??? question "Reveal answer"

    **Short Answer:** Virtual threads make many supported blocking waits cheaper; they do not
    create database connections, CPU, memory, or API quota. A semaphore limits active resource users,
    while admission limits total accepted work, including waiters and retained request payloads.

    **Internal Mechanism:** Use one virtual thread per finite task and a timed semaphore around
    scarce work; release only after acquisition and in finally. With an unbounded incoming stream,
    two permits can coexist with 100,000 waiting tasks, so also bound the input queue/admission and
    end-to-end lifetime. In a stable system Little's law relates average in-flight work to throughput
    times average latency; it is a sizing check, not proof that downstream capacity is sufficient.
    CPU-bound work still needs core/CPU-quota-aware parallelism. Spring's virtual-thread property
    does not automatically impose those application resource limits or replace custom executors.

    **Common Mistake:** Pooling virtual threads, treating a semaphore as a rate limiter, or assuming
    Future cancellation proves the body has stopped. Use real client deadlines and cooperative
    cancellation, then verify owned workers terminate. The finite example asserts virtual execution,
    active-call limits, and permit restoration; it measures neither carrier migration nor a pinning
    speedup. Java 21 pinning behavior must not be generalized to JDK 24+.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q36VirtualAdmissionExample.java"
        ```

    **Links:** [Bounds](/topics/concurrency/concepts.md#10-bounded-vs-unbounded-concurrency-senior-view) ·
    [Lifecycle/cancellation exercise](/topics/concurrency/exercises.md#exercise-9) ·
    [Unbounded executor review](/topics/concurrency/code-review.md#unbounded-thread-creation) ·
    [Bounded fix](/topics/concurrency/solutions.md#bounded-executor-job-processor).

### Does ConcurrentHashMap make a mutable value, a check-then-act workflow, or a multi-key snapshot atomic? { #q37 }

??? question "Reveal answer"

    **Short Answer:** No. ConcurrentHashMap provides concurrent per-key operations and publication,
    not arbitrary workflow transactions or automatic thread safety of stored mutable objects.
    compute/merge can protect the per-key map update, not an unrelated later mutation.

    **Internal Mechanism:** computeIfAbsent installs a safely published value; that value still
    needs its own concurrency contract. The example uses LongAdder, not ArrayList, for shared updates.
    Mapping functions should be short and non-blocking: colliding updates can coordinate on a bin,
    and recursive/side-effectful map mutation can fail. Iteration and size observations under updates
    are not a point-in-time multi-key snapshot. Modern OpenJDK combines CAS, bin coordination, and
    cooperative resize; these details do not make every operation universally lock-free.

    **Common Mistake:** Enforcing quotas with LongAdder.sum, calling remote services inside compute,
    or racing clear/removal with exact accounting: writers may increment detached counters. Observe
    exact totals after quiescence, use epochs/lifecycle exclusion for reset, and publish a single
    immutable aggregate or use a shared lock/transaction for cross-key invariants. The example's
    final total is exact only after all worker futures complete.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q37PerKeyMetricsExample.java"
        ```

    **Links:** [Map internals](/topics/concurrency/concepts.md#4-concurrenthashmap-internals) ·
    [Lost-update review](/topics/concurrency/code-review.md#lost-update-on-shared-counter) ·
    [Metrics fix](/topics/concurrency/solutions.md#lock-free-hit-counter-and-metrics).

### Which monitor behaviors can bytecode and ownership checks prove, and which object-header claims are VM-specific? { #q38 }

??? question "Reveal answer"

    **Short Answer:** Instance synchronized methods lock this; static synchronized methods lock
    the declaring Class object; blocks lock the evaluated object. Mutual exclusion, reentrancy,
    monitor ownership, and unlock/lock visibility are contracts; Mark Word layouts are not.

    **Internal Mechanism:** javap shows ACC_SYNCHRONIZED for synchronized methods and
    monitorenter/monitorexit for blocks. The runtime releases the monitor on normal or exceptional
    exit. wait temporarily releases the specified monitor and must reacquire it; it does not release
    every other lock held by the thread. HotSpot may use different lightweight/inflated locking
    representations depending on JDK/options/contention, so fixed header bits or stack-pointer
    layouts cannot be inferred from Java source. AQS locks use a different Java-level protocol.

    **Common Mistake:** Synchronizing related state on different objects, exposing this as a public
    lock, or claiming synchronized always means an OS mutex transition. The example asserts ownership
    and release, not header inflation or generated native instructions. Use runtime-specific profiling
    for performance claims and keep slow calls outside critical sections when possible.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q38MonitorOwnershipExample.java"
        ```

        ```bash
        javap -c -v -p -classpath modules/03-concurrency/build/classes/java/examples lab.concurrency.questions.Q38MonitorOwnershipExample
        ```

    **Links:** [Monitor internals](/topics/concurrency/concepts.md#1-intrinsic-monitors-object-headers) ·
    [Condition protocol](#q34) · [Lock-order fix](/topics/concurrency/solutions.md#deadlock-free-account-transfer).

### How does ThreadLocal work internally, from hashing to set, get, and remove? { #q40 }

??? question "Reveal answer"

    **Short Answer:** A `ThreadLocal` is a key; each accessing thread owns its own `ThreadLocalMap`, so the same key selects different values in different threads.

    **Internal Mechanism:** In OpenJDK 21, entries have weak-reference keys and strong values in a power-of-two, open-addressed table. Each key receives a generated `threadLocalHashCode` (successive values add `0x61c88647`), not the user's value hash; indexing masks it with `length - 1`, then probes linearly using key identity. `set` inserts/replaces; `get` probes and initializes an absent entry; `remove` clears the key and expunges the entry, repairing the probe run. These are implementation details, not a public map API.

    **Rare/Edge Cases:** `initialValue()` defaults to null; `withInitial(supplier)` invokes the supplier lazily per thread, not once per key. Both may allocate expensive per-thread objects; `remove` makes the next `get` initialize again, while `set(null)` keeps a present null mapping. Stale-key cleanup is opportunistic: missed lookups, insertion scans (`cleanSomeSlots`), and rehash/`expungeStaleEntries` paths do not constitute a background sweeper or a full scan on every `get`.

    **Common Mistake:** Assuming weak keys imply weak values or timely reclamation. See [retention mechanics](#q41) and the existing [ThreadLocal/ScopedValue comparison](#why-are-threadlocal-variables-hazardous-with-virtual-threads-and-thread-pools-and-how-does-scopedvalue-address-this).

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q40ThreadLocalInternalsExample.java"
        ```

    **Links:** [Thread-local lifecycle](/topics/concurrency/concepts.md#11-threadlocal-lifecycle-and-context).

### Why can ThreadLocal retain memory in a thread pool even though its keys are weak? { #q41 }

??? question "Reveal answer"

    **Short Answer:** A live pool worker retains its map and each entry's strong value until explicit removal, opportunistic stale-entry cleanup, or thread termination. Request completion alone changes none of these lifetimes.

    **Internal Mechanism:** Distinguish a still-live key with a forgotten `remove()` from a collected key whose entry now has a null referent. The latter is a stale entry, but GC clears only the weak key, not its strong value; an idle worker or a hot direct-hit lookup may retain it indefinitely. Always scope installation with `try/finally`; remove at an owned request boundary, or restore a previous value for a nested scope.

    **Rare/Edge Cases:** `InheritableThreadLocal` copies bindings when a child thread is constructed, not on task submission; the default `childValue` shares the value reference. A lazily created/replacement worker can therefore inherit a request's context and retain it after the parent removes its own binding. A value can also keep the key reachable indirectly: application value → application class/classloader → static key (or directly reference the key), preventing even weak-key clearing. A value referencing the key's class is relevant when that loader retains the class holding the static key; class reference alone is not universal proof of a cycle.

    **Common Mistake:** Trying `System.gc()`, increasing heap, or switching to inheritable context instead of fixing ownership. Heap-dump paths from live worker → map → entry → value distinguish retention from ordinary allocation. General virtual-thread trade-offs are covered [here](#why-are-threadlocal-variables-hazardous-with-virtual-threads-and-thread-pools-and-how-does-scopedvalue-address-this); [Q45](#q45) applies the mechanism to tenant isolation.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q41ThreadLocalRetentionExample.java"
        ```

    **Links:** [Lifecycle and cleanup](/topics/concurrency/concepts.md#11-threadlocal-lifecycle-and-context). The example demonstrates inheritance/cleanup deterministically, not GC timing.

### How do you propagate MDC or request context with @Async and CompletableFuture? { #q42 }

??? question "Reveal answer"

    **Short Answer:** Snapshot a minimal immutable context at the submitting boundary, install it for task execution, and restore the worker's previous context in `finally`.

    **Internal Mechanism:** Configure a `TaskDecorator` on the `ThreadPoolTaskExecutor` actually selected by `@Async`, or wrap an `Executor` so each `execute` captures and decorates its runnable. For `supplyAsync`, carry the captured context inside the supplier or pass the decorated executor explicitly. MDC uses `getCopyOfContextMap`, `setContextMap`, and `clear` for an absent snapshot; copying MDC is not equivalent to propagating an active span or authorization. The canonical [observability MDC question(/topics/observability/questions.md#how-do-you-propagate-mdc-context-across-java-thread-pools) covers logging APIs; [Q30's production scenario](#production-incident-mdc-trace-context-and-securitycontext-silently-lost-across-completablefuture-pipeline-stages) covers lost context.

    **Rare/Edge Cases:** Restore rather than blindly clear for nested tasks and `CallerRunsPolicy`. An empty snapshot must hide an old worker value during the task. Each async boundary needs coverage; non-async continuations can run on the registering/completing thread. Decorating an executor captures that thread's context at submission, which may not be the original request context for a later stage: explicitly carry the original snapshot when required. Do not retain servlet requests or mutable context maps in queued closures.

    **Common Mistake:** Using `InheritableThreadLocal`, decorating a different executor than `@Async` uses, or expecting default `supplyAsync` common-pool tasks to see request state. Security context needs a supported security-aware wrapper and authorization checks, not trust in MDC. The JDK-only example models snapshot/install/restore without adding SLF4J.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q42AsyncContextExecutorExample.java"
        ```

    **Links:** [Context ownership](/topics/concurrency/concepts.md#11-threadlocal-lifecycle-and-context).

### When should you avoid parallel streams? { #q43 }

??? question "Reveal answer"

    **Short Answer:** Avoid them for blocking I/O, small or poorly splittable datasets, nested parallelism, and workloads requiring explicit admission, executor isolation, or request-context propagation.

    **Internal Mechanism:** Parallel stream evaluation partitions spliterator work into fork/join tasks; ordinary use shares common-pool capacity with other work, including default async futures. Blocking calls can starve unrelated work; work-stealing cannot turn I/O waits into available CPU. Splitting, merging and ordered operations (`forEachOrdered`, ordered `limit`/`distinct`) can cost more than useful computation. Prefer a sequential stream for cheap work, or an explicit bounded executor / admission-controlled virtual threads for I/O.

    **Rare/Edge Cases:** A caller holding a monitor while waiting for a parallel terminal operation can deadlock if worker lambdas need that same monitor. Nested parallel streams compete for the same resources rather than multiplying CPU capacity. Running within a custom ForkJoinPool is implementation-sensitive isolation, not a Stream executor-selection API. Parallel stream callbacks may run on the caller as well as workers: ThreadLocal/MDC presence is not reliable. Terminal-operation timing includes scheduling/merge costs; use representative benchmarks plus JFR/pool telemetry, not println or one stopwatch run.

    **Common Mistake:** Assuming `parallel()` guarantees speedup or encounter-ordered side effects. Keep lambdas non-interfering; use associative reductions instead of synchronized shared accumulation. The example verifies result and encounter-order contracts only; it proves no speedup or starvation.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q43ParallelStreamTradeoffsExample.java"
        ```

    **Links:** [Parallel-stream decision table](/topics/concurrency/concepts.md#12-parallel-streams-workload-fit) · [Work stealing](/topics/concurrency/concepts.md#5-forkjoinpool-work-stealing) · [Pool starvation scenario](#production-incident-single-pool-task-delegation-causes-thread-pool-starvation-deadlock).

### How does ConcurrentHashMap differ from Collections.synchronizedMap()? { #q44 }

??? question "Reveal answer"

    **Short Answer:** `synchronizedMap` serializes map operations on one wrapper monitor; `ConcurrentHashMap` allows concurrent reads and fine-grained updates, with atomic per-key operations but no automatic multi-key transaction.

    **Internal Mechanism:** Modern OpenJDK CHM uses CAS for some updates, bin-level coordination for collisions, and cooperative resizing, not the old fixed Segment/striped-lock design. See [Q15 internals](#how-is-concurrenthashmap-implemented-internally-in-modern-java) rather than inferring every operation is lock-free. CHM iterators are weakly consistent (no `ConcurrentModificationException`, no snapshot guarantee); synchronized-map traversal must synchronize externally on the returned map, not its view, and all users must respect that wrapper.

    **Rare/Edge Cases:** CHM forbids null keys and values, making null unambiguously absent. A synchronized wrapper preserves its backing map's null policy (`HashMap` permits null; not every backing map does). Its delegated `compute`/`merge` run under the global lock; a separate `containsKey`/`put` pair still needs one enclosing lock. CHM `compute`/`merge` are atomic per key; callbacks must be short, avoid recursive mutation, and returning null can remove/omit a mapping. Neither protects mutable objects stored as values; [Q37](#q37) covers compound invariants.

    **Common Mistake:** Relying on a fail-fast iterator for correctness, synchronizing on CHM and expecting its internal operations to honor that monitor, or calling a synchronized map's iterator without the outer lock. A synchronized map can be adequate for low contention and a simple shared-lock protocol; CHM favors scalable independent-key access.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q44ConcurrentMapComparisonExample.java"
        ```

    **Links:** [Concurrent map mechanics](/topics/concurrency/concepts.md#4-concurrenthashmap-internals) · [Basic atomicity choice](#q39).

### A task sets a `ThreadLocal` on the submitting thread and reads it inside a pooled `ExecutorService` task — what does the worker see? { #q46 }

Predict the output (a warm single-thread pool — the worker thread already exists):

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q46ThreadLocalPoolVisibilityExample.java:predict"
```

??? question "Reveal answer"
    The worker prints `null` — or worse, a **stale value** left behind by a previous task on a reused pooled thread.

    **Mechanism:** each thread owns its own `ThreadLocalMap` ([Q40](#q40)); `submit` places a `Runnable` on a queue — nothing copies the caller's bindings. On a fresh worker `get()` returns `null`. On a reused worker it returns whatever an earlier task forgot to `remove()`: silent wrong-tenant data that looks plausible, which is the worse failure than an obvious `null` ([Q41](#q41), [Q45](#q45)). Removing the binding on the submitting thread afterwards does not clean the worker's map.

    **Full matrix:**

    | Mechanism | What the worker sees |
    |---|---|
    | `ThreadLocal` + `submit` | `null` on a fresh worker; the previous task's **stale** value on a reused one |
    | `InheritableThreadLocal` | The binding captured at **thread construction**, not at submit time — a pre-started pool worker sees `null`, a lazily created one sees a creation-time snapshot, and neither ever observes later parent updates |
    | `ScopedValue` (Java 21) | Nothing — the binding exists only inside `ScopedValue.where(...)` on the bound thread; pool tasks outside that scope see it unbound and cannot leak or mutate it (immutable rebinding via `ScopedValue.where`) |
    | Capture/restore wrapper | The submit-time snapshot, installed on the worker and restored/`remove()`d in `finally` |

    **Fix / Common Mistake:** snapshot on the submitting thread, install inside the task, and restore the previous binding (or `remove()`) in `try/finally`; a `TaskDecorator` or wrapped executor applies this systematically ([Q42](#q42)). Capturing inside the task is too late; propagating without cleanup poisons the next task. Do not reach for `InheritableThreadLocal` — pool workers are created before (or reused long after) the request that set the value.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q46ThreadLocalPoolVisibilityExample.java"
        ```

    **Links:** [Thread-local lifecycle and context](/topics/concurrency/concepts.md#11-threadlocal-lifecycle-and-context).

<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior

### What are the four Coffman conditions for deadlock and how are they prevented?

??? question "Reveal answer"
    The four conditions are:
    1. **Mutual Exclusion**: Resources cannot be shared.
    2. **Hold and Wait**: A thread holds resources while waiting for others.
    3. **No Preemption**: Resources cannot be forcibly taken away.
    4. **Circular Wait**: A closed chain of threads exists where each waits for a resource held by the next.

    A **strict canonical global lock order** breaks circular wait for resources obeying that order. Timed tryLock needs release of partial acquisitions, bounded retries/deadlines, and safe failure handling; timeouts alone do not prove progress and symmetric retries can livelock. See [liveness diagnosis](#q35).

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q17DeadlockPreventionStrategiesExample.java"
        ```

### How does `ForkJoinPool` work-stealing differ from standard `ThreadPoolExecutor` task scheduling?

??? question "Reveal answer"
    Standard `ThreadPoolExecutor` uses a single shared blocking queue from which all workers compete to dequeue tasks.
    
    `ForkJoinPool` assigns each worker thread its own double-ended queue (`WorkQueue`). Workers push/pop sub-tasks from their own deque's tail in LIFO order (maximizing cache warmth). When a worker runs out of work, it steals tasks from the head of another worker's deque in FIFO order, drastically reducing lock contention.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q18ForkJoinWorkStealingExample.java"
        ```

### How do Java 21 Virtual Threads work, and what causes carrier thread pinning?

??? question "Reveal answer"
    Virtual threads are lightweight, user-mode threads managed by the JVM runtime and scheduled onto a small pool of OS carrier threads. When a virtual thread executes blocking I/O, the JVM unmounts its call stack to the heap, freeing the carrier thread.
    
    **Pinning** occurs when a virtual thread enters a `synchronized` block or executes native JNI methods. In Java 21, the carrier thread cannot unmount during blocking calls inside `synchronized` blocks. To avoid pinning in I/O-heavy paths, replace `synchronized` with `ReentrantLock`.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q19VirtualThreadPinningExample.java"
        ```

### Why are `ThreadLocal` variables hazardous with virtual threads and thread pools, and how does `ScopedValue` address this?

??? question "Reveal answer"
    In pooled thread environments, `ThreadLocal` values persist across reused tasks, leading to memory leaks and cross-request security pollution unless explicitly cleaned with `remove()`. With millions of virtual threads, `ThreadLocal` memory overhead scales poorly.
    
    `ScopedValue` is preview in Java 21 and finalized in Java 25. It binds a value for a dynamic scope, with structured-child inheritance under the API's rules; the bound object is not automatically deeply immutable. The example below demonstrates ThreadLocal cleanup only, not an executed ScopedValue binding. Prefer immutable context values and explain the target JDK's API explicitly.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q20ScopedValueStructuredConcurrencyExample.java"
        ```

### What constitutes safe publication of shared objects in the Java Memory Model?

??? question "Reveal answer"
    Safe publication guarantees that an object's initialized state is fully visible to other threads without seeing partially initialized fields.
    
    Safe publication techniques:
    1. Initializing reference in a static initializer block.
    2. Storing the reference in a `volatile` field or `AtomicReference`.
    3. Proper construction of final fields provides special initialization safety when this does not escape; it is not a general publication edge for later mutable state.
    4. Storing the reference in a thread-safe collection (such as `ConcurrentHashMap` or `BlockingQueue`).

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q21SafePublicationPatternsExample.java"
        ```

### How do lock-free data structures prevent the ABA problem using versioned atomic references?

??? question "Reveal answer"

    **Short Answer:** The ABA problem occurs in CAS loops when a memory address changes from value A to B and back to A; CAS succeeds despite intervening structural modifications. It is resolved using monotonic versioning via `AtomicStampedReference`.

    **Deep Explanation:** In a lock-free Treiber stack, if thread 1 reads top $A$ (pointing to $B$), pauses, and thread 2 pops $A$, pops $B$, and pushes $A$ back onto the stack, thread 1's CAS $(A \to B)$ succeeds. However, node $B$ was already unlinked and may contain recycled garbage, corrupting the stack structure.

    **Internal Mechanism:** `AtomicStampedReference` pairs the memory reference with an integer stamp (version number); both must match atomically via CAS for the update to succeed.

    **Example:** [Lock-free Treiber stack](/topics/concurrency/concepts.md#4-synchronization-lock-free-primitives).

    **Common Mistake:** Assuming raw CAS on object identity (`AtomicReference`) is sufficient for dynamic linked-node data structures with object recycling.

    **Production Consideration:** Use standard Java concurrent collections (`ConcurrentLinkedQueue`) which utilize garbage collection and unlinking markers, avoiding manual ABA management.

    **Follow-up Questions:**
    - How does optimistic concurrency control in JPA mirror ABA prevention through row versioning? See [JPA / Hibernate: Optimistic vs Pessimistic Locking](/topics/jpa-hibernate/questions.md#how-do-optimistic-locking-and-pessimistic-locking-differ-in-jpa)
    - How does Java garbage collection eliminate pointer recycling ABA hazards compared to manual C/C++ memory management? See [JVM: GC Reachability](/topics/jvm/questions.md#what-is-a-garbage-collection-root-and-object-reachability)

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q26LockFreeStackAbaExample.java"
        ```

### What causes virtual thread carrier pinning and why does ReentrantLock avoid it?

??? question "Reveal answer"

    **Short Answer:** Virtual threads mount on OS platform carrier threads. Blocking inside a `synchronized` block/method or native call pins the virtual thread to its carrier, preventing other virtual threads from executing on that worker. `ReentrantLock` uses `LockSupport.park()`, allowing the virtual thread to cleanly unmount.

    **Deep Explanation:** HotSpot's object monitor implementation (`synchronized`) ties thread state to native OS thread control blocks. When a virtual thread blocks on an intrinsic lock monitor, HotSpot cannot detach the continuation from the carrier stack. In contrast, `ReentrantLock` uses `AbstractQueuedSynchronizer` and Java-level virtual thread parking.

    **Internal Mechanism:** When `LockSupport.park()` is called on a virtual thread, HotSpot captures its call frame into the heap continuation and unmounts it from the `ForkJoinPool` carrier thread, freeing the carrier to execute other virtual threads.

    **Example:** [Virtual thread carrier pinning](/topics/concurrency/concepts.md#9-virtual-threads-structured-concurrency-java-21).

    **Common Mistake:** Migrating an I/O-intensive legacy codebase to virtual threads without replacing `synchronized` database connection blocks or JDBC driver internal monitors.

    **Production Consideration:** Detect carrier pinning by running with `-Djdk.tracePinnedThreads=full` and replace synchronized critical sections with `ReentrantLock` or `StampedLock`.

    **Follow-up Questions:**
    - How does prolonged carrier pinning exhaust HikariCP database connection pool availability? See [Spring Transactions: Connection Pool Starvation](/topics/spring-transactions/questions.md#compare-propagationrequired-and-propagationrequires_new-what-are-the-connection-pool-implications-of-each)
    - How do database driver connection timeouts interact with virtual thread unmounting? See [Database / SQL: Connection Timeouts](/topics/database-sql/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q27VirtualThreadCarrierPinningExample.java"
        ```

### Why does LongAdder outperform AtomicLong under high write contention across multiple CPU sockets?

??? question "Reveal answer"

    **Short Answer:** A shared AtomicLong counter has **true contention**: writers update the same logical value. LongAdder distributes updates across a base and striped cells, often improving write throughput under contention; this is workload-dependent, not a guaranteed speedup.

    **Deep Explanation:** True sharing is distinct from false sharing, where independent variables occupy a shared cache line. Cache-line ownership transfers can cost throughput in both cases. Exact coherence protocols, line sizes, padding, and emitted atomic instructions depend on the hardware/JVM; Java does not require every volatile access to flush all caches to RAM.

    **Internal Mechanism:** OpenJDK's Striped64 uses per-thread probes to select/update cells and adapts under contention, with padding intended to reduce false sharing. It does not assign one permanent cell per CPU/thread or guarantee zero interference. Sum combines cells and is not an atomic snapshot while writers run.

    **Example:** [LongAdder striped contention](/topics/concurrency/concepts.md#4-synchronization-lock-free-primitives).

    **Common Mistake:** Using `LongAdder` when an atomic read-modify-write operation (like `compareAndSet` or exact instantaneous monotonic sequencing) is required; `LongAdder.sum()` returns an eventually consistent snapshot.

    **Production Consideration:** Default to `LongAdder` for metrics, telemetry counters, and request rate tracking; reserve `AtomicLong` for sequence generators and lock-free state machines.

    **Follow-up Questions:**
    - How does hardware cache-line padding and `@Contended` prevent false sharing at the byte level? See [Core Java: False Sharing Padding](/topics/core-java/questions.md#high-frequency-counter-updates-on-multi-socket-servers-cause-heavy-cpu-pipeline-stalls-diagnose-and-redesign-it)
    - What Micrometer counter implementations utilize LongAdder for thread-safe throughput tracking? See [Observability: Metrics and Counters](/topics/observability/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q28LongAdderCellContentionExample.java"
        ```

<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Scenarios

### Production incident: A thread pool experiences self-deadlock when parent tasks block on subtasks. How do you diagnose and resolve it?

??? question "Reveal answer"
    **Symptom**: Under load, application latency spikes to infinite timeouts, active worker count equals pool maximum, but CPU utilization is 0%.
    
    **Root Cause**: Parent tasks submit child tasks to the same bounded `ThreadPoolExecutor` and block waiting via `future.get()`. When parent tasks consume all core/max worker threads, no worker remains to pick up the child tasks from the queue, causing a permanent circular wait.
    
    **Fix**:
    1. Decouple thread pools: Use dedicated executors for parent orchestrations and child subtasks.
    2. Use non-blocking asynchronous composition (`CompletableFuture.allOf`) instead of synchronous `.get()` / `.join()`.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q22ThreadPoolSelfDeadlockScenarioExample.java"
        ```

### Production incident: Enabling virtual threads in a Spring Boot application causes throughput collapse due to carrier pinning. How do you detect and fix it?

??? question "Reveal answer"
    **Symptom**: Enabling `spring.threads.virtual.enabled=true` fails to scale concurrent HTTP requests; carrier threads become exhausted and response latency degrades.
    
    **Diagnosis**: Run the JVM with `-Djdk.tracePinnedThreads=full` or inspect Java Flight Recorder (JFR) `jdk.VirtualThreadPinned` events to find call stacks blocking inside `synchronized` monitors.
    
    **Fix**: Refactor third-party drivers or application locking from `synchronized` methods/blocks to `ReentrantLock`.

    ??? example "Example"
        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q23VirtualThreadPinningScenarioExample.java"
        ```

### Production incident: Single-pool task delegation causes thread pool starvation deadlock

??? question "Reveal answer"

    **Short Answer:** Submitting dependent subtasks to the same bounded thread pool that executes their parent tasks causes self-deadlock when parent tasks occupy all worker threads while waiting on queued subtasks.

    **Deep Explanation:** When high concurrency arrives, parent tasks are scheduled onto all available worker threads in the pool. Each parent then submits child tasks into the pool's work queue and invokes `future.get()` or `future.join()`. Because all worker threads are parked waiting for results, no thread is free to dequeue and run the child tasks, creating a permanent deadlock with 0% CPU utilization.

    **Internal Mechanism:** Circular wait condition on worker thread availability in a single shared bounded queue.

    **Example:** [Thread pool self-deadlock](/topics/concurrency/code-review.md).

    **Common Mistake:** Sizing the thread pool larger without isolating parent and child execution pipelines; higher thread counts merely delay deadlock until traffic spikes.

    **Production Consideration:** Use separate, dedicated thread pools for orchestration tasks versus blocking subtasks, or use asynchronous non-blocking composition (`CompletableFuture.thenCompose`) which never blocks worker threads during subtask execution.

    **Follow-up Questions:**
    - How does Spring's `@Async` annotation configure separate task executors to avoid pool starvation? See [Spring Core: Asynchronous Execution](/topics/spring-core/questions.md)
    - How does the Bulkhead pattern isolate downstream call dependencies from crashing upstream services? See [Resilience: Bulkhead Pattern](/topics/resilience/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q29ThreadPoolStarvationDeadlockScenarioExample.java"
        ```

### Production incident: MDC trace context and SecurityContext silently lost across CompletableFuture pipeline stages

??? question "Reveal answer"

    **Short Answer:** Asynchronous tasks dispatched to standard `ForkJoinPool` or `ExecutorService` run on worker threads that do not inherit `ThreadLocal` context from the request-handling thread, stripping correlation IDs and authentication tokens.

    **Deep Explanation:** In Spring Boot / servlet architectures, request tracing (`MDC`) and authentication (`SecurityContextHolder`) are stored in `ThreadLocal` variables. When application logic calls `CompletableFuture.supplyAsync()` or switches execution pools, worker threads have empty `ThreadLocal` maps. Logs become un-correlated, and downstream secured method calls throw `AccessDeniedException` or operate as anonymous users.

    **Internal Mechanism:** `ThreadLocal` storage is isolated per OS thread; standard task dispatch does not copy or propagate thread-local values across execution boundaries.

    **Example:** [Async context propagation](/topics/concurrency/code-review.md).

    **Common Mistake:** Using `InheritableThreadLocal`, which only copies context at thread *creation* time, failing completely with pooled reusable threads.

    **Production Consideration:** Use Micrometer Observation / Context Propagation library, or wrap executor services with task decorators (`ContextPropagatingTaskDecorator`) that snapshot context on submission and restore/clean it up on worker threads.

    **Follow-up Questions:**
    - How does Spring Security configure `DelegatingSecurityContextAsyncTaskExecutor` for context handover? See [Spring Security: Asynchronous Context Propagation](/topics/spring-security/questions.md)
    - How do OpenTelemetry and W3C TraceContext standards structure correlation identifiers across microservice boundaries? See [Observability: Distributed Tracing](/topics/observability/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q30AsyncContextPropagationScenarioExample.java"
        ```

### Production incident: after an authentication error, unrelated users intermittently receive another tenant's invoice; retries often succeed. How do you investigate and contain it? { #q45 }

??? question "Reveal answer"

    **Short Answer:** Treat this as a tenant-isolation security incident. Contain the affected path, preserve sanitized evidence, and fail closed when verified request identity is absent. A reused servlet worker carrying the previous request's ThreadLocal tenant is a concrete hypothesis, not a conclusion from symptoms alone.

    **Deep Explanation:** Correlate request IDs, authenticated principal, authorized tenant, selected data partition, and worker identity without logging secrets. Reproduce on a single-worker executor: process tenant A, trigger the exceptional/early-return path, then process B or an unauthenticated request. Compare with cache-key, session, and database row-security hypotheses. The existing [context practice question](/topics/concurrency/questions.md#how-do-threadlocal-and-mdc-leak-across-requests-or-disappear-across-async-work) introduces the general failure; this scenario drills into exceptional lifetimes and retention.

    **Internal Mechanism:** A servlet worker outlives the request. Missing cleanup leaves a live key/value available to subsequent requests; a fallback to the existing value turns retention into data exposure. With a collected key, a stale entry still strongly retains its value until opportunistic expunging ([Q40](#q40), [Q41](#q41)); a stale null-key entry alone is not returned by a new, distinct ThreadLocal key. A value that directly references its key, or reaches an application classloader retaining a static key, can keep the weak referent alive and obstruct redeployment cleanup.

    **Example:** The dedicated example checks safe binding, exception cleanup, tenant-switch restoration, and a rejected request with no identity on the same worker; it deliberately does not add a broken servlet implementation outside `broken-examples`.

    ??? example "Example"

        ```java
        --8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q45TenantContextIsolationScenarioExample.java"
        ```

    **Common Mistake:** Clearing only on the successful path, treating MDC as authorization, trusting a client tenant header without checking principal membership, or merely restarting workers. `InheritableThreadLocal` is not propagation: new/lazily expanded/replacement pool threads may copy stale values at construction, and parent removal does not clear their bindings. Existing workers do not get fresh task context.

    **Production Consideration:** Bind only an immutable, authorized context in the outer filter boundary and remove it in `finally`, including error paths; nested trusted scopes restore their prior binding. Servlet async redispatch/offload needs an explicit boundary policy and [task propagation](#q42); never share a mutable request/security object. Reject absent identity and enforce tenant predicates/row-level authorization independently of context storage. Regression-test exceptions, early returns, redispatch, worker reuse, and async execution; inspect sanitized heap paths for retained values. Virtual threads avoid cross-request reuse when created per request but can multiply per-thread maps, initialized caches, and inherited map copies at high concurrency; inherited values are normally references, not deep copies. Bound admission and keep context small.

    **Follow-up Questions:** Would TransmittableThreadLocal help? It is a third-party capture/replay/restore mechanism requiring correctly instrumented executors, not an authorization or cleanup cure; assess stale snapshots, mutable references, and queue retention before adopting (no dependency added here). Would ScopedValue help? Immutable scoped bindings automatically unbind and can propagate through supported structured-child scopes, but do not automatically cross arbitrary executors or servlet callbacks. It is preview in Java 21 and final in Java 25; this baseline example uses only stable JDK 21 APIs. What happens during hot redeploy, pool expansion, nested impersonation, or a canceled queued task retaining its snapshot?

    **Links:** [Context lifecycle](/topics/concurrency/concepts.md#11-threadlocal-lifecycle-and-context) · [Virtual-thread context trade-offs](#why-are-threadlocal-variables-hazardous-with-virtual-threads-and-thread-pools-and-how-does-scopedvalue-address-this) · [Async-loss scenario Q30](#production-incident-mdc-trace-context-and-securitycontext-silently-lost-across-completablefuture-pipeline-stages).

<!-- --8<-- [end:scenarios] -->

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### How do race conditions, visibility failures, and atomicity violations differ?

Canonical: [Concurrency failures](#what-is-the-difference-between-a-race-condition-a-data-race-and-an-atomicity-violation)

??? question "Reveal answer"
    - **Choose synchronization according to the invariant, not the symptom's name.**
    - **Mechanism:** a race depends on interleaving; a data race involves conflicting unordered accesses; an atomicity violation splits an indivisible business action.
    - **Failure:** a visible counter still loses increments. A JVM lock cannot serialize writes from another pod.
    - **Fix:** volatile for independent flags, atomic operations for one value, locks for compound state, database constraints for shared persistent invariants.
    - **Verify:** coordinate competing operations with barriers and assert final invariants; absence of failure in stress tests is not proof.
    - **Follow-up:** Can individually thread-safe methods compose into a racy check-then-act?
    - **Takeaway:** Synchronize the complete decision and effect.

### What does happens-before guarantee, including final-field initialization?

Canonical: [JMM rules](#what-is-the-java-memory-model-jmm-happens-before-relationship-and-what-are-its-primary-rules)

??? question "Reveal answer"
    - **Happens-before defines observable ordering and visibility, not wall-clock execution order.**
    - **Mechanism:** monitor unlock/lock, volatile write/read, start/join, and executor submission/result retrieval create defined edges that compose transitively.
    - **Failure:** an ordinary reference assignment does not safely publish arbitrary mutable state. Final-field initialization safety is a special construction guarantee, not a general constructor-to-reader happens-before edge.
    - **Fix:** avoid constructor escape; publish through volatile references, locks, initialization, or concurrent containers. Later mutations need their own synchronization.
    - **Trade-off:** immutable values reduce synchronization; mutable graphs require a documented ownership protocol.
    - **Follow-up:** Why is double-checked locking invalid without volatile?
    - **Takeaway:** Explain the publication path, not just the field modifier.

### What is printed when a thread is started right before `println("Done")`?

```java
Thread t = new Thread(() -> System.out.println("Running"));
t.start();
System.out.println("Done");
```

Canonical: [Thread lifecycle](#what-are-the-six-thread-lifecycle-states-in-java)

??? question "Reveal answer"
    - **Either order — the two prints race.**
    - `start()` only *schedules* the new thread; the main thread keeps running.
    - Observed outputs: `Done` then `Running`, or `Running` then `Done`.
    - **Rare case:** `t.run()` instead of `start()` executes on the **current** thread — `Running` always prints first, no concurrency at all.
    - **Fix:** `t.join()`, a `Future`, or a `CountDownLatch` when ordering matters.
    - **Takeaway:** ordering needs a happens-before edge — `start()` creates one for thread start, not for completion.

### Which lock should protect a read-heavy shared structure?

??? question "Reveal answer"
    - **Start with simple locking; adopt specialized locks only with measured benefit.**
    - **Mechanism:** synchronized is reentrant and scoped; `ReentrantLock` adds interruptible/timed acquisition and conditions. Read/write locks permit concurrent readers; `StampedLock` adds validated optimistic reads.
    - **Failure:** optimistic reads can observe inconsistent temporary state; non-reentrant stamped locking can self-deadlock. Fairness changes throughput and does not solve every starvation problem.
    - **Fix:** copy values into locals, validate the stamp, and retry under a read lock before using results. Unlock explicit locks in finally.
    - **Production:** on Java 21, blocking within synchronized can pin virtual-thread carriers; do not generalize that behavior to all later JDKs.
    - **Follow-up:** When would immutable snapshot replacement outperform a read/write lock?
    - **Takeaway:** Complexity must buy demonstrated contention reduction.

### CAS, `AtomicLong`, `LongAdder`, or an atomic snapshot?

??? question "Reveal answer"
    - **Use exact atomics for decisions, striped adders for statistics, and one snapshot for coupled state.**
    - **Mechanism:** CAS retries if an expected value changed; `LongAdder` spreads writes, but `sum` is not an atomic snapshot during updates.
    - **Failure:** separately updated healthy/lag fields can expose a combination that never existed. ABA matters when intervening changes invalidate a protocol, not in every counter.
    - **Fix:** publish related fields as one immutable record through `AtomicReference`; use versions/stamps where ABA matters.
    - **Trade-off:** retry loops waste CPU under contention; locks may perform better. Record failed retries and profile before assuming lock-free means fast.
    - **Follow-up:** Why is `LongAdder` inappropriate for enforcing an exact admission limit?
    - **Takeaway:** Match observation consistency to business correctness.

### How do you size executors and choose a rejection policy?

??? question "Reveal answer"
    - **Bound work by CPU, downstream capacity, memory, and deadline—not thread count alone.**
    - **Mechanism:** CPU work needs roughly available cores; I/O concurrency depends on waiting time. Little's law uses mean throughput and time in a stable system.
    - **Failure:** unbounded queues accumulate expired work; CallerRuns on a servlet, event-loop, or scheduler thread can block critical progress.
    - **Fix:** use bounded queues, explicit rejection mapped to a documented response, and bulkheads per dependency. Remove canceled work where supported.
    - **Verify:** measure queue wait, execution time, rejections, and downstream saturation under overload. Size for container CPU entitlement, not host cores alone.
    - **Follow-up:** What happens when parent tasks wait for children submitted to the same saturated pool?
    - **Takeaway:** A queue is a latency and memory commitment.

### How do you compose parallel calls with a real deadline?

Merged from: §3 CompletableFuture + §17.8

??? question "Reveal answer"
    - **Compose results asynchronously, but enforce deadlines in the actual clients too.**
    - **Mechanism:** `thenApply` transforms; `thenCompose` flattens; `thenCombine` joins independent results. Async variants need an explicit executor for blocking work.
    - **Failure:** `orTimeout` or `completeOnTimeout` completes a future without stopping underlying I/O. `allOf` is not fail-fast cancellation of siblings.
    - **Fix:** pass a remaining request budget into HTTP/JDBC calls, cap concurrency, classify fallback eligibility, and propagate cancellation where the client supports it.
    - **Production:** own executor shutdown; preserve interruption; unwrap errors without assuming every callback receives the same wrapper shape. Do not shut down a shared executor per request.
    - **Follow-up:** How do late results avoid mutating state after the caller has timed out?
    - **Takeaway:** A future timeout is not a resource-release guarantee.

### How do you detect and prevent deadlocks, livelocks, and starvation?

??? question "Reveal answer"
    - **Identify the wait graph and remove a cycle or an unfair resource dependency.**
    - **Mechanism:** deadlock requires mutual exclusion, hold-and-wait, no preemption, and circular wait. Livelock makes activity without progress; starvation denies one actor service.
    - **Diagnosis:** compare repeated thread dumps, owners, queues, and database lock waits. JVM deadlock detection does not cover every executor or distributed wait cycle.
    - **Fix:** establish lock ordering, reduce critical sections, use timed interruptible acquisition, and avoid nested pool dependencies.
    - **Trade-off:** timeout-and-retry requires bounded jitter and safe rollback; otherwise it merely converts deadlock into livelock or overload.
    - **Follow-up:** Why must PostgreSQL deadlock retries restart the complete transaction?
    - **Takeaway:** Count completed work, not merely active threads.

### How do ThreadLocal and MDC leak across requests or disappear across async work?

??? question "Reveal answer"
    - **Thread association is not request association; propagate and restore context explicitly.**
    - **Mechanism:** pooled threads outlive requests; ordinary ThreadLocals do not follow arbitrary executor or CompletableFuture boundaries.
    - **Failure:** missing cleanup exposes another tenant's context; capturing entire requests retains memory. Copying only MDC does not propagate transactions or authorization safely.
    - **Fix:** use framework-supported context snapshots/decorators, capture only necessary values, and restore prior context in finally rather than blindly clearing nested callers' state.
    - **Verify:** alternate principals and correlation IDs on reused threads, including exceptional completion. Never transplant a JDBC transaction to another thread.
    - **Follow-up:** What are the costs of thousands of virtual-thread-local instances?
    - **Takeaway:** Context needs an owner, scope, and cleanup path.

### When should a Java 21 service adopt virtual threads?

Merged from: §3 virtual threads + §15 virtual-thread follow-up

??? question "Reveal answer"
    - **Use them for blocking concurrency after qualifying the whole dependency path.**
    - **Mechanism:** many virtual threads share carrier threads; supported blocking operations can unmount them. CPU work still requires CPU time.
    - **Failure:** unbounded request concurrency overloads a small connection pool. Java 21 synchronized/native pinning and large per-thread context can erase benefits.
    - **Fix:** use per-task threads, not virtual-thread pools; bound downstream calls with admission control and deadlines. Measure JFR pinning events, throughput, tail latency, memory, and shutdown.
    - **Trade-off:** reactive code can also coexist with JDBC through explicit isolation; it is not inherently incompatible with outbox SQL, but adds programming-model complexity.
    - **Follow-up:** Which qualification results would justify retaining platform threads?
    - **Takeaway:** Cheaper waiting does not create downstream capacity.

### What does modern `ConcurrentHashMap` guarantee?

??? question "Reveal answer"
    - **It provides safe concurrent per-key operations, not transactions across entries.**
    - **Mechanism:** modern OpenJDK combines CAS, bin-level coordination, volatile publication, and cooperative resize; it is not the old fixed segment design.
    - **Failure:** slow mapping functions block colliding updates; recursive map mutation can fail. Iteration and aggregate size observations are not a globally consistent snapshot.
    - **Fix:** keep compute functions short and side-effect limited; avoid remote I/O inside them. Use a separate lock or immutable aggregate for multi-key invariants.
    - **Trade-off:** null exclusion distinguishes absence cleanly; contention still depends on key distribution. Read the API contract rather than relying on a particular lock implementation.
    - **Follow-up:** How would you deduplicate a slow load without holding map computation open?
    - **Takeaway:** Concurrent containers do not make workflows atomic.

### How does the initialization-on-demand holder implement a lazy singleton?

??? question "Reveal answer"
    - **Class initialization safely constructs the holder's instance on first active use.**
    - **Mechanism:** JVM initialization serializes initialization of the defining class; other threads observe its completed static initialization.
    - **Failure:** there is one instance per defining class loader, not one globally; mutable singleton behavior still races. Initialization failure can leave the class unusable.
    - **Fix:** use a holder for a truly process-local immutable utility; use container-managed lifecycle for external clients needing configuration, shutdown, or replacement.
    - **Trade-off:** static lifetime simplifies access but complicates testing and resource ownership; Spring singletons are per application context.
    - **Follow-up:** How would you test startup failure and close the client predictably?
    - **Takeaway:** Safe construction does not imply safe lifetime management.

### What makes a bounded producer–consumer pipeline production-safe?

??? question "Reveal answer"
    - **Bound admission, define rejection, and make shutdown and delivery guarantees explicit.**
    - **Mechanism:** timed `offer` limits producer waiting; consumers poll or block interruptibly. Capacity bounds queued entries, not their individual byte sizes.
    - **Failure:** memory queues lose accepted items on process death; an interrupt can abandon partially handled work; producers can race shutdown.
    - **Fix:** define when ownership transfers, handle failed offers, stop admission before draining, and use durable storage for business-critical accepted work.
    - **Verify:** test full queues, slow consumers, interruption, handler failure, and draining within a deadline. Record queue age, not only depth.
    - **Follow-up:** When is a poison-pill shutdown unsafe with several producers?
    - **Takeaway:** Backpressure and durability are separate properties.


### How do you choose between `synchronized`, `ReentrantLock`, `AtomicInteger`, and `Semaphore`?

??? question "Reveal answer"
    - **Use the weakest mechanism that covers the invariant: atomic for one value, lock for compound state, semaphore for resource permits.**
    - **`AtomicInteger`:** lock-free CAS on a single value — counters, flags, sequence generation. Cannot coordinate *multiple* fields.
    - **`synchronized`:** mutual exclusion + happens-before via monitor enter/exit; JVM-managed unlock (no forget-to-unlock), supports `wait`/`notify`. Prefer when it suffices — simplest, hardest to misuse.
    - **`ReentrantLock`:** same semantics plus `tryLock(timeout)` (deadlock avoidance), `lockInterruptibly()`, fairness option, multiple `Condition`s. Must unlock in `finally`; protects the *critical section*, whereas a semaphore's permit may cross threads.
    - **`Semaphore`:** bounds concurrent access to N permits — connection throttling, rate shaping, not a mutual-exclusion lock per se.
    - **Failure:** using `AtomicInteger` for a multi-field invariant (only one field is atomic); holding one lock per counter where a single lock covers the real invariant.
    - **Trade-off:** atomics win under low contention but spin under high contention (`LongAdder` helps); fair locks reduce throughput; virtual threads pin on `synchronized` blocking in older JDKs (fixed in JDK 24).
    - **Takeaway:** match the primitive to the shape of the invariant — single value → atomic, compound invariant → lock, bounded resource → semaphore.

## Related

- [Concurrency Concepts](concepts.md)
- [Concurrency Internals](concepts.md)
- [Code Review](code-review.md)
- [Solutions](solutions.md)

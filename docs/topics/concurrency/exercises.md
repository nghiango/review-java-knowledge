# Concurrency Exercises

Hands-on katas covering the [concurrency concepts](concepts.md). Start from the requirements,
write a failing test, then reveal the reference. Implementations and tests live in the module;
this page includes them rather than maintaining Markdown copies.

## Concept coverage matrix

**Current status:** all **22 mapped substantive headings** have an exercise. **Covered** means
an exercise has explicit requirements, a reference solution, verification, and trade-offs for
that topic; it does not mean every interleaving, hardware instruction, or liveness property has
been proved. **Partial** means only incidental treatment; **Missing** means no matching exercise.
Structural headings inherit their topic's mapping.

Most tasks have executable assertions. Object-header/AQS internals, hardware effects, pinning,
and preview-API migration also require the stated reasoning/diagnostic deliverables; unit tests
cannot certify those claims. Java 21 preview APIs are discussed, not enabled in the baseline build.

??? note "Expand the concept-to-exercise matrix"

    | Concept subsection | Current status | Exercise / verification focus |
    |---|---|---|
    | [Processes vs Threads](concepts.md#1-processes-vs-threads) | Covered | [3](#exercise-3): child-process isolation versus shared thread state |
    | [Core Concurrency Hazards](concepts.md#2-core-concurrency-hazards) | Covered | [3](#exercise-3), [4](#exercise-4): publication and compound actions |
    | [JMM & Happens-Before](concepts.md#3-java-memory-model-jmm-happens-before) | Covered | [1](#exercise-1), [3](#exercise-3): release/acquire and publication proof |
    | [Synchronization & Lock-Free Primitives](concepts.md#4-synchronization-lock-free-primitives) | Covered | [1](#exercise-1), [2](#exercise-2), [5](#exercise-5), [10](#exercise-10): locks, CAS/ABA, optimistic reads, adders |
    | [Deadlock, Livelock & Starvation](concepts.md#5-deadlock-livelock-starvation) | Covered | [5](#exercise-5): ordering, bounded attempts, fairness limits |
    | [Deadlock — problem and fix](concepts.md#deadlock-problem-and-fix) | Covered | [5](#exercise-5): opposite-direction transfers |
    | [Livelock — problem and fix](concepts.md#livelock-problem-and-fix) | Covered | [5](#exercise-5): explain retry symmetry and terminate failed acquisition |
    | [Starvation — problem and fix](concepts.md#starvation-problem-and-fix) | Covered | [5](#exercise-5): fairness policy versus scheduling guarantees |
    | [Coordination Utilities](concepts.md#6-coordination-utilities) | Covered | [6](#exercise-6), [9](#exercise-9): latch, barrier, phaser, exchanger, semaphore |
    | [Thread Pools & Executors](concepts.md#7-thread-pools-executors) | Covered | [7](#exercise-7): bounded admission and shutdown |
    | [Rejection Policies](concepts.md#rejection-policies) | Covered | [7](#exercise-7): saturation experiment and four-policy decision |
    | [BlockingQueue flavors](concepts.md#blockingqueue-flavors-the-queue-choice-changes-pool-semantics) | Covered | [7](#exercise-7): capacity, handoff, priority, delayed work |
    | [Asynchronous Pipelines](concepts.md#8-asynchronous-pipelines-with-completablefuture) | Covered | [8](#exercise-8): dependent versus independent composition |
    | [Error handling](concepts.md#error-handling-required-by-curriculum-frequently-forgotten) | Covered | [8](#exercise-8): recovery, observation, deadlines, cancellation limits |
    | [Virtual Threads & Structured Concurrency](concepts.md#9-virtual-threads-structured-concurrency-java-21) | Covered | [9](#exercise-9): stable-API lifecycle tests plus preview migration/design |
    | [Bounded vs Unbounded Concurrency](concepts.md#10-bounded-vs-unbounded-concurrency-senior-view) | Covered | [7](#exercise-7), [9](#exercise-9): admission versus downstream permits |
    | [Intrinsic Monitors & Object Headers](concepts.md#1-intrinsic-monitors-object-headers) | Covered | [5](#exercise-5): monitor contract test and implementation-boundary explanation |
    | [AQS Architecture](concepts.md#2-abstractqueuedsynchronizer-aqs-architecture) | Covered | [5](#exercise-5), [6](#exercise-6): condition queues, shared/exclusive state, cancellation |
    | [Lock-Free CAS & Hardware Primitives](concepts.md#3-lock-free-cas-hardware-primitives) | Covered | [2](#exercise-2), [5](#exercise-5), [10](#exercise-10): atomic state, ABA, hardware measurement design |
    | [ConcurrentHashMap Internals](concepts.md#4-concurrenthashmap-internals) | Covered | [10](#exercise-10): per-key updates and snapshot limits |
    | [ForkJoinPool & Work-Stealing](concepts.md#5-forkjoinpool-work-stealing) | Covered | [11](#exercise-11): bounded recursive decomposition |
    | [VT Scheduler & Continuations](concepts.md#6-java-21-virtual-thread-scheduler-continuation-mechanism) | Covered | [9](#exercise-9): virtual-thread assertions and pinning diagnosis |

## Exercise 1: Build a bounded SPSC ring buffer { #exercise-1 }

Move ordered telemetry from exactly one producer to exactly one consumer without a blocking lock.

### Requirements

- Positive power-of-two capacity; reject invalid capacities and null payloads.
- `offer` returns false when full; `poll` returns null when empty. Preserve FIFO order through reuse.
- Publish payloads before advancing the producer sequence; clear consumed references before
  publishing the consumer sequence. Explain both happens-before edges.
- Keep each operation bounded: no spin/retry loop inside `offer` or `poll`. Do not generalize to MPMC.
- Test empty/full transitions, repeated array wrap, and concurrent ordered delivery with a deadline.

??? question "Reveal solution"

    ```java
    --8<-- "modules/03-concurrency/src/main/java/lab/concurrency/practice/SpscRingBuffer.java"
    ```

    **Why it works:** Only the producer writes tail and only the consumer writes head. The
    `lazySet` release followed by the opposite thread's atomic `get` publishes the slot write/clear.
    CAS is unnecessary under the SPSC ownership contract; this is not a multi-producer CAS queue.
    Equality checks emptiness without signed sequence ordering, while bounded sequence subtraction
    checks fullness across long-counter wrap. Array wrap is tested; a full 64-bit sequence cycle
    is not executed. The number of outstanding elements must stay within capacity.

    **Failure / fix:** Without validation, non-power-of-two capacities corrupt masking. Null
    entries make empty indistinguishable from data. Multiple producers can overwrite the same slot;
    use a proven MPMC queue rather than adding an isolated CAS to this protocol.

    **Verification:** `SpscRingBufferTest` validates boundaries and 20,000 ordered handoffs. Its
    stress test is evidence, not a formal JMM proof; removing synchronization need not fail on every run.

    ```java
    --8<-- "modules/03-concurrency/src/test/java/lab/concurrency/practice/SpscRingBufferTest.java"
    ```

    **Trade-off:** Compact ownership protocol versus a restrictive topology. Adjacent atomic
    sequences may still false-share; benchmark before claiming high performance or adding padding.
    Prefer standard bounded queues when blocking, multiple producers, or lifecycle support is needed.

    **Interview follow-up:** Why must the consumer publish the cleared slot before the producer reuses it?

## Exercise 2: Implement an atomic token bucket { #exercise-2 }

Enforce a process-local API budget under concurrent requests and fractional refill intervals.

### Requirements

- Capacity and refill rate are positive integers; reject zero/negative acquisition requests.
- Oversized requests return false. Start full, never exceed capacity, and never grant more credits
  than the initial capacity plus elapsed refill allows.
- Inject a monotonic nanosecond clock. Preserve fractional token credits; never sleep in tests.
- Commit the token balance and refill timestamp as **one atomic state transition**.
- Handle long idle periods without multiplying into long overflow; test nanoTime signed wrap.

??? question "Reveal solution"

    ```java
    --8<-- "modules/03-concurrency/src/main/java/lab/concurrency/practice/TokenBucketRateLimiter.java"
    ```

    **Why it works:** One token equals one billion integer credits. Elapsed nanoseconds times
    tokens/second yields credits, preserving fractions. A single immutable State is replaced by CAS,
    so another thread cannot observe a new timestamp with an old balance. On CAS failure the entire
    calculation is retried with fresh state/time. Before multiplication, compare elapsed time with
    the time needed to fill the remaining capacity; saturate instead of overflowing. Positive int
    capacity/rate keep the credit bound and ceiling-division numerator within long range.

    **Failure / fix:** Two independent atomics for timestamp and balance do not form a transaction.
    Advancing time separately can temporarily lose a refill, misorder state, or discard fractional
    credit. State CAS gives one linearization point for refill and debit, including rejected requests.
    Elapsed subtraction supports nanoTime wrap for intervals below 2^63 nanoseconds; this assumes a
    monotonic source and is not designed for centuries between observations or wall-clock timestamps.

    ```java
    --8<-- "modules/03-concurrency/src/test/java/lab/concurrency/practice/TokenBucketRateLimiterTest.java"
    ```

    **Verification:** Fake-clock fraction/cap/overflow/wrap cases and 32 contenders for one refilled
    token. CAS retries are lock-free-style system progress, not bounded per-caller latency or fairness.
    The whole method also depends on the clock supplier and JVM allocation/GC behavior.

    **Trade-off:** CAS contention and a small immutable allocation per attempt versus a simpler
    synchronized implementation. This limits rate, not in-flight concurrency; multiple replicas
    each have their own budget unless coordinated externally.

    **Interview follow-up:** Why is a semaphore not a replacement for this rate limiter?

## Exercise 3: Prove isolation and safe publication { #exercise-3 }

Build a configuration-reload probe that distinguishes OS-process isolation from shared-memory
thread communication.

### Requirements

- Launch a short-lived Java child process with a bounded wait and guaranteed cleanup. Mutating
  the parent's static value must not change the child's independently initialized value.
- Publish an immutable configuration snapshot through a volatile reference. A reader must see a
  complete version, not a field-by-field partially updated configuration.
- Write down the program-order → volatile-write → volatile-read chain. Contrast start/join,
  Future.get, and monitor-release/acquire edges; do not use a timing delay as publication.

??? question "Reveal solution"

    ```java
    --8<-- "modules/03-concurrency/src/test/java/lab/concurrency/practice/PublicationExerciseTest.java"
    ```

    **Why it works:** The child JVM has independent static state. Threads in the parent share
    memory, so the immutable map is constructed first and then published by a volatile write.
    The reader takes one local snapshot instead of rereading potentially different versions.
    Future.get propagates worker failures to the test; it is not the publication edge from the
    parent's later write to that already-submitted reader.

    **Verification / limit:** Assertions check complete values and isolation; they cannot prove
    all possible JIT/CPU reorderings are absent. The correctness argument comes from the JMM.
    A subprocess may inherit environment, handles, and explicitly passed data—address-space
    isolation does not imply that every external resource is isolated.

    **Trade-off:** Copy-on-reload snapshots are easy to reason about but can allocate large maps.
    Shared mutable maps require a different consistency contract.

    **Interview follow-up:** Why does making the reference volatile not make later mutations safe?

## Exercise 4: Repair stock and metric compound actions { #exercise-4 }

Review a flash-sale service where a volatile stock count oversells and a hit counter loses increments.

### Requirements

- Preserve `stock >= 0` and grant no more successful reservations than available units.
- Make check-and-decrement atomic, not merely visible. Explain why volatile `count++` still races.
- For metrics, distinguish an exact atomic counter from a striped accumulator with a non-atomic
  concurrent sum. Check exact totals only after all writers finish.
- Reuse the existing broken targets and correct implementations rather than duplicating them.

??? question "Reveal solution"

    Use [atomic inventory reservation](solutions.md#atomic-inventory-reservation) and
    [counter/metrics fixes](solutions.md#lock-free-hit-counter-and-metrics).

    ```java
    --8<-- "modules/03-concurrency/src/main/java/lab/concurrency/volatilecompound/ItemStock.java"
    ```

    ```java
    --8<-- "modules/03-concurrency/src/test/java/lab/concurrency/volatilecompound/InventoryReservationServiceTest.java"
    ```

    **Why it works:** A successful CAS commits a reservation only against the observed quantity;
    failed attempts recalculate. The existing metrics test waits for all writers before asserting
    exact totals. See also [Exercise 10](#exercise-10) for per-key counters and hardware effects.

    **Trade-off:** A hot single item can burn CPU in CAS retries. LongAdder is suitable for metrics,
    not an admission decision that requires a linearizable balance. These in-process invariants
    are not distributed inventory guarantees across replicas.

    **Interview follow-up:** Which operations need one shared linearization point?

## Exercise 5: Design locks for safety and progress { #exercise-5 }

Coordinate account transfers and a single-slot notification without assuming fair scheduling.

### Requirements

- Use the existing transfer service's global account ordering; stress opposite-direction transfers
  and verify total balance. Never call a slow dependency while holding both locks.
- Implement a monitor predicate loop and a ReentrantLock/Condition equivalent, both with deadlines.
  Show that waiting releases the associated lock and return requires reacquisition.
- Demonstrate read-lock downgrading and StampedLock validation/fallback after an intervening write.
- Reproduce an ABA history with a stamped reference and reject a stale CAS despite reference reuse.
- Explain deadlock versus livelock versus starvation. Terminate failed acquisition instead of retrying
  in symmetric infinite loops. Propose bounded jitter or a coordinator where retries are necessary.
- Explain which parts are API guarantees versus HotSpot object-header/AQS implementation details.

??? question "Reveal solution"

    [Canonical transfer implementation and trade-offs](solutions.md#deadlock-free-account-transfer)
    breaks circular wait; its existing test exercises opposing transfers without deliberately
    creating a permanently deadlocked thread.

    ```java
    --8<-- "modules/03-concurrency/src/test/java/lab/concurrency/practice/SynchronizationExerciseTest.java"
    ```

    **Why it works:** Predicates and payloads share one lock, and every wait rechecks the predicate.
    `signalAll`/`notifyAll` is not permission to proceed without rechecking. A timed acquisition
    returns failure under forced contention and releases locks on every path. A read lock can be
    acquired before releasing a write lock; upgrading a read lock by blocking for a write lock
    is a different, potentially deadlocking operation. Optimistic reads must validate copied fields
    and retry under a real read lock if invalid. Stamps detect this ABA history, not infinite
    version wraparound.

    **Internals deliverable:** Explain monitor entry/exit and wait-set versus entry contention;
    describe AQS state, exclusive/shared acquisition, waiter parking, and a Condition's transfer
    back to the synchronization queue. Do not infer exact Mark Word bits from these assertions.
    Layout, lock inflation, and generated instructions vary with VM/version/options. `LockSupport.park`
    can return spuriously, so library synchronizers also recheck conditions.

    **Liveness deliverable:** Fair ReentrantLock reduces barging under its fairness contract;
    untimed tryLock can still barge, and OS scheduling is not guaranteed. A timed rejection is an
    acceptable bounded outcome, not proof that every waiter eventually succeeds. Random jitter
    reduces synchronized retries but is not a proof of starvation freedom. Tests establish tested
    outcomes plus a lock-ordering argument, not universal deadlock absence for arbitrary callbacks.

    **Trade-off:** Fairness/timeouts improve control at throughput and retry-policy cost. For
    multi-object invariants, simple ordered locks can be safer than a custom lock-free protocol.

    **Interview follow-up:** Why is notify outside the monitor illegal, while Semaphore.release has no owner?

## Exercise 6: Choose the right rendezvous primitive { #exercise-6 }

Build a batch-start gate, a two-round simulation, a dynamic worker phase, and a buffer handoff.

### Requirements

- CountDownLatch publishes a completed worker result and is one-shot.
- CyclicBarrier runs an action once per completed round; reuse it for two rounds.
- Phaser registers/deregisters a worker and advances without waiting for departed parties.
- Exchanger swaps full/empty ownership between exactly two participants.
- Force missing-party outcomes with bounded/zero-timeout waits. Distinguish a broken barrier,
  phaser termination, a latch timeout, and an unmatched exchange.
- For resource slots rather than rendezvous, use the semaphore protocol in [Exercise 9](#exercise-9).

??? question "Reveal solution"

    ```java
    --8<-- "modules/03-concurrency/src/test/java/lab/concurrency/practice/CoordinationExerciseTest.java"
    ```

    **Why it works:** Each primitive expresses a different predicate: events completed, parties
    arrived, phase advanced, or partner present. Phaser deregistration is part of lifecycle, not
    just an optimization. All blocking calls have budgets and all owned executors are terminated.

    **Failure / fix:** A worker exception alone does not magically break a barrier if no party
    interrupts/times out/resets it. Ensure failure paths release/deregister or explicitly terminate
    the group. Do not call arriveAndAwaitAdvance when a cancellable, deadline-aware wait is needed;
    separate arrive from awaitAdvanceInterruptibly.

    **Trade-off:** Library synchronizers avoid bespoke wait/notify protocols but still require
    explicit participant ownership and recovery rules. Resetting a live barrier without coordinating
    its users can mix generations of work.

    **Interview follow-up:** Which primitive supports dynamic parties, and which bounds scarce capacity?

## Exercise 7: Make overload and queue semantics explicit { #exercise-7 }

Configure a small executor for background reports and demonstrate what happens at saturation.

### Requirements

- Hold one running task behind a latch, fill one queue slot, and observe AbortPolicy rejection.
  Repeat with CallerRunsPolicy and assert the submitting thread executes the rejected work.
- Contrast DiscardPolicy and DiscardOldestPolicy: define how dropped work is reported and how a
  caller avoids waiting forever on a Future for a task that never runs. Do not silently drop reports.
- Compare unbounded LinkedBlockingQueue, bounded ArrayBlockingQueue, zero-capacity SynchronousQueue,
  PriorityBlockingQueue ordering, and scheduled delayed work. Cancel a delayed task and remove it.
- Own shutdown and verify termination. Record active count, queue depth, rejection count, and wait
  latency; explain how each changes before a resource is exhausted.
- Estimate steady-state in-flight work with arrival rate × service time. Compare core-bounded CPU
  work with blocking I/O, then account for downstream limits rather than blindly enlarging a pool.

??? question "Reveal solution"

    ```java
    --8<-- "modules/03-concurrency/src/test/java/lab/concurrency/practice/ExecutionPolicyExerciseTest.java"
    ```

    The same tested reference harness supports Exercises 8, 9, and 11; focus here on the executor
    and queue tests. The existing [bounded job processor](solutions.md#bounded-executor-job-processor)
    demonstrates the application's executor ownership and draining policy.

    **Why it works:** Workers first grow to core size, then queue, then grow toward max when the
    queue cannot accept more, then reject. An unbounded queue normally prevents growth past core.
    A SynchronousQueue stores no work; priority orders waiting tasks without bounding memory.
    A delayed task is not a capacity bound merely because it will run later.

    **Failure / fix:** Discarding work is inappropriate without an explicit loss contract. In a
    Future-based API, discarded tasks need an explicit failed/cancelled completion policy.
    CallerRuns slows callers only while the executor accepts work; after shutdown its standard
    handler discards, so do not use it as a universal reliable-submission guarantee. It can also
    block an event loop or execute while the caller holds a lock. Choose rejection with a clear
    upstream response when running inline would violate the caller's latency or safety contract.

    **Verification / trade-off:** Tests force Abort/CallerRuns saturation and queue contracts;
    discard-policy behavior and production metrics are design deliverables, not benchmark results.
    Bound admission and deadlines as well as worker count; queue capacity trades bursts against
    memory and tail latency.

    **Interview follow-up:** Why can a pool with maxPoolSize 100 still run only two tasks at once?

## Exercise 8: Compose and fail asynchronous work deliberately { #exercise-8 }

Assemble a customer dashboard from independent price/history calls without blocking a pool worker
on a sibling queued to the same pool.

### Requirements

- Use thenCompose for dependent stages and thenCombine/allOf for independent results.
- Show exceptionally recovery, handle branching, and whenComplete observation without swallowing
  the original failure. Inspect wrapped causes, not only exception messages.
- Give every external call a client-level timeout and the overall operation a budget. Explain why
  a future timing out does not guarantee underlying I/O has stopped.
- Use a dedicated, bounded I/O executor. Do not put blocking I/O into the common ForkJoinPool.
- Choose domain-valid partial failure behavior; a missing price is not necessarily a valid zero price.

??? question "Reveal solution"

    Use the composition/failure test in the [reference harness above](#exercise-7) and the existing
    dashboard implementation as a service-level example:

    ```java
    --8<-- "modules/03-concurrency/src/main/java/lab/concurrency/asyncpipeline/AsyncCustomerDashboardService.java"
    ```

    ```java
    --8<-- "modules/03-concurrency/src/test/java/lab/concurrency/asyncpipeline/AsyncCustomerDashboardServiceTest.java"
    ```

    **Why it works:** Dependent work is flattened rather than nested; independent prerequisites
    complete before assembly. Recovery is explicit. whenComplete normally preserves the original
    outcome, but an observer that throws can make its dependent stage fail; it is not a recovery API.

    **Limits / trade-off:** The existing lab service uses sentinel zero fallbacks and future-level
    timeouts, not a real network client with transport cancellation. Its tests cover aggregation
    and failure fallback, not actual socket timeout enforcement. Before adapting it to checkout,
    replace ambiguous sentinels with typed unavailable results, enforce client-level timeouts, bound
    fan-out/admission, and decide whether failures cancel siblings. CompletableFuture.cancel(true)
    does not promise to interrupt its supplier. The lifecycle test in Exercise 9 uses executor
    Future.cancel(true) and cooperative interruption instead.

    **Interview follow-up:** Why can allOf finish exceptionally without cancelling all child calls?

## Exercise 9: Bound virtual-thread work and own child lifetimes { #exercise-9 }

Fan out a finite batch to a scarce downstream resource; on failure or cancellation, release
permits, clean request context, and do not leave children running after the owner exits.

### Requirements

- Create one virtual thread per task, not a pool of reusable virtual threads. Assert isVirtual.
- Limit downstream calls with permits acquired with a timeout and released in finally, including
  a throwing call. Verify peak active work never exceeds the resource limit.
- Cancel an interruptible sibling after a dependent task fails; wait for owned workers to terminate.
- Verify a failed request clears ThreadLocal state before a reused platform worker's next request.
  Prefer explicit immutable context arguments where dynamic thread scoping is unnecessary.
- Provide a Java 21 pinning investigation plan and a structured-concurrency/ScopedValue migration
  sketch. Keep preview APIs out of this baseline's normal compilation.

??? question "Reveal solution"

    The virtual-thread, permit-failure, owned-task cancellation, and reused-context tests in the
    [reference harness](#exercise-7) are executable Java 21 solutions using stable APIs.

    **Why it works:** A semaphore limits active scarce-resource users; a finite input batch bounds
    this harness's total tasks. Interruption is a cooperative signal, so the sibling blocks in an
    interruptible wait, restores its flag when caught, and exits. The owner cancels in finally and
    checks termination. A Future becoming cancelled is not evidence the body has already stopped.
    ThreadLocal removal must occur on the worker that owns the value.

    **Pinning deliverable:** On Java 21, explain why blocking while holding an intrinsic monitor
    can pin a carrier. Use `-Djdk.tracePinnedThreads=full` or JFR's `jdk.VirtualThreadPinned` in a
    bounded local experiment; collect `jcmd <pid> Thread.dump_to_file -format=json vt.txt` when
    needed. Prefer moving I/O outside the critical section; consider ReentrantLock only if the lock
    must span the call. Record JDK/OS/load/CPU limits. JDK 24+ changes monitor pinning, so do not
    transfer a result between versions. Unit tests assert virtual execution and lifecycle, not
    carrier migration, continuation layout, or a measured pinning speedup.

    **Preview migration deliverable:** In Java 21, describe a ShutdownOnFailure scope with two
    forks, a deadline-aware join, failure propagation, and close that waits for owned subtasks.
    On sibling failure/timeout, request shutdown and ensure child operations honor cancellation.
    Bind an immutable request context through ScopedValue.where for the dynamic extent and explain
    structured child inheritance. Both APIs are preview in Java 21: the stable tests model ownership
    obligations; they do **not** execute StructuredTaskScope or ScopedValue or claim those API
    contracts were tested. A preview-enabled variant requires a separately approved build/track.

    **Spring integration deliverable:** Explain what `spring.threads.virtual.enabled=true` changes
    in Boot's supported request/task-execution infrastructure and which custom executors remain
    application-owned. The property is not a downstream-capacity limit; no Boot integration is
    executed by this Java-only module's tests.

    **Trade-off:** Permits bound active calls but not the number of waiting virtual threads or
    retained requests. Add finite admission/queueing and an end-to-end deadline for an unbounded
    incoming stream. Virtual threads improve blocking scalability, not CPU parallelism. Production
    dependencies that ignore interrupts still need their own deadlines and bounded cleanup strategy.

    **Interview follow-up:** If 100,000 virtual threads wait for 20 DB permits, what remains unbounded?

## Exercise 10: Count per-key metrics without inventing hardware guarantees { #exercise-10 }

Implement per-tenant hit metrics under concurrent updates, then design an honest contention experiment.

### Requirements

- Use ConcurrentHashMap atomic per-key initialization and thread-safe counters. Keep mapping
  functions short and non-blocking; do not assume multiple map operations form one transaction.
- Check exact totals after writers finish. Explain why a concurrent LongAdder sum or multi-key
  snapshot is not linearizable, and what concurrent clear/removal would do to accounting.
- Explain empty-bin CAS, contended-bin coordination, resizing help, and read/write behavior as
  implementation details rather than a guarantee that every map update is lock-free.
- Design a warmed contention benchmark for one hot counter versus striped counters; separate
  false sharing from logical contention and measure throughput/CPU rather than asserting speedups.

??? question "Reveal solution"

    ```java
    --8<-- "modules/03-concurrency/src/main/java/lab/concurrency/lostupdate/StripedMetricsAccumulator.java"
    ```

    ```java
    --8<-- "modules/03-concurrency/src/test/java/lab/concurrency/lostupdate/UserVisitMetricsServiceTest.java"
    ```

    **Why it works:** computeIfAbsent installs a counter for a key; LongAdder coordinates updates
    inside that counter. The existing service test waits for writers before comparing final totals.
    No concurrent clear/removal is allowed in an exact-accounting interval: a writer can otherwise
    increment a detached counter. Use epochs, lifecycle exclusion, or a stronger ledger contract
    if resets must race with recording.

    **Hardware deliverable:** CAS semantics are portable; generated instructions are not necessarily
    x86 CMPXCHG (this lab can run on ARM). JMM ordering is not a promise to flush all caches to RAM.
    False sharing occurs when independent writes compete for cache-line ownership; cache-line sizes,
    field layout, and padding vary. Avoid internal Contended annotations or module-export changes in
    this exercise. Propose controlled padding/layout alternatives, warm-up, multiple forks, and
    representative thread counts; no nanosecond unit-test performance threshold is meaningful here.

    **Trade-off:** Stripes trade memory and aggregation cost for lower logical contention. They
    are not a replacement for exact admission decisions such as Exercise 2's token debit.

    **Interview follow-up:** Does atomic computeIfAbsent make a mutable ArrayList value thread-safe?

## Exercise 11: Partition CPU work with ForkJoinPool { #exercise-11 }

Compute a range total with recursive decomposition, keeping work-stealing workers free of blocking I/O.

### Requirements

- Use a dedicated pool with fixed parallelism, a leaf threshold, and disjoint ranges.
- Fork one branch, compute the other locally, and join once. Match the sequential result exactly.
- Bound the test's get/shutdown waits. Explain why a bounded get is not forced cancellation of
  arbitrary CPU code and why production tasks may need cooperative cancellation checkpoints.
- Explain local LIFO work and opposite-end stealing, why too-small tasks create overhead, and
  why the virtual-thread scheduler's ForkJoinPool is not the same workload policy as this CPU pool.

??? question "Reveal solution"

    The RangeSum task and its test in the [reference harness](#exercise-7) compute 1 through
    10,000 as 50,005,000 using a dedicated two-worker pool. No file/network call runs in compute.

    **Why it works:** Disjoint integer ranges preserve ownership; each parent combines completed
    child results. This correctness assertion does not require that a steal actually occurs during
    any one run. Pool parallelism bounds workers, not a universal service-wide admission limit.

    **Trade-off:** A sequential loop can beat recursive tasks for small inputs. Threshold tuning
    needs measurement; queued task count and steal count are diagnostics, not a speedup guarantee.
    Use a dedicated I/O design or carefully justified managed blocking when work can block.

    **Interview follow-up:** Why can submitting blocking subtasks and waiting on them starve a pool?

## Run and review

```bash
./gradlew :modules:03-concurrency:test
./gradlew :modules:03-concurrency:compileExamples :modules:03-concurrency:compileBrokenExamples
```

New exercise tests are under `lab.concurrency.practice`. All code shown above is compiled source.
The tests use deadlines, gates, fake time, and bounded cleanup rather than Thread.sleep.
Review the invariant, failure path, and trade-off before declaring an exercise solved.

## Related

- [Concepts](concepts.md)
- [Interview questions](questions.md)
- [Code review](code-review.md)
- [Solutions](solutions.md)
- [Tests](tests.md)
- [Production diagnostics](production.md)

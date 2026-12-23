# Concurrency Concepts

## 1. Processes vs Threads

- **Process**: An OS-managed isolated execution environment with its own address space, memory page tables, file descriptors, and security tokens. Inter-Process Communication (IPC) requires sockets, shared memory, or pipes.
- **Thread**: The smallest schedulable unit of CPU execution within a process. Multiple threads share the same process heap, method area, and open file descriptors, but each possesses a private program counter (PC) and call stack frame.

## 2. Core Concurrency Hazards

```mermaid
flowchart TD
    A["Concurrency Hazards"] --> B["Atomicity Violation"]
    A --> C["Visibility Failure"]
    A --> D["Instruction Reordering"]
    B --> E["Compound actions (count++, check-then-act) broken by context switch"]
    C --> F["Writes cached in CPU registers/L1 not flushed to main memory"]
    D --> G["Compiler/JIT/CPU reorders instructions breaking assumptions"]
```

- **Race Condition**: A flaw where the program outcome depends on the non-deterministic interleaving or timing of threads.
- **Data Race**: When two concurrent threads access the same memory location without synchronization, and at least one access is a write.
- **Atomicity**: An operation that completes in a single step relative to other threads—it cannot be observed in a partially completed state.

## 3. Java Memory Model (JMM) & Happens-Before

The JMM defines the rules governing how memory writes by one thread become visible to reads by other threads.

A **happens-before** relationship ($A \to_{hb} B$) guarantees that memory writes performed during action $A$ are visible to action $B$:

1. **Program Order Rule**: Within a single thread, each action happens-before any subsequent action in program order.
2. **Monitor Lock Rule**: An unlock on an intrinsic monitor or `Lock` happens-before every subsequent lock on that same monitor.
3. **Volatile Variable Rule**: A write to a `volatile` field happens-before every subsequent read of that same field.
4. **Thread Start Rule**: A call to `Thread.start()` happens-before any action in the started thread.
5. **Thread Join Rule**: All actions in a thread happen-before any other thread successfully returns from `join()` on that thread.
6. **Transitivity**: If $A \to_{hb} B$ and $B \to_{hb} C$, then $A \to_{hb} C$.

Each rule, demonstrated in `HappensBeforeDemo` — the shared instance fields (plain, except
`flag` which is `volatile`) are shown first since every edge below depends on them:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/HappensBeforeDemo.java:7:11"
```

**Rule 1 — Program order**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/HappensBeforeDemo.java:13:18"
```

**Rule 2 — Monitor lock**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/HappensBeforeDemo.java:20:34"
```

**Rule 3 — Volatile**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/HappensBeforeDemo.java:36:49"
```

The key subtlety in Rule 3: the *plain* write `x = 42` is visible too — it happens-before the
volatile write (program order), which happens-before the volatile read (volatile rule), which
happens-before the `x` read (program order). One volatile edge publishes everything written before it.

**Rule 4 — Thread start**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/HappensBeforeDemo.java:51:59"
```

**Rule 5 — Thread join**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/HappensBeforeDemo.java:61:71"
```

**Rule 6 — Transitivity**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/HappensBeforeDemo.java:73:94"
```

Here three edges compose across three threads: `x = 1` $\to_{hb}$ unlock $\to_{hb}$ t2's lock
$\to_{hb}$ t2's `y` write $\to_{hb}$ `t2.join()` — so `main` is guaranteed to see **both** writes.

## 4. Synchronization & Lock-Free Primitives

| Primitive | Mechanism | Guarantees | Best Use Case |
|---|---|---|---|
| `volatile` | CPU memory barriers (`StoreLoad`, `LoadLoad`) | Visibility, ordering (no atomicity on compound actions) | Status/shutdown flags, double-checked locking singleton |
| `synchronized` | Intrinsic object monitor (`monitorenter`/`monitorexit`) | Mutual exclusion, visibility, ordering | Coarse-grained critical sections, simple blocks |
| `AtomicInteger` / CAS | Hardware atomic instructions (`CMPXCHG`) | Lock-free atomicity, visibility | Low/medium contention counters, single-variable state machines |
| `LongAdder` | Striped cell array across contending threads | High-throughput accumulation | High-contention metrics counters |
| `ReentrantLock` | AQS (AbstractQueuedSynchronizer) | Fair/unfair ordering, timed `tryLock`, multiple `Condition`s | Complex lock acquisition, timeouts, interruptible locking |
| `ReadWriteLock` | AQS shared/exclusive mode pair | Writers block all; readers share | Read-mostly structures where `synchronized` would serialize reads |
| `StampedLock` | Optimistic read validation + pessimistic read/write | High read throughput without mutual exclusion | Read-heavy spatial coordinates, caches |

**The ABA problem** — CAS alone cannot detect "changed away and back": between reading head `A`
and executing `compareAndSet(A, C)`, another thread may have popped `A`, pushed `B`, and re-pushed
`A`. The CAS succeeds on a corrupted structure. Fix: `AtomicStampedReference` (or
`AtomicMarkableReference`) pairs the reference with a version stamp compared atomically:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q26LockFreeStackAbaExample.java:18:31"
```

## 5. Deadlock, Livelock & Starvation

Three liveness failures with different signatures — do not conflate them in an interview:

| Condition | Symptom | Root cause | Fix |
|---|---|---|---|
| **Deadlock** | Threads frozen forever; CPU ~0% | Circular wait: T1 holds `A` wants `B`; T2 holds `B` wants `A` (needs all 4 Coffman conditions: mutual exclusion, hold-and-wait, no preemption, circular wait) | **Global lock ordering** (always acquire locks in a canonical order), `tryLock` with timeout + back-off, `jcmd Thread.print` detects cycles automatically |
| **Livelock** | Threads burn CPU, no progress | Threads keep reacting to each other (both back off and retry in lockstep) | Randomized jitter/back-off, deterministic retry ordering |
| **Starvation** | Some threads never run | Priority inversion, unfair lock queues, long-held locks, `synchronized` bias toward recent waiters | `new ReentrantLock(true)` fair mode, avoid `setPriority` reliance, keep critical sections short |

```mermaid
flowchart LR
    T1["Thread 1\nholds Lock A"] -->|"wants Lock B"| LB["Lock B\nheld by T2"]
    T2["Thread 2\nholds Lock B"] -->|"wants Lock A"| LA["Lock A\nheld by T1"]
    LB --> T2
    LA --> T1
```

Break **any one** Coffman condition and deadlock is impossible — global lock ordering eliminates
the circular wait, which is why it's the standard answer (see broken example
`lock-ordering-deadlock`).

### Deadlock — problem and fix

**Problem** — `transfer(A→B)` and `transfer(B→A)` acquire the same two monitors in opposite order,
and an external call is made while holding both (which lengthens the race window):

```java
--8<-- "modules/03-concurrency/broken-examples/lock-ordering-deadlock/AccountTransferService.java:15:25"
```

**Fix** — three combined techniques from `DeadlockFreeTransferService`: canonical lock ordering
(lower `accountId` first, so every thread takes locks in the same sequence), bounded `tryLock`
(a timeout converts a hang into a retryable failure), and the notification moved *outside* the
critical section:

```java
--8<-- "modules/03-concurrency/src/main/java/lab/concurrency/lockordering/DeadlockFreeTransferService.java:30:54"
```

```java
--8<-- "modules/03-concurrency/src/main/java/lab/concurrency/lockordering/DeadlockFreeTransferService.java:70:85"
```

### Livelock — problem and fix

**Problem** — workers that back off and retry at a *fixed* cadence stay synchronized: each
releases, sleeps the same duration, re-collides. Threads show `RUNNABLE` (unlike deadlock) and the
CPU burns without progress:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/LivenessFailuresDemo.java:18:33"
```

**Fix** — randomized jitter desynchronizes the retries:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/LivenessFailuresDemo.java:35:51"
```

### Starvation — problem and fix

**Problem** — a `synchronized` monitor has no FIFO guarantee: HotSpot "barging" favors recently
arrived contenders, so a long-waiting thread can lose to fresh arrivals indefinitely:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/LivenessFailuresDemo.java:54:59"
```

**Fix** — `new ReentrantLock(true)` queues waiters in arrival order; every waiter is guaranteed
acquisition (at the cost of some throughput):

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/LivenessFailuresDemo.java:62:71"
```

## 6. Coordination Utilities

The mental model that makes these click: **who waits, and for what?**

| Utility | Who waits? | For what? | Reusable? | Typical use |
|---|---|---|---|---|
| `CountDownLatch(n)` | One (or few) waiter threads | N *events* happening anywhere | No — one-shot | Wait for all services to report "ready"; starting gun |
| `CyclicBarrier(n)` | All N parties — for each other | Everyone reaching the same point | Yes — resets each round | Sync N workers at each iteration boundary |
| `Phaser` | Registered parties | Current phase completing | Yes — phases advance | Parties join/leave between rounds (tournaments, varying fan-out) |
| `Semaphore(n)` | Any thread wanting a permit | A free *slot* on a bounded resource | Yes | Cap concurrency vs a DB pool/API quota (see §10) |
| `Exchanger` | Exactly 2 threads | The partner arriving to swap | Yes | Double-buffered producer/consumer pipelines |

**`CountDownLatch` — asymmetric, one-shot.** The waiter doesn't care *which* threads count down:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/CoordinationDemo.java:15:28"
```

**`CyclicBarrier` — symmetric, resetting.** Each of N workers calls `await()`; the last arrival
releases everyone *and* resets the barrier for the next round. `BrokenBarrierException` is the
fail-fast: one party dying releases all waiters instead of deadlocking them:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/CoordinationDemo.java:30:49"
```

**`Phaser` — the general form.** A barrier whose party count can grow/shrink and that tracks
numbered phases; `CountDownLatch` ≈ phaser with N arriving once, `CyclicBarrier` ≈ phaser with
fixed parties. Reach for it only when participants vary across phases:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/CoordinationDemo.java:51:63"
```

**`Semaphore` — not a barrier at all.** Threads don't rendezvous; they wait for a *resource slot*.
This is the standard answer to "how do I bound concurrency without a fixed thread pool":

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/CoordinationDemo.java:65:77"
```

**`Exchanger` — the niche two-party swap.** Rare, but it's the clean answer for double-buffered
pipelines: producer and consumer exchange full/empty buffers at a rendezvous:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/CoordinationDemo.java:79:89"
```

The classic mistake is reaching for `synchronized`/`wait`/`notify` to rebuild these — never do
that in interviews or production; `wait`/`notify` exists for conditions tied to a monitor's state,
not for counting, rendezvous, or permits.

## 7. Thread Pools & Executors

`ThreadPoolExecutor` orchestrates worker threads and incoming tasks:

```mermaid
flowchart LR
    Task["Incoming Task"] --> Core{"Active < corePoolSize?"}
    Core -- Yes --> CreateWorker["Create Core Worker"]
    Core -- No --> Queue{"Queue Full?"}
    Queue -- No --> Enqueue["Add to BlockingQueue"]
    Queue -- Yes --> Max{"Active < maxPoolSize?"}
    Max -- Yes --> CreateMax["Create Non-Core Worker"]
    Max -- No --> Reject["RejectedExecutionHandler"]
```

### Rejection Policies:
1. `AbortPolicy`: Throws `RejectedExecutionException` (default).
2. `CallerRunsPolicy`: Executes task directly on the submitting caller thread (natural backpressure).
3. `DiscardPolicy`: Silently drops the task.
4. `DiscardOldestPolicy`: Drops the oldest unhandled task at the head of the queue.

### BlockingQueue flavors — the queue choice changes pool semantics:

| Queue | Semantics | Gotcha |
|---|---|---|
| `LinkedBlockingQueue` (unbounded default) | Tasks never rejected after core fills — `maxPoolSize` becomes dead code | Hidden unboundedness (see §10) |
| `ArrayBlockingQueue(n)` | Fixed capacity, single lock | Bounded → rejection policy actually engages |
| `SynchronousQueue` | Zero capacity: direct handoff producer→consumer | Pool rejects immediately once all workers busy (`newCachedThreadPool` uses this on purpose) |
| `PriorityBlockingQueue` | Tasks ordered by `Comparator`/priority | Unbounded; a flood of low-priority work can starve... nothing — it reorders, doesn't bound |
| `DelayedWorkQueue` | For `ScheduledThreadPoolExecutor`; head = next due task | Internal to scheduled executors |

Each flavor, from `BlockingQueueDemo`:

**Unbounded `LinkedBlockingQueue`** — `maxPoolSize` never engages:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/BlockingQueueDemo.java:18:24"
```

**Bounded `ArrayBlockingQueue`** — queue fills, workers max out, rejection policy fires:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/BlockingQueueDemo.java:26:33"
```

**`SynchronousQueue`** — zero-capacity direct handoff; `offer()` fails without a waiting consumer:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/BlockingQueueDemo.java:35:53"
```

**`PriorityBlockingQueue`** — drains by priority, not FIFO:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/BlockingQueueDemo.java:55:74"
```

**`DelayedWorkQueue`** — time-ordered heap behind `ScheduledThreadPoolExecutor`:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/BlockingQueueDemo.java:76:82"
```

## 8. Asynchronous Pipelines with CompletableFuture

`CompletableFuture<T>` provides non-blocking promise-based composition:

- `thenApply`: Transforms value synchronously when previous stage finishes ($T \to U$).
- `thenCompose`: Asynchronously chains a dependent future ($T \to CompletableFuture<U>$).
- `thenCombine`: Joins two independent futures concurrently ($T, U \to V$).
- `allOf`: Non-blocking completion stage when an array of futures finish.
- `orTimeout` / `completeOnTimeout`: Explicit deadlines on asynchronous tasks.

### Error handling (required by curriculum, frequently forgotten):

- `exceptionally(fn)`: recovery stage — runs only on failure, produces a fallback value.
- `handle((result, ex) -> ...)`: runs on success *and* failure; the unified hook.
- `whenComplete((result, ex) -> ...)`: like `handle` but for side effects — cannot alter the outcome.
- **Pitfalls:** exceptions inside `thenApply` are silently captured into the future — a `join()`/`get()` far away surfaces `CompletionException`/`ExecutionException` with a wrapped cause; `join()` inside a `thenCombine` chain or a loop serializes the pipeline (see broken example `completable-future-unhandled-join`); **blocking in the common `ForkJoinPool`** starves `parallelStream` and other library code sharing it — always pass an explicit executor for blocking stages (`thenApplyAsync(fn, executor)`).

## 9. Virtual Threads & Structured Concurrency (Java 21+)

- **Platform Thread**: 1:1 mapped to an OS thread. Heavy memory footprint (~1MB stack), high context switch cost.
- **Virtual Thread**: $M:N$ lightweight user-mode thread managed by the JVM runtime. Negligible memory footprint (hundreds of bytes), scheduled onto a small pool of carrier platform threads (`ForkJoinPool`, default size = available processors, tunable via `-Djdk.virtualThreadScheduler.parallelism`).
- **Creation**: `Thread.ofVirtual().start(task)` / `Thread.startVirtualThread(task)`, or `Executors.newVirtualThreadPerTaskExecutor()` — spawn one VT per task; **never pool virtual threads** (they are disposable, unlike carriers).
- **Bounding concurrency**: since VTs aren't pooled, cap parallelism against a downstream resource (DB pool, external API) with a `Semaphore` held around the call — not with a fixed-size executor, which would defeat the point.
- **Semantics**: a virtual thread *is* a `Thread` — same `ThreadLocal`, interruption, and `Thread.currentThread()` semantics. It is always a daemon (cannot be non-daemon) and always has `NORM_PRIORITY` (setPriority is ignored).
- **Carrier Pinning**: Occurs when a virtual thread performs blocking I/O while inside a `synchronized` block or native/JNI call — HotSpot cannot unmount the continuation, so the platform carrier is held. In Java 21, `synchronized` pins; replace with `ReentrantLock` for blocking VT paths. **JDK 24 (JEP 491) removes synchronized pinning** — see the `java25-boot4` track for the delta.

Setup (`CarrierPinningDemo`):

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/CarrierPinningDemo.java:11:17"
```

**Problem** — blocking inside `synchronized`:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/CarrierPinningDemo.java:19:27"
```

**Fix 1** — narrow the critical section (preferred):

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/CarrierPinningDemo.java:29:36"
```

**Fix 2** — `ReentrantLock` when the lock must span blocking work:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/CarrierPinningDemo.java:38:48"
```

The harness runs every call inside a virtual thread (one VT per task — this is where pinning
actually bites; a platform thread blocking in `synchronized` is just a normal blocking call):

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/CarrierPinningDemo.java:50:69"
```

Measured on 80 virtual threads: pinned ≈ 4230 ms vs unpinned ≈ 57 ms. Detect real pinning with
`-Djdk.tracePinnedThreads=full` or the JFR `jdk.VirtualThreadPinned` event.

- **ScopedValue vs ThreadLocal**: `ThreadLocal` is mutable, inheritable (`InheritableThreadLocal` copies into every child — expensive at VT scale), and must be `remove()`d. **`ScopedValue`** (JEP 446/487; finalized in JDK 25, preview in 21) is bound for a scope's dynamic extent: `ScopedValue.where(CTX, value).run(task)` — immutable inside the scope, automatically unbound on exit, safely shareable to child threads spawned in the same structured scope. Prefer it for request context (correlation IDs, principals) in VT code:

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/questions/Q20ScopedValueStructuredConcurrencyExample.java:9:22"
```

- **StructuredTaskScope**: treats a set of forked subtasks as one unit of work — `try (var scope = StructuredTaskScope.open())` (`ShutdownOnFailure` in the 21-era API): `scope.fork(callable)` for each subtask, `scope.join()` waits; on failure, siblings are cancelled automatically. Replaces ad-hoc `CompletableFuture.allOf` + manual cancellation bookkeeping: lifetimes are lexically bounded, thread dumps show the parent/child structure.
- **Spring Boot integration**: `spring.threads.virtual.enabled=true` makes embedded Tomcat use a VT per request and switches `@Async`/`@Scheduled` infrastructure — the zero-code-change path to VT scalability; pinning analysis still applies (see the questions page for pinning scenarios).
- **When VTs help / don't**: ideal for blocking I/O-bound concurrency (one request per thread at 10k+ connections). They give **no benefit for CPU-bound work** — CPU throughput is still bounded by core count; VTs there only add scheduling overhead.
- **Diagnosis**: `jcmd <pid> Thread.dump_to_file -format=json vt.txt` captures VT stacks; JFR events `jdk.VirtualThreadPinned` / `jdk.VirtualThreadSubmitFailed` surface pinning and scheduling failures.

## 10. Bounded vs Unbounded Concurrency — Senior View

"How many threads can this create?" is a capacity-planning question, and the answer differs
fundamentally between the executors:

| Executor / primitive | Concurrency bound | Failure mode under overload |
|---|---|---|
| `newFixedThreadPool(n)` | `n` workers, **unbounded** `LinkedBlockingQueue` | Tasks pile in heap → OOM / unbounded latency, no backpressure signal |
| `newCachedThreadPool()` | **Unbounded** threads, direct handoff (`SynchronousQueue`) | Platform threads per task → `OutOfMemoryError: unable to create native thread` / OS scheduler thrash |
| `ThreadPoolExecutor(core, max, boundedQueue, handler)` | `max` workers + bounded queue | Controlled: queue fills → `RejectedExecutionException`/`CallerRuns` → caller slows down (backpressure) |
| `newVirtualThreadPerTaskExecutor()` | **Unbounded VTs**, unbounded task stream | Each VT is cheap, but 10k concurrent tasks hit the *real* bottleneck — DB pool, API quota, file descriptors — all at once |
| VT + `Semaphore(permits)` | Explicit `permits` | Permit queue is natural backpressure; callers wait, nothing is dropped silently |

Each row, from `BoundedConcurrencyDemo`:

**Row 1 — unbounded queue (bad)**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/BoundedConcurrencyDemo.java:14:19"
```

**Row 2 — unbounded platform threads (bad)**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/BoundedConcurrencyDemo.java:21:27"
```

**Row 3 — bounded pool with backpressure (good)**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/BoundedConcurrencyDemo.java:29:38"
```

**Row 4 — unbounded virtual threads (bad)**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/BoundedConcurrencyDemo.java:40:46"
```

**Row 5 — semaphore-bounded VTs (good)**

```java
--8<-- "modules/03-concurrency/src/examples/java/lab/concurrency/examples/BoundedConcurrencyDemo.java:48:65"
```

Senior decision rules:

- **Platform threads are physically bounded** — each costs ~1 MB of stack (`-Xss`) plus an OS thread; a few thousand is the practical ceiling before `unable to create native thread`. So every platform-thread design *must* pick a number: CPU-bound work → `Runtime.getRuntime().availableProcessors()`; I/O-bound → sized from expected blocking ratio, not guessed.
- **Bound what is scarce, not what is cheap.** Threads used to be the scarce resource → pools bounded them. With VTs the thread is free; the scarce thing moved to *downstream capacity* (HikariCP pool size, external rate limits) → bound that with semaphores/permits instead.
- **Unbounded queues are hidden unboundedness.** `newFixedThreadPool`'s default `LinkedBlockingQueue` converts a thread bound into a memory bound — a classic senior-interview trap (see broken example `unbounded-thread-creation`).
- **Little's Law as a sanity check**: needed concurrency $= \text{arrival rate} \times \text{latency}$. At 500 req/s × 200 ms, you need ~100 in-flight requests — trivial for VTs, but if the DB pool is 20 connections, 100 VTs just contend; set permits = pool size.
- **Prefer `CallerRunsPolicy`** (or semaphore blocking) over rejection: it converts overload into upstream backpressure instead of data loss.
- **VTs don't make CPU-bound work faster** — bound CPU parallelism to core count regardless of thread flavor.


## 11. ThreadLocal lifecycle and context

**Concept:** A `ThreadLocal` key selects a value owned by the current thread, not by the request.
It provides isolation of bindings, not thread safety for mutable values shared through them.

| Mechanism (OpenJDK 21) | Failure | Fix / trade-off |
|---|---|---|
| Each thread owns an open-addressed `ThreadLocalMap`; generated key hashes select slots, identity checks and linear probing resolve collisions | Assuming the ThreadLocal object contains one shared value | Treat initialization as per-thread; `withInitial` is lazy but expensive values multiply with threads |
| Entries weakly reference keys but strongly reference values; stale entries are expunged opportunistically | Missing `remove`, idle-worker retention, or value → classloader → static-key retention | `try/finally` cleanup at owned request boundaries; restore prior bindings in nested scopes |
| `get` initializes an absent binding; `set(null)` is still present; `remove` discards it | Assuming null and removal have identical reinitialization behavior | Keep lifecycle explicit; next `get` after removal initializes again |
| `InheritableThreadLocal` copies bindings at child construction, normally sharing value references | Lazy/replacement pool workers inherit one request's stale identity | Snapshot minimal immutable context per task, install and restore around execution; queued snapshots still retain memory |

**Example:** [Observable initialization/isolation](questions.md#q40), [inheritance and retention](questions.md#q41),
[executor context wrapper](questions.md#q42), and [tenant incident](questions.md#q45).
No GC timing or private reflective access is needed to demonstrate the lifecycle.

**Trade-off:** Explicit parameters are clearer but invasive; scoped wrappers require complete boundary
coverage. ScopedValue provides dynamic-scope binding (preview in Java 21, final in Java 25), not
arbitrary executor propagation. See [virtual-thread context guidance](#9-virtual-threads-structured-concurrency-java-21)
and the canonical [MDC propagation answer](../observability/questions.md#how-do-you-propagate-mdc-context-across-java-thread-pools).

## 12. Parallel streams: workload fit

**Concept / mechanism:** A parallel terminal operation splits a spliterator into fork/join tasks
and combines partial results. Ordinary use shares the common pool; parallel does not mean isolated,
bounded I/O execution or faster execution.

| Workload / failure | Fix | Trade-off |
|---|---|---|
| Small/cheap or poorly splittable input: scheduling and merging dominate | Sequential stream; benchmark representative workloads | Less CPU parallelism, simpler timing |
| Blocking I/O or nested parallelism: common-pool contention/starvation spills into other requests | Explicit executor, timeouts and bounded admission; virtual threads for suitable I/O | Executor/context lifecycle becomes explicit |
| Ordered `limit`/`distinct`/`forEachOrdered`: coordination/buffering costs | Drop encounter order only when business semantics permit | Unordered results change the contract |
| Caller holds a monitor while awaiting workers needing it: lock cycle | Release locks before the terminal operation; avoid shared side effects | Use associative reductions rather than synchronized accumulation |
| Worker callbacks lose request MDC; stopwatch/println hides scheduling effects | Explicit context-aware tasks when required; JFR/pool metrics and representative benchmarks | More operational control, less declarative brevity |

**Example / question:** [When to avoid parallel streams](questions.md#q43) verifies reduction and
encounter-order results, not speedup. [Work-stealing mechanics](#5-forkjoinpool-work-stealing)
explain scheduling; they do not guarantee compensation for arbitrary blocking.

## Internals

### 1. Intrinsic Monitors & Object Headers

Every Java object in the HotSpot JVM has an object header containing a **Mark Word** and a **Klass Word**.

The Mark Word encodes synchronization state across lock inflation tiers:

```mermaid
flowchart TD
    Unlocked["Unlocked (Hashcode, Age, Tag 001)"] --> Lightweight["Lightweight Lock (CAS Mark Word to Stack Pointer, Tag 000)"]
    Lightweight -- High Contention / CAS Failure --> Heavyweight["Heavyweight Monitor (Inflated to OS Mutex ObjectMonitor, Tag 010)"]
```

- **Lightweight Lock**: Uses CAS to write a pointer to the thread's execution stack frame (displaced mark word). If no contention exists, acquisition completes without OS kernel transitions.
- **Heavyweight Monitor (`ObjectMonitor`)**: When multiple threads contend for the lock, it inflates to an `ObjectMonitor` containing:
  - `_owner`: Pointer to the thread currently holding the monitor.
  - `_cxq`: Lock-free stack of newly contending threads.
  - `_EntryList`: Doubly-linked list of threads ready to acquire the lock.
  - `_WaitSet`: Circular doubly-linked list of threads that called `wait()`.

### 2. AbstractQueuedSynchronizer (AQS) Architecture

`ReentrantLock`, `Semaphore`, `CountDownLatch`, and `ReadWriteLock` are built on `java.util.concurrent.locks.AbstractQueuedSynchronizer`.

```mermaid
flowchart LR
    Head["Head (Dummy/Active)"] <--> Node1["Node 1 (Thread A)"] <--> Node2["Node 2 (Thread B)"] <--> Tail["Tail (Latest Enqueued)"]
```

#### Core Components:
1. **Volatile State (`state`)**: A 32-bit integer updated via CAS (`compareAndSetState`). For `ReentrantLock`, state represents lock hold count; for `Semaphore`, it represents available permits.
2. **CLH Wait Queue**: A FIFO doubly-linked list of waiting threads (`Node`).
3. **Parking**: Blocked threads are parked using `LockSupport.park(this)` and unparked by the preceding node when the lock is released.

### 3. Lock-Free CAS & Hardware Primitives

- **Compare-And-Swap (CAS)**: Executes the atomic CPU instruction `CMPXCHG`. If the memory location holds expected value $V$, update it to new value $V_{new}$; otherwise, fail without modifying memory.
- **Cache Coherency (MESI Protocol)**: CPU caches track line states (Modified, Exclusive, Shared, Invalid). `volatile` writes trigger memory barriers (`mfence` or `lock` prefix) flushing store buffers and invalidating remote L1/L2 caches.
- **False Sharing**: When independent variables updated by distinct threads reside on the same 64-byte cache line, modifying one forces continuous cache invalidations for the other. Resolved using `@jdk.internal.vm.annotation.Contended` padding (as in `LongAdder`).

### 4. ConcurrentHashMap Internals

Java 8+ `ConcurrentHashMap` abandons Segment-level locking in favor of fine-grained **Node-level synchronization**:

```mermaid
flowchart TD
    Lookup["Key Hash % Table Length"] --> Bucket{"Bucket State"}
    Bucket -- Empty (null) --> CAS["Atomic CAS put of new Node (No Locking)"]
    Bucket -- Populated Node --> Sync["synchronized(bucket.firstNode) to insert/treeify"]
    Bucket -- ForwardingNode (hash = -1) --> HelpResize["Thread helps concurrent table resizing"]
```

- **Empty Bins**: Insertions use lock-free `CAS` (`compareAndSetObject`).
- **Collisions**: Synchronizes only on the head node of that specific bin. Other bins remain completely lock-free for concurrent reads and writes.
- **Treeification**: When bin length exceeds 8 and total capacity $\ge 64$, bins convert to balanced red-black trees (`TreeBin`).

### 5. ForkJoinPool & Work-Stealing

`ForkJoinPool` distributes sub-tasks across worker threads using per-thread double-ended queues (`WorkQueue`):

- **Local Task Handling**: The worker thread pushes and pops sub-tasks from the **tail** of its own deque in LIFO order (optimizing CPU cache locality).
- **Work-Stealing**: When a worker exhausts its own queue, it steals tasks from the **head** (FIFO) of another randomly chosen worker's deque, minimizing contention with the owner.

### 6. Java 21 Virtual Thread Scheduler & Continuation Mechanism

Virtual threads decouple Java thread concurrency from OS kernel threads:

```mermaid
flowchart TD
    VT["Virtual Thread (User code)"] --> Mount["Mount on Carrier Thread (ForkJoinPool worker)"]
    Mount --> Run["Execute Bytecode"]
    Run -- Blocking I/O (e.g. Socket Read) --> Yield["Continuation.yield()"]
    Yield --> Unmount["Unmount: Save call stack to Java Heap"]
    Unmount --> CarrierFree["Carrier Platform Thread executes next Virtual Thread"]
    CarrierFree -- OS I/O Event Completes --> Reschedule["Pollers wake up VT: Re-mount on any available Carrier"]
```

- **Continuation**: The JVM saves the virtual thread's execution frame to the heap upon blocking, freeing the underlying carrier OS thread to execute other virtual threads.
- **Pinning Mechanism**: If a virtual thread blocks while inside a native method or `synchronized` block, HotSpot cannot unmount the continuation frame, pinning the carrier thread and degrading throughput.


## Related

- [Concurrency Internals](concepts.md)
- [Interview Questions](questions.md)
- [Production Diagnostics](production.md)

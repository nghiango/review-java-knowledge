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

## 4. Synchronization & Lock-Free Primitives

| Primitive | Mechanism | Guarantees | Best Use Case |
|---|---|---|---|
| `volatile` | CPU memory barriers (`StoreLoad`, `LoadLoad`) | Visibility, ordering (no atomicity on compound actions) | Status/shutdown flags, double-checked locking singleton |
| `synchronized` | Intrinsic object monitor (`monitorenter`/`monitorexit`) | Mutual exclusion, visibility, ordering | Coarse-grained critical sections, simple blocks |
| `AtomicInteger` / CAS | Hardware atomic instructions (`CMPXCHG`) | Lock-free atomicity, visibility | Low/medium contention counters, single-variable state machines |
| `LongAdder` | Striped cell array across contending threads | High-throughput accumulation | High-contention metrics counters |
| `ReentrantLock` | AQS (AbstractQueuedSynchronizer) | Fair/unfair ordering, timed `tryLock`, multiple `Condition`s | Complex lock acquisition, timeouts, interruptible locking |
| `StampedLock` | Optimistic read validation + pessimistic read/write | High read throughput without mutual exclusion | Read-heavy spatial coordinates, caches |

## 5. Thread Pools & Executors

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

## 6. Asynchronous Pipelines with CompletableFuture

`CompletableFuture<T>` provides non-blocking promise-based composition:
- `thenApply`: Transforms value synchronously when previous stage finishes ($T \to U$).
- `thenCompose`: Asynchronously chains a dependent future ($T \to CompletableFuture<U>$).
- `thenCombine`: Joins two independent futures concurrently ($T, U \to V$).
- `allOf`: Non-blocking completion stage when an array of futures finish.
- `orTimeout` / `completeOnTimeout`: Explicit deadlines on asynchronous tasks.

## 7. Java 21 Virtual Threads & Structured Concurrency

- **Platform Thread**: 1:1 mapped to an OS thread. Heavy memory footprint (~1MB stack), high context switch cost.
- **Virtual Thread**: $M:N$ lightweight user-mode thread managed by the JVM runtime. Negligible memory footprint (hundreds of bytes), scheduled onto a small pool of carrier platform threads (`ForkJoinPool`).
- **Carrier Pinning**: Occurs when a virtual thread enters a `synchronized` block or native JNI call while performing blocking I/O. In Java 21, `synchronized` pins the carrier thread; replace with `ReentrantLock` for blocking virtual thread paths.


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

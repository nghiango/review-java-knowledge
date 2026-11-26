# WebClient & WebFlux Concepts

## 1. Blocking vs Non-Blocking I/O

Traditional Java web servers (e.g., standard Tomcat running Spring MVC) assign a dedicated operating system thread to each incoming HTTP request. When the application performs I/O—such as querying a relational database via JDBC or calling an external microservice via HTTP—the thread executes a blocking socket read:

```text
Thread state: RUNNABLE ──(Socket read)──> TIMED_WAITING / BLOCKED (Idle in OS kernel)
```

While waiting for downstream packets, the OS thread cannot perform any other useful work. Operating system threads carry significant overhead:
- **Stack memory**: Each JVM thread allocates between 512 KB and 1 MB of native stack memory. 10,000 idle threads consume 5–10 GB of RAM solely for thread stacks.
- **Context switching**: The OS scheduler incurs high CPU cache thrashing when descheduling and resuming thousands of blocked threads.

Non-blocking I/O (NIO) inverts this relationship. Using operating system multiplexers (`epoll` on Linux, `kqueue` on macOS), a single event loop thread monitors thousands of open sockets simultaneously. The thread only executes application code when an OS readiness event signals that bytes have arrived in the socket buffer.

## 2. Netty Event Loop Architecture

Spring WebFlux runs by default on an embedded Netty runtime:

```mermaid
flowchart TD
    subgraph NettyEventLoopGroup["Netty EventLoopGroup (CPU Cores = Threads)"]
        EL1["EventLoop 1 (Thread: reactor-http-epoll-1)"]
        EL2["EventLoop 2 (Thread: reactor-http-epoll-2)"]
    end

    subgraph OSMultiplexer["OS Kernel epoll / kqueue"]
        SocketA["Socket Channel A (HTTP Client 1)"]
        SocketB["Socket Channel B (HTTP Client 2)"]
        SocketC["Socket Channel C (HTTP Client 3)"]
        SocketD["Socket Channel D (Outbound WebClient)"]
    end

    SocketA -.->|I/O Event: Read Ready| EL1
    SocketB -.->|I/O Event: Write Ready| EL1
    SocketC -.->|I/O Event: Read Ready| EL2
    SocketD -.->|I/O Event: Connect Complete| EL2
```

In Netty:
- Each incoming TCP connection is bound to a single `EventLoop` channel for its entire lifetime.
- The `EventLoop` runs in a continuous loop: polling OS selector events, executing non-blocking channel pipeline handlers, and running queued tasks.
- Because there are typically only 1 thread per CPU core (e.g. 8 threads on an 8-core CPU), **blocking an event loop thread freezes an entire slice of the application**.

## 3. The Reactive Streams Specification

Reactive Streams is an initiative providing a standard for asynchronous stream processing with non-blocking backpressure. It defines four core interfaces:

1. **`Publisher<T>`**: Emits a sequence of items to registered subscribers:
   ```java
   public interface Publisher<T> {
       void subscribe(Subscriber<? super T> s);
   }
   ```
2. **`Subscriber<T>`**: Receives stream events and backpressure signals:
   ```java
   public interface Subscriber<T> {
       void onSubscribe(Subscription s);
       void onNext(T t);
       void onError(Throwable t);
       void onComplete();
   }
   ```
3. **`Subscription`**: Represents the 1-to-1 link between a `Publisher` and a `Subscriber`:
   ```java
   public interface Subscription {
       void request(long n); // Downstream demands n elements (backpressure)
       void cancel();        // Downstream stops listening
   }
   ```
4. **`Processor<T, R>`**: Combines both `Subscriber<T>` and `Publisher<R>` to serve as a transformation stage.

## 4. Project Reactor: Mono and Flux

Project Reactor is the default reactive library underpinning Spring WebFlux. It implements Reactive Streams via two primary publishers:

- **`Mono<T>`**: Emits **0 or 1** element, followed by either an `onComplete` or `onError` signal. Used for single-value operations (HTTP request/response, database entity fetch by ID).
- **`Flux<T>`**: Emits **0 to N** elements, followed by a terminal `onComplete` or `onError` signal. Used for streaming collections, pagination, message queues, and SSE.

### The Three Pipeline Phases

1. **Assembly Time**: Operators are chained together (`flux.filter(...).map(...)`). No computation runs; Reactor merely constructs a graph of wrapper publisher objects.
2. **Subscription Time**: A terminal subscriber calls `.subscribe()` (or Spring WebFlux subscribes on behalf of an incoming HTTP request). The subscription signal traverses upstream through the publisher chain via `onSubscribe()`.
3. **Execution / Runtime**: The subscriber requests items via `subscription.request(n)`. Upstream publishers emit elements downstream via `onNext()`.

## 5. Backpressure and Overflow Strategies

Backpressure prevents a fast publisher from overwhelming a slow subscriber. The subscriber controls flow rate by invoking `request(n)`. If upstream generates items independently of downstream demand (such as real-time market feeds or message queues), Reactor provides explicit overflow strategies:

| Strategy | Operator | Behavior | Trade-off |
|---|---|---|---|
| **Buffer** | `.onBackpressureBuffer(maxSize)` | Queues unrequested items in memory | Absorbs bursts; risks `OutOfMemoryError` if consumer permanently lags |
| **Drop** | `.onBackpressureDrop(consumer)` | Discards items that exceed current demand | Zero memory growth; leads to data loss for discarded items |
| **Latest** | `.onBackpressureLatest()` | Retains only the single most recently emitted item | Subscriber always receives freshest state; drops intermediate history |
| **Error** | `.onBackpressureError()` | Emits an `Exceptions.failWithOverflow()` error | Fails fast; terminates the stream on saturation |

## 6. WebClient: Non-Blocking Reactive HTTP

`WebClient` is Spring's modern non-blocking alternative to `RestTemplate`. Built on Reactor Netty, it multiplexes outbound HTTP/1.1 and HTTP/2 requests over asynchronous TCP channels without holding thread resources while waiting for responses.

### Critical WebClient Invariants

1. **Reactor Netty HttpClient Configuration**: Never rely on default `WebClient.builder()` in production without explicitly configuring `ReactorClientHttpConnector`. Default Netty `HttpClient` instances have unbounded response timeouts and default 30-second connection timeouts.
2. **Connection Pool Limits**: Netty's default connection pool allows 500 connections per remote host. Under high concurrent load, unconstrained `flatMap` fan-out can easily exceed this limit, leading to `PoolAcquireTimeoutException`.

## 7. Reactor Threading Model and Schedulers

While reactive pipelines default to executing on the calling thread (or Netty event loops for I/O), computational and blocking workloads must be explicitly directed to specialized thread pools using `Schedulers`:

- **`Schedulers.parallel()`**: A fixed-size thread pool sized to available CPU cores (`Runtime.getRuntime().availableProcessors()`). Intended for CPU-intensive computation (JSON parsing, cryptography, sorting).
- **`Schedulers.boundedElastic()`**: An elastic, dynamically sized worker pool (defaulting to $10 \times \text{CPU cores}$ with a maximum queue cap of 100,000 tasks). Designed specifically for wrapping legacy blocking operations (JDBC queries, file I/O, synchronous SDKs).
- **`Schedulers.single()`**: A single, reusable background thread for serialized or periodic operations.
- **`Schedulers.immediate()`**: Executes tasks immediately on the calling thread without initiating a context switch.

### `subscribeOn` vs `publishOn`

- **`subscribeOn(Scheduler)`**: Directs the *entire upstream pipeline* (from initial source generation up to the subscriber) to execute on the specified scheduler, regardless of where `subscribeOn` is placed in the assembly chain.
- **`publishOn(Scheduler)`**: Switches execution thread for all *subsequent downstream operators* in the pipeline starting from that point forward.

## 8. Detecting Blocking Calls: BlockHound

Because Netty event loops must never block, accidental synchronous calls (`Thread.sleep()`, synchronous logging, JDBC queries, `UUID.randomUUID()` secure socket reads) degrade system throughput.

[BlockHound](https://github.com/reactor/BlockHound) is a Java agent developed by the Reactor team. It uses ByteBuddy at JVM initialization to instrument known blocking methods across the JDK (such as `SocketInputStream.read()`, `FileInputStream.read()`, and `Thread.sleep()`). When any instrumented method is invoked from a thread implementing `reactor.core.scheduler.NonBlocking` (such as Netty event loop threads), BlockHound immediately throws:

```text
reactor.blockhound.BlockingOperationError: Blocking call! java.lang.Thread.sleep
    at java.base/java.lang.Thread.sleep(Thread.java)
    at lab.webflux.MyService.badMethod(MyService.java:24)
    at reactor.core.publisher.MonoCallable.call(MonoCallable.java:92)
```

Integrating BlockHound into unit and integration test suites guarantees that blocking code paths are caught before shipping to production.

## 9. R2DBC vs JDBC: The Persistence Trade-Off

Traditional Relational Database Management Systems (PostgreSQL, MySQL, Oracle) were designed around synchronous client-server wire protocols. Standard JDBC drivers use synchronous socket reads.

**R2DBC (Reactive Relational Database Connectivity)** is an open specification for non-blocking database drivers:

| Feature | JDBC / JPA (Hibernate) | R2DBC (Spring Data R2DBC) |
|---|---|---|
| **I/O Model** | Blocking socket reads per query | Fully non-blocking event-driven (Netty) |
| **Concurrency Model** | Requires 1 OS thread per checked-out connection | Thousands of queries multiplexed over small connection pool |
| **ORM Capabilities** | Entity graphs, lazy loading, dirty checking, caching | Simple tabular mapping (`DatabaseClient`, records); no ORM |
| **Transaction Boundary** | `@Transactional` bound to `ThreadLocal` connection | Reactive `@Transactional` bound to Reactor `Context` |
| **Ecosystem Maturity** | Decades of battle-tested tooling, Flyway, Liquibase | Smaller driver ecosystem; no Hibernate support |

## 10. Spring WebFlux vs Spring MVC with Virtual Threads (Java 21+)

With the release of Java 21 and Project Loom, developers have two distinct paradigms for scalable backend architectures:

```mermaid
flowchart LR
    Decision{"What is the application profile?"}
    Decision -->|Relational DB, JPA, JDBC, Imperative Code| MVC["Spring MVC + Virtual Threads"]
    Decision -->|High Concurrency WebSockets, SSE, Gateway Proxies, Non-blocking Drivers| Flux["Spring WebFlux + Netty"]

    MVC --> MVCPoints["- Simple imperative code\n- Full JPA/Hibernate support\n- Cheap threads (no event loop risk)"]
    Flux --> FluxPoints["- End-to-end streaming\n- Fine-grained backpressure\n- Efficient network proxying"]
```

### When to Choose Spring MVC + Virtual Threads
- The application relies heavily on relational databases via JPA/Hibernate.
- The business logic is complex, procedural, and difficult to model as a reactive stream.
- The engineering team wants to retain traditional imperative debugging (straightforward stack traces and thread dumps).

### When to Choose Spring WebFlux
- Building high-throughput API gateways or edge proxies (e.g., Spring Cloud Gateway) that multiplex tens of thousands of connections.
- Streaming real-time updates to browsers or clients via Server-Sent Events (SSE) or WebSockets.
- Orchestrating multiple external non-blocking microservices where backpressure and complex reactive operators (`zip`, `combineLatest`, `window`) are required.


## Internals

### 1. Netty EventLoop Execution Engine

Spring WebFlux delegates low-level networking to Netty's `NioEventLoopGroup` or `EpollEventLoopGroup`. An `EventLoop` is an endless single-threaded loop that multiplexes I/O events and task execution:

```mermaid
flowchart TD
    Start(["EventLoop Thread Starts"]) --> Select["1. Select I/O Events\nselector.select(timeout)"]
    Select --> Keys["2. Process Selected Keys\nchannel.read(), channel.write()"]
    Keys --> Tasks["3. Drain Task Queue\nrunAllTasks()"]
    Tasks --> LoopCheck{"Is Shutting Down?"}
    LoopCheck -- No --> Select
    LoopCheck -- Yes --> End(["Cleanup & Terminate"])
```

#### The EventLoop Run Loop
At its core, Netty's `SingleThreadEventLoop.run()` executes the following logic:

1. **`selector.select(timeout)`**: The OS kernel blocks the thread until at least one registered socket channel becomes ready for read/write operations or the task execution deadline expires.
2. **`processSelectedKeys()`**: Dispatches network data to Netty's `ChannelPipeline`. Incoming bytes are parsed into HTTP headers, frames, and payloads by channel handlers.
3. **`runAllTasks()`**: Executes runnable tasks submitted via `eventLoop.execute(Runnable)` or scheduled via timers.

Because both network packet handling and queued application callbacks share this single thread, any operation that calls `Thread.sleep()` or blocks on a synchronous lock inside `processSelectedKeys()` or `runAllTasks()` stalls the selector, freezing all channels registered to that loop.

### 2. Reactor Operator Assembly Chain

In Project Reactor, operator chaining builds an inverted linked-list of Publisher decorators.

Consider the following pipeline:

```java
Flux.range(1, 10)
    .filter(i -> i % 2 == 0)
    .map(i -> i * 10)
    .subscribe(subscriber);
```

#### Assembly Phase (Bottom-Up)
When declared, Reactor constructs nested `Publisher` wrappers:
1. `FluxRange` is wrapped by `FluxFilter`.
2. `FluxFilter` is wrapped by `FluxMap`.

#### Subscription Phase (Top-Down to Bottom-Up)
When `.subscribe(subscriber)` is called on the outermost `FluxMap`:
1. `FluxMap.subscribe(subscriber)` creates a `MapSubscriber` decorator wrapping `subscriber` and passes it to `FluxFilter.subscribe(...)`.
2. `FluxFilter.subscribe(...)` creates a `FilterSubscriber` wrapping `MapSubscriber` and passes it to `FluxRange.subscribe(...)`.
3. `FluxRange.subscribe(...)` creates a `RangeSubscription` that implements `Subscription` and calls `subscriber.onSubscribe(subscription)`.

#### Execution Phase (Downstream Demand & Upstream Emission)
The downstream subscriber invokes `subscription.request(n)`. The request signal travels down to `RangeSubscription`, which begins emitting values via `onNext(1)`, `onNext(2)`:

```mermaid
sequenceDiagram
    participant S as Subscriber
    participant M as MapSubscriber
    participant F as FilterSubscriber
    participant R as RangeSubscription

    S->>M: subscribe()
    M->>F: subscribe()
    F->>R: subscribe()
    R-->>F: onSubscribe(Subscription)
    F-->>M: onSubscribe(Subscription)
    M-->>S: onSubscribe(Subscription)
    S->>R: request(2)
    R->>F: onNext(1) (filter rejects)
    R->>F: onNext(2) (filter accepts)
    F->>M: onNext(2)
    M->>S: onNext(20)
```

### 3. `subscribeOn` vs `publishOn` Execution Flow

Understanding the exact threading mechanics of `subscribeOn` and `publishOn` is essential for diagnosing concurrency bottlenecks.

#### `subscribeOn(Scheduler)`
- **Mechanism**: Modifies the thread that invokes `Publisher.subscribe()`.
- **Direction**: Propagates **upstream** all the way to the source publisher.
- Regardless of where `subscribeOn` appears in the pipeline, the initial source emission runs on the designated scheduler's worker thread.

#### `publishOn(Scheduler)`
- **Mechanism**: Inserts an internal queue and worker task into the operator chain.
- **Direction**: Switches execution for all **downstream** operators following `publishOn`.
- When upstream calls `onNext(item)`, the `PublishOnSubscriber` enqueues the item and schedules a worker runnable on the target scheduler, decoupling upstream emission from downstream consumption:

```mermaid
flowchart LR
    Source["Source Publisher\n(e.g., Mono.fromCallable)"] -->|Runs on boundedElastic| SO["subscribeOn(boundedElastic)"]
    SO -->|Runs on boundedElastic| Map1[".map(Step 1)"]
    Map1 --> PO["publishOn(parallel)"]
    PO -->|Switches thread via worker queue| Map2[".map(Step 2)"]
    Map2 -->|Runs on parallel| Sub["Subscriber.onNext()"]
```

### 4. Reactor Netty Connection Pool State Machine

`WebClient` routes outbound HTTP traffic through Reactor Netty's `ConnectionProvider`. The connection pool manages leased, idle, and pending connections using an asynchronous queue:

```mermaid
stateDiagram-v2
    [*] --> Idle: Cold Channel Created
    Idle --> Acquired: Request Leases Channel
    Acquired --> Idle: Response Completed (Keep-Alive)
    Acquired --> Closed: Connection Terminated / Error
    Closed --> [*]

    state "Pending Queue" as Pending {
        QueueEntry: Channel requested but pool saturated (active == maxConnections)
    }

    Acquired --> Pending: Pool Full
    Pending --> Acquired: Channel Returned within pendingAcquireTimeout
    Pending --> Failed: Exceeded pendingAcquireTimeout (45s) -> PoolAcquireTimeoutException
```

#### Pool Invariants and Configuration
- **`maxConnections`**: Upper bound of active TCP channels to a remote host (default 500).
- **`pendingAcquireMaxCount`**: Maximum number of HTTP requests allowed to wait in the queue when the pool is fully leased ($2 \times \text{maxConnections}$).
- **`pendingAcquireTimeout`**: Time a request waits in the queue before throwing `PoolAcquireTimeoutException` (default 45 seconds).

When an unconstrained `flatMap` issues 10,000 parallel requests against an endpoint with `maxConnections=500`, the pending acquire queue fills instantly. Requests at the back of the queue wait until the 45-second deadline expires, producing widespread cascading failures.

### 5. Reactor Context Internals

Because asynchronous reactive pipelines jump between threads (Netty event loops, `Schedulers.parallel`, `Schedulers.boundedElastic`), standard `java.lang.ThreadLocal` storage loses context between operators.

Reactor solves this via **Reactor Context** (`reactor.util.context.Context`):

#### How Context Works
1. **Immutable Key-Value Map**: A `Context` is an immutable, copy-on-write data structure (`CoreContext`). Modifying context creates a new instance.
2. **Upstream Flow**: Context is attached to the `Subscriber` at the **bottom** of the pipeline using `.contextWrite(Context.of(key, value))`.
3. **Lazy Upstream Discovery**: During the subscription phase, each subscriber queries its downstream subscriber for `currentContext()`. The context is available to upstream operators via `Mono.deferContextual()` or `Mono.defer()`:

```java
Mono.deferContextual(ctx -> {
    String traceId = ctx.getOrDefault("traceId", "UNKNOWN");
    return callExternalService(traceId);
}).contextWrite(Context.of("traceId", "tr-abc-123"));
```

### 6. BlockHound Bytecode Instrumentation

BlockHound ensures non-blocking safety by dynamically rewriting class bytecode at JVM startup.

#### Interception Mechanism
1. **Agent Registration**: BlockHound installs a Java Instrumentation Agent via ByteBuddy before application classes are loaded.
2. **Bytecode Weaving**: It scans loaded classes for blocking methods:
   - `java.lang.Thread.sleep(long)`
   - `java.net.SocketInputStream.socketRead(...)`
   - `java.io.FileInputStream.read(...)`
   - `java.lang.Process.waitFor(...)`
3. **Thread Inspection**: When an intercepted method is invoked, BlockHound checks:
   ```java
   if (Thread.currentThread() instanceof reactor.core.scheduler.NonBlocking) {
       throw new BlockingOperationError("Blocking call! " + methodName);
   }
   ```
4. **Integration with Schedulers**: Netty event loop threads and `Schedulers.parallel()` threads implement the `NonBlocking` marker interface. Conversely, `Schedulers.boundedElastic()` threads do not implement `NonBlocking`, allowing blocking calls to execute safely without triggering BlockHound.


## Related

- [Code Review](code-review.md) — Real-world anti-patterns in reactive Spring pipelines
- [Solutions](solutions.md) — Production-grade non-blocking implementations
- [Questions](questions.md) — Senior interview questions on WebFlux and reactive systems

# Distributed Systems Concepts

Core theoretical foundations, theorems, consistency models, replication mechanisms, and consensus trade-offs.

---

## 1. Partial Failure and the Asynchronous Network

In single-process systems, components either execute or crash together. In distributed systems, the defining characteristic is **partial failure**: some nodes and network switches fail while others continue executing.

An asynchronous network provides:
- **No Upper Bound on Latency**: A packet may arrive in 2 milliseconds, 20 seconds, or never.
- **No Remote Crash Detection**: A sender cannot distinguish between a remote node crash, a dead network cable, a temporary GC pause, or extreme network buffer bloat.
- **Unreliable Clocks**: Each node has an independent crystal oscillator subject to physical thermal drift.

---

## 2. The CAP and PACELC Theorems

### The CAP Theorem (Brewer, Gilbert & Lynch)
In any distributed asynchronous data store, when a **Network Partition ($P$)** occurs, the system must choose between:
- **Consistency ($C$)**: Every read receives the most recent write or an error (Linearizability). To preserve consistency, the minority partition must refuse writes.
- **Availability ($A$)**: Every non-failing node returns a non-error response, but data may be stale or conflicting across partitions.

$$\text{You cannot choose CA when } P \text{ is a physical reality of networks.}$$

### The PACELC Theorem (Daniel Abadi)
The CAP theorem only describes behavior during a rare network partition. The **PACELC** theorem extends CAP to describe regular operation:

$$\text{If } \mathbf{P} \text{ (Partition), choose } \mathbf{A} \text{ or } \mathbf{C}; \quad \mathbf{E} \text{lse (Normal Operation), choose } \mathbf{L} \text{ (Latency) or } \mathbf{C} \text{ (Consistency).}$$

| System | Classification | Normal Operation Trade-off | Partition Behavior |
|---|---|---|---|
| **Cassandra / DynamoDB (eventual)** | **PA/EL** | Yields Consistency for ultra-low Latency | Yields Consistency for Availability |
| **HBase / Spanner / CockroachDB** | **PC/EC** | Yields Latency for strict Consistency | Yields Availability for Consistency |
| **MongoDB (default)** | **PA/EC** | Sacrifices Latency for Consistency | Yields Consistency for Availability |

---

## 3. The Consistency Spectrum

```mermaid
flowchart TD
    subgraph Strong["Strongest Guarantees"]
        Lin["Linearizability (External Real-Time Order)"]
        Ser["Serializability (Multi-operation Transactional Order)"]
        StrictSer["Strict Serializability (External Real-Time + Multi-op)"]
    end
    subgraph Intermediate["Intermediate Guarantees"]
        Seq["Sequential Consistency"]
        Causal["Causal Consistency (Happens-Before)"]
        RYW["Read-Your-Writes Consistency"]
        MR["Monotonic Reads"]
    end
    subgraph Eventual["Weakest Guarantee"]
        EC["Eventual Consistency (Convergence when writes cease)"]
    end

    StrictSer --> Lin
    StrictSer --> Ser
    Lin --> Seq --> Causal --> RYW --> MR --> EC
```

- **Linearizability**: A read is guaranteed to observe any write that completed in real wall-clock time prior to the start of the read. Behaves as if there is only a single copy of data in the universe.
- **Serializability**: Transactions execute concurrently such that the final state is equivalent to *some* serial execution order (does not impose a real-time ordering).
- **Causal Consistency**: Causally related operations (e.g. question $\to$ answer) are observed in the same order by all nodes; concurrent, unrelated operations can be observed in varying orders.
- **Eventual Consistency**: If no new updates are made, all replicas eventually converge to identical values. Provides zero guarantees about what a read returns at any specific instant.

---

## 4. Replication and Quorum Mathematics

To survive $F$ node failures in an $N$-node cluster without losing data or accepting conflicting writes:

$$\mathbf{R} + \mathbf{W} > \mathbf{N}$$

Where:
- $N$ = Total number of replicas
- $W$ = Number of replicas that must confirm a write before reporting success
- $R$ = Number of replicas that must be queried during a read

```mermaid
flowchart LR
    subgraph Cluster["Replication Cluster (N=5)"]
        N1["Node 1 (Write Quorum)"]
        N2["Node 2 (Write Quorum)"]
        N3["Node 3 (OVERLAP: R & W)"]
        N4["Node 4 (Read Quorum)"]
        N5["Node 5 (Read Quorum)"]
    end
    W["Write (W=3)"] --> N1
    W --> N2
    W --> N3
    R["Read (R=3)"] --> N3
    R --> N4
    R --> N5
```

Because $W + R > N$, by the **Pigeonhole Principle**, the read set and write set must overlap by at least one node. The overlapping node (Node 3) holds the latest version, which the client selects via version vectors or timestamps.

---

## 5. Clocks and Ordering

### Physical Clocks and NTP Skew
Physical quartz clocks on server motherboards drift by milliseconds per day due to temperature fluctuations. Network Time Protocol (NTP) synchronizes clocks across the Internet, but:
- Network jitter limits NTP synchronization accuracy to 5–50 milliseconds across data centers.
- NTP step adjustments can jump time backward.
- **Last-Write-Wins (LWW)** based on `System.currentTimeMillis()` silently drops legitimate updates whenever clock skew exceeds write intervals.

### Logical Clocks
1. **Lamport Timestamps**: A monotonically increasing integer counter. Every process increments its local counter on each event. When sending a message, it attaches its counter; the recipient updates its counter to $\max(\text{local}, \text{received}) + 1$.
   - **Guarantees**: If event $A \to B$ ($A$ causally preceded $B$), then $L(A) < L(B)$.
   - **Limitation**: If $L(A) < L(B)$, you *cannot* conclude that $A$ caused $B$ (they might be concurrent).
2. **Vector Clocks**: Each node maintains an array (vector) of counters, one for every node in the cluster.
   - Enables determining whether two events are causally related or **concurrent** (requiring application-level conflict resolution).
3. **Hybrid Logical Clocks (HLC)**: Combines physical wall-clock time with a logical counter, bounding drift close to physical time while guaranteeing strict causal ordering.
4. **Google TrueTime**: Employs atomic clocks and GPS receivers in each data center to provide bounded time uncertainty: $[\text{now} - \epsilon, \text{now} + \epsilon]$ (where $\epsilon \approx 1-7\text{ ms}$). Spanner waits out the uncertainty interval ($2\epsilon$) before committing, achieving strict serializability globally.

---

## 6. Distributed Locking Pitfalls & Fencing Tokens

The industry-wide debate between Martin Kleppmann and Salvatore Sanfilippo (creator of Redlock) revealed that **mutual exclusion cannot be guaranteed by a distributed lock alone** when storage is decoupled from the lock service.

### The Client Pause Hazard
A client acquires a lock with a 10-second TTL. Immediately afterward, the client experiences a 15-second Stop-The-World (STW) garbage collection pause, hypervisor stall, or packet buffer delay.

```mermaid
sequenceDiagram
    autonumber
    participant C1 as Client 1 (Paused)
    participant LS as Lock Service (Redis/etcd)
    participant C2 as Client 2
    participant Storage as Shared Storage (S3/DB)

    C1->>LS: Acquire Lock (TTL: 10s)
    LS-->>C1: OK (Lock granted)
    Note over C1: Client 1 enters 15s STW GC Pause!

    Note over LS: 10s elapse! Lease expires.<br/>Lock is freed automatically.
    C2->>LS: Acquire Lock
    LS-->>C2: OK (Lock granted to Client 2!)
    C2->>Storage: Write data (Success)

    Note over C1: Client 1 wakes up from GC pause!<br/>Believes it still holds the lock!
    C1->>Storage: Write data (OVERWRITES CLIENT 2!)
```

### The Solution: Monotonic Fencing Tokens
The lock service must return a monotonically increasing integer token (fencing token) on every lock grant (e.g. 101, 102, 103). The storage service must verify that incoming writes carry a token higher than the latest recorded write:

```sql
UPDATE shared_resource
SET data = :payload,
    last_fencing_token = :token
WHERE resource_id = :id
  AND last_fencing_token < :token;
```

Client 1's write carries token `101`; Client 2's write carries token `102`. When Client 1 wakes up and attempts to write with token `101`, the storage layer rejects it because `101 < 102`.

---

## 7. Backpressure, Flow Control, and Load Shedding

When upstream production rate exceeds downstream processing capacity, unconstrained buffering leads to out-of-memory crashes.

- **Reactive Streams Backpressure**: The consumer explicitly signals demand to the publisher via `request(N)` tokens. The publisher only produces items when demand tokens are available.
- **TCP Flow Control**: The receiver advertises its available socket receive window (`rwnd`). If the application thread is slow, `rwnd` drops to 0, pausing the sender at the TCP level.
- **Load Shedding**: When queue depth or latency metrics breach SLA boundaries, the service proactively rejects excess requests with HTTP `503 Service Unavailable` or `429 Too Many Requests`, preserving responsiveness for active transactions.

---

## 8. Distributed Job Coordination

When Kubernetes scales a service to $N$ replicas, Spring's `@Scheduled` fires on **every** replica. Coordination is required so that a scheduled job or background task executes exactly once across the cluster. Each technique moves the "who runs it" decision to a different component:

### ShedLock — lock the method, keep `@Scheduled`

ShedLock stores a lock row in a shared store (PostgreSQL, Redis, Mongo, …). Every replica still schedules the method, but only the one that grabs the row executes it.

```java
@Bean
public LockProvider lockProvider(DataSource dataSource) {
    return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
            .withJdbcTemplate(new JdbcTemplate(dataSource))
            .usingDbTime()          // lock expiry uses DB clock, not replica clocks
            .build());
}

@Scheduled(cron = "0 */5 * * * *")
@SchedulerLock(name = "reconcilePayments",
        lockAtMostFor = "4m",       // ceiling if the node dies mid-run
        lockAtLeastFor = "30s")     // prevents rapid re-fire on slow jobs
void reconcilePayments() { ... }
```

- **Schema**: `shedlock(name, lock_until, locked_at, locked_by)` — `lock_until` is a lease, not a mutex held for the whole run. Always set `lockAtMostFor` so a crashed node releases the job; always set `lockAtLeastFor` so short-running tasks don't hammer the lock.
- **Failure**: `lockAtMostFor` shorter than the real job duration → a second replica starts mid-run. This is the fencing-token hazard from §6 in miniature — the lock guards *scheduling*, not *correctness* of side effects.
- **Trade-off**: smallest migration cost (one table + one annotation). Use `usingDbTime()` — replica clock skew otherwise steals or double-grants the lease.

### Kubernetes CronJob — move scheduling out of the app

Remove `@Scheduled` entirely; expose the work as an HTTP/command entrypoint and let the cluster run it on its own pod:

```yaml
apiVersion: batch/v1
kind: CronJob
metadata:
  name: reconcile-payments
spec:
  schedule: "*/5 * * * *"
  concurrencyPolicy: Forbid        # never overlap two runs
  jobTemplate:
    spec:
      activeDeadlineSeconds: 240   # hard ceiling ~ lockAtMostFor
      template:
        spec:
          restartPolicy: Never
          containers:
            - name: job
              image: myapp:latest
              args: ["--spring.main.web-application-type=none",
                     "--job=reconcilePayments"]
```

- **Failure**: `concurrencyPolicy: Allow` (the default is `Allow` if unset) reintroduces double execution; a runaway job past `activeDeadlineSeconds` is killed mid-write.
- **Trade-off**: exactly-once *scheduling* for free, no lock infrastructure — but the job code still needs idempotency, and it doesn't cover work that must run inside the live app (cache warmers, consumer rebalancing hooks).

### Leader election — one replica coordinates continuously

For continuous work (not cron), elect a leader among replicas; only the leader runs the loop. Spring Cloud Kubernetes emits `OnGrantedEvent`/`OnRevokedEvent` from a `LeaderElection` backed by a ConfigMap/Lease:

```java
@EventListener
void onLeadershipGranted(OnGrantedEvent e) {
    workerScheduler.start();   // only the leader starts the loop
}

@EventListener
void onLeadershipRevoked(OnRevokedEvent e) {
    workerScheduler.stop();    // lease lost — stop before a new leader acts
}
```

- **Failure**: ignoring the revoked event → a GC-paused "old leader" keeps working after the lease moves (same STW hazard as §6). Kubernetes leader election gives *liveness*, not *safety* — combine with fencing if the work writes shared state.
- **Trade-off**: sub-second failover without a per-job lock round-trip; heaviest dependency (K8s API access, RBAC for Leases).

### `FOR UPDATE SKIP LOCKED` — turn the job table into the coordinator

Instead of locking the *scheduler*, let every replica claim rows from a shared work table — the database itself serializes claimants:

```sql
SELECT id, payload, attempts
FROM scheduled_jobs
WHERE status = 'PENDING' AND execute_at <= now()
ORDER BY execute_at
LIMIT :batch
FOR UPDATE SKIP LOCKED;
```

Each replica polls, locks a disjoint batch, marks rows `PROCESSING`, does the work, and completes the row in the same short transaction. Detailed mechanics (including vacuum contention) live in [Distributed Data Patterns — Outbox & SKIP LOCKED](../distributed-data-patterns/concepts.md).

- **Failure**: claiming in one transaction but executing the side effect outside it → crash = job silently stuck in `PROCESSING`. Mitigate with a `locked_until` lease column and a reaper that returns expired `PROCESSING` rows to `PENDING`.
- **Trade-off**: at-least-once by construction (exactly-once side effects still need idempotency keys); zero extra infrastructure beyond the existing database.

### Quartz JDBC clustering & Kafka consumer groups — reuse what you already run

- **Quartz** (`spring-boot-starter-quartz` + `org.quartz.jobStore.isClustered=true`): the JDBC JobStore's `QRTZ_LOCKS` table coordinates triggers across nodes — battle-tested, but a second scheduler engine to operate and notoriously heavy schema.
- **Kafka consumer groups**: instead of scheduling, publish the work request to a topic; the consumer-group partition assignment guarantees one replica processes each partition. This is "coordination via broker" — covered in [Kafka concepts](../kafka/concepts.md). Caveat: guarantees apply per partition during a stable assignment; a rebalance or two consumers in *different* group IDs duplicates the work.

### Choosing a mechanism

| Need | Reach for |
|---|---|
| Keep `@Scheduled`, one table, cron jobs | ShedLock |
| Batch jobs that can run on their own pod | K8s CronJob |
| Continuous leader-only work, fast failover | Leader election |
| Jobs already modeled as DB rows, high throughput | `SKIP LOCKED` claiming |
| Work already expressed as events | Kafka consumer groups |

A lock only decides *who runs*; it never makes the work itself safe. All mechanisms above still require **idempotent side effects** — the lease can always expire mid-execution.

---

## 9. Delayed Job Scheduling

"Cancel the order if unpaid after 30 minutes" is a *scheduled future state transition*. Three canonical implementations, in order of infrastructure cost:

### PostgreSQL delayed job table

Model the delay as data, not as a sleeping thread:

```sql
CREATE TABLE delayed_jobs (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_type      text NOT NULL,
    business_key  text NOT NULL,                -- e.g. order id
    payload       jsonb NOT NULL,
    status        text NOT NULL DEFAULT 'PENDING',   -- PENDING|PROCESSING|DONE|FAILED
    execute_at    timestamptz NOT NULL,
    locked_until  timestamptz,                  -- crash-recovery lease
    attempts      int NOT NULL DEFAULT 0,
    UNIQUE (job_type, business_key)             -- dedup: no duplicate cancellations
);

-- tiny hot index: only live rows, ordered for the poller
CREATE INDEX delayed_jobs_pending_idx ON delayed_jobs (execute_at, id)
    WHERE status = 'PENDING';

-- recovery index for the reaper query
CREATE INDEX delayed_jobs_expired_idx ON delayed_jobs (locked_until)
    WHERE status = 'PROCESSING';
```

The worker claims with the §8 `SKIP LOCKED` batch query. The business write stays safe with an **atomic conditional update** — never "check then act":

```java
@Transactional
public int cancelIfUnpaid(long orderId) {
    // one statement: no race between "still unpaid?" and "cancel"
    return jdbcClient.sql("""
            UPDATE orders SET status = 'CANCELLED'
            WHERE id = :id AND status = 'PENDING_PAYMENT'
              AND expire_at <= now()
            """)
        .param("id", orderId)
        .update();   // returns 0 if payment won the race — caller does nothing
}
```

A crashed worker leaves `PROCESSING` rows whose `locked_until` has passed; a sweeper requeues them (`UPDATE ... SET status='PENDING' WHERE status='PROCESSING' AND locked_until < now()`).

- **Trade-off**: no new infrastructure, transactional with the domain write (can share the [Outbox](../distributed-data-patterns/concepts.md) transaction); cost is polling load — mitigations below.

### Redis Sorted Set delayed queue

Store `ZADD delayq <execute_at_epoch> <jobref>`; workers claim due entries. Both steps must be **Lua scripts**, never separate commands — anything else races between replicas:

```lua
-- move due jobs atomically to the processing list
local due = redis.call('ZRANGEBYSCORE', KEYS[1], '-inf', ARGV[1], 'LIMIT', 0, ARGV[2])
for _, j in ipairs(due) do
  redis.call('ZREM', KEYS[1], j)
  redis.call('RPUSH', KEYS[2], ARGV[3] .. ':' .. j)  -- owner:jobref for safe ack
end
return due
```

`owner:jobref` lets a worker verify ownership before acknowledging — a recovered worker must not ack a job that was re-queued and claimed by someone else (same fencing principle as §6).

- **Trade-off**: sub-millisecond polling, no DB load for the delay queue itself; but durability is weaker than the DB (configure AOF/`WAIT`), and you must rebuild due jobs on Redis loss. Keep the authoritative state transition in the database.

### RabbitMQ per-message TTL + Dead Letter Exchange

Publish to a *delay* queue with `x-message-ttl`; on expiry the message dead-letters into the real work queue — no poller at all:

```java
@Bean
Queue cancelDelayQueue() {
    return QueueBuilder.durable("orders.cancel.delay")
            .deadLetterExchange("orders.work")
            .deadLetterRoutingKey("orders.cancel")
            .build();                                   // no consumers on this queue
}

void scheduleCancel(long orderId, Duration delay) {
    rabbitTemplate.convertAndSend("orders.delay", "orders.cancel",
            new CancelOrderJob(orderId),
            m -> { m.getMessageProperties()
                     .setExpiration(String.valueOf(delay.toMillis())); return m; });
}
```

- **Failure — head-of-line blocking**: per-queue TTL applies strictly in queue order; a 30-minute message in front blocks a 1-minute message behind it (this is why per-**message** TTL via `setExpiration` is required for heterogeneous delays — and even then RabbitMQ's expired-head check can retain later messages). For mixed delays, use the `rabbitmq-delayed-message-exchange` plugin or a ZSET/DB design.
- **Trade-off**: no polling, broker-managed timing; but expiry is lazy (checked at queue head), the delayed plugin is non-clustered on the exchange, and at-least-once delivery means the consumer still needs the atomic `cancelIfUnpaid` guard. See [RabbitMQ — DLX and TTL](../rabbitmq/concepts.md).

### Keeping polling cheap under load

Whichever store owns the jobs, the polling loop is what can melt the database:

| Technique | What it does |
|---|---|
| Partial index | Index only `status='PENDING'` rows — index stays tiny as DONE rows accumulate |
| Batch claiming (`LIMIT` + `SKIP LOCKED`) | One query claims N jobs; workers never block each other |
| Adaptive polling | Poll fast when the last batch was full, back off when empty |
| Jitter | `interval + random(0..interval)` prevents N replicas polling in lockstep |
| Bounded concurrency | Fixed worker pool (e.g. `ThreadPoolTaskExecutor` core=8) caps DB pressure |
| Short transactions | Claim → process → complete in separate small transactions; never hold row locks across external calls |
| Exponential backoff on `attempts` | `execute_at = now() + base * 2^attempts + jitter` stops poison jobs hot-looping |

The claim step is shared by every polling design — one short transaction per batch, locks released before processing:

```java
// Claim step: one short transaction per batch — locks released before processing
@Transactional(propagation = Propagation.REQUIRES_NEW)
public List<DelayedJob> claimBatch(int batchSize) {
    return jdbcClient.sql("""
            SELECT id, job_type, business_key, payload, attempts
            FROM delayed_jobs
            WHERE status = 'PENDING' AND execute_at <= now()   -- hits the partial index
            ORDER BY execute_at
            LIMIT :batch                                        -- batch claiming
            FOR UPDATE SKIP LOCKED                              -- workers never contend
            """)
        .param("batch", batchSize)
        .query(DelayedJob.class)
        .list();
    // caller marks rows PROCESSING with locked_until — still inside this short tx
}
```

The **short-transaction** boundary is the key detail: `claimBatch` locks rows only for the claim; the actual work runs outside that transaction, each job completing in its own small transaction. Holding row locks across a remote call is how a poller becomes a lock-convoy incident.

For the loop itself there are three designs — pick one, don't combine them:

=== "Simple: sleep loop"

    ```java
    public void pollLoop() {
        long delay = MIN_DELAY_MS;
        while (running) {
            List<DelayedJob> batch = claimBatch(BATCH_SIZE);
            batch.forEach(this::processAndComplete);

            // adaptive: full batch → stay fast; empty → back off toward MAX
            delay = batch.size() == BATCH_SIZE ? MIN_DELAY_MS : Math.min(delay * 2, MAX_DELAY_MS);
            // jitter: each replica desynchronizes so they never hit the DB in lockstep
            Thread.sleep(delay + ThreadLocalRandom.current().nextLong(delay));
        }
    }
    ```

    **Trade-offs:** easiest to write and to reason about, and fine for a low-stakes internal tool. But a sleeping worker thread is unresponsive — shutdown waits for the sleep to end (or you pay for `InterruptedException` plumbing), the interval can't react to an urgent job arriving mid-sleep, and the thread is parked doing nothing. Under a real SLA this is usually the thing you replace, not the thing you ship.

=== "Self-scheduling executor"

    ```java
    // Bounded concurrency: a fixed pool is the upper bound on concurrent DB work
    @Bean
    ThreadPoolTaskExecutor jobWorkerPool() {
        var exec = new ThreadPoolTaskExecutor();
        exec.setCorePoolSize(8);
        exec.setMaxPoolSize(8);
        exec.setQueueCapacity(0);          // no unbounded queue → no hidden backlog
        exec.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        return exec;
    }

    // ThreadPoolTaskScheduler triggers the next claim instead of sleeping a thread
    @Bean
    ThreadPoolTaskScheduler jobPoller() {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);              // the loop is serialized; workers do the work
        return scheduler;
    }

    @EventListener(ApplicationReadyEvent.class)
    void startPolling() {
        scheduleNext(MIN_DELAY_MS);
    }

    void scheduleNext(long delay) {
        long jittered = delay + ThreadLocalRandom.current().nextLong(delay);
        jobPoller().schedule(() -> {
            List<DelayedJob> batch = claimBatch(BATCH_SIZE);
            batch.forEach(job -> jobWorkerPool().execute(() -> processAndComplete(job)));
            scheduleNext(batch.size() == BATCH_SIZE ? MIN_DELAY_MS
                                                    : Math.min(delay * 2, MAX_DELAY_MS));
        }, Instant.now().plusMillis(jittered));
    }
    ```

    **Trade-offs:** the production answer. No thread is parked — the scheduler fires the next claim at the computed instant, so shutdown is immediate, adaptive delay and jitter are just the `schedule` argument, and `awaitTermination` drains in-flight jobs cleanly. `DiscardPolicy` on a zero-capacity pool means a saturated pool drops the *claim attempt*, not the job — the rows stay `PENDING`/`PROCESSING` with `locked_until` and are retried by the next claim or the reaper. Cost: the next interval is committed at schedule time, so a burst of jobs can still wait up to one empty-poll delay (mitigate by scheduling immediately when a batch is full, as above).

=== "Virtual threads + semaphore"

    ```java
    // Java 21: no worker pool at all — one virtual thread per job, semaphore caps DB pressure
    private final Semaphore dbPermits = new Semaphore(8);

    void dispatch(List<DelayedJob> batch) {
        batch.forEach(job -> Thread.ofVirtual().start(() -> {
            try {
                dbPermits.acquire();            // bounded concurrency without a fixed pool
                processAndComplete(job);
            } finally {
                dbPermits.release();
            }
        }));
    }
    ```

    **Trade-offs:** virtual threads are cheap, so you don't size a pool — the semaphore *is* the bound, and blocked jobs cost ~1 KB of stack instead of a platform thread. Caveats: JDK 21+, any `synchronized` block or native call on the path can **pin** the carrier thread and silently recreate the bottleneck, and a semaphore gives weaker observability/fairness than a managed `ThreadPoolTaskExecutor` (no queue metrics, no named threads in dumps unless configured). Prefer the fixed pool when you need back-pressure metrics and pool tuning; prefer virtual threads when job volume is spiky and I/O-bound.

```java
// Retry backoff: a failed job is rescheduled, not retried immediately
jdbcClient.sql("""
        UPDATE delayed_jobs
        SET status = 'PENDING',
            attempts = attempts + 1,
            execute_at = now() + (:base * power(2, LEAST(attempts, 10))) * interval '1 millisecond'
                         + (random() * :base) * interval '1 millisecond'
        WHERE id = :id
        """);
```

### Failure modes all three share

- **Duplicate scheduling**: dedupe at insert (`UNIQUE(job_type, business_key)` or idempotent publisher), not at execution.
- **Fired-but-already-handled**: the atomic conditional update (`WHERE status='PENDING_PAYMENT'`) is the last line of defense — a paid order must never be cancelled even if the job fires late, twice, or after recovery.
- **At-least-once delivery**: every mechanism above can deliver twice; only the conditional write + idempotency key makes the *effect* exactly-once.

---

## Internals

Mathematical proofs, state machines, consensus invariants, and causal vector algorithms.

---

### 1. Mathematical Proof of Quorum Overlap

In a replica group of $N$ nodes, let:
- $W \subseteq \{1, \dots, N\}$ be the write quorum such that $|W| = w$.
- $R \subseteq \{1, \dots, N\}$ be the read quorum such that $|R| = r$.

#### Theorem
If $w + r > N$, then $W \cap R \neq \emptyset$.

#### Proof by Contradiction
Assume $W \cap R = \emptyset$.
Then by the sum rule for disjoint sets:

$$|W \cup R| = |W| + |R| = w + r$$

Since both $W$ and $R$ are subsets of the entire cluster $S$ where $|S| = N$:

$$|W \cup R| \le N$$

Substituting the assumed disjoint sum:

$$w + r \le N$$

This directly contradicts the initial premise that $w + r > N$.
Therefore, $W \cap R \neq \emptyset$.

By the **Pigeonhole Principle**, at least one node belongs to both the write quorum and the read quorum. When paired with monotonic version numbers or version vectors, that overlapping node is guaranteed to return the latest committed state.

---

### 2. Vector Clock Causality Algorithm

A vector clock for a system of $n$ processes is an array of $n$ logical clocks:

$$V = [v_1, v_2, \dots, v_n]$$

Each process $P_i$ maintains local vector $V_i$.

#### State Update Rules

1. **Local Event Rule**: Before process $P_i$ executes a local event:
   $\displaystyle V_i[i] \leftarrow V_i[i] + 1$
2. **Message Send Rule**: Process $P_i$ attaches its current vector $V_i$ to every outgoing message $m$.
3. **Message Receive Rule**: When process $P_j$ receives message $m$ containing vector $V_{\text{msg}}$:
   $\displaystyle \begin{aligned} V_j[k] & \leftarrow \max(V_j[k], V_{\text{msg}}[k]) \quad \forall k \in \{1, \dots, n\} \\ V_j[j] & \leftarrow V_j[j] + 1 \end{aligned}$

#### Causality Comparison Operator

For two vector timestamps $V_A$ and $V_B$:
- **$V_A \le V_B$ (Happened-Before)**:
  $\displaystyle V_A[k] \le V_B[k] \quad \forall k \in \{1, \dots, n\}$
- **$V_A < V_B$ (Strict Causality)**:
  $\displaystyle V_A \le V_B \quad \text{and} \quad V_A \neq V_B$
- **$V_A \parallel V_B$ (Concurrent / Conflict)**:
  $\displaystyle \neg(V_A \le V_B) \quad \text{and} \quad \neg(V_B \le V_A)$

When $V_A \parallel V_B$, the system detects an uncoordinated concurrent update that cannot be automatically ordered and triggers domain-specific conflict resolution (e.g. Git merge, Riak siblings, or CRDT join).

---

### 3. Fencing Token Storage-Layer State Machine

The storage boundary must enforce a monotonically increasing version gate to invalidate delayed requests from expired lock holders:

```mermaid
stateDiagram-v2
    [*] --> Initialized: last_fencing_token = 0

    Initialized --> Validated: Incoming write carries token T > last_fencing_token
    note right of Validated: Token accepted!<br/>last_fencing_token updated to T.<br/>Payload committed to storage.

    Validated --> Validated: Next write carries T_new > T
    note right of Validated: Monotonic progression

    Validated --> Rejected: Delayed write arrives with T_stale <= T
    note left of Rejected: FENCE ENFORCED!<br/>Client was paused by GC or network.<br/>Write rejected with 409 Conflict.
```

#### Storage Invariant
$$\text{Commit}(token, data) \iff token > \text{last\_committed\_token}$$

This check must be executed atomically within the storage layer (via SQL `WHERE token > last_token`, DynamoDB `attribute_exists` conditional expression, or S3 conditional write headers).

---

### 4. Why Two-Phase Commit (2PC) Blocks on Coordinator Failure

Consider a 2PC execution with Coordinator $C$ and Participants $P_1, P_2$.

```mermaid
sequenceDiagram
    participant C as Coordinator
    participant P1 as Participant 1
    participant P2 as Participant 2

    C->>P1: Prepare(tx)
    C->>P2: Prepare(tx)
    P1-->>C: VOTE_COMMIT (P1 enters In-Doubt state)
    P2-->>C: VOTE_COMMIT (P2 enters In-Doubt state)

    Note over C: Coordinator writes COMMIT to WAL.<br/>Coordinator crashes before sending Commit messages!

    Note over P1, P2: P1 and P2 are IN-DOUBT.<br/>They cannot commit (C might have aborted).<br/>They cannot abort (C might have committed).<br/>LOCKS HELD INDEFINITELY!
```

#### The In-Doubt Impossibility Proof
1. In Phase 1, both $P_1$ and $P_2$ vote `VOTE_COMMIT`. By protocol definition, participants surrender autonomy: they may neither abort nor commit unilaterally.
2. The Coordinator decides `COMMIT` and records it in its local log, but immediately crashes before transmitting any `Commit` RPCs.
3. If $P_1$ and $P_2$ communicate among themselves:
   - Both know they voted `VOTE_COMMIT`.
   - Neither knows whether the Coordinator crashed before or after recording `COMMIT` in its local log, or whether it broadcast an `Abort` to an unreachable participant.
4. If $P_1$ unilaterally decides to abort to free its database locks, the recovered Coordinator might wake up and demand `COMMIT`, violating consistency.
5. If $P_1$ unilaterally commits, another participant might have timed out and aborted, violating atomicity.
6. **Conclusion**: Participants **must remain in the In-Doubt state holding locks indefinitely** until the coordinator recovers and reads its log, proving that 2PC is fundamentally an availability-destroying blocking protocol.


## Related

- [Code Review](code-review.md)
- [Solutions](solutions.md)
- [Production](production.md)
- [Interview Questions](questions.md)

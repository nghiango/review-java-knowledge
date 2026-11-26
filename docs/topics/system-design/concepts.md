# System Design Concepts for Senior Backend Engineers

Senior system design evaluates how distributed storage primitives, caching layers, messaging backbones, and network boundaries compose into scalable, fault-tolerant architectures.

---

## 1. Distributed Foundations: CAP, PACELC, and Consistency Models

### The CAP Theorem vs PACELC Theorem
- **CAP Theorem**: In any distributed data store, network partitions ($P$) are inevitable. When a partition occurs, a system must trade off between:
  - **Consistency ($C$)**: Every read receives the most recent write or an error.
  - **Availability ($A$)**: Every non-failing node returns a non-error response, but without guarantee it contains the latest write.
- **PACELC Theorem**: Extends CAP to normal (non-partitioned) operations:
  $$\text{If } \mathbf{P} \text{ (Partition)} \rightarrow \mathbf{A} \lor \mathbf{C}, \quad \text{ELSE} \rightarrow \mathbf{L} \text{ (Latency)} \lor \mathbf{C} \text{ (Consistency)}$$
  - Even when the network is healthy, a system must choose between low latency ($L$) or strong consistency ($C$). For example, MongoDB and DynamoDB default to PA/EL (high availability and low latency, trading off strong consistency for eventual consistency).

### Strong Consistency vs Eventual Consistency
- **Linearizability (Strong Consistency)**: Operations appear to take effect instantaneously on a single virtual copy of data at some point between their invocation and completion.
- **Eventual Consistency**: Replicas converge to identical values given sufficient time without new updates ($t \rightarrow \infty$). Used in DNS, DynamoDB, and asynchronous read replicas.
- **Causal Consistency**: Writes that are causally related must be observed by every node in the same order; concurrent operations without causal relationship may be observed in different orders.

---

## 2. Storage Selection: Relational vs NoSQL vs NewSQL

| Technology | Data Model | Write Storage Engine | Concurrency Model | Best Suited For |
|---|---|---|---|---|
| **PostgreSQL / Aurora** | Relational / Tables | **B-Tree** (in-place updates + WAL) | ACID Transactions, MVCC, Strict constraints | Financial ledgers, order state, complex relational joins. |
| **Redis** | Key-Value / In-Memory | In-memory RAM (RDB/AOF persistence) | Single-threaded atomic execution, Lua scripts | Caching, session stores, rate limiters, flash sale inventory pre-allocation. |
| **Apache Cassandra / ScyllaDB** | Wide-Column / Distributed | **LSM-Tree** (Append-only MemTable $\rightarrow$ SSTables) | Tunable consistency ($W + R > N$), masterless | High-throughput write streams, telemetry, messaging history, activity feeds. |
| **Amazon DynamoDB** | Document / Key-Value | Distributed B-Tree / SSD | Strong or Eventual Consistency, single-partition ACID | Global user profiles, shopping carts, metadata lookups with predictable single-digit ms SLA. |
| **CockroachDB / Spanner** | Distributed SQL (NewSQL) | LSM-Tree / RocksDB | Distributed ACID, Raft consensus, TrueTime | Multi-region strongly consistent relational data without sharding middleware. |

### B-Trees vs LSM-Trees
- **B-Trees (PostgreSQL/MySQL)**: Optimized for **read-heavy workloads**. Data is organized into fixed-size pages on disk. Reads require $O(\log N)$ page traversals. Writes incur random I/O when updating pages in-place, mitigated by write-ahead logging (WAL).
- **Log-Structured Merge-Trees / LSM-Trees (Cassandra/RocksDB)**: Optimized for **write-heavy workloads**. Writes append sequentially to an in-memory `MemTable` and a commit log ($O(1)$ write throughput). When full, the `MemTable` flushes to immutable on-disk `SSTables`. Background compaction processes merge SSTables.

---

## 3. Sharding & Partitioning Strategies

When data volume exceeds the capacity of a single database host, data must be partitioned:

```mermaid
flowchart LR
    subgraph ConsistentHashingRing ["Consistent Hashing Ring with Virtual Nodes"]
        NodeA["Node A (vNode A1, A2, A3)"]
        NodeB["Node B (vNode B1, B2, B3)"]
        NodeC["Node C (vNode C1, C2, C3)"]
    end
    Key["Hash(order_id)"] --> Ring["Position on Ring"]
    Ring --> NodeB
```

### 1. Range-Based Partitioning
- Partitions data by continuous ranges of a key (e.g. User IDs $1-1,000,000$ on Shard 1, $1,000,001-2,000,000$ on Shard 2).
- *Problem*: Creates severe write hot spots if new records are sequential (e.g., auto-incrementing IDs or timestamps all write to the newest shard).

### 2. Hash-Based Partitioning
- Computes `hash(shard_key) % num_shards` to distribute writes uniformly across nodes.
- *Problem*: Adding or removing a shard node requires rehashing and moving almost 100% of data across the cluster ($O(N)$ redistribution).

### 3. Consistent Hashing with Virtual Nodes
- Maps both nodes and keys to a $2^{32} - 1$ circular hash ring.
- A key is stored on the first node encountered moving clockwise around the ring.
- When a node is added or removed, only $K/N$ keys must be relocated (where $K$ is total keys and $N$ is total nodes).
- **Virtual Nodes (vNodes)**: Assigns 100–250 virtual positions per physical server across the ring, preventing hot spots and ensuring uniform balance across heterogeneous physical hardware.

---

## 4. Advanced Caching Topologies & Failure Modes

### Caching Topologies
- **Cache-Aside (Lazy Loading)**: Application reads from cache; on miss, reads from DB and populates cache. Application writes directly to DB and evicts cache key (`@CacheEvict`).
- **Write-Through**: Application writes to cache; cache synchronously writes to DB before returning.
- **Write-Behind (Write-Back)**: Application writes to cache; cache acknowledges immediately and writes to DB asynchronously in batches. High write throughput, but risks data loss on cache crash.

### The Three Critical Caching Failure Modes
1. **Cache Penetration**: Clients request non-existent keys (e.g. `order_id = -9999` or random UUID attacks). Because keys never exist in cache, every request queries the primary DB.
   - *Mitigation*: Cache sentinel `null` values with short TTL ($30-60\text{s}$), or evaluate keys through a **Bloom Filter** before querying the cache or database.
2. **Cache Breakdown (Stampede / Thundering Herd)**: A single high-traffic "hot key" expires while receiving 10,000 requests/sec. All 10,000 requests miss the cache simultaneously and query the database concurrently, crashing the database.
   - *Mitigation*: Mutex locking (e.g. Redisson distributed lock or Spring `sync = true`), or **Probabilistic Early Expiration (XFetch algorithm)** where background threads refresh the key before it expires.
3. **Cache Avalanche**: Hundreds of thousands of cache keys are initialized with the exact same TTL (e.g. 1 hour). When the hour elapses, all keys expire simultaneously, flooding the database.
   - *Mitigation*: Add uniform random jitter to TTLs:
     $$\text{TTL} = \text{base\_ttl} + \text{random\_jitter}(0, 300\text{ seconds})$$

---

## 5. Overview of the 8 Canonical System Design Blueprints

| System | Primary Challenges | Key Architectural Primitives |
|---|---|---|
| **1. URL Shortener** | $100:1$ Read-to-Write ratio, Base62 encoding, hash collisions, 301 vs 302 redirects. | Pre-generated unique ID range allocation (Zookeeper / Snowflake), Redis Cache-Aside, Base62. |
| **2. Payment System** | Absolute zero double-charging, distributed ledger consistency, external PSP timeouts. | Idempotency keys, Transactional Outbox, Double-entry bookkeeping, asynchronous reconciliation engine. |
| **3. Order Management** | Multi-step workflows, distributed rollback, eventual consistency across inventory/shipping. | Saga Pattern (Orchestrator vs Choreography), Dead-Letter Queues, CQRS read views. |
| **4. Notification Engine** | Multi-channel routing (APNs, FCM, SMS, Email), user preference filtering, high throughput. | Priority SQS/Kafka queues, Rate limiting per recipient, Circuit breakers for third-party gateways. |
| **5. Flash Sale Inventory** | 100,000 req/sec peak, single hot inventory row, strict zero-overselling guarantee. | Redis Lua atomic pre-allocation (`DECRBY`), Kafka write buffer, temporary reservation timeouts. |
| **6. Distributed Rate Limiter** | Microsecond evaluation latency, window boundary burst prevention, cluster failure resilience. | Redis Sliding Window Log / Token Bucket via atomic Lua script, fail-open circuit breakers. |
| **7. Large File Processing** | Multi-gigabyte uploads, unreliable client networks, asynchronous video transcoding/indexing. | S3 Presigned URLs, S3 Multipart Upload, S3 EventBridge triggers, distributed worker pools. |
| **8. Hotel / Ticket Booking** | Seat/room contention, temporary holding locks (10 min checkout timer), payment abandonment. | Optimistic locking with version counters, Redis TTL reservation keys, background expiration reapers. |


## Internals

Deep dive into the operational algorithms, consensus protocols, ID generation mechanics, and mathematical invariants powering production distributed systems.

---

### 1. Distributed Transactions: Saga Orchestration vs Two-Phase Commit (2PC)

Why do modern cloud-native architectures abandon Two-Phase Commit (2PC) in favor of Saga Orchestration?

```mermaid
sequenceDiagram
    autonumber
    participant Client as Web Client
    participant Orch as Saga Orchestrator (State Machine)
    participant OrderSvc as Order Service
    participant PaySvc as Payment Service
    participant InvSvc as Inventory Service

    Client->>Orch: Place Order
    Note over Orch: Step 1: Create Pending Order
    Orch->>OrderSvc: CreateOrder(orderId)
    OrderSvc-->>Orch: Order Created (Status: PENDING)

    Note over Orch: Step 2: Reserve Inventory
    Orch->>InvSvc: ReserveStock(orderId, items)
    InvSvc-->>Orch: Stock Reserved

    Note over Orch: Step 3: Charge Payment
    Orch->>PaySvc: ChargeCustomer(orderId, $150)
    Note over PaySvc: Card Declined (Insufficient Funds)
    PaySvc-->>Orch: Payment Failed (DECLINED)

    Note over Orch: Step 4: Compensating Transactions
    Orch->>InvSvc: ReleaseStock(orderId, items)
    InvSvc-->>Orch: Stock Released (Compensated)
    Orch->>OrderSvc: CancelOrder(orderId, reason='PAYMENT_DECLINED')
    OrderSvc-->>Orch: Order Cancelled (Compensated)
    Orch-->>Client: Checkout Failed: Card Declined
```

#### The Fatal Flaws of Two-Phase Commit (2PC)
1. **Synchronous Blocking Protocol**: In 2PC, all participating microservices acquire local database row locks during Phase 1 (Prepare) and **hold those locks open across network boundaries** until the coordinator issues Phase 2 (Commit or Abort).
2. **Coordinator Failure (Single Point of Failure)**: If the coordinator crashes during Phase 2 after nodes vote "Yes", all participants remain locked indefinitely, blocking other transactions and causing connection pool exhaustion.
3. **Incompatibility with External APIs**: Asynchronous cloud services, third-party payment gateways (Stripe/PayPal), and third-party SaaS APIs do not support 2PC or XA prepare phases.

#### Saga Pattern Architecture
Instead of global ACID isolation, a Saga executes a sequence of local transactions:
- **Forward Steps**: Each step updates a local service database and publishes an event or response to the orchestrator.
- **Compensating Transactions**: If a step fails, the orchestrator executes a series of backward compensating transactions to undo preceding mutations (e.g., releasing reserved inventory).
- **The Idempotent Compensation Invariant**: Compensating actions must be **strictly idempotent**. If a network timeout occurs while releasing inventory, the orchestrator retries `ReleaseStock`. The inventory service must handle repeated compensation calls safely without double-releasing stock.

---

### 2. Distributed Unique ID Generation: Snowflake Algorithm Internals

Generating globally unique, 64-bit, time-ordered IDs at a rate of millions per second without database bottlenecks is a cornerstone of distributed design.

```text
 1 bit   41 bits (Millisecond Timestamp)      10 bits (Machine ID)   12 bits (Sequence)
┌─────┬─────────────────────────────────────┬──────────────────────┬───────────────────┐
│  0  │ 01101010101001010101110101010101010 │      0010101101      │   000000000001    │
└─────┴─────────────────────────────────────┴──────────────────────┴───────────────────┘
```

#### Bit Allocation Breakdown
1. **1-bit Sign Bit**: Unused (always 0) to ensure positive 64-bit signed integers in languages like Java (`long`).
2. **41-bit Epoch Timestamp**:
   - Represents milliseconds elapsed since a custom system epoch (e.g., `2026-01-01T00:00:00Z`).
   - Range: $2^{41} \text{ ms} \approx 2,199,023,255,552\text{ ms} \approx 69.7\text{ years}$ of unique timestamps.
3. **10-bit Node / Machine Identifier**:
   - Allows up to $2^{10} = 1,024$ distinct worker nodes or container instances across multiple datacenters.
4. **12-bit Auto-Incrementing Sequence**:
   - Increments per ID generated within the exact same millisecond on that specific machine.
   - Allows $2^{12} = 4,096$ unique IDs **per millisecond per node** ($\approx 4.096\text{ million IDs/sec per node}$).

#### Clock Drift & NTP Backwards Jump Handling
What happens if the system clock synchronizes via NTP and steps backwards by 5 milliseconds?
- Generating an ID with a backwards timestamp would produce duplicate IDs previously generated!
- **Senior Production Mitigation**:
  - The Snowflake generator checks `currentTimestamp < lastTimestamp`.
  - If drift is small ($< 10\text{ms}$), the generator sleeps until `lastTimestamp` is reached.
  - If drift is large ($> 10\text{ms}$), the generator throws an exception or rejects generation, alerting on-call engineers of system clock anomalies.

---

### 3. Database Sharding Internals: Consistent Hashing Mechanics

#### The Hash Ring Algorithm
Consistent hashing maps keys and physical nodes to a circular hash space $[0, 2^{32} - 1]$ using a uniform 32-bit hash function (such as Murmur3):
1. Each physical database server is hashed by its hostname/IP to find its location on the ring.
2. When a record (e.g. `order_id`) is stored, `murmur3(order_id)` is evaluated to place the key on the ring.
3. Moving clockwise from the key position, the record is stored on the first server encountered.

#### Virtual Nodes (vNodes) and Balance Mathematics
- In a naive consistent hashing ring with 3 physical nodes, server positions are unevenly clustered, leading to severe load imbalance where one node may handle 60% of all traffic.
- **Virtual Nodes**: Each physical server is assigned $V$ virtual positions on the ring (e.g. $V = 200$ points per server: `nodeA-v1`, `nodeA-v2`, ..., `nodeA-v200`).
- This distributes partitions uniformly across the hash space:
  $$\text{Standard Deviation of Load} \approx \frac{1}{\sqrt{V}}$$
- When a new physical node is added, it inherits virtual partitions evenly from all existing nodes across the cluster, requiring only $\frac{1}{N+1}$ of total cluster data to be transferred.

---

### 4. Double-Entry Bookkeeping Ledger Mechanics

In financial payment systems, balance fields must never be stored as simple mutable numbers (`UPDATE accounts SET balance = balance - 50`).

#### The Double-Entry Invariant
1. Every financial transaction consists of at least two balanced entries: a **Debit** and a **Credit**.
2. **The Fundamental Accounting Equation**:
   $$\sum \text{Debits} \equiv \sum \text{Credits}$$
3. An account balance is **never updated in place**; it is the derived sum of all historical immutable ledger entries.

#### Ledger Schema & Minor Currency Units
- Never store monetary amounts using floating-point types (`FLOAT`, `DOUBLE`), which introduce binary rounding inaccuracies (e.g. $0.1 + 0.2 = 0.30000000000000004$).
- Store currency as 64-bit integer minor units (e.g. cents for USD, yen for JPY) using `BIGINT` in SQL or `java.math.BigDecimal` / `Long` in Java.

```sql
CREATE TABLE ledger_entries (
    id UUID PRIMARY KEY,
    transaction_id UUID NOT NULL,
    account_id UUID NOT NULL,
    entry_type VARCHAR(10) NOT NULL CHECK (entry_type IN ('DEBIT', 'CREDIT')),
    amount_cents BIGINT NOT NULL CHECK (amount_cents > 0),
    currency VARCHAR(3) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Integrity check: Debits must balance Credits per transaction
CREATE OR REPLACE FUNCTION verify_transaction_balance() RETURNS TRIGGER AS $$
DECLARE
    balance_diff BIGINT;
BEGIN
    SELECT COALESCE(SUM(CASE WHEN entry_type = 'DEBIT' THEN amount_cents ELSE -amount_cents END), 0)
    INTO balance_diff
    FROM ledger_entries
    WHERE transaction_id = NEW.transaction_id;

    IF balance_diff <> 0 THEN
        RAISE EXCEPTION 'Transaction % is unbalanced: debit/credit difference is %', NEW.transaction_id, balance_diff;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
```

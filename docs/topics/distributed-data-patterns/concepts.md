# Distributed Data Concepts

Modern cloud-native applications decompose relational monoliths into autonomous microservices. With separate databases, distributed systems face fundamental data coordination challenges.

## 1. The Fall of Two-Phase Commit (2PC)

Historically, distributed transactions relied on Two-Phase Commit (2PC / XA):

```mermaid
sequenceDiagram
    autonumber
    participant Coord as Transaction Coordinator
    participant DB1 as Database 1 (Orders)
    participant DB2 as Database 2 (Payments)

    Note over Coord: Phase 1: Prepare
    Coord->>DB1: PREPARE (Acquire Row Locks)
    Coord->>DB2: PREPARE (Acquire Row Locks)
    DB1-->>Coord: PREPARED (Vote YES)
    DB2-->>Coord: PREPARED (Vote YES)
    
    Note over Coord: Phase 2: Commit
    Coord->>DB1: COMMIT (Release Locks)
    Coord->>DB2: COMMIT (Release Locks)
    DB1-->>Coord: COMMITTED
    DB2-->>Coord: COMMITTED
```

### Why 2PC Fails in Microservices
1. **The Blocking Problem**: If the coordinator crashes between Phase 1 and Phase 2, participant databases hold row and table locks indefinitely, blocking all other transactions.
2. **Availability Penalty (CAP Theorem)**: Under network partitions, if any single participant or network link is down, the entire transaction must abort. System availability becomes the product of all components ($A_{\text{total}} = A_1 \times A_2 \times \dots \times A_n$).
3. **Monolithic Lock Contention**: Network latency between cloud regions turns sub-millisecond database locks into multi-second distributed bottlenecks.

## 2. The Dual Write Problem

The most common data bug in distributed microservices is attempting to write to both a database and a message broker:

```mermaid
flowchart TD
    App["Application Code"]
    DB[("PostgreSQL DB")]
    Kafka[("Apache Kafka")]

    App -->|1. INSERT Order| DB
    App -->|"2. kafkaTemplate.send()"| Kafka

    subgraph FailureModes["Dual Write Failure Scenarios"]
        F1["Failure A: Kafka call throws exception.<br/>DB rolls back, but what if send() was async?"]
        F2["Failure B: Kafka send succeeds.<br/>Database commit fails! Phantom Kafka event emitted."]
        F3["Failure C: DB commits. Node crashes before Kafka call.<br/>Event lost forever."]
    end
```

Because an RDBMS commit and a network call to Kafka cannot share an atomic transaction boundary, one will inevitably succeed while the other fails, corrupting system consistency.

## 3. The Transactional Outbox Pattern

The Transactional Outbox solves the Dual Write dilemma by converting remote network calls into local database writes:

1. In the **same database transaction**, write the domain entity (`orders`) and insert an event payload into an `outbox_events` table.
2. If the transaction commits, **both** records persist atomically. If the transaction rolls back, **neither** persists.
3. An asynchronous background process (Outbox Publisher or CDC relay) reads the outbox table and dispatches messages to the broker.

### Polling Outbox vs Change Data Capture (CDC)
- **Polling Worker**: Executes periodic SQL queries (`SELECT FOR UPDATE SKIP LOCKED`). Simple to implement; introduces polling database load and slight latency ($100\text{ms} - 1\text{s}$).
- **Change Data Capture (Debezium)**: Tails the database Write-Ahead Log (PostgreSQL WAL / MySQL binlog) directly. Zero database query overhead and sub-millisecond publishing latency.

## 4. The Inbox Pattern & Idempotent Consumer

Because brokers deliver messages **at-least-once**, network timeouts and consumer rebalances guarantee that duplicate events will arrive. The Inbox Pattern ensures consumer idempotency:

```mermaid
flowchart LR
    Kafka["Kafka Consumer"] -->|1. Event Delivered| Worker["Consumer Service"]
    subgraph LocalTX["Single Local DB Transaction"]
        Worker -->|2. INSERT ON CONFLICT DO NOTHING| Inbox[("inbox_messages Table")]
        Worker -->|3. If Insert Succeeded: Mutate State| Business[("inventory Table")]
    end
```

If the event ID already exists in `inbox_messages`, the transaction skips business logic and safely acknowledges the message to Kafka.

## 5. The Saga Pattern

A Saga coordinates long-running business transactions spanning multiple microservices as a sequence of local transactions:

$$T_1, T_2, T_3, \dots, T_n$$

If step $T_i$ fails, the Saga executes compensating transactions in reverse order:

$$C_{i-1}, C_{i-2}, \dots, C_1$$

### Orchestration vs Choreography
- **Choreography**: Services publish events; other services listen and react. Decentralized and loosely coupled, but complex to monitor and prone to cyclical event loops.
- **Orchestration**: A central coordinator state machine explicitly invokes commands on participant services and manages compensation workflows. Easier to trace, monitor, and test.

### The Pivot Transaction
- **Compensatable Transactions**: Steps before the pivot that can be rolled back via compensating actions.
- **Pivot Transaction**: The point of no return (e.g. executing the credit card charge). Once the pivot commits, the Saga cannot be aborted.
- **Retryable Transactions**: Steps after the pivot (e.g. sending confirmation email). These must be guaranteed to succeed eventually through retries.


## Internals

Understanding internal locking mechanisms, WAL parsing engines, and deduplication indexes is vital for building robust data pipelines.

### 1. Outbox Table Schema & SKIP LOCKED Concurrency

When deploying multiple instances of an Outbox Publisher worker, naive queries (`SELECT * FROM outbox_events WHERE status = 'PENDING'`) result in lock contention, deadlocks, and duplicate processing.

#### The PostgreSQL `FOR UPDATE SKIP LOCKED` Solution
In PostgreSQL and MySQL 8+, `FOR UPDATE SKIP LOCKED` allows workers to lock a batch of rows while skipping any rows currently locked by other concurrent transactions:

```sql
SELECT id, aggregate_type, aggregate_id, event_type, payload, status, created_at
FROM outbox_events
WHERE status = 'PENDING'
ORDER BY created_at ASC
LIMIT 50
FOR UPDATE SKIP LOCKED;
```

```mermaid
flowchart TD
    subgraph OutboxTable["outbox_events Rows"]
        R1["Row 1: PENDING (Locked by Pod 1)"]
        R2["Row 2: PENDING (Locked by Pod 1)"]
        R3["Row 3: PENDING (Locked by Pod 2)"]
        R4["Row 4: PENDING (Available)"]
    end
    Pod1["Worker Pod 1"] -->|Locks| R1
    Pod1 -->|Locks| R2
    Pod2["Worker Pod 2 (Skips 1,2)"] -->|Locks| R3
    Pod3["Worker Pod 3 (Skips 1,2,3)"] -->|Locks| R4
```

#### Table Bloat & Partitioning
Continually inserting, updating, and deleting rows in the outbox table creates severe PostgreSQL MVCC dead-tuple bloat. 
**Production Best Practice**: Do not `DELETE` row-by-row. Instead:
1. Use declarative table partitioning by day: `CREATE TABLE outbox_events (...) PARTITION BY RANGE (created_at);`
2. Run a daily cron job that drops old partitions via DDL: `DROP TABLE outbox_events_2026_09_14;` (instant $O(1)$ disk reclamation without vacuum overhead).

### 2. Change Data Capture (CDC) with Debezium Internals

Change Data Capture (CDC) eliminates polling queries entirely by reading the database transaction log directly:

```mermaid
flowchart LR
    App["Application"] -->|1. SQL INSERT| PG[("PostgreSQL")]
    PG -->|2. Append to WAL| WAL[("Write-Ahead Log (WAL)")]
    subgraph DebeziumEngine["Debezium / Kafka Connect"]
        Plugin["pgoutput Logical Decoding Plugin"]
        ReplicationSlot["Replication Slot (Tracks LSN)"]
    end
    WAL --> Plugin
    Plugin --> ReplicationSlot
    ReplicationSlot -->|3. Produce JSON / Avro| Kafka[("Kafka Topic")]
```

#### Logical Decoding & Log Sequence Numbers (LSN)
- PostgreSQL's `pgoutput` plugin decodes physical WAL binary records into structured row change events (`op: 'c'` for create, `'u'` for update).
- The **Replication Slot** maintains a committed `confirmed_flush_lsn`. As Kafka acknowledges records, Debezium advances the LSN. If Debezium crashes, it resumes streaming exactly from the last unconfirmed LSN without missing a single database change.

### 3. Inbox Deduplication Index Mechanics

The Inbox Pattern relies on atomic relational constraints to ensure exactly-once side effects:

```sql
CREATE TABLE inbox_messages (
    message_id VARCHAR(64) NOT NULL,
    consumer_group VARCHAR(64) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (message_id, consumer_group)
);
```

#### Atomic Lease Acquisition
```sql
INSERT INTO inbox_messages (message_id, consumer_group, processed_at)
VALUES ('evt-123', 'inventory-consumer', NOW())
ON CONFLICT (message_id, consumer_group) DO NOTHING;
```
- In PostgreSQL, `INSERT ... ON CONFLICT DO NOTHING` returns `UPDATE 1` if the row was successfully inserted (first delivery), or `UPDATE 0` if the unique key conflicted.
- This provides an atomic test-and-set primitive in a single round-trip without acquiring explicit row locks or risking race conditions across parallel threads.

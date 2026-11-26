# Database / SQL Core Concepts

## 1. Relational Modeling and Normalization

Database normalization organizes relational schema to reduce data redundancy and eliminate update/delete anomalies while maintaining data integrity.

```mermaid
flowchart LR
    Unnorm["Unnormalized Data"] -->|Atomic Columns| NF1["1NF: First Normal Form"]
    NF1 -->|Remove Partial PK Deps| NF2["2NF: Second Normal Form"]
    NF2 -->|Remove Transitive Deps| NF3["3NF: Third Normal Form"]
    NF3 -->|Strict Determinants| BCNF["Boyce-Codd Normal Form"]
```

| Normal Form | Rule | Anomaly Eliminated |
|---|---|---|
| **1NF** | Every column must hold atomic (scalar) values; no repeating groups or arrays. | Redundant multi-value parsing. |
| **2NF** | In 1NF, and every non-key attribute is fully functionally dependent on the entire primary key (relevant for composite PKs). | Partial key update anomalies. |
| **3NF** | In 2NF, and no non-key attribute depends transitively on the primary key ($X \to Y \to Z$). | Transitive redundancy and update discrepancies. |
| **BCNF** | For every non-trivial functional dependency $X \to Y$, $X$ must be a superkey. | Overlapping candidate key anomalies. |

> [!TIP]
> **Intentional Denormalization:** While OLTP transactional schemas favor 3NF/BCNF, read-heavy reporting systems and high-throughput microservices selectively denormalize (e.g. duplicating `customer_name` onto `orders`) to eliminate multi-table joins.

---

## 2. B-Tree Indexing and Multi-Column Rules

A B-Tree (Balanced Tree) maintains sorted keys across fixed-size disk pages (8 KB in PostgreSQL), providing $O(\log N)$ search, insert, and delete complexity.

```mermaid
flowchart TD
    Root["Root Node Page (Range [-∞, 100], [100, 500], [500, +∞])"]
    Branch1["Branch Page A"]
    Branch2["Branch Page B"]
    Branch3["Branch Page C"]
    Leaf1["Leaf Page 1 -> Heap Tuples (TID)"]
    Leaf2["Leaf Page 2 -> Heap Tuples (TID)"]
    Leaf3["Leaf Page 3 -> Heap Tuples (TID)"]

    Root --> Branch1
    Root --> Branch2
    Root --> Branch3
    Branch1 --> Leaf1
    Branch2 --> Leaf2
    Branch3 --> Leaf3
```

### The Leftmost Prefix Rule for Composite Indexes
When creating a composite index `(colA, colB, colC)`:
- Queries with `WHERE colA = ?` $\to$ **Uses Index**
- Queries with `WHERE colA = ? AND colB = ?` $\to$ **Uses Index**
- Queries with `WHERE colA = ? AND colB = ? AND colC = ?` $\to$ **Uses Index**
- Queries with `WHERE colB = ?` (without `colA`) $\to$ **Cannot use index directly for seek** (violates leftmost prefix rule)

### The Equality-Then-Range Index Design Rule
Structure multi-column indexes in three distinct stages:
1. **Equality columns first:** Columns matched with exact `=` filters (`tenant_id = :id`).
2. **Range or Sort columns second:** Columns evaluated via `<`, `>`, `BETWEEN`, or `ORDER BY` (`created_at DESC`).
3. **Payload / Covering columns third:** Columns fetched in `SELECT` using `INCLUDE (...)`.

---

## 3. Covering, Partial, and Functional Indexes

### Covering Index (Index-Only Scan)
A covering index contains all columns requested by a query, allowing the database to return results directly from the B-tree leaf pages without fetching table heap pages:
```sql
CREATE INDEX idx_orders_customer_covering ON orders(customer_id) INCLUDE (order_number, total_amount);
```

### Partial Index
Indexes only a filtered subset of rows matching a constant predicate, reducing disk space and write overhead:
```sql
-- Indexes only unfulfilled orders (e.g. 1% of total table volume)
CREATE INDEX idx_unfulfilled_orders ON orders(created_at) WHERE status IN ('PENDING', 'PROCESSING');
```

### Functional / Expression Index
Indexes computed expression results to support fast lookups on transformed columns:
```sql
CREATE INDEX idx_users_lower_email ON users(LOWER(email));
```

---

## 4. SQL Join Algorithms

When resolving joins (`INNER JOIN`, `LEFT OUTER JOIN`, `FULL JOIN`), the query planner chooses between three core physical algorithms:

| Join Algorithm | Mechanism | Best Suited For |
|---|---|---|
| **Nested Loop Join** | For each outer row, looks up matching inner rows via an index scan. | Small outer dataset with an indexed inner table. |
| **Hash Join** | Builds an in-memory hash table on the smaller relation, then scans the larger relation probing the hash table. | Medium/Large datasets with equality join predicates (`=`). |
| **Merge Join** | Both inputs are sorted on the join key, then scanned sequentially in parallel like a merge sort. | Large datasets where both inputs are already sorted (e.g. by B-tree index). |

---

## 5. ACID Properties and Isolation Levels

### ACID Guarantees:
- **Atomicity:** All modifications in a transaction are applied, or none are (enforced via WAL undo/redo records).
- **Consistency:** Database transitions only between valid states conforming to schema constraints, foreign keys, and unique checks.
- **Isolation:** Concurrent transactions execute without interfering with one another's intermediate state.
- **Durability:** Committed transactions survive system crashes or power outages (enforced via WAL `fsync` to persistent storage).

### Isolation Levels and ANSI SQL Anomalies:

| Isolation Level | Dirty Read | Non-Repeatable Read | Phantom Read | Write Skew |
|---|---|---|---|---|
| **READ UNCOMMITTED** | Possible *(not in PG)* | Possible | Possible | Possible |
| **READ COMMITTED** *(Default)* | **Prevented** | Possible | Possible | Possible |
| **REPEATABLE READ** | **Prevented** | **Prevented** | **Prevented in PG** | Possible |
| **SERIALIZABLE** | **Prevented** | **Prevented** | **Prevented** | **Prevented** |

---

## 6. Pagination Patterns: OFFSET vs Keyset

```mermaid
flowchart TD
    subgraph Offset["OFFSET Pagination: O(N) Complexity"]
        O_Scan["Scans and sorts 500,020 rows off disk"] --> O_Discard["Discards 500,000 rows"] --> O_Return["Returns 20 rows"]
    end

    subgraph Keyset["Keyset / Seek Pagination: O(1) Complexity"]
        K_Seek["Seeks directly to B-Tree leaf where (created_at, id) < cursor"] --> K_Return["Returns 20 rows immediately"]
    end
```

### Why Keyset Pagination Wins:
1. **Constant Execution Time:** Execution time is independent of page depth (page 1 and page 10,000 execute in $< 1\text{ms}$).
2. **Zero Drift:** Inserting new records while a user browses does not shift item positions or cause duplicate/missed entries.


## Internals

### 1. PostgreSQL MVCC Architecture

PostgreSQL implements Multi-Version Concurrency Control (MVCC) to ensure **readers never block writers, and writers never block readers**.

```mermaid
flowchart TD
    subgraph HeapPage["8 KB Table Heap Page"]
        Item1["Tuple Header (xmin: 100, xmax: 105) -> Tuple Data V1"]
        Item2["Tuple Header (xmin: 105, xmax: 0)   -> Tuple Data V2 (Current)"]
    end

    TX102["Transaction 102 Snapshot (sees Tuple V1)"] --> Item1
    TX106["Transaction 106 Snapshot (sees Tuple V2)"] --> Item2
```

#### Tuple Header Metadata:
- **`xmin`:** The Transaction ID (TXID) of the transaction that inserted this tuple version.
- **`xmax`:** The TXID of the transaction that updated or deleted this tuple (or `0` if alive and unmodified).
- **`t_ctid`:** Physical pointer `(page_number, tuple_index)` pointing to the latest version of this row.

#### Update Mechanism:
When an `UPDATE` executes, PostgreSQL does not modify the existing row in place. Instead, it:
1. Writes the new tuple version to the heap page with `xmin = current_txid` and `xmax = 0`.
2. Updates the old tuple's header setting `xmax = current_txid` and `t_ctid = pointer_to_new_tuple`.
3. Inserts new index entries pointing to the new tuple.

---

### 2. Write-Ahead Logging (WAL) and Buffer Management

To ensure Durability ($D$ in ACID) without forcing expensive random disk writes on every commit, PostgreSQL uses Write-Ahead Logging (WAL).

```mermaid
sequenceDiagram
    autonumber
    participant App as Spring Boot Application
    participant Buffer as Shared Buffers (RAM)
    participant WAL as WAL Buffer & Disk
    participant Disk as Data Files (Table Heap)

    App->>Buffer: UPDATE account SET balance = 50
    Note over Buffer: Page dirtied in memory
    App->>WAL: Append WAL Record (LSN: 5042)
    App->>WAL: COMMIT -> WAL fsync to disk
    WAL-->>App: Commit Acknowledged (Instantaneous)
    Note over Buffer,Disk: Asynchronous Checkpointer flushes dirty pages to Data Files
```

#### Key Components:
1. **Shared Buffers:** In-memory cache of 8 KB database pages.
2. **WAL Writer:** Flushes sequential log records to disk upon transaction commit (`fsync`).
3. **Checkpointer:** Periodically writes dirtied pages from shared buffers to persistent table data files.

---

### 3. Autovacuum and Bloat Remediation

Because `UPDATE` and `DELETE` operations create obsolete tuple versions, dead tuples accumulate on disk.

```mermaid
flowchart TD
    DeadTuples["Dead Tuples in 8KB Pages"] --> Vacuum["Autovacuum Daemon"]
    Vacuum --> FSM["Free Space Map (Marks space reusable for new INSERTs)"]
    Vacuum --> VM["Visibility Map (Enables Index-Only Scans)"]
    Vacuum --> Freeze["TXID Freeze (Prevents 2-Billion Transaction Wraparound)"]
```

#### Table & Index Bloat:
- **Table Bloat:** Dead space inside table heap pages that cannot be returned to the OS.
- **Remediation:**
  - `REINDEX CONCURRENTLY index_name;` — Rebuilds indexes online with zero read/write locks.
  - `pg_repack` — Reorganizes entire tables online without locking table access.

---

### 4. Relational Lock Matrix

PostgreSQL manages concurrency using a multi-level locking hierarchy:

```mermaid
classDiagram
    class TableLocks {
        ACCESS SHARE (SELECT)
        ROW SHARE (SELECT FOR UPDATE)
        ROW EXCLUSIVE (INSERT/UPDATE/DELETE)
        SHARE ROW EXCLUSIVE
        ACCESS EXCLUSIVE (ALTER TABLE/DROP)
    }
    class RowLocks {
        FOR UPDATE (Exclusive)
        FOR NO KEY UPDATE
        FOR SHARE (Shared)
        FOR KEY SHARE
    }
```

#### Conflict Matrix:
- `ACCESS EXCLUSIVE` (acquired by `ALTER TABLE`, `DROP TABLE`, `VACUUM FULL`) blocks **all** queries, including basic `SELECT` statements.
- `SELECT ... FOR UPDATE` acquires a `ROW SHARE` table lock and an exclusive row lock on targeted rows.
- `SELECT ... FOR UPDATE SKIP LOCKED` instructs the engine to bypass currently locked rows and return only unlocked rows immediately, enabling lock-free distributed worker queues.

---

### 5. Decoding `EXPLAIN (ANALYZE, BUFFERS)`

Understanding query execution plans is essential for senior engineers:

```text
Bitmap Heap Scan on audit_logs  (cost=12.45..342.10 rows=45 width=128) (actual time=0.082..0.312 rows=50 loops=1)
  Recheck Cond: (tenant_id = 'acme'::text)
  Filter: (created_at >= '2026-01-01'::timestamptz)
  Buffers: shared hit=42 read=3
  ->  Bitmap Index Scan on idx_audit_tenant_created  (cost=0.00..12.44 rows=120) (actual time=0.045..0.045 rows=50 loops=1)
        Index Cond: (tenant_id = 'acme'::text)
        Buffers: shared hit=3
Planning Time: 0.150 ms
Execution Time: 0.354 ms
```

#### Metrics Explained:
- `cost=12.45..342.10`: Estimated startup cost and total cost in arbitrary disk-page fetch units.
- `actual time=0.082..0.312`: Real clock time in milliseconds to return first and last rows.
- `shared hit=42`: 42 database pages (336 KB) were retrieved directly from RAM (`shared_buffers`).
- `read=3`: 3 database pages (24 KB) had to be read from physical disk storage.

---

### 6. HikariCP Connection Pool Sizing Formula

Configuring oversized database connection pools is a primary cause of production database CPU thrashing.

$$\text{connections} = ((\text{CPU Cores} \times 2) + \text{effective\_spindle\_count})$$

For an 8-core database server with SSD storage:

$$\text{pool size} = ((8 \times 2) + 1) = 17 \text{ connections}$$

> [!IMPORTANT]
> A pool of 17 connections handling requests quickly will yield higher transactions-per-second (TPS) than a pool of 300 connections competing for CPU time slices and disk bandwidth.

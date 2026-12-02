# Database / SQL Core Concepts

## 1. Relational Modeling and Normalization

Normalization reduces redundant facts and the risk of inconsistent updates. Start with the business rules. A functional dependency such as `course_id → course_title` means that any two rows with the same course ID must have the same title. Sample rows can show why a dependency matters, but the business rules determine whether it holds.

A **candidate key** is a minimal set of columns that uniquely identifies a row. A **superkey** is any set that uniquely identifies a row, including a candidate key plus extra columns. A **prime attribute** belongs to at least one candidate key.

| Normal form | What to check |
|---|---|
| **1NF** | Each cell holds one value for its attribute, with no repeating groups. |
| **2NF** | The table is in 1NF and no non-prime attribute depends on a proper subset of any candidate key. |
| **3NF** | For every nontrivial dependency `X → A`, either `X` is a superkey or `A` is prime. |
| **BCNF** | For every nontrivial dependency `X → A`, `X` must be a superkey. |

A dependency `X → A` is nontrivial when `A` is outside `X`.

### 1NF — One course per enrollment row

=== "Violates 1NF"

    | student_id | course_ids |
    |---|---|
    | S1 | SQL, Java |

    The cell packs two separate enrollments into one value. Removing Java requires editing the list, and a foreign key on the cell cannot validate each course ID individually.

=== "Satisfies 1NF"

    | student_id | course_id |
    |---|---|
    | S1 | SQL |
    | S1 | Java |

    Store one enrollment per row. Use `(student_id, course_id)` as the key when a student can enroll in a course once.

### 2NF — Course title depends on only part of the key

=== "Violates 2NF"

    | student_id | course_id | course_title | grade |
    |---|---|---|---|
    | S1 | SQL | SQL Basics | A |
    | S2 | SQL | SQL Basics | B |

    The candidate key is `(student_id, course_id)`. The grade depends on the pair, while `course_id → course_title` uses only part of the key. Renaming the course requires updating every enrollment row for SQL.

=== "Satisfies 2NF"

    | Table | Columns | Example rows |
    |---|---|---|
    | Enrollment | **student_id**, **course_id**, grade | (S1, SQL, A), (S2, SQL, B) |
    | Course | **course_id**, course_title | (SQL, SQL Basics) |

    Bold columns form each table's key. `Enrollment.course_id` references `Course`. The course title is stored once, and each grade still depends on the full enrollment key.

### 3NF — Department name depends on another non-key column

=== "Violates 3NF"

    | course_id | department_id | department_name |
    |---|---|---|
    | SQL | CS | Computer Science |
    | Java | CS | Computer Science |

    The only candidate key is `course_id`, so there is no partial key dependency. The chain `course_id → department_id → department_name` violates 3NF because `department_id` is not a superkey and `department_name` is not prime. Renaming the department requires updating several courses.

=== "Satisfies 3NF"

    | Table | Columns | Example rows |
    |---|---|---|
    | Course | **course_id**, department_id | (SQL, CS), (Java, CS) |
    | Department | **department_id**, department_name | (CS, Computer Science) |

    `Course.department_id` references `Department`. Each fact depends on the key of the table where it is stored.

### BCNF — A prime attribute can still depend on a non-superkey

=== "Satisfies 3NF, violates BCNF"

    Each instructor teaches one course, and each student has one instructor per course.

    | student_id | course_id | instructor_id |
    |---|---|---|
    | S1 | SQL | I1 |
    | S2 | SQL | I1 |
    | S1 | Java | I2 |

    The candidate keys are `(student_id, course_id)` and `(student_id, instructor_id)`. The dependency `instructor_id → course_id` passes 3NF because `course_id` is prime. It fails BCNF because an instructor can teach many students, so `instructor_id` alone cannot identify an enrollment.

=== "Satisfies BCNF"

    | Table | Columns | Example rows |
    |---|---|---|
    | InstructorCourse | **instructor_id**, course_id | (I1, SQL), (I2, Java) |
    | StudentInstructor | **student_id**, **instructor_id** | (S1, I1), (S2, I1), (S1, I2) |

    Each instructor's course is stored once. Joining on `instructor_id` reconstructs the enrollment rows. Enforcing one instructor per student and course now requires checking across both tables, since neither table contains that pair.

!!! tip "Intentional denormalization"

    Storing a copy of a customer's current name on each order can save a join on a frequent read path. It also means a rename must update every copy, or readers may see stale names.

[Practice the normalization interview question](questions.md#what-are-database-normal-forms-1nf-2nf-3nf-bcnf-and-when-should-you-intentionally-denormalize).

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

Suppose a transaction feed shows two rows per page, newest first. Both methods use
`ORDER BY created_at DESC, id DESC`. The unique `id` breaks ties when two transactions
share a timestamp. All timestamps below are on the same day.

| Position | id | created_at |
|---|---|---|
| 1 | 105 | 10:03 |
| 2 | 104 | 10:02 |
| 3 | 103 | 10:02 |
| 4 | 102 | 10:01 |
| 5 | 101 | 10:00 |

### Fetch the first two pages

=== "OFFSET"

    - **Page 1** uses `LIMIT 2 OFFSET 0` and returns **105, 104**.
    - **Page 2** uses `LIMIT 2 OFFSET 2`, skips the first two rows in the current result, and returns **103, 102**.

    The offset is `(page_number − 1) × page_size`, so a client can jump directly to a page number.

=== "Keyset"

    - **Page 1** uses `LIMIT 2` and returns **105, 104**. Save the last row's sort values, **(10:02, 104)**, as the cursor.
    - **Page 2** uses `WHERE (created_at, id) < (:cursorCreatedAt, :cursorId)` with the same ordering and `LIMIT 2`. It returns **103, 102**.

    Row **103** qualifies because it has the same timestamp as the cursor and a smaller ID.
    Filtering on `created_at < :cursorCreatedAt` alone would skip it. Use **(10:01, 102)** as
    the cursor for the following page.

### Insert a row between requests

After page 1 returns **105, 104**, transaction **106** arrives at **10:04**. The order is now
**106, 105, 104, 103, 102, 101**.

| Page 2 request | Returned IDs | Why |
|---|---|---|
| `LIMIT 2 OFFSET 2` | **104, 103** | Skips 106 and 105. The client sees 104 twice. |
| Keyset after **(10:02, 104)** | **103, 102** | Resumes strictly after the saved sort values. Refreshing from page 1 picks up 106. |

The cursor anchors the next request to a sort position. Rows inserted beyond that position
can appear on later pages, and changes to a row's sort values can cause skips or duplicates
across requests.

### Cost and trade-offs

With a matching B-tree index, `LIMIT 20 OFFSET 500000` still walks past 500,000 qualifying
rows before returning 20. A keyset query with an index on `(created_at DESC, id DESC)` can
seek to the cursor and read the next rows. The work depends on the index and filters, while
the number of rows on earlier pages does not determine how far the query must scan.

OFFSET suits small result sets and page-number navigation. Keyset suits sequential browsing
through large feeds and requires a cursor for each continuation. See the
[transaction pagination implementation](solutions.md#3-deep-offset-pagination-solution) for an account-scoped keyset query.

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

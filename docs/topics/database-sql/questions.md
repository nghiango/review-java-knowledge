# Database / SQL Interview Questions & Answers

<!-- --8<-- [start:basic] -->
## Basic

### What are database Normal Forms (1NF, 2NF, 3NF, BCNF) and when should you intentionally denormalize?

??? question "Reveal answer"
    - **1NF:** Atomic values, no repeating groups.
    - **2NF:** 1NF + No partial dependencies on composite primary keys.
    - **3NF:** 2NF + No transitive dependencies on non-key attributes.
    - **BCNF:** Strict 3NF where every determinant is a candidate key.
    
    Intentional denormalization duplicates data across tables to eliminate expensive multi-table joins in high-volume read workloads, trading storage and write complexity for query latency.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q01RelationalNormalization.java"
        ```

### How does a B-Tree index work internally and why is its search complexity $O(\log N)$?

??? question "Reveal answer"
    A B-Tree stores sorted keys in balanced multi-level 8 KB pages (root, branch, leaf). Searching starts at the root page, performs binary search to find the appropriate child branch pointer, and traverses down to the leaf page containing Tuple Identifiers (TIDs). A 3-level tree with fan-out of 500 can index over 125 million rows in just 3 page reads.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q02BTreeIndexInternals.java"
        ```

### What is the Leftmost Prefix Rule for composite indexes?

??? question "Reveal answer"
    A composite index `(A, B, C)` can only be used for direct range and equality lookups if the query's `WHERE` clause filters on the leading (leftmost) column `A`. Filtering on `B` or `C` alone cannot traverse the B-Tree root and branch hierarchy directly, forcing full index scans or sequential scans.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q03CompositeIndexLeftmostRule.java"
        ```

### What is a Covering Index (Index-Only Scan) and how does index selectivity affect plan selection?

??? question "Reveal answer"
    A covering index contains all columns requested by a query (using `CREATE INDEX ... INCLUDE (...)`). The database retrieves data entirely from B-Tree leaf pages without touching the heap table pages. When selectivity is high (matching $< 5\%$ of rows), the planner chooses Index Scans; when selectivity is low, it chooses Sequential Scans to minimize random I/O.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q04CoveringIndexSelectivity.java"
        ```

### When should you use Partial Indexes and Functional/Expression Indexes?

??? question "Reveal answer"
    - **Partial Index:** Indexes rows matching a predicate (`WHERE status = 'PENDING'`). Ideal when only a small fraction of rows are actively queried, drastically reducing index size and write overhead.
    - **Functional Index:** Indexes the evaluated result of a function (`LOWER(email)`), enabling fast indexed lookups on case-insensitive or transformed columns.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q05PartialAndFunctionalIndexes.java"
        ```

### How do you interpret an `EXPLAIN (ANALYZE, BUFFERS)` execution plan?

??? question "Reveal answer"
    `EXPLAIN` estimates query costs, while `ANALYZE` actually executes the query to output real elapsed execution time and row counts. `BUFFERS` reports I/O activity: `shared hit` indicates 8 KB pages retrieved directly from RAM (`shared_buffers`), while `read` indicates physical disk reads.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q06ExplainAnalyzeBuffers.java"
        ```
<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate

### Compare the three physical SQL join algorithms (Nested Loop, Hash Join, Merge Join).

??? question "Reveal answer"
    - **Nested Loop:** Iterates over the outer table and seeks inner table rows via an index. Best for small outer datasets with indexed inner keys.
    - **Hash Join:** Hashes the smaller relation in memory, then streams the larger relation to probe matching keys. Best for large unindexed equality joins.
    - **Merge Join:** Scans two pre-sorted relations simultaneously in linear time. Best when both datasets are already sorted by B-Tree indexes.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q07SqlJoinAlgorithms.java"
        ```

### How do relational storage engines implement ACID guarantees?

??? question "Reveal answer"
    - **Atomicity & Durability:** Implemented via Write-Ahead Logging (WAL) and commit log records (`fsync` to disk).
    - **Consistency:** Enforced by constraint checks, schema rules, and foreign key validations.
    - **Isolation:** Implemented via Multi-Version Concurrency Control (MVCC) snapshot isolation and relational row/table locks.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q08AcidGuarantees.java"
        ```

### What are the four database isolation levels and their corresponding anomalies?

??? question "Reveal answer"
    - **READ UNCOMMITTED:** Subject to Dirty Reads, Non-Repeatable Reads, and Phantoms.
    - **READ COMMITTED (Default in PG):** Prevents Dirty Reads; subject to Non-Repeatable Reads and Phantoms.
    - **REPEATABLE READ:** Prevents Dirty, Non-Repeatable, and Phantom Reads in PostgreSQL via transaction start snapshots; subject to Write Skew.
    - **SERIALIZABLE:** Prevents all anomalies including Write Skew via Serializable Snapshot Isolation (SSI).

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q09IsolationAnomalies.java"
        ```

### How does PostgreSQL MVCC work and why is Autovacuum essential?

??? question "Reveal answer"
    PostgreSQL attaches `xmin` (creating TXID) and `xmax` (deleting/updating TXID) to every row header. Updating a row writes a new tuple version without in-place mutation. Autovacuum reclaims space occupied by dead tuples, updates the Free Space Map and Visibility Map, and prevents the 2-billion Transaction ID wraparound catastrophe.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q10MvccAndVacuumInternals.java"
        ```

### How does the relational locking hierarchy operate in PostgreSQL?

??? question "Reveal answer"
    Locks exist at row, table, and advisory levels. `ACCESS SHARE` (acquired by `SELECT`) conflicts only with `ACCESS EXCLUSIVE` (acquired by `ALTER TABLE` / `DROP TABLE`). `ROW EXCLUSIVE` (acquired by `UPDATE`/`DELETE`) conflicts with table-level share locks. `SELECT ... FOR UPDATE` acquires row-level exclusive locks.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q11LockingHierarchy.java"
        ```

### How does PostgreSQL detect deadlocks and how do you prevent them?

??? question "Reveal answer"
    When a lock wait exceeds `deadlock_timeout` (default: 1 second), PostgreSQL analyzes the active Wait-For Graph. If a directed cycle is found, it aborts one transaction with SQLSTATE `40P01`. Prevent deadlocks by enforcing **canonical resource ordering** (e.g. always acquiring locks in ascending primary key order).

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q12DeadlockDetectionAndResolution.java"
        ```

### What is the difference between `SELECT FOR UPDATE`, `NOWAIT`, and `SKIP LOCKED`?

??? question "Reveal answer"
    - `FOR UPDATE`: Blocks until the locked row is released.
    - `FOR UPDATE NOWAIT`: Fails immediately with error `55P03` if the row is already locked.
    - `FOR UPDATE SKIP LOCKED`: Bypasses currently locked rows and returns the next available unlocked rows immediately, enabling lock-free distributed worker queues.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q13SelectForUpdateSkipLocked.java"
        ```

### What are PostgreSQL Advisory Locks and when are they used?

??? question "Reveal answer"
    Advisory locks are application-defined locks identified by 64-bit integer keys. They exist independently of table data. Session-level advisory locks remain active until explicitly unlocked or connection closure; transaction-level advisory locks (`pg_advisory_xact_lock`) release automatically on commit/rollback. Used for distributed schedulers, singleton jobs, and Flyway migration coordination.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q14AdvisoryLocks.java"
        ```

### What are the internal differences and trade-offs between PostgreSQL GIN and GiST indexes?

??? question "Reveal answer"

    **Short Answer:** GIN (Generalized Inverted Index) decomposes composite values into individual elements, mapping each element to a posting list of row IDs; ideal for JSONB containment (`@>`), arrays, and full-text search. GiST (Generalized Search Tree) is a balanced tree of lossy bounding boxes; ideal for geometric coordinates, range types, and nearest-neighbor search.

    **Internal Mechanism:** GIN maintains a B-Tree of distinct element keys with posting trees/lists; writes incur write amplification updating multiple posting lists. GiST uses lossy node predicates (`consistent`), checking matches and re-checking heap tuples via lossy index scans.

    **Common Mistake:** Using standard B-Tree indexes on JSONB columns, which can only evaluate exact JSON equality (`=`) and cannot accelerate sub-document key/value lookups (`@>`). [Concepts](/topics/database-sql/concepts.md#3-covering-partial-and-functional-indexes)

    ??? example "Example"

        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q24GinGistIndexInternalsExample.java"
        ```

### How does the CTE optimization fence (MATERIALIZED vs NOT MATERIALIZED) affect query plans in PostgreSQL 12+?

??? question "Reveal answer"

    **Short Answer:** In PostgreSQL 12+, CTEs (`WITH` clauses) are inlined into the outer query by default (`NOT MATERIALIZED`), allowing the planner to push down WHERE predicates. Adding `AS MATERIALIZED` forces PostgreSQL to evaluate the CTE in isolation once and buffer results, acting as an intentional optimization fence.

    **Internal Mechanism:** When inlined, the planner merges the CTE subquery into the main query tree, enabling joint index selection. When `MATERIALIZED` is specified, the planner creates a `CTE Scan` plan node, isolating the subquery and preventing outer filter pushdown.

    **Common Mistake:** Using CTEs for code readability in complex reporting queries without realizing that `MATERIALIZED` CTEs prevent outer limit and index pushdowns, resulting in full table scans. [Concepts](/topics/database-sql/concepts.md#3-covering-partial-and-functional-indexes)

    ??? example "Example"

        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q25CteMaterializedOptimizationFenceExample.java"
        ```

<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior

### Why does `OFFSET` pagination fail at scale and how does Keyset pagination resolve it?

??? question "Reveal answer"
    `OFFSET N` requires the database to read and discard $N$ preceding rows off disk/cache, resulting in $O(N)$ linear latency degradation and data drift under concurrent inserts. Keyset pagination filters using indexed column criteria (`WHERE (created_at, id) < (:cursorCreatedAt, :cursorId)`), seeking directly to the next B-Tree leaf node in $O(\log N)$ time with constant $O(1)$ response time.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q15OffsetVsKeysetPagination.java"
        ```

### How do Materialized Views work and how do you refresh them without locking?

??? question "Reveal answer"
    Standard views recompute SQL queries on every call, while Materialized Views store the query results physically on disk and support B-Tree indexing. Executing `REFRESH MATERIALIZED VIEW CONCURRENTLY` recalculates the view in the background while allowing concurrent `SELECT` queries, requiring a `UNIQUE` index on the materialized view.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q16MaterializedViews.java"
        ```

### How does Table Partitioning improve query performance and maintenance?

??? question "Reveal answer"
    Table partitioning (by Range, List, or Hash) splits massive tables into independent physical child tables. **Partition Pruning** allows the query planner to bypass irrelevant partition tables entirely during query execution. Purging historical data is an instantaneous $O(1)$ metadata operation (`DROP TABLE partition_2020_01`), avoiding heavy WAL generation and dead tuple bloat.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q17TablePartitioning.java"
        ```

### What is the Expand and Contract pattern for zero-downtime database migrations?

??? question "Reveal answer"
    A 4-phase migration pattern:
    1. **Expand:** Add the new column/table nullable without dropping the old one.
    2. **Backfill & Dual Write:** Deploy application version that writes to both columns and backfill historical rows.
    3. **Switch:** Deploy application reading from the new column.
    4. **Contract:** Drop old columns and database triggers once all legacy instances are retired.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q18ZeroDowntimeMigrations.java"
        ```

### How do you calculate optimal database connection pool sizing (HikariCP formula)?

??? question "Reveal answer"
    Using the formula: $\text{connections} = ((\text{CPU Cores} \times 2) + \text{effective\_spindle\_count})$. For an 8-core server with SSD storage, an optimal pool size is $\approx 17$ connections. Oversizing connection pools causes CPU context switching thrashing, disk contention, and cache eviction, reducing overall system throughput.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q19ConnectionPoolSizing.java"
        ```

### When should you use Common Table Expressions (CTEs) and Recursive Queries?

??? question "Reveal answer"
    Non-recursive CTEs (`WITH`) structure complex multi-step queries modularly and are inlined by PostgreSQL 12+ by default. Recursive CTEs (`WITH RECURSIVE`) enable graph traversal, hierarchical organizational trees, bill-of-materials resolution, and depth-first searches directly in SQL.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q20CommonTableExpressions.java"
        ```

### How does Serializable Snapshot Isolation (SSI) detect Write Skew anomalies without pessimistic row locks?

??? question "Reveal answer"

    **Short Answer:** PostgreSQL Serializable Snapshot Isolation (SSI) detects rw-antidependencies using in-memory `SIREAD` predicate locks. When two concurrent transactions read disjoint sets of rows that satisfy a global invariant and subsequently update different rows, SSI detects a dangerous cycle in the dependency graph and aborts one transaction with SQLSTATE `40001`.

    **Deep Explanation:** In Repeatable Read, transactions view an immutable snapshot of committed data. Under the classic "on-call doctor" write skew scenario (invariant: $\ge 1$ doctor must be active), Doctor A and Doctor B both read `COUNT = 2` concurrently. Both withdraw, updating disjoint rows; both commit successfully, leaving 0 doctors. SSI tracks read dependencies without blocking concurrent readers or writers, failing fast with serialization failures on commit conflicts.

    **Internal Mechanism:** The lock manager registers `SIREAD` locks on tuples, pages, and relations. If a cycle of two consecutive rw-antidependency edges forms between concurrent transactions, PostgreSQL marks one transaction as `doomed` to break the cycle.

    **Example:** [Serializable Snapshot Isolation](/topics/database-sql/concepts.md#5-acid-properties-and-isolation-levels).

    **Common Mistake:** Assuming Repeatable Read prevents all concurrency anomalies; Repeatable Read prevents Phantom Reads and Non-Repeatable Reads, but permits Write Skew.

    **Production Consideration:** When running on `SERIALIZABLE` isolation level, the application layer MUST implement automated retry logic (with exponential backoff and jitter) to catch and replay `40001` serialization failure exceptions.

    **Follow-up Questions:**
    - How does optimistic locking in JPA compare to database-level SSI serialization retries? See [JPA / Hibernate: Optimistic vs Pessimistic Locking](/topics/jpa-hibernate/questions.md#how-do-optimistic-locking-and-pessimistic-locking-differ-in-jpa)
    - What differences exist between data races, race conditions, and isolation anomalies? See [Concurrency: Core Hazards](/topics/concurrency/questions.md#what-is-the-difference-between-a-race-condition-a-data-race-and-an-atomicity-violation)

    ??? example "Example"

        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q26SerializableSnapshotIsolationAnomalyExample.java"
        ```

### How do you execute zero-downtime database schema refactoring using Expand and Contract with dual-writing views?

??? question "Reveal answer"

    **Short Answer:** Refactor schemas in five decoupled phases: (1) Expand by adding the new column/table as nullable, (2) Deploy application version $N+1$ dual-writing to both columns, (3) Backfill historical rows in small batches, (4) Deploy application version $N+2$ reading from the new column, and (5) Contract by dropping the legacy column.

    **Deep Explanation:** Direct schema changes like `ALTER TABLE users RENAME COLUMN email TO contact_email` acquire an `ACCESS EXCLUSIVE` lock and immediately break currently running instances of the application that expect the old column name, forcing system downtime. The Expand and Contract pattern decouples database migration from application code deployment.

    **Internal Mechanism:** Temporary updatable views or database triggers can be used to mirror writes between old and new columns during Phase 2 if multiple microservices share the underlying database.

    **Example:** [Expand and Contract migrations](/topics/database-sql/concepts.md#1-relational-modeling-and-normalization).

    **Common Mistake:** Backfilling all 100 million historical rows in a single monolithic `UPDATE` statement, generating gigabytes of WAL, holding locks, and saturating replication lag.

    **Production Consideration:** Backfill data using keyset-paginated batches with sleep intervals to minimize lock durations, and run schema validations during low-traffic maintenance windows.

    **Follow-up Questions:**
    - How do CI/CD pipelines automate zero-downtime Blue/Green and Canary database migrations? See [CI/CD: Deployment Strategies](/topics/ci-cd/questions.md)
    - How does evolutionary architecture guide schema changes in distributed domain boundaries? See [Architecture: Evolutionary Architecture](/topics/architecture/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q27ZeroDowntimeColumnMigrationExample.java"
        ```

### How does Keyset seek pagination eliminate O(N) index scanning overhead compared to OFFSET pagination?

??? question "Reveal answer"

    **Short Answer:** `OFFSET N` forces the database engine to traverse, check MVCC visibility, and discard $N$ preceding rows ($O(N)$ execution cost), degrading query latency from milliseconds on page 1 to tens of seconds on page 10,000. Keyset pagination uses indexed tuple comparisons (`WHERE (created_at, id) < (:lastDate, :lastId)`), seeking directly to the next B-Tree leaf node in $O(\log N)$ time with $O(1)$ constant query time.

    **Deep Explanation:** In relational engines, `OFFSET` does not skip rows on disk; it evaluates all offset rows and throws them away. Additionally, concurrent inserts/deletes cause "page drift" where users see duplicate or missed records across pages. Keyset pagination relies on a composite index on `(created_at DESC, id DESC)`, enabling direct index range scans.

    **Internal Mechanism:** The query planner transforms tuple comparisons into a B-Tree search on the first index column, using the second column as a tie-breaker, scanning only the exact number of rows requested by `LIMIT`.

    **Example:** [Keyset pagination query planner cost](/topics/database-sql/concepts.md#6-pagination-patterns-offset-vs-keyset).

    **Common Mistake:** Attempting keyset pagination without a unique tie-breaker column (such as `id`), which causes pagination to skip rows when multiple rows share the exact same timestamp.

    **Production Consideration:** Use keyset pagination for infinite scroll mobile feeds and large public APIs; reserve `OFFSET` only for small administrative tables ($< 1,000$ rows) where random page jumps (`page=5`) are strictly required.

    **Follow-up Questions:**
    - Why does combining JOIN FETCH on collections with Spring Data Pageable trigger in-memory pagination? See [JPA / Hibernate: JOIN FETCH Pagination Hazard](/topics/jpa-hibernate/questions.md#why-is-combining-join-fetch-on-a-to-many-association-with-pagination-dangerous-and-how-do-you-redesign-it-using-two-phase-id-pagination-or-batch-fetching)
    - How should REST APIs format cursor tokens and pagination response metadata? See [REST API: Pagination Design](/topics/rest-api/questions.md#what-are-the-trade-offs-between-offset-based-and-keyset-cursor-pagination)

    ??? example "Example"

        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q28KeysetSeekPaginationCostExample.java"
        ```

<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Production Scenarios

### How do you design a high-throughput distributed worker queue in PostgreSQL using `SKIP LOCKED`?

??? question "Reveal answer"
    Use a single atomic query with a CTE:
    ```sql
    WITH next_job AS (
        SELECT id FROM tasks 
        WHERE status = 'PENDING' AND scheduled_at <= NOW()
        ORDER BY priority DESC, id ASC LIMIT 1
        FOR UPDATE SKIP LOCKED
    )
    UPDATE tasks SET status = 'PROCESSING', started_at = NOW()
    FROM next_job WHERE tasks.id = next_job.id
    RETURNING tasks.*;
    ```
    This enables hundreds of concurrent worker threads to pull distinct jobs simultaneously with zero lock contention.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q21DistributedJobQueueSkipLocked.java"
        ```

### How do you diagnose and remediate table and index bloat in production?

??? question "Reveal answer"
    Diagnose bloat by monitoring `n_dead_tup` vs `n_live_tup` in `pg_stat_user_tables` and using the `pgstattuple` extension. Rebuild bloated B-Tree indexes online using `REINDEX CONCURRENTLY`, and reclaim fragmented table disk space using `pg_repack` without taking exclusive table locks.

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q22DatabaseBloatRemediation.java"
        ```

### How do you migrate a 100-million row table to add a `NOT NULL` constraint without downtime?

??? question "Reveal answer"
    1. Add the column as nullable: `ALTER TABLE users ADD COLUMN age INT;` (Instant).
    2. Backfill existing rows in batches of 5,000 using keyset pagination to avoid long transactions.
    3. Add a check constraint without validating: `ALTER TABLE users ADD CONSTRAINT chk_age_not_null CHECK (age IS NOT NULL) NOT VALID;` (Instant).
    4. Validate constraint online: `ALTER TABLE users VALIDATE CONSTRAINT chk_age_not_null;` (Acquires `SHARE UPDATE EXCLUSIVE` lock, allowing concurrent reads and writes).

    ??? example "Example"
        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q23OnlineLargeTableMigration.java"
        ```

### Production Incident: Autovacuum freeze starvation threatens database shutdown due to transaction ID wraparound

??? question "Reveal answer"

    **Short Answer:** PostgreSQL issued urgent alerts (`WARNING: database "mydb" must be vacuumed within 10000000 transactions; shutdown will occur in ... transactions`). Long-running analytics transactions and unmanaged abandoned replication slots blocked Autovacuum from advancing `relfrozenxid`, bringing the cluster close to emergency read-only shutdown.

    **Deep Explanation:** PostgreSQL uses 32-bit transaction IDs (XIDs) with circular modular comparison. If a table reaches $\approx 2.1$ billion transactions without freezing old tuples, old committed transactions would appear to be in the future, destroying ACID visibility. To prevent data corruption, PostgreSQL forcibly halts all write transactions when XID age reaches `autovacuum_freeze_max_age`.

    **Internal Mechanism:** An old transaction or stalled replication slot pins the cluster's global `xmin` horizon, preventing Autovacuum from cleaning dead tuples or freezing XIDs.

    **Example:** [Autovacuum wraparound risk](/topics/database-sql/code-review.md).

    **Common Mistake:** Terminating Autovacuum workers because they consume disk I/O, which only accelerates the timeline toward catastrophic database shutdown.

    **Production Consideration:** Terminate blocking queries via `pg_terminate_backend()`, drop inactive replication slots, run aggressive manual `VACUUM FREEZE ANALYZE`, and configure alerts on `pg_database.age(datfrozenxid) > 150_000_000`.

    **Follow-up Questions:**
    - How does container volume storage I/O throughput impact database vacuum performance? See [Docker: Storage and Volumes](/topics/docker/questions.md)
    - What Prometheus and Datadog metrics monitor PostgreSQL transaction age and dead tuple bloat? See [Observability: Database Metrics](/topics/observability/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q29AutovacuumWraparoundScenarioExample.java"
        ```

### Production Incident: Sudden query pool starvation caused by unindexed sequential scan on a 10-million row table

??? question "Reveal answer"

    **Short Answer:** A new search feature deployed to production lacked an index on a filtered column (`status`). Under peak traffic, 50 concurrent requests executed full table sequential scans on a 10-million row table, pinning database CPU at 100%, causing query duration to jump from 5ms to 45s, and exhausting the HikariCP connection pool across all microservices.

    **Deep Explanation:** In PostgreSQL, a query without a matching index scans every single heap page from disk into buffer cache. When 50 concurrent clients run this scan, disk I/O channels and CPU cores are completely saturated scanning dead and live tuples. Because queries take 45 seconds to finish, connections cannot return to HikariCP, causing connection acquisition timeouts across completely unrelated endpoints.

    **Internal Mechanism:** `EXPLAIN ANALYZE` shows `Seq Scan on orders (cost=0.00..328492.00 rows=100000 width=72) (actual time=45123.120..45230.450 rows=120)`.

    **Example:** [Sequential scan pool exhaustion](/topics/database-sql/code-review.md).

    **Common Mistake:** Sizing HikariCP connection pool larger to absorb the traffic spike; adding connections to a database with 100% CPU only increases lock contention and degrades performance further.

    **Production Consideration:** Terminate long-running sequential scans using `pg_cancel_backend()`, create the missing index online using `CREATE INDEX CONCURRENTLY` (which does not block table writes), and enforce `statement_timeout = '5s'` to prevent rogue queries from exhausting connection pools.

    **Follow-up Questions:**
    - How does the HikariCP pool sizing formula balance CPU cores against disk spindle concurrency? See [Spring Transactions: HikariCP Pool Sizing](/topics/spring-transactions/questions.md#how-should-hikaricp-connection-pools-be-sized-in-production)
    - How do slow query logs and distributed traces identify database bottlenecks in microservices? See [Performance: Database Query Profiling](/topics/performance/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/09-database-sql/src/examples/java/lab/databasesql/questions/Q30SeqScanPoolExhaustionScenarioExample.java"
        ```

<!-- --8<-- [end:scenarios] -->

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### What do ACID guarantees depend on in a real PostgreSQL deployment?

??? question "Reveal answer"
    - **Transactions protect local invariants only within the chosen isolation and durability configuration.**
    - **Mechanism:** atomicity groups changes; constraints preserve declared consistency; isolation governs concurrency; WAL and flush/replication policy govern durability.
    - **Failure:** ACID does not make a DB write plus an HTTP call atomic. Application-only checks can race; relaxed persistence settings change crash guarantees.
    - **Fix:** encode invariants in constraints or serialized operations, use an outbox for external intent, and qualify crash/failover behavior against actual settings.
    - **Trade-off:** stronger synchronization adds latency and can reduce availability. Backups address other failures that replication cannot repair.
    - **Follow-up:** What acknowledged failures are excluded by your RPO statement?
    - **Takeaway:** State the scope and assumptions behind each guarantee.

### Which anomalies do PostgreSQL isolation levels permit?

??? question "Reveal answer"
    - **READ COMMITTED, snapshot isolation, and SERIALIZABLE solve different concurrency problems.**
    - **Mechanism:** READ COMMITTED takes statement snapshots; PostgreSQL REPEATABLE READ uses a transaction snapshot and prevents ordinary phantoms but allows write skew. SERIALIZABLE uses SSI and may abort conflicting transactions.
    - **Failure:** two transactions check a multi-row rule and update different rows, violating it. SELECT-then-INSERT also races without a constraint.
    - **Fix:** use atomic predicates/constraints, lock a shared invariant owner, or use SERIALIZABLE and retry the entire transaction with bounded jitter on serialization failure.
    - **Trade-off:** stronger isolation adds abort/retry cost; READ COMMITTED is not automatically safe or unsafe for every workflow.
    - **Follow-up:** Why is locking only currently existing rows insufficient for some insert invariants?
    - **Takeaway:** Choose isolation from an explicit concurrent history.

### Why do MVCC, long transactions, and outbox churn cause bloat?

??? question "Reveal answer"
    - **Old tuple versions remain until no required snapshot needs them and vacuum can reclaim them.**
    - **Mechanism:** updates create versions; vacuum reclaims dead tuples and freezes old transaction IDs. HOT updates avoid some index work only when eligibility and page space allow.
    - **Failure:** long snapshots retain dead rows; changing an indexed predicate such as unpublished status creates index churn. 'Readers never block writers' ignores explicit locks and DDL.
    - **Fix:** shorten transactions, inspect oldest snapshots and replication retention, tune autovacuum per hot table, and separate retention from live backlog.
    - **Trade-off:** partitioning helps lifecycle management but not all update churn; routine VACUUM normally reuses space rather than returning all disk to the OS.
    - **Follow-up:** Why can an idle-in-transaction session hurt a different workload?
    - **Takeaway:** Transaction lifetime is a storage and availability concern.

### Optimistic versioning or pessimistic locking under contention?

??? question "Reveal answer"
    - **Choose conflict detection or exclusive ownership according to conflict cost and duration.**
    - **Mechanism:** version predicates detect stale updates through affected-row counts; row locks serialize contenders until commit. NOWAIT and SKIP LOCKED change waiting behavior, not business semantics.
    - **Failure:** unbounded optimistic retries amplify a hot-key storm; locks held during user think-time or HTTP calls exhaust resources.
    - **Fix:** make conditional writes explicit, bound retries, shorten lock scopes, and enforce a consistent order for multi-row operations.
    - **Trade-off:** a monotonic incoming-version projection is not the same as compare-and-set; equal-version payload changes need a defined conflict policy.
    - **Follow-up:** Should a failed version check return conflict or transparently retry?
    - **Takeaway:** Contention policy belongs in the domain contract.

### How do you review indexes against actual query shapes?

??? question "Reveal answer"
    - **Match filters, ordering, selectivity, and write cost to measured plans.**
    - **Mechanism:** B-trees support ordered access; composite order, partial predicates, expressions, and INCLUDE columns change usable paths. GIN/GiST/BRIN serve different shapes.
    - **Failure:** a duplicate index adds writes; PostgreSQL does not automatically index referencing FK columns. Leading-wildcard search usually needs trigram/full-text support rather than an ordinary name B-tree.
    - **Fix:** inspect plans and index usage, include stable pagination ordering, and validate changes against realistic cardinality. Do not delete an apparently redundant index without checking constraints and workload.
    - **Trade-off:** index-only scans still depend on visibility information; additional indexes consume WAL, cache, disk, and maintenance time.
    - **Follow-up:** When can a sequential scan be the correct plan?
    - **Takeaway:** Indexes are workload-specific access paths, not universal speed switches.

### How do you investigate a slow query safely?

??? question "Reveal answer"
    - **Start with frequency, waits, and plan estimates before changing configuration.**
    - **Mechanism:** `pg_stat_statements` identifies total-cost queries; EXPLAIN shows estimates, and ANALYZE executes to report actual rows/timing. BUFFERS exposes cache and I/O behavior.
    - **Failure:** executing EXPLAIN ANALYZE on a mutating query performs mutations; even rolled-back statements can have nontransactional external effects. Staging plans can differ from production data.
    - **Fix:** inspect estimates, row multiplication, lock waits, sort spills, and stale/correlated statistics; test query/index changes with a controlled budget and safe data.
    - **Trade-off:** raising work_mem multiplies memory across operations and sessions; a per-query improvement can reduce overall capacity.
    - **Follow-up:** Is the bottleneck query execution, pool acquisition, or a blocked transaction?
    - **Takeaway:** Diagnose the wait and plan before tuning knobs.

### Why can the connection pool exhaust while database CPU is low?

Merged from: §10 Hikari + §8 connection budget + §14 pool gap + §19.6

??? question "Reveal answer"
    - **Connections can be held while threads wait on locks or external work rather than execute SQL.**
    - **Diagnosis:** compare acquisition latency/pending, transaction age, wait events, idle-in-transaction sessions, leaks, nested REQUIRES_NEW calls, and request thread stacks.
    - **Fix:** shorten transactions, move remote work outside them with a reliable workflow, bound statement/lock/acquisition time, and enforce admission before saturation. Session termination is a controlled last resort, not an automatic remedy.
    - **Capacity:** budget each pool against its physical target across replicas, rollout surge, jobs, failover, and reserved DB capacity. Do not add primary and replica counts as if they all hit one server.
    - **Trade-off:** more connections may worsen contention; rules like cores × 2 are starting heuristics, not universal per-pod recommendations. Pooler mode can constrain session features.
    - **Follow-up:** What happens to the connection budget when every read falls back to the primary?
    - **Takeaway:** Size and observe the complete resource graph.

### What consistency guarantees can replica routing really provide?

??? question "Reveal answer"
    - **A sampled lag threshold is a heuristic, not a strict staleness bound.**
    - **Mechanism:** routing chooses a primary or replica at connection acquisition; asynchronous apply can lag after sampling. Receive LSN equality with replay LSN does not prove the primary has no unreceived WAL.
    - **Failure:** read-your-writes and monotonic reads fail across replicas; old healthy samples keep routing to a stalled replica. Time since last replay is misleading during idle periods.
    - **Fix:** expire samples, measure primary-relative replay positions, use commit-position tokens and bounded waits where available, or use the primary for strict reads.
    - **Trade-off:** time-based primary stickiness is approximate; strict freshness may cost availability or latency. Cached data and CQRS projections need independent freshness handling.
    - **Follow-up:** What does fallback do to primary load during replica failure?
    - **Takeaway:** Routing health is not proof of read consistency.

### How do PostgreSQL HA, fencing, backups, RPO, and RTO relate?

Merged from: §10 HA + §15 failover and split-brain follow-ups

??? question "Reveal answer"
    - **HA reduces outage duration; durable quorum choices and backups address different loss modes.**
    - **Mechanism:** a leader protocol coordinates promotion; fencing/watchdog measures prevent an old primary accepting writes. Synchronous commit guarantees depend on exact flush/apply and failover eligibility settings.
    - **Failure:** a timed-out commit may have succeeded; retries without stable identity duplicate effects. Replication propagates accidental deletion and is not a backup.
    - **Fix:** reconnect through verified role-aware endpoints, invalidate stale pool connections, reconcile unknown outcomes, test fencing, and regularly restore backups plus WAL to a known point.
    - **Trade-off:** strict synchronous policies can block writes without a qualifying standby. RPO and RTO require measured failure assumptions, not an unconditional zero-loss claim.
    - **Follow-up:** What happens during loss of the coordination quorum but not the database network?
    - **Takeaway:** Test promotion, exclusion of the old leader, and restore separately.

### How do zero-downtime schema migrations remain safe for old and new code?

??? question "Reveal answer"
    - **Expand, migrate, switch, and contract across compatible releases.**
    - **Mechanism:** add compatible structures, backfill in bounded batches, switch readers/writers, then remove old structures only after the rollback window closes.
    - **Failure:** long lock queues block traffic; a fast metadata change can still need a conflicting lock. Renames or incompatible type changes break old pods.
    - **Fix:** set appropriate lock/statement budgets, rehearse on realistic tables, and separate concurrent index creation from transactional migrations as required. Check for invalid indexes after failure.
    - **Trade-off:** dual reads/writes and backfills add temporary complexity; rollback of application code does not roll back data safely.
    - **Follow-up:** How do you verify a backfill while new writes continue?
    - **Takeaway:** Migration safety includes locks, compatibility, and recovery.

### When is JSONB appropriate compared with relational columns?

??? question "Reveal answer"
    - **Use it for document-shaped data when flexibility outweighs relational constraints and access-path costs.**
    - **Mechanism:** JSONB supports structured storage and specialized operators/indexes; large values may be compressed or stored out of line through TOAST.
    - **Failure:** unbounded documents cause large reads/rewrites; arbitrary shapes weaken validation. Adding GIN everywhere can increase write costs without helping actual predicates.
    - **Fix:** keep identities, ownership, ordering, and common filters in typed columns; validate documents and index only measured paths. Version event payloads explicitly.
    - **Trade-off:** a read-model document can avoid joins but requires reliable projection/rebuild logic. PostgreSQL can query JSONB efficiently; it is not limited to whole-document reads.
    - **Follow-up:** How would a frequently updated nested field affect storage and WAL volume?
    - **Takeaway:** Flexible storage still needs a schema contract.

### What should you explain while writing aggregation, pagination, upsert, stock, and queue SQL?

??? question "Reveal answer"
    - **Explain the invariant, ordering, index, and transaction scope—not only valid syntax.**
    - **Mechanism:** GROUP BY/HAVING detects duplicates; `row_number` with partition/order gives top N per group; tuple cursor comparisons support keyset scans; conditional UPDATE prevents oversell when positive quantity is validated.
    - **Failure:** keyset pagination is not universally O(log n); cost includes returned rows and filters. A version upsert accepting equal versions can rewrite side effects; SKIP LOCKED requires a surviving claim transaction/protocol.
    - **Fix:** require deterministic tie-breakers and matching indexes, check affected rows, validate inputs, and apply only domain-valid version transitions.
    - **Trade-off:** cursors handle deep pages well but do not provide arbitrary page numbers or snapshot consistency during concurrent mutation.
    - **Follow-up:** Why can a newer snapshot safely skip versions while an inventory delta cannot?
    - **Takeaway:** SQL review is concurrency and data-contract review.

### How does a B+ tree index work?

??? question "Reveal answer"
    - **A self-balancing, high-fanout tree: internal pages hold separator keys, leaf pages hold sorted keys + row pointers — lookups, ranges, and sorts are O(log n) page reads.**
    - **Structure:** fanout in the hundreds → millions of rows in 3–4 levels; leaves are **linked left-to-right**, which is what makes range scans and `ORDER BY` cheap (seek once, then scan the linked leaves).
    - **Lookups:** root→leaf comparisons; equality → one leaf entry; `BETWEEN`/`>`/`LIKE 'abc%'` → leaf seek + linked scan.
    - **Writes:** inserts keep the tree balanced via page splits — random inserts (UUID keys) cause splits, fragmentation, and write amplification vs append-friendly sequential keys.
    - **Consequence:** an index is a sorted structure — a query can use it only when it respects the sort order (this explains the leftmost-prefix rule).
    - **Takeaway:** a B+ tree is a sorted phone book, not a hash — great for ranges and ordering, and the sortedness is both its power and its constraint.

### How do composite indexes work, and what is the leftmost-prefix rule?

??? question "Reveal answer"
    - **An index on `(a, b, c)` is sorted by `a`, then `b` within equal `a`s, then `c` — usable only when the query constrains a left-to-right prefix.**
    - **Usable:** `WHERE a=?`, `a=? AND b=?`, `a=? AND b=? AND c=?`, `a=? AND b>?` (equality prefix then one range).
    - **Not usable (as a lookup):** `WHERE b=?` alone, `WHERE c=?` — the tree isn't sorted by `b` globally, so the planner falls back to scan.
    - **Boundary:** a range condition on `a` (`a > 5`) stops prefix usage — `b` is only sorted *within* each `a`, so `b` conditions after a range can't seek.
    - **Column order:** put equality columns first, then the most selective/range column; order in the index ≠ order in the `WHERE` clause (planner reorders).
    - **Failure:** creating `(a,b,c)` when queries filter `b,c` alone — index ignored; duplicating `(a,b)` when `(a,b,c)` exists — `(a,b)` is redundant as a lookup index.
    - **Takeaway:** a composite index answers "sorted by a, then b within a" — match your queries to that shape.

### What is a covering index?

??? question "Reveal answer"
    - **An index containing every column the query needs — the query resolves from index pages alone, no heap/table access.**
    - **Mechanism:** `SELECT b FROM t WHERE a=?` with index `(a, b)` reads only the index — an *index-only scan*; in PostgreSQL it's fastest when the visibility map lets it skip heap checks (needs vacuum).
    - **`INCLUDE`:** `(a) INCLUDE (b)` stores `b` in leaf pages without making it part of sort/search — covers the query without widening the key.
    - **Trade-off:** every covering column is write amplification — indexes cost on every INSERT/UPDATE; cover only hot, high-selectivity queries.
    - **Takeaway:** the best index is one the query never leaves — verify with `EXPLAIN` showing "Index Only Scan".

### Why might PostgreSQL choose a sequential scan instead of an index scan?

??? question "Reveal answer"
    - **The planner is cost-based: it uses the index only when random page reads are estimated cheaper than scanning.**
    - **Low selectivity:** if the predicate matches ~>5–10% of the table, random I/O per row costs more than sequential reading — seq scan is *correct*.
    - **Stale/missing stats:** `pg_stats` out of date → wrong row-count estimates → wrong plan; `ANALYZE` fixes.
    - **Non-sargable predicates:** `WHERE lower(email)=?`, `col+1=?`, functions/casts on the column can't use the index — rewrite or use a functional index.
    - **Small table / cold cache:** scanning 50 pages beats index overhead; `random_page_cost` vs `seq_page_cost` (and effective_cache_size) shape the choice.
    - **Correlated columns:** `WHERE a=? AND b=?` with correlated values misestimates selectivity → `CREATE STATISTICS`.
    - **Takeaway:** a seq scan isn't a bug — read `EXPLAIN ANALYZE` row estimates vs actuals first; the fix is usually stats, sargability, or a better index, not forcing the index.

### How do you use `EXPLAIN ANALYZE` to optimize a query?

??? question "Reveal answer"
    - **Read the plan top-down for structure and bottom-up for cost — compare estimated vs actual rows to find where the planner guessed wrong.**
    - **Key signals:** `actual time` per node, `rows` estimated vs actual (a 1000× mismatch = stale stats or bad cardinality), `loops` (inner node re-executed per outer row — nested-loop amplification), `Buffers` (shared hit vs read → cache vs disk), `Rows Removed by Filter` (index not selective).
    - **Method:** find the most expensive node; check if an index is used and whether it covers the predicate + ordering; look for sorts spilling to disk (`external merge`), sequential scans on large tables, nested loops over many rows.
    - **Caution:** `ANALYZE` **executes** the query — don't run it blindly on writes in production; use `EXPLAIN (ANALYZE, BUFFERS)` on replicas or wrapped in a rolled-back transaction.
    - **Takeaway:** estimated-vs-actual divergence → stats problem; plan fine but slow → I/O or lock problem; wrong join order → cardinality problem.

### How do offset pagination and cursor-based pagination compare?

??? question "Reveal answer"
    - **Offset rescans and discards `OFFSET n` rows per page — O(n) deepening cost and inconsistent results under concurrent writes; cursor (keyset) seeks directly to `WHERE key > last_seen`.**
    - **Offset:** `LIMIT 20 OFFSET 10000` reads and discards 10000 rows each request; new inserts/deletes shift windows → duplicates/skips across pages.
    - **Cursor/keyset:** `WHERE (created_at, id) < (?, ?) ORDER BY created_at, id DESC LIMIT 20` — constant cost at any depth, stable under concurrent inserts; needs a unique, indexed, monotonic sort key (composite `(created_at, id)` index, id as tiebreaker).
    - **Trade-off:** cursors don't support "jump to page 37" or total page counts; offset is simpler and user-friendly for shallow UIs.
    - **Takeaway:** offset for small admin tables; keyset for feeds, exports, and anything deep or high-traffic.

### How do you investigate deadlocks and lock contention in PostgreSQL?

??? question "Reveal answer"
    - **Deadlocks: read the log's cycle; contention: `pg_locks` × `pg_stat_activity` for who's blocked on whom.**
    - **Deadlock:** PostgreSQL detects a wait cycle (~1s), kills one transaction with `deadlock detected` + the full lock cycle in logs — look for two transactions updating the same rows in different order.
    - **Blocking chains:** `pg_stat_activity` (`wait_event_type='Lock'`, `blocked_by` via `pg_blocking_pids`) shows waiter→blocker trees; check for long transactions, `idle in transaction` sessions holding locks (the classic app bug — opened a tx and waited on HTTP).
    - **Prevention:** consistent lock ordering (touch rows in a canonical order), short transactions, `lock_timeout`/`statement_timeout`, `SELECT ... FOR UPDATE NOWAIT`/`SKIP LOCKED` for queue patterns.
    - **Fix:** kill blockers only after identifying them (`pg_terminate_backend`); the durable fix is ordering + shorter critical sections.
    - **Takeaway:** deadlocks are an application-ordering bug surfaced by the database — log inspection first, lock hygiene second.

### How does HikariCP work, and how do you size its pool?

??? question "Reveal answer"
    - **A fixed pool of physical connections loaned per borrow — sizing balances DB capacity against queuing delay, not "bigger is better".**
    - **Mechanism:** `getConnection()` borrows (bounded by `connectionTimeout`, default 30s); the proxy wraps JDBC calls; `maximumPoolSize` caps concurrent DB work; `minimumIdle` keeps warm spares; `maxLifetime` retires connections (must be < DB/LB idle timeout); `leakDetectionThreshold` logs unreturned connections.
    - **Sizing:** Little's Law — `connections ≈ throughput × avg query seconds`. The PostgreSQL formula `connections ≈ (core_count × 2) + effective_spindle_count` (~10–20 per DB node for SSDs) — more connections than cores mostly *adds* contention, not throughput.
    - **Failure:** pool sized 100 while the DB has 4 cores — queued requests inside the DB, context-switch storm; pool too small → queueing at `getConnection`.
    - **Sizing all tiers:** total demand = `replicas × maximumPoolSize` must fit `max_connections` with headroom (see next question).
    - **Takeaway:** the pool is an admission controller — size it to the database's concurrency, then queue in the app, not in PostgreSQL.

### What happens when you scale application replicas without considering database connections?

??? question "Reveal answer"
    - **Total connections = replicas × pool size — scaling replicas multiplies demand until `max_connections` rejects new borrows.**
    - **Example:** 10 replicas × pool 20 = 200 connections vs `max_connections=100` → `FATAL: sorry, too many clients` or hangs during deploys (old+new pods running).
    - **Second-order:** even under the limit, more connections mean more contention (each connection = backend process + memory ~5–10MB + lock contention); PG degrades superlinearly past ~4×cores active.
    - **Fix:** divide the connection budget across expected replicas (pool = `floor(budget / max_replicas)`), use a transaction-mode pooler (PgBouncer/RDS Proxy) to multiplex, and account for rolling-deploy overlap.
    - **Takeaway:** the connection budget is a *fleet-level* invariant — per-pod config must be computed from replica count, not vice versa.

### When would you choose partitioning, replication, or sharding?

??? question "Reveal answer"
    - **Partitioning splits one table within a database; replication copies the whole database; sharding distributes data across databases — they solve different problems.**
    - **Partitioning:** one logical table split by range/list/hash (e.g. orders by month) — faster pruning, cheap retention (`DROP PARTITION`), smaller indexes. Same server: doesn't scale writes, and helps only queries that include the partition key.
    - **Replication:** read replicas for read scaling + HA failover — cheap to add, but async lag means stale reads and writes still go to one primary.
    - **Sharding:** horizontal write+storage scaling by shard key (tenant_id, region) — the only option when one primary can't hold the data or write load; costs you cross-shard joins, transactions, rebalancing, and global queries.
    - **Order of escalation:** indexes → partition → read replicas → (cache/queue) → shard last — sharding is a permanent complexity commitment.
    - **Takeaway:** partition for lifecycle and locality, replicate for reads and availability, shard only when a single writer is the hard ceiling.

### What are the trade-offs between normalization and denormalization?

??? question "Reveal answer"
    - **Normalization optimizes write integrity (one fact in one place); denormalization optimizes read shape (precomputed joins) at the price of update anomalies and duplication.**
    - **Normalized (3NF):** updates are single-point and consistent, storage minimal; reads pay join cost and can't always hit one index.
    - **Denormalized:** read = single lookup, great for hot paths (order summary with embedded customer name); but the same fact lives in N rows — updates must touch all copies (anomaly risk), storage grows, and "which copy is truth" needs an owner.
    - **Practical rule:** normalize the system of record; denormalize projections (read models, cache, search index) fed by events/CDC — CQRS formalizes exactly this split.
    - **Failure:** denormalizing the source of truth; or dogmatic normalization forcing 6-table joins on the hottest read path.
    - **Takeaway:** normalize for correctness, denormalize *derived* copies for read performance — never denormalize without naming who owns the update.

### An API's database query consumes 20% CPU on every execution — how would you approach it?

??? question "Reveal answer"
    - **Quantify, then fix the query shape — cache only after you've confirmed the query itself can't be cheap.**
    - **Step 1 — capture:** `EXPLAIN (ANALYZE, BUFFERS)` on a representative call; check rows scanned vs returned, per-execution time, and frequency (pg_stat_statements `calls`/`total_exec_time` — a 20%-CPU query run 100×/s is different from 1×/min).
    - **Step 2 — classify:** full scan on big table → index; index exists but unused → sargability/stats; huge intermediate result → predicate pushdown or aggregation in DB vs in-app; N+1 fan-out → batch/join; report-style aggregation → materialized view or precomputed summary table.
    - **Step 3 — reduce frequency:** response cache with explicit TTL, request coalescing, or `@Cacheable` if results tolerate staleness; DB-side: covering index or materialized view refreshed on a schedule.
    - **Step 4 — verify:** re-measure CPU and `pg_stat_statements` deltas; watch p99, not just average.
    - **Takeaway:** expensive-query playbook: make the query cheaper, make the result reusable, or make the data precomputed — in that order.

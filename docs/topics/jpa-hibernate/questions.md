# JPA / Hibernate Interview Questions & Answers

<!-- --8<-- [start:basic] -->
## Basic

### What is the architectural relationship between JPA and Hibernate?

??? question "Reveal answer"
    JPA (Jakarta Persistence) is a vendor-neutral Java specification defining standard ORM interfaces (`EntityManager`, `Query`, `EntityTransaction`) and annotations (`@Entity`, `@Table`). Hibernate is the reference ORM implementation that implements the JPA standard while offering proprietary enhancements like `Session`, `StatelessSession`, and multi-tenancy.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q01JpaVsHibernate.java"
        ```

### What are the four entity lifecycle states in JPA and how do transitions occur?

??? question "Reveal answer"
    An entity instance exists in one of four states relative to the `PersistenceContext`:
    - **Transient:** Newly instantiated in memory using `new`, no database identity, not associated with an `EntityManager`.
    - **Managed:** Associated with an active `PersistenceContext`, tracked by dirty checking, changes automatically synchronized on flush.
    - **Detached:** Has a database identity, but its `EntityManager` session was closed, cleared, or detached.
    - **Removed:** Marked for deletion via `em.remove()`, SQL `DELETE` issued upon flush.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q02EntityLifecycleStates.java"
        ```

### What are the differences between `@Id` generation strategies?

??? question "Reveal answer"
    - `IDENTITY`: Relies on database auto-increment columns (e.g. `BIGSERIAL`). Forces an immediate SQL `INSERT` on persist, disabling JDBC batching.
    - `SEQUENCE`: Utilizes database sequences. Allows Hibernate to pre-allocate blocks of IDs in memory (`allocationSize`), enabling full JDBC batching.
    - `TABLE`: Emulates sequences using a dedicated lock table (incurs high lock contention).
    - `AUTO`: Delegates generation strategy choice to the database dialect.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q03EntityMappingAnnotations.java"
        ```

### Why is `EnumType.STRING` preferred over `EnumType.ORDINAL` for enum mappings?

??? question "Reveal answer"
    `EnumType.ORDINAL` persists enum integer positions (`0, 1, 2`). Adding new enum constants or reordering them silently corrupts existing database records. `EnumType.STRING` persists the constant name as `VARCHAR`, ensuring database readability and safe enum schema evolution.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q04ColumnAndEnumMapping.java"
        ```

### How does `GenerationType.IDENTITY` affect Hibernate JDBC batching?

??? question "Reveal answer"
    `GenerationType.IDENTITY` requires executing an immediate SQL `INSERT` statement during `em.persist()` to retrieve the database-generated ID via JDBC `getGeneratedKeys()`. This bypasses Hibernate's action queue and disables write-behind JDBC batching. In contrast, `GenerationType.SEQUENCE` allocates IDs in memory ahead of time and batches all inserts during flush.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q05IdGenerationStrategies.java"
        ```

### What are the default `FetchType` values for JPA associations?

??? question "Reveal answer"
    According to the JPA specification:
    - `@ManyToOne` and `@OneToOne` default to **`FetchType.EAGER`**.
    - `@OneToMany` and `@ManyToMany` default to **`FetchType.LAZY`**.
    
    Default `EAGER` on single-valued associations causes unnecessary joins and N+1 query storms. Production applications should explicitly set all associations to `FetchType.LAZY`.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q06FetchTypeDefaults.java"
        ```
<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate

### What is the difference between Hibernate First-Level and Second-Level Caches?

??? question "Reveal answer"
    - **First-Level (L1) Cache:** Session-scoped, non-thread-safe, always enabled. Functions as an identity map for managed entities loaded in the current transaction.
    - **Second-Level (L2) Cache:** `SessionFactory`-scoped, shared across sessions/transactions, optional (e.g. Ehcache, Infinispan). Stores disassembled hydrated state tuples rather than live managed entity instances.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q07FirstVsSecondLevelCache.java"
        ```

### How does Hibernate's automatic dirty checking work?

??? question "Reveal answer"
    When an entity is loaded, Hibernate clones its property values into an internal snapshot array. During flush, Hibernate compares the entity's current in-memory fields with the snapshot array. If any field differs, an `UPDATE` statement is automatically generated and queued without requiring explicit `save()` or `update()` invocations.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q08DirtyCheckingMechanism.java"
        ```

### What is the difference between `FlushModeType.AUTO` and `FlushModeType.COMMIT`?

??? question "Reveal answer"
    - `FlushModeType.AUTO` (default): Flushes pending mutations before queries whose tables overlap with dirty entities, and before transaction commit.
    - `FlushModeType.COMMIT`: Delays flushing until transaction commit. Queries executed during the transaction may return stale data if uncommitted changes are not manually flushed.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q09FlushModeTypeSemantics.java"
        ```

### What causes the N+1 query problem and how is it resolved?

??? question "Reveal answer"
    Loading $N$ parent entities and accessing an uninitialized lazy association in a loop triggers 1 parent query followed by $N$ secondary queries. It is resolved using `JOIN FETCH` in JPQL, `@EntityGraph`, `@BatchSize`, or DTO projection queries.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q10NPlusOneProblem.java"
        ```

### What is the difference between `@JoinColumn` and `mappedBy`?

??? question "Reveal answer"
    - `@JoinColumn`: Declares the **owning side** of the relationship, which physically controls and updates the foreign key column in SQL.
    - `mappedBy`: Declares the **inverse side**, which is a read-only mirror. Modifying the inverse collection alone without updating the owning side will not persist foreign key changes.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q11OwningSideAndMappedBy.java"
        ```

### What is the difference between `CascadeType.REMOVE` and `orphanRemoval = true`?

??? question "Reveal answer"
    - `CascadeType.REMOVE`: Triggers a child delete only when the parent entity itself is deleted via `em.remove(parent)`.
    - `orphanRemoval = true`: Deletes child records when the parent is deleted **and** whenever a child is removed from the parent's collection (`parent.getChildren().remove(child)`).

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q12CascadeAndOrphanRemoval.java"
        ```

### Why is using a generated `@Id` in `hashCode()` an anti-pattern?

??? question "Reveal answer"
    A transient entity has a `null` ID before persist. If added to a `HashSet` prior to database insertion, its hash code is computed based on `null` (0). When persisted, Hibernate assigns a generated ID, mutating the object's `hashCode()` and causing `set.contains()` or `set.remove()` to fail due to hash bucket mismatch.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q13EntityEqualsHashCode.java"
        ```

### When should you choose JPQL, Criteria API, or Native SQL?

??? question "Reveal answer"
    - **JPQL:** Best for static, database-agnostic queries mapped to domain entities.
    - **Criteria API:** Best for dynamic query construction requiring compile-time type safety via the JPA metamodel.
    - **Native SQL:** Required for vendor-specific database capabilities (window functions, recursive CTEs, JSON operators) or bulk performance tuning.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q14JpqlVsCriteriaVsNative.java"
        ```

### What is the execution sequence of Hibernate ActionQueue during flush and how can it cause constraint violations?

??? question "Reveal answer"

    **Short Answer:** Hibernate flushes statements in strict ActionQueue order: Inserts $\to$ Updates $\to$ Collection removals $\to$ Collection updates $\to$ Collection recreations $\to$ Deletes. Because Inserts run before Deletes, replacing an entity with the same unique key in a single flush causes a Unique Key Constraint violation.

    **Internal Mechanism:** The `ActionQueue` sorts SQL executions by action class to maximize JDBC batching efficiency. If `em.remove(oldRecord)` is called followed by `em.persist(newRecord)` with the same unique business key, Hibernate queues the `InsertAction` before the `DeleteAction`.

    **Common Mistake:** Relying on Java statement order inside `@Transactional` methods and expecting deletes to execute before subsequent inserts without calling `em.flush()`. [Concepts](/topics/jpa-hibernate/concepts.md#6-flushmodetype-semantics)

    ??? example "Example"

        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q24HibernateActionQueueOrderingExample.java"
        ```

### How are Second-Level Cache regions partitioned and why does the Query Cache invalidate frequently?

??? question "Reveal answer"

    **Short Answer:** The Second-Level Cache partitions into Entity (dehydrated fields), Collection (foreign key arrays), NaturalId, and Query regions. The Query Cache stores query parameter hashes mapping to matching `@Id` lists, but any `INSERT`, `UPDATE`, or `DELETE` on the entity table invalidates all cached queries for that table.

    **Internal Mechanism:** The `UpdateTimestampsCache` records the timestamp of the most recent write to any entity table. When reading from the query cache, Hibernate checks if `cacheTimestamp < tableUpdateTimestamp`; if so, the query cache entry is evicted as stale.

    **Common Mistake:** Enabling Query Cache on frequently updated transactional tables, incurring severe cache thrashing and lock contention without read latency improvements. [Concepts](/topics/jpa-hibernate/concepts.md#1-entity-lifecycle-states)

    ??? example "Example"

        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q25SecondLevelCacheRegionsExample.java"
        ```

<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior

### How do Optimistic Locking and Pessimistic Locking differ in JPA?

??? question "Reveal answer"
    - **Optimistic Locking:** Uses `@Version` to verify at update time that the row has not been modified by another transaction. Throws `OptimisticLockException` on conflict. Ideal for read-heavy, low-contention systems.
    - **Pessimistic Locking:** Issues database row locks (`SELECT ... FOR UPDATE` via `LockModeType.PESSIMISTIC_WRITE`) to block concurrent transactions until the current transaction commits. Ideal for high-contention workflows.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q15OptimisticVsPessimisticLocking.java"
        ```

### Why is Open Session in View (OSIV) disabled in high-throughput production systems?

??? question "Reveal answer"
    OSIV binds the `EntityManager` and its underlying database connection to the entire HTTP request lifecycle. Slow template rendering or third-party HTTP calls keep database connections held open, rapidly exhausting the HikariCP connection pool. Disabling OSIV ensures connections are returned to the pool immediately upon service transaction completion.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q16OpenSessionInViewPitfalls.java"
        ```

### What are the trade-offs of using `@DynamicUpdate`?

??? question "Reveal answer"
    By default, Hibernate uses precompiled static `UPDATE` statements containing all columns, maximizing database statement cache hit ratios. `@DynamicUpdate` generates dynamic SQL containing only dirty columns at runtime. While this reduces network payload size, it incurs CPU overhead calculating dynamic SQL strings and prevents database prepared statement reuse.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q17DynamicUpdateAndBytecodeEnhancement.java"
        ```

### How do you configure and optimize Hibernate JDBC batching?

??? question "Reveal answer"
    Configure `hibernate.jdbc.batch_size` (e.g. 50), `hibernate.order_inserts=true`, and `hibernate.order_updates=true`. Ensure entity primary keys use `GenerationType.SEQUENCE` with `allocationSize` matching the batch size, avoiding `IDENTITY` generation which interrupts the batch queue.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q18HibernateJdbcBatching.java"
        ```

### Compare JPA inheritance strategies (`SINGLE_TABLE`, `JOINED`, `TABLE_PER_CLASS`).

??? question "Reveal answer"
    - `SINGLE_TABLE` (default): Fast queries without joins, but all subclass columns must be nullable.
    - `JOINED`: Fully normalized schema supporting `NOT NULL` constraints, but polymorphic queries require complex outer joins across tables.
    - `TABLE_PER_CLASS`: Independent tables per concrete entity, but polymorphic queries require expensive `UNION ALL` statements.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q19InheritanceMappingStrategies.java"
        ```

### How do you process large datasets without exhausting JVM heap memory?

??? question "Reveal answer"
    Standard `EntityManager` queries load all managed entities into the L1 cache, leading to `OutOfMemoryError`. To process millions of records safely, use Hibernate's `StatelessSession` (which bypasses L1 cache, dirty checking, and cascades) or execute paginated batches with periodic `em.flush()` and `em.clear()`.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q20LargeDatasetProcessing.java"
        ```

### Why does accessing lazy associations fail outside transactions when OSIV is disabled, and how do you design read-only queries with DTO projections or EntityGraphs?

??? question "Reveal answer"

    **Short Answer:** With Open Session in View disabled (`spring.jpa.open-in-view: false`), the `EntityManager` closes when the service transaction commits. Entities become detached; accessing lazy associations in the controller or serialization layer throws `LazyInitializationException`. Adding `@Transactional` only to `service.getOrder()` does not fix it because the transaction ends before the controller accesses the items.

    **Deep Explanation:** In Spring applications with OSIV disabled, persistence context lifetime matches transaction boundary. When an entity is returned from a transactional service method, its session closes and database connection returns to the pool. When `order.getItems()` is accessed afterwards, Hibernate has no open session to execute the lazy SQL query.

    **Internal Mechanism:** Bytecode-enhanced or CGLIB entity proxies check `session.isOpen()`; if null or disconnected, the proxy throws `LazyInitializationException: could not initialize proxy - no Session`.

    **Example:** [OSIV disabled lazy loading](/topics/jpa-hibernate/concepts.md#1-entity-lifecycle-states).

    **Common Mistake:** Enabling OSIV (`spring.jpa.open-in-view: true`) as a quick workaround, which holds database connections hostage during view rendering and causes connection pool starvation.

    **Production Consideration:** For read-only endpoints, perform DTO mapping inside the transactional service boundary using `JOIN FETCH` / `@EntityGraph`, or query constructor DTO expressions directly (`SELECT new com.example.OrderResponse(...)`) to bypass entity state loading completely.

    **Follow-up Questions:**
    - How does transaction boundary scoping interact with HikariCP connection borrowing? See [Spring Transactions: Proxy Mechanism](/topics/spring-transactions/questions.md#how-does-springs-transactional-annotation-work-under-the-hood-and-why-does-self-invocation-bypass-it)
    - How do DTO projections prevent Mass Assignment and serialization recursion? See [REST API: DTO Validation](/topics/rest-api/questions.md#what-is-mass-assignment-vulnerability-cwe-915-and-how-do-dtos-prevent-it)

    ??? example "Example"

        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q26OsivDisabledLazyLoadingExample.java"
        ```

### Why is combining JOIN FETCH on a to-many association with pagination dangerous, and how do you redesign it using two-phase ID pagination or batch fetching?

??? question "Reveal answer"

    **Short Answer:** A `JOIN FETCH` on `@OneToMany` collection multiplies each root row into multiple SQL join rows. Applying database `LIMIT` and `OFFSET` directly would slice across child items instead of distinct parent entities. Hibernate prevents incorrect results by in-memory pagination with warning `HHH000104`, loading all rows into heap memory and risking `OutOfMemoryError`.

    **Deep Explanation:** If there are 100 orders, each with 10 items, joining produces 1,000 SQL rows. If `Pageable` requests page size 20, database `LIMIT 20` would return only 2 complete orders (20 item rows), completely corrupting pagination counts. Hibernate detects `firstResult`/`maxResults` on a collection fetch, emits `HHH000104: firstResult/maxResults specified with collection fetch; applying in memory!`, and fetches all 1,000 rows into RAM.

    **Internal Mechanism:** SQL row multiplicity prevents mapping SQL limits to entity counts without subqueries.

    **Example:** [Join fetch pagination hazard](/topics/jpa-hibernate/concepts.md#3-association-mappings-and-fetch-defaults).

    **Common Mistake:** Ignoring `HHH000104` warnings in development with small test datasets, only to encounter catastrophic JVM heap exhaustion when table volume grows in production.

    **Production Consideration:** Use **Two-Phase ID Pagination**: first query a page of parent IDs (`SELECT o.id FROM Order o ORDER BY o.id DESC`), then fetch orders and items via `WHERE o.id IN (:ids)`. Alternatively, use `@BatchSize(size = 20)` or `hibernate.default_batch_fetch_size: 20` to eliminate N+1 queries while preserving standard pagination.

    **Follow-up Questions:**
    - How does Keyset pagination optimize large-scale pagination over OFFSET pagination? See [Database / SQL: Keyset Pagination](/topics/database-sql/questions.md#why-does-offset-pagination-fail-at-scale-and-how-does-keyset-pagination-resolve-it)
    - How does Hibernate batch fetching group collection loads across multiple entities? See [JPA / Hibernate: N+1 Problem](/topics/jpa-hibernate/questions.md#what-causes-the-n1-query-problem-and-how-is-it-resolved)

    ??? example "Example"

        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q27JoinFetchPaginationHazardExample.java"
        ```

### How does Hibernate StatelessSession process large datasets without First-Level Cache overhead or dirty checking?

??? question "Reveal answer"

    **Short Answer:** `StatelessSession` provides a command-oriented API that bypasses the First-Level Cache (persistence context), automatic dirty checking, cascading, and the Second-Level Cache, streaming database rows directly at native JDBC speeds.

    **Deep Explanation:** In standard `Session`, every loaded entity is tracked in the First-Level Cache identity map. For millions of rows, memory consumption explodes unless manually flushed and cleared. `StatelessSession` does not maintain an identity map or snapshot entity state; calling `session.update()` immediately issues raw SQL `UPDATE` without dirty checking.

    **Internal Mechanism:** `StatelessSessionImpl` bypasses the persistence context action queue and manages JDBC statements directly through `ConnectionProvider`.

    **Example:** [StatelessSession batch processing](/topics/jpa-hibernate/concepts.md#1-entity-lifecycle-states).

    **Common Mistake:** Expecting `@OneToMany` cascades or automatic dirty checking to work inside `StatelessSession`; all operations must be invoked explicitly.

    **Production Consideration:** Use `StatelessSession` for batch ETL pipelines, data migrations, and large analytical export jobs where ORM persistence context overhead provides no value.

    **Follow-up Questions:**
    - How do CTEs and recursive SQL queries process hierarchical datasets directly in the database engine? See [Database / SQL: CTEs and Hierarchical Queries](/topics/database-sql/questions.md#when-should-you-use-common-table-expressions-ctes-and-recursive-queries)
    - What JVM GC tuning and heap sizing strategies prevent memory fragmentation during large batch streaming? See [JVM: Memory Layout and Sizing](/topics/jvm/questions.md#how-is-jvm-memory-divided-between-stack-and-heap)

    ??? example "Example"

        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q28StatelessSessionBatchStreamingExample.java"
        ```

<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Production Scenarios

### How do you handle high-concurrency inventory reservation without overselling?

??? question "Reveal answer"
    Under high-contention flash sales, optimistic locking causes severe retry storms. The recommended production pattern is an atomic database-level SQL update:
    ```sql
    UPDATE inventory SET stock = stock - :qty WHERE id = :id AND stock >= :qty
    ```
    If row-level locking is necessary, use `LockModeType.PESSIMISTIC_WRITE` with a short timeout.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q21ConcurrentInventoryReservation.java"
        ```

### How do you diagnose and prevent memory leaks in batch processing jobs?

??? question "Reveal answer"
    In long-running batch jobs, entities accumulated in the First-Level cache are never garbage collected until session closure. Diagnosing involves analyzing heap dumps for large `StatefulPersistenceContext` maps. Prevention requires clearing the session (`em.clear()`) after batch flushes or utilizing `StatelessSession`.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q22BatchMemoryLeakPrevention.java"
        ```

### How do you resolve `MultipleBagFetchException` when migrating legacy queries?

??? question "Reveal answer"
    Hibernate throws `MultipleBagFetchException` when a query attempts to `JOIN FETCH` two or more `List` collections simultaneously, as this generates a Cartesian product. Resolve this by changing one collection type to `Set`, or preferably, splitting the retrieval into sequential queries using `@BatchSize` or separate entity graph queries.

    ??? example "Example"
        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q23MultipleBagFetchExceptionMigration.java"
        ```

### Production Incident: Batch processing job crashes with OutOfMemoryError due to un-cleared PersistenceContext

??? question "Reveal answer"

    **Short Answer:** A nighttime batch processing job iterating over 500,000 database records in a single `@Transactional` method caused JVM heap memory exhaustion (`OutOfMemoryError: Java heap space`) because all loaded entities remained permanently managed in the First-Level Cache.

    **Deep Explanation:** In JPA, the `EntityManager` acts as an identity map. Every entity read during a transaction stays in memory until the transaction terminates so Hibernate can perform dirty checking. Reading 500,000 entities retains 500,000 object graphs in RAM simultaneously.

    **Internal Mechanism:** `StatefulPersistenceContext.entitiesByKey` holds strong references to all managed entities and their snapshot hydration arrays.

    **Example:** [PersistenceContext batch memory leak](/topics/jpa-hibernate/code-review.md).

    **Common Mistake:** Sizing JVM heap (`-Xmx`) larger, which merely postpones the OOM crash and increases Stop-The-World garbage collection pause times.

    **Production Consideration:** Implement chunk-based processing with periodic `em.flush()` (sending pending SQL writes to the socket) followed immediately by `em.clear()` (evicting all managed entities from the 1st-level cache), or execute the batch job via `StatelessSession`.

    **Follow-up Questions:**
    - How do heap dumps and memory profiling tools identify large PersistenceContext object graphs? See [JVM: Memory Error Taxonomy](/topics/jvm/questions.md#what-are-the-different-types-and-causes-of-outofmemoryerror)
    - How does Spring Batch implement chunk-oriented processing with commit intervals? See [Spring Boot: Starters and Batch](/topics/spring-boot/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q29PersistenceContextBatchLeakScenarioExample.java"
        ```

### Production Incident: Flash sale concurrent orders oversell inventory due to un-synchronized check-then-act queries

??? question "Reveal answer"

    **Short Answer:** During a flash sale with 1 remaining item, two concurrent user checkout requests read `stock = 1` simultaneously using standard `SELECT`; both verified stock availability, and both issued `UPDATE item SET stock = stock - 1`, resulting in `stock = -1` (inventory oversold!).

    **Deep Explanation:** Standard relational queries execute under Read Committed isolation, which does not prevent non-repeatable reads or concurrent phantom updates across transactions without row-level locking. Under high concurrency, reading before updating is an anti-pattern known as "check-then-act race condition".

    **Internal Mechanism:** Without explicit locking, transaction A and transaction B both read the committed row snapshot concurrently; both pass validation and write updates.

    **Example:** [Concurrent inventory reservation](/topics/jpa-hibernate/code-review.md).

    **Common Mistake:** Wrapping the Java method in `synchronized`, which fails across multiple application instances and Kubernetes pods behind a load balancer.

    **Production Consideration:** Use atomic conditional SQL:
    ```sql
    UPDATE item SET stock = stock - :qty WHERE id = :id AND stock >= :qty
    ```
    If updating entity aggregates, use `@Version` optimistic locking (retrying on `OptimisticLockException`) or `LockModeType.PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`).

    **Follow-up Questions:**
    - What differences exist between `SELECT FOR UPDATE`, `NOWAIT`, and `SKIP LOCKED` in PostgreSQL? See [Database / SQL: Locking Hierarchy](/topics/database-sql/questions.md#what-is-the-difference-between-select-for-update-nowait-and-skip-locked)
    - How do atomic CAS primitives prevent race conditions in in-memory concurrency? See [Concurrency: Atomic Variables and CAS](/topics/concurrency/questions.md#how-do-atomic-variables-and-compare-and-swap-cas-work-and-how-is-the-aba-problem-prevented)

    ??? example "Example"

        ```java
        --8<-- "modules/08-jpa-hibernate/src/examples/java/lab/jpahibernate/questions/Q30InventoryOversellingScenarioExample.java"
        ```

<!-- --8<-- [end:scenarios] -->

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### Two `EntityManager`s load the same customer by id. What do `==` and `equals()` return, and why does that hurt `Set<Customer>`? (`Customer` overrides neither `equals()` nor `hashCode()`.)

```java
Customer c1 = entityManager1.find(Customer.class, 123L);
Customer c2 = entityManager2.find(Customer.class, 123L);

System.out.println(c1 == c2);
System.out.println(c1.equals(c2));
```

Also relevant: [Core Java](../core-java/index.md)

??? question "Reveal answer"
    - **Both `==` and `equals()` return `false` — each persistence context holds its own instance.**
    - Every `EntityManager` keeps its own **first-level cache** (an identity map), so the same row becomes **two objects**.
    - `==` compares **references**, and `equals()` is not overridden, so it compares references too → **both `false`**.
    - A `Set<Customer>` decides membership with `equals()`/`hashCode()`, so the same customer counts as **two elements** — duplicates, and `contains()`/`remove()` silently miss.
    - **Fix:** base `equals()`/`hashCode()` on a **stable business key** (never the generated id), or compare **ids** across transaction boundaries.
    - **Takeaway:** One row, one object — but only inside **one** persistence context.

### With OSIV disabled (`open-in-view: false`), an endpoint calls `order.getItems()` in the controller and crashes. Would `@Transactional` on `orderService.getOrder(id)` fix it, and what are two production solutions?

```java
@GetMapping("/orders/{id}")
public OrderResponse getOrder(@PathVariable Long id) {
    Order order = orderService.getOrder(id);
    return new OrderResponse(order.getId(), order.getItems().stream().map(OrderItem::getName).toList());
}
```

Merged from: Question 1 (temporary-practise.md)  
Canonical: [Q26 — OSIV disabled lazy loading & DTO projections](questions.md#why-does-accessing-lazy-associations-fail-outside-transactions-when-osiv-is-disabled-and-how-do-you-design-read-only-queries-with-dto-projections-or-entitygraphs)  
Also relevant: [Spring Transactions](../spring-transactions/index.md)

??? question "Reveal answer"
    - **No, adding `@Transactional` to `getOrder()` does not fix it — the transaction terminates and the persistence context closes before the controller accesses items.**
    - With OSIV disabled, the entity is detached the moment the service returns.
    - Accessing `order.getItems()` outside the transaction throws `LazyInitializationException`.
    - Adding `@Transactional` only to `getOrder()` ends the session before the view/controller layer executes.
    - **Fix 1:** Perform entity access and DTO mapping inside the transactional service boundary using `JOIN FETCH` or `@EntityGraph`.
    - **Fix 2:** Use direct constructor DTO projection (`record OrderResponse(...)`) in the query to avoid loading entity state.
    - **Takeaway:** Never let entities escape transactional boundaries when OSIV is disabled; map to DTOs inside the service.

### Why is combining `JOIN FETCH` on a `@OneToMany` collection with `Pageable` problematic, and how do you redesign it?

```java
@Query("""
    SELECT o
    FROM Order o
    JOIN FETCH o.items
""")
Page<Order> findAllWithItems(Pageable pageable);
```

Merged from: Question 2 (temporary-practise.md)  
Canonical: [Q27 — JOIN FETCH pagination hazard & two-phase ID paging](questions.md#why-is-combining-join-fetch-on-a-to-many-association-with-pagination-dangerous-and-how-do-you-redesign-it-using-two-phase-id-pagination-or-batch-fetching)  
Also relevant: [Database / SQL](../database-sql/index.md)

??? question "Reveal answer"
    - **It forces Hibernate to perform in-memory pagination (`HHH000104`), loading all matching rows into the JVM heap and risking `OutOfMemoryError`.**
    - A to-many fetch join multiplies parent entity rows by the number of child items (e.g. 100 orders with 10 items = 1,000 SQL rows).
    - Applying database `LIMIT` and `OFFSET` directly would slice across child items, returning incomplete collections and incorrect parent page counts.
    - To prevent corrupt data, Hibernate fetches the entire unpaged result set into memory and applies pagination in RAM.
    - **Fix 1:** Two-phase ID pagination: first page the root Order IDs (`SELECT o.id FROM Order o ORDER BY o.id DESC`), then fetch orders and items via `WHERE o.id IN (:ids)`.
    - **Fix 2:** Use batch fetching (`@BatchSize` or `hibernate.default_batch_fetch_size: 20`) without `JOIN FETCH` on the pageable query.
    - **Takeaway:** Never fetch-join to-many collections in pageable queries; paginate IDs first, then batch-fetch children.

### When should an aggregate use Spring Data JDBC, JPA, or explicit SQL?

Source: interview-prep §4 persistence comparison. Its jOOQ design is case-study context, not a new lab dependency.

??? question "Reveal answer"
    - **Choose from aggregate behavior and query needs, not a blanket ORM preference.**
    - **Mechanism:** JPA provides persistence contexts, dirty checking, associations, and fetch plans; Spring Data JDBC uses a simpler aggregate model; explicit JDBC or a SQL DSL gives precise query control.
    - **Failure:** treating JDBC aggregate saves as universally minimal updates can cause unexpected work; JPA lazy loading can hide query count and boundary errors. SQL code generation does not prove runtime schema compatibility.
    - **Fix:** inspect actual SQL, define aggregate boundaries, use projections for reads, and test locking, batching, and transaction participation against PostgreSQL.
    - **Trade-off:** SQL control costs mapping and portability; JPA can efficiently express PostgreSQL queries with deliberate native SQL and fetching. Neither guarantees or prevents N+1 by itself.
    - **Follow-up:** Do the chosen repositories share the same transaction manager and physical connection?
    - **Takeaway:** Persistence tools must serve a measured access pattern.

### How do you detect and remove N+1 without creating a pagination problem?

Source: interview-prep §10 N+1.
Also relevant: [Database / SQL](../database-sql/index.md)

??? question "Reveal answer"
    - **Measure query count at realistic cardinality, then choose an explicit fetch strategy.**
    - **Mechanism:** one parent query plus one child query per parent multiplies network and database overhead. It can occur in hand-written repository loops as well as ORM lazy loading.
    - **Diagnosis/Fix:** observe SQL and counts; use DTO projections, batch IN queries, an appropriate fetch join/entity graph, or a maintained read model. Fetching a to-many collection with pagination needs a separate strategy such as ID paging.
    - **Failure:** eager-everything replaces many queries with excessive rows or still issues additional queries. Denormalization avoids joins only for the reads it actually supports.
    - **Trade-off:** join multiplication increases bytes and memory; batching trades round trips for bounded extra queries. Assert behavior for both small and large collections.
    - **Follow-up:** How do you preserve parent page order after a two-phase fetch?
    - **Takeaway:** Optimize total work and result correctness, not merely query count.

### What are the JPA entity lifecycle states?

??? question "Reveal answer"
    - **Transient → Managed (persistent) → Detached → Removed — the persistence context defines which.**
    - **Transient/new:** instantiated with `new`, no identifier association, not tracked.
    - **Managed/persistent:** attached to an open `EntityManager` (via `persist`, `find`, `merge` result, or a query); dirty-checked and synchronized at flush; lazy associations work **only** here.
    - **Detached:** was managed, but the persistence context closed or the entity was `detach`ed/`clear`ed — changes are no longer tracked; accessing lazy fields throws `LazyInitializationException`.
    - **Removed:** `remove()` scheduled it for `DELETE` at flush.
    - **Consequence:** "who manages this object" determines whether changes persist, lazy loading works, and identity (`==`) holds within one context.
    - **Takeaway:** almost every JPA bug — LazyInitializationException, lost updates, unexpected UPDATEs — is a lifecycle-state confusion.

### What is the difference between `persist()`, `merge()`, `flush()`, and `commit()`?

??? question "Reveal answer"
    - **`persist` attaches new entities, `merge` copies detached state onto a managed entity, `flush` pushes SQL to the DB, `commit` ends the transaction.**
    - **`persist(e)`:** makes a *transient* entity managed — INSERT deferred to flush; the same instance is managed (cascades via `PERSIST`). Calling it on a detached entity is an error (`PersistentObjectException`/`EntityExistsException`).
    - **`merge(e)`:** copies a *detached* entity's state onto a managed instance **it returns** — the argument stays detached. Convenient for "save whatever came from the client" but can silently overwrite concurrent changes (lost update) if used blindly.
    - **`flush()`:** synchronizes the persistence context to the database — executes pending INSERT/UPDATE/DELETE inside the **still-open** transaction. Hibernate auto-flushes before commit and before queries whose results could be affected.
    - **`commit()`:** flushes, then commits the DB transaction — the only point data becomes durable and visible to others.
    - **Failure:** using `merge` return-value confusion (mutating the detached argument → changes lost); assuming `persist` = immediate INSERT (it isn't — no SQL until flush).
    - **Takeaway:** persist = attach, merge = copy-back, flush = write SQL now, commit = make it durable.

### How does Hibernate dirty checking work?

??? question "Reveal answer"
    - **At flush, Hibernate compares each managed entity's current state to the snapshot taken at load — differences generate UPDATEs automatically.**
    - **Mechanism:** when an entity is loaded, Hibernate keeps its original state (snapshot). On flush, every managed entity is compared field-by-field; changed entities are queued for `UPDATE`.
    - **Consequence:** you never call "update" — mutating a managed entity inside a transaction is enough. This is also the classic surprise: a setter called for convenience produces a real UPDATE.
    - **Failure:** dirty checking on huge entities/collections costs CPU and memory (snapshot doubles state); unnecessary updates trigger DB triggers, audit rows, and replication traffic. `@DynamicUpdate` helps only partially.
    - **Fix:** read-only transactions/`@Transactional(readOnly = true)` or `setHint(HINT_READ_ONLY)` skip snapshots; use DTO projections for pure reads; batch with `hibernate.jdbc.batch_size`.
    - **Takeaway:** dirty checking trades convenience for an implicit write — know when it's enabled and opt out for read paths.

### How do optimistic and pessimistic locking differ in JPA?

Also relevant: [Database SQL](../database-sql/index.md)

??? question "Reveal answer"
    - **Optimistic = verify at write via `@Version`; pessimistic = hold a DB lock during the transaction.**
    - **Optimistic:** `@Version` column; update emits `UPDATE ... WHERE id=? AND version=?` — a concurrent change makes row count 0 → `OptimisticLockException`, and you retry. No locks held → best for read-mostly, low-contention data; works across detached entities and long conversations.
    - **Pessimistic:** `entityManager.lock(e, PESSIMISTIC_WRITE)` or `@Lock` on a query → `SELECT ... FOR UPDATE`; blocks concurrent writers until commit. Needed for high-contention invariants (stock decrement), but holds DB locks — deadlock-prone and doesn't span requests.
    - **Failure:** optimistic retry without an idempotency plan replays side effects; pessimistic locking inside a long transaction extends contention — combine with short transactions and lock ordering.
    - **Takeaway:** optimistic assumes conflict is rare and detects it; pessimistic assumes conflict is likely and serializes it.

### What is the difference between the first-level and second-level cache?

??? question "Reveal answer"
    - **L1 = the persistence context (per `EntityManager`/transaction, mandatory); L2 = a shared cache across sessions (optional, e.g. Ehcache/Redis via Hibernate regions).**
    - **L1:** guarantees identity (`find` twice in one session → same `==` instance), buffers writes for dirty checking — always on, scoped to one transaction; cleared on close.
    - **L2:** caches entities/collections/query results across sessions and requests; entities stored as dehydrated data, re-materialized per session (so no shared-mutable-entity problem).
    - **Failure:** L2 staleness when other applications/replicas write the same tables — invalidate via TTL, versioning, or only cache read-mostly reference data; `@Cacheable` alone doesn't handle multi-node coherence.
    - **Takeaway:** L1 is a correctness mechanism (identity + write batching); L2 is a performance tool with a consistency price.

### How would you insert or update one million records efficiently with Hibernate?

??? question "Reveal answer"
    - **Bypass the persistence context's per-entity machinery: batch JDBC statements, size batches, flush/clear periodically — or skip Hibernate for bulk paths.**
    - **Batching:** `hibernate.jdbc.batch_size=30-50` + `order_inserts`/`order_updates` (required or batching silently breaks); sequences must use `pooled`/`pooled-lo` optimizers — `IDENTITY` disables insert batching entirely.
    - **Memory:** every `persist`ed entity accumulates in the L1 context → `flush()` + `clear()` every N entities, else OOM and slow snapshot scans (flush cost grows with context size).
    - **Cheaper still:** stateless session (`StatelessSession` — no dirty checking/L1), JPQL `INSERT`/`UPDATE` for bulk ops, `JdbcTemplate.batchUpdate`, or `COPY` for true bulk loads.
    - **Failure:** naive `for (e : list) em.persist(e)` = 1M round trips + a 1M-entry persistence context — minutes instead of seconds.
    - **Takeaway:** ORM is for unit-of-work granularity; bulk data movement wants JDBC batching or set-based SQL.

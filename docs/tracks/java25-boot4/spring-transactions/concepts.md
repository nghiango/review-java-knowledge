# Concepts: Spring Transactions on Java 25 & Boot 4

!!! info "Delta from baseline"
    Baseline concepts in [`docs/topics/spring-transactions/concepts.md`](../../../topics/spring-transactions/concepts.md) detail `@Transactional` proxy interception, ACID properties, propagation, and isolation levels.
    This page covers the **modern concurrency and virtual thread interaction**: thread-confinement of Spring transactions, connection lease economics, and scoped metadata propagation.

---

## 1. The Thread-Bound Nature of `@Transactional`

A frequent misconception when adopting Java 25 Virtual Threads is assuming that `@Transactional` automatically spans child virtual threads or tasks forked within a `StructuredTaskScope`.

Spring transactions rely on `TransactionSynchronizationManager`:
- Database connections (`ConnectionHolder`) are bound to the current thread via `ThreadLocal`.
- Child virtual threads forked within a `StructuredTaskScope` **do not inherit the active database transaction or connection**.
- If a child thread performs database access, it either acquires a new connection from the pool (running in auto-commit mode or a separate transaction) or fails with a context error.

```mermaid
sequenceDiagram
    participant Main as Request Thread (@Transactional)
    participant DB as HikariCP Pool
    participant Scope as StructuredTaskScope
    participant Worker as Forked Virtual Thread

    Main->>DB: getConnection() [Leased to Main Thread]
    Main->>Scope: fork(workerTask)
    Note over Worker: Worker runs on distinct virtual thread!
    Worker->>DB: getConnection() [ACQUIRES SECOND CONNECTION!]
    Worker->>DB: INSERT item (AUTO-COMMIT)
    Main--xMain: Exception thrown in main thread!
    Main->>DB: ROLLBACK Main Connection
    Note over DB,Worker: Worker insert was ALREADY COMMITTED! Data corrupted!
```

---

## 2. Safe Transaction Orchestration Pattern

To safely combine parallel subtask fan-out with database transactions:

1. **Short Atomic Database Updates**: Execute database writes within short, isolated transaction blocks.
2. **Parallel Network Calls Outside DB Locks**: Execute `StructuredTaskScope` fan-out calls (e.g. inventory reservation, fraud checks, payment gateway calls) without holding a database connection.
3. **Commit State Updates**: Once external verifications succeed, record final state updates in another short atomic transaction.

---

## 3. Scoped Value Context Propagation

While database transactions remain thread-bound, transaction correlation IDs, tenant keys, and audit headers can be safely passed to virtual workers using **`ScopedValue`**:
- Zero memory allocation overhead when forking thousands of tasks.
- Bounded to the execution scope with zero manual `finally { tl.remove(); }` cleanup.


## Internals

!!! info "Delta from baseline"
    Baseline internals in [`docs/topics/spring-transactions/concepts.md`](../../../topics/spring-transactions/concepts.md) detail `TransactionInterceptor`, `PlatformTransactionManager`, and `TransactionSynchronizationManager`.
    This page covers **internal state storage and virtual thread scheduling**: why transaction synchronization remains thread-confined, connection holder lifecycles, and thread hops.

---

### 1. `TransactionSynchronizationManager` Internal Storage

At the core of Spring transaction management lies `TransactionSynchronizationManager`:

```java
public abstract class TransactionSynchronizationManager {
    private static final ThreadLocal<Map<Object, Object>> resources =
            new NamedThreadLocal<>("Transactional resources");

    private static final ThreadLocal<Set<TransactionSynchronization>> synchronizations =
            new NamedThreadLocal<>("Transaction synchronizations");

    private static final ThreadLocal<String> currentTransactionName =
            new NamedThreadLocal<>("Current transaction name");
    ...
}
```

Key characteristics:
1. **`NamedThreadLocal` Storage**: Resources (such as JDBC `ConnectionHolder`, Hibernate `SessionHolder`) are stored in a `ThreadLocal` keyed by `DataSource`.
2. **Thread Confinement**: When a thread calls `DataSourceUtils.getConnection(dataSource)`, it checks if `resources.get()` contains a connection for this `DataSource`. If present, that exact connection is returned.
3. **No Automatic Inheritance**: Neither platform nor virtual threads inherit `NamedThreadLocal` across thread hops or executors.

---

### 2. What Happens During Structured Concurrency

When calling `StructuredTaskScope.open()` inside a `@Transactional` block:

```mermaid
graph TD
    ParentTx["Parent Request Thread<br/>Transaction Active = true<br/>ConnectionHolder = Conn #1"]
    ParentTx -->|"scope.fork()"| Child1["Child Virtual Thread 1<br/>ThreadLocal empty!"]
    ParentTx -->|"scope.fork()"| Child2["Child Virtual Thread 2<br/>ThreadLocal empty!"]
    Child1 -->|Acquires Conn #2| DB[(PostgreSQL)]
    Child2 -->|Acquires Conn #3| DB
```

Because `Child1` and `Child2` execute on distinct virtual threads:
- Their `TransactionSynchronizationManager.isActualTransactionActive()` returns `false`.
- Database operations trigger independent connection acquisition, bypassing transaction management completely or creating nested, uncoordinated auto-commits.
- A failure in `ParentTx` rolls back `Conn #1` only; `Conn #2` and `Conn #3` are untouched.

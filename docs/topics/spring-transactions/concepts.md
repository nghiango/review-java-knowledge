# Spring Transactions Concepts

Understanding Spring transaction abstractions, proxy boundaries, propagation levels, isolation guarantees, and connection pool interactions is essential for building robust backend services.

## 1. Transaction Abstraction & Architecture

Spring decouples transaction management from underlying persistence technologies (JDBC, JPA, Hibernate, JTA) via the `PlatformTransactionManager` SPI:

```mermaid
flowchart TD
    Client([Caller]) --> Proxy[Spring AOP Proxy]
    Proxy --> TI[TransactionInterceptor]
    TI --> PTM[PlatformTransactionManager]
    PTM -->|DataSourceTransactionManager| JDBC[JDBC Connection]
    PTM -->|JpaTransactionManager| JPA[EntityManager / Hibernate]
    PTM -->|JtaTransactionManager| XA[Distributed XA 2PC]
    TI --> Target[Target Service Method]
```

### Core Abstractions
- **`PlatformTransactionManager`**: The core strategy interface with methods `getTransaction()`, `commit()`, and `rollback()`.
- **`TransactionDefinition`**: Defines propagation behavior, isolation level, timeout, and read-only status.
- **`TransactionStatus`**: Represents current transaction state (new transaction vs participating, rollback-only flag, savepoints).
- **`TransactionSynchronizationManager`**: Manages `ThreadLocal` storage of bound database connections and lifecycle callbacks (`beforeCommit`, `afterCommit`, `afterCompletion`).

---

## 2. Transaction Propagation Behaviors

Propagation defines how transaction boundaries behave when a transactional method calls another transactional method:

| Propagation | Behavior | Use Case |
|---|---|---|
| `REQUIRED` (Default) | Joins active transaction if one exists; creates a new one if none exists. | Standard CRUD service operations. |
| `REQUIRES_NEW` | Suspends active transaction and starts a completely independent new transaction with a new DB connection. | Audit logging, autonomous event dispatching. |
| `SUPPORTS` | Executes within active transaction if present; executes non-transactionally if none exists. | Read-only query helpers. |
| `MANDATORY` | Requires an active transaction; throws `IllegalTransactionStateException` if none exists. | Critical updates that must never run uncommitted. |
| `NOT_SUPPORTED` | Suspends active transaction and executes non-transactionally. | Long-running operations outside database locks. |
| `NEVER` | Throws exception if an active transaction exists. | Operations that cannot tolerate uncommitted locks. |
| `NESTED` | Executes within a nested transaction using JDBC Savepoints; rolls back inner failure without aborting outer transaction. | Partial retry or optional batch sub-tasks. |

---

## 3. Isolation Levels & Concurrency Anomalies

Isolation controls the degree to which transactional operations are isolated from concurrent transactions:

| Isolation Level | Dirty Reads | Non-Repeatable Reads | Phantom Reads |
|---|---|---|---|
| `READ_UNCOMMITTED` | Allowed | Allowed | Allowed |
| `READ_COMMITTED` (PostgreSQL / Oracle default) | Prevented | Allowed | Allowed |
| `REPEATABLE_READ` (MySQL default) | Prevented | Prevented | Allowed (InnoDB prevents via MVCC/Gap Locks) |
| `SERIALIZABLE` | Prevented | Prevented | Prevented |

---

## 4. Rollback Rules & Checked Exceptions

A common source of bugs is Spring's default rollback policy:

- **Unchecked Exceptions** (`RuntimeException`, `Error`): Trigger automatic transaction rollback.
- **Checked Exceptions** (`java.lang.Exception`, `IOException`): **Do NOT trigger rollback by default**; Spring commits the transaction.
- **Explicit Declaration**: To roll back on checked exceptions, specify `@Transactional(rollbackFor = Exception.class)`.

```mermaid
flowchart TD
    Ex[Exception Thrown in @Transactional] --> Check{Is Exception RuntimeException or Error?}
    Check -->|Yes| RB[Rollback Transaction]
    Check -->|No| Match{Matches rollbackFor attribute?}
    Match -->|Yes| RB
    Match -->|No| Commit[Commit Transaction!]
```

---

## 5. HikariCP Connection Pool Lifecycle & Sizing

HikariCP is the default high-performance JDBC connection pool in Spring Boot.

### The Pool Exhaustion Anti-Pattern
When a method annotated with `@Transactional` invokes a slow remote HTTP API:
1. Spring acquires a connection from the Hikari pool upon entering the method.
2. The thread performs the slow HTTP network call (2–5 seconds) while holding the database connection idle.
3. Under concurrent user traffic, all pool connections become occupied by waiting threads.
4. Unrelated services fail with `HikariPool-1 - Connection is not available, request timed out after 30000ms`.

### Pool Sizing Formula
According to PostgreSQL and HikariCP guidelines:

$$\text{Pool Size} = (\text{CPU Cores} \times 2) + \text{Effective Spindle Count}$$

---

## 6. `@TransactionalEventListener` and Transaction Synchronization

When domain events must trigger external side effects (e.g. sending emails, publishing Kafka messages):
- Normal `@EventListener` or `@Async` fires **immediately**, before the database transaction commits. If the transaction rolls back, the email has already been sent.
- `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` defers event processing until the physical database transaction has successfully committed.


## Internals

A deep dive into the internal execution mechanics of Spring's transaction interceptor, connection binding in `TransactionSynchronizationManager`, proxy generation, and commit/rollback sequence.

### 1. Transaction Interception Pipeline

When a client invokes a method on a transactional Spring bean, the call enters the `TransactionInterceptor`:

```mermaid
sequenceDiagram
    autonumber
    actor Caller
    participant Proxy as CGLIB / JDK Proxy
    participant TI as TransactionInterceptor
    participant TM as PlatformTransactionManager
    participant TSM as TransactionSynchronizationManager
    participant DS as HikariDataSource
    participant Target as Target Service Bean

    Caller->>Proxy: placeOrder()
    Proxy->>TI: invoke(MethodInvocation)
    TI->>TI: createTransactionIfNecessary()
    TI->>TM: getTransaction(definition)
    
    opt New Transaction
        TM->>DS: getConnection()
        DS-->>TM: java.sql.Connection
        TM->>TSM: bindResource(dataSource, connectionHolder)
        TM->>TSM: initSynchronization()
    end

    TI->>Target: proceed() (Execute Business Logic)
    
    alt Method throws Exception
        Target-->>TI: Exception thrown
        TI->>TI: completeTransactionAfterThrowing()
        alt Exception matches rollback rule
            TI->>TM: rollback(status)
            TM->>TSM: triggerAfterCompletion(STATUS_ROLLED_BACK)
        else Exception does not match (Checked Exception)
            TI->>TM: commit(status)
            TM->>TSM: triggerAfterCommit()
        end
    else Normal Execution
        Target-->>TI: Return Value
        TI->>TI: commitTransactionAfterReturning()
        TI->>TM: commit(status)
        TM->>TSM: triggerBeforeCommit()
        TM->>TM: connection.commit()
        TM->>TSM: triggerAfterCommit()
        TM->>TSM: triggerAfterCompletion(STATUS_COMMITTED)
    end

    TI->>TSM: unbindResource(dataSource)
    TI->>DS: connection.close() (Return to Pool)
    TI-->>Caller: Result
```

---

### 2. `TransactionSynchronizationManager` and `ThreadLocal` State

Spring manages transaction resources per-thread using `ThreadLocal` storage in `TransactionSynchronizationManager`:

- **`resources`** (`ThreadLocal<Map<Object, Object>>`): Maps `DataSource` or `EntityManagerFactory` to `ConnectionHolder` or `EntityManagerHolder`.
- **`synchronizations`** (`ThreadLocal<Set<TransactionSynchronization>>`): Ordered set of callbacks (`beforeCommit`, `afterCommit`, `afterCompletion`).
- **`currentTransactionName`** (`ThreadLocal<String>`): Method signature or transaction qualifier name.
- **`currentTransactionReadOnly`** (`ThreadLocal<Boolean>`): Flag for read-only optimization.
- **`actualTransactionActive`** (`ThreadLocal<Boolean>`): True when a physical transaction is active.

---

### 3. Propagation Resolution & Suspension

When an inner method executes with different propagation:

```mermaid
flowchart TD
    Invoke[Method Invocation] --> Check{Active Transaction Exists?}
    Check -->|No| CreateNew[Create New Transaction]
    Check -->|Yes| Prop{Propagation Type}

    Prop -->|REQUIRED| Join[Join Existing Transaction]
    Prop -->|SUPPORTS| Join
    Prop -->|MANDATORY| Join
    Prop -->|REQUIRES_NEW| Suspend[Suspend Outer: Unbind Connection -> Start New Transaction]
    Prop -->|NOT_SUPPORTED| SuspendNoTx[Suspend Outer -> Run Non-Transactionally]
    Prop -->|NEVER| ThrowEx[Throw IllegalTransactionStateException]
    Prop -->|NESTED| Savepoint[Create JDBC Savepoint on Existing Connection]
```

#### Suspension Mechanics in `REQUIRES_NEW`
1. `TransactionSynchronizationManager.unbindResource(dataSource)` removes the outer `ConnectionHolder` from `ThreadLocal`.
2. A `SuspendedResourcesHolder` preserves the outer connection, synchronizations, and transaction name.
3. The inner transaction acquires a **second physical connection** from HikariCP and binds it to `ThreadLocal`.
4. When the inner transaction completes, it commits, closes the second connection, and restores the suspended outer connection.

---

### 4. Why `UnexpectedRollbackException` Occurs

When two methods participate in the same physical transaction (`Propagation.REQUIRED`):

1. Outer `ServiceA` calls inner `ServiceB`.
2. `ServiceB` throws a `RuntimeException`.
3. `TransactionInterceptor` catches the exception in `ServiceB` and marks the physical `TransactionStatus` as **`rollback-only`**.
4. If `ServiceA` catches `ServiceB`'s exception in a `try-catch` block and attempts to complete normally, `TransactionInterceptor` attempts to commit.
5. The `PlatformTransactionManager` detects the `rollback-only` flag on the physical transaction.
6. It rolls back the database transaction and throws `UnexpectedRollbackException` to notify `ServiceA` that its requested commit was denied.

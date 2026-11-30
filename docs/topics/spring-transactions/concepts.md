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

## Transaction defaults and proxy boundaries

For imperative JDBC/JPA code, `@Transactional` is metadata interpreted by Spring's transactional
proxy. It does not make arbitrary Java code transactional just because the annotation is present.

| Attribute | Default | What it means |
|---|---|---|
| `propagation` | `REQUIRED` | Join an existing transaction or start one |
| `isolation` | `DEFAULT` | Use the underlying database's configured isolation |
| `readOnly` | `false` | No read-only optimization requested |
| `timeout` | Underlying transaction-system default | Not an automatic HTTP deadline |
| Rollback rule | Runtime exceptions and `Error` | Checked exceptions do not request rollback by default |

These are standard defaults; application-level configuration can customize rollback behavior.
A participating `REQUIRED` method does not create a new transaction with its own isolation/timeout:
those characteristics are normally established at the outer physical boundary. Existing-transaction
validation can be configured to reject certain mismatches instead of silently participating.

### Why an annotation sometimes does nothing

| Call | Transaction advice? | Fix / outcome |
|---|---|---|
| External caller → injected transactional bean | Yes, when proxy infrastructure is enabled and method is eligible | Normal managed service boundary |
| `this.save()` inside the same instance | No new interception | Extract the operation into an injected collaborator |
| Call on an object created with `new` | No Spring proxy | Use the managed bean or programmatic transaction management |
| `private` transactional method | Cannot be proxy-advised | Put the boundary on an eligible externally invoked method |
| `final` method with a class-based proxy | Cannot be overridden/intercepted | Use an appropriate non-final service boundary |
| Initialization callback invokes a transactional method on itself | Proxy boundary is not entered | Do not rely on self-invoked advice during initialization |

Public service methods are the clearest portable boundary. Spring 6 class-based proxies can also
support protected/package-visible methods by default; interface proxies require exposed public
interface methods. A final implementation method can still be invoked through an interface proxy —
the final-method restriction above concerns subclass-based interception.

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/selfinvocation/OrderService.java:8:19"
```

This service delegates across a bean boundary rather than calling a transactional helper on `this`.
The collaborator must itself be registered and transactionally advised. Annotation presence alone
is not evidence of a real database transaction; verify with the configured manager and database.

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
| `NESTED` | With an existing transaction, uses a savepoint if the manager/resource supports it; otherwise starts a transaction when none exists. | Optional sub-steps with supported JDBC savepoints. |

### Logical scopes vs physical transactions: concrete outcomes

Assume each inner call goes through a proxy and database connections are acquired:

| Sequence | Outcome | Connections |
|---|---|---|
| Outer `REQUIRED` → inner `REQUIRED` succeeds → outer commits | Both changes commit in one physical transaction | One shared connection |
| Outer `REQUIRED` → inner `REQUIRED` marks rollback-only → outer catches failure | Outer commit attempt normally throws `UnexpectedRollbackException`; both changes roll back | One shared connection |
| Outer `REQUIRED` → inner `REQUIRES_NEW` commits → outer rolls back | Inner change survives; outer change rolls back | Outer connection retained while a second serves the inner transaction |
| Outer transaction → inner `NESTED` fails → outer catches and continues | Roll back to savepoint; outer can commit its other work | Same connection, supported savepoint |
| Outer transaction → inner `NESTED` succeeds → outer rolls back | All changes roll back, including inner work | Same physical transaction |

A logical scope is one advised method's participation; a physical transaction is the actual database
commit/rollback unit. **Suspension does not return the outer connection to the pool or release its
locks.** `REQUIRES_NEW` under load can exhaust the pool while outer callers wait for inner connections.
It is not a way to make an audit record atomic with an outer order update.

`NESTED` is not an independent commit and not a portable nested JPA transaction. Manager support,
configuration, and JDBC savepoints matter; rolling JDBC back to a savepoint does not automatically
rewind an EntityManager's in-memory state. Test behavior against the real persistence stack.

---

## 3. Isolation Levels & Concurrency Anomalies

Isolation controls the degree to which transactional operations are isolated from concurrent transactions:

| Isolation Level | Dirty Reads | Non-Repeatable Reads | Phantom Reads |
|---|---|---|---|
| `READ_UNCOMMITTED` | Allowed | Allowed | Allowed |
| `READ_COMMITTED` (PostgreSQL / Oracle default) | Prevented | Allowed | Allowed |
| `REPEATABLE_READ` (MySQL default) | Prevented | Prevented | Allowed (InnoDB prevents via MVCC/Gap Locks) |
| `SERIALIZABLE` | Prevented | Prevented | Prevented |

The table describes standard minimum guarantees, **not identical database implementations**.
PostgreSQL treats `READ_UNCOMMITTED` as `READ_COMMITTED`; its `REPEATABLE_READ` prevents phantoms
but can still allow serialization anomalies. InnoDB distinguishes snapshot reads and locking reads;
its MVCC/locking behavior cannot be reduced to one universal phantom rule.

### Recognize the anomaly before choosing the fix

| Anomaly | Two-transaction example | Typical response |
|---|---|---|
| Dirty read | T1 writes balance 50 without committing; T2 reads 50; T1 rolls back | At least read committed |
| Non-repeatable read | T1 reads balance 100; T2 commits 80; T1 rereads and gets 80 | A stable snapshot or appropriate locking |
| Phantom | T1 counts matching orders; T2 inserts a matching row; T1 repeats the query and sees another row | Database-specific snapshot, range locking, or serializable semantics |
| Lost update | Both read stock 10; both write 9 after selling one | Atomic SQL update, optimistic version check, or pessimistic locking |
| Write skew | Two doctors each see the other on duty; each switches their own row off | Serializable transaction with retry, or a deliberately locked shared invariant |

Isolation does not replace constraints or concurrency control. Serializable transactions can fail
with serialization errors rather than waiting until all conflicts disappear. Retry the **whole
transaction** with bounded attempts/backoff when safe; do not retry a single SQL statement inside
an already-aborted PostgreSQL transaction. External side effects need idempotency across retries.

---

## 4. Rollback Rules & Checked Exceptions

A common source of bugs is Spring's default rollback policy:

- **Unchecked Exceptions** (`RuntimeException`, `Error`): Trigger automatic transaction rollback.
- **Checked Exceptions** (`java.lang.Exception`, `IOException`): **Do NOT trigger rollback by default**; Spring commits the transaction.
- **Explicit Declaration**: To roll back on checked exceptions, specify `@Transactional(rollbackFor = Exception.class)`.
- **Opt out deliberately** with `noRollbackFor = SomeBusinessException.class` when committing
  despite that exception is valid. The strongest matching rule wins; prefer exception classes
  over broad name patterns. A database/provider failure may already have made the transaction
  rollback-only, which `noRollbackFor` cannot repair.
- **Caught exceptions:** if the method catches a failure and returns normally, the interceptor
  cannot apply exception-based rules to that hidden failure. It may attempt commit, but a previously
  set rollback-only flag can still force rollback. Never assume catch-and-log restores a usable transaction.
- **Commit can fail too:** constraint checking, JPA flush, serialization conflicts, or connectivity
  can fail after the method body returns. A successful method return inside the target is not proof
  that the proxy's commit succeeded.

Example: checked `OrderValidationException` crosses the proxy → default rules attempt commit;
`rollbackFor = OrderValidationException.class` requests rollback. If an inner participating scope
already marked rollback-only, catching it in the outer service does not undo that marker.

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
1. The transaction manager obtains/binds resources; physical connection acquisition may occur at entry or be deferred by JPA/lazy datasource handling. Once database work acquires it, the transaction normally retains it until completion.
2. The thread performs the slow HTTP network call (2–5 seconds) while holding the database connection idle.
3. Under concurrent user traffic, all pool connections become occupied by waiting threads.
4. Unrelated services fail with `HikariPool-1 - Connection is not available, request timed out after 30000ms`.

### Pool Sizing Formula
A historical starting heuristic is:

$$\text{Pool Size} \approx (\text{CPU Cores} \times 2) + \text{Effective Spindle Count}$$

This is **not a universal sizing formula**. Measure database throughput, lock waits, connection
hold time, pool acquisition latency, and pending borrowers. Account for the aggregate pools across
all application replicas and leave database headroom. Larger pools can worsen database contention.
Nested `REQUIRES_NEW` creates additional connection demand; virtual threads do not increase database
capacity. Hikari's acquisition `connectionTimeout` limits waiting for a connection, not query duration.

---

## 6. `@TransactionalEventListener` and Transaction Synchronization

When domain events must trigger external side effects (e.g. sending emails, publishing Kafka messages):
- Normal `@EventListener` executes synchronously by default during publication, often before commit.
  An `@Async` listener runs independently and can execute before **or after** commit; neither is
  commit-coordinated by default.
- `@TransactionalEventListener` defaults to `AFTER_COMMIT`. Other phases are `BEFORE_COMMIT`,
  `AFTER_ROLLBACK`, and `AFTER_COMPLETION`. With no transaction it normally does not run unless
  `fallbackExecution=true`.

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/asynctransaction/OrderNotificationListener.java:13:20"
```

The listener records a dispatch only after successful commit; this teaching example uses a list,
not a durable email transport. `AFTER_COMMIT` does not mean asynchronous execution: a synchronous
listener can still delay the caller, and its failure cannot undo the already-committed order.
New database writes in an after-commit callback need a deliberately separate transaction.

**Crash window:** database commits → process crashes → listener never publishes the message.
For required eventual delivery, write an outbox record with the business change in the same local
transaction, then relay it with retries and idempotent consumers. After-commit notification alone
is appropriate only when losing that notification is acceptable or recoverable elsewhere.

## 7. Read-only transactions and timeouts

| Setting | What it does | What it does not guarantee |
|---|---|---|
| `readOnly=true` | Requests provider/JDBC/database read-only optimizations; Hibernate integration can reduce flushing/dirty-checking work | Universal write prevention, automatic replica routing, or an immutable persistence context |
| `timeout=5` | Requests a five-second timeout for a newly started transaction, enforced through supported manager/resource operations | Interrupting arbitrary Java code, cancelling every JDBC driver operation, or timing out an HTTP call |

**Example:** a report service joins an outer read-write `REQUIRED` transaction despite declaring
`readOnly=true`; it has not created a separate read-only physical transaction. To prevent writes,
use appropriate permissions/database enforcement rather than relying only on the annotation.

Likewise, a timeout does not stop a hung HTTP client at the five-second mark. Configure explicit
HTTP connect/read deadlines, database statement/lock timeouts, and pool-acquisition timeouts for
their own boundaries. Observe how the actual manager and driver enforce them.

## 8. Threads, async tasks, and programmatic boundaries

Imperative JDBC/JPA transactions bind resources to the **executing thread**. `@Async`, executor
submission, and `CompletableFuture.supplyAsync` do not copy the caller's transaction. This remains
true for virtual threads. Reactive transaction management uses Reactor context instead; do not
apply the imperative ThreadLocal model to WebFlux transaction flows.

**Example:** caller starts T1 → submits worker → worker calls a transactional collaborator → worker
starts T2 → caller rolls back T1. T2 can still commit. Waiting with `join()` does not merge the two
transactions. Pass immutable identifiers to workers and avoid sharing managed JPA entities or
EntityManagers across threads. Prefer commit-coordinated publication when a worker needs committed data.

### `TransactionTemplate`: make the boundary visible

Use `TransactionTemplate` when one method must alternate short database units with non-transactional
work. Configure a template from the appropriate manager; its `execute`/`executeWithoutResult`
callback is the transaction scope. Runtime failures trigger rollback; `status.setRollbackOnly()`
requests rollback without throwing. Choose propagation deliberately: a default template still joins
an existing transaction, so wrapping a callback does not automatically shorten an outer transaction.

The existing checkout implementation uses collaborator methods for the same boundary structure:

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/externalcall/CheckoutOrchestrator.java:16:33"
```

Expected flow: pending-order transaction commits → remote payment outside that transaction →
status-update transaction commits. A template can replace the transactional collaborator calls,
but the orchestrator must remain outside any enclosing transaction if the remote call is to be
outside it. This is not atomic across payment and database: reconcile failures, use payment
idempotency keys, and provide retry/compensation when payment succeeds but final persistence fails.

**Trade-off:** annotations keep service-level boundaries declarative; templates expose fine-grained
boundaries but couple orchestration to transaction APIs. Neither can roll back an ordinary remote
HTTP side effect as part of a local database transaction.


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
        else Exception does not match rollback rules
            TI->>TM: commit(status)
            TM->>TSM: beforeCommit and beforeCompletion callbacks
            TM->>TM: Flush as required and physically commit
            TM->>TSM: afterCommit and afterCompletion callbacks
            TM-->>TI: Commit completed; original exception still propagates
        end
    else Normal Execution
        Target-->>TI: Return Value
        TI->>TI: commitTransactionAfterReturning()
        TI->>TM: commit(status)
        TM->>TSM: beforeCommit callbacks, then beforeCompletion
        TM->>TM: Flush as required and physically commit
        TM->>TSM: afterCommit callbacks, then afterCompletion
        TM-->>TI: Commit completed
    end

    TM->>TSM: Unbind resources during completion cleanup
    TM->>DS: Release connection to pool
    TI-->>Caller: Return result or propagate exception
```

---

This is a simplified **new imperative JDBC transaction** path, not a universal sequence for JPA,
JTA, reactive transactions, or participating scopes. Lazy resource acquisition can defer borrowing.
The transaction manager owns physical completion and cleanup; participating method returns do not
physically commit. Flush/commit/callback failures require error paths not shown here, and the
`beforeCommit` callback alone is never a promise that commit will succeed.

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
    Invoke["Proxied transactional invocation"] --> Check{"Existing transaction?"}
    Check -->|No| None{"Propagation?"}
    None -->|"REQUIRED / REQUIRES_NEW / NESTED"| New["Start physical transaction"]
    None -->|MANDATORY| Missing["Throw IllegalTransactionStateException"]
    None -->|"SUPPORTS / NOT_SUPPORTED / NEVER"| Plain["Run without physical transaction"]
    Check -->|Yes| Existing{"Propagation?"}
    Existing -->|"REQUIRED / SUPPORTS / MANDATORY"| Join["Join existing physical transaction"]
    Existing -->|REQUIRES_NEW| Suspend["Suspend outer resources; start independent transaction"]
    Existing -->|NOT_SUPPORTED| Pause["Suspend outer; run without transaction"]
    Existing -->|NEVER| Reject["Throw IllegalTransactionStateException"]
    Existing -->|NESTED| Supported{"Savepoints / nesting supported?"}
    Supported -->|Yes| Savepoint["Savepoint within existing transaction"]
    Supported -->|No| Unsupported["Reject unsupported nesting"]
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

## Related

- [Spring Core: proxy boundaries](../spring-core/concepts.md)
- [JPA and Hibernate](../jpa-hibernate/concepts.md)
- [Code review](code-review.md)
- [Production scenarios](production.md)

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

#### Example 1: self-invocation versus an injected collaborator

=== "Broken"

    ```java
    --8<-- "modules/07-spring-transactions/broken-examples/self-invocation/OrderService.java:9:19"
    ```

    Calling `processOrder()` on the managed bean does not intercept its internal `placeOrder()` call.
    The unannotated entry method has not started a transaction; `placeOrder()` is an ordinary call
    on the same target object despite its annotation.

=== "Correct"

    **Caller with constructor-injected collaborator:**

    ```java
    --8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/selfinvocation/OrderService.java:8:19"
    ```

    **Transactional method on that separate collaborator:**

    ```java
    --8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/selfinvocation/OrderPlacementCollaborator.java:13:17"
    ```

    Spring injects the collaborator's proxy. The call crosses that proxy, which can start a transaction
    before executing `placeOrder()`. Both objects must be registered and transactional infrastructure
    must be enabled. The lab collaborator uses an in-memory map internally: this snippet demonstrates
    call structure, not database rollback of map changes.

**Subtlety:** self-invocation does not remove an already-active outer transaction. If `processOrder()`
itself were transactional and externally invoked, its work could share that transaction. But an
inner `REQUIRES_NEW`, timeout, isolation, or rollback policy would still not be applied by a bypassed proxy.

#### Example 2: `new` creates the target, not the transaction proxy

The following test fixture has one eligible public transactional method. Its return value observes
Spring's thread-bound transaction state, so the contrast is visible without database side effects:

```java
--8<-- "modules/07-spring-transactions/src/test/java/lab/springtransactions/TransactionProxyBoundaryTest.java:66:70"
```

=== "Broken"

    ```java
    --8<-- "modules/07-spring-transactions/src/test/java/lab/springtransactions/TransactionProxyBoundaryTest.java:28:32"
    ```

    Outside an existing transaction, this returns false: plain construction never applies the advice.

=== "Correct"

    ```java
    --8<-- "modules/07-spring-transactions/src/test/java/lab/springtransactions/TransactionProxyBoundaryTest.java:20:26"
    ```

    The context-managed reference enters the proxy and observes true. In business services, prefer
    constructor injection of that reference rather than calling `getBean()` repeatedly.

A `new` expression **inside a registered `@Bean` factory is different**: Spring manages the factory's
returned object and can wrap it. The problem is retaining a manually constructed unmanaged object,
not the mere presence of the `new` keyword.

#### Example 3: private annotation versus a public managed boundary

=== "Broken"

    ```java
    --8<-- "modules/07-spring-transactions/broken-examples/transaction-on-private-method/InventoryService.java:9:20"
    ```

    The private method cannot be overridden by a class proxy or exposed by an interface proxy.
    Its annotation cannot establish the intended transaction. The internal call also bypasses advice.

=== "Correct"

    ```java
    --8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/publicboundary/StockReservationCollaborator.java:13:20"
    ```

    Invoke this public method through an injected collaborator proxy. Alternatively, make the
    externally invoked public service method the boundary when the whole operation should be atomic.
    Merely changing the private helper to public while keeping the self-call does not fix interception.
    This collaborator's map is illustrative state, not a transactional database resource.

#### Example 4: a final method on a class-based proxy

The test explicitly enables class-based transaction proxies. This deliberately ineligible fixture
method returns false when called without an existing transaction:

```java
--8<-- "modules/07-spring-transactions/src/test/java/lab/springtransactions/TransactionProxyBoundaryTest.java:85:88"
```

**Fix:** use an eligible non-final method such as `transactionActive()` above on the managed bean,
or an appropriate public interface boundary with a JDK proxy. Do not treat JDK proxying as a fix for
private methods or self-invocation. A final *class* cannot be subclass-proxied at all and normally
causes proxy creation to fail rather than quietly making a usable class proxy.

#### Example 5: self-invoked initialization versus a later collaborator call

=== "Broken"

    ```java
    --8<-- "modules/07-spring-transactions/src/test/java/lab/springtransactions/TransactionProxyBoundaryTest.java:91:107"
    ```

    `@PostConstruct` calls `load()` on its own target. The annotation is not entered through a proxy,
    and the fixture records false. Initialization should not assume that its own transactional advice
    has become an external service boundary.

=== "Correct"

    ```java
    --8<-- "modules/07-spring-transactions/src/test/java/lab/springtransactions/TransactionProxyBoundaryTest.java:109:125"
    ```

    This separate coordinator waits until regular singleton creation completes, then calls the
    injected managed service. The fixture records true. In a Boot application, an `ApplicationRunner`
    calling an injected transactional collaborator is another explicit startup option. Neither choice
    makes slow remote warm-up work safe or supplies a timeout automatically.

#### How the proxy examples are verified

`TransactionProxyBoundaryTest` registers the fixtures as beans with
`@EnableTransactionManagement(proxyTargetClass = true)` and a minimal
`AbstractPlatformTransactionManager` test implementation. It exercises **real Spring proxy advice
and transaction synchronization**, but deliberately has no database: passing these tests does not
prove SQL commit/rollback or connection behavior. The JDBC examples below cover the persistence-facing
code separately. Run these probes outside a test-managed transaction so an ambient transaction
cannot hide a bypass.

**Memory cue:** a transactional annotation is a recipe for advice; the call must actually enter the
managed proxy. Verify the call path before changing propagation or rollback rules.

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

### One scenario for all seven modes: order service → audit service

Assume an external caller invokes a managed `OrderService.placeOrder()`, which calls a **different
injected bean**, `AuditService`. Only the audit method's propagation changes between examples.
Calls on `this` would bypass the audit proxy, so its annotation would not introduce this behavior.
The examples describe transaction boundaries, not a recommendation that every audit should use the
same propagation.

**Notation:** T1 is the outer physical transaction; T2 is an independent inner one; S1 is a savepoint.
"No transaction" means no physical transaction established by this boundary, not "SQL cannot run".
JDBC autocommit and repository methods can introduce different behavior below it.

```mermaid
flowchart LR
    Caller["Caller (no transaction)"] --> OrderProxy["OrderService proxy<br/>@Transactional REQUIRED"]
    OrderProxy -->|"begin T1"| OrderInsert["insert into propagation_orders"]
    OrderInsert --> AuditProxy["AuditService proxy<br/>propagation under test"]
    AuditProxy -->|"join / suspend / savepoint / reject"| AuditInsert["insert into propagation_audit"]
    AuditInsert -->|"optional AuditFailure"| Catch["OrderService catches AuditFailure"]
    Catch -->|"optional OuterFailure"| Finish["commit or roll back T1"]
```

#### Shared setup used by every mode

`PropagationJdbcExample` is a self-contained **JDBC lab configuration**, not a production audit
implementation. Register a PostgreSQL `DataSource` and this configuration in an
`AnnotationConfigApplicationContext`, then obtain `OrderService`/`AuditService` from the context.
Do not construct those services yourself: the annotations require their managed proxies.
Use a disposable database, JDBC autocommit enabled outside transactions, and a pool with at least
two available connections. Call `createTables(jdbc)` once in an empty schema before running scenarios;
the audit table deliberately has no foreign key to the uncommitted order.

**1. Real transaction manager, JDBC, and two separate managed services.**

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:13:35"
```

**2. Lab tables and deliberate failure types.** These create new lab tables; the helper does not drop
or reset data.

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:37:44"
```

**3. The audit write shared by all seven methods.** `record` inserts a row, then optionally throws an
unchecked `AuditFailure`. The flag makes the experiment reproducible; it is not API design advice.

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:47:51"

--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:88:93"
```

**4. The outer caller.** Each switch branch enters the injected audit bean's proxy. `failInner` asks
the audit operation to fail after its insert; `failOuter` asks the order transaction to fail afterward.
Only the deliberate `AuditFailure` is caught; any other exception propagates and rolls back T1.

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:96:128"
```

Each mode below shows: **the annotated audit method → the call → the flow → the resulting rows**.
Check both tables from a **separate connection after the call finishes**, including after an
exception, and use fresh order IDs per run. Results are expected PostgreSQL/JDBC behavior, not
claimed executed output; verifying them requires the configured database and pool.

#### `REQUIRED`: share one all-or-nothing unit

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:53:56"
```

**Call:** `orders.placeOrder("required-1", Propagation.REQUIRED, true, false)`

```mermaid
sequenceDiagram
    autonumber
    participant Caller
    participant Order as OrderService proxy
    participant Audit as AuditService proxy
    participant DB as Database
    Caller->>Order: placeOrder("required-1", REQUIRED, failInner=true)
    Order->>DB: begin T1
    Order->>DB: insert order "required-1" in T1
    Order->>Audit: required("required-1", true)
    Note over Audit: T1 exists, so join T1
    Audit->>DB: insert audit row in T1
    Audit-->>Order: AuditFailure, shared T1 marked rollback-only
    Note over Order: catch AuditFailure and return normally
    Order->>DB: commit requested, but T1 is rollback-only, so roll back
    Order-->>Caller: UnexpectedRollbackException
```

| `propagation_orders` | `propagation_audit` | Caller sees |
|---|---|---|
| absent | absent | `UnexpectedRollbackException` |

- **Why:** both logical scopes share T1. Catching the exception does not clear the rollback-only flag.
- **No outer transaction:** the audit method starts its own transaction and completes it on return.
- **Choose it:** changes must succeed or fail together. This is the normal service default.

#### `REQUIRES_NEW`: independent outcome, extra resources

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:58:61"
```

**Call:** `orders.placeOrder("new-1", Propagation.REQUIRES_NEW, false, true)`

```mermaid
sequenceDiagram
    autonumber
    participant Caller
    participant Order as OrderService proxy
    participant Audit as AuditService proxy
    participant DB as Database
    Caller->>Order: placeOrder("new-1", REQUIRES_NEW, failOuter=true)
    Order->>DB: begin T1 on connection 1
    Order->>DB: insert order "new-1" in T1
    Order->>Audit: requiresNew("new-1", false)
    Note over Audit: suspend T1, connection 1 and its locks stay held
    Audit->>DB: begin T2 on connection 2
    Audit->>DB: insert audit row in T2
    Audit->>DB: commit T2
    Note over Audit: resume T1
    Audit-->>Order: return normally
    Note over Order: throw OuterFailure
    Order->>DB: roll back T1
    Order-->>Caller: OuterFailure
```

| `propagation_orders` | `propagation_audit` | Caller sees |
|---|---|---|
| absent | present | `OuterFailure` |

- **Why:** T2 committed before T1 failed; rolling back T1 cannot undo T2.
- **No outer transaction:** starts and completes a new transaction normally.
- **Choose it:** an intentionally independent record must survive outer rollback. Record an attempt
  or failure truthfully, not "order succeeded" before T1 has committed.
- **Cost:** T2 needs a second connection and can block on locks still held by suspended T1. Do not
  make the inner insert depend on an uncommitted parent row from T1; foreign-key checks can block/fail.

#### `SUPPORTS`: join if present, otherwise do not require a transaction

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:63:66"
```

**Calls:** `orders.placeOrder("supports-1", Propagation.SUPPORTS, true, false)`, then separately
`audit.supports("supports-direct", true)` from code that has no transaction.

```mermaid
sequenceDiagram
    autonumber
    participant Caller
    participant Order as OrderService proxy
    participant Audit as AuditService proxy
    participant DB as Database
    alt via placeOrder, so T1 exists
        Caller->>Order: placeOrder("supports-1", SUPPORTS, failInner=true)
        Order->>DB: begin T1, insert order
        Order->>Audit: supports("supports-1", true)
        Note over Audit: T1 exists, so join T1
        Audit->>DB: insert audit row in T1
        Audit-->>Order: AuditFailure, T1 marked rollback-only
        Order->>DB: roll back T1
        Order-->>Caller: UnexpectedRollbackException
    else direct call, no transaction
        Caller->>Audit: supports("supports-direct", true)
        Note over Audit: no transaction, so none is created
        Audit->>DB: insert audit row, autocommitted
        Audit-->>Caller: AuditFailure, nothing to roll back
    end
```

| Call | `propagation_orders` | `propagation_audit` | Caller sees |
|---|---|---|---|
| via `placeOrder` | `supports-1` absent | `supports-1` absent | `UnexpectedRollbackException` |
| direct | — | `supports-direct` present | `AuditFailure` |

- **Why:** the same method is atomic with its caller in one case and autocommitted in the other.
- **Choose it:** helpers designed to work in either context, often reads. It does not mean read-only,
  and is a poor way to guarantee atomic writes. Multiple reads without a transaction need not share
  one snapshot. Synchronization/resource-sharing details depend on the transaction manager.

#### `MANDATORY`: caller must supply the unit of work

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:68:71"
```

**Calls:** `orders.placeOrder("mandatory-1", Propagation.MANDATORY, false, false)`, then separately
`audit.mandatory("mandatory-direct", false)` without a transaction.

```mermaid
sequenceDiagram
    autonumber
    participant Caller
    participant Order as OrderService proxy
    participant Audit as AuditService proxy
    participant DB as Database
    alt via placeOrder, so T1 exists
        Caller->>Order: placeOrder("mandatory-1", MANDATORY)
        Order->>DB: begin T1, insert order
        Order->>Audit: mandatory("mandatory-1", false)
        Note over Audit: T1 exists, so join T1
        Audit->>DB: insert audit row in T1
        Audit-->>Order: return normally
        Order->>DB: commit T1
        Order-->>Caller: return normally
    else direct call, no transaction
        Caller->>Audit: mandatory("mandatory-direct", false)
        Note over Audit: no transaction, reject before the method body runs
        Audit-->>Caller: IllegalTransactionStateException
    end
```

| Call | `propagation_orders` | `propagation_audit` | Caller sees |
|---|---|---|---|
| via `placeOrder` | `mandatory-1` present | `mandatory-1` present | success |
| direct | — | `mandatory-direct` absent | `IllegalTransactionStateException` |

- **Choose it:** an internal write helper must never run independently of its caller's transaction.
  It requires a transaction, not proof that the caller will eventually commit.

#### `NOT_SUPPORTED`: explicitly step outside the caller's transaction

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:73:76"
```

**Call:** `orders.placeOrder("not-supported-1", Propagation.NOT_SUPPORTED, false, true)`

```mermaid
sequenceDiagram
    autonumber
    participant Caller
    participant Order as OrderService proxy
    participant Audit as AuditService proxy
    participant DB as Database
    Caller->>Order: placeOrder("not-supported-1", NOT_SUPPORTED, failOuter=true)
    Order->>DB: begin T1 on connection 1
    Order->>DB: insert order in T1
    Order->>Audit: notSupported("not-supported-1", false)
    Note over Audit: suspend T1, connection 1 and its locks stay held
    Audit->>DB: insert audit row on connection 2, autocommitted
    Note over Audit: resume T1
    Audit-->>Order: return normally
    Note over Order: throw OuterFailure
    Order->>DB: roll back T1
    Order-->>Caller: OuterFailure
```

| `propagation_orders` | `propagation_audit` | Caller sees |
|---|---|---|
| absent | present | `OuterFailure` |

- **Why:** the audit insert ran outside T1, so the T1 rollback cannot undo it.
- **No outer transaction:** proceeds non-transactionally.
- **Choose it:** work explicitly designed not to participate. This does **not** release T1's connection
  or locks. For slow remote calls, prefer an orchestrator outside the transaction with short database
  collaborators rather than suspending an already resource-holding transaction.

#### `NEVER`: fail if a transaction would be present

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:78:81"
```

**Calls:** `orders.placeOrder("never-1", Propagation.NEVER, false, false)`, then separately
`audit.never("never-direct", false)` without a transaction.

```mermaid
sequenceDiagram
    autonumber
    participant Caller
    participant Order as OrderService proxy
    participant Audit as AuditService proxy
    participant DB as Database
    alt via placeOrder, so T1 exists
        Caller->>Order: placeOrder("never-1", NEVER)
        Order->>DB: begin T1, insert order
        Order->>Audit: never("never-1", false)
        Note over Audit: T1 exists, reject before the method body runs
        Audit-->>Order: IllegalTransactionStateException, not caught
        Order->>DB: roll back T1
        Order-->>Caller: IllegalTransactionStateException
    else direct call, no transaction
        Caller->>Audit: never("never-direct", false)
        Audit->>DB: insert audit row, autocommitted
        Audit-->>Caller: return normally
    end
```

| Call | `propagation_orders` | `propagation_audit` | Caller sees |
|---|---|---|---|
| via `placeOrder` | `never-1` absent | `never-1` absent | `IllegalTransactionStateException` |
| direct | — | `never-direct` present | success |

- **Why:** the exception is not the caught `AuditFailure`, so it escapes `placeOrder` and rolls back T1.
- **Choose it:** enforce a deliberate non-transactional calling contract. Unlike `NOT_SUPPORTED`,
  it rejects the accidental transactional caller rather than hiding the mismatch by suspension.

#### `NESTED`: partial undo inside one physical transaction

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/PropagationJdbcExample.java:83:86"
```

**Calls:** `orders.placeOrder("nested-1", Propagation.NESTED, true, false)`, then
`orders.placeOrder("nested-2", Propagation.NESTED, false, true)`.

```mermaid
sequenceDiagram
    autonumber
    participant Caller
    participant Order as OrderService proxy
    participant Audit as AuditService proxy
    participant DB as Database
    alt inner fails, outer continues
        Caller->>Order: placeOrder("nested-1", NESTED, failInner=true)
        Order->>DB: begin T1, insert order
        Order->>Audit: nested("nested-1", true)
        Audit->>DB: create savepoint S1 in T1
        Audit->>DB: insert audit row in T1
        Audit->>DB: roll back to S1
        Audit-->>Order: AuditFailure, T1 is not rollback-only
        Note over Order: catch AuditFailure and continue
        Order->>DB: commit T1
        Order-->>Caller: return normally
    else inner succeeds, outer fails
        Caller->>Order: placeOrder("nested-2", NESTED, failOuter=true)
        Order->>DB: begin T1, insert order
        Order->>Audit: nested("nested-2", false)
        Audit->>DB: create savepoint S1, insert audit row, release S1
        Audit-->>Order: return normally
        Note over Order: throw OuterFailure
        Order->>DB: roll back T1, including the nested insert
        Order-->>Caller: OuterFailure
    end
```

| Call | `propagation_orders` | `propagation_audit` | Caller sees |
|---|---|---|---|
| `nested-1` (inner fails) | present | absent | success |
| `nested-2` (outer fails) | absent | absent | `OuterFailure` |

- **Why:** a savepoint undoes only the inner part, but it still belongs to T1; there is no inner commit.
- **No outer transaction:** starts a physical transaction, like `REQUIRED`.
- **Choose it:** recoverable partial work with verified manager/savepoint support
  (`DataSourceTransactionManager` allows it by default). If the exception escapes the outer
  boundary too, the outer rollback rules still roll back everything. This does not recover every
  database error.

#### Compare all seven results side by side

| Mode | Demonstrated call | Order row | Audit row | Caller sees |
|---|---|---|---|---|
| `REQUIRED` | inner fails, caught | absent | absent | `UnexpectedRollbackException` |
| `REQUIRES_NEW` | outer fails | absent | present | `OuterFailure` |
| `SUPPORTS` | inner fails, caught | absent | absent | `UnexpectedRollbackException` |
| `MANDATORY` | both succeed | present | present | success |
| `NOT_SUPPORTED` | outer fails | absent | present | `OuterFailure` |
| `NEVER` | called inside T1 | absent | absent | `IllegalTransactionStateException` |
| `NESTED` | inner fails, caught | present | absent | success |

### Quick choice: what relationship should the inner work have to the outer work?

| Requirement | Candidate |
|---|---|
| Same atomic outcome | `REQUIRED` |
| Same outcome, and reject an absent caller transaction | `MANDATORY` |
| Independent commit/rollback | `REQUIRES_NEW` |
| Optional participation | `SUPPORTS` |
| Deliberately suspend participation | `NOT_SUPPORTED` |
| Reject a transactional caller | `NEVER` |
| Savepoint-based partial rollback, still subject to outer commit | `NESTED` |

**Memory cue:** required = join/create; requires-new = suspend/create; supports = join/none;
mandatory = join/error; not-supported = suspend/none; never = error/none; nested = savepoint/create.
Suspension and nesting support depend on the transaction manager; do not assume arbitrary JTA/JPA
configurations support all these examples identically.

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

## 3. Isolation Levels & Concurrency Anomalies (PostgreSQL)

This lab's default database is **PostgreSQL** (the integration tests use `postgres:17-alpine`).
Everything below describes what PostgreSQL actually does, and every outcome in the result tables is
asserted by `PostgresIsolationIntegrationTest` on two real connections.

Isolation controls what one **database transaction** can observe of other, concurrent transactions.
It is unrelated to Java thread visibility.

### What PostgreSQL guarantees at each level

| Spring `Isolation` | PostgreSQL runs | Snapshot taken | Dirty read | Non-repeatable read | Phantom | Lost update (read → compute → write) | Write skew |
|---|---|---|---|---|---|---|---|
| `READ_UNCOMMITTED` | **read committed** | per statement | never | possible | possible | possible, silent | possible |
| `READ_COMMITTED` (**PostgreSQL default**, what `Isolation.DEFAULT` gives) | read committed | per statement | never | possible | possible | possible, silent | possible |
| `REPEATABLE_READ` | snapshot isolation | first statement of the transaction | never | prevented | **prevented** | rejected with `40001` | **possible** |
| `SERIALIZABLE` | Serializable Snapshot Isolation (SSI) | first statement of the transaction | never | prevented | prevented | rejected with `40001` | rejected with `40001` |

??? note "How this differs from the SQL standard and other databases"
    The SQL standard only sets *minimums*: read uncommitted may show dirty reads, and repeatable
    read may show phantoms. PostgreSQL is stricter at both levels. MySQL InnoDB defaults to
    repeatable read and mixes snapshot reads with locking reads; Oracle has no repeatable read.
    Do not carry these PostgreSQL results to another engine without testing it.

### Four PostgreSQL rules that explain every result

1. **MVCC: readers never block writers, and writers never block readers.** A query reads a
   *snapshot* of committed row versions. Nobody ever sees another transaction's uncommitted row.
2. **The snapshot's lifetime is the isolation level.** Read committed takes a new snapshot for each
   statement. Repeatable read and serializable take one snapshot at the transaction's first
   statement and keep it until the end.
3. **Writers still lock rows.** Two transactions updating the *same* row queue on a row lock. When
   the first one commits, the second one's outcome depends on the level:

    ```mermaid
    flowchart TD
        A["T1 runs UPDATE on a row that T2 changed and committed after T1's snapshot"] --> B{"T1 isolation?"}
        B -->|"READ COMMITTED"| C["Re-read the newest committed row version,<br/>re-check the WHERE clause, apply the update"]
        C --> D["Statement succeeds.<br/>Values T1 computed earlier in Java may now be stale"]
        B -->|"REPEATABLE READ or SERIALIZABLE"| E["Refuse to update a version T1 never saw"]
        E --> F["ERROR 40001: could not serialize access due to concurrent update.<br/>T1 is aborted"]
    ```

4. **`SERIALIZABLE` also tracks what you *read*.** SSI records read/write dependencies between
   transactions. If they form a pattern that no serial order could produce, PostgreSQL aborts one of
   them with `40001 could not serialize access due to read/write dependencies among transactions`,
   even when they updated different rows.

`40001` (`serialization_failure`) is the signal to **retry the whole transaction**. Spring translates
it to a `ConcurrencyFailureException` subtype. After any error, PostgreSQL rejects further
statements in that transaction (`25P02`) until it rolls back, so a retry must open a new transaction.

### The harness: T1 and T2 on two real connections

`IsolationJdbcExample` forces each interleaving explicitly: T1 runs on the calling thread, and T2
runs to completion on a second thread and a second pooled connection while T1 stays open. There are
no sleeps and no simulated outcomes.

**Shared state and the "run T2 while T1 is open" step:**

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:22:32"
```

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:210:220"
```

`TransactionTemplate.setIsolationLevel` sets the same metadata as
`@Transactional(isolation = ...)`. `DataSourceTransactionManager` applies it to the JDBC connection
before the transaction's first statement, which is when PostgreSQL requires it, and restores the
connection's previous level afterward.

**Lab tables.** These create new tables in a disposable schema; nothing is dropped:

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:34:55"
```

**How to run it:** the test starts a PostgreSQL container, builds a Hikari pool with four
connections, calls `createTables()` once, and creates fresh accounts or shifts for each case:

```bash
./gradlew :modules:07-spring-transactions:integrationTest --tests lab.springtransactions.PostgresIsolationIntegrationTest
```

### Scenario 1: dirty read — impossible at every level

T2 changes the balance from 100 to 50, **does not commit**, and waits. T1 reads, then T2 rolls back.

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:57:82"
```

```mermaid
sequenceDiagram
    autonumber
    participant T1 as T1 reader
    participant DB as PostgreSQL
    participant T2 as T2 writer
    T2->>DB: begin, UPDATE balance = 50 (uncommitted)
    T1->>DB: begin (any level), SELECT balance
    DB-->>T1: 100, the last committed version
    T2->>DB: rollback
```

| T1 level | T1 reads | Committed balance afterward |
|---|---|---|
| `READ_UNCOMMITTED` | **100** | 100 |
| `READ_COMMITTED` | 100 | 100 |
| `REPEATABLE_READ` | 100 | 100 |
| `SERIALIZABLE` | 100 | 100 |

**Takeaway:** on PostgreSQL, `READ_UNCOMMITTED` is just read committed. It is not a "faster reads"
switch and never shows dirty data.

### Scenario 2: non-repeatable read — the same row changes between two reads

T1 reads the balance. T2 updates it to 80 and **commits**. T1 reads the same row again.

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:84:90"
```

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:195:208"
```

```mermaid
sequenceDiagram
    autonumber
    participant T1 as T1 report (read-only)
    participant DB as PostgreSQL
    participant T2 as T2 payment
    T1->>DB: begin, SELECT balance
    DB-->>T1: 100
    T2->>DB: begin, UPDATE balance = 80, commit
    T1->>DB: SELECT balance again
    alt READ COMMITTED: new snapshot for this statement
        DB-->>T1: 80
    else REPEATABLE READ or SERIALIZABLE: snapshot from step 1
        DB-->>T1: 100
    end
```

| T1 level | `Reads(first, second)` | Why |
|---|---|---|
| `READ_UNCOMMITTED` | `Reads(100, 80)` | runs as read committed |
| `READ_COMMITTED` | `Reads(100, 80)` | each statement sees the latest commits |
| `REPEATABLE_READ` | `Reads(100, 100)` | one snapshot for the whole transaction |
| `SERIALIZABLE` | `Reads(100, 100)` | same snapshot. A read-only T1 can be ordered before T2, so nothing fails |

### Scenario 3: phantom — a new matching row appears

T1 counts the owner's accounts. T2 inserts another account for that owner and commits. T1 counts again.

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:92:102"
```

```mermaid
sequenceDiagram
    autonumber
    participant T1 as T1 report (read-only)
    participant DB as PostgreSQL
    participant T2 as T2 account opening
    T1->>DB: begin, SELECT count(*) WHERE owner = ?
    DB-->>T1: 1
    T2->>DB: begin, INSERT new account for owner, commit
    T1->>DB: SELECT count(*) again
    alt READ COMMITTED
        DB-->>T1: 2, a phantom row
    else REPEATABLE READ or SERIALIZABLE
        DB-->>T1: 1
    end
```

| T1 level | `Reads(first, second)` |
|---|---|
| `READ_UNCOMMITTED` | `Reads(1, 2)` |
| `READ_COMMITTED` | `Reads(1, 2)` |
| `REPEATABLE_READ` | `Reads(1, 1)`. PostgreSQL is stricter than the SQL standard's minimum here |
| `SERIALIZABLE` | `Reads(1, 1)` |

### Scenario 4: lost update — read in Java, compute, write back

The typical bug in service code: read a balance, compute `balance - 10` in Java, then write the
result back. Meanwhile T2 withdraws 20 and commits.

=== "Broken: read-modify-write"

    ```java
    --8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:104:121"
    ```

=== "Fixed: atomic SQL update"

    ```java
    --8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:123:137"
    ```

    ```java
    --8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:180:182"
    ```

```mermaid
sequenceDiagram
    autonumber
    participant T1 as T1 withdraw 10
    participant DB as PostgreSQL
    participant T2 as T2 withdraw 20
    T1->>DB: begin, SELECT balance
    DB-->>T1: 100, so Java computes 90
    T2->>DB: begin, balance = balance - 20, commit (now 80)
    T1->>DB: UPDATE balance = 90
    alt READ COMMITTED
        DB-->>T1: row updated. T2's withdrawal is silently lost
        T1->>DB: commit, final balance 90
    else REPEATABLE READ or SERIALIZABLE
        DB-->>T1: ERROR 40001 concurrent update
        T1->>DB: rollback, final balance 80, retry needed
    end
```

| Variant | T1 level | Result | Final balance (correct: 70) |
|---|---|---|---|
| read-modify-write | `READ_COMMITTED` | succeeds | **90: T2's 20 is lost** |
| read-modify-write | `REPEATABLE_READ` | `ConcurrencyFailureException`, SQLSTATE `40001` | 80 until T1 is retried |
| read-modify-write | `SERIALIZABLE` | `ConcurrencyFailureException`, SQLSTATE `40001` | 80 until T1 is retried |
| `balance = balance - 10` | `READ_COMMITTED` | succeeds | **70** |

**Takeaway:** at PostgreSQL's default level, the database cannot see your Java arithmetic. Fix it with
an atomic `UPDATE ... SET balance = balance - ?`, which re-reads the newest row (rule 3), optionally
guarded by `WHERE balance >= ?`. Alternatives are an optimistic `version` column, `SELECT ... FOR UPDATE`, or
a higher level combined with a retry.

### Scenario 5: write skew — each transaction is fine alone, together they break a rule

Rule: **at least one doctor must stay on duty.** Alice (T1) and Bob (T2) both count the doctors on
duty, both see 2, and each takes only *their own* row off duty. They update **different rows**, so
no row lock conflicts.

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:139:161"
```

```java
--8<-- "modules/07-spring-transactions/src/examples/java/lab/springtransactions/questions/IsolationJdbcExample.java:184:193"
```

```mermaid
sequenceDiagram
    autonumber
    participant T1 as T1 Alice
    participant DB as PostgreSQL
    participant T2 as T2 Bob
    T1->>DB: begin, count on duty
    DB-->>T1: 2
    T2->>DB: begin, count on duty
    DB-->>T2: 2
    T2->>DB: Bob off duty, commit
    T1->>DB: Alice off duty, commit
    alt READ COMMITTED or REPEATABLE READ
        DB-->>T1: commit succeeds, 0 doctors on duty
    else SERIALIZABLE
        DB-->>T1: ERROR 40001 read/write dependencies, T1 rolled back
        Note over T1,DB: retry in a new transaction: count is 1, so Alice stays
    end
```

| Level for both | Result | Doctors on duty afterward |
|---|---|---|
| `READ_COMMITTED` | both commit | **0: rule broken** |
| `REPEATABLE_READ` | both commit. A stable snapshot does not help | **0: rule broken** |
| `SERIALIZABLE` | T1 fails with `40001`; the retry sees 1 and does nothing | **1** |

**Takeaway:** only `SERIALIZABLE` detects write skew on its own. Without it, you must turn the
invariant into a real conflict. For example, lock the shared rows with `SELECT ... FOR UPDATE` on the
shift, update one shared "shift" row, or enforce the rule with a constraint.

### All verified results at a glance

| Scenario | `READ_UNCOMMITTED` | `READ_COMMITTED` | `REPEATABLE_READ` | `SERIALIZABLE` |
|---|---|---|---|---|
| 1. Dirty read | 100 (none) | 100 (none) | 100 (none) | 100 (none) |
| 2. Reread a row | 100 → 80 | 100 → 80 | 100 → 100 | 100 → 100 |
| 3. Recount rows | 1 → 2 | 1 → 2 | 1 → 1 | 1 → 1 |
| 4. Read-modify-write | *(not tested; same as RC)* | 90, lost update | `40001` | `40001` |
| 5. Write skew | *(not tested; same as RC)* | 0 on duty | 0 on duty | `40001`, then 1 on duty |

### Choosing a level on PostgreSQL

| Level | Choose it when | Watch out for |
|---|---|---|
| `READ_UNCOMMITTED` | Never deliberately. It is identical to read committed | It suggests a dirty-read trade-off that does not exist |
| `READ_COMMITTED` (default) | Most short OLTP work protected by constraints, atomic `UPDATE`s, `@Version`, or `FOR UPDATE` | Java read-modify-write loses updates silently. Multi-statement reports can be inconsistent |
| `REPEATABLE_READ` | Multi-query reports or exports that need one consistent view, and read-modify-write you are willing to retry | `40001` on concurrent updates to the same row. Write skew still possible. A long snapshot delays vacuum |
| `SERIALIZABLE` | Cross-row business rules (scheduling, limits, double booking) that are hard to express as locks or constraints | Every path touching that data should be serializable. Expect `40001` and retry. Keep transactions short |

### Retrying `40001` correctly

- Retry the **whole transaction** from its first read, with a bounded number of attempts and
  backoff. Retrying one statement inside the aborted transaction fails with `25P02`.
- Place the retry **outside** the `@Transactional` proxy (or around a `TransactionTemplate` call),
  so that each attempt starts a fresh transaction and snapshot.
- External side effects (emails, HTTP calls, messages) inside a retried transaction run again unless
  they are idempotent. Better still, keep them outside the transaction, for example with an outbox.
- `SERIALIZABLE` read-only transactions can use `SET TRANSACTION READ ONLY DEFERRABLE` to wait for a
  safe snapshot instead of risking `40001`. This is useful for long reports, but it is a
  PostgreSQL-specific command, not a Spring attribute.

### Selecting isolation in Spring

Put `@Transactional(isolation = Isolation.REPEATABLE_READ)` (or `SERIALIZABLE`) on the method that
**starts** the transaction. `Isolation.DEFAULT` means PostgreSQL's configured default, normally read
committed. An inner `REQUIRED` method **joins** the outer transaction and keeps the outer level; by
default Spring does not complain that the inner annotation asked for something different (see
`AbstractPlatformTransactionManager.setValidateExistingTransaction`). Isolation anomalies only appear
with independent connections. Sequential calls in one test transaction cannot reproduce them.

**Memory cue (PostgreSQL):** *uncommitted = committed; committed = fresh snapshot per statement;
repeatable = one snapshot, `40001` on same-row conflicts; serializable = one snapshot plus read
tracking, `40001` on any unsafe pattern, so always retry.*

### Recognize the anomaly before choosing the fix

| Anomaly | Possible on PostgreSQL at | Typical fix |
|---|---|---|
| Dirty read | never | — |
| Non-repeatable read | read committed | `REPEATABLE_READ` for a stable view, or read everything in one statement |
| Phantom | read committed | `REPEATABLE_READ`/`SERIALIZABLE`, or design so a recount is not needed |
| Lost update | read committed (silent); RR/SER raise `40001` | Atomic `UPDATE`, `@Version`, `SELECT ... FOR UPDATE`, or RR plus retry |
| Write skew | read committed and repeatable read | `SERIALIZABLE` plus retry, lock a shared row, or a constraint |

Isolation does not replace constraints or explicit concurrency control; it decides which
interleavings the database allows, blocks, or aborts.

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

### What triggers it: published events, not SQL

A `@TransactionalEventListener` never reacts to inserts, updates, selects, or `save()` calls by
themselves. It reacts only to an **event object your code publishes** with
`ApplicationEventPublisher.publishEvent(...)`. Spring Data domain events (`@DomainEvents`,
`AbstractAggregateRoot`) also count, but only because the repository publishes the registered
event on `save()`/`delete()`; bulk `@Modifying` queries and plain JDBC publish nothing. The
transaction decides **when** the listener runs, not **whether** an event exists.

```mermaid
flowchart TD
    SQL["SQL / JPA / save() only"] --> None["No event, no listener call"]
    Pub["publishEvent(OrderPlacedEvent)"] --> Active{"Transaction active<br/>on this thread?"}
    Active -->|"no"| Fallback{"fallbackExecution = true?"}
    Fallback -->|"yes"| Now["Listener runs immediately"]
    Fallback -->|"no"| Skip["Listener skipped silently"]
    Active -->|"yes"| Held["Event held by the transaction"]
    Held --> End{"How does the transaction end?"}
    End -->|"commit"| Commit["BEFORE_COMMIT, then physical commit,<br/>then AFTER_COMMIT and AFTER_COMPLETION"]
    End -->|"rollback"| Rollback["AFTER_ROLLBACK and AFTER_COMPLETION.<br/>BEFORE_COMMIT and AFTER_COMMIT never run"]
```

**The event:** a plain record. The listener method's parameter type decides which events it receives.

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/transactionalevents/OrderPlacedEvent.java:3:3"
```

**The listener:** one method per phase. Each call is recorded, and the commit/rollback methods also
query whether the order row is visible, so the timing is observable.

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/transactionalevents/OrderPlacedListener.java:20:40"
```

**The service that triggers it:** each method is one case. The constructor injects `JdbcTemplate`
and `ApplicationEventPublisher`; `insert` writes one row into `event_orders`.

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/transactionalevents/OrderPlacementService.java:19:53"
```

**Verified results** (`TransactionalEventListenerIntegrationTest`, PostgreSQL, real
`DataSourceTransactionManager`):

| Call | What happens in the transaction | Listener calls recorded |
|---|---|---|
| `insertOnly("sql-only")` | Insert and commit, no event | *(none)* |
| `placeOrder("ord-1")` | Insert, publish, commit | `BEFORE_COMMIT ord-1` first, then `AFTER_COMMIT ord-1 saved=true` and `FALLBACK ord-1` |
| `placeOrderThenFail("ord-2")` | Insert, publish, throw, roll back | `AFTER_ROLLBACK ord-2 saved=false` only |
| `placeOrders(["ord-3", "ord-4"])` | Two inserts, two publishes, one commit | Every phase method runs **twice**, once per event, all after the single commit |
| `placeOrderWithoutTransaction("ord-5")` | Autocommitted insert, publish with no transaction | `FALLBACK ord-5` only. The other listeners are skipped |

What the results show:

- **Trigger = `publishEvent`.** Case 1 writes to the database and still triggers nothing.
- **Publishing is not delivery.** In cases 2 to 4 the event is published mid-method, but no
  listener runs until the transaction ends. Case 3 proves a published event can be dropped.
- **`saved=true` / `saved=false`** shows that `AFTER_COMMIT` sees the committed row, while
  `AFTER_ROLLBACK` sees that it is gone.
- **One call per event**, not one per transaction or per SQL statement.
- **No transaction means silent skipping** unless `fallbackExecution = true`. This often hides
  bugs where the publisher was called through `this` or with `new`, so no transaction started.
- Multiple listeners in the same phase have no guaranteed order unless you add `@Order`.

Run it:

```bash
./gradlew :modules:07-spring-transactions:integrationTest --tests lab.springtransactions.TransactionalEventListenerIntegrationTest
```

Two more rules that are not part of this test. An event published inside an inner `REQUIRES_NEW`
transaction is bound to that inner transaction, so it is delivered when the inner one commits even
if the outer one later rolls back. And to react to every database change regardless of code path,
use a different mechanism: JPA entity callbacks such as `@PostPersist`, or change data capture such
as Debezium.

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


## 9. Multiple data sources

Two situations need more than one `DataSource`:

1. **Different databases** with different data. For example, `orders` and `billing` owned by
   different teams, or a legacy system.
2. **The same data on a primary and a read replica**, to move read traffic off the primary.

They need different tools. Every example below runs in `MultipleDataSourcesIntegrationTest`, which
creates three real PostgreSQL databases (`orders_db`, `billing_db`, `replica_db`) in the test
container:

```bash
./gradlew :modules:07-spring-transactions:integrationTest --tests lab.springtransactions.MultipleDataSourcesIntegrationTest
```

### Different databases: one transaction manager per `DataSource`

```mermaid
flowchart LR
    subgraph Orders["orders database"]
        ODS["ordersDataSource (@Primary)"] --> OTM["ordersTransactionManager (@Primary)"]
        ODS --> OJ["ordersJdbc"]
    end
    subgraph Billing["billing database"]
        BDS["billingDataSource"] --> BTM["billingTransactionManager"]
        BDS --> BJ["billingJdbc"]
    end
    OrderStore --> OJ
    OrderStore -.->|"@Transactional(transactionManager = ordersTransactionManager)"| OTM
    InvoiceStore --> BJ
    InvoiceStore -.->|"@Transactional(transactionManager = billingTransactionManager)"| BTM
```

A transaction manager controls connections **only from its own `DataSource` object**. So each
database gets its own manager and its own `JdbcTemplate`. One of each is `@Primary`, which decides
what an unqualified `@Transactional` or an unqualified injection point receives:

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/multidatasource/MultiDataSourceConfiguration.java:13:46"
```

Each store names its manager explicitly:

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/multidatasource/InvoiceStore.java:17:26"
```

**In Spring Boot:** declaring your own `DataSource` bean makes Boot's datasource auto-configuration
back off. Define both pools yourself, for example by binding each one to its own prefix with
`@ConfigurationProperties("app.datasource.billing")`. Mark one transaction manager `@Primary`;
otherwise every unqualified `@Transactional` fails with `NoUniqueBeanDefinitionException`. **With JPA**, each database additionally needs its own `LocalContainerEntityManagerFactoryBean`
(scanning only its own entity package) and its own `JpaTransactionManager`. Point each repository
package at them with `@EnableJpaRepositories(basePackages = ..., entityManagerFactoryRef = ...,
transactionManagerRef = ...)`. The transaction rules below are the same for JDBC and JPA.

#### Pitfall 1: plain `@Transactional` covers only the primary database

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultipleDataSourcesIntegrationTest.java:258:277"
```

| Method | Transaction started on | After the exception, the invoice row is |
|---|---|---|
| `issueInvoiceThenFail` (plain `@Transactional`) | **orders** (the `@Primary` manager) | **still there**: the billing insert autocommitted |
| `issueInvoiceThenFailWithBillingManager` | billing | rolled back |

Nothing warns you. The billing statement runs outside any transaction, so the annotation *looks*
correct and protects nothing.

The same trap appears with **two pool objects for the same database**. A `JdbcTemplate` built on a
second `HikariDataSource` instance is outside the manager's transaction, even with an identical URL.
It is easy to hit in tests too: a check that writes through its own pool runs outside the
transaction, so rows that should roll back stay committed. Always use the `JdbcTemplate`/`EntityManager`
that belongs to the manager's `DataSource` bean:

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultipleDataSourcesIntegrationTest.java:75:78"
```

#### Pitfall 2: there is no atomic commit across two databases

Nesting a billing transaction inside an orders transaction creates two **independent** physical
transactions. Each commits on its own.

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultipleDataSourcesIntegrationTest.java:113:133"
```

**Result:** the order is rolled back, and the invoice is **committed**.

Even with both steps successful, the final commits happen one after the other, and the second
commit can fail. The test makes the orders commit fail with a `DEFERRABLE INITIALLY DEFERRED`
unique constraint, which PostgreSQL checks only at `COMMIT`:

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultipleDataSourcesIntegrationTest.java:136:163"
```

```mermaid
sequenceDiagram
    autonumber
    participant S as Service
    participant O as orders DB
    participant B as billing DB
    S->>O: begin, insert order, insert duplicate number (check deferred)
    S->>B: begin, insert invoice
    S->>B: commit (succeeds)
    S->>O: commit (deferred unique check fails)
    O-->>S: TransactionSystemException: JDBC commit failed
    Note over O,B: invoice exists for an order that does not exist
```

**Result:** `TransactionSystemException: JDBC commit failed`, caused by
`duplicate key value violates unique constraint "order_number_unique"`. The billing database has an
invoice for an order the orders database never stored. That is the window
`ChainedTransactionManager` also has. It is deprecated because it commits in sequence and **cannot
undo an earlier commit**.

#### The fix: design for independent commits

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/multidatasource/CheckoutService.java:5:31"
```

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultipleDataSourcesIntegrationTest.java:166:177"
```

| Checkout | Order status | Invoices |
|---|---|---|
| `checkout("ok-1", 1200)` | `PLACED` | 1 |
| `checkout("bad-1", 0)`: billing rejects the amount | **`CANCELLED`** (compensated) | 0 |

Compensation handles a *failed* second step. A *crash* between the two commits still leaves them
inconsistent, so choose deliberately:

| Option | Guarantee | Cost |
|---|---|---|
| Keep both tables in **one database** | Real atomicity with one local transaction | Coupling, and not possible across ownership boundaries |
| **Outbox** in the first database, plus a retrying relay to the second | Eventually consistent, survives crashes | Asynchronous. Idempotent consumers needed ([distributed data patterns](../distributed-data-patterns/concepts.md)) |
| **Compensation / saga** | Failed steps are undone by business actions | Intermediate states are visible, and compensations can fail too |
| **JTA/XA two-phase commit** (`JtaTransactionManager`, XA `DataSource`s) | Atomic across resources | Transaction coordinator, in-doubt transactions and locks during recovery, and limited support in cloud databases |

### Read/write routing: one logical `DataSource`, two physical ones

`AbstractRoutingDataSource` picks a target `DataSource` for each connection. A common rule routes
read-only transactions to a replica:

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/readwriterouting/ReadWriteRoutingDataSource.java:9:42"
```

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/readwriterouting/ProductCatalog.java:16:33"
```

The test seeds product 1 as `from primary` in the primary database and as `from replica` in the
replica database, so each read shows which database answered. (The "replica" is a separate database,
not real streaming replication.)

#### Pitfall 3: without a lazy proxy, routing never sees `readOnly`

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultipleDataSourcesIntegrationTest.java:182:196"
```

| Setup | `productName(1)` with `readOnly = true` |
|---|---|
| `ReadWriteRoutingDataSource` alone | **`from primary`**: routing was ignored |
| Wrapped in `LazyConnectionDataSourceProxy` | `from replica` |

The reason is the order inside `DataSourceTransactionManager`:

```mermaid
sequenceDiagram
    autonumber
    participant TM as Transaction manager
    participant L as LazyConnectionDataSourceProxy
    participant R as Routing DataSource
    participant TSM as TransactionSynchronizationManager
    TM->>L: getConnection() in doBegin
    Note over L: without the proxy, R is asked now and the readOnly flag is still false, so PRIMARY
    L-->>TM: connection proxy, nothing borrowed yet
    TM->>TSM: setCurrentTransactionReadOnly(true)
    Note over TM: first SQL statement
    L->>R: real getConnection()
    R->>TSM: isCurrentTransactionReadOnly()
    TSM-->>R: true, so REPLICA
```

Spring Framework 6.1+ also lets `LazyConnectionDataSourceProxy` route directly with
`setReadOnlyDataSource(replica)`. That variant isn't covered by this test.

#### Pitfall 4: replica lag, so you can't read your own writes

The same lazy-routing test continues: `renameAndRead` writes and reads **inside one write
transaction**, so both run on the primary, and it returns the new name. A *following* read-only call
goes to the replica and still returns `from replica`. A real replica shows the same result while
replication lags.

Rules for routing:

- Use the replica only for reads that tolerate stale data, such as listings, search, and reports.
- After a user's own write, read from the primary for a while (read-your-own-writes), or keep that
  read in the write transaction.
- `readOnly = true` on an **inner** method doesn't re-route. A joined transaction keeps the
  connection and target of the outer one.
- Each target has its own pool. Size and monitor them separately.

### Choosing

| Need | Use | Atomic across both? |
|---|---|---|
| Separate databases with separate data | One `DataSource`, transaction manager, template/`EntityManagerFactory` per database. Qualify every `@Transactional` | **No**. Use an outbox, saga/compensation, or XA |
| Offload reads to replicas | `AbstractRoutingDataSource` + `LazyConnectionDataSourceProxy`, with `readOnly` as the signal | Not applicable: writes go to one primary |
| Strict all-or-nothing across databases | JTA/XA, or move the data into one database | XA: yes, at significant operational cost |

**Memory cue:** *one manager per database, and name it on every `@Transactional`. Two databases
means two commits, never one. Routing needs a lazy connection, and replicas lag.*

## 10. Dynamic data sources: database-per-tenant

Section 9 had a **fixed** set of databases known at startup. In a database-per-tenant SaaS
application, the set **changes at runtime**: onboarding a customer adds a database, offboarding
removes one, and the application must not restart. Choose the isolation model first
([architecture: multi-tenant strategies](../architecture/concepts.md#11-multi-tenant-architecture-strategies)):

| Model | Spring/Hibernate mechanism | Isolation |
|---|---|---|
| **Database per tenant** (this section) | Routing `DataSource` over a runtime registry of pools | Physical: separate databases |
| Schema per tenant | One pool, set `search_path` per connection, or Hibernate's schema-based multi-tenancy | Logical: same server, separate schemas |
| Shared tables | `tenant_id` column with Hibernate `@TenantId` or PostgreSQL row-level security | Rows: depends on every query being filtered |

Every example below runs in `MultiTenantDataSourceIntegrationTest`. It creates tenant databases in
the PostgreSQL container and registers them **while the application context is already running**:

```bash
./gradlew :modules:07-spring-transactions:integrationTest --tests lab.springtransactions.MultiTenantDataSourceIntegrationTest
```

### How a request reaches its tenant's database

```mermaid
flowchart LR
    Req["Request from an authenticated user"] --> Ctx["TenantContext.callAs(tenant)"]
    Ctx --> Svc["TenantNoteService<br/>(@Transactional, no tenant code)"]
    Svc --> TM["One DataSourceTransactionManager"]
    TM --> Route["TenantRoutingDataSource<br/>getConnection()"]
    Route --> Reg{"TenantDataSourceRegistry<br/>pool for current tenant?"}
    Reg -->|"acme"| A[("tenant_acme")]
    Reg -->|"globex"| G[("tenant_globex")]
    Reg -->|"no tenant"| Missing["MissingTenantException"]
    Reg -->|"not registered"| Unknown["UnknownTenantException"]
```

There are four parts.

**1. Tenant context.** The only way in is `callAs`, which always restores the previous value. It
refuses to switch tenants inside a transaction, and it fails closed when no tenant is set:

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/multitenancy/TenantContext.java:7:62"
```

Set it at the request boundary from the **authenticated principal**, for example a JWT claim
verified by Spring Security. Never take it from a header the client controls, or any user can read
any tenant.

**2. A registry of pools that can change at runtime.** It migrates a new database *before* the tenant
becomes visible, and closes the pool on removal:

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/multitenancy/TenantDataSourceRegistry.java:34:62"
```

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/multitenancy/TenantDataSourceRegistry.java:74:87"
```

**3. A routing `DataSource`** that looks the pool up on every `getConnection()`.
`AbstractRoutingDataSource` (section 9) resolves its targets once at startup, which suits a fixed
set. Here the lookup goes to the registry each time:

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/multitenancy/TenantRoutingDataSource.java:7:29"
```

**4. Ordinary services.** One transaction manager and one `JdbcTemplate` serve all tenants, and the
service code contains no tenant logic:

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/multitenancy/MultiTenancyConfiguration.java:11:31"
```

```java
--8<-- "modules/07-spring-transactions/src/main/java/lab/springtransactions/multitenancy/TenantNoteService.java:8:28"
```

### What the tests prove

#### Isolation: each tenant uses only its own database

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultiTenantDataSourceIntegrationTest.java:60:69"
```

**Result:** acme lists only `acme secret`, and globex lists only `globex plan`. Querying each
database **directly**, bypassing the application, shows that each row exists in only one database.

#### Onboarding and offboarding at runtime

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultiTenantDataSourceIntegrationTest.java:72:80"
```

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultiTenantDataSourceIntegrationTest.java:99:124"
```

| Step | Result |
|---|---|
| Register `initech` while the context runs, then add a note | works immediately, no restart |
| Remove `umbrella` | `pg_stat_activity` connections to `tenant_umbrella` drop to **0**, and later requests are rejected |
| Register a tenant whose migration fails | exception `migration V2 failed`, and the tenant is **not** registered |

#### Failing closed

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultiTenantDataSourceIntegrationTest.java:83:96"
```

| Request | Result |
|---|---|
| No tenant in context | `CannotCreateTransactionException`, caused by `MissingTenantException`. No connection is opened |
| Tenant `evil-corp` (not registered) | `CannotCreateTransactionException`, caused by `UnknownTenantException: Unknown tenant: evil-corp` |

There is **no default database**. A fallback to "some" database turns a missing tenant into a data
leak.

#### Context hygiene: pooled threads, transactions, and async work

```java
--8<-- "modules/07-spring-transactions/src/integrationTest/java/lab/springtransactions/MultiTenantDataSourceIntegrationTest.java:127:180"
```

| Case | Result | Why it matters |
|---|---|---|
| Work inside `callAs("acme")` throws | context is **empty** afterward | A pooled server thread doesn't serve the next request as `acme` |
| `callAs("globex")` inside an acme transaction | `IllegalStateException: Cannot switch tenant from acme to globex inside a transaction` | The transaction already holds acme's connection. Switching would only change the label, so the query would read acme's data while appearing to be globex |
| Task submitted to an executor (virtual threads) | fails with `MissingTenantException` | `ThreadLocal` doesn't follow work to other threads, including `@Async` and executors |
| Same task wrapped in `TenantContext.propagate(...)` | succeeds as acme | The tenant is captured at submit time and reapplied in the task |

On Java 25, a `ScopedValue` gives the same "bound for this call only" guarantee without
`ThreadLocal` cleanup. See the [Java 25 track: concurrency](../../tracks/java25-boot4/concurrency/concepts.md).

### Operating many tenant databases

- **Connections multiply.** Every tenant pool holds real PostgreSQL connections: 100 tenants × 10
  connections is 1,000, above PostgreSQL's default `max_connections` of 100. Keep pools small and
  `minimumIdle = 0` (as in the registry above), close idle tenants, or put PgBouncer in front.
- **Migrations per tenant.** Run Flyway against each database at onboarding (before registering)
  and on every deploy. Track which tenant is on which version, and decide what happens if one tenant
  fails to migrate. Block that tenant only, not everyone.
- **No cross-tenant transactions.** One transaction is one tenant. Reports across tenants need a
  separate pipeline, such as a warehouse or per-tenant fan-out.
- **Everything else must include the tenant too.** Cache keys, Hibernate's second-level cache,
  log/trace attributes, file storage paths, and message headers all need it.
- **Credentials.** Load each tenant's database credentials from a secret store, not configuration
  files, and rotate them per tenant.
- **With JPA,** use Hibernate's built-in multi-tenancy instead of a routing `DataSource`: a
  `MultiTenantConnectionProvider` (returning the tenant's connection) plus a
  `CurrentTenantIdentifierResolver` (reading the tenant context). Hibernate then also keeps
  tenant-aware caches. This is described here but not tested in this lab.

**Memory cue:** *the tenant comes from the authenticated user, never from a header. No tenant
means no database. Set it with `callAs` and never switch it mid-transaction. Pools are registered at
runtime, kept small, and closed on offboarding.*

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
            TM-->>TI: Commit completed, but the original exception still propagates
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

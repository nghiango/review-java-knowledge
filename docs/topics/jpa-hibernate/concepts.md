# JPA / Hibernate Core Concepts

## Overview

Jakarta Persistence (JPA) is the standard Java specification for object-relational mapping (ORM), defining interfaces such as `EntityManager`, `EntityManagerFactory`, `EntityTransaction`, and annotations (`@Entity`, `@Table`, `@Id`). Hibernate ORM is the industry-standard implementation of this specification, providing extensions such as `Session`, `StatelessSession`, second-level caching, and bytecode enhancements.

```mermaid
flowchart TD
    App["Spring Application Layer"]
    JPA["JPA API (EntityManager / Query)"]
    Hib["Hibernate Core (Session / PersistenceContext)"]
    JDBC["JDBC / HikariCP Pool"]
    DB[(PostgreSQL Database)]

    App --> JPA
    JPA --> Hib
    Hib --> JDBC
    JDBC --> DB
```

---

## 1. Entity Lifecycle States

An entity instance in JPA exists in one of four distinct states with respect to the `PersistenceContext`:

```mermaid
stateDiagram-v2
    [*] --> TRANSIENT: new Entity()
    TRANSIENT --> MANAGED: em.persist()
    MANAGED --> DETACHED: em.detach() / em.clear() / session.close()
    DETACHED --> MANAGED: em.merge()
    MANAGED --> REMOVED: em.remove()
    REMOVED --> [*]: flush & commit
```

| State | DB Identity | Tracked by PersistenceContext | Dirty Checking | Description |
|---|---|---|---|---|
| **Transient** | No (usually `null`) | No | No | Freshly instantiated in memory using `new`. Has no database representation. |
| **Managed** | Yes | Yes | Yes | Associated with an active `EntityManager` session. Any mutation to fields is automatically synchronized to the DB upon flush. |
| **Detached** | Yes | No | No | Was once managed, but its `EntityManager` was closed, cleared (`em.clear()`), or detached (`em.detach()`). Mutations are ignored unless reattached via `em.merge()`. |
| **Removed** | Yes | Yes (marked) | Scheduled | Marked for deletion via `em.remove()`. SQL `DELETE` is issued during flush. |

---

## 2. Primary Key Generation Strategies

Configured via `@GeneratedValue(strategy = GenerationType...)`:

| Strategy | Mechanism | JDBC Batching Support | Best Used For |
|---|---|---|---|
| **`IDENTITY`** | Uses DB auto-increment column (e.g. `SERIAL` / `BIGSERIAL`). Requires immediate SQL `INSERT` on `em.persist()` to fetch the ID. | **No** (Disables write-behind batching) | Legacy schemas or databases without sequences (MySQL/MariaDB). |
| **`SEQUENCE`** | Uses database sequences (`CREATE SEQUENCE`). Allows Hibernate to pre-fetch blocks of IDs in memory (`allocationSize`). | **Yes** (Full batching support) | High-throughput enterprise schemas (PostgreSQL, Oracle). |
| **`TABLE`** | Uses a dedicated locking database table to emulate sequences. | High lock contention overhead | Portability across databases lacking native sequence support (rarely used). |
| **`AUTO`** | Delegates strategy choice to the database dialect. | Depends on dialect | Prototyping. |

---

## 3. Association Mappings and Fetch Defaults

JPA defines association mappings between entities. Each association has a default fetch strategy defined by the JPA specification:

| Annotation | Default FetchType | Recommended Production Setting | Reason |
|---|---|---|---|
| `@ManyToOne` | **`EAGER`** | **`FetchType.LAZY`** | Default `EAGER` causes cascading single-table joins and N+1 queries. |
| `@OneToOne` | **`EAGER`** | **`FetchType.LAZY`** | Bidirectional `@OneToOne` with `mappedBy` cannot be lazily loaded without bytecode enhancement. |
| `@OneToMany` | **`LAZY`** | **`FetchType.LAZY`** | Collections should always be lazily loaded to avoid huge memory footprints. |
| `@ManyToMany` | **`LAZY`** | **`FetchType.LAZY`** | Avoid unbounded Cartesian products. |

> [!WARNING]
> JPA's default `FetchType.EAGER` on `@ManyToOne` and `@OneToOne` is an architectural hazard. Always explicitly declare `fetch = FetchType.LAZY`.

---

## 4. Cascades vs Orphan Removal

Cascade types dictate how entity state transitions propagate from a parent entity to its associated children:

| Cascade / Feature | Propagation Trigger | Usage Guideline |
|---|---|---|
| `CascadeType.PERSIST` | `em.persist(parent)` | Ideal for parent-child aggregate boundaries. |
| `CascadeType.MERGE` | `em.merge(parent)` | Propagates detached merge state. |
| `CascadeType.REMOVE` | `em.remove(parent)` | Use **only** on strictly owned parent-child `@OneToMany` relationships (e.g. `Order -> OrderItem`). **Never** on `@ManyToMany`! |
| `CascadeType.ALL` | All JPA operations | Combines all cascade types. |
| `orphanRemoval = true` | Child removed from parent collection (`parent.getChildren().remove(child)`) OR parent deleted | Ensures child records whose parent link is severed are deleted from the database. |

---

## 5. Entity `equals()` and `hashCode()` Contract

Implementing `equals()` and `hashCode()` for JPA entities requires special care because:
1. Generated primary keys (`@Id`) are `null` while an entity is in the **Transient** state and populated only upon persist/flush. If `hashCode()` uses `id`, adding a transient entity to a `HashSet` before persisting it causes `hashSet.contains(entity)` to fail after persist because the hash bucket changes.
2. Hibernate wraps entities in runtime dynamic proxies (`HibernateProxy`) for lazy loading. Using `this.getClass() != o.getClass()` or direct field access (`o.email`) bypasses the proxy and returns `null` or `false`.

### Recommended Implementations:

#### Approach A: Natural Business Key (Recommended)
Use unique, immutable business attributes (e.g. `email`, `isbn`, `uuid`, `username`):
```java
@Override
public final boolean equals(Object o) {
    if (this == o) return true;
    if (o == null) return false;
    Class<?> oEffectiveClass = o instanceof HibernateProxy proxy
            ? proxy.getHibernateLazyInitializer().getPersistentClass()
            : o.getClass();
    Class<?> thisEffectiveClass = this instanceof HibernateProxy proxy
            ? proxy.getHibernateLazyInitializer().getPersistentClass()
            : this.getClass();
    if (thisEffectiveClass != oEffectiveClass) return false;
    UserAccount that = (UserAccount) o;
    return email != null && Objects.equals(email, that.email);
}

@Override
public final int hashCode() {
    return email != null ? Objects.hash(email) : getClass().hashCode();
}
```

#### Approach B: Stable Class-level HashCode with ID Equality
If no natural business key exists, return a constant `hashCode()` (e.g. `getClass().hashCode()`) and compare non-null IDs in `equals()`.

---

## 6. FlushModeType Semantics

Flushing synchronizes the in-memory `PersistenceContext` state with the underlying relational database by issuing SQL `INSERT`, `UPDATE`, and `DELETE` statements.

- **`FlushModeType.AUTO` (Default):** Hibernate automatically flushes before executing any JPQL/Criteria query whose target tables overlap with modified managed entities, and immediately before transaction commit.
- **`FlushModeType.COMMIT`:** Flushes only upon transaction commit. Queries executed during the transaction may read stale database state if modifications haven't been manually flushed.


## Internals

### 1. PersistenceContext and Identity Map

At the core of every active Hibernate `Session` (or JPA `EntityManager`) is the `PersistenceContext`. It functions as an **Identity Map** and transactional write-behind cache.

```mermaid
flowchart TD
    subgraph Session["Hibernate Session / EntityManager"]
        PC["PersistenceContext"]
        IM["Identity Map (EntityKey -> Managed Entity)"]
        Snap["Loaded State Snapshot Array"]
        AQ["ActionQueue (InsertAction, UpdateAction, DeleteAction)"]
    end

    PC --> IM
    PC --> Snap
    PC --> AQ
    AQ -->|Flush / Commit| JDBC["JDBC Batch Execution (HikariCP / PostgreSQL)"]
```

#### Key Responsibilities:
1. **Repeatable Entity Identity:** Calling `em.find(User.class, 1L)` multiple times within the same session returns the exact same Java object reference (`obj1 == obj2`).
2. **First-Level Cache:** Prevents duplicate SQL `SELECT` queries for entities already loaded by primary key in the current session.
3. **Action Queue:** Collects database write operations (`EntityInsertAction`, `EntityUpdateAction`, `EntityDeleteAction`, `CollectionUpdateAction`) and defers execution until flush time, enabling SQL batching and topological statement ordering.

---

### 2. Dirty Checking Mechanism

Hibernate does not require explicit `save()` or `update()` calls on managed entities. Instead, it relies on automatic dirty checking during flush.

```mermaid
sequenceDiagram
    autonumber
    participant App as Application Code
    participant Session as Hibernate Session
    participant PC as PersistenceContext
    participant DB as PostgreSQL DB

    App->>Session: em.find(Customer.class, 10)
    Session->>DB: SELECT * FROM customers WHERE id = 10
    DB-->>Session: Row Result
    Session->>PC: Instantiate Customer + Clone loadedState array
    Session-->>App: customer (Managed)

    App->>App: customer.setName("New Name")

    App->>Session: Transaction Commit / Query Trigger
    Session->>PC: Flush: Compare currentState with loadedState[]
    Note over PC: Name differs ("Old" != "New") -> Dirty!
    PC->>Session: Enqueue EntityUpdateAction
    Session->>DB: UPDATE customers SET name = 'New Name' WHERE id = 10
```

#### Snapshot Comparison vs Bytecode Enhancement
1. **Default Snapshot Comparison:** When an entity is loaded, Hibernate allocates an `Object[]` array containing the initial values of all persistent properties. At flush time, Hibernate performs an element-by-element equality check between the current entity fields and the loaded snapshot array.
2. **Bytecode Enhancement:** Using the `hibernate-enhance-maven-plugin` or `hibernate-enhance-gradle-plugin`, Hibernate instruments entity bytecode to inject dirty tracking flags directly into setters. When a setter is called, a bitmask or boolean dirty flag is flipped, eliminating the CPU and memory overhead of copying and comparing snapshot arrays.

---

### 3. Proxy Initialization and Lazy Loading

When accessing a lazy relationship (e.g. `@ManyToOne(fetch = FetchType.LAZY)`), Hibernate does not initialize the target entity immediately. Instead, it injects a dynamic proxy (generated via **ByteBuddy**).

```mermaid
flowchart TD
    Proxy["ByteBuddy Proxy (e.g. Customer$HibernateProxy)"]
    HLI["HibernateLazyInitializer"]
    Target["Target Entity Instance (null until initialized)"]
    Session["Active Hibernate Session"]

    Proxy -->|Delegates Calls| HLI
    HLI -->|Uninitialized| Session
    Session -->|Executes SELECT on demand| Target
```

#### How `LazyInitializationException` Happens
1. When `customer.getContracts()` is called within an active transaction, the proxy's `HibernateLazyInitializer` invokes `session.getImmediateLoadAccess().load()` to execute SQL and populate the target collection.
2. When the transaction finishes, Spring's `TransactionInterceptor` closes the `EntityManager` session, detaching all entities and unbinding the database connection.
3. If application or presentation code subsequently invokes `customer.getContracts().size()` on the detached entity, the `HibernateLazyInitializer` detects that `session == null` or `session.isClosed()` and throws:
   `org.hibernate.LazyInitializationException: could not initialize proxy - no Session`

---

### 4. Second-Level (L2) Cache Architecture

Unlike the 1st-level cache (which is bound to a single thread/session), the 2nd-level cache is shared across all sessions in a `SessionFactory` (application level) or clustered across multiple nodes (Ehcache, Infinispan, Hazelcast).

```mermaid
flowchart TD
    subgraph Session1["Session 1"]
        L1_1["L1 Cache"]
    end
    subgraph Session2["Session 2"]
        L1_2["L1 Cache"]
    end

    L2["L2 Shared Cache (RegionFactory)"]
    EntityCache["Entity Region (Hydrated State Tuples)"]
    CollectionCache["Collection Region"]
    QueryCache["Query Results Cache (Keys -> Entity IDs)"]

    L1_1 -->|Miss| L2
    L1_2 -->|Miss| L2
    L2 --> EntityCache
    L2 --> CollectionCache
    L2 --> QueryCache
```

> [!IMPORTANT]
> The L2 Cache does **not** store managed Java entity instances (to avoid concurrency bugs and mutability issues). Instead, it stores disassembled "hydrated state" arrays (primitives, strings, dates). When an entity is resolved from L2, a new managed entity instance is reconstructed inside the caller's L1 cache.

---

### 5. JDBC Batching and Topological Action Queue

To maximize write performance, Hibernate collects mutations in the `ActionQueue` and executes them using JDBC `PreparedStatement.addBatch()` and `executeBatch()`.

#### Prerequisites for Efficient Batching:
```properties
spring.jpa.properties.hibernate.jdbc.batch_size=50
spring.jpa.properties.hibernate.order_inserts=true
spring.jpa.properties.hibernate.order_updates=true
spring.jpa.properties.hibernate.jdbc.batch_versioned_data=true
```

1. **`order_inserts` / `order_updates`:** Without ordering, inserting interleaved entities (e.g. `Order1`, `Item1`, `Order2`, `Item2`) breaks JDBC batches because the SQL statement changes on every iteration (`INSERT INTO orders` vs `INSERT INTO items`). Enabling ordering groups operations of the same type together (`Order1`, `Order2` -> Batch 1; `Item1`, `Item2` -> Batch 2).
2. **Disabling `IDENTITY`:** Using `@GeneratedValue(strategy = GenerationType.IDENTITY)` forces Hibernate to execute immediate SQL `INSERT` statements to obtain generated IDs, completely disabling the JDBC batch queue. Use `GenerationType.SEQUENCE` with `allocationSize = 50`.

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
    DETACHED --> DETACHED: merge copies state, original stays detached
    note right of MANAGED: merge returns a managed instance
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
Use a genuinely immutable, uniquely constrained business key. Email and username are unsuitable if the domain allows them to change.

!!! warning "Illustration below needs proxy-aware adaptation"
    The legacy snippet below is not a universally safe implementation: it directly reads fields and
    uses a runtime-class hash fallback. Test equality and identical hashes across initialized and
    uninitialized proxies, transient/persisted instances, and detached copies. Do not copy it as a
    production-ready proxy-safe recipe.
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
- **`FlushModeType.COMMIT`:** Defers normal automatic flushing toward commit; query visibility of pending changes is not guaranteed. Explicit flushes and generator/provider requirements can issue SQL earlier.

**Flush is not commit:** it sends SQL within the transaction, but does not make changes durable or release transaction locks.


## 7. `persist`, `merge`, and Spring Data `save`

| Operation | Input and outcome | Important trap |
|---|---|---|
| `persist(newEntity)` | The supplied new object becomes managed; insertion is scheduled | SQL/ID timing depends on the generator |
| `merge(detached)` | Copies state into a managed instance and returns that instance | The supplied detached object remains detached; use the returned instance |
| Spring Data `save(entity)` | Uses new-entity detection to choose `persist` or `merge` | Not an unconditional SQL INSERT/UPDATE; version/ID checks and `Persistable.isNew()` affect detection |
| Mutate an already managed entity | Dirty checking synchronizes changes during flush | Another `save()` is normally unnecessary for JPA tracking |

Example: load customer → close context → edit detached customer → call `merge` in a new transaction.
The returned customer is managed; further edits to the original detached reference are not tracked.
Avoid merging partial API payloads as entities: missing fields can overwrite state. Load the managed
entity and apply explicitly permitted changes instead.

## 8. Fetch plans, N+1, and pagination

A **fetch plan** decides which associations one use case loads, and with how many SQL statements.
The mapping only sets a default. `LAZY` is not a fetch plan, and `EAGER` is not a fix: eager
loading can still issue secondary selects, and it loads data that other use cases don't need.

All examples use the same model: `Order` has a lazy `items` collection.

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/nplusone/Order.java:24:25"
```

The measured counts below come from `FetchPlanIntegrationTest` against PostgreSQL. The test seeds
**10 orders with 3 items each** (4 for `alice`, 6 for `bob`) and counts prepared SQL statements with
Hibernate statistics:

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/FetchPlanIntegrationTest.java:192:200"
```

Run it:

```bash
./gradlew :modules:08-jpa-hibernate:integrationTest --tests lab.jpahibernate.FetchPlanIntegrationTest
```

### The N+1 problem: one query for parents, then one per parent

Load the orders, then touch each order's lazy collection in a loop. Every first access to an
uninitialized collection runs another select.

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/nplusone/LazyItemReport.java:20:27"
```

```mermaid
sequenceDiagram
    autonumber
    participant S as LazyItemReport
    participant H as Hibernate
    participant DB as PostgreSQL
    S->>H: orders.findAll()
    H->>DB: select * from orders
    DB-->>H: 10 orders, items not loaded
    loop for each of the 10 orders
        S->>H: order.getItems().size()
        H->>DB: select * from order_items where order_id = ?
    end
    Note over S,DB: 1 + 10 = 11 statements. 1,000 orders would mean 1,001
```

**Measured:** `1 + 10 = 11` statements. The code looks innocent, and the cost grows with the data,
so N+1 usually appears in production rather than in a small test dataset.

??? failure "Review target: the same bug in `broken-examples/n-plus-one-queries`"

    ```java
    --8<-- "modules/08-jpa-hibernate/broken-examples/n-plus-one-queries/OrderSummaryService.java:17:33"
    ```

**Detect it:** assert the statement count in tests, as `FetchPlanIntegrationTest` does. Also log
SQL in development, and watch for the same select repeating with a different parameter.

### Fix 1: fetch join, written in the query

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/nplusone/OrderService.java:21:26"
```

```text
select o.*, i.* from orders o left join order_items i on i.order_id = o.id
```

**Measured: 1 statement.** Hibernate 6 removes the duplicate parent rows, so `DISTINCT` is
optional. Each order appears once even though the SQL returns one row per item.

**Choose it** when one query needs a known, bounded graph. **Watch out:** joining several
collections multiplies rows (orders × items × payments). Hibernate rejects fetching two `List`
collections at once with `MultipleBagFetchException`. Never combine a collection fetch join with
pagination (see below).

### Fix 2: `@EntityGraph`, declared on a repository method

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/nplusone/OrderRepository.java:13:15"
```

**Measured: 1 statement** for `findByCustomerName("alice")`, which returns 4 orders with their 3
items each.

**Choose it** when you want a derived query or a reusable repository method, without writing JPQL.
The graph says *what* to load; Hibernate decides *how*, so check the generated SQL. It has the same
row-multiplication and pagination limits as a fetch join.

### Fix 3: batch fetching, keep the lazy code but load collections in groups

The service code stays an ordinary lazy loop. Instead of one query per parent, Hibernate
initializes **several** uninitialized associations at once, the first time one of them is touched:

```mermaid
sequenceDiagram
    autonumber
    participant S as Service
    participant H as Hibernate
    participant DB as PostgreSQL
    S->>H: repository.findAll()
    H->>DB: select parents (10 rows)
    S->>H: first parent.getChildren()
    H->>DB: one select for the children of 5 parents
    Note over S,H: the next 4 parents are already initialized, no SQL
    S->>H: sixth parent.getChildren()
    H->>DB: one select for the children of the other 5 parents
    Note over S,DB: 1 + ceil(10 / 5) = 3 statements instead of 11
```

There are four ways to switch it on. All four are measured on PostgreSQL. Way 1 uses
`FetchPlanIntegrationTest`'s `Order` model. Ways 2–4 use a small catalog model with ordinary Spring
Data repositories and one `@Transactional(readOnly = true)` service, measured by
`BatchFetchingIntegrationTest` with 10 parents and 30 products:

```bash
./gradlew :modules:08-jpa-hibernate:integrationTest --tests lab.jpahibernate.BatchFetchingIntegrationTest
```

#### Way 1: one global setting for every lazy association

In Spring Boot, add it to `application.yml`. Boot passes `spring.jpa.properties.*` straight to
Hibernate:

```yaml
spring:
  jpa:
    properties:
      hibernate:
        default_batch_fetch_size: 16
```

Without Boot, set the same Hibernate property on Spring's `LocalContainerEntityManagerFactoryBean`.
The test builds one context without the setting and one with it, over the same data:

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/FetchPlanIntegrationTest.java:54:63"
```

Each map ends up in the factory bean's JPA properties, which is what Boot does with
`spring.jpa.properties.*`:

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/FetchPlanIntegrationTest.java:236:248"
```

**Measured:** the unchanged `LazyItemReport` loop over 10 orders takes **11 statements** without
the setting and **3** with `default_batch_fetch_size = 5`.

#### Way 2: `@BatchSize` on one collection

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/batchfetch/Category.java:20:24"
```

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/batchfetch/CatalogReportService.java:28:35"
```

**Measured: 3 statements** for 10 categories: 1 for the categories, plus 2 product batches of 5.

#### Way 3: `@BatchSize` on an entity class, for lazy `@ManyToOne` proxies

Batch fetching is not only for collections. Products → supplier is a lazy to-one association, and
touching each product's supplier would otherwise load suppliers one by one:

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/batchfetch/Supplier.java:9:14"
```

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/batchfetch/CatalogReportService.java:46:53"
```

**Measured: 3 statements** for 30 products pointing at 10 suppliers: 1 for the products, plus 2
supplier batches of 5. The annotation goes on the **target class** (`Supplier`), not on the
`@ManyToOne` field.

#### Way 4: `@Fetch(FetchMode.SUBSELECT)`: all collections in one extra query

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/batchfetch/Store.java:21:25"
```

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/batchfetch/CatalogReportService.java:37:44"
```

**Measured: 2 statements** for 10 stores, independent of the number of stores. Hibernate reruns the
query that loaded the stores as a subquery:
`select ... from catalog_products where store_id in (select id from catalog_stores ...)`.

#### Choosing among the four

| Way | Scope | Statements for N parents | Choose it when | Watch out for |
|---|---|---|---|---|
| 1. `default_batch_fetch_size` | every lazy association | 1 + ⌈N / size⌉ per association | a safe default for the whole application | one value for everything; a large size builds large `IN` lists |
| 2. `@BatchSize` on a collection | one collection | 1 + ⌈N / size⌉ | one hot collection needs a different size | — |
| 3. `@BatchSize` on an entity class | lazy to-one proxies of that entity | 1 + ⌈distinct targets / size⌉ | many rows point to the same few parents (supplier, customer) | goes on the target class, which is easy to miss |
| 4. `FetchMode.SUBSELECT` | one collection | **2**, whatever N is | you always walk **all** loaded parents | loads children for every parent even if you touch one. Reruns the original query, so complex or paged queries repeat their cost |

Compared with a fetch join, batch fetching keeps parent rows **unduplicated**, so it is safe with
pagination and with several collections per parent. It costs a few round trips instead of one.
Both are configuration: the service code never changes.

**Choose it** when code traverses lazy associations in many places, or several collections per
parent, where one join would explode. **Trade-off:** fewer round trips, but still more than one
query, and batches waste work if you only touch a few parents.

### Fix 4: DTO projection, select only what the screen needs

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/nplusone/OrderService.java:32:42"
```

**Measured: 1 statement** that returns 10 `OrderSummaryDto` rows with `itemCount = 3`. No entities,
no persistence-context snapshots, and no lazy associations to trigger later.

**Choose it** for read-only endpoints, lists, and aggregates. **Trade-off:** you maintain an
explicit query and DTO shape, and the result cannot be modified and flushed back like entities.

### Pagination with a collection: why `LIMIT` breaks

SQL `LIMIT` counts **rows**. A join with items produces one row per item, so "first 3" means the
first 3 item rows, not the first 3 orders:

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/FetchPlanIntegrationTest.java:128:138"
```

```text
orders 1..10 with 3 items each       join rows                     limit 3
order 1 → item a, b, c        →  (1,a) (1,b) (1,c) (2,a) ...  →  (1,a) (1,b) (1,c)
                                                                   = 1 order, not 3
```

**Measured:** 3 rows, all for the same order.

Because of this, Hibernate does **not** push `setMaxResults` into SQL for a collection fetch join.
Instead it loads **every** matching row and pages in memory, logging warning `HHH90003004`. That
works on 10 orders and runs out of memory on 10 million. Turn the warning into a failure:

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/FetchPlanIntegrationTest.java:141:154"
```

**Measured:** with `hibernate.query.fail_on_pagination_over_collection_fetch=true`, Hibernate throws
`HibernateException: … in-memory pagination was about to be applied …` instead of silently loading
everything.

### The fix: page the IDs, then fetch the details

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/nplusone/OrderRepository.java:17:23"
```

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/nplusone/OrderPageService.java:21:30"
```

```mermaid
sequenceDiagram
    autonumber
    participant P as OrderPageService
    participant DB as PostgreSQL
    P->>DB: select o.id from orders order by o.id offset 3 limit 3
    DB-->>P: ids 4, 5, 6 (LIMIT now counts orders)
    P->>DB: select count(o.id) from orders
    DB-->>P: 10 (for Page.getTotalElements)
    P->>DB: select o.*, i.* from orders o left join order_items i ... where o.id in (4,5,6)
    DB-->>P: 9 rows, so 3 whole orders with all items
    Note over P: re-sort by the page order from step 1
```

**Measured:** `pageWithItems(1, 3)` returns orders 4, 5, and 6, each with all 3 items, and
`totalElements = 10`, in **3 statements** (IDs, count, details). Spring Data skips the count query
when it can derive the total, for example on a short last page.

Rules for this pattern:

- **Sort by a unique key**, or add the ID as a tie-breaker (`createdAt, id`). Otherwise rows with
  equal sort values can move between pages.
- **Restore the order** after the `IN` query, which returns rows in any order.
- **Consistency:** rows can change between the queries. For example, an order deleted after step 1
  is missing from step 2. Decide whether that is acceptable, or run the steps in one
  `REPEATABLE_READ` transaction.
- For deep pages, `OFFSET` scans and discards rows. Keyset pagination
  (`where id > :lastSeenId order by id limit :size`) stays fast.

### Choosing a fetch plan

| Situation | Choose | Measured above |
|---|---|---|
| One use case needs a bounded graph | Fetch join | 1 statement |
| Same, from a derived repository method | `@EntityGraph` | 1 statement |
| Lazy traversal in many places, or several collections | Batch fetching | 3 instead of 11 |
| Read-only list or aggregate | DTO projection | 1 statement, no entities |
| Page of parents with their children | IDs page, then fetch by IDs | 3 statements, correct page |
| Page plus collection fetch join | **Never**. Enable the fail flag | rejected |

**Memory cue:** *N+1 is a loop that talks to the database. Choose the fetch plan per use case,
paginate parents not rows, and prove it with a statement count.*

### Open EntityManager in View (OSIV)

`spring.jpa.open-in-view` decides **how long the persistence context lives in a web request**. Spring
Boot sets it to `true` by default for servlet web apps and logs a startup warning until you set it
explicitly. When it is `true`, Boot registers an `OpenEntityManagerInViewInterceptor`. The
interceptor opens one `EntityManager` before the controller runs and closes it only after the
response is written.

#### `true` vs `false` at a glance

| Aspect | `open-in-view: true` (Boot default) | `open-in-view: false` |
|---|---|---|
| Persistence context lifetime | Whole HTTP request, from before the controller until the response is written | Each `@Transactional` service call |
| Entity after the service returns | Still **managed** | **Detached** |
| Lazy association in controller/JSON | Loads, running SQL **outside any transaction** ([Effect 1](#effect-1-lazy-loading-after-the-service-which-works-only-with-osiv)) | `LazyInitializationException` |
| Where SQL can run | Service, controller, Jackson serialization, view templates | Only inside service transactions |
| JDBC connection | Borrowed until the response is finished ([Effect 2](#effect-2-the-connection-stays-borrowed-until-the-response-is-finished)) | Returned when the transaction commits |
| Entity changed in the controller | Can be **flushed by a later transaction** in the same request ([Effect 3](#effect-3-a-change-in-the-controller-can-be-written-by-a-later-transaction)) | Not saved, because the entity is detached |
| Service calls in one request | Share one persistence context (same entity instances) | Each gets its own |
| N+1 queries | Can hide in serialization, invisible in service tests | Visible as exceptions, which forces explicit fetch plans |
| Same service from `@Async`, `@Scheduled`, listeners | Behaves differently there (no OSIV outside web requests) | Behaves the same everywhere |
| Developer effort | Lower: lazy loading "just works" | Higher: fetch plans and DTOs per use case (section 8) |
| Typical fit | Small server-rendered apps, legacy migration | REST APIs, high traffic, virtual threads, remote calls |

In short: **`true` trades predictability and connection time for convenience; `false` makes data
loading explicit and keeps it inside transactions.** The rest of this section shows each row with
tested code, then gives the [decision table](#when-to-set-it-true-or-false).

#### Request lifecycle

```mermaid
sequenceDiagram
    autonumber
    participant I as OSIV interceptor
    participant C as Controller
    participant S as Service (@Transactional)
    participant DB as PostgreSQL
    I->>I: open EntityManager (open-in-view=true only)
    C->>S: findOrder(id)
    S->>DB: borrow connection, begin, select order, commit
    S-->>C: managed Order, items still lazy
    alt open-in-view = true
        C->>DB: order.getItems() runs SQL now, outside any transaction
        Note over C,DB: the connection is still borrowed here
        C->>C: slow work (remote call, JSON serialization)
        I->>DB: close EntityManager, return connection
    else open-in-view = false
        Note over S,DB: connection returned at commit, order is detached
        C->>C: order.getItems() throws LazyInitializationException
    end
```

#### The code used by every case

The service returns an entity from a transaction. The test plays the controller and wraps it in the
**same interceptor Boot registers**, around a mock servlet request instead of a full MVC stack:

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/openinview/OrderLookupService.java:19:36"
```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/OpenInViewIntegrationTest.java:59:73"
```

#### Effect 1: lazy loading after the service, which works only with OSIV

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/OpenInViewIntegrationTest.java:76:105"
```

| Setting | `service.findOrder(id).getItems().size()` in the controller |
|---|---|
| `false` | `LazyInitializationException`: the order is detached |
| `true` | returns `2`, and **1 SQL statement runs after the transaction has committed** |

With `true`, that statement runs outside any transaction, in autocommit mode. In a real endpoint,
Jackson triggers it while serializing, so N+1 queries hide in JSON rendering, where neither
service code nor service tests see them.

#### Effect 2: the connection stays borrowed until the response is finished

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/OpenInViewIntegrationTest.java:108:123"
```

| Setting | Hikari active connections after the service returned, still inside the request |
|---|---|
| `false` | **0**: returned at commit |
| `true` | **1**: held until the interceptor closes the `EntityManager` |

Spring's Hibernate integration keeps a connection, once acquired, until the `EntityManager` closes.
With OSIV, that means every slow step after the service holds a pool connection: remote calls,
large JSON responses, slow clients. For example, a 10-connection pool and a 2-second downstream
call after the service can serve only about 5 such requests per second before others wait for
`connectionTimeout`. Virtual threads make this worse, because many more requests run at once with
the same pool.

#### Effect 3: a change in the controller can be written by a later transaction

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/OpenInViewIntegrationTest.java:126:165"
```

| Case | Customer name in the database afterward |
|---|---|
| OSIV `true`: load, rename in controller, then an unrelated `@Transactional` call | **`changed in controller`** |
| OSIV `true`: same, but loaded through `@Transactional(readOnly = true)` | **`changed in controller`** |
| OSIV `false`: same steps | `alice` (the entity was detached) |

One persistence context is shared by every service call in the request. The later transaction's
commit flushes **all** dirty entities in it, including ones changed outside any service. A
read-only *loading* transaction does not protect you, because `readOnly` applies only to that
transaction, and the entity stays managed afterward.

#### The fix with OSIV off: fetch what the response needs, return a DTO

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/openinview/OrderLookupService.java:38:46"
```

**Measured:** with OSIV `false`, `findOrderView(id)` returns `products = [book, pen]`. Lazy loading
happens inside the transaction, and the controller receives plain data. For lists, combine this with
the fetch plans above (fetch join, `@EntityGraph`, batch fetching, or DTO projection).

Run all seven cases:

```bash
./gradlew :modules:08-jpa-hibernate:integrationTest --tests lab.jpahibernate.OpenInViewIntegrationTest
```

#### When to set it `true` or `false`

| Choose | When | Why |
|---|---|---|
| **`false`** | REST/JSON APIs, high-traffic services, endpoints that call remote services, virtual threads | Connections return at commit, all SQL happens in the service where you can see and test it, and no surprise writes |
| **`false`** | Code also used outside web requests (`@Async`, `@Scheduled`, message listeners) | Those paths never have OSIV. Relying on it in web code hides lazy-loading bugs that appear there |
| `true`, **explicitly** | Small, low-traffic, server-rendered apps (Thymeleaf/JSP) whose templates walk entity graphs | Convenience may outweigh pool cost. Setting it explicitly records the decision and silences the warning |
| `true`, **temporarily** | Legacy apps that already depend on it | Turning it off at once breaks pages. Migrate one endpoint at a time |

```yaml
spring:
  jpa:
    open-in-view: false
```

**Migrating to `false`:** disable it in a branch and run the endpoint tests. Fix each
`LazyInitializationException` inside the service with a fetch plan or DTO. Do **not** fix it by
switching associations to `EAGER`, or by enabling `hibernate.enable_lazy_load_no_trans`, which opens
a new session per lazy load and recreates the problem in a worse form.

**Memory cue:** *OSIV moves SQL and connection time from the service into the view. Turn it off and
fetch on purpose.*

## 9. Relationship ownership and DTO boundaries

Every example here runs in `RelationshipAndDtoIntegrationTest` against PostgreSQL. It reads the
foreign key straight from the table with JDBC, so the results show what was actually stored:

```bash
./gradlew :modules:08-jpa-hibernate:integrationTest --tests lab.jpahibernate.RelationshipAndDtoIntegrationTest
```

### Which side owns the relationship?

In a bidirectional association only **one side writes the foreign key**: the owning side. For
parent/child it is the child's `@ManyToOne`. The parent's `mappedBy = "author"` names that Java
field, not a column. Hibernate **ignores the inverse collection when it writes SQL**.

=== "Owning side: `Book.author`"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/jsonrecursion/Book.java:23:25"
    ```

=== "Inverse side: `Author.books`"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/jsonrecursion/Author.java:24:25"
    ```

```mermaid
flowchart LR
    Author["Author<br/>books: List of Book<br/>(mappedBy, inverse)"]
    Book["Book<br/>author: Author<br/>(@ManyToOne, owning)"]
    Table[("books table<br/>author_id column")]
    Book -->|"Hibernate writes author_id from this field"| Table
    Author -.->|"ignored when writing SQL"| Table
```

#### Case 1: set only the inverse side, and the foreign key is never written

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/RelationshipAndDtoIntegrationTest.java:66:79"
```

**Result:** the book row is inserted (cascade from the author), but `author_id` is **`NULL`**. Nothing
fails. The book is simply an orphan in the database.

#### Case 2: set only the owning side, so the database is right but Java is stale

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/RelationshipAndDtoIntegrationTest.java:82:101"
```

**Result:** `author_id` is correct, but within the same transaction `author.getBooks().size()` is
**0**. Hibernate never updates the other side of your objects. A later transaction that reloads the
author sees **1**. Code that writes and then reads the collection in one unit of work, such as
validation or a response DTO, sees wrong data.

#### Case 3: helper methods keep both sides correct

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/jsonrecursion/Author.java:45:54"
```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/RelationshipAndDtoIntegrationTest.java:104:121"
```

**Result:** `author_id` is set, **and** the same-transaction collection contains the book (size 1).

#### Case 4: removing from the collection does not unlink the row

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/RelationshipAndDtoIntegrationTest.java:124:142"
```

| Step | `books.author_id` afterward |
|---|---|
| `author.getBooks().remove(book)` (inverse only, no `orphanRemoval`) | **unchanged**: still linked |
| `author.removeBook(book)` (also sets `book.author = null`) | `NULL` |

With `orphanRemoval = true`, removing a book from the collection would **delete** the row instead.
Use that only for children that cannot exist without their parent.

| Outcome | Inverse only | Owning only | Helper |
|---|---|---|---|
| Foreign key in the database | missing | correct | correct |
| Collection in the same transaction | correct | stale | correct |

**Rules:** set the owning side for the database, and keep both sides in sync through helpers on the
aggregate root. Cascade propagates lifecycle operations (persist, remove), not fetching. Model a
many-to-many link as its own entity when the link has attributes or a lifecycle, and never cascade
deletion into shared entities.

### DTO boundaries: never let entities become the API contract

Returning entities from controllers ties the JSON shape to the table design. It also turns
persistence details into API problems: cycles, leaked fields, and fields clients should never set.

#### Problem 1: bidirectional entities serialize forever

??? failure "Review target: `broken-examples/bidirectional-json-recursion`"

    ```java
    --8<-- "modules/08-jpa-hibernate/broken-examples/bidirectional-json-recursion/BookCatalogController.java:12:15"
    ```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/RelationshipAndDtoIntegrationTest.java:147:154"
```

`Author.getBooks()` leads to `Book.getAuthor()`, which leads back to `Author.getBooks()`, and so on.
**Result:** Jackson 2.18 fails with `JsonMappingException: Document nesting depth (1001) exceeds the
maximum allowed`. Older Jackson versions fail with a `StackOverflowError`. With real Hibernate
entities, the same serialization can also trigger lazy SQL or a `LazyInitializationException`.

**Fix:** map to a DTO whose shape has no back-reference:

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/jsonrecursion/BookCatalogService.java:31:45"
```

**Result** (`authorDto_serializesWithoutCycle`, IDs vary):

```json
{"id":1,"name":"Fay","books":[{"id":1,"title":"Book of Fay","isbn":"isbn-Fay"}]}
```

`@JsonManagedReference`/`@JsonIgnore` on entities can also stop the cycle. However, they put API
decisions on persistence classes, and they don't stop leaked fields or lazy SQL.

#### Problem 2: the entity leaks fields the client must not see

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/RelationshipAndDtoIntegrationTest.java:170:184"
```

| Serialized object | JSON contains |
|---|---|
| `UserProfile` entity | `"passwordHash":"$2a$10$secret"`, and every future column automatically |
| `UserProfileDto` from a constructor projection | `{"id":…,"username":"gus","email":"gus@example.com","admin":false}` only |

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/dtomapping/UserProfileService.java:21:31"
```

The projection also selects only those four columns, so the hash never leaves the database.

#### Problem 3: binding requests to entities allows mass assignment

??? failure "Review target: `broken-examples/entity-exposed-through-api`"

    ```java
    --8<-- "modules/08-jpa-hibernate/broken-examples/entity-exposed-through-api/UserProfileController.java:33:47"
    ```

An attacker adds `"admin": true` to an ordinary profile update:

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/RelationshipAndDtoIntegrationTest.java:187:202"
```

| Request type | `"admin": true` in the JSON | Stored `admin` |
|---|---|---|
| `UserProfile` entity | **bound** (`isAdmin() == true`), and the broken controller copies it | would become `true` |
| `UpdateUserProfileRequest(username, email)` record | no such field, so it is ignored (as with Boot's default mapper) | **`false`** |

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/dtomapping/UserProfileService.java:37:51"
```

The request record defines the fields a client may change, and the service copies those fields
explicitly. Authorization (may *this* user edit *this* profile?) still belongs in the service. A DTO
limits fields, not permissions.

### Choosing the read shape

| Shape | Use it for | Watch out for |
|---|---|---|
| Constructor DTO projection (`select new …Dto(...)`) | Read endpoints, lists, aggregates | Explicit query to maintain. Not updatable |
| Entity mapped to a DTO in the service | When you also need entity logic, or the full aggregate | Load the needed associations inside the transaction (see section 8) |
| Spring Data interface projection | Quick selected views from repositories | Nested and open (`@Value`) projections may load whole entities. Check the SQL |
| Entity returned as JSON | Never for public APIs | Cycles, leaks, lazy SQL, mass assignment |

**Memory cue:** *the `@ManyToOne` side writes the foreign key, and helpers keep Java honest. Entities
stay inside the service, and DTOs cross the boundary.*

## 10. Optimistic and pessimistic locking

**Problem:** two requests reserve stock for the same item at the same time. Both read `stock = 10`,
both compute a new value, and the second write silently overwrites the first. This is the **lost
update** (see the PostgreSQL isolation section in Spring Transactions). JPA offers three ways to
prevent it:

```mermaid
flowchart TD
    Start["Two transactions change the same row"] --> Q{"How often do they really collide?"}
    Q -->|"Rarely"| Opt["Optimistic: @Version<br/>no lock, detect the conflict at write time, retry"]
    Q -->|"Often, or a retry is expensive"| Pes["Pessimistic: PESSIMISTIC_WRITE<br/>lock the row on read, others wait"]
    Q -->|"The change is one simple condition"| Atomic["Atomic UPDATE ... WHERE stock >= :qty<br/>the database checks and writes in one statement"]
```

All examples reserve stock on this entity. Each strategy is shown twice: with a **Spring Data JPA**
repository and service (what you'd normally write), and with the plain JPA `EntityManager` (to see
the mechanism). Both are verified against PostgreSQL with real concurrent threads and connections:
`SpringDataLockingIntegrationTest` and `LockingIntegrationTest`.

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/InventoryItem.java:22:37"
```

```bash
./gradlew :modules:08-jpa-hibernate:integrationTest --tests 'lab.jpahibernate.*LockingIntegrationTest'
```

### Optimistic locking with `@Version`: detect, then retry

=== "Spring Data JPA"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/InventoryItemRepository.java:12:14"
    ```

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/SpringDataInventoryService.java:17:22"
    ```

=== "EntityManager"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/InventoryService.java:18:22"
    ```

No `save()` call and no special repository method: loading through `findById` and changing the
managed entity is enough. No lock is taken. When the transaction flushes, Hibernate writes
`update inventory_items set stock = ?, version = version + 1 ... where id = ? and version = ?`.
If another transaction already changed the row, the version no longer matches, **0 rows are
updated**, and Hibernate throws an exception. Spring translates it to an
`OptimisticLockingFailureException` subtype, `ObjectOptimisticLockingFailureException`.

```mermaid
sequenceDiagram
    autonumber
    participant T1 as T1 reserve 2
    participant DB as PostgreSQL
    participant T2 as T2 reserve 3
    T1->>DB: select item (stock 10, version 0)
    T2->>DB: select item (stock 10, version 0)
    T2->>DB: update ... stock = 7, version = 1 where version = 0
    DB-->>T2: 1 row, commit
    T1->>DB: update ... stock = 8, version = 1 where version = 0
    DB-->>T1: 0 rows
    Note over T1: OptimisticLockingFailureException, T1 rolls back
```

=== "Spring Data JPA"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/SpringDataLockingIntegrationTest.java:75:90"
    ```

=== "EntityManager"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/LockingIntegrationTest.java:74:90"
    ```

**Result:** T1 fails. The row holds `stock = 7, version = 1`, and T2's reservation is not lost.

**Under contention, some callers fail.** With 10 simultaneous `reserveOptimistic(id, 1)` calls on
stock 10, an unpredictable number succeed. However, the stock always equals `10 − successes`,
so no update is lost:

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/LockingIntegrationTest.java:93:110"
```

**Fix: retry the whole transaction.** The retry must wrap the call **to** the transactional proxy, so
each attempt starts a new transaction and rereads the current stock and version. In a Spring
application, use a retry library such as Resilience4j (part of this lab's stack) rather than a
hand-written loop:

=== "Resilience4j Retry"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/ResilientInventoryReserver.java:10:37"
    ```

    ```java
    --8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/SpringDataLockingIntegrationTest.java:108:119"
    ```

=== "Plain loop"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/OptimisticRetryingReserver.java:13:34"
    ```

    ```java
    --8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/LockingIntegrationTest.java:113:121"
    ```

**Result:** all 10 callers succeed and the final row is `stock = 0, version = 10`. The Resilience4j
policy retries only `OptimisticLockingFailureException`, at most 10 attempts, with jittered
exponential backoff from 5 ms up to 200 ms. With Spring Boot, the same policy can live in
configuration (`resilience4j.retry.instances.inventory.*`) and be applied with
`@Retry(name = "inventory")` from `resilience4j-spring-boot3`. That annotation variant is not
exercised in this lab.

Retry rules:

- Retry in a **new** transaction. The transaction that failed its version check has already rolled back.
- Retry only when the operation is safe to repeat. If the transaction also charged a card or sent a
  message, make that step idempotent or move it after commit.
- Bound the attempts and add jittered backoff. Endless retries under heavy contention turn into a
  retry storm.
- For edits by people (a form open for minutes), return `409 Conflict` with the current state
  instead of retrying automatically. Send the version to the client and back, for example with
  `ETag`/`If-Match` (next subsection).

### Optimistic locking across requests: check the version the client saw

`@Version` only protects **one transaction**: Hibernate compares against the version *it loaded*.
If a user opened an edit form at version 0 and someone else saved version 1 meanwhile, a new
transaction loads version 1 and would happily overwrite the other change. The client's version must
travel with the request and be compared explicitly:

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/SpringDataInventoryService.java:24:35"
```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/SpringDataLockingIntegrationTest.java:93:105"
```

| Request | Result | Row afterward |
|---|---|---|
| `restock(id, expectedVersion = 0, 50)` after another change made version 1 | `ObjectOptimisticLockingFailureException` | `stock 9, version 1` (unchanged) |
| `restock(id, expectedVersion = 1, 50)` | returns new version `2` | `stock 50, version 2` |

In a REST API, return the version as an `ETag` header and require `If-Match` on updates. Copying
the client's version into the entity's `@Version` field is **not** a substitute. The JPA
specification says the application must not modify that field, so compare it explicitly as above.

### Mapping lock failures to HTTP responses

Lock failures are expected outcomes, not `500` errors:

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/InventoryConflictAdvice.java:10:35"
```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/SpringDataLockingIntegrationTest.java:177:191"
```

**Result:** both map to `409 Conflict` with a `ProblemDetail` body (`Stale version`, `Item busy`).
The test calls the handler methods directly; it doesn't start an MVC application.

### Pessimistic locking: lock the row while you work on it

=== "Spring Data JPA"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/InventoryItemRepository.java:16:19"
    ```

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/SpringDataInventoryService.java:37:40"
    ```

=== "EntityManager"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/InventoryService.java:24:30"
    ```

In Spring Data, `@Lock` goes on a repository query method. It also works on derived queries such as
`findBySku`. `PESSIMISTIC_WRITE` makes Hibernate add a PostgreSQL row-lock clause (`FOR UPDATE` style) to the
select. Any other transaction that tries to lock the same row **waits until the first one commits or
rolls back**. It then reads the newest committed version.

```mermaid
sequenceDiagram
    autonumber
    participant T1 as T1 reserve 3
    participant DB as PostgreSQL
    participant T2 as T2 reserve 2
    T1->>DB: select ... for update (stock 10), row locked
    T1->>DB: update stock = 7
    T2->>DB: select ... for update
    Note over T2,DB: T2 waits, no SQL error
    T1->>DB: commit, lock released
    DB-->>T2: row with stock 7 (the committed value)
    T2->>DB: update stock = 5, commit
```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/LockingIntegrationTest.java:126:145"
```

**Result:** while T1 holds the lock, `pg_stat_activity` shows exactly one session waiting on a
`Lock`, and T2 is not done. After T1 commits, T2 continues with stock 7, and the final stock is
**5**.

**Don't want to wait?** Use lock timeout `0`, which Hibernate sends as `NOWAIT`. In Spring Data, pass
it as a query hint:

=== "Spring Data JPA"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/InventoryItemRepository.java:21:25"
    ```

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/SpringDataInventoryService.java:42:45"
    ```

    ```java
    --8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/SpringDataLockingIntegrationTest.java:143:160"
    ```

=== "EntityManager"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/InventoryService.java:32:42"
    ```

    ```java
    --8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/LockingIntegrationTest.java:148:166"
    ```

**Result:** fails immediately, and stock is unchanged. The database error is PostgreSQL's
`ERROR: could not obtain lock on row in relation "inventory_items"`. Through the Spring Data
repository, Spring translates it to a `PessimisticLockingFailureException`, which the advice above
maps to `409`. A positive hint value (milliseconds) waits up to that long instead.

**Under contention:** 10 simultaneous `reservePessimistic(id, 1)` calls on stock 5 give exactly
**5 successes** and 5 `InsufficientStockException`s, with final stock **0**. No caller fails with a
version conflict, because callers queue up instead.

=== "Spring Data JPA"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/SpringDataLockingIntegrationTest.java:124:140"
    ```

=== "EntityManager"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/LockingIntegrationTest.java:169:185"
    ```

Costs and rules:

- The lock is held until the **transaction ends**. Keep these transactions short, and never call
  slow remote services while holding a row lock.
- Each waiting caller holds a pool connection, so hot rows can exhaust the pool.
- Locking rows in different orders in two transactions can **deadlock**. PostgreSQL aborts one with
  `40P01`. Lock in a consistent order (for example by ID) and retry deadlock victims.
- A row lock protects only rows that exist. It can't stop a concurrent `INSERT` of a duplicate. Use
  a unique constraint for that.

### Atomic conditional update: let the database do the check

=== "Spring Data JPA"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/InventoryItemRepository.java:27:32"
    ```

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/SpringDataInventoryService.java:47:50"
    ```

    ```java
    --8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/SpringDataLockingIntegrationTest.java:165:172"
    ```

=== "EntityManager"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/locking/InventoryService.java:44:58"
    ```

    ```java
    --8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/LockingIntegrationTest.java:190:197"
    ```

**Result:** 10 simultaneous calls on stock 5 give exactly **5 successes**, with final `stock = 0`
and `version = 5`. There is no retry, no explicit lock held across statements, and one round trip.
The method returns `false` when stock is insufficient.

**Trap:** a bulk update bypasses the persistence context. The `EntityManager` version shows it
(the Spring Data method above avoids it with `flushAutomatically` and `clearAutomatically`):

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/LockingIntegrationTest.java:200:213"
```

**Result:** the database holds `6`, but the entity already loaded in the same transaction still says
**10**. Clear or refresh it (`em.refresh(entity)`), or don't mix bulk updates with loaded entities
in one unit of work. The update also increments `version` explicitly, so concurrent optimistic
writers still detect the change.

### Choosing a strategy

| | Optimistic `@Version` | Pessimistic `PESSIMISTIC_WRITE` | Atomic `UPDATE ... WHERE` |
|---|---|---|---|
| Lock held | none | row lock until commit | only during the statement |
| On conflict | exception, then retry in a new transaction | waits (or fails at once with `NOWAIT`) | condition fails and `0` rows are updated |
| Measured, 10 callers | some fail without retry. All succeed with retry | exactly 5 of 10 on stock 5, no errors | exactly 5 of 10 on stock 5, one statement each |
| Best for | low contention, user edits, long think time | high contention on few rows, expensive retries | one simple invariant such as stock or balance |
| Main risk | retry storms, repeated side effects | waiting, pool exhaustion, deadlocks | stale persistence context, logic must fit SQL |
| In Spring Data | `findById` + `@Version` | `@Lock(PESSIMISTIC_WRITE)` on a query method, plus a lock-timeout `@QueryHints` | `@Modifying(flushAutomatically = true, clearAutomatically = true) @Query("update ...")` |

Database constraints (`check (stock >= 0)`, unique keys) are still needed as the last line of
defense, whichever strategy you choose.

**Memory cue:** *optimistic detects, pessimistic waits, and an atomic update makes the database
decide. Retry only in a new transaction.*

## 11. Auditing, bulk operations, and large batches

Every example here runs in `AuditingBulkBatchIntegrationTest` against PostgreSQL. The test uses a
controllable `Clock` and a switchable current user, so timestamps and authors are exact:

```bash
./gradlew :modules:08-jpa-hibernate:integrationTest --tests lab.jpahibernate.AuditingBulkBatchIntegrationTest
```

### Auditing: who created or last changed a row, and when

**Three parts are needed.** If any is missing, the audit columns stay `null` without any error:

1. **Entity:** `@EntityListeners(AuditingEntityListener.class)` plus the audit annotations.
2. **Configuration:** `@EnableJpaAuditing`. Spring Data auditing also needs `spring-aspects` on the
   classpath; `spring-boot-starter-data-jpa` includes it.
3. **Sources:** an `AuditorAware` bean for *who*, and a time source for *when*.

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/auditing/Document.java:17:41"
```

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/auditing/AuditingConfiguration.java:11:22"
```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:350:354"
```

`AuditorAware` must return a **trusted** identity, such as the authenticated principal. Never use a
value from the request body. Injecting a `Clock` gives one time source, and lets tests pin it.

#### On insert: both pairs are filled

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:96:103"
```

**Result:** `createdAt = updatedAt = 2026-01-01T09:00:00Z`, `createdBy = updatedBy = alice`.

#### On update: only the "last modified" pair changes, and nothing is remembered

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:106:123"
```

| Column | After alice creates (09:00) | After bob edits (10:00) |
|---|---|---|
| `created_at` / `created_by` | 09:00 / alice | 09:00 / alice (`updatable = false`) |
| `updated_at` / `updated_by` | 09:00 / alice | **10:00 / bob** |
| `title` | `Q1 report` | `Q1 report (final)`, and the old value is gone |

**Auditing columns are not a history.** They hold only the *latest* modifier, not what changed. A
direct SQL update can overwrite them, and no prior values are kept. For a change log or compliance
trail, use Hibernate Envers, an append-only audit table written in the same transaction, or change
data capture.

#### What `AuditingEntityListener` does

`AuditingEntityListener` (Spring Data JPA, `org.springframework.data.jpa.domain.support`) is a
standard **JPA entity listener**: a class whose callback methods JPA calls on lifecycle events of
the entities it is attached to. In Spring Data JPA 3.4 it has two callbacks:

| Method | JPA callback | Fills |
|---|---|---|
| `touchForCreate(entity)` | `@PrePersist`, before the `INSERT` | `@CreatedBy`, `@CreatedDate`, and the two "last modified" fields |
| `touchForUpdate(entity)` | `@PreUpdate`, before the `UPDATE` of a dirty entity | `@LastModifiedBy`, `@LastModifiedDate` only |

```mermaid
sequenceDiagram
    autonumber
    participant App as Service
    participant H as Hibernate
    participant L as AuditingEntityListener
    participant AH as AuditingHandler
    participant Src as AuditorAware and DateTimeProvider
    App->>H: repository.save(new Invoice(...))
    H->>L: @PrePersist touchForCreate(invoice)
    L->>AH: markCreated(invoice)
    AH->>Src: current auditor? current time?
    Src-->>AH: alice, 09:00
    AH->>AH: write the annotated fields on the entity
    H->>H: INSERT, audit values included
```

The listener itself does very little. The work happens in `AuditingHandler`, which
`@EnableJpaAuditing` creates. It finds the annotated fields and asks your `AuditorAware` and time
source for values.

**Why `spring-aspects` is required:** JPA, not Spring, creates the listener instance, so Spring
can't use constructor injection. The class is `@Configurable`, and Spring's AspectJ support in
`spring-aspects` (`AnnotationBeanConfigurerAspect`) injects the `AuditingHandler` into the instance
JPA created. Without it, startup fails with "spring-aspects.jar is not on the classpath".

What follows from it being a JPA listener:

| Fact | Consequence |
|---|---|
| It reacts only to `@PrePersist` and `@PreUpdate` | Bulk JPQL `update`/`delete` and native SQL skip it, so no audit values ([shown below](#bulk-updates-bypass-auditing)) |
| `@PreUpdate` runs only when Hibernate flushes a **dirty** entity | Loading, or saving without changes, doesn't touch `updatedAt` |
| It sets fields before the SQL runs | The values go into the same `INSERT`/`UPDATE`, with no extra query |
| It overwrites the annotated fields | Client-supplied `createdBy` values are replaced. A trusted `AuditorAware` is still required |
| It runs only for entities it is attached to | Each entity must opt in, as described next |

#### Set up once, opt in per entity

Some parts exist **once per application**, others **per audited entity**:

| Part | How often |
|---|---|
| `@EnableJpaAuditing`, `AuditorAware` bean, time source | **once**, shared by all entities |
| `@EntityListeners(AuditingEntityListener.class)` | per entity, unless inherited |
| The four annotated audit fields | per entity, unless inherited |

An entity that has the annotations but no listener is **silently not audited**:

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/auditing/NoteWithoutListener.java:12:16"
```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:162:169"
```

**Result:** after saving, `createdAt` and `createdBy` are both **`null`**, and nothing reports an
error.

**Fix: declare the listener and fields once in a `@MappedSuperclass`.** Each subclass gets the
listener, and each subclass's own table gets the four columns:

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/auditing/Auditable.java:13:31"
```

=== "Invoice"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/auditing/Invoice.java:9:12"
    ```

=== "Comment"

    ```java
    --8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/auditing/Comment.java:9:12"
    ```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:140:159"
```

**Result:** `Comment` and `Invoice` are both created by `alice` at 09:00. After bob adjusts the
invoice at 10:00, it shows `createdBy = alice` and `updatedBy = bob` at 10:00, with no auditing
code in either entity.

| Way to opt in | Per-entity work | Trade-off |
|---|---|---|
| `@EntityListeners` + fields on each entity (like `Document` above) | everything, repeated | explicit, but easy to forget on a new entity |
| **`@MappedSuperclass Auditable`** (recommended) | `extends Auditable` | uses the one Java superclass slot |
| Default listener in `META-INF/orm.xml` (`<persistence-unit-defaults><entity-listeners>`) | the annotated fields | no annotation per entity, but the XML is easy to overlook, and the fields are still needed. Not tested in this lab |
| Spring Data's `AbstractAuditable<U, PK>` | `extends AbstractAuditable<User, Long>` | ready-made, but fixes the ID mapping and expects the auditor to be an entity (`@ManyToOne`) |

### Bulk operations: one statement, outside the persistence context

A JPQL `update`/`delete` runs as **one SQL statement** for all matching rows. That is fast, but it
skips entity loading, so it skips everything that works on entities: dirty checking, entity
listeners (including auditing), `@Version` increments (unless you set them yourself), cascades,
and the in-memory state of already loaded entities.

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/auditing/DocumentRepository.java:9:18"
```

#### Bulk updates bypass auditing

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:126:137"
```

**Result:** the status is `ARCHIVED`, but `updated_at` is still `09:00` and `updated_by` is still
`alice`, even though the change happened a day later and was made by `batch-job`. If audit columns
must be correct, set them in the statement itself
(`set d.status = ..., d.updatedAt = :now, d.updatedBy = :user`).

#### Without clearing, loaded entities are stale

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:174:191"
```

| What | Value |
|---|---|
| Rows updated | `1` |
| `loaded.getStatus()` | **`DRAFT`** |
| `em.find(...)` again in the same transaction | **`DRAFT`**: `find` returns the cached instance and doesn't query |
| Database | `ARCHIVED` |

#### Worse: changing the stale entity silently undoes the bulk update

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:215:227"
```

```text
1. find(7)                 → object #7 in memory: status = DRAFT
2. archiveDrafts()         → database: ARCHIVED, object #7: still DRAFT
3. loaded.retitle(...)     → object #7 is dirty
4. commit → flush          → UPDATE documents SET title = ?, status = 'DRAFT', ... WHERE id = 7
                              (Hibernate writes every mapped column by default)
```

**Result:** the database ends with **`status = DRAFT`**. The archive is undone and no error is raised.
`Document` has no `@Version`, so nothing detects the conflict. With a `@Version` field, and a bulk
statement that increments it (as `InventoryItem`'s does), the stale flush would instead fail with
an optimistic-lock exception. `@DynamicUpdate`, which writes only changed columns, would avoid this
particular overwrite. But the object would still hold wrong data, so it's not a substitute for
clearing.

#### With `flushAutomatically` and `clearAutomatically`, reads are fresh and pending changes kept

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:194:212"
```

**Result:** after the bulk update, the old reference is detached (`em.contains(loaded) == false`).
A new `find` returns `ARCHIVED`, and the pending title change `Draft v2` was **saved**, because the
flush ran before the clear.

After the clear, old references are **detached**. Changing them does nothing, so the bulk change
survives, but the change you intended is lost too. Reload first, then modify:

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:230:244"
```

**Result:** status stays `ARCHIVED`, and the title stays `Draft`, because the rename on the
detached reference was never written.

**Order matters:** flush first, then bulk update, then clear. Clearing without flushing discards
pending changes that Hibernate hasn't written yet. Hibernate's automatic flush before queries
doesn't guarantee they are written, for example with `FlushModeType.COMMIT`. Set both flags
explicitly instead of relying on it.

### Large batches: bound memory and actually batch the SQL

Every persisted entity stays in the persistence context, together with a snapshot for dirty
checking, until the transaction ends or you clear it.

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:249:260"
```

**Result:** **200** managed entities after persisting 200 rows. With 1,000,000 rows the job slows
down (each flush dirty-checks everything) and eventually runs out of memory.

**Fix: flush and clear every chunk:**

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/batching/BatchImporter.java:11:31"
```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:263:280"
```

**Result:** **0** managed entities afterward, and never more than 50 during the import. The
measured cost is **8 or 9 prepared statements for 200 rows**: 4 JDBC insert batches of 50, plus 4–5
sequence calls that each reserve 50 IDs. That needs two settings working together:

| Setting | Where | Effect |
|---|---|---|
| `hibernate.jdbc.batch_size=50` | Hibernate properties | Groups up to 50 inserts of the same entity into one JDBC batch |
| Pooled `SEQUENCE` with `allocationSize = 50` | entity ID mapping | IDs are known before the INSERT, and one sequence call serves 50 rows |
| Chunk size = batch size | `BatchImporter.CHUNK_SIZE` | Each `flush()` sends exactly one full batch |

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/batching/ImportedRow.java:14:18"
```

#### `IDENTITY` IDs disable insert batching

```java
--8<-- "modules/08-jpa-hibernate/src/main/java/lab/jpahibernate/batching/IdentityImportedRow.java:13:17"
```

```java
--8<-- "modules/08-jpa-hibernate/src/integrationTest/java/lab/jpahibernate/AuditingBulkBatchIntegrationTest.java:283:294"
```

**Result:** **200 prepared statements for 200 rows**, with the same `batch_size=50`. Hibernate has to
run each insert at once to learn the generated ID.

| Import of 200 rows | Statements | Managed entities at end |
|---|---|---|
| `persist` loop, no clear | — | 200 |
| `BatchImporter` (sequence IDs, flush + clear every 50) | **8–9** | **0** |
| `IDENTITY` IDs, same batch size | **200** | 200 |

Other notes:

- `saveAll()` is a loop of `save()` calls. It is neither one SQL statement nor one batch.
- For very large loads with no entity logic, `StatelessSession`, `JdbcTemplate.batchUpdate`, or
  PostgreSQL `COPY` avoid the persistence context entirely.
- Commit in chunks if one huge transaction would hold locks or WAL for too long. Make the job
  restartable, because a failure halfway then leaves part of the data committed.

### Second-level cache, briefly

L2 caching is opt-in and depends on configuration. It needs a cache provider and a consistency
strategy per entity. It does **not** see changes made by bulk statements, other applications, or
direct SQL unless they evict it. Query caching is separate from entity caching. Measure hit rates
and invalidation cost before enabling either broadly.

**Memory cue:** *auditing records only the last change, and bulk statements skip it. Flush before
bulk work and clear after. Batch with sequence IDs, and clear every chunk.*

## 12. More than one database

Each database needs its own `DataSource`, its own `LocalContainerEntityManagerFactoryBean` (scanning
only that database's entity package), and its own `JpaTransactionManager`. Repositories are
assigned with `@EnableJpaRepositories(basePackages = ..., entityManagerFactoryRef = ...,
transactionManagerRef = ...)`. There is still no atomic commit across the two. The tested examples
(which manager a plain `@Transactional` uses, a failed second commit, read-replica routing) are in
[Spring Transactions: multiple data sources](../spring-transactions/concepts.md#9-multiple-data-sources).

For **tenant databases added at runtime**, see
[Spring Transactions: dynamic data sources](../spring-transactions/concepts.md#10-dynamic-data-sources-database-per-tenant).
With JPA, prefer Hibernate's built-in multi-tenancy (`MultiTenantConnectionProvider` plus
`CurrentTenantIdentifierResolver`) over a routing `DataSource`. For shared tables, use `@TenantId`.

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
2. **Bytecode Enhancement:** Hibernate can instrument persistent attribute writes to track changes and reduce snapshot comparisons. It does not eliminate all snapshots, mutable-value comparisons, or collection-tracking costs; behavior depends on enhancement and mappings.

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
2. When a transaction-scoped persistence context closes, entities detach. Transaction completion does not always close the context: open-in-view or an extended context can keep it open. Lazy collections use persistent collection wrappers, distinct from to-one entity proxies.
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

# Design Pattern Concepts & Trade-Offs

A deep exploration of the most critical design patterns in enterprise Java and Spring Boot. For each pattern: **Problem $\to$ Naive Approach $\to$ Pattern Solution $\to$ Spring / Modern Implementation $\to$ Trade-offs $\to$ When NOT to use**.

---

## 1. Strategy Pattern

### Problem & Naive Approach
A core algorithm varies based on runtime conditions (e.g. payment rails, routing channels, fee calculations). The naive approach uses an expanding procedural `switch (type)` or cascading `if/else` block. Every new payment rail forces modifications across multiple existing methods, violating the Open/Closed Principle and causing merge conflicts and regression hazards.

### Pattern Solution & Modern Spring Implementation
The **Strategy Pattern** extracts each variant into an independent class implementing a shared interface (`PaymentStrategy`).
In Spring Boot, strategies register as `@Component` beans. The coordinator injects `List<PaymentStrategy>`, populating an immutable registry map:

```mermaid
flowchart TD
    Client["Client / PaymentService"] --> Factory["PaymentStrategyFactory"]
    Factory -->|"Resolves Strategy"| Strategy["PaymentStrategy (Interface)"]
    Card["CreditCardPaymentStrategy"] -.->|implements| Strategy
    PayPal["PayPalPaymentStrategy"] -.->|implements| Strategy
    Crypto["CryptoPaymentStrategy"] -.->|implements| Strategy
```

### Trade-offs & When NOT to use
- **Pros**: Full adherence to Open/Closed Principle; strategies can be unit tested in isolation without mocks; zero merge conflicts when adding new rails.
- **Cons**: Increases the total number of classes.
- **When NOT to use**: If there are only 2 static variants that will never change (e.g. `MALE`/`FEMALE`), a simple boolean or record method is vastly preferable to an entire strategy hierarchy.

---

## 2. Factory Method & Abstract Factory

### Problem & Naive Approach
Instantiating complex object graphs directly with `new` tightly couples the caller to concrete implementation classes. When product families or environment-specific implementations (e.g. Local vs AWS S3 storage clients) are needed, scattered `new` calls make swapping configurations impossible.

### Pattern Solution & Spring Integration
- **Factory Method**: Defines an interface method for creating an object, deferring instantiation to subclasses or Spring `@Bean` producer methods.
- **Abstract Factory**: Creates whole families of related or dependent objects without specifying their concrete classes (e.g. UI theme widgets or Cloud provider resources).

```java
@Configuration
public class StorageFactoryConfig {
    @Bean
    @ConditionalOnProperty(name = "storage.type", havingValue = "s3")
    public StorageClient s3StorageClient() {
        return new S3StorageClient();
    }

    @Bean
    @ConditionalOnProperty(name = "storage.type", havingValue = "local", matchIfMissing = true)
    public StorageClient localStorageClient() {
        return new LocalDiskStorageClient();
    }
}
```

### When NOT to use
Do not build abstract factory hierarchies when Spring's native Dependency Injection and `@ConditionalOn...` annotations already handle environment-specific bean instantiation.

---

## 3. Builder Pattern (with Invariant Validation)

### Problem & Naive Approach
Objects with more than 4–5 parameters suffer from the "telescoping constructor" anti-pattern:
```java
public User(String id, String name, String email, String phone, Address addr, boolean active, ...)
```
Callers easily transpose parameters of the same type (e.g. swapped `firstName` and `lastName`), and creating partially populated objects requires dozens of constructor overloads.

### Pattern Solution & Modern Java 21
The **Builder Pattern** provides a fluent API for parameter accumulation, culminating in a `build()` method that enforces multi-attribute invariants:

```java
User user = new User.Builder()
    .username("johndoe")
    .email("john@example.com")
    .creditLimit(new BigDecimal("500.00"))
    .build(); // Invariant validation happens here atomically!
```

### Trade-offs & When NOT to use
- **Pros**: Parameter clarity, immutable resulting objects, centralized invariant validation before instantiation.
- **When NOT to use**: For simple data-carrier DTOs with 2–3 fields, use Java 21 **records** instead. Do not build 50-line builders for 3-field records.

---

## 4. Adapter Pattern

### Problem & Naive Approach
An existing or third-party component provides necessary functionality, but its interface does not match what your domain core requires. The naive approach scatters vendor-specific conversion logic, data types, and status code checks directly throughout domain business services.

### Pattern Solution
The **Adapter Pattern** wraps the foreign adaptee class and implements the target domain port interface, translating signatures, types, and exceptions:

```mermaid
flowchart LR
    Domain["Domain Service"] -->|"Calls Port"| Port["PaymentGatewayPort<br/>(pay(accountId, amount))"]
    Adapter["LegacyVendorAdapter"] -.->|implements| Port
    Adapter -->|"Translates & Calls"| Vendor["VendorSDKClient<br/>(makeDirectDebit(acct, cents))"]
```

### When NOT to use
Do not create adapters between two internal classes that you own and can freely refactor. The Adapter pattern is intended for bridging incompatible boundaries.

---

## 5. Decorator vs. Proxy Pattern

Both patterns wrap a target class and implement the same interface, but their **design intent** differs:

```mermaid
flowchart TD
    subgraph DecoratorIntent["Decorator Pattern (Enhance Behavior)"]
        DecClient["Caller"] --> DecOuter["CachingDecorator"]
        DecOuter --> DecInner["CompressionDecorator"]
        DecInner --> DecTarget["BaseQueryService"]
    end

    subgraph ProxyIntent["Proxy Pattern (Control Access / Lifecycle)"]
        ProxyClient["Caller"] --> Proxy["TransactionalSecurityProxy"]
        Proxy -->|"Lazy Loads / Checks Auth"| RealSubject["RealSubject"]
    end
```

| Dimension | Decorator Pattern | Proxy Pattern |
|---|---|---|
| **Primary Intent** | Dynamically **adds responsibilities/behaviors** (caching, compression, encryption). | **Controls access, lifecycle, or remote boundaries** (lazy init, security, RPC). |
| **Creation** | Composed dynamically by the caller/factory; wraps other decorators recursively. | Usually creates or manages the real instance internally; transparent to caller. |
| **Spring Analogy** | Custom query caching wrappers, custom IO filter streams. | Spring AOP `@Transactional`, `@Async`, and `@PreAuthorize` dynamic proxies. |

### When NOT to use
- **Decorator**: when the wrapper order affects correctness (security must wrap caching, not vice versa) or when only one fixed behavior exists — a plain subclass or a cross-cutting AOP concern is simpler. See the [decorator order bug](code-review.md#3-decorator-order-bug-authorization-leak) exercise.
- **Proxy**: when the indirection hides real behavior — proxies that swallow exceptions, add latency, or conceal that a call is remote make debugging harder. If the caller *should* know it is crossing a boundary, make the boundary explicit instead.

---

## 6. Chain of Responsibility Pattern

### Problem & Naive Approach
A request must pass through multiple validation, fraud, or transformation steps. The naive approach bundles all rules into a single 500-line method full of nested `if` statements. Adding or reordering checks requires high-risk edits to monolithic validation code.

### Pattern Solution
The **Chain of Responsibility** decouples the sender from handlers by giving multiple objects a chance to handle the request. Handlers link in a pipeline; each handler processes the request and decides whether to forward it to `next.handle(context)` or short-circuit upon error:

```mermaid
flowchart LR
    Req["Order Context"] --> H1["FraudCheckHandler"]
    H1 -->|"Pass"| H2["CreditLimitHandler"]
    H2 -->|"Pass"| H3["InventoryCheckHandler"]
    H1 -.->|"Fail: Short-circuit"| Exit["Return Error"]
    H2 -.->|"Fail: Short-circuit"| Exit
```

### Trade-offs & When NOT to use
- **Pros**: Each rule is independently testable and reorderable; adding a check is a new class, not an edit to a monolith.
- **Cons**: Ordering becomes a correctness concern — a cheap check placed after an expensive one wastes work, and a skipped handler can silently bypass a required validation. The chain must be assembled deliberately (a registry/`@Order` contract, not ad-hoc wiring).
- **When NOT to use**: If every step must always run and collect all violations (e.g. bean validation), use a composite validator that accumulates errors instead of a short-circuiting chain. Two or three stable `if` statements do not justify a pipeline abstraction.

---

## 7. Repository Pattern

### Problem & Naive Approach
Persistence mechanics — `EntityManager` calls, criteria construction, transaction-scoped
queries — scattered across service classes couple business logic to the storage engine.
The naive approach makes every service know *how* data is fetched, so swapping the store
(another schema, a different database, an in-memory fake in tests) means editing every
service, and query logic gets duplicated between callers.

### Pattern Solution & Spring Implementation
The **Repository Pattern** hides persistence behind a collection-like interface: the domain
asks for `findByEmail(...)`, `save(order)`, `findAll(spec)` as if working with an in-memory
set, while the repository translates that into JPA, SQL, or any other mechanism. In Spring
Data JPA the interface *is* the implementation — `interface OrderRepository extends
JpaRepository<Order, Long>` — the container generates the class at startup; for complex
queries, [Specifications](#9-specification-pattern) or `@Query` methods plug into the same
seam.

```mermaid
flowchart LR
    Service["Domain Service"] -->|"findByEmail / save"| Repo["OrderRepository (interface)"]
    Repo -.->|implemented by| SDJ["Spring Data generated proxy"]
    SDJ -->|"JPQL / Criteria"| EM["EntityManager"]
    EM --> DB[("PostgreSQL")]
```

### Trade-offs & When NOT to use
- **Pros**: Business logic is storage-agnostic and unit-testable against the interface;
  query logic lives in one place; schema/store migrations touch one layer.
- **Cons**: An extra indirection; generic `findAll`/`save` abstractions can hide expensive
  operations (N+1, unbounded loads) behind innocent-looking calls.
- **When NOT to use**: Do not create anemic pass-through interfaces that just forward every
  `EntityManager` call one-to-one — that adds a layer without encapsulating anything. And do
  not leak JPA types (`Entity`, `Pageable`, criteria objects) through the repository boundary
  into the domain; at that point the repository is an interface in name only.

---

## 8. State Pattern

### Problem & Naive Approach
Complex lifecycles (e.g. `Order: DRAFT -> PAID -> SHIPPED -> CANCELLED`) governed by nested flags (`boolean isPaid, boolean isShipped, boolean isCancelled`) result in error-prone conditional logic:
```java
if (isPaid && !isShipped && !isCancelled) { ... }
```
Invalid state combinations occur easily, and adding new states requires updating every lifecycle method.

### Pattern Solution
The **State Pattern** encapsulates state-specific behavior into dedicated classes implementing an `OrderState` interface. State transitions occur by re-assigning `context.setState(new NextState())`. Illegal transitions throw fast:

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> PAID: pay()
    DRAFT --> CANCELLED: cancel()
    PAID --> SHIPPED: ship()
    PAID --> CANCELLED: cancel() [Refund]
    SHIPPED --> [*]
    CANCELLED --> [*]
```

### Trade-offs & When NOT to use
- **Pros**: Illegal transitions become compile-visible — each state's class only exposes its legal exits; adding a state means adding a class and one transition edge, not editing every lifecycle method.
- **Cons**: State objects must coordinate through the context, which can obscure where transitions happen; transitions needing data from multiple states get awkward (the context becomes a data bag).
- **When NOT to use**: Two or three states with rare transitions are fine as an `enum` + guarded methods — a state hierarchy earns its cost only when the transition matrix is large or growing. If transitions must be enforced for *external* callers (a real order workflow), also persist and validate the state in the database — the pattern governs in-memory behavior, not storage integrity.

---

## 9. Specification Pattern

### Problem & Naive Approach
Domain filtering criteria (e.g. "Customer is adult, has active subscription, and no overdue balances") become duplicated across UI controllers, database queries, and batch jobs.

### Pattern Solution
The **Specification Pattern** encapsulates business rules into reusable objects that can be logically chained via `and()`, `or()`, and `not()`:
```java
Specification<Product> activePremium = inStockSpec.and(premiumSpec);
boolean eligible = activePremium.isSatisfiedBy(product);
```
In Spring Data JPA, `org.springframework.data.jpa.domain.Specification` leverages this pattern to construct dynamic Hibernate Criteria queries without SQL injection risk.

### Trade-offs & When NOT to use
- **Pros**: Each rule is a named, unit-testable object; composing `and`/`or`/`not` builds new criteria without new code; the same rule can drive in-memory filtering and JPA queries.
- **Cons**: One class per rule explodes class count; deeply composed specs produce queries whose generated SQL is hard to predict and tune; specs that only ever run one combination pay abstraction cost for flexibility they never use.
- **When NOT to use**: A single fixed predicate is clearer as a method (`isEligible()`) or a named JPA query. Do not build a specification framework for two criteria applied once — and do not use JPA `Specification` for queries that must be audited or hand-tuned SQL; that abstraction trades control for convenience.

---

## 10. Template Method Pattern

### Problem & Naive Approach
Multiple algorithms share identical operational skeletons (e.g. initialize transaction $\to$ execute operation $\to$ commit $\to$ log metrics) with only minor variations in the execution step. Duplicating the boilerplate leads to forgotten log lines or mismatched transaction commit calls.

### Pattern Solution
The **Template Method Pattern** defines the skeleton of an algorithm in an abstract base class `final` method, deferring specific variant steps to abstract or hook methods overridden by subclasses:

```java
public abstract class DataMigrator {
    public final void runMigration() {
        connect();
        extract();
        transform();
        load();
        cleanup();
    }
    protected abstract void transform();
}
```
*Contrast with Strategy*: Template Method uses **inheritance** (fixed compile-time skeleton), whereas Strategy uses **composition** (interchangeable runtime behaviors).

### Trade-offs & When NOT to use
- **Pros**: The invariant skeleton (ordering, transaction boundaries, resource cleanup) is written once and enforced; subclasses cannot accidentally reorder or skip steps.
- **Cons**: Inheritance is rigid — a subclass gets exactly the base's contract and nothing else; behavioral variance that crosses method boundaries cannot be expressed; deep hierarchies become hard to refactor.
- **When NOT to use**: If the variable step needs to change at runtime or be combined differently per caller, use Strategy/composition — Spring's own `JdbcTemplate`/`RestTemplate` style (callback interfaces passed in, not subclassed) is the more flexible direction for most cases. Prefer composition unless the skeleton itself is the reusable asset.

---

## 11. Observer Pattern

### Problem & Naive Approach
One component must notify many others that something happened — an order placed triggers email, audit, analytics, and cache invalidation. The naive approach hard-codes every call inside the publisher (`orderService.email(); orderService.audit(); ...`), so each new reaction edits the publisher and couples it to every subscriber's interface.

### Pattern Solution
The **Observer Pattern** inverts the wiring: the publisher emits an event and interested observers subscribe independently. Spring implements it with `ApplicationEventPublisher` / `@EventListener` — see [Internals](#3-the-observer-pattern-applicationeventmulticaster) for the dispatch mechanics.

```java
// Publisher knows nothing about its subscribers
publisher.publishEvent(new OrderPlacedEvent(orderId));

// Each reaction is an independent subscriber
@EventListener
public void sendConfirmation(OrderPlacedEvent e) { ... }
```

### Trade-offs & When NOT to use
- **Pros**: Publisher/subscriber are fully decoupled; adding a reaction is a new listener, not an edit; subscribers can be `@Async` or `@TransactionalEventListener`-scoped independently.
- **Cons**: Event flow becomes implicit — you cannot read the call chain top-to-bottom, debugging requires tracing listener registration, and event ordering between listeners is not guaranteed.
- **When NOT to use**: If there is exactly one reaction that must run in the same transaction and is part of the operation's correctness, call it directly — an event adds indirection without buying decoupling. Avoid events for request/response needs (`@EventListener` has no return value) and for anything where losing the event silently breaks a business invariant — events are fire-and-forget by default.


## Internals

How the Spring Framework leverages classic and enterprise design patterns under the hood to achieve non-invasive inversion of control, transaction management, and aspect-oriented programming.

---

### 1. The Proxy Pattern in Spring AOP

Spring's declarative enterprise capabilities (`@Transactional`, `@Async`, `@Cacheable`, `@PreAuthorize`) rely entirely on the **Dynamic Proxy Pattern**.

```mermaid
flowchart TD
    Client["Client / Controller"] --> Proxy["AOP Proxy Bean<br/>(JDK Proxy or CGLIB)"]
    
    subgraph ProxyInterception["Proxy Interception Pipeline"]
        Sec["Security Check (@PreAuthorize)"]
        Tx["Transaction Begin (@Transactional)"]
        Target["Target Business Method<br/>(OrderService.placeOrder)"]
        TxCommit["Transaction Commit / Rollback"]
    end

    Proxy --> Sec
    Sec --> Tx
    Tx --> Target
    Target --> TxCommit
```

#### JDK Dynamic Proxy vs. CGLIB Bytecode Proxy
Spring chooses between two proxy strategies:

| Dimension | JDK Dynamic Proxy (`java.lang.reflect.Proxy`) | CGLIB / ByteBuddy Proxy |
|---|---|---|
| **Mechanism** | Generates bytecode in memory implementing the target's interfaces. | Generates a dynamic subclass that overrides non-final methods. |
| **Requirements** | Target class **must implement at least one interface**. | Target class does not require interfaces, but **cannot be `final`**. |
| **Field Access** | Target fields cannot be accessed directly (interception via interface methods). | Target methods must not be `final`; constructor runs twice during proxying. |
| **Spring Boot Default** | Default in Spring Boot 1.x. | **Default in Spring Boot 2.x & 3.x** (`spring.aop.proxy-target-class=true`). |

#### The Self-Invocation Gotcha
When method `A()` in class `OrderService` calls method `B()` in the same class:
```java
public void a() {
    b(); // Direct internal invocation bypassing proxy!
}

@Transactional
public void b() { ... }
```
Because the call is executed on `this` rather than through the Spring AOP proxy instance, the transactional interception advice is **never triggered**.

---

### 2. BeanPostProcessor: The Template Method & Proxy Factory

Spring's bean lifecycle is a masterclass in the **Template Method Pattern**. The `AbstractAutowireCapableBeanFactory` defines the fixed creation skeleton:

```mermaid
flowchart TD
    Init["1. Instantiate Bean (Constructor)"] --> Populate["2. Populate Properties (Dependency Injection)"]
    Populate --> BPPBefore["3. BeanPostProcessor.postProcessBeforeInitialization()"]
    BPPBefore --> InitMethod["4. Invoke @PostConstruct / InitializingBean"]
    InitMethod --> BPPAfter["5. BeanPostProcessor.postProcessAfterInitialization()<br/>[AOP PROXY WRAPPING HAPPENS HERE]"]
    BPPAfter --> Ready["6. Bean Ready in ApplicationContext"]
```

#### Dynamic Proxy Substitution
In step 5 (`postProcessAfterInitialization`), classes like `AbstractAutoProxyCreator` inspect bean annotations. If `@Transactional` or `@Aspect` is detected, the original raw bean is wrapped in a dynamic proxy, and the **proxy reference** is returned to the container. All other beans inject the proxy, not the raw instance.

---

### 3. The Observer Pattern: ApplicationEventMulticaster

Spring implements the **Observer Pattern** through its event subsystem:
- **Subject**: `ApplicationEventPublisher`
- **Dispatcher**: `ApplicationEventMulticaster` (`SimpleApplicationEventMulticaster`)
- **Observer**: `ApplicationListener<E>` or `@EventListener` methods

```mermaid
sequenceDiagram
    autonumber
    actor Caller
    participant Publisher as ApplicationEventPublisher
    participant Multicaster as SimpleApplicationEventMulticaster
    participant Listener1 as EmailNotificationListener
    participant Listener2 as AuditLogListener

    Caller->>Publisher: publishEvent(OrderPlacedEvent)
    Publisher->>Multicaster: multicastEvent(event)
    Multicaster->>Listener1: onApplicationEvent(event)
    Multicaster->>Listener2: onApplicationEvent(event)
    Multicaster-->>Caller: Synchronous completion (default)
```

#### Internal Threading & Async Execution
By default, `SimpleApplicationEventMulticaster` executes listeners **synchronously on the caller's thread within the active database transaction**.
If a listener is annotated with `@Async` or if a `TaskExecutor` is configured on the multicaster, events are dispatched asynchronously to worker thread pools, converting in-process observer calls into non-blocking background jobs.

---

### 4. Chain of Responsibility: Servlet Filters & HandlerInterceptors

Spring Web MVC routes HTTP traffic through two distinct Chains of Responsibility:

```mermaid
flowchart LR
    Request["HTTP Request"] --> Filter1["Security Filter"]
    Filter1 --> Filter2["Trace ID Filter"]
    Filter2 --> Dispatcher["DispatcherServlet"]
    Dispatcher --> Interceptor1["Auth Interceptor"]
    Interceptor1 --> Interceptor2["RateLimit Interceptor"]
    Interceptor2 --> Controller["@RestController"]
```

1. **Servlet Filter Chain (`FilterChain`)**: Low-level HTTP envelope handling (security headers, CORS, TLS termination).
2. **Spring MVC HandlerInterceptor (`preHandle`, `postHandle`, `afterCompletion`)**: Application-level cross-cutting logic with full access to the resolved handler method metadata (`HandlerMethod`).

## Related

- [Design Patterns module overview](index.md)
- [Interview questions](questions.md)
- [Code review exercises](code-review.md)
- [Solutions](solutions.md)
- [Tests](tests.md)
- [Production scenarios](production.md)
- [Exercises](exercises.md)

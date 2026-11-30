# Spring Core Concepts

## 1. Inversion of Control (IoC) & Dependency Injection (DI)

- **Inversion of Control (IoC)**: An architectural principle where the control flow of object creation, configuration, and lifecycle management is transferred from application code to a framework container.
- **Dependency Injection (DI)**: The specific pattern used to implement IoC by providing dependent objects to a class from the outside rather than allowing the class to instantiate them directly.

```mermaid
flowchart LR
    subgraph Traditional Control
        AppA["OrderService"] --> |new| RepoA["OrderRepositoryImpl"]
    end
    subgraph Inversion of Control
        Container["Spring IoC Container"] --> |Instantiates & Injects| AppB["OrderService"]
        Container --> |Instantiates| RepoB["OrderRepositoryImpl"]
        AppB -.-> |Depends on Interface| RepoB
    end
```

### Dependency Injection Flavours:
1. **Constructor Injection (Standard & Recommended)**: Dependencies are declared as `final` constructor parameters. Enforces immutability, guarantees complete object initialization before use, and enables fast unit testing without Spring context.
2. **Setter Injection**: Dependencies are injected via public `set...()` methods. Useful for optional dependencies.
3. **Field Injection (`@Autowired` on private fields)**: Anti-pattern. Hides dependencies, creates circular dependency risks, and makes classes impossible to instantiate immutably in unit tests without reflection.

### Discovering and registering beans

A **bean definition** is a recipe (type, factory, scope, dependencies); a **bean instance** is the
object created from that recipe. Registering a definition does not necessarily instantiate it yet.

| Mechanism | When to use it | Example / memory cue |
|---|---|---|
| `@Component` | A class you own that scanning should discover | General managed component |
| `@Service` | Application/domain service component | Intent; not an automatic transaction boundary |
| `@Repository` | Persistence adapter component | Eligible for exception translation when the relevant infrastructure is configured |
| `@Controller` / `@RestController` | Web handler component | MVC handles request mapping; see Spring MVC |
| `@Configuration` + `@Bean` | Explicit factories, especially library types you cannot annotate | Configuration is the recipe book; method is the factory |
| `@Import` | Explicitly assemble configuration without broad scanning | Import a known configuration class |

`@ComponentScan` searches its configured packages; by default it starts at the declaring class's
package. A component outside those packages is not automatically registered. A class created with
`new` in business code is not automatically a Spring bean either.

```java
--8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q05BeanVsComponentExample.java:23:30"
```

Here `thirdPartyClient` is the default bean name (the factory method name). The complete source
registers `AppConfig` in an `AnnotationConfigApplicationContext`, which makes Spring run the factory.
`@Bean` is a convenient way to register third-party objects, not the only possible registration API.

### Choosing among multiple beans

Spring resolves constructor dependencies primarily by type, then applies candidate selection rules:

| Situation | Tool | Outcome |
|---|---|---|
| One implementation of `PaymentGateway` | Constructor parameter of that interface | Inject the matching bean |
| Multiple gateways, one usual default | `@Primary` on one candidate | Prefer it for a single-valued dependency |
| This service explicitly needs the regional gateway | `@Qualifier("regional")` on the dependency and matching candidate | Narrow candidates by qualifier metadata/name |
| Need every implementation | Inject `List<PaymentGateway>` or `Map<String, PaymentGateway>` | All matching beans; map keys are bean names |
| Dependency may be absent or must be obtained later | `ObjectProvider<PaymentGateway>` | Explicit optional/deferred lookup; `getIfAvailable()` still fails if candidates are ambiguous |

**Failure → fix:** two gateway beans plus an unqualified single dependency can cause
`NoUniqueBeanDefinitionException`. Choose a meaningful qualifier or default, not field injection.
`@Order` orders supported collections/advice; it is not a general replacement for `@Primary`.
A single constructor needs no `@Autowired`; constructor injection makes dependencies explicit,
but does not make mutable dependency objects immutable.

## 2. ApplicationContext vs BeanFactory

### Mental model: engine vs complete application container

`BeanFactory` is the **bean-management engine contract**: it knows how to obtain beans and resolve
their dependencies. `ApplicationContext` is the **application container contract** built on that
foundation, adding events, resources, internationalization, and application startup/shutdown support.

**They are not two unrelated containers that Spring switches between.** `ApplicationContext`
indirectly extends `BeanFactory`, so an application context also provides bean-factory operations.
Common context implementations delegate bean management to an internal `DefaultListableBeanFactory`.

| Responsibility | Standalone bean factory | Application context |
|---|---|---|
| Create beans and inject dependencies | Yes | Yes, through its bean factory |
| Singleton creation by default | Generally on demand; explicit pre-instantiation is possible | Non-lazy singletons are normally pre-instantiated during context refresh |
| Discover registered `BeanFactoryPostProcessor` / `BeanPostProcessor` beans and register/invoke them | Must be arranged explicitly | Managed automatically during context refresh |
| Application events, message sources, resource-pattern resolution | Not part of the basic `BeanFactory` contract | Built-in application infrastructure |
| Typical direct user | Framework/infrastructure author needing low-level control | Application developer, usually through Spring Boot |

A standalone bean factory can still run bean lifecycle callbacks and registered post-processors.
The distinction is **automatic application infrastructure**, not "BeanFactory cannot support AOP".
AOP depends on the appropriate proxy-creating post-processors being registered.

### Who chooses — the developer or Spring?

The use cases above are **design guidance**, not rules Spring uses to inspect your business code.

| Situation | Who makes the choice? | What you normally do |
|---|---|---|
| Spring Boot application | Boot creates a suitable `ApplicationContext` based on application type and configuration; the developer can customize this | Start the application with `SpringApplication.run(...)` |
| Plain Spring, without Boot | Developer chooses and creates the context | Usually use `AnnotationConfigApplicationContext` |
| Specialized framework/container infrastructure | Infrastructure author deliberately chooses lower-level APIs | May create/configure a `DefaultListableBeanFactory` directly |
| Ordinary business service | No container selection belongs here | Declare constructor dependencies and let Spring inject them |

For Boot, servlet, reactive, and non-web applications normally receive different context
implementations. **All are application contexts**; a small application is not automatically assigned
a standalone bean factory to save memory.

### Concrete example: starting an order application

Suppose `OrderService` depends on `OrderRepository`:

1. Your application starts through `SpringApplication.run(...)`.
2. Boot creates an application context and prepares its environment and bean definitions.
3. During context refresh, Spring invokes factory post-processors and registers bean post-processors.
4. The internal bean factory creates the non-lazy singleton `OrderRepository`, then injects it into
   `OrderService`. Bean post-processors can wrap eligible beans in proxies.
5. The application becomes ready. Requests reuse these singleton beans; Spring does not choose a
   different container for each request.
6. When the context closes, Spring destroys its managed singleton beans and runs destruction callbacks.

You normally never write `getBean()` inside `OrderService`: constructor injection expresses the
relationship directly. Container lookup belongs mainly at application boundaries or in infrastructure.

### Lazy vs eager: defaults, not absolute capabilities

- An application context normally creates **non-lazy singletons** during refresh — not every bean.
  Prototype beans are created on lookup; request/session targets require their corresponding scope.
- `@Lazy` can defer a bean's creation. However, a lazy bean needed directly by an eager singleton
  is still created to satisfy that dependency unless the injection itself is deferred (for example,
  through a lazy proxy or `ObjectProvider`).
- Boot's `spring.main.lazy-initialization=true` changes the application's initialization defaults.
  Faster startup trades off against later error discovery and first-use latency.
- A standalone `DefaultListableBeanFactory` can explicitly pre-instantiate singletons. Therefore
  "BeanFactory = always lazy, ApplicationContext = always eager" is incorrect.

**Interview answer:** In a normal Boot application, Boot creates an `ApplicationContext` for me.
It uses a bean factory underneath. I would choose a standalone bean factory only for specialized
infrastructure requiring explicit control over container setup, not simply because the app is small.

## 3. Bean Scopes & Scoped Proxies

- **`singleton` (Default)**: One instance per bean definition per container. Two definitions of the same class can produce two singleton instances. A singleton can be shared across threads and requests; its scope provides no thread-safety guarantee.
- **`prototype`**: A new instance is created every time the bean is requested from the container (`getBean()` or via `ObjectProvider`).
- **`request` / `session` / `application`**: Web-aware scopes bound to HTTP servlet request/session lifecycles.

### Long-lived vs short-lived beans

These are relative lifetime descriptions, **not additional Spring scopes**:

| Bean | Lifetime | Example |
|---|---|---|
| Singleton | Usually from application startup until context shutdown | Shared `CheckoutService` serving thousands of requests |
| Application-scoped | Until the servlet application shuts down | State shared across a `ServletContext` |
| Session-scoped | Until an HTTP session expires or is invalidated | A user's shopping cart across multiple requests |
| Request-scoped | One HTTP request | Correlation ID, request-specific checkout information |
| Prototype | Created on each container lookup; subsequent lifetime is caller-managed | A mutable report builder acquired for one operation |

For example, a singleton service is **long-lived relative to** a request-scoped context. A session
bean is also long-lived relative to a request bean. A prototype is not automatically short-lived:
if a singleton keeps its reference, that instance can remain reachable for the application's lifetime.

**The mismatch:** a long-lived object retains its injected references. Direct injection does not
mean "replace this field whenever a new request begins" — even if the dependency's declared scope
is `request` or `prototype`.

### Why a scoped proxy exists

Constructor injection normally resolves a dependency **once, when the receiving bean is created**.
That is a problem when a long-lived bean needs a shorter-lived dependency:

- **Singleton → prototype, without a proxy/provider:** the singleton receives one prototype instance
  at construction and keeps it. Calling the singleton does **not** request another prototype.
- **Singleton → request bean, without a proxy/provider:** eager singleton creation normally fails
  because there is no active HTTP request at startup. If resolved during a request, a directly
  captured target still cannot automatically change on the next request.

A **scoped proxy** is a stable injected reference, not the actual scoped object. On each delegated
method call it asks the container for the target in the **currently active scope**.
For example, a singleton `CheckoutService` can hold a proxy for a request-scoped `RequestContext`:
request A calls through the proxy to context A; request B calls through the same proxy to context B.
The singleton itself remains shared — the proxy does not make its other mutable fields thread-safe.

### Broken flow — directly injecting a request target into a singleton

Assume `CheckoutService` is a singleton and `RequestContext` uses plain `@Scope("request")`
with no scoped proxy:

```mermaid
flowchart TD
    Start["Application starts: no HTTP request exists"] --> Singleton["Spring creates singleton CheckoutService"]
    Singleton --> Resolve["Constructor needs RequestContext"]
    Resolve --> Lookup["Container tries to resolve the actual request-scoped target"]
    Lookup --> Missing["No active request scope on startup thread"]
    Missing --> Error["ScopeNotActiveException: request scope is not active"]
    Error --> Fail["Dependency creation fails; normally wrapped in a bean creation / unsatisfied dependency exception"]
```

This is normally a **startup failure**, not an automatic conversion of the request bean into a
singleton. Making the singleton lazy only postpones resolution: if it first resolves during request
A, it captures context A directly. It still has no mechanism to select context B on a later request,
which can cause stale data and cross-request information exposure. Spring does not universally
reject scope mismatches in advance.

A prototype mismatch behaves differently: creation succeeds, but the singleton retains the one
prototype it received. There is no startup scope error because prototype creation needs no HTTP
request context.

### Corrected flow — inject a stable proxy, resolve the target later

Use `@RequestScope` (class-based scoped proxy by default), an explicitly configured scoped proxy,
or an `ObjectProvider<RequestContext>` lookup at the point of use:

```mermaid
flowchart TD
    Start["Startup: create singleton CheckoutService"] --> Proxy["Inject stable RequestContext proxy: no target lookup yet"]
    Proxy --> Ready["Singleton ready; holds the same proxy for its lifetime"]
    Ready --> A["Request A invokes CheckoutService"]
    Ready --> B["Request B invokes CheckoutService"]
    A --> CallA["Service calls a method through the proxy"]
    B --> CallB["Service calls a method through the same proxy"]
    CallA --> TargetA["Resolve RequestContext A in active request A"]
    CallB --> TargetB["Resolve RequestContext B in active request B"]
    TargetA --> EndA["Request A ends: Spring runs target destruction callbacks"]
    TargetB --> EndB["Request B ends: Spring runs target destruction callbacks"]
```

**What changes:** the singleton retains the proxy rather than a request target. Target resolution
moves from startup to method invocation. Multiple calls during request A use the same request target;
request B gets its own target. The proxy does **not** create a request context when none is active:
calling it from a background task can still fail with `ScopeNotActiveException`.

### What is the default?

| Declaration | Default scope | Default scoped-proxy behavior |
|---|---|---|
| `@Component` / `@Bean`, no scope annotation | `singleton` | No scoped proxy |
| `@Scope("request")`, `@Scope("session")`, or `@Scope("prototype")` | Explicitly named scope | No scoped proxy: `@Scope` defaults to `ScopedProxyMode.DEFAULT`, normally resolving to `NO` unless component scanning is configured otherwise |
| `@RequestScope` | `request` | `TARGET_CLASS` — class-based scoped proxy |
| `@SessionScope` | `session` | `TARGET_CLASS` — class-based scoped proxy |
| `@ApplicationScope` | Servlet-context `application` | `TARGET_CLASS` — class-based scoped proxy |

Thus **`@RequestScope` and plain `@Scope("request")` differ in their proxy default**.
These are scoped-proxy defaults, independent of Spring Boot's AOP proxy configuration.

### Choosing a proxy mode or a provider

| Choice | How it works | When to use / limitation |
|---|---|---|
| `ScopedProxyMode.NO` | Injects the resolved target directly | Same-lifetime dependencies, or intentionally retaining one prototype instance |
| `ScopedProxyMode.TARGET_CLASS` | CGLIB subclass delegates to the scoped target | Convenient transparent calls; target class must not be `final`, and `final` methods cannot be intercepted |
| `ScopedProxyMode.INTERFACES` | JDK proxy exposes target interfaces | Inject through an interface; avoids the subclass requirement, but cannot be injected as the concrete implementation |
| `ObjectProvider<T>` | Explicit lookup with `getObject()` at the point of use | Useful when acquisition must be visible, or one prototype instance must serve several method calls |

**When to use it:** a singleton service needs request/session-specific state without becoming
request/session-scoped itself. You do not need a scoped proxy merely because a bean has a scope;
use one when deferred, scope-aware target resolution is required. Stateless shared services normally
remain singleton with ordinary constructor injection.

### Lifecycle and production pitfalls

- **Request scope is not thread scope.** It resolves against the request bound to the current
  execution context. An `@Async` task, scheduler, or manually created thread does not automatically
  inherit it; calling the proxy there typically throws `ScopeNotActiveException`. Pass immutable
  request data explicitly rather than retaining a request-scoped object for background work.
- **Do not dereference the proxy during singleton construction or `@PostConstruct`.** No HTTP
  request is normally active yet. Injection can succeed while the first target method call fails.
- **Prototype proxies resolve a new target per delegated method call.** Calling `setValue()` and
  then `execute()` can reach two different instances. Use `ObjectProvider.getObject()` once per
  operation when those calls need the same instance. Spring does not automatically invoke prototype
  destruction callbacks; the caller must manage resource cleanup.
- **Session beans can be accessed concurrently** by requests in the same session. A scoped proxy
  is a lookup mechanism, not mutual exclusion.
- **Application scope differs from singleton:** application is per `ServletContext`; singleton is
  per bean definition per container, not one instance across the entire JVM.

**Interview check:** Why does injecting a prototype into a singleton not create a new prototype
for every service call? Because injection happens once; a provider or scoped proxy introduces the
later lookup. Choose the provider when the operation needs explicit control over target lifetime.

## 4. The Spring Bean Lifecycle

```mermaid
flowchart TD
    Def["1. Load BeanDefinitions (BFPPs execute)"] --> Inst["2. Instantiate Bean Constructor"]
    Inst --> Pop["3. Populate Properties & Injected Dependencies"]
    Pop --> Aware["4. BeanNameAware / ApplicationContextAware Callbacks"]
    Aware --> BPPBefore["5. BeanPostProcessor.postProcessBeforeInitialization()"]
    BPPBefore --> Init["6. @PostConstruct / InitializingBean.afterPropertiesSet()"]
    Init --> BPPAfter["7. BeanPostProcessor.postProcessAfterInitialization() (Proxy Wrapping)"]
    BPPAfter --> Ready["8. Bean is Ready for Use"]
    Ready --> Destroy["9. @PreDestroy / DisposableBean.destroy() (on Context Close)"]
```

### Lifecycle callbacks: initialize locally, clean up predictably

```java
--8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q07BeanLifecyclePhasesExample.java:12:25"
```

The source registers this class in a context: `initialized` becomes true after refresh; `destroyed`
becomes true after context close. Direct construction does not invoke these annotations.

| Hook | Purpose | Trade-off |
|---|---|---|
| `@PostConstruct` | Validate/initialize after injection | Keep local and bounded; proxy advice is not generally ready for calls made here |
| `InitializingBean.afterPropertiesSet()` | Spring-specific initialization callback | Couples the type to Spring |
| `@Bean(initMethod = "...")` | Initialize an object without changing its class | Useful for third-party classes |
| `@PreDestroy` / `DisposableBean.destroy()` / bean destroy method | Release resources on managed destruction | Not guaranteed on process kill/crash; prototype cleanup belongs to its caller |
| `SmartLifecycle` | Coordinate start/stop phases for active components | Use for managed workers/listeners, not ordinary field setup |

For distinct configured methods, initialization normally runs `@PostConstruct`, then
`afterPropertiesSet()`, then the custom init method. `@PostConstruct` is itself invoked through a
bean post-processor during the before-initialization phase; the diagram is a simplified overview.
Avoid remote warm-up work in constructors or blocking indefinitely in initialization. Shutdown
callbacks are best-effort process lifecycle hooks, not durable business delivery guarantees.

### Factory post-processors vs bean post-processors

| Extension | Operates on | Example | Important boundary |
|---|---|---|---|
| `BeanDefinitionRegistryPostProcessor` | Definition registry | Register additional definitions | Runs before normal bean creation |
| `BeanFactoryPostProcessor` | Bean definitions/factory metadata | Adjust a property value before construction | Avoid `getBean()` here: it can instantiate beans prematurely |
| `BeanPostProcessor` | Bean instances | Inject annotations, invoke lifecycle callbacks, wrap eligible instances in proxies | Runs for managed instances, not arbitrary `new` objects |

**Memory cue: factory processor changes the recipe; bean processor processes the object.**
Application contexts discover these infrastructure beans automatically. Keep their dependencies
minimal so ordinary beans do not get created before all post-processors are available.

## 5. Proxy Mechanisms & AOP

Spring AOP uses runtime proxies to weave cross-cutting concerns (such as `@Transactional`, `@Async`, `@Cacheable`, `@Audited`):

- **JDK Dynamic Proxies**: Generated via `java.lang.reflect.Proxy`. Requires the target class to implement one or more interfaces.
- **CGLIB Proxies**: Generated via bytecode enhancement by subclassing the target class at runtime. Default in Spring Boot.

### The Self-Invocation Problem
Spring AOP advice only executes when a method call enters from the **outside through the proxy**. If method `A()` calls method `B()` within the same class (`this.B()`), the call executes on the target instance directly, completely bypassing the proxy and its aspect interceptors.

### AOP vocabulary and advice selection

| Term | Plain meaning | Example |
|---|---|---|
| Join point | An interceptable execution | A method execution through a Spring proxy |
| Pointcut | Which executions match? | `execution(* lab.springcore..*.*(..))` |
| Advice | What runs at those executions? | Timing, authorization, transaction interception |
| Aspect | Groups pointcuts and advice | A managed `@Aspect` bean |

`@Before` runs before execution; `@AfterReturning` sees normal completion;
`@AfterThrowing` sees matching exceptions; `@After` runs like `finally`.
`@Around` controls whether/how execution proceeds and can change the return value or exception.
Call `ProceedingJoinPoint.proceed()` when the target should execute; do not silently swallow failures.

```java
--8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q17AopPointcutAdviceOrderingExample.java:13:31"
```

With both aspects registered and AOP enabled, lower `@Order` values have higher precedence:
security enters → metrics enters → target → metrics exits → security exits. The source's standalone
`main` does not create a context, so it does not itself demonstrate interception. The advice bodies
are pass-through scaffolding, not actual security enforcement or measurement.

Plain Spring needs proxy infrastructure (for annotation-style aspects, typically
`@EnableAspectJAutoProxy`); Boot can auto-configure it with the appropriate AOP dependencies.
`@Aspect` alone does not register an object as a bean. Spring proxy AOP intercepts method executions,
not arbitrary field access or constructor execution as AspectJ weaving can.

### Proxy boundaries and fixes

- JDK proxies expose interfaces; depend on the interface rather than casting to the implementation.
- Class-based proxies cannot subclass `final` classes or intercept `final`/`private` methods.
- Self-invocation and manually created objects bypass proxy advice. Prefer extracting the advised
  operation into a separate injected collaborator; do not default to self-injection or `AopContext`.
- AOP does not automatically make a singleton thread-safe. Keep per-request state out of shared fields.
- Configuration-class enhancement, scoped proxies, and business AOP proxies solve different problems;
  the presence of one does not prove a transaction/security advice ran.

## 6. Decoupled Events

`ApplicationEventPublisher` and `@EventListener` decouple the publisher from concrete subscribers,
although both still depend on an event contract. Events do not inherently prevent dependency cycles.

- Publishers emit domain event records (`publisher.publishEvent(new OrderCreatedEvent(...))`).
- Listeners normally execute synchronously on the publisher's thread. A slow listener delays the
  publisher; an unhandled listener exception can propagate back to it.
- `@Async` listeners need async support and executor configuration. They do not automatically inherit
  the publisher's thread-bound transaction/request context; handle failures explicitly.
- `@TransactionalEventListener` defaults to `AFTER_COMMIT`. With no transaction, it normally does
  not run unless `fallbackExecution=true`. Other phases include `BEFORE_COMMIT`, `AFTER_ROLLBACK`,
  and `AFTER_COMPLETION`.
- **Example:** notify after an order commits, not before a rollback might invalidate it. If an
  after-commit listener needs to persist new data, use a deliberately separate transaction; the
  original commit is already finished. See the transactions topic for detailed semantics.
- **Durability boundary:** an in-process event is not a message broker. A crash after commit but
  before handling can lose the notification. Use an outbox/durable publication mechanism when the
  business requires eventual delivery, and make consumers idempotent.

## 7. Conditions, profiles, and the Environment

`Environment` provides ordered property sources and active/default profiles. It is the lookup view;
Boot's config-data loading and precedence rules build on it, not the other way around.

```java
--8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q16EnvironmentPropertySourceExample.java:11:27"
```

This example adds a property source at the front, so its pool-size value wins over lower-priority
sources, and activates `production` before refresh. Changing a property source later does not
magically reconstruct existing singleton beans or rebind every field.

| Tool | Meaning | When to choose it |
|---|---|---|
| `Environment.getProperty(...)` | Look up/convert a value | Infrastructure needing programmatic access |
| `@Value("${...}")` | Inject a property placeholder; a colon can specify a fallback | Small individual values; prefer typed configuration for groups |
| `@Profile("production")` | Register only when the profile expression matches | Environment-role variants |
| `@Conditional(...)` | Register only when a `Condition` matches | Custom definition-time selection |

```java
--8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q15CustomConditionalEvaluationExample.java:15:32"
```

The condition here deliberately always returns true, so the bean is registered. A real condition
can inspect `ConditionContext.getEnvironment()` and annotation metadata. Conditions are evaluated
during configuration processing, **not on each business call**: changing a feature flag after startup
does not automatically unregister this bean. Avoid creating application beans or making remote calls
from condition evaluation.

**Failure → fix:** a required constructor dependency is excluded by a profile/condition → context
startup fails. Align the consumer's condition, supply an appropriate alternative, or model genuine
optionality explicitly. Do not add dummy defaults that hide a required missing configuration.

See [Spring Boot configuration](../spring-boot/concepts.md#3-externalized-configuration-precedence)
for config files, imports, secrets, and deployment precedence; keep those Boot-specific rules there.


## Internals

### 1. DefaultListableBeanFactory Architecture

`DefaultListableBeanFactory` is the core engine of Spring's IoC container:

```mermaid
flowchart TD
    Registry["BeanDefinitionRegistry (Registers BeanDefinitions)"] --> Factory["DefaultListableBeanFactory"]
    Meta["Class Scanning / @Configuration Parsing"] --> Def["BeanDefinition (Class, Scope, Lazy, AutowireMode)"]
    Def --> Factory
    Factory --> Instantiate["doCreateBean()"]
```

- **`BeanDefinition`**: Encapsulates metadata describing how a bean should be created (class name, scope, factory method name, constructor argument values, property overrides).
- **`BeanFactoryPostProcessor` (BFPP)**: Executes after all `BeanDefinition`s are registered but before any bean instance is created, allowing property placeholder replacement (`PropertySourcesPlaceholderConfigurer`) and configuration parsing (`ConfigurationClassPostProcessor`).

### 2. The Three-Level Singleton Cache & Circular Dependencies

To resolve circular dependencies between singleton beans, `DefaultSingletonBeanRegistry` maintains three distinct caching levels:

```mermaid
flowchart LR
    L3["Level 3: singletonFactories (Map&lt;String, ObjectFactory&gt;)"] -->|Early Proxy Creation| L2["Level 2: earlySingletonObjects (Map&lt;String, Object&gt;)"]
    L2 -->|Fully Initialized| L1["Level 1: singletonObjects (Map&lt;String, Object&gt;)"]
```

1. **`singletonObjects` (Level 1 Cache)**: Holds fully initialized, post-processed singleton beans ready for public consumption.
2. **`earlySingletonObjects` (Level 2 Cache)**: Holds early references to beans (partially initialized instances or early proxies) exposed to break circular references.
3. **`singletonFactories` (Level 3 Cache)**: Holds lambda `ObjectFactory<?>` producing the early reference or early AOP proxy if required (`getEarlyBeanReference`).

#### Why Constructor Cycles Fail:
The early-reference mechanism requires an instance to exist before its remaining dependencies are
populated; it does not require every bean to have a default constructor. For a direct constructor
cycle A → B → A, neither constructor can complete first, so no early instance is available.

**Boot 3.5 rejects circular references by default.** Even when explicitly allowed, early exposure
only supports certain singleton cycles (typically setter/field population), not arbitrary constructor
or prototype cycles, and proxy wrapping can complicate resolution. Prefer extracting a shared
collaborator or reversing the dependency. An injection-point `@Lazy` proxy can defer lookup, but
postponing resolution is not the same as removing the architectural cycle.

### 3. CGLIB Configuration Class Enhancement (`proxyBeanMethods`)

When a class is annotated `@Configuration(proxyBeanMethods = true)`:

1. `ConfigurationClassPostProcessor` uses CGLIB `Enhancer` to generate a subclass of the configuration class at runtime.
2. Inter-method `@Bean` invocations (e.g. `repoA()` calling `dbConnection()`) are intercepted by `ConfigurationClassEnhancer.BeanMethodInterceptor`.
3. If the bean already exists in the container, the interceptor returns the existing singleton bean from `beanFactory.getBean("dbConnection")` rather than executing the method body again, ensuring strict singleton guarantees.

With `proxyBeanMethods = false`, direct Java calls between factory methods are **not intercepted**.
For example, calling `client()` inside another factory executes the method again instead of looking
up the managed client. This does not change bean scope: container lookups of the registered singleton
still return that singleton. Prefer factory-method parameters for dependencies so both modes resolve
collaborators through the container. The `true` setting is the `@Configuration` default; choose
`false` when inter-method interception is unnecessary. This enhancement is separate from business AOP.

### 4. Spring AOP Interceptor Chain Execution

When a proxied bean method is invoked:

```mermaid
flowchart TD
    Call["Caller invokes method on Proxy"] --> Advised["CglibAopProxy / JdkDynamicAopProxy"]
    Advised --> Chain["Fetch Interceptor Chain (MethodInterceptor[])"]
    Chain --> RMI["ReflectiveMethodInvocation.proceed()"]
    RMI --> Advice1["Advice 1 (e.g. @Order(1) SecurityAspect)"]
    Advice1 --> Advice2["Advice 2 (e.g. @Order(2) TransactionInterceptor)"]
    Advice2 --> Target["Target Bean Method Execution"]
    Target --> Return["Return Value / Exception unwinds interceptor chain"]
```

- **`AbstractAutoProxyCreator`**: A `BeanPostProcessor` that scans for matching advisor aspects in `postProcessAfterInitialization()` and wraps the target in a proxy if matches exist.
- **`ReflectiveMethodInvocation`**: Maintains an index pointer advancing through the `List<MethodInterceptor>`. Each interceptor calls `mi.proceed()` to yield control to the next advice in the chain.


## Related

- [Interview Questions](questions.md)
- [Code Review](code-review.md)

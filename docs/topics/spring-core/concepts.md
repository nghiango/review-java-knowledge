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

## 2. ApplicationContext vs BeanFactory

| Feature | `BeanFactory` | `ApplicationContext` |
|---|---|---|
| **Instantiation Strategy** | Lazy (instantiates beans on `getBean()`) | Eager (pre-instantiates all singletons on startup) |
| **Enterprise Features** | Basic DI and lifecycle management | AOP integration, ApplicationEvents, i18n message sources, Environment profiles |
| **Use Case** | Memory-constrained embedded footprints | Standard enterprise web & microservice applications |

## 3. Bean Scopes & Scoped Proxies

- **`singleton` (Default)**: Exactly one instance per Spring `ApplicationContext`. Shared across all threads and requests.
- **`prototype`**: A new instance is created every time the bean is requested from the container (`getBean()` or via `ObjectProvider`).
- **`request` / `session` / `application`**: Web-aware scopes bound to HTTP servlet request/session lifecycles.
- **Scoped Proxy (`proxyMode = ScopedProxyMode.TARGET_CLASS`)**: Injects a CGLIB proxy that dynamically resolves and delegates method calls to the active thread/request-scoped bean instance at runtime.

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

## 5. Proxy Mechanisms & AOP

Spring AOP uses runtime proxies to weave cross-cutting concerns (such as `@Transactional`, `@Async`, `@Cacheable`, `@Audited`):

- **JDK Dynamic Proxies**: Generated via `java.lang.reflect.Proxy`. Requires the target class to implement one or more interfaces.
- **CGLIB Proxies**: Generated via bytecode enhancement by subclassing the target class at runtime. Default in Spring Boot.

### The Self-Invocation Problem
Spring AOP advice only executes when a method call enters from the **outside through the proxy**. If method `A()` calls method `B()` within the same class (`this.B()`), the call executes on the target instance directly, completely bypassing the proxy and its aspect interceptors.

## 6. Decoupled Events

`ApplicationEventPublisher` and `@EventListener` decouple domain services without direct compile-time or runtime circular dependencies:
- Publishers emit domain event records (`publisher.publishEvent(new OrderCreatedEvent(...))`).
- Subscribers handle events synchronously by default or asynchronously via `@Async`.
- `@TransactionalEventListener` defers event execution until the enclosing transaction reaches a specific phase (e.g., `AFTER_COMMIT`).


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
The three-level cache relies on instantiating the raw object via default/empty constructor first before populating dependencies. With **constructor injection**, Bean A cannot be instantiated until Bean B is fully resolved, and Bean B cannot be instantiated until Bean A is resolved, making circular constructor injection physically impossible.

### 3. CGLIB Configuration Class Enhancement (`proxyBeanMethods`)

When a class is annotated `@Configuration(proxyBeanMethods = true)`:

1. `ConfigurationClassPostProcessor` uses CGLIB `Enhancer` to generate a subclass of the configuration class at runtime.
2. Inter-method `@Bean` invocations (e.g. `repoA()` calling `dbConnection()`) are intercepted by `ConfigurationClassEnhancer.BeanMethodInterceptor`.
3. If the bean already exists in the container, the interceptor returns the existing singleton bean from `beanFactory.getBean("dbConnection")` rather than executing the method body again, ensuring strict singleton guarantees.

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

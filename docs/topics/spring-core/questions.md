# Spring Core Interview Questions

Four levels of interview questions covering Inversion of Control, Dependency Injection, bean lifecycles, scopes, proxies, Spring AOP, event decoupling, and container internals.

<!-- --8<-- [start:basic] -->
## Basic

### What is Inversion of Control (IoC) and how does Dependency Injection (DI) relate to it?

??? question "Reveal answer"
    **Inversion of Control (IoC)** is a design principle where the control of object creation, configuration, and lifecycle management is delegated to an external container or framework rather than being hardcoded in application logic.
    
    **Dependency Injection (DI)** is the primary design pattern used to implement IoC: the container supplies dependent objects to a class (via constructor, setter, or factory method) rather than the class constructing them internally using `new`.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q01IocVsDiExample.java"
        ```

### Compare Constructor Injection, Setter Injection, and Field Injection. Why is Constructor Injection preferred?

??? question "Reveal answer"
    - **Constructor Injection**: Injects dependencies via constructor arguments. Fields can be declared `final`, guaranteeing immutability and complete initialization. Enables fast unit testing with standard `new` without Spring context.
    - **Setter Injection**: Injects via public setters. Useful for optional dependencies or post-construction reconfiguration.
    - **Field Injection (`@Autowired` on private fields)**: Anti-pattern. Hides dependencies, bypasses immutability, complicates unit testing without reflection, and masks circular dependencies.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q02ConstructorVsFieldInjectionExample.java"
        ```

### What is the difference between `ApplicationContext` and `BeanFactory` in Spring?

??? question "Reveal answer"
    `BeanFactory` is the root interface providing basic IoC and DI capabilities with lazy bean initialization.
    
    `ApplicationContext` extends `BeanFactory` and provides enterprise-level features: eager pre-instantiation of singleton beans at startup, integrated Spring AOP support, `ApplicationEvent` publishing, message resource resolution for i18n, and environment profile configuration.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q03ApplicationContextVsBeanFactoryExample.java"
        ```

### What are the standard Spring stereotype annotations and how do they differ?

??? question "Reveal answer"
    - `@Component`: Generic stereotype for any Spring-managed component.
    - `@Service`: Specialization of `@Component` indicating business logic in the service layer.
    - `@Repository`: Specialization indicating data access objects (DAOs), providing automatic translation of database-specific exceptions into Spring's `DataAccessException` hierarchy.
    - `@Controller` / `@RestController`: Specialization for Spring MVC web presentation layer components handling HTTP requests.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q04SpringStereotypesExample.java"
        ```

### When should you use `@Bean` versus `@Component`?

??? question "Reveal answer"
    - `@Component`: Applied directly on classes you author within your codebase for automatic discovery via component scanning.
    - `@Bean`: Applied on methods inside `@Configuration` classes to explicitly instantiate and configure third-party library classes (e.g. `ObjectMapper`, AWS SDK clients, `RestTemplate`) whose source code cannot be annotated directly.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q05BeanVsComponentExample.java"
        ```

### What are the standard Spring bean scopes and how do `singleton` and `prototype` differ?

??? question "Reveal answer"
    - **`singleton` (Default)**: A single shared instance is created per Spring `ApplicationContext`. All injections reference the same object.
    - **`prototype`**: A new independent instance is created every time the bean is requested from the container (`getBean()` or provider).
    - Web scopes: `request`, `session`, `application`, and `websocket` bound to HTTP/WebSocket lifecycles.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q06SingletonVsPrototypeExample.java"
        ```

### What are the primary phases of the Spring Bean Lifecycle?

??? question "Reveal answer"
    1. **Instantiation**: Constructor invocation.
    2. **Populate Properties**: Inject dependencies and configuration values.
    3. **Aware Callbacks**: `BeanNameAware`, `BeanFactoryAware`, `ApplicationContextAware`.
    4. **Initialization**: `BeanPostProcessor.postProcessBeforeInitialization()`, `@PostConstruct` / `InitializingBean.afterPropertiesSet()`, `BeanPostProcessor.postProcessAfterInitialization()`.
    5. **Destruction**: On container shutdown, `@PreDestroy` / `DisposableBean.destroy()`.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q07BeanLifecyclePhasesExample.java"
        ```

### How does event-driven communication work in Spring Core?

??? question "Reveal answer"
    Spring provides loosely-coupled event messaging:
    - **Event**: A custom payload record or class.
    - **Publisher**: Injects `ApplicationEventPublisher` and invokes `publisher.publishEvent(event)`.
    - **Listener**: Any bean method annotated with `@EventListener` that accepts the event type as a parameter. By default, events are processed synchronously in the publisher's thread.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q08ApplicationEventsExample.java"
        ```
<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate

### What is the difference between `BeanPostProcessor` and `BeanFactoryPostProcessor`?

??? question "Reveal answer"
    - **`BeanFactoryPostProcessor` (BFPP)**: Operates on `BeanDefinition` metadata **before** any bean instances are created. Used for modifying property values or reading configuration (e.g. `PropertySourcesPlaceholderConfigurer`, `ConfigurationClassPostProcessor`).
    - **`BeanPostProcessor` (BPP)**: Operates on actual bean instances **after** instantiation, before and after initialization. Used for scanning annotations, injecting custom proxies (e.g. AOP proxy creation), and initializing wrappers.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q09BppVsBfppExample.java"
        ```

### What does `@Configuration(proxyBeanMethods = true)` do versus `proxyBeanMethods = false` (Lite mode)?

??? question "Reveal answer"
    - `proxyBeanMethods = true` (default): Spring enhances the `@Configuration` class at runtime using CGLIB. Direct inter-method calls between `@Bean` methods (e.g. `beanA()` calling `beanB()`) are intercepted to return the existing singleton instance from the container rather than invoking the method body multiple times.
    - `proxyBeanMethods = false` (Lite mode): Disables CGLIB subclassing for faster startup and lower memory. Inter-method `@Bean` calls execute as standard Java method calls, creating multiple distinct instances unless dependencies are injected as parameters.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q10ProxyBeanMethodsExample.java"
        ```

### How do JDK Dynamic Proxies differ from CGLIB Proxies in Spring?

??? question "Reveal answer"
    - **JDK Dynamic Proxies**: Created via `java.lang.reflect.Proxy`. Requires target classes to implement an interface; only methods declared in the interface are proxied.
    - **CGLIB Proxies**: Created via bytecode enhancement subclassing the target class at runtime. Does not require interfaces. Cannot proxy `final` classes or `final` methods. Spring Boot 2.x+ and 3.x use CGLIB by default (`spring.aop.proxy-target-class=true`).

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q11JdkDynamicVsCglibProxyExample.java"
        ```

### What is the Spring AOP self-invocation problem and how is it resolved?

??? question "Reveal answer"
    Spring AOP generates runtime proxies around beans. When method `A()` in `Service` calls method `B()` in the same class (`this.B()`), execution remains inside the target instance and never passes through the proxy interceptor chain. Consequently, `@Transactional`, `@Async`, or custom `@Aspect` annotations on `B()` are silently ignored.
    
    **Resolution**: Refactor method `B()` into a dedicated collaborator bean, use `ObjectProvider<Service>` for self-injection, or adopt compile-time/load-time AspectJ weaving.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q12SelfInvocationProxyBypassExample.java"
        ```

### What problem arises when injecting a Prototype bean into a Singleton bean, and how do you resolve it?

??? question "Reveal answer"
    **Problem**: A singleton bean is instantiated and wired only once at startup. If a prototype bean is directly injected into a singleton constructor or field, Spring resolves it once during startup, causing the singleton to reuse the same prototype instance forever.
    
    **Resolution**:
    1. Inject `ObjectProvider<PrototypeBean>` and call `provider.getObject()` on demand.
    2. Use method injection with `@Lookup`.
    3. Configure `@Scope(value = "prototype", proxyMode = ScopedProxyMode.TARGET_CLASS)`.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q13PrototypeInSingletonLookupExample.java"
        ```

### How does Spring resolve circular dependencies and why does constructor injection fail on cycles?

??? question "Reveal answer"
    Spring uses a **three-level cache** in `DefaultSingletonBeanRegistry` to resolve setter/field circular dependencies by exposing a partially initialized early instance/factory before property injection.
    
    With **constructor injection**, an instance cannot be created until its constructor parameters are resolved. If Bean A needs Bean B in its constructor, and Bean B needs Bean A in its constructor, neither can be instantiated first, throwing `BeanCurrentlyInCreationException`.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q14CircularDependencyResolutionExample.java"
        ```

### How do custom `@Conditional` annotations and `Condition` evaluations work in Spring?

??? question "Reveal answer"
    Classes implement `org.springframework.context.annotation.Condition` and override `matches(ConditionContext, AnnotatedTypeMetadata)`. Spring evaluates the condition during configuration class parsing; if `matches()` returns `false`, the `@Bean` or `@Component` is skipped and excluded from the `ApplicationContext`.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q15CustomConditionalEvaluationExample.java"
        ```

### How does the Spring `Environment` hierarchy and profile resolution work?

??? question "Reveal answer"
    Spring's `Environment` manages **Profiles** (active/default profiles for conditional bean activation via `@Profile`) and **Properties** from layered `PropertySource`s (JVM system properties, OS environment variables, application properties/YAML). Properties are resolved following strict precedence order from highest to lowest priority sources.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q16EnvironmentPropertySourceExample.java"
        ```

### What is the execution contract of BeanPostProcessor lifecycle hooks and early initialization hazards?

??? question "Reveal answer"

    **Short Answer:** `BeanPostProcessor` (BPP) methods wrap bean creation: `postProcessBeforeInitialization` executes before custom init methods (`@PostConstruct`, `InitializingBean`), and `postProcessAfterInitialization` executes after init, typically creating AOP dynamic proxies.

    **Internal Mechanism:** BPPs are instantiated very early in container startup. If a BPP injects standard application beans in its constructor or fields, it forces those target beans to be instantiated prematurely, bypassing subsequent BPP enhancements (such as autowiring, validation, and transactional proxy wrapping).

    **Common Mistake:** Injecting domain services or repositories directly into custom `BeanPostProcessor` implementations, leading to unproxied "raw" beans that silently bypass `@Transactional` or `@Async` aspects. [Concepts](/topics/spring-core/concepts.md#4-the-spring-bean-lifecycle)

    ??? example "Example"

        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q24BeanPostProcessorLifecycleExample.java"
        ```

### How does ConfigurationCondition evaluate ConfigurationPhase (PARSE_CONFIGURATION vs REGISTER_BEAN)?

??? question "Reveal answer"

    **Short Answer:** `ConfigurationCondition` controls *when* condition checks evaluate: `PARSE_CONFIGURATION` evaluates while parsing `@Configuration` classes before bean definitions exist, while `REGISTER_BEAN` evaluates during bean registration when other bean definitions can be inspected.

    **Internal Mechanism:** Using `REGISTER_BEAN` allows conditions to query the `BeanFactory` to check whether specific bean definitions already exist (such as `@ConditionalOnBean`), avoiding false negative evaluation results during the initial configuration parsing phase.

    **Common Mistake:** Using a standard `Condition` to check for other bean definitions during configuration parsing, which fails because candidate bean definitions have not been registered yet. [Concepts](/topics/spring-core/concepts.md#1-inversion-of-control-ioc-dependency-injection-di)

    ??? example "Example"

        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q25ConditionalPhaseEvaluationExample.java"
        ```

<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior

### How do Pointcut expressions, `@Around` ProceedingJoinPoint, and `@Order` precedence work in Spring AOP?

??? question "Reveal answer"
    - **Pointcut**: Defines execution match rules (`execution(* com.example.service..*.*(..))`, `@annotation(...)`).
    - **`@Around`**: Surrounds target method execution. The advice must explicitly invoke `joinPoint.proceed()` to yield control to subsequent interceptors and the target method.
    - **`@Order`**: Controls aspect chaining order. Lower order numbers have higher precedence, executing first upon entering the chain and last upon exiting.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q17AopPointcutAdviceOrderingExample.java"
        ```

### How do you implement a custom `BeanPostProcessor` to dynamically wrap beans in runtime proxies?

??? question "Reveal answer"
    Implement `BeanPostProcessor` and override `postProcessAfterInitialization(Object bean, String beanName)`. Inspect the bean class or its methods for custom annotations; if matching, return a `Proxy.newProxyInstance(...)` (JDK) or `Enhancer.create(...)` (CGLIB) wrapping the target instance.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q18CustomBeanPostProcessorProxyExample.java"
        ```

### How do Scoped Proxies (`ScopedProxyMode.TARGET_CLASS`) work under the hood?

??? question "Reveal answer"
    When a bean is marked with `ScopedProxyMode.TARGET_CLASS`, Spring generates a CGLIB proxy at container startup and injects the proxy into singletons. When a method is called on the proxy, its method interceptor resolves the active target instance dynamically from the current thread/session context and delegates the call.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q19ScopedProxiesTargetClassExample.java"
        ```

### How does `@TransactionalEventListener` differ from standard `@EventListener`?

??? question "Reveal answer"
    Standard `@EventListener` executes immediately and synchronously in the publisher's thread.
    
    `@TransactionalEventListener` binds to the ongoing Spring database transaction and defers execution to a specific `TransactionPhase` (e.g. `AFTER_COMMIT`, `AFTER_ROLLBACK`, `BEFORE_COMMIT`), ensuring external side-effects (e.g. sending emails or publishing Kafka messages) only fire if the database transaction commits successfully.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q20TransactionalEventListenerPhasesExample.java"
        ```

### How does `DefaultListableBeanFactory` register and merge `RootBeanDefinition` instances?

??? question "Reveal answer"
    Spring parses configuration into generic `BeanDefinition`s and registers them by name in `DefaultListableBeanFactory`'s internal `beanDefinitionMap`. During instantiation, generic definitions are merged into `RootBeanDefinition`s, resolving parent-child inheritance hierarchies, overridden constructor arguments, and computed factory method metadata.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q21DefaultListableBeanFactoryInternalsExample.java"
        ```

### How does Spring's three-level singleton cache resolve circular dependencies and why does constructor injection prevent them?

??? question "Reveal answer"

    **Short Answer:** `DefaultSingletonBeanRegistry` uses three cache levels: `singletonObjects` (ready beans), `earlySingletonObjects` (instantiated beans exposed early), and `singletonFactories` (early reference/proxy factories). Constructor injection fails on cycles because instance instantiation itself cannot complete without resolving the dependent argument.

    **Deep Explanation:** With setter/field injection, Spring instantiates Bean A with its default constructor, places an `ObjectFactory` for A in the 3rd level cache, and proceeds to populate A's properties. When Bean B needs A, B resolves A's early reference from the 3rd level cache (promoting it to the 2nd level) and completes injection. With constructor injection, neither A nor B can be instantiated first, causing `BeanCurrentlyInCreationException`.

    **Internal Mechanism:** The 3rd level factory cache allows `SmartInstantiationAwareBeanPostProcessor` to generate early AOP proxies if necessary before full property injection.

    **Example:** [Circular dependency resolution](/topics/spring-core/concepts.md#4-the-spring-bean-lifecycle).

    **Common Mistake:** Relying on `@Lazy` or setter injection to hide circular dependencies instead of refactoring tangled domains into unidirectional dependencies or event-driven patterns.

    **Production Consideration:** Constructor injection is preferred because it makes circular dependencies fail fast at startup and enforces immutability via `final` fields.

    **Follow-up Questions:**
    - How does the Dependency Inversion Principle prevent circular relationships in domain models? See [Design Patterns: Dependency Inversion](/topics/design-patterns/questions.md)
    - How does Spring Boot 3 disable circular references by default via `spring.main.allow-circular-references=false`? See [Spring Boot: Configuration Properties](/topics/spring-boot/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q26CircularDependencyResolutionExample.java"
        ```

### What are the mechanical limitations of CGLIB and JDK dynamic proxies regarding final methods and object identity?

??? question "Reveal answer"

    **Short Answer:** CGLIB generates runtime subclasses, so `final` classes cannot be proxied and `final` methods cannot be overridden or intercepted. JDK Dynamic Proxies require interfaces and cannot proxy concrete classes. Proxies are distinct wrapper instances, so `proxy == target` returns `false`.

    **Deep Explanation:** When a caller invokes a `final` method on a CGLIB proxy, the JVM cannot dispatch through the generated subclass interceptor; execution falls directly through to the uninitialized proxy state or target method without triggering `@Transactional` or security advice.

    **Internal Mechanism:** CGLIB uses bytecode generation (via ByteBuddy/ASM) to extend the target class and route method calls through method interceptors (`MethodInterceptor.intercept`).

    **Example:** [Proxy mechanisms](/topics/spring-core/concepts.md#5-proxy-mechanisms-aop).

    **Common Mistake:** Declaring business methods as `final` in Spring services and expecting transaction management or method security aspects to execute.

    **Production Consideration:** Keep service classes and methods non-final when relying on CGLIB proxies, or use AspectJ compile-time/load-time weaving (LTW) when proxy limitations are unacceptable.

    **Follow-up Questions:**
    - How does self-invocation bypass transactional interceptors regardless of proxy type? See [Spring Transactions: Proxy Bypass](/topics/spring-transactions/questions.md#how-does-springs-transactional-annotation-work-under-the-hood-and-why-does-self-invocation-bypass-it)
    - What differences exist between Java interface reflection and bytecode subclassing? See [JVM: Bytecode Execution](/topics/jvm/questions.md#what-is-java-bytecode-and-how-does-the-jvm-execute-it)

    ??? example "Example"

        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q27ProxyMechanismsAndBypassingExample.java"
        ```

### How does Spring Framework 6 Ahead-Of-Time (AOT) engine compute RuntimeHints for GraalVM native images?

??? question "Reveal answer"

    **Short Answer:** In GraalVM native compilation, closed-world analysis removes unreferenced reflection, dynamic proxies, and resource files. Spring 6 AOT evaluates application configurations at build time and generates explicit `RuntimeHints` for reflection and proxy generation.

    **Deep Explanation:** Standard JVM applications dynamically discover classes and invoke reflection at runtime. GraalVM AOT native compiler requires pre-declaring all reflection targets, serialization types, and JDK proxies during native image build time.

    **Internal Mechanism:** Spring 6's AOT engine scans bean definitions, runs `BeanFactoryInitializationAotProcessor` implementations, and invokes registered `RuntimeHintsRegistrar` classes to generate `reflect-config.json` and `proxy-config.json`.

    **Example:** [Spring AOT runtime hints](/topics/spring-core/concepts.md#1-inversion-of-control-ioc-dependency-injection-di).

    **Common Mistake:** Relying on runtime reflection without registering `RuntimeHintsRegistrar`, causing `ClassNotFoundException` or `NoSuchMethodException` when executing as a GraalVM native executable.

    **Production Consideration:** Implement `RuntimeHintsRegistrar` for third-party libraries and dynamic payloads parsed via reflection; test native compilation in CI via Spring Boot Native Test.

    **Follow-up Questions:**
    - How does class loading and linking in JVM JIT mode differ from GraalVM native static compilation? See [JVM: Class Loading Lifecycle](/topics/jvm/questions.md#what-are-the-phases-of-the-class-loading-and-linking-lifecycle)
    - What performance tradeoffs exist between JVM JIT peak throughput and GraalVM native startup speed? See [Performance: Startup vs Peak Throughput](/topics/performance/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q28SpringAotReflectionHintsExample.java"
        ```

<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Scenarios

### Production incident: An `@Audited` or `@Transactional` annotation is silently ignored in production. How do you diagnose and fix it?

??? question "Reveal answer"
    **Symptom**: Transactions do not roll back or audit records are missing, but no exceptions are thrown.
    
    **Root Cause**: The annotated method is called from within the same class via self-invocation (`this.method()`). The call bypasses Spring's CGLIB proxy interceptor chain.
    
    **Fix**: Move the transactional/audited method to a dedicated collaborator bean and inject it via constructor, ensuring calls pass through the generated proxy.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q22SelfInvocationAspectFailureScenarioExample.java"
        ```

### Production incident: Spring Boot application crashes during startup due to health check / Kubernetes liveness timeout. How do you diagnose and fix it?

??? question "Reveal answer"
    **Symptom**: Pod startup exceeds probe timeout or fails with `ApplicationContextException` on startup.
    
    **Root Cause**: Heavy blocking network calls, external database queries, or unmanaged thread creation executed inside a bean constructor or `@PostConstruct` method.
    
    **Fix**: Remove blocking I/O from bean initialization. Use `@EventListener(ApplicationReadyEvent.class)` or asynchronous warmup tasks to preload caches after the container has started successfully.

    ??? example "Example"
        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q23StartupBlockingInitScenarioExample.java"
        ```

### Production incident: Injecting prototype-scoped bean into a singleton service causes concurrent state contamination

??? question "Reveal answer"

    **Short Answer:** A singleton service injected with a prototype-scoped bean receives only one instance created during singleton instantiation; subsequent concurrent calls share this single instance, causing multi-threaded race conditions and data corruption.

    **Deep Explanation:** In Spring, scope resolution occurs at injection time. When a singleton bean is created, its dependencies are resolved once. If a prototype bean carries mutable request state (e.g. tenant id or user parameters), all concurrent threads invoking the singleton share that single prototype instance.

    **Internal Mechanism:** The `DefaultListableBeanFactory` creates the prototype bean during the singleton's dependency population phase and never re-resolves it unless requested explicitly.

    **Example:** [Prototype in singleton lookup](/topics/spring-core/code-review.md).

    **Common Mistake:** Expecting `@Scope("prototype")` on a collaborator to automatically provide a new instance on every method invocation of a singleton bean.

    **Production Consideration:** Use `ObjectProvider<T>.getObject()`, `@Lookup` method injection, or scoped proxies (`ScopedProxyMode.TARGET_CLASS`) to resolve fresh instances dynamically upon invocation.

    **Follow-up Questions:**
    - How does safe publication guarantee memory visibility when resolving beans via `ObjectProvider`? See [Concurrency: Safe Publication](/topics/concurrency/questions.md#what-constitutes-safe-publication-of-shared-objects-in-the-java-memory-model)
    - What memory and lifecycle cleanup concerns arise with prototype beans since Spring does not invoke destruction callbacks on prototypes? See [Spring Core: Bean Scopes](/topics/spring-core/concepts.md#3-bean-scopes-scoped-proxies)

    ??? example "Example"

        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q29PrototypeInSingletonLeakScenarioExample.java"
        ```

### Production incident: Internal method call bypasses method-level security and auditing interceptors

??? question "Reveal answer"

    **Short Answer:** Calling a secured or transactional method from within the same class (`this.method()`) bypasses Spring AOP proxy interception, executing the target method without security checks or transaction boundaries.

    **Deep Explanation:** Spring AOP is proxy-based. External callers invoke the proxy, which executes interceptors before delegating to the target instance. Once execution enters the target instance, any internal call to another method on `this` stays within the target instance without returning through the proxy, silently ignoring annotations like `@Secured`, `@PreAuthorize`, or `@Transactional`.

    **Internal Mechanism:** The Java `this` reference points to the unwrapped target object in memory, not the Spring CGLIB/JDK proxy wrapper.

    **Example:** [Self-invocation proxy failure](/topics/spring-core/code-review.md).

    **Common Mistake:** Adding security or transactional annotations to internal helper methods and assuming they will be enforced when invoked from public methods in the same class.

    **Production Consideration:** Refactor the secured method into a separate collaborator bean injected via constructor, or use `((CurrentClass) AopContext.currentProxy()).method()` with `@EnableAspectJAutoProxy(exposeProxy = true)`.

    **Follow-up Questions:**
    - How does Spring Security evaluate method security annotations during proxy dispatch? See [Spring Security: Method Security](/topics/spring-security/questions.md)
    - How does this same proxy bypass mechanism affect database transaction rollback? See [Spring Transactions: Self-Invocation Bypass](/topics/spring-transactions/questions.md#how-does-springs-transactional-annotation-work-under-the-hood-and-why-does-self-invocation-bypass-it)

    ??? example "Example"

        ```java
        --8<-- "modules/04-spring-core/src/examples/java/lab/springcore/questions/Q30ProxySecurityBypassScenarioExample.java"
        ```

<!-- --8<-- [end:scenarios] -->

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### Why prefer constructor injection, and when should a dependency be optional?

??? question "Reveal answer"
    - **Make required collaborators explicit and reject invalid wiring at startup.**
    - **Mechanism:** constructor dependencies allow final fields and ordinary unit construction. Cycles expose unclear responsibilities rather than being hidden by late field injection.
    - **Failure:** nullable optional beans scatter missing-dependency branches; disabling Redis may accidentally disable correctness rather than only performance.
    - **Fix:** use a small interface with an explicit no-op or fallback implementation for genuinely optional behavior. Keep correctness-critical dependencies mandatory.
    - **Trade-off:** too many constructor parameters usually reveal an oversized service; a dependency bag merely hides the design problem.
    - **Follow-up:** When would `ObjectProvider` be better than resolving a bean during construction?
    - **Takeaway:** Dependency structure should reveal operational requirements.

### How do lifecycle callbacks interact with proxies?

??? question "Reveal answer"
    - **Initialization prepares a target; advice generally applies through the published proxy.**
    - **Mechanism:** instantiation, dependency population, aware callbacks, and initialization processing precede normal use; bean post-processors can wrap targets. Some cycles involve early proxy references.
    - **Failure:** expecting transactional advice on self-calls or initialization methods bypasses the intended boundary. Heavy startup I/O can stall the whole context.
    - **Fix:** place advised work in a separate bean invoked after startup, with explicit readiness and failure handling. Manage shutdown via supported lifecycle callbacks.
    - **Trade-off:** JDK proxies expose interface methods; class proxies cannot override final methods. Exact proxy configuration depends on framework and application settings.
    - **Follow-up:** Why might an injected proxy not have the runtime type of the concrete class?
    - **Takeaway:** Lifecycle execution and intercepted application calls are not interchangeable.

### Why does injecting a prototype into a singleton not create a new object per call?

??? question "Reveal answer"
    - **Ordinary injection resolves a dependency once when the singleton is constructed.**
    - **Mechanism:** prototype means a new instance per container lookup, not per method invocation; request scope requires an active web request.
    - **Failure:** mutable prototype state becomes effectively shared; request-scoped work invoked from a scheduler has no request context. Prototype destruction is not fully container-managed.
    - **Fix:** use `ObjectProvider`, a factory, or a scoped proxy when repeated contextual resolution is intentional; explicitly own cleanup for created resources.
    - **Trade-off:** deferred lookup moves some errors to runtime and introduces lifecycle indirection. Prefer stateless singleton services where possible.
    - **Follow-up:** How should async work receive request data without retaining a request-scoped bean?
    - **Takeaway:** Scope is a lookup and lifetime contract, not a concurrency guarantee.

### What is the Spring bean lifecycle?

??? question "Reveal answer"
    - **Instantiate → populate → aware callbacks → post-process → init → use → destroy.**
    - **Mechanism:** 1) instantiate (constructor/factory), 2) dependency injection, 3) `Aware` interfaces (`BeanNameAware`, `ApplicationContextAware`), 4) `BeanPostProcessor.postProcessBeforeInitialization`, 5) `@PostConstruct` → `InitializingBean.afterPropertiesSet` → custom `initMethod`, 6) `BeanPostProcessor.postProcessAfterInitialization` (**where AOP proxies are created**), 7) bean in use, 8) on shutdown `@PreDestroy` → `DisposableBean.destroy` → `destroyMethod` (singletons only).
    - **Key consequence:** the injected bean is usually the *proxy*, not your instance — proxy wrapping happens after initialization, which is why self-invocation bypasses advice.
    - **Failure:** doing work in a constructor before dependencies are set; expecting `@PreDestroy` on prototype beans (container doesn't manage their full lifecycle).
    - **Takeaway:** `BeanPostProcessor` hooks are the extension points — AOP, `@Transactional`, `@Cacheable` all plug in there.

### What is the difference between `@Component`, `@Service`, `@Repository`, and `@Bean`?

??? question "Reveal answer"
    - **First three are classpath-scan stereotypes with identical wiring semantics; `@Bean` registers instances you construct yourself.**
    - **`@Component`:** generic stereotype picked up by component scanning.
    - **`@Service`:** same mechanism — semantic marker for the service layer; may be targeted by future tooling/AOP.
    - **`@Repository`:** same mechanism **plus** persistence-exception translation (`PersistenceExceptionTranslationPostProcessor` converts vendor exceptions to Spring's `DataAccessException` hierarchy).
    - **`@Bean`:** method-level declaration inside `@Configuration` — used for third-party classes you can't annotate, conditional construction, or customizing the created instance. Default method calls go through the CGLIB configuration-class proxy so `@Bean` methods return the *same* singleton (`@Configuration(proxyBeanMethods = true)`).
    - **Failure:** calling a `@Bean` method on a lite (`@Component`) config class returns a fresh instance each call, not the container singleton.
    - **Takeaway:** stereotypes = annotation on *your* class; `@Bean` = factory method for *any* class — choose by who owns the source.

### How does Spring AOP work internally, and when are JDK dynamic proxies versus CGLIB proxies used?

??? question "Reveal answer"
    - **A `BeanPostProcessor` wraps the bean in a proxy at startup; advice runs as an interceptor chain around the proxied method.**
    - **Mechanism:** `AnnotationAwareAspectJAutoProxyCreator` matches pointcuts (`AspectJ` expressions) to beans; matching beans are replaced by a proxy whose invocation handler runs the advice chain (`@Around` → `@Before` → target → `@AfterReturning`/`@AfterThrowing`/`@After`).
    - **JDK dynamic proxy:** implements the bean's interfaces — used when the bean implements an interface *and* `proxyTargetClass=false`. Callers must depend on the interface.
    - **CGLIB:** subclasses the bean's class at runtime — used for class-only proxies (Boot 2+ default: `proxyTargetClass=true`). Cannot proxy `final` classes/methods; `this` inside the target is the raw object.
    - **Failure:** self-invocation (`this.method()`) bypasses the proxy; `final` methods can't be advised under CGLIB; aspects only apply to Spring beans, not `new`-created objects.
    - **Trade-off:** proxy AOP is runtime and cheap vs AspectJ compile/load-time weaving which covers self-invocation, `final`, and non-Spring objects but adds build/agent complexity.
    - **Takeaway:** Spring AOP = proxy + interceptor chain — every limitation (self-invocation, final, non-beans) follows from that.

### Are singleton Spring beans thread-safe?

??? question "Reveal answer"
    - **Only if they are stateless or guard their state — singleton scope means one shared instance, not safety.**
    - **Mechanism:** one instance is injected into every consumer and serves all threads concurrently; scope controls *creation/lifetime*, not access.
    - **Safe by default:** stateless services (injected collaborators, no mutable fields) — the common Spring style.
    - **Unsafe:** mutable instance fields (counters, request state, non-thread-safe helpers like `SimpleDateFormat`); a singleton holding per-request data races across requests.
    - **Fix:** keep beans stateless; use immutable config, `ThreadLocal` (carefully — leaks in pools), local variables, or synchronized/atomic fields; if per-caller state is required, use request/prototype scope with a scoped proxy.
    - **Takeaway:** singleton + mutable field = bug waiting for concurrency; statelessness is the convention for a reason.

### What happens when two Spring beans have circular dependencies?

??? question "Reveal answer"
    - **Constructor injection of a cycle fails at startup with `BeanCurrentlyInCreationException`.**
    - **Mechanism:** creating A needs B; creating B needs A already fully constructed — impossible, so startup fails fast (Boot 2.6+ also disables *setter/field* cycles by default: `spring.main.allow-circular-references=false`).
    - **Legacy behavior:** with cycles allowed, Spring exposes an early reference via the three-level singleton cache (`singletonFactories` → `earlySingletonObjects` → `singletonObjects`) so setter-injected beans can wire a partially-initialized instance — but AOP proxies complicate what the early reference actually is.
    - **Fix (real answer):** the cycle is a design smell — split the bean (extract the shared responsibility), use `@Lazy` to defer one side, inject `ObjectProvider<T>`, or decouple via events (`ApplicationEventPublisher`).
    - **Takeaway:** constructor injection turns hidden cycles into startup failures — that's a feature; fix the design, don't re-enable cycles.


## Related

- [Concepts](concepts.md)
- [Code Review](code-review.md)
- [Solutions](solutions.md)

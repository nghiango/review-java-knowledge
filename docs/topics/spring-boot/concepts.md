# Spring Boot: Core Concepts

Spring Boot transforms the Spring Framework from a configuration-heavy framework into an opinionated, cloud-native development platform.

---

## 1. Opinionated Defaults & Starters

Traditional Spring applications required extensive XML or Java config declarations for every infrastructure component (e.g. `DispatcherServlet`, Jackson ObjectMapper, DataSource pool, transaction manager).

Spring Boot replaces manual assembly with **Starters** (`spring-boot-starter-*`):
- A starter is a dependency aggregator containing curated transitives and BOM-managed versions.
- Starters contain no Java code; they package dependency sets that trigger auto-configuration conditions.

```mermaid
graph TD
    App[Application Build pom.xml / build.gradle] --> StarterWeb[spring-boot-starter-web]
    StarterWeb --> WebMVC[spring-webmvc]
    StarterWeb --> Tomcat[spring-boot-starter-tomcat]
    StarterWeb --> Jackson[jackson-databind]
    StarterWeb --> BootAuto[spring-boot-autoconfigure]
    BootAuto --> ServletAuto[ServletWebServerFactoryAutoConfiguration]
    BootAuto --> MvcAuto[WebMvcAutoConfiguration]
    BootAuto --> JacksonAuto[JacksonAutoConfiguration]
```

---

## 2. Auto-Configuration Engine

Auto-configuration inspects the classpath, existing bean definitions, and environment properties at startup to automatically register sensible bean defaults.

### Auto-Configuration Discovery
In Spring Boot 3.x, auto-configuration classes are registered in:
`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`

Each auto-configuration class is annotated with `@AutoConfiguration` and guarded by conditional annotations.

### Conditional Annotations

| Annotation | Evaluation Trigger |
|---|---|
| `@ConditionalOnClass(Target.class)` | Matches if the specified class is present on the runtime classpath |
| `@ConditionalOnMissingBean(Target.class)` | Matches only if no user-defined bean of that type exists in the `ApplicationContext` |
| `@ConditionalOnProperty(prefix, name, havingValue)` | Matches based on external configuration properties |
| `@ConditionalOnWebApplication(type)` | Matches if running in a Servlet or Reactive web environment |
| `@ConditionalOnResource(resources)` | Matches if a specific resource (e.g. `schema.sql`) is present |

```mermaid
flowchart TD
    Start[Evaluate @AutoConfiguration] --> CheckClass{Class on Classpath?}
    CheckClass -- No --> Skip[Skip AutoConfiguration]
    CheckClass -- Yes --> CheckProp{Property Enabled?}
    CheckProp -- No --> Skip
    CheckProp -- Yes --> CheckBean{User Bean Exists?}
    CheckBean -- Yes --> BackOff[Back Off User Bean Takes Precedence]
    CheckBean -- No --> Register[Register Auto-Configured Default Bean]
```

---

## 3. Externalized Configuration & Precedence

Spring Boot provides a sophisticated 17-level property resolution hierarchy. Values higher in the hierarchy override lower ones:

1. Devtools global settings (`~/.config/spring-boot`)
2. `@TestPropertySource` on test classes
3. `@SpringBootTest(properties = "...")`
4. **Command-line arguments** (`--server.port=9090`)
5. `SPRING_APPLICATION_JSON` properties
6. `ServletConfig` init parameters
7. `ServletContext` init parameters
8. JNDI attributes (`java:comp/env`)
9. **Java System properties** (`-Dserver.port=9090`)
10. **OS Environment variables** (`SERVER_PORT=9090` via relaxed binding)
11. `RandomValuePropertySource` (`random.*`)
12. **Profile-specific application properties outside packaged jar** (`config/application-{profile}.yml`)
13. **Profile-specific application properties inside packaged jar** (`application-{profile}.yml`)
14. **Application properties outside packaged jar** (`config/application.yml`)
15. **Application properties inside packaged jar** (`application.yml`)
16. `@PropertySource` annotations on `@Configuration` classes
17. Default properties (`SpringApplication.setDefaultProperties`)

---

## 4. Type-Safe Configuration Properties

Direct `@Value` injection scatters property keys across classes, lacks type hierarchy, and misses startup validation. Spring Boot provides `@ConfigurationProperties`:

- **Immutable Records**: Mapped via constructor binding.
- **Validation**: Enforced at startup using `@Validated` and Jakarta Bean Validation (`@NotNull`, `@Min`, `@NotBlank`).
- **Relaxed Binding**: Automatically bridges kebab-case (`app.billing.tax-percent`), camelCase (`taxPercent`), and uppercase environment variables (`APP_BILLING_TAXPERCENT`).

---

## 5. Actuator & Production Telemetry

Spring Boot Actuator exposes production-ready endpoints for health, metrics, tracing, and diagnostics:

- **Health Groups**: Isolate Kubernetes `liveness` (`ping`, `diskSpace`) and `readiness` (`db`, `redis`, downstream queues) probes.
- **Security Audit**: Never expose sensitive diagnostic endpoints (`/actuator/env`, `/actuator/heapdump`, `/actuator/shutdown`) over public unauthenticated HTTP.
- **Port Isolation**: Bind `management.server.port` to an internal private network interface.

---

## 6. Embedded Runtimes & Graceful Shutdown

Spring Boot packages embedded web servers (Tomcat, Jetty, Undertow) directly within the executable JAR:

- **Immediate vs Graceful Shutdown**:
  - `server.shutdown: immediate` terminates connections immediately upon receiving `SIGTERM`, resulting in upstream 502 Bad Gateway errors.
  - `server.shutdown: graceful` stops accepting new requests and allows active in-flight requests to complete within `spring.lifecycle.timeout-per-shutdown-phase`.
- **Virtual Threads**: Setting `spring.threads.virtual.enabled=true` switches Tomcat request workers and Spring `@Async` executors to Java 21 Virtual Threads (`Executors.newVirtualThreadPerTaskExecutor()`).


## Internals

Understanding the internal mechanisms of `SpringApplication`, auto-configuration filtering, conditional evaluation, and the `Binder` subsystem.

---

### 1. `SpringApplication.run()` Execution Flow

When `SpringApplication.run(Application.class, args)` is invoked, it coordinates the following sequence:

```mermaid
sequenceDiagram
    autonumber
    participant Main as Application.main()
    participant App as SpringApplication
    participant Listeners as SpringApplicationRunListeners
    participant Env as ConfigurableEnvironment
    participant Ctx as ConfigurableApplicationContext
    participant BF as DefaultListableBeanFactory

    Main->>App: run(args)
    App->>App: createBootstrapContext()
    App->>Listeners: starting(bootstrapContext)
    App->>App: prepareEnvironment(listeners, args)
    App->>Listeners: environmentPrepared(env)
    App->>App: printBanner(env)
    App->>App: createApplicationContext()
    App->>App: prepareContext(ctx, env, listeners)
    App->>Listeners: contextPrepared(ctx)
    App->>Listeners: contextLoaded(ctx)
    App->>Ctx: refresh()
    Note over Ctx,BF: Standard Spring Lifecycle + AutoConfigurationImportSelector
    App->>Listeners: started(ctx)
    App->>App: callRunners(ctx, args)
    App->>Listeners: ready(ctx)
    App-->>Main: return ApplicationContext
```

#### Key Phases:
1. **Bootstrap Context**: Initializes `DefaultBootstrapContext` to manage early startup singletons.
2. **Environment Preparation**: Loads `PropertySourceLoader` instances (YAML, properties) and activates profiles.
3. **ApplicationContext Creation**: Chooses between `AnnotationConfigServletWebServerApplicationContext` (Servlet), `AnnotationConfigReactiveWebServerApplicationContext` (Reactive), or `AnnotationConfigApplicationContext` (Non-web).
4. **Context Refresh**: Invokes standard Spring bean factory post-processors and triggers auto-configuration.
5. **Runners Execution**: Executes `ApplicationRunner` and `CommandLineRunner` beans before firing `ApplicationReadyEvent`.

---

### 2. AutoConfigurationImportSelector & Filtering

Auto-configuration is orchestrated via `AutoConfigurationImportSelector`, which implements `DeferredImportSelector`:

```mermaid
flowchart TD
    Imports[Read AutoConfiguration.imports] --> ExcludeFilter[Apply spring.autoconfigure.exclude]
    ExcludeFilter --> AutoConfigGroup[DeferredImportSelector.Group]
    AutoConfigGroup --> ConditionFilter[FilteringSpringBootCondition]
    ConditionFilter --> OnClassFilter[OnClassCondition Check Classpath]
    ConditionFilter --> OnWebFilter[OnWebApplicationCondition]
    OnClassFilter --> AutoConfigSort[AutoConfigurationSorter: @AutoConfigureBefore / After]
    AutoConfigSort --> BeanDefReg[Register Matching Configurations into BeanFactory]
```

#### Two-Phase Condition Evaluation:
1. **Class-Level Filtering**: Before class loading or parsing, `OnClassCondition` inspects bytecode with ASM (`MetadataReader`) to discard entire auto-configurations without loading unresolvable classes.
2. **Bean-Level Condition Evaluation**: During bean definition registration, `ConditionEvaluator` assesses `@ConditionalOnMissingBean` and `@ConditionalOnProperty`.

---

### 3. The `Binder` Subsystem

`@ConfigurationProperties` is powered by the Spring Boot `Binder` API (`org.springframework.boot.context.properties.bind.Binder`):

```mermaid
flowchart LR
    Sources[ConfigurationPropertySources: YAML, Env, System] --> Norm[Property Key Normalizer kebab-case]
    Norm --> BindTarget[Bindable Target Type record or POJO]
    BindTarget --> Conversion[ConversionService / Custom Converters]
    Conversion --> Valid[Validator: Bean Validation @Validated]
    Valid --> Instantiated[Bound Immutable Property Object]
```

- **Relaxed Binding**: Normalizes property keys into uniform lowercase alphanumeric tokens so `app.billing-rate`, `app.billingRate`, `app.billing_rate`, and `APP_BILLINGRATE` map to the identical property target.
- **Constructor Binding**: Inspects the canonical constructor of records or classes annotated with `@ConstructorBinding` to instantiate immutable property objects directly.

---

### 4. Graceful Shutdown & Lifecycle Management

When a container orchestrator (e.g. Kubernetes) issues a `SIGTERM`:

1. `GracefulShutdown` phase on the embedded web server (e.g. `TomcatWebServer`) stops accepting new TCP connections.
2. The server allows currently active HTTP requests to complete within `spring.lifecycle.timeout-per-shutdown-phase` (default 30 seconds).
3. The `ApplicationContext` closes, triggering `SmartLifecycle.stop()` on asynchronous task executors and message listeners.
4. Database connection pools (HikariCP) and cache connections (Redis) close after worker threads complete their in-flight tasks.

# Spring Boot: Core Concepts

Spring Boot transforms the Spring Framework from a configuration-heavy framework into an opinionated, cloud-native development platform.

---

## Application entry point and package scanning

This page targets **Java 21 and Spring Boot 3.5.x**.

`@SpringBootApplication` combines three responsibilities:

| Annotation | Meaning | Example outcome |
|---|---|---|
| `@SpringBootConfiguration` | Specialized `@Configuration`: identifies the primary Boot configuration | Application configuration can declare `@Bean` factories |
| `@EnableAutoConfiguration` | Imports eligible Boot defaults | A web starter can lead to an embedded servlet server |
| `@ComponentScan` | Finds application components under the annotated class's package | An application in `lab.orders` finds services in `lab.orders.checkout`, not sibling `lab.billing` |

**Memory cue: configure + discover defaults + scan your code.** Put the application class in a
root application package, not Java's unnamed/default package. A missing service outside that tree
usually needs a deliberate package arrangement or explicit import — not another unrelated starter.
Entity scanning and Spring Data repository scanning have their own rules; changing component-scan
packages alone does not necessarily change them.

`SpringApplication.run(...)` prepares the environment, creates and refreshes the context, runs
startup runners, then returns the context. It is not just a shortcut for constructing the main class.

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

### Chart 1: library author — how to define a starter

Imagine publishing a payment-client library so applications do not each have to wire it manually.
These are **development and packaging steps**, not bean creation at startup:

```mermaid
flowchart TD
    Client["A1. Provide ExternalPaymentClient"] --> Settings["A2. Define PaymentClientProperties"]
    Settings --> Config["A3. Write PaymentClientAutoConfiguration: factory, registration, conditions"]
    Config --> Package["A4. Add imports resource and package the starter"]
    Package --> Published["Output: reusable artifacts for the application developer"]
```

Follow the matching example steps immediately below:
[A1 Client](#a1-provide-the-client) → [A2 Settings](#a2-define-the-settings) →
[A3 Factory](#a3-write-the-default-factory) → [A4 Packaging](#a4-package-the-starter).

### Example A: create a payment starter — library author's work

**Goal:** publish a reusable default wiring recipe. These steps match Chart 1's A1–A4;
no consuming application is started yet.

Typical packaging separates responsibilities:

| Artifact | Contains | Memory cue |
|---|---|---|
| Payment client library | The client implementation/API | **Capability** |
| Autoconfigure JAR | `@AutoConfiguration`, `@Bean` factories, conditions, and imports resource | **Wiring recipe** |
| Starter | Dependencies bringing the library and autoconfiguration together | **Convenient bundle** |

The imports resource lives at
`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` inside the
published autoconfigure JAR. Each entry is a fully qualified configuration class name.
The autoconfigure and starter artifacts can be combined for a small library; the separation above
makes it easier to use the configuration without adopting the entire dependency bundle.

**Not enough:** adding `@AutoConfiguration` to a class does not by itself make a library discoverable.
Publish the imports resource too. Do not require applications to component-scan your library packages.

#### A1 Provide the client

```java
--8<-- "modules/05-spring-boot/src/main/java/lab/springboot/autoconfigoverride/ExternalPaymentClient.java:3:17"
```

This class stores an endpoint and observability flags; it does not perform a real payment call in
this lab. It has no Spring stereotype. Without registration, it is just a class — Spring does not
instantiate every class found in dependency JARs.

#### A2 Define the settings

```java
--8<-- "modules/05-spring-boot/src/main/java/lab/springboot/autoconfigoverride/PaymentClientProperties.java:5:14"
```

`@ConfigurationProperties` describes binding from `payment.client.*`. The compact constructor
supplies an endpoint fallback; primitive booleans default to false when not provided. Registration
happens in the next step, through `@EnableConfigurationProperties`.

#### A3 Write the default factory

```java
--8<-- "modules/05-spring-boot/src/main/java/lab/springboot/autoconfigoverride/PaymentClientAutoConfiguration.java:8:18"
```

Read it as a sentence: **register payment settings; if the application has no client bean, create
one from those settings**. The factory-method parameter is itself injected by Spring. The method
name supplies the default bean name `externalPaymentClient`; the return type supplies the missing-bean
check's inferred type.

#### A4 Package the starter

In a published autoconfigure artifact, create the resource at:

```text
src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

Its contents for these classes would be this single line:

```text
lab.springboot.autoconfigoverride.PaymentClientAutoConfiguration
```

The starter's dependency metadata then brings in both this artifact and the client library. The
application adds that starter dependency; it does not need to scan the library package.

**Repository boundary:** this module currently demonstrates the configuration through explicit
`ApplicationContextRunner` imports in its tests; it does not contain this imports resource or publish
a separate payment starter. The resource above is the concrete packaging step needed to turn these
classes into discoverable library auto-configuration, not a claim that the artifact already exists.

**End of library-author work:** publish the client/autoconfigure artifacts and starter dependency
bundle. The application developer uses those artifacts; they do not repeat Steps 1–4.

### Chart 2: application developer — use the starter and follow injection

**Starting point:** Example A's starter has been packaged and published. B1–B3 show consuming it;
B4 is the optional customization branch.

```mermaid
flowchart TD
    Dependency["B1. Add published starter dependency"] --> YAML["B2. Supply payment.client settings"]
    YAML --> Service["B3. Declare PaymentProcessingService constructor dependency and start application"]
    Service --> Discover["Boot discovers the imported auto-configuration"]
    Discover --> Conditions{"Configuration conditions match?"}
    Conditions -->|No| Skip["Skip default; dependency fails if no other client exists"]
    Conditions -->|Yes| Custom{"B4. Optional custom client registered?"}
    Custom -->|Yes| User["Default backs off; select custom definition"]
    Custom -->|No| Default["Register default client definition"]
    User --> Resolve["B3 runtime: BeanFactory obtains or creates the selected client"]
    Default --> Resolve
    Resolve --> Inject["B3 runtime: inject client into service constructor"]
    Inject --> Ready["Service ready to use the client"]
```

Follow the matching example steps immediately below:
[B1 Dependency](#b1-add-the-dependency) → [B2 Settings](#b2-configure-the-client) →
[B3 Constructor and runtime flow](#b3-declare-the-dependency-and-follow-injection) →
[B4 Optional override](#b4-optionally-override-the-client).

### Example B: use the payment starter — application developer's work

The library author supplies the recipe; the application supplies settings and dependencies.
The numbered runtime trace in B3 expands the discovery/creation/injection nodes in Chart 2.
These charts omit filtering/sorting internals, covered later. A lazy/prototype scope can change
creation timing; this walkthrough assumes ordinary non-lazy singleton beans.

#### B1 Add the dependency

Add the library author's starter artifact to the application's Gradle/Maven dependencies. Its
transitive dependencies bring in the client class, configuration class, and imports resource.
This lab does not publish coordinates for a payment starter, so no installable dependency is implied.

#### B2 Configure the client

Put non-secret settings in the consuming application's `application.yml`:

```yaml
payment:
  client:
    base-url: https://payments.example.invalid
    enable-metrics: true
    enable-tracing: true
```

The URL is an illustrative placeholder, not a live payment endpoint.

#### B3 Declare the dependency and follow injection

The managed application service only declares what it needs:

```java
--8<-- "modules/05-spring-boot/src/main/java/lab/springboot/autoconfigoverride/PaymentProcessingService.java:5:16"
```

Ensure this service is in the application's component-scan scope or explicitly imported. At startup:

1. Boot discovers `PaymentClientAutoConfiguration` from the imports resource.
2. It registers/binds `PaymentClientProperties`; the settings above produce the placeholder URL
   and two `true` flags.
3. No custom client exists, so the default client definition is registered.
4. The bean factory calls the client factory with the bound properties when the client is needed.
5. To construct `PaymentProcessingService`, it supplies that managed client to the constructor.
6. `isObservabilityEnabled()` returns **true** because both flags are true.

There is no call to `new ExternalPaymentClient(...)` in the consuming service and no need for
`@Autowired` on its sole constructor. The **factory creates** the client; **constructor injection
connects** it to the service.

#### B4 Optionally override the client

The existing test includes this user configuration:

```java
--8<-- "modules/05-spring-boot/src/test/java/lab/springboot/autoconfigoverride/PaymentClientAutoConfigurationTest.java:46:52"
```

If the consuming application registers an equivalent configuration, its `customPaymentClient` bean
makes the auto-configured factory back off. The same service constructor now receives the custom
client, even though its bean name differs: the condition checks the **type**, not only the name.
The custom factory supplies its own endpoint/flags, so it does not automatically use the YAML settings.

| Application supplies | Client injected into the service | Observability result |
|---|---|---|
| Settings above; no custom client | Default factory's client using those settings | `true` |
| Neither settings nor custom client | Default endpoint from the properties constructor; flags false | `false` |
| Registered custom configuration above | User-created client; default factory backs off | `true` |
| No discovered/imported auto-configuration and no custom client | No candidate; required constructor injection fails | Service cannot be created |

The existing tests exercise default creation and user override with explicit auto-configuration
registration. They do not verify starter packaging/discovery or the complete YAML-to-service flow.

### Remember the roles: configuration, factory, gate

Think of a payment-client auto-configuration as a recipe:

```java
--8<-- "modules/05-spring-boot/src/main/java/lab/springboot/autoconfigoverride/PaymentClientAutoConfiguration.java:8:18"
```

Read this example from the outside inward:

| Annotation | Plain-English meaning in this example | Memory cue |
|---|---|---|
| `@AutoConfiguration` | This class supplies Boot defaults; Boot must discover it through `AutoConfiguration.imports` | **Recipe** |
| `@EnableConfigurationProperties(PaymentClientProperties.class)` | Register and bind the typed settings object supplied to the factory method | **Register settings** |
| `@Bean` | Spring calls this factory method to create a managed `ExternalPaymentClient` | **Make an object** |
| `@ConditionalOnMissingBean` | Only register this factory's bean definition if a matching client bean is absent; here the type is inferred from the method return type | **Default unless replaced** |

**Outcome:** without a custom client, Boot supplies the default. If the application declares its own
`ExternalPaymentClient` bean, this default backs off. This is conditional registration, not two beans
fighting to overwrite the same name. Bean conditions see definitions processed so far, which is why
these defaults belong in properly ordered auto-configuration rather than arbitrary scanned classes.

### Conditional Annotations

| Annotation | Evaluation Trigger |
|---|---|
| `@ConditionalOnClass(Target.class)` | Matches if the specified class is present on the runtime classpath |
| `@ConditionalOnMissingBean(Target.class)` | Matches only if no user-defined bean of that type exists in the `ApplicationContext` |
| `@ConditionalOnProperty(prefix, name, havingValue)` | Matches based on external configuration properties |
| `@ConditionalOnWebApplication(type)` | Matches if running in a Servlet or Reactive web environment |
| `@ConditionalOnResource(resources)` | Matches if a specific resource (e.g. `schema.sql`) is present |

### Example: three gates around one cache bean

```java
--8<-- "modules/05-spring-boot/src/examples/java/lab/springboot/questions/Q04ConditionalAnnotationsExample.java:11:27"
```

The conditions combine with **AND** — every gate must pass:

| Situation | Register this cache client? | Why? |
|---|---|---|
| Redis class present, property absent, no custom client | Yes | This example explicitly sets `matchIfMissing = true` |
| Redis class present, `app.cache.enabled=true`, no custom client | Yes | All three conditions match |
| `app.cache.enabled=false` | No | Property gate fails |
| Redis class absent | No | Classpath gate fails |
| Application already supplies a `RedisCacheClient` bean | No | Missing-bean gate fails |

**Defaults worth remembering:** `matchIfMissing` is normally `false`. Without `havingValue`, a
property condition normally matches a present value other than `false`; use `havingValue = "true"`
when you mean an explicit boolean opt-in. A classpath condition does not test whether Redis is
reachable — library presence is not downstream health.

The snippet is configuration metadata: Spring evaluates it when processing the configuration.
Calling `new CacheAutoConfiguration().redisCacheClient()` directly, as the source's standalone
`main` does, bypasses all these conditions and always executes the Java method.

**The other two gates:** `@ConditionalOnWebApplication(type = SERVLET)` selects servlet-only
configuration, not a particular URL; `REACTIVE` selects a reactive web application.
`@ConditionalOnResource(resources = "classpath:schema.sql")` checks whether that resource exists —
it does not execute the SQL. Resource and web conditions are registration checks, not runtime
checks performed on every request.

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

For common Boot 3.5 deployment sources, **later overrides earlier**:

Defaults → `@PropertySource` → config data (`application.properties`/YAML and imports)
→ OS environment → JVM system properties → command-line arguments.

This is a practical subset, not an exhaustive list: random values, JNDI, servlet parameters,
`SPRING_APPLICATION_JSON`, test property sources, and Devtools also have defined positions.
Test overrides include `@SpringBootTest(properties=...)`, `@DynamicPropertySource`, and
`@TestPropertySource`; consult the version-specific ordering when mixing them.
`@PropertySource` is added during refresh, too late for some early Boot settings such as logging.

### Example: which server port wins?

Assume packaged `application.properties` sets `server.port=8080`:

```bash
SERVER_PORT=8081 java -Dserver.port=8082 -jar app.jar --server.port=8083
```

The result is **8083**. Remove the command-line argument and it becomes **8082**; remove the
system property too and it becomes **8081**. Diagnose the *winning source*, not just the file
someone edited. Do not print secrets while inspecting the environment.

### Profiles: select configurations, not secret storage

- `spring.profiles.active=prod` activates `prod`; `application-prod.yml` contributes values over
  the corresponding base application file. External configuration normally overrides packaged
  equivalents. Location groups and imports also affect ordering.
- `@Profile("prod")` controls whether a configuration/component is registered. It does not load
  a secret manager or make a bean secure.
- Profile groups let one name activate several profiles: `spring.profiles.group.production`
  can list `proddb` and `prodmetrics`. Define activation/group settings in non-profile-specific
  configuration, not inside the profile document they would activate.
- Example: activating `prod` can select a real notification adapter while `local` selects a
  development adapter. Ensure overlapping profiles do not accidentally register both candidates.

### Example: one production profile activates a group

Put the group definition in the base `application.yml`, **not** in `application-production.yml`:

```yaml
spring:
  profiles:
    group:
      production:
        - proddb
        - prodmetrics
```

Activate the group name at deployment:

```bash
java -jar app.jar --spring.profiles.active=production
```

The effective active profiles include **`production`, `proddb`, and `prodmetrics`**:

| Profile | Example configuration / bean selected |
|---|---|
| `production` | `application-production.yml`: shared production settings |
| `proddb` | `application-proddb.yml`: production datasource settings; `@Profile("proddb")` beans become eligible |
| `prodmetrics` | `application-prodmetrics.yml`: production metrics/export settings; `@Profile("prodmetrics")` beans become eligible |

**Memory cue:** a group is a shortcut for activating related profiles, not a new scope or an
inheritance mechanism. All three profiles are active; the group name does not disappear after
expansion. Group membership does not instantiate a database or metrics exporter by itself — their
normal dependencies, configuration, and conditions must still be satisfied.

Avoid assigning the same property in several group members unless you deliberately understand the
config-data override order. Prefer each profile to own a distinct concern, and obtain database
credentials from external secret configuration rather than committing them in a profile file.

### Config imports and secrets

`spring.config.import=optional:file:./local.properties` imports an additional local file; missing
is tolerated because of `optional:`. Use that prefix only when absence is genuinely acceptable.
A required import should fail startup if missing.

`spring.config.import=configtree:/run/secrets/` treats files in that directory as property values
(for example, a file named `spring.datasource.password`). Mount secrets through the deployment
platform; do not commit them into `application-prod.yml`. Imports participate in config-data
precedence, and imported values take precedence over the document that imports them.

#### Example 1: optional settings on your laptop

Imagine the application is launched from a directory containing the JAR and an optional local file.
In packaged `application.yml`, declare:

```yaml
spring:
  config:
    import: optional:file:./local.properties

app:
  billing:
    tax-percent: 5.0
```

Your **untracked** `local.properties` can contain a non-secret developer override:

```properties
app.billing.tax-percent=8.5
```

| Situation | Result |
|---|---|
| Local file exists with this value | `app.billing.tax-percent` becomes `8.5` unless a higher-priority source overrides it |
| Local file is absent | Startup continues; the value stays `5.0` unless overridden elsewhere |
| Remove `optional:` and the file is absent | Startup fails because a required import is missing |

`file:./local.properties` is relative to the process's **working directory**, not necessarily the
JAR's directory. Running the same JAR from another directory can therefore find a different file.
`optional:` tolerates absence; it does not mean all malformed content or binding errors are ignored.

#### Example 2: production database password mounted as a file

The repository contains the import declaration and non-secret datasource settings, but **no real
password**. In `application-production.yml`, declare:

```yaml
spring:
  config:
    import: configtree:/run/secrets/
```

At deployment, the platform mounts this directory **inside the application container**:

```text
/run/secrets/
├── spring.datasource.username
└── spring.datasource.password
```

Each file contains only its property value — not a `key=value` line. For example,
`spring.datasource.username` contains the application's database username; the password file
contains the secret supplied by the deployment platform. No password is shown or stored in this example.

The flow is:

1. Start the application with the `production` profile active.
2. Boot reads `application-production.yml` and follows the config-tree import.
3. The filenames become property keys; file contents become their values.
4. Datasource auto-configuration consumes those properties along with the configured JDBC URL.
5. The application opens connections without needing the password embedded in its JAR or Git history.

**Important boundaries:**

- `configtree:` reads mounted files; it does not contact a secret manager or create the mount.
  Kubernetes/Docker/the deployment platform must supply it with suitable permissions.
- Without `optional:`, a missing import directory fails startup. An existing but empty directory
  does **not** prove every required key exists; validate required settings and test startup failures.
- Imported values override their importing document, but higher-priority sources such as environment
  variables or command-line properties can still override them.
- Changing the file does not automatically rebind an existing datasource or refresh its connections.
  Define a supported rotation/restart process instead of assuming live secret reload.
- Keep local override files out of version control and never log bound credentials. Base64-encoded
  secret storage alone is not encryption or access control.

**Memory cue:** `file:` loads a configuration document; `configtree:` turns **filenames into keys**
and **file contents into values**. `optional:` controls whether a missing location is acceptable.

**Trade-off:** profiles are useful for environment roles, but many profile combinations become hard
to reason about. Prefer typed properties for adjustable values and avoid putting secrets on the
command line where process inspection can reveal them.

---

## 4. Type-Safe Configuration Properties

Direct `@Value` injection scatters property keys across classes, lacks type hierarchy, and misses startup validation. Spring Boot provides `@ConfigurationProperties`:

- **Immutable Records**: Mapped via constructor binding.
- **Validation**: Enforced at startup using `@Validated` and Jakarta Bean Validation (`@NotNull`, `@Min`, `@NotBlank`).
- **Relaxed Binding**: Automatically bridges kebab-case (`app.billing.tax-percent`), camelCase (`taxPercent`), and uppercase environment variables (`APP_BILLING_TAXPERCENT`).

### Example: bind a billing form, then validate it

```java
--8<-- "modules/05-spring-boot/src/main/java/lab/springboot/propsbinding/BillingProperties.java:12:18"
```

| Annotation | What to remember | Concrete outcome |
|---|---|---|
| `@ConfigurationProperties(prefix = "app.billing")` | **Bind a group**, not one scattered string | `app.billing.tax-percent` binds to `taxPercent` |
| `@Validated` | **Check the bound settings** with Bean Validation | Invalid registered settings fail startup rather than a later request |
| `@NotNull` | Value must exist | Missing `rate` fails validation |
| `@Positive` | Numeric value must be greater than zero | `rate=0` fails validation |
| `@NotBlank` | String must contain non-whitespace text | Blank currency fails validation |
| `@Pattern` | String must match a regular expression | `USD` matches; `usd` does not |
| `@DecimalMin` / `@DecimalMax` | Inclusive numeric bounds by default | Tax percent `0` and `100` pass; `101` fails |

Register this record through `@ConfigurationPropertiesScan` on application configuration or
`@EnableConfigurationProperties(BillingProperties.class)`. The annotation on the record alone
is not registration. A Bean Validation implementation must also be on the classpath.

The earlier connection-pool example uses another common constraint:

```java
--8<-- "modules/05-spring-boot/src/examples/java/lab/springboot/questions/Q05ConfigurationPropertiesBindingExample.java:10:20"
```

Here `@Min(1)` rejects a bound `maxConnections=0`. The compact constructor supplies a 30-second
fallback when `connectionTimeoutMs <= 0`; that fallback is ordinary Java code, not a validation
annotation. Calling the constructor directly does **not** automatically run Bean Validation.

**Mnemonic:** **register → bind → validate → inject**. `@Value` injects a single expression/property;
`@ConfigurationProperties` models a coherent configuration group. Numeric constraints such as
`@Min` generally allow `null`, so use `@NotNull` as well for required boxed values.

---

## 5. Actuator & Production Telemetry

Spring Boot Actuator exposes production-ready endpoints for health, metrics, tracing, and diagnostics:

### Three separate gates: available, exposed, authorized

An endpoint needs permitted access, exposure over the chosen transport, and appropriate security.
`management.endpoints.web.exposure.include` changes HTTP exposure — it does **not** grant authorization.
By default, only health is exposed over HTTP. Deliberately restrict sensitive endpoints such as
`env`, `configprops`, `heapdump`, and `shutdown`; sanitization is not a substitute for authorization.

| Endpoint | Question it answers | Operational caution |
|---|---|---|
| `health` | Can this instance serve its role? | Restrict detailed component information |
| `info` | What build/application metadata is published? | Needs configured information contributors |
| `metrics` | What measurements exist? | Inspect one metric and its tags; avoid high-cardinality tags |
| `conditions` | Why did a configuration match or back off? | Internal diagnostic data, not a public endpoint |
| `env` / `configprops` | Where did settings come from / what was bound? | Keep protected even when values are sanitized |

`management.server.port` selects a separate port. `management.server.address` can select its bind
address when using that separate port; firewall/network policy and authentication still matter.
A different port alone does not create a private endpoint.

### Liveness vs readiness

| Probe | Question | Default group membership |
|---|---|---|
| Liveness | Should the platform restart this process? | `livenessState` |
| Readiness | Should this instance receive new traffic? | `readinessState` |

Boot enables probe support in Kubernetes; elsewhere enable it with
`management.endpoint.health.probes.enabled=true`. Probe paths are `/actuator/health/liveness`
and `/actuator/health/readiness`. DB/Redis are **not included by default** in these groups.

**Failure example:** putting a shared database check in liveness causes every replica to restart
when the database fails — restarting the application cannot fix the database. Keep shared dependencies
out of liveness. Add dependency checks to readiness only if refusing traffic is better than serving
degraded responses; otherwise one shared outage can remove every replica from service.

A management-port probe can pass while the main HTTP connector is broken. Consider
`management.endpoint.health.probes.add-additional-paths=true` to expose `/livez` and `/readyz` on
the main server port, with an intentional security policy.

---

## 6. Embedded Runtimes & Graceful Shutdown

Spring Boot packages embedded web servers (Tomcat, Jetty, Undertow) directly within the executable JAR:

- **Graceful is the default in Boot 3.5.** `server.shutdown=graceful` allows in-flight requests
  to finish within the lifecycle phase timeout; `server.shutdown=immediate` opts out. Interrupted
  requests can surface as client failures or gateway errors, depending on the deployment.
- **The timeout is per shutdown phase**, not one global deadline. Coordinate
  `spring.lifecycle.timeout-per-shutdown-phase` with Kubernetes termination grace time, routing
  propagation, and any pre-stop work. Server-specific behavior differs: Undertow can reject new
  requests with 503 while other servers stop accepting them at the network layer.
- **Background tasks are separate:** configure executor shutdown/await-termination behavior,
  cancellation, and task deadlines explicitly. Graceful HTTP shutdown does not automatically make
  detached `@Async` jobs durable. Persist important work and make retries idempotent.
- **Virtual Threads**: `spring.threads.virtual.enabled=true` enables virtual threads for supported
  Boot-auto-configured infrastructure on Java 21+, including Tomcat request handling and the
  auto-configured application task executor. It does not replace an explicitly supplied executor.
  `@Async` still requires async support to be enabled. Check Java 21 pinning and downstream limits.

## 7. Diagnosing startup and choosing startup hooks

### Why was a bean not created?

```bash
java -jar app.jar --debug
```

Inspect the **condition evaluation report**: positive matches explain included defaults; negative
matches explain failed gates. `--debug` enables selected diagnostic logging, not DEBUG for every
logger. The protected `/actuator/conditions` endpoint provides the report for a running application.

Example investigation: missing cache client → check the classpath condition → check the effective
`app.cache.enabled` value → check whether a custom client made the default back off. Do not add
`@Primary` to solve a condition that never registered the desired bean.

### Custom bean vs excluding auto-configuration

Supplying an application bean lets a matching `@ConditionalOnMissingBean` default back off.
Excluding an auto-configuration (through `@SpringBootApplication(exclude=...)` or
`spring.autoconfigure.exclude`) disables that entire recipe. Prefer a custom bean for one
replacement; use exclusion when you deliberately own the whole subsystem. Exclusion can remove
supporting beans as well as the one you wanted to replace.

**Example: a second database.** Declaring your own `DataSource` beans makes Boot's datasource
auto-configuration back off, so you then own the pools, the transaction managers, and (with JPA) the
entity manager factories. Mark one of each `@Primary`. See
[Spring Transactions: multiple data sources](../spring-transactions/concepts.md#9-multiple-data-sources)
for the tested setup and its transaction pitfalls.

### Startup time vs readiness

| Hook / tool | When or why to use it | Trap |
|---|---|---|
| `ApplicationRunner` | Work after refresh, before readiness; parsed `ApplicationArguments` | Long/unbounded work delays readiness |
| `CommandLineRunner` | Same lifecycle point; raw argument array | Not a background scheduler |
| Application events | Observe a specific lifecycle transition | Very early events need listeners registered before refresh, not only discovered beans |
| `BufferingApplicationStartup` | Record startup steps through `SpringApplication.setApplicationStartup(...)` | Must be configured before running the application |
| `/actuator/startup` | Inspect recorded startup steps when buffering is configured and endpoint exposed | Not a general request profiler |

`ApplicationReadyEvent` follows successful runners. The web server can already have bound its port
before runners finish; an open port is not equivalent to business readiness. Use probe state.
`spring.main.lazy-initialization=true` can shorten startup but defers failures and first-use cost.
Measure recorded startup steps before enabling it as a blanket optimization.

## 8. Local infrastructure: Testcontainers vs Docker Compose

Both integrations supply **connection-details beans**, not simply edits to property files. Supported
auto-configurations prefer those connection details over ordinary connection properties.

| Choice | Who defines the service? | Good fit | Requirements |
|---|---|---|---|
| Testcontainers + `@ServiceConnection` | Test/container configuration defines the container | Isolated, repeatable integration tests | Docker, Testcontainers, Boot's `spring-boot-testcontainers` support |
| Boot Docker Compose support | Compose file defines the services | Shared local development stack | Docker Compose and `spring-boot-docker-compose` development support |

**Testcontainers example flow:** declare a PostgreSQL container field in a test, annotate it with
JUnit Testcontainers' `@Container` and Boot's `@ServiceConnection`, and enable `@Testcontainers`.
The JUnit extension starts the container; Boot creates JDBC connection details using its mapped port
and credentials; datasource auto-configuration consumes them. No hard-coded localhost port or manual
`@DynamicPropertySource` URL mapping is needed for supported connection types. `@ServiceConnection`
alone is not a universal container lifecycle manager; lifecycle depends on how the container is registered.

**Compose example flow:** Boot discovers a supported Compose file such as `compose.yaml`, starts
services when needed, recognizes a supported PostgreSQL/Redis image, and creates connection details
using mapped ports. Already-running services are reused and are not stopped as though Boot started
them. `spring.docker.compose.lifecycle-management` controls lifecycle behavior; custom images may
need service-connection labels. The file's presence alone does nothing without the integration module.

**Trade-off:** Testcontainers favors test isolation; Compose favors a convenient local environment.
Neither replaces production service discovery, secret management, or schema migration. This repository
keeps Docker-dependent tests in `integrationTest`, not the fast unit-test source set.

## 9. Optional: Spring Modulith

Spring Modulith helps enforce and document logical modules inside one Boot application: module
boundary verification, module-focused tests, and event-based collaboration. It is not required for
Boot DI or auto-configuration, and it does not automatically split a monolith into deployable services.
Use it when a modular monolith needs enforceable boundaries; avoid adding it just to organize packages.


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

#### Example: ordering auto-configuration recipes

```java
--8<-- "modules/05-spring-boot/src/examples/java/lab/springboot/questions/Q10AutoConfigurationOrderingExample.java:11:21"
```

- `@AutoConfigureAfter(SecurityAutoConfiguration.class)` means **process this recipe after security's**.
- `@AutoConfigureBefore(WebMvcAutoConfiguration.class)` means **process this recipe before MVC's**.
- `@AutoConfigureOrder(Ordered.HIGHEST_PRECEDENCE)` gives a numeric ordering hint; lower values
  have higher precedence.

These annotations order **auto-configuration definition processing**, not the execution of business
methods or a guarantee that one bean constructor runs first. Bean dependencies determine creation
requirements. All classes must actually be discovered as auto-configurations; annotation presence
alone does not import another configuration.

**Memory cue:** **before/after recipes, dependencies for objects**.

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

- **Relaxed Binding**: Accepted spelling depends on the source. For environment variables, replace
  dots with underscores, remove hyphens, and uppercase: `app.billing.tax-percent` becomes
  `APP_BILLING_TAXPERCENT`, not `APP_BILLING_TAX_PERCENT`. Use canonical kebab-case in files and
  configuration prefixes; do not assume every punctuation variation works in every source.
- **Constructor Binding**: Records use their canonical constructor; a class with one parameterized
  constructor normally needs no annotation. In Boot 3, `@ConstructorBinding` selects a constructor
  when needed (for example, with multiple candidates); it is not a class-level annotation.
  Constructor-bound settings must be registered through properties scanning or enablement rather
  than treated as ordinary component-constructor dependencies.

---

### 4. Graceful Shutdown & Lifecycle Management

When a container orchestrator (e.g. Kubernetes) issues a `SIGTERM`:

1. Context shutdown begins and Boot changes readiness to refuse traffic.
2. Lifecycle processing initiates graceful web-server shutdown; handling of new connections is
   server-specific. In-flight requests get the configured phase timeout (default 30 seconds).
3. Other lifecycle participants stop according to phase ordering. Executor draining depends on
   executor configuration; arbitrary background tasks are not automatically guaranteed completion.
4. Bean destruction closes managed resources such as connection pools. Ensure dependent work has
   actually stopped before relying on resource closure ordering.

## Related

- [Spring Core: application context and bean lifecycle](../spring-core/concepts.md)
- [Interview questions](questions.md)
- [Production scenarios](production.md)
- [Testing](../testing/concepts.md)

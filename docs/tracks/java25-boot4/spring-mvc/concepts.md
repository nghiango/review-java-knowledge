# Concepts: Modern Web MVC in Spring Boot 4 / Framework 7

!!! info "Delta from baseline"
    Baseline concepts in [`docs/topics/spring-mvc/concepts.md`](../../../topics/spring-mvc/concepts.md) cover Request Mapping, Controllers, Path Variables, and Request Body parsing.
    This page details the **Spring Framework 7 / Boot 4 additions**: First-class API versioning, JSpecify nullness contracts, and Jackson 3.

---

## 1. First-Class API Versioning

In prior versions of Spring, teams wanting to support multiple API versions (e.g. `/orders` across `v1` and `v2`) had to resort to:
- Creating custom path prefixes (e.g., `@RequestMapping("/v1/orders")`), which breaks clean REST URI resource naming.
- Writing custom `HandlerInterceptor` classes that read headers and dispatch via reflection or `if-else` blocks inside a single method.
- Writing custom `RequestMappingHandlerMapping` beans with custom `RequestCondition` classes.

### The Spring Framework 7 Versioning Architecture

Spring Framework 7 introduces built-in API version routing:

```mermaid
graph TD
    Client[HTTP Client Request] -->|Header / Param / Media Type| Dispatcher[DispatcherServlet]
    Dispatcher --> Resolver[ApiVersionResolver]
    Resolver -->|Resolved Version: 2.0| Mapping[RequestMappingHandlerMapping]
    Mapping -->|Route Match| HandlerV2[OrderController::getOrderV2]
    Mapping -.->|Unsupported Version| Problem[RFC 9457 ProblemDetail 406 Not Acceptable]
```

### Version Declaration

Endpoints declare version criteria directly on the mapping annotations:

```java
@GetMapping(value = "/{id}", headers = "X-API-Version=1.0")
public ResponseEntity<OrderV1> getOrderV1(@PathVariable String id) { ... }

@GetMapping(value = "/{id}", headers = "X-API-Version=2.0")
public ResponseEntity<OrderV2> getOrderV2(@PathVariable String id) { ... }
```

When an unsupported version is requested, the framework generates a standardized RFC 9457 `ProblemDetail` with status `406 Not Acceptable` or `400 Bad Request`.

---

## 2. JSpecify Null-Safety Integration

Spring Framework 7 transitions from proprietary Spring annotations (`@NonNullApi`, `@NonNullFields`, `@Nullable`) to the industry standard **JSpecify** specification (`org.jspecify.annotations.*`).

```mermaid
flowchart LR
    PackageInfo["package-info.java<br/>@NullMarked"] --> Rules["Default: All reference types are strictly NON-NULL"]
    Rules --> Handler["Controller Handlers<br/>Must not return null without @Nullable"]
    Rules --> Param["@RequestParam(required=false)<br/>Must be declared @Nullable"]
    Rules --> DTO["DTO Response Fields<br/>Optional fields must be @Nullable"]
```

### Contract Enforcement
1. **Unannotated Types**: A method returning `String` in a `@NullMarked` package promises non-null. Returning `null` triggers static analysis warnings and API contract violations.
2. **`@Nullable`**: Must be explicitly applied to any optional request parameters, headers, or DTO properties that may be absent.

---

## 3. Jackson 3 / Modern Serialization Evolution

Spring Boot 4 supports Jackson 3 (`tools.jackson.*`), the first major rewrite of Jackson in over a decade:
- Immutable `JsonMapper` builders replacing mutable `ObjectMapper` configuration.
- Native, zero-overhead support for Java 21+ records.
- Stricter null-handling and typed deserialization pipelines.


## Internals

!!! info "Delta from baseline"
    Baseline internals in [`docs/topics/spring-mvc/concepts.md`](../../../topics/spring-mvc/concepts.md) detail `DispatcherServlet.doDispatch()`, `HandlerExecutionChain`, and Jackson message converter pipelines.
    This page covers the **Spring Framework 7 internal mechanics**: declarative `ApiVersionResolver` condition matching and JSpecify type-use bytecode representations.

---

### 1. Native API Version Condition Matching

In Spring Framework 7, `RequestMappingInfo` evaluates API version conditions directly during the handler selection phase:

```mermaid
sequenceDiagram
    participant DS as DispatcherServlet
    participant HMB as RequestMappingHandlerMapping
    participant AVR as ApiVersionResolver
    participant Cond as RequestCondition (Version)
    participant H as HandlerMethod

    DS->>HMB: getHandler(request)
    HMB->>AVR: resolveVersion(request)
    AVR-->>HMB: Optional<ComparableVersion> (e.g. 2.0)
    HMB->>Cond: getMatchingCondition(request)
    alt Version Matches Handler Constraint
        Cond-->>HMB: Matched Condition
        HMB-->>DS: HandlerExecutionChain(HandlerMethod)
    else Version Mismatched / Unknown
        Cond-->>HMB: null (No match)
        HMB-->>DS: NoHandlerFoundException / ProblemDetail 406
    end
```

#### Advantages over Hand-Rolled Interceptors
- **Zero Reflection Overhead**: Resolution occurs before method invocation, avoiding costly interceptor reflection or `if-else` branching.
- **OpenAPI Schema Isolation**: Different versioned methods on the same base path generate isolated, accurate OpenAPI schemas.
- **Content Negotiation Compatibility**: Version conditions cleanly compose with `Accept` header and media type constraints.

---

### 2. JSpecify Bytecode & Type-Use Annotation Encoding

Unlike legacy `@NonNullApi` package annotations that operated strictly as static analysis hints:
- JSpecify annotations (`@NullMarked`, `@Nullable`) target `ElementType.TYPE_USE`.
- The compiler emits these into the class file's `RuntimeVisibleTypeAnnotations` attribute:

```text
// Compiled from CustomerProfile.class
public final java.lang.String phoneNumber();
  descriptor: ()Ljava/lang/String;
  flags: (0x0001) ACC_PUBLIC
  RuntimeVisibleTypeAnnotations:
    0: #15(): METHOD_RETURN, org.jspecify.annotations.Nullable
```

This guarantees that runtime reflection, Spring argument resolvers, and serialization libraries (like Jackson 3) can inspect nullness contracts at runtime.

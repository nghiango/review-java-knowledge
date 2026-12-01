# Spring MVC Concepts

Understanding Spring MVC core concepts and architectural components is essential for designing high-performance, maintainable RESTful web services.

## 1. Front-Controller Pattern & DispatcherServlet

Spring MVC is centered around a front-controller named `DispatcherServlet`. The front controller acts as the single entry point for all HTTP requests, coordinating request routing, handler mapping, parameter binding, interceptors, view resolution, and error translation.

The chart shows a **successful synchronous REST request**. Solid arrows show processing order;
dashed arrows show a helper used during argument resolution.

```mermaid
flowchart TD
    Request["HTTP request reaches DispatcherServlet"] --> Mapping["1. HandlerMapping finds controller method and returns HandlerExecutionChain"]
    Mapping --> Pre["2. DispatcherServlet calls HandlerInterceptor.preHandle"]
    Pre --> Adapter["3. Select HandlerAdapter and invoke handle"]
    Adapter --> Args["4. HandlerMethodArgumentResolver implementations resolve method arguments"]
    Args -.->|"For @RequestBody"| Read["HttpMessageConverter reads JSON into request DTO"]
    Read -.->|"Supplies converted argument"| Args
    Args --> Controller["5. Invoke controller with resolved arguments"]
    Controller --> Return["6. HandlerMethodReturnValueHandler processes returned value"]
    Return --> Write["For response bodies: HttpMessageConverter writes DTO as JSON"]
    Write --> AdapterDone["HandlerAdapter returns to DispatcherServlet"]
    AdapterDone --> Post["7. HandlerInterceptor.postHandle"]
    Post --> Complete["8. HandlerInterceptor.afterCompletion"]
    Complete --> Response["Servlet processing returns toward the client"]
```

### Connect the chart to a concrete request

Imagine `POST /users` with a JSON body and an `X-Request-ID` header. The selected controller accepts
`@RequestBody CreateUserRequest` and `@RequestHeader("X-Request-ID") String requestId`, then returns
a response DTO from a `@RestController` method:

| Chart step | What actually happens |
|---|---|
| **1 — Mapping** | `RequestMappingHandlerMapping` selects the method matching `/users` and POST, plus applicable interceptors |
| **2 — Interception** | `preHandle` can inspect the selected handler; the controller has not run and MVC has not resolved its arguments yet |
| **3 — Adapter** | `RequestMappingHandlerAdapter` coordinates argument resolution, method invocation, and return-value handling |
| **4 — Arguments** | One resolver obtains the header; the request-body resolver delegates JSON reading to a message converter, commonly Jackson-backed |
| **5 — Controller** | Spring calls the method with the constructed request DTO and header value |
| **6 — Return value** | A return-value handler recognizes response-body semantics and delegates DTO serialization to a message converter |
| **7–8 — Completion** | Control returns to the servlet, which invokes successful-path interceptor callbacks |

**Important:** argument resolvers and return-value handlers work *inside the adapter's invocation*;
they are not separate servlet filters. A header/path parameter generally does not need a message
converter. The same converter infrastructure can serve two directions: **JSON → DTO** before the
controller, and **DTO → JSON** after it.

For a REST response, body writing normally happens **before `postHandle`**; that hook is not a safe
place to rewrite an already-serialized response. For an HTML-view controller, return-value handling
instead produces a model/view; view resolution and rendering normally occur after `postHandle` and
before `afterCompletion`. Exceptions, `preHandle=false`, and asynchronous requests follow different
paths, explained in the interceptor, exception-handling, and async sections below.

### Key Components

- **`DispatcherServlet`**: The central orchestrator receiving all requests from the Servlet container (e.g. Apache Tomcat).
- **`HandlerMapping`**: Maps incoming HTTP requests (URL path, HTTP method, headers) to a handler method (typically a `@RequestMapping` in a `@RestController`).
- **`HandlerAdapter`**: Adapts the invocation of the handler method, abstracting parameter resolution and return value handling via `RequestMappingHandlerAdapter`.
- **`HandlerInterceptor`**: Intercepts requests before handling (`preHandle`), after handling (`postHandle`), and after completion (`afterCompletion`).
- **`HandlerMethodArgumentResolver`**: Resolves controller method parameters from HTTP request data (`@PathVariable`, `@RequestParam`, `@RequestBody`, `@RequestHeader`, `@AuthenticationPrincipal`).
- **`HttpMessageConverter`**: Serializes and deserializes Java objects to/from HTTP message payloads (e.g. `MappingJackson2HttpMessageConverter` for JSON).
- **`HandlerMethodReturnValueHandler`**: Interprets the controller's return type/annotations; response-body handlers delegate serialization to message converters, while other handlers support views, async results, and other return forms.

---

## Servlet Filters vs MVC Interceptors

Both surround request processing, but at **different boundaries**. A filter belongs to the Servlet
API; a `HandlerInterceptor` belongs to Spring MVC and runs after MVC has selected a handler.

```mermaid
flowchart TD
    Request["HTTP request"] --> Filter["Servlet Filter: before chain.doFilter"]
    Filter --> DS["DispatcherServlet"]
    DS --> Mapping["HandlerMapping selects handler and interceptors"]
    Mapping --> Pre["Interceptor.preHandle"]
    Pre --> Controller["HandlerAdapter invokes controller and processes return value"]
    Controller --> Post["Interceptor.postHandle on successful synchronous handling"]
    Post --> Render["Render view if applicable"]
    Render --> Complete["Interceptor.afterCompletion"]
    Complete --> Unwind["Filter: after chain.doFilter returns"]
    Unwind --> Response["HTTP response"]
```

This diagram shows the successful **synchronous** path. For REST controllers, response-body
conversion normally happens inside the handler adapter, **before `postHandle`** — it is too late
to assume that hook can change a JSON response. Exceptions and async dispatch alter this sequence.

### What each can see and control

| Aspect | Servlet `Filter` | MVC `HandlerInterceptor` |
|---|---|---|
| Boundary | Around the downstream filter chain and target servlet | Around a mapped MVC handler |
| Controller metadata | Not inherently available before dispatch | Can inspect a `HandlerMethod`, including annotations |
| Coverage | Configured URL patterns and dispatcher types; can cover non-MVC servlets too | Only handlers to which MVC applies the interceptor |
| Change request/response objects | Can pass wrappers to `chain.doFilter(request, response)` | Cannot replace the objects passed to the downstream chain |
| Stop processing | Write a response and omit `chain.doFilter` | Write a response and return `false` from `preHandle` |
| Registration in Boot | Filter bean or explicit `FilterRegistrationBean` | `WebMvcConfigurer.addInterceptors`; `@Component` alone is not registration |
| Exception boundary | Failures before/after servlet dispatch are outside automatic MVC exception resolution | Failures during MVC processing can enter MVC's resolver chain |

### When to choose each

| Requirement | Choose | Why / trade-off |
|---|---|---|
| Correlation ID, request-wide timing, infrastructure headers | Filter, often `OncePerRequestFilter` | Wrap the HTTP boundary, including requests that never reach a controller; reuse built-in observability where possible |
| Wrap/cache a request body or decorate the response | Filter + servlet wrappers | Wrapping must happen before downstream consumption; cap buffering to avoid memory pressure |
| Inspect a custom annotation on the selected controller method | Interceptor | `preHandle` receives the selected handler; check it is a `HandlerMethod` before casting |
| Add common model attributes for server-rendered views | Interceptor | `postHandle` can see `ModelAndView`; not useful for an already-written REST body |
| Transform REST response bodies | `ResponseBodyAdvice` | Designed for message-converter output; do not use `postHandle` as a serializer hook |
| Resolve a tenant/context argument for a controller | `HandlerMethodArgumentResolver` | Explicit typed controller input rather than hidden shared state |
| Authentication, authorization, CSRF, security CORS integration | Spring Security's filter infrastructure | Security must not depend on whether MVC selected a particular handler; see [Spring Security](../spring-security/concepts.md) |
| Domain validation or business invariants | Service/domain layer | Must also hold for non-HTTP callers |

**Example: request tracing.** A filter reads or generates a bounded, validated correlation ID,
sets the response header before continuing, and clears thread-local diagnostic context in `finally`.
That covers the request even if no controller matches. An interceptor could instead attach the selected
controller's business-operation name to the trace, because that metadata only exists after mapping.
Do not blindly trust a client-supplied ID or log sensitive request bodies.

**Example: controller annotation.** If an internal reporting controller carries a custom annotation,
an interceptor can inspect it and attach reporting metadata before invocation. This is useful MVC
behavior, but authentication/authorization must still be enforced through Spring Security, not only
that annotation check.

### Hook order, cleanup, and pitfalls

- Filters nest: A-before → B-before → servlet → B-after → A-after. Put cleanup in `finally`,
  not only after `chain.doFilter`, so exceptions cannot leak diagnostic context.
- MVC calls `preHandle` in registration order; `postHandle` and `afterCompletion` run in reverse
  order. Completion callbacks apply to interceptors whose `preHandle` successfully returned true.
  If yours returns false, clean up its own work; do not expect its `afterCompletion` to run.
- `postHandle` is not a universal `finally`: exceptions can skip it. `afterCompletion` is the
  completion hook, but a resolved MVC exception may be reported there as `null`; it is not a
  reliable audit stream of every original failure.
- Async requests can release the initial servlet thread and later redispatch. Filter dispatcher
  mappings and `OncePerRequestFilter` async/error policies determine whether it runs again.
  "Once" does not mean "once across every possible dispatch". Async interceptors can use
  `AsyncHandlerInterceptor.afterConcurrentHandlingStarted`; do not assume synchronous cleanup order.
- Avoid registering the same filter both as a servlet filter and in the Security chain unintentionally.
  Be deliberate about filter order and URL mappings.
- Filter failures do not automatically go to `@RestControllerAdvice`. Use the appropriate filter,
  Security, or container error handling; see the centralized exception-handling section below.

**Interview memory cue:** filters understand the HTTP/servlet boundary; interceptors understand the
selected MVC handler. Choose the narrowest extension point that owns the requirement.

## 2. Controller Annotations & Semantic Routing

Spring MVC provides expressive annotations for mapping HTTP verbs and request structures:

| Annotation | Purpose | Example |
|---|---|---|
| `@RestController` | Combines `@Controller` and `@ResponseBody`. Automatically serializes return values into the response body via Jackson. | `@RestController @RequestMapping("/api/v1/orders")` |
| `@GetMapping` | Maps HTTP `GET` requests (safe, idempotent reads). | `@GetMapping("/{id}")` |
| `@PostMapping` | Maps HTTP `POST` requests (non-idempotent creations). | `@PostMapping` |
| `@PutMapping` | Maps HTTP `PUT` requests (idempotent complete replacements). | `@PutMapping("/{id}")` |
| `@PatchMapping` | Maps HTTP `PATCH` requests (partial updates). | `@PatchMapping("/{id}")` |
| `@DeleteMapping` | Maps HTTP `DELETE` requests (idempotent deletions). | `@DeleteMapping("/{id}")` |
| `@PathVariable` | Extracts path template variables. | `@PathVariable String id` |
| `@RequestParam` | Extracts query parameters or form fields. | `@RequestParam(defaultValue = "10") int limit` |
| `@RequestBody` | Deserializes the HTTP request body into a Java DTO. | `@RequestBody @Valid OrderRequest req` |
| `@RequestHeader` | Reads specific HTTP request headers. | `@RequestHeader("X-Correlation-Id") String traceId` |

---

## 3. Input Validation & Jakarta Validation

Input validation prevents invalid or malicious data from reaching business logic or persistence layers.

- Place Jakarta Bean Validation annotations (`@NotNull`, `@NotBlank`, `@Email`, `@Size`, `@Min`, `@Pattern`) on request DTO records.
- Annotate controller parameters with `@Valid` to trigger automatic validation.
- When validation fails, Spring throws `MethodArgumentNotValidException`, containing a `BindingResult` with field errors.
- Handle validation exceptions in `@ExceptionHandler` to return RFC 9457 `400 Bad Request` with actionable error descriptions.

```java
public record CreateUserRequest(
        @NotBlank(message = "Username cannot be blank")
        @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
        String username,

        @NotBlank(message = "Email cannot be blank")
        @Email(message = "Email must be a well-formed address")
        String email,

        @Min(value = 18, message = "Age must be at least 18")
        int age) {}
```

---

## 4. Centralized Exception Handling & RFC 9457 Problem Details

Spring Boot 3 introduces native support for **RFC 9457 Problem Details** (`org.springframework.http.ProblemDetail`), standardizing HTTP error response schemas:

- `type`: URI reference identifying the problem type.
- `title`: Short human-readable summary.
- `status`: HTTP status code.
- `detail`: Human-readable explanation specific to this occurrence.
- `instance`: URI reference identifying the specific occurrence.
- `properties`: Custom extension fields (e.g. validation errors, trace IDs).

### Where exceptions are caught — and how advice is selected

`@RestControllerAdvice` does **not** collect exceptions in a queue or catch every exception in the
application. It declares a managed advice bean whose `@ExceptionHandler` methods are available to
Spring MVC. It combines `@ControllerAdvice` with `@ResponseBody`, so handler return values are
normally written to the HTTP response rather than treated as view names.

**The collection point is really a catch-and-resolve boundary:** `DispatcherServlet` catches
exceptions that propagate out of MVC handler mapping, adapter invocation, or response processing,
and asks its `HandlerExceptionResolver` chain to resolve them for that request.

```mermaid
flowchart TD
    Req["HTTP request through servlet filters"] --> DS["DispatcherServlet dispatches request"]
    DS --> Adapter["HandlerAdapter: bind arguments, validate, invoke controller, process return value"]
    Adapter --> Result{"Exception propagates?"}
    Result -->|No| Normal["Normal HTTP response"]
    Result -->|Yes| Catch["DispatcherServlet catches the exception"]
    Catch --> Chain["Consult HandlerExceptionResolver chain"]
    Chain --> EHER["ExceptionHandlerExceptionResolver"]
    EHER --> Local{"Matching controller-local @ExceptionHandler?"}
    Local -->|Yes| Invoke["Invoke selected exception-handler method"]
    Local -->|No| Advice{"Matching @ExceptionHandler in applicable advice beans?"}
    Advice -->|Yes| Invoke
    Advice -->|No| Next["Try remaining resolvers: response status, standard MVC exceptions"]
    Invoke --> PD["Handler returns ProblemDetail and HTTP status"]
    PD --> JSON["HttpMessageConverter writes application/problem+json"]
    Next --> Resolved{"Resolved?"}
    Resolved -->|Yes| Other["Resolver-specific HTTP error response"]
    Resolved -->|No| Unhandled["Exception escapes MVC; container error handling may dispatch to Boot /error"]
```

### Step-by-step example: order not found

1. A controller calls an order service; the service throws `OrderNotFoundException` and the
   controller does not catch it. It propagates through the handler adapter to `DispatcherServlet`.
2. `DispatcherServlet` delegates exception resolution. `ExceptionHandlerExceptionResolver` first
   looks for a matching controller-local handler, then applicable `@ControllerAdvice` beans
   (including `@RestControllerAdvice`).
3. It selects a method such as `@ExceptionHandler(OrderNotFoundException.class)`. Matching can use
   the exception type and its cause chain; ordered advice beans and any advice selectors also
   affect selection. A broad handler in higher-priority advice can shadow a more specific handler
   in lower-priority advice, so do not rely only on source-code order.
4. Spring invokes the selected method, supplying the exception and supported context arguments.
   The method maps the domain failure to a safe HTTP representation: for example, a `ProblemDetail`
   with status **404**, not an exposed stack trace or database error message.
5. Return-value processing selects a message converter (normally Jackson for JSON), writes the
   problem response, and marks the exception resolved. The remaining resolvers are not consulted.

The controller never directly calls the advice. If the controller catches the exception and returns
normally, advice does not see that failure. Likewise, returning an error object is not the same as
throwing an exception.

### Which failures reach this mechanism?

| Failure location | MVC advice handling? | Why / alternative |
|---|---|---|
| Controller or synchronously called service throws | Normally yes, if a handler matches | Exception propagates through MVC dispatch |
| Request JSON parsing or argument validation | Normally yes, if a handler matches | Handler-adapter processing can fail before the controller body runs |
| Response serialization | May enter resolution, but recovery is limited | Once the response is committed, a replacement problem response may be impossible |
| Servlet filter / Spring Security filter before MVC | Not automatically | Outside the MVC boundary; use filter/container handling or Security's `AuthenticationEntryPoint` / `AccessDeniedHandler` |
| Detached executor or `@Async` task | No automatic routing to the original request | Failure occurs on a separate execution path; handle task failures explicitly |
| MVC-managed asynchronous result such as `Callable` | Normally on its async redispatch | MVC brings the failure back into request processing; differs from detached background work |

**Defaults and trade-offs:** advice is shared across controllers unless narrowed with selectors such
as `basePackages` or `assignableTypes`. Controller-local handlers take precedence over advice.
Keep domain-to-HTTP mapping consistent and avoid a catch-all handler that turns every programming
bug into a misleading 400 response. A fallback 500 handler should return safe details and preserve
server-side diagnostics. `ResponseEntityExceptionHandler` is a useful base for consistent handling
of standard MVC exceptions; neither `@RestControllerAdvice` nor `ProblemDetail` automatically maps
every domain exception to the right status.

**Interview memory cue:** throw → servlet catches → resolver selects → advice maps → converter writes.

---

## 5. Asynchronous Request Processing

Under high concurrency, long-running blocking operations (e.g. slow downstream APIs, heavy report generation) can exhaust the Servlet container's thread pool (e.g. Tomcat's default 200 worker threads).

Spring MVC supports non-blocking asynchronous request processing:

1. **`DeferredResult<T>`**: The controller returns a `DeferredResult` and immediately releases the Tomcat worker thread back to the pool. A separate background worker thread completes the `DeferredResult`, prompting the Servlet container to resume the response.
2. **`CompletableFuture<T>`**: Spring MVC natively handles `CompletableFuture` return values, offloading execution to an `Executor`.
3. **`ResponseBodyEmitter` / `SseEmitter`**: Used for streaming responses and Server-Sent Events over long-lived connections.

---

## 6. Cross-Origin Resource Sharing (CORS) Security

CORS is a browser security mechanism that restricts cross-origin HTTP requests.

- **Wildcard Danger**: Specifying `allowedOrigins("*")` combined with `allowCredentials(true)` is invalid and rejected by modern browsers, or creates severe session hijacking vulnerabilities if misconfigured.
- **Production Standard**: Configure explicit, trusted origins (`allowedOrigins("https://app.example.com")` or `allowedOriginPatterns("https://*.example.com")`), specify allowed HTTP methods, allowed headers, and a sensible `maxAge` cache duration for preflight `OPTIONS` requests.


## Internals

A deep dive into the internal execution pipeline of Spring MVC: `DispatcherServlet.doDispatch()`, handler mapping resolution, argument resolver composites, return value processing, interceptor execution, and async dispatching.

### 1. The `DispatcherServlet.doDispatch()` Lifecycle

At the core of Spring MVC is `DispatcherServlet.doDispatch(HttpServletRequest request, HttpServletResponse response)`. The execution flow proceeds through well-defined phases:

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant DS as DispatcherServlet
    participant HM as RequestMappingHandlerMapping
    participant HEC as HandlerExecutionChain
    participant HA as RequestMappingHandlerAdapter
    participant AR as HandlerMethodArgumentResolverComposite
    participant C as Controller Method
    participant HMC as HttpMessageConverter
    participant EH as HandlerExceptionResolverComposite

    Client->>DS: HTTP Request
    DS->>HM: getHandler(request)
    HM-->>DS: HandlerExecutionChain (Interceptors + HandlerMethod)
    
    DS->>HEC: applyPreHandle(request, response)
    alt Interceptor preHandle returns false
        HEC-->>DS: false
        DS->>Client: Request Halted
    end
    
    DS->>HA: handle(request, response, handler)
    HA->>AR: resolveArgument(parameter, mavContainer, webRequest, binderFactory)
    AR-->>HA: Bound and Validated Arguments
    HA->>C: invokeAndHandle(webRequest, mavContainer)
    
    alt Method throws Exception
        C-->>DS: Exception thrown
        DS->>EH: resolveException(request, response, handler, ex)
        EH-->>DS: ProblemDetail / ModelAndView
    else Normal Execution
        C-->>HA: Return Value (DTO)
        HA->>HMC: write(returnValue, selectedMediaType, outputMessage)
        HMC-->>HA: Serialized JSON Bytes
    end

    DS->>HEC: applyPostHandle(request, response, mv)
    DS->>HEC: triggerAfterCompletion(request, response, ex)
    DS-->>Client: HTTP Response
```

---

### 2. Handler Mapping & Lookup

When a request enters `doDispatch()`:

1. `DispatcherServlet` queries registered `HandlerMapping` beans in order of priority.
2. `RequestMappingHandlerMapping` scans all `@Controller` and `@RestController` beans during startup, populating a `MappingRegistry` with `RequestMappingInfo` keys.
3. It performs a path lookup and matches HTTP method, headers, params, and consumes/produces clauses.
4. It wraps the matched `HandlerMethod` with any applicable `HandlerInterceptor` instances into a `HandlerExecutionChain`.

---

### 3. Argument Resolution (`HandlerMethodArgumentResolverComposite`)

The `RequestMappingHandlerAdapter` delegates parameter resolution to a composite chain of `HandlerMethodArgumentResolver` implementations:

```mermaid
flowchart TD
    Param[Method Parameter] --> Comp[HandlerMethodArgumentResolverComposite]
    Comp -->|supportsParameter?| R1[RequestParamMethodArgumentResolver]
    Comp -->|supportsParameter?| R2[PathVariableMethodArgumentResolver]
    Comp -->|supportsParameter?| R3[RequestResponseBodyMethodProcessor]
    Comp -->|supportsParameter?| R4[ServletRequestMethodArgumentResolver]
    Comp -->|supportsParameter?| R5[Custom Argument Resolvers]

    R3 -->|resolveArgument| Jackson[MappingJackson2HttpMessageConverter]
    Jackson -->|Deserialize Body| DTO[Target DTO Instance]
    DTO -->|Validate if @Valid present| Validator[DataBinder / Jakarta Validator]
```

#### Argument Resolver Execution Steps

1. **`supportsParameter(MethodParameter parameter)`**: Iterates through registered resolvers until one returns `true`.
2. **`resolveArgument(...)`**:
   - Reads request attributes, headers, or body stream.
   - Converts raw strings/streams into typed Java objects via `ConversionService` or `HttpMessageConverter`.
   - If `@Valid` or `@Validated` is present, triggers `WebDataBinder.validate()`.
   - If validation errors are detected and no `BindingResult` parameter immediately follows, throws `MethodArgumentNotValidException`.

---

### 4. Return Value Handling & `HttpMessageConverter` Pipeline

For `@RestController` methods (or `@ResponseBody` methods), `RequestResponseBodyMethodProcessor` acts as both an argument resolver and a return value handler:

1. **Content Negotiation**: Inspects the incoming `Accept` header and matching `@RequestMapping(produces = ...)` specifications.
2. **Converter Selection**: Iterates through registered `HttpMessageConverter` instances (e.g. `ByteArrayHttpMessageConverter`, `StringHttpMessageConverter`, `MappingJackson2HttpMessageConverter`).
3. **Serialization**: `MappingJackson2HttpMessageConverter` writes the serialized Java object directly to `response.getOutputStream()` using Jackson's `ObjectMapper`.
4. Marks the `ModelAndViewContainer` as resolved so no view resolution takes place.

---

### 5. Centralized Exception Handling (`HandlerExceptionResolver`)

When an unhandled exception escapes controller execution:

1. `DispatcherServlet.processHandlerException(...)` delegates to `HandlerExceptionResolverComposite`.
2. `ExceptionHandlerExceptionResolver` checks for `@ControllerAdvice` or `@RestControllerAdvice` beans containing matching `@ExceptionHandler` methods.
3. Method matching resolves by most specific exception class hierarchy.
4. For methods returning `ProblemDetail` or `@ResponseBody`, Jackson serializes the RFC 9457 error payload to the HTTP response with the configured HTTP status code.
5. Interceptors' `afterCompletion()` hooks are invoked with the resulting exception or completion status.

---

### 6. Async Request Processing Pipeline

When a controller returns a `DeferredResult<T>` or `CompletableFuture<T>`:

1. `AsyncWebRequest` starts Servlet 3.0 asynchronous processing via `request.startAsync()`.
2. The initial Tomcat worker thread completes `DispatcherServlet.doDispatch()` and is returned to the worker pool.
3. The underlying async task runs in a separate thread (e.g. `ForkJoinPool` or a custom `ThreadPoolTaskExecutor`).
4. When `deferredResult.setResult(value)` is called, the container performs an async dispatch back to `DispatcherServlet`.
5. `DispatcherServlet` handles the dispatch type `ASYNC`, resolving the result value with `HttpMessageConverter` and writing the HTTP response.

# Spring MVC Concepts

Understanding Spring MVC core concepts and architectural components is essential for designing high-performance, maintainable RESTful web services.

## 1. Front-Controller Pattern & DispatcherServlet

Spring MVC is centered around a front-controller named `DispatcherServlet`. The front controller acts as the single entry point for all HTTP requests, coordinating request routing, handler mapping, parameter binding, interceptors, view resolution, and error translation.

```mermaid
flowchart LR
    Client([HTTP Client]) -->|1. Request| DS[DispatcherServlet]
    DS -->|2. Get Handler| HM[HandlerMapping]
    HM -->|3. HandlerExecutionChain| DS
    DS -->|4. Invoke Handler| HA[HandlerAdapter]
    HA -->|5. Execute Controller| C[Controller]
    C -->|6. Return Response / DTO| HA
    HA -->|7. HttpMessageConverter| DS
    DS -->|8. HTTP Response| Client
```

### Key Components

- **`DispatcherServlet`**: The central orchestrator receiving all requests from the Servlet container (e.g. Apache Tomcat).
- **`HandlerMapping`**: Maps incoming HTTP requests (URL path, HTTP method, headers) to a handler method (typically a `@RequestMapping` in a `@RestController`).
- **`HandlerAdapter`**: Adapts the invocation of the handler method, abstracting parameter resolution and return value handling via `RequestMappingHandlerAdapter`.
- **`HandlerInterceptor`**: Intercepts requests before handling (`preHandle`), after handling (`postHandle`), and after completion (`afterCompletion`).
- **`HandlerMethodArgumentResolver`**: Resolves controller method parameters from HTTP request data (`@PathVariable`, `@RequestParam`, `@RequestBody`, `@RequestHeader`, `@AuthenticationPrincipal`).
- **`HttpMessageConverter`**: Serializes and deserializes Java objects to/from HTTP message payloads (e.g. `MappingJackson2HttpMessageConverter` for JSON).

---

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

```mermaid
flowchart TD
    Req[Incoming HTTP Request] --> Ctrl[Controller Method]
    Ctrl -->|Throws OrderNotFoundException| Adv[@RestControllerAdvice]
    Adv -->|Handles Exception| ExHandler[@ExceptionHandler(OrderNotFoundException.class)]
    ExHandler -->|Constructs| PD[ProblemDetail: 404 Not Found]
    PD -->|JSON Response| Resp[RFC 9457 Standardized Error Response]
```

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

# Spring Cloud Concepts

Spring Cloud provides an ecosystem of components to solve distributed computing patterns: routing, client-side load balancing, service registration, declarative HTTP communication, and distributed configuration.

This page explores the foundational concepts of Spring Cloud and analyzes how modern cloud-native architectures (Kubernetes and AWS) alter their usage.

---

## 1. Spring Cloud Gateway

Spring Cloud Gateway provides an API gateway built on top of Spring WebFlux, Project Reactor, and Netty. Unlike legacy Netflix Zuul 1.x (which was blocking and servlet-based), Spring Cloud Gateway is fully non-blocking and reactive.

### Core Building Blocks

```mermaid
flowchart LR
    Request["Incoming HTTP Request"] --> RoutePredicate["Route Predicate Handler"]
    RoutePredicate -->|Match: true| FilterChain["Gateway Filter Chain"]
    FilterChain --> Filter1["Pre-Filter: Auth / Rate Limiting"]
    Filter1 --> Filter2["Pre-Filter: Header Mutation"]
    Filter2 --> Downstream["Downstream Microservice"]
    Downstream --> Filter3["Post-Filter: Metrics / Response Header"]
    Filter3 --> Response["HTTP Response to Client"]
```

1. **Route**: The basic building block of the gateway. It is defined by an ID, a destination URI (e.g. `lb://order-service` or `https://httpbin.org`), a collection of predicates, and a collection of filters.
2. **Predicate**: Matches HTTP request attributes (Path, Method, Headers, Query parameters, Host, RemoteAddr). If the predicate evaluates to `true`, the route is selected.
3. **GatewayFilter**: Allows modifying incoming HTTP requests (Pre) or outgoing HTTP responses (Post). Filters can strip prefixes, rewrite paths, add request headers, limit rates via token buckets, or inject circuit breakers.
4. **GlobalFilter**: Special filters applied conditionally or unconditionally to all routes (e.g., Netty routing filter, metrics filter).

### Reactive Netty Model vs Servlet Gateways

- Traditional servlet gateways (Zuul 1.x, Spring MVC) dedicate one thread per request (`Thread-per-request`). When a downstream service slows down, gateway worker threads block waiting for I/O, quickly exhausting thread pools.
- Spring Cloud Gateway runs on **Netty Event Loops** (typically 1 event loop thread per CPU core). Network I/O is completely non-blocking using selector channels and reactive streams. A single gateway node can maintain tens of thousands of concurrent open connections with minimal memory overhead.

---

## 2. Declarative HTTP Clients: OpenFeign vs Modern Alternatives

OpenFeign provides declarative HTTP client interfaces where developers annotate Java interfaces with Spring MVC annotations (`@GetMapping`, `@PostMapping`), and Feign generates the dynamic runtime client proxy.

### How Feign Operates

```mermaid
sequenceDiagram
    autonumber
    participant App as Service Code
    participant Proxy as Feign Dynamic Proxy
    participant Decoder as ErrorDecoder / Decoder
    participant LB as LoadBalancer / Netty
    participant Backend as Remote Service

    App->>Proxy: inventoryClient.getStock("SKU-100")
    Proxy->>Proxy: Encode request & resolve target URL
    Proxy->>LB: Select server instance
    LB->>Backend: HTTP GET /api/inventory/SKU-100
    alt 200 OK
        Backend-->>Proxy: JSON Body
        Proxy->>Decoder: Decode JSON to InventoryDto
        Decoder-->>App: InventoryDto record
    else 4xx / 5xx Error
        Backend-->>Proxy: HTTP 404 / 500
        Proxy->>Decoder: ErrorDecoder.decode(...)
        Decoder-->>App: Throw Domain Exception / RetryableException
    end
```

### Feign Configuration Pillars

- **Timeouts (`Request.Options`)**: Must be configured explicitly (`connectTimeoutMillis`, `readTimeoutMillis`). Without them, Feign relies on defaults that can block for minutes.
- **ErrorDecoder**: Translates non-2xx HTTP responses into domain exceptions. By default, Feign throws generic `FeignException`. A custom `ErrorDecoder` translates 404 to domain `NotFoundException` and 503 to `RetryableException`.
- **Retryer**: Determines retry logic. The default retryer retries on `RetryableException`. In production, blind retries inside Feign must be restricted or disabled (`Retryer.NEVER_RETRY`) in favor of structured Resilience4j decorators.

### Feign vs Spring 6 `HttpInterfaces` & `RestClient`

With Spring Framework 6 and Spring Boot 3, Spring introduced built-in HTTP Interfaces:

```java
// Spring 6 Native HTTP Interface (No OpenFeign dependency needed)
@HttpExchange("/api/inventory")
public interface InventoryClient {
  @GetExchange("/{sku}")
  InventoryDto getStock(@PathVariable("sku") String sku);
}
```

Modern Spring Boot 3.5+ architectures increasingly prefer native `RestClient` with `@HttpExchange` over OpenFeign, eliminating Netflix-era dependencies while maintaining clean declarative interfaces.

---

## 3. Spring Cloud Config Server & Client

Spring Cloud Config provides centralized externalized configuration across distributed environments backed by Git, Vault, or SVN.

### Configuration Hierarchy and `@RefreshScope`

```mermaid
flowchart TD
    GitRepo["Git Repository / HashiCorp Vault"] -->|Sync| ConfigServer["Spring Cloud Config Server"]
    ConfigServer -->|Fetch on Startup| ConfigClient["Microservice (Config Client)"]
    
    subgraph ClientJVM["Client JVM Runtime"]
        Env["Environment (PropertySources)"]
        RefreshEndpoint["POST /actuator/refresh"] --> RefreshScope["@RefreshScope ContextRefresher"]
        RefreshScope -->|Clear Cache & Rebind| ProxiedBean["CGLIB Proxied Bean"]
    end
    
    ConfigClient --> Env
```

- **Bootstrap Context vs Application Context**: In Spring Cloud, configuration is resolved early. Properties from Config Server are loaded into the `Environment` before application beans instantiate.
- **`@RefreshScope`**: Beans marked with `@RefreshScope` are lazily instantiated proxies. When a `POST /actuator/refresh` occurs (or a Spring Cloud Bus Kafka/RabbitMQ message arrives), the scope cache is cleared. The next method invocation on the bean creates a new instance using updated configuration properties without restarting the JVM.

### Risks of Dynamic Reload

Dynamic property refresh via `@RefreshScope` carries production risks:
1. **Thread-Safety Anomalies**: If a bean's internal state is partially updated while worker threads are executing, race conditions can occur.
2. **Resource Leaks**: Database connection pools (HikariCP) or HTTP connection pools recreated dynamically may leak unclosed sockets if not destroyed gracefully.
3. **Cluster Inconsistency**: Refreshing nodes sequentially creates periods where half the cluster operates with new configuration and half with old configuration.

---

## 4. Service Discovery: Eureka vs Consul vs Kubernetes DNS

Service discovery enables microservices to locate downstream instances dynamically without hardcoding IP addresses.

| Dimension | Netflix Eureka | HashiCorp Consul | Kubernetes CoreDNS |
|---|---|---|---|
| **Architecture** | Client-side discovery + registry server | Client/agent-side + Raft consensus | Platform-native DNS + kube-proxy / IPVS |
| **Consistency Model** | AP (Peer-to-peer eventual replication) | CP (Raft consensus cluster) | Strong/Eventual (Etcd backed, DNS caching) |
| **Health Checking** | Periodic client heartbeat (`leaseRenewalIntervalInSeconds`) | Active agent health checks + script execution | K8s Liveness/Readiness HTTP/TCP probes |
| **JVM Footprint** | High (Eureka client polling, memory cache) | Low (Consul client agent or HTTP API) | **Zero JVM overhead** (Standard OS DNS resolution) |
| **Operational Overhead** | Dedicated JVM Eureka cluster to maintain | Dedicated Consul cluster to operate | Native to Kubernetes cluster infrastructure |

### Why Kubernetes Replaces Eureka

When deploying microservices on Kubernetes:
- Kubernetes assigns every `Service` a stable cluster DNS name: `order-service.default.svc.cluster.local`.
- `kube-proxy` (or eBPF Cilium) routes traffic to healthy pod IPs automatically.
- Running Eureka inside Kubernetes creates redundant registrations: Kubernetes readiness probes already know pod health, while Eureka heartbeats lag behind pod terminations, causing 502 Bad Gateway errors when routing to terminating pods.

---

## 5. Client-Side Load Balancing: Spring Cloud LoadBalancer vs Netflix Ribbon

Client-side load balancing allows the caller to pick one server instance from a list of healthy instances returned by the discovery client.

```mermaid
flowchart LR
    Caller["Caller Application"] --> SCLB["Spring Cloud LoadBalancer"]
    Discovery["Discovery Client (Eureka / Consul / K8s)"] -->|Instance List| SCLB
    SCLB -->|Round-Robin / Random / Custom| Selected["Selected Pod IP: 10.244.1.45"]
    Selected --> TargetPod["Target Pod HTTP Port 8080"]
```

- **Netflix Ribbon (Deprecated)**: Ribbon was blocking, relied on background polling threads, and is completely deprecated.
- **Spring Cloud LoadBalancer (Reactive)**: Built on Project Reactor, supports non-blocking instance selection, weighted response time, and custom `ServiceInstanceListSupplier` filters (e.g. zone-affinity routing).
- **Kubernetes ClusterIP Comparison**: With Kubernetes, load balancing occurs transparently at layer 4 (iptables / IPVS / eBPF) without client-side coordination. Client-side load balancing is primarily beneficial when connection reuse (HTTP/2, gRPC) or application-layer routing (canary header weighting) is required.

---

## 6. Cloud Native Evolution: When to Replace Spring Cloud

| Traditional Spring Cloud Pattern | Modern Cloud Native Replacement | Rationale |
|---|---|---|
| **Spring Cloud Gateway** | Kubernetes Ingress / Gateway API / AWS ALB | Offload TLS termination, DDoS protection, and HTTP routing to managed infrastructure; retain Spring Cloud Gateway only when custom Java business filters or OAuth token exchange is mandatory. |
| **Netflix Eureka / Consul** | Kubernetes CoreDNS | Eliminate registry servers, client heartbeats, and instance cache drift; leverage native Kubernetes service resolution. |
| **Spring Cloud Config** | K8s ConfigMaps & Secrets / AWS Secrets Manager | Standardize configuration across all polyglot services; avoid managing dedicated Config Server instances. |
| **Spring Cloud Bus (RabbitMQ/Kafka)** | GitOps (ArgoCD / Flux) + Rolling Deployments | Eliminate JVM runtime dynamic reload complexity. Update Git, let ArgoCD trigger a rolling deployment of new pods with zero downtime. |
| **Spring Cloud LoadBalancer** | Kubernetes Service `ClusterIP` / Service Mesh | Eliminate client-side discovery caching; let Linux kernel / eBPF handle low-latency packet routing. |


## Internals

Deep dive into the runtime architecture, threading models, dynamic proxies, and network mechanics underpinning Spring Cloud components.

---

### 1. Spring Cloud Gateway: Netty Event Loops & WebFilter Pipeline

Spring Cloud Gateway executes on top of **Project Reactor** and **Reactor Netty**. Understanding its internal mechanics is essential for preventing event loop starvation.

```mermaid
flowchart TD
    ClientConn["Client TCP Connection"] --> BossGroup["Netty Boss EventLoop (Accepts Sockets)"]
    BossGroup --> WorkerGroup["Netty Worker EventLoops (1 per CPU core)"]
    
    subgraph EventLoop["Worker EventLoop Thread (e.g. reactor-http-epoll-1)"]
        HttpCodec["HttpServerCodec (Decode HTTP bytes)"]
        HandlerMapping["RoutePredicateHandlerMapping"]
        WebHandler["FilteringWebHandler"]
        Filter1["GatewayFilter (Pre: RateLimiter / TokenBucket)"]
        Filter2["GatewayFilter (Pre: Header Modification)"]
        NettyRouting["NettyRoutingFilter (Reactor Netty HttpClient)"]
        Filter3["GatewayFilter (Post: Response Logging)"]
        
        HttpCodec --> HandlerMapping --> WebHandler --> Filter1 --> Filter2 --> NettyRouting --> Filter3
    end
    
    NettyRouting -->|Pooled Channel| RemoteSvc["Remote Backend HTTP Service"]
```

#### The Netty Routing Filter & Connection Pool

When a route is matched, `NettyRoutingFilter` converts the reactive `ServerWebExchange` into an outbound Reactor Netty `HttpClient` request:

1. **Channel Acquisition**: Reactor Netty requests an outbound TCP channel from `ConnectionProvider` (Elastic or Fixed pool).
2. **Asynchronous Send**: The request payload is streamed via `Mono<HttpClientResponse>` without blocking.
3. **Response Streaming**: Once headers arrive, chunks are forwarded back to the incoming client channel asynchronously.
4. **The Golden Rule of Gateway**: **Never block on an Event Loop thread!** Invoking `Mono.block()`, synchronous JDBC (`JdbcTemplate`), or blocking Thread sleeps inside a GatewayFilter stalls the entire Netty worker thread, freezing thousands of concurrent client connections assigned to that core.

#### Connection Pool Configuration Parameters

```yaml
spring:
  cloud:
    gateway:
      httpclient:
        connect-timeout: 1000        # TCP SYN handshake timeout (ms)
        response-timeout: 3s         # Time to wait for HTTP response bytes
        pool:
          type: ELASTIC              # ELASTIC or FIXED
          max-connections: 1000      # Max active TCP sockets to backends
          max-idle-time: 30s         # Prune idle TCP connections
          max-life-time: 60s         # Max age of pooled connection
```

---

### 2. OpenFeign: Dynamic Proxy & Request Interception Pipeline

OpenFeign turns annotated interfaces into executable HTTP invocations via Java Dynamic Proxies (`java.lang.reflect.Proxy`) and method dispatchers.

```mermaid
flowchart TD
    MethodCall["client.reserveStock(sku, req)"] --> InvocationHandler["FeignInvocationHandler / ReflectiveFeign"]
    InvocationHandler --> MethodHandler["SynchronousMethodHandler"]
    
    subgraph Pipeline["Feign Execution Pipeline"]
        Target["Target.apply(args) -> RequestTemplate"]
        Interceptors["RequestInterceptors (e.g. Auth, Correlation ID)"]
        Options["Apply Request.Options (Timeouts)"]
        ClientExec["feign.Client.execute(request, options)"]
        DecoderRouter{"HTTP Status Code"}
        SuccessDecode["Decoder.decode(response, Type)"]
        ErrorDecode["ErrorDecoder.decode(methodKey, response)"]
        
        Target --> Interceptors --> Options --> ClientExec --> DecoderRouter
        DecoderRouter -->|2xx| SuccessDecode
        DecoderRouter -->|4xx / 5xx| ErrorDecode
    end
    
    SuccessDecode --> ReturnValue["Return DTO to Caller"]
    ErrorDecode --> Exception["Throw Domain Exception / RetryableException"]
```

#### Key Internal Components

1. **`ReflectiveFeign.ParseHandlersByName`**: Parses Spring MVC annotations (`@GetMapping`, `@PathVariable`) at startup and constructs metadata maps describing URL templates and parameters.
2. **`SynchronousMethodHandler`**: Executes each method invocation synchronously. It builds a `RequestTemplate`, executes registered `RequestInterceptor` beans, applies timeouts, and delegates to the underlying HTTP client (`ApacheHttpClient`, `OkHttpClient`, or `Client.Default`).
3. **`ErrorDecoder`**: If the HTTP response status is not in the range $[200, 300)$, Feign bypasses the standard `Decoder` and routes the raw `feign.Response` to `ErrorDecoder`. The default implementation returns `FeignException.errorStatus(methodKey, response)`.
4. **`Retryer`**: Caught `RetryableException` instances are handled by the `Retryer`. The retryer calculates sleep intervals using `Thread.sleep()` in blocking Feign. If max attempts are reached, the original exception is rethrown.

---

### 3. `@RefreshScope` Proxy Mechanics

Spring Cloud's dynamic configuration refresh relies on custom bean scope caching and CGLIB dynamic subclasses.

```mermaid
sequenceDiagram
    autonumber
    participant Caller as Application Code
    participant Proxy as CGLIB Subclass Proxy
    participant Scope as RefreshScope (Scope Registry)
    participant Target as Real Bean Instance (TargetSource)
    participant Bus as Actuator / Spring Cloud Bus

    Caller->>Proxy: service.getDiscountRate()
    Proxy->>Scope: get("discountService", ObjectFactory)
    Scope->>Target: delegate to cached target instance
    Target-->>Caller: returns 0.15

    Note over Bus,Scope: Operator triggers POST /actuator/refresh
    Bus->>Scope: refreshAll() / ContextRefresher.refresh()
    Scope->>Scope: cache.clear() (evicts all cached bean instances)

    Caller->>Proxy: service.getDiscountRate()
    Proxy->>Scope: get("discountService", ObjectFactory)
    Note over Scope,Target: Cache miss! Instantiate new bean with updated Environment
    Scope->>Target: new DiscountService(updatedProperties)
    Target-->>Caller: returns 0.25 (new rate!)
```

#### How `@RefreshScope` Actually Works Internally

1. **Custom Scope Registration**: `GenericScope` implements Spring's `org.springframework.beans.factory.config.Scope` interface, maintaining an internal thread-safe map `BeanLifecycleWrapperCache`.
2. **Proxy Creation**: When a bean is annotated with `@RefreshScope`, Spring defines it with proxy mode `ScopedProxyMode.TARGET_CLASS`. Spring wraps the bean in a CGLIB subclass proxy backed by a `SimpleBeanTargetSource`.
3. **Lazy Delegation**: When a method is called on the proxy, the proxy intercepts the call and asks `RefreshScope.get(beanName, objectFactory)` for the current target instance.
4. **Eviction on Refresh**: When `ContextRefresher.refresh()` runs:
   - It reloads `PropertySource` objects from Git / Vault.
   - It computes the configuration diff (`EnvironmentChangeEvent`).
   - It calls `RefreshScope.refreshAll()`, clearing the internal cache.
   - The old bean instances become eligible for garbage collection once in-flight methods complete.
   - The next method invocation creates a fresh bean instance bound to the new properties.

---

### 4. Spring Cloud LoadBalancer: Reactive Resolution Engine

Spring Cloud LoadBalancer replaces legacy Netflix Ribbon with a lightweight, reactive abstraction.

```mermaid
flowchart LR
    Request["ServiceRequest (lb://catalog-service)"] --> LBClient["BlockingLoadBalancerClient / ReactorLoadBalancerExchangeFilterFunction"]
    LBClient --> Factory["LoadBalancerClientFactory"]
    Factory --> Supplier["ServiceInstanceListSupplier (Discovery DiscoveryClient / Caching)"]
    Supplier --> Algorithm["RoundRobinLoadBalancer / RandomLoadBalancer"]
    Algorithm --> Selected["ServiceInstance (host: 10.0.1.5, port: 8080)"]
    Selected --> TargetUri["Reconstructed URI: http://10.0.1.5:8080"]
```

#### Instance List Supplier Chain

LoadBalancer utilizes a decorator chain of `ServiceInstanceListSupplier`:
- `DiscoveryClientServiceInstanceListSupplier`: Queries the underlying discovery client (Eureka, Consul, Kubernetes API) for raw endpoints.
- `CachingServiceInstanceListSupplier`: Caches instance lists for a configurable TTL (e.g. 35 seconds) to prevent hammering the registry on every RPC.
- `ZonePreferenceServiceInstanceListSupplier`: Prioritizes instances situated in the same AWS Availability Zone or Kubernetes zone to minimize cross-AZ network egress costs.
- `HealthCheckServiceInstanceListSupplier`: Periodically probes backend endpoints before handing them to the routing algorithm.

# Spring Security Interview Questions

Four levels of interview questions covering authentication, authorization, SecurityFilterChain architecture, password hashing, JWT validation, IDOR mitigation, method security, and production incident remediation.

<!-- --8<-- [start:basic] -->
## Basic

### What is the difference between Authentication and Authorization in Spring Security?

??? question "Reveal answer"
    - **Authentication**: The process of validating **who** a user is. It establishes identity by verifying credentials (passwords, certificates, tokens) and populates the `Authentication` principal in `SecurityContextHolder`.
    - **Authorization**: The process of determining **what** an authenticated identity is permitted to do. It evaluates roles, permissions, scopes, and resource ownership before granting access.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q01AuthenticationVsAuthorization.java"
        ```

### How does the `SecurityFilterChain` architecture work and what is the execution order of core filters?

??? question "Reveal answer"
    Incoming HTTP requests traverse `DelegatingFilterProxy` in the Servlet container, which delegates to `FilterChainProxy` in Spring's `ApplicationContext`. `FilterChainProxy` executes an ordered list of security filters:
    `SecurityContextHolderFilter` $\rightarrow$ `HeaderWriterFilter` $\rightarrow$ `CorsFilter` $\rightarrow$ `CsrfFilter` $\rightarrow$ `LogoutFilter` $\rightarrow$ `UsernamePasswordAuthenticationFilter` / `BearerTokenAuthenticationFilter` $\rightarrow$ `ExceptionTranslationFilter` $\rightarrow$ `AuthorizationFilter`.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q02SecurityFilterChainArchitecture.java"
        ```

### How does `DelegatingPasswordEncoder` work and why is plain MD5 or SHA-256 unsuitable for passwords?

??? question "Reveal answer"
    Standard cryptographic hash functions like MD5 or SHA-256 are designed for fast computation and lack random per-user salts and tunable work factors, making them vulnerable to precomputed rainbow tables and GPU cracking.
    
    `DelegatingPasswordEncoder` prefixes stored hashes with an algorithm identifier (e.g. `{bcrypt}`, `{argon2}`) and applies adaptive, memory/CPU-hard key stretching with automatic random salts and constant-time verification.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q03PasswordEncoderMechanics.java"
        ```

### How does `SecurityContextHolder` store authentication state and when must it be cleared?

??? question "Reveal answer"
    `SecurityContextHolder` stores the `SecurityContext` using a `ThreadLocal` strategy (`MODE_THREADLOCAL`) by default. Because Servlet containers and thread pools reuse worker threads across requests, the context must always be cleared (via `SecurityContextHolder.clearContext()`) at request completion or in a `finally` block to prevent identity leakage across requests.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q04SecurityContextHolderStrategies.java"
        ```

### What is the difference between Roles and Authorities in Spring Security?

??? question "Reveal answer"
    In Spring Security, a **Role** is simply a `GrantedAuthority` that begins with the prefix `ROLE_` (e.g. `ROLE_ADMIN`).
    - `hasRole("ADMIN")` automatically prepends `ROLE_` and looks for authority `ROLE_ADMIN`.
    - `hasAuthority("order:write")` checks for the exact authority string without modifying it.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q05RolesVsAuthorities.java"
        ```

### What are the common HTTP authentication schemes (Basic, Bearer, Session Cookie) and their use cases?

??? question "Reveal answer"
    - **HTTP Basic (`Authorization: Basic base64(user:pass)`)**: Simple, stateless, but transmits credentials on every request; used for internal APIs and service-to-service calls.
    - **Bearer Token (`Authorization: Bearer <jwt>`)**: Cryptographically signed stateless access token used in OAuth2 and modern microservice APIs.
    - **Session Cookie (`Cookie: JSESSIONID=...`)**: Stateful session stored in server memory/Redis; standard for server-rendered web applications and form logins.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q06AuthenticationSchemesOverview.java"
        ```
### What is the difference between hashing, encryption, and encoding?

??? question "Reveal answer"
    - **Encoding (Base64, hex, URL-encoding)**: Reversible by **anyone without a key**. It is a transport/interoperability format, never a security control — `Base64.decode` recovers the input instantly.
    - **Hashing (SHA-256, bcrypt, Argon2)**: **One-way** — the digest cannot be reversed, only candidate inputs can be re-hashed and compared. Correct for password verification (use adaptive bcrypt/Argon2, not fast MD5/SHA-1) and for storing API-token digests.
    - **Encryption (AES-GCM, RSA)**: **Reversible only with the key**. Correct for secrets at rest, TLS payloads, and anything you must read back later.

    Common traps: "encrypting" passwords (a leaked key exposes every credential — hash them instead), using fast MD5/SHA-1 for password storage (GPU-cracked in seconds — see [Password Encoders](#how-does-delegatingpasswordencoder-work-and-why-is-plain-md5-or-sha-256-unsuitable-for-passwords)), storing secrets "safely" as Base64, and double-encoding bugs where a value is URL-encoded twice and the decoded form no longer matches a signature or lookup key.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q31HashingVsEncryptionVsEncoding.java"
        ```
<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate

### How does Method Security work in Spring Security 6+ with `@PreAuthorize` and SpEL?

??? question "Reveal answer"
    Enabling `@EnableMethodSecurity` activates AOP method interception via `AuthorizationManagerBeforeMethodInterceptor`. Method annotations like `@PreAuthorize` evaluate Spring Expression Language (SpEL) expressions against the current `Authentication` and method arguments (e.g. `@PreAuthorize("hasRole('ADMIN') or #owner == authentication.name")`) before method execution.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q07MethodSecurityPreAuthorize.java"
        ```

### What is the anatomy of a JWT and what critical validations must be performed?

??? question "Reveal answer"
    A JWT comprises three Base64Url segments: `Header.Payload.Signature`.
    Critical validations:
    1. Cryptographic HMAC or RSA/ECDSA signature verification using the shared secret or public key.
    2. Explicit algorithm check (rejecting `"alg": "none"`).
    3. Expiration verification (`exp > now`).
    4. Issuer (`iss`) and audience (`aud`) verification.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q08JwtStructureAndSignature.java"
        ```

### What is the role of an OAuth2 Resource Server versus Authorization Server?

??? question "Reveal answer"
    - **Authorization Server (IdP)**: Authenticates the resource owner and issues cryptographically signed access tokens and OIDC ID tokens (e.g. Keycloak, Auth0, Okta).
    - **Resource Server**: The backend REST API that validates incoming access tokens (via JWT public key / JWKS or token introspection) and serves protected data.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q09OAuth2ResourceServerConcepts.java"
        ```

### When is CSRF protection necessary and how does the Synchronizer Token Pattern operate?

??? question "Reveal answer"
    CSRF is mandatory for applications using browser session cookies (`JSESSIONID`) where browsers automatically attach cookies to cross-site requests. The Synchronizer Token Pattern generates a unique, unguessable token (`X-XSRF-TOKEN`) stored in a cookie/session and mandates that mutating HTTP requests (`POST`, `PUT`, `DELETE`) submit that token in a custom header. Purely stateless APIs using `Authorization: Bearer` headers do not require CSRF protection.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q10CsrfProtectionMechanisms.java"
        ```

### What are the major pitfalls in Spring Security CORS configuration?

??? question "Reveal answer"
    - Setting `allowedOriginPatterns("*")` paired with `allowCredentials(true)` allows arbitrary malicious domains to read authenticated responses via browser `fetch` (CWE-942).
    - Placing CORS configuration outside Spring Security's `CorsFilter` can cause CORS preflight `OPTIONS` requests to be rejected with `401 Unauthorized` before reaching CORS validation.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q11CorsConfigurationRules.java"
        ```

### What is the difference between `AuthenticationEntryPoint` and `AccessDeniedHandler`?

??? question "Reveal answer"
    Both are handled by `ExceptionTranslationFilter`:
    - **`AuthenticationEntryPoint`**: Invoked when an unauthenticated / anonymous user attempts to access a protected resource, responding with `401 Unauthorized` or redirecting to the login page.
    - **`AccessDeniedHandler`**: Invoked when an authenticated user has insufficient roles or permissions, responding with `403 Forbidden`.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q12AuthenticationEntryPointVsAccessDenied.java"
        ```

### Why should custom authentication filters extend `OncePerRequestFilter`?

??? question "Reveal answer"
    `OncePerRequestFilter` guarantees that a filter's logic executes at most once per request dispatch within a single request lifecycle, preventing duplicate token validation or authentication overhead during servlet error dispatches, async dispatches, or forward operations.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q13CustomOncePerRequestFilter.java"
        ```

### How does Spring Security configure HSTS, Content-Security-Policy (CSP), and X-Frame-Options to mitigate clickjacking and XSS?

??? question "Reveal answer"

    **Short Answer:** Spring Security's `HeaderWriterFilter` attaches default defensive HTTP response headers. `X-Frame-Options: DENY` stops clickjacking by preventing iframe embedding; `X-Content-Type-Options: nosniff` halts MIME-confusion attacks; `Strict-Transport-Security` (HSTS) forces browsers to use HTTPS; and a custom `Content-Security-Policy` (CSP) restricts executable script origins to defeat Cross-Site Scripting (XSS).

    **Internal Mechanism:** `HeaderWriterFilter` executes early in `SecurityFilterChain`. It queries registered `HeaderWriter` beans (e.g. `XFrameOptionsHeaderWriter`, `HstsHeaderWriter`) and writes HTTP header values directly to `HttpServletResponse` before downstream controllers render response bodies.

    **Common Mistake:** Disabling frame options globally with `headers(h -> h.frameOptions(f -> f.disable()))` to make a single third-party widget work, which leaves all authenticated application pages vulnerable to clickjacking.

    ??? example "Example"

        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q24SecurityHeadersHstsCspXFrame.java"
        ```

### How does Spring Security prevent session fixation attacks and limit concurrent sessions per user?

??? question "Reveal answer"

    **Short Answer:** Spring Security applies `changeSessionId()` on successful authentication to prevent session fixation, migrating existing session attributes to a freshly issued session ID while invalidating the old ID. Concurrency control utilizes `ConcurrentSessionFilter` and `SessionRegistry` to limit maximum concurrent sessions per principal (e.g., maximum 1 active device).

    **Internal Mechanism:** `SessionManagementFilter` checks `SessionAuthenticationStrategy`. Upon login, `ChangeSessionIdAuthenticationStrategy` calls `HttpServletRequest.changeSessionId()`. If concurrent session limits are exceeded, `ConcurrentSessionControlAuthenticationStrategy` either rejects the new login (`maxSessionsPreventsLogin(true)`) or marks the oldest session as expired in `SessionRegistry`.

    **Common Mistake:** Enabling concurrent session control in a clustered multi-instance environment without providing a distributed `SessionRegistry` (e.g. Spring Session with Redis), resulting in per-instance session limits that fail across load-balanced nodes.

    ??? example "Example"

        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q25SessionFixationAndConcurrencyControl.java"
        ```
### How do timing attacks work, and how do you prevent them in Java?

??? question "Reveal answer"
    `String.equals()` and `Arrays.equals()` return at the **first** mismatching byte, so comparison time grows with the length of the correctly-guessed prefix. An attacker who can measure response latency precisely enough — over many samples to average out noise — recovers a secret one byte at a time instead of brute-forcing the whole space. This is exactly what happened in the [timing-attack HMAC incident](#production-incident-timing-attack-on-hmac-signature-verification-allows-api-key-forgery).

    Prevention:
    - Compare secrets with `java.security.MessageDigest.isEqual(byte[], byte[])`, which XOR-folds every byte and never exits early.
    - Apply it wherever attacker-supplied data meets a secret: HMAC signature verification, API-token comparison, webhook signatures, session token lookup.
    - Keep authentication failures uniform: identical response bodies and comparable work for "user not found" vs "wrong password" (e.g. hash a dummy password) to prevent user-enumeration via response-time differences.

    Limits to know: `MessageDigest.isEqual` still leaks the secret's **length** (fine for fixed-size HMACs), JIT warm-up can skew micro-benchmarks, and nanosecond deltas are buried under remote network jitter — which is why remote timing attacks need millions of requests, while local/shared-host side-channels are far more practical.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q32TimingAttackConstantTimeComparison.java"
        ```

### How do you prevent replay attacks on signed requests and tokens?

??? question "Reveal answer"
    HTTPS prevents on-the-wire theft but says nothing about **re-sending** a legitimately captured request — the attacker can hold a valid signed request and present it twice.

    Controls, layered:
    - **Nonce / `jti` cache**: every signed request carries a unique ID; the server stores consumed IDs (Redis `SETNX` + TTL for multi-replica) and rejects duplicates. This is also how OAuth2 authorization codes work — the code is consumed on the first `/token` exchange.
    - **Timestamp + clock-skew window**: reject requests older/newer than e.g. ±30s. Trade-off: a wider skew tolerates bad client clocks but widens the replay window; a timestamp alone can never deduplicate, which is why the nonce cache is still required.
    - **Short `exp` on tokens**: bounds the window in which a stolen token is useful.
    - **Sender-constraining (rare/advanced)**: a stolen `Authorization: Bearer` token can be replayed from anywhere — DPoP (RFC 9449) or OAuth mTLS binds the token to a private key only the real client holds, making captures useless.
    - **Idempotency keys are the other direction**: they let a legitimate *retry* safely replay a payment/order request exactly once — replay *protection* blocks attackers, idempotency enables safe client retries. Do not confuse them.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q33ReplayAttackPrevention.java"
        ```
### Inside a request you call an `@Async` method (or `CompletableFuture.supplyAsync`) that reads `SecurityContextHolder.getContext().getAuthentication()` — what does it see?

Predict the result with the default holder strategy and an executor without security-context propagation:

```java
--8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q36AsyncSecurityContextInteraction.java:scenario"
```

??? question "Reveal answer"
    `getAuthentication()` returns `null` on the fresh worker thread, even though the request thread is authenticated as `alice`.

    **Internal mechanism:** The default `MODE_THREADLOCAL` binds the `SecurityContext` to the executing thread, not the request or future. An empty worker context is created on lookup; no authentication is copied. This applies when `@Async` actually crosses its proxy onto another thread, and to `supplyAsync` on an unwrapped executor (including its default common pool). Self-invocation that bypasses the async proxy is not this scenario.

    **Failure interaction:** Dereferencing `.getName()` throws `NullPointerException`. More deceptively, null-tolerant code may silently treat the caller as anonymous: downstream authorization produces 403s or an audit row persists with a null principal. A worker does not automatically receive an `AnonymousAuthenticationToken` just because its authentication is absent.

    **Rare, worse case:** If an earlier task installed authentication on a reused pool thread and forgot cleanup, this lookup can instead see that **stale user**, causing privilege misattribution. Ordinary thread reuse alone does not create authentication. See [Q22: ThreadLocal-context-leak incident](/topics/spring-security/questions.md#production-incident-anonymous-users-intermittently-observe-administrative-privileges-due-to-threadlocal-context-leakage-how-do-you-resolve-it) and [Q14: virtual-thread context propagation](/topics/spring-security/questions.md#how-do-you-safely-propagate-securitycontext-across-virtual-threads-and-asynchronous-executors).

    **Fixes and trade-offs:**

    - **Prefer passing only the explicitly needed principal ID/tenant as a method argument**, captured from the trusted request authentication, when the task needs identity for ownership/audit rather than Spring method security. This makes dependencies visible and avoids ambient context retention, but adds parameters and does not install an `Authentication` for `@PreAuthorize`. An ID is not proof of permission: authorize the operation and consider rechecking permissions for delayed work.
    - Use `DelegatingSecurityContextExecutor` or `DelegatingSecurityContextRunnable` to capture context on submission, install it during execution, and clear/restore the worker's previous context in `finally`. For `@Async`, configure its actual executor, commonly with `DelegatingSecurityContextAsyncTaskExecutor`; for futures, pass the secured executor explicitly. Wrappers do not sanitize pre-existing leaks: they can restore an already-contaminated prior context. Do not mutate the captured context concurrently or retain it unnecessarily in long-lived queued work.
    - A **custom `SecurityContextTaskDecorator`** implementing Spring's `TaskDecorator` can wrap tasks with `DelegatingSecurityContextRunnable` and be attached via `ThreadPoolTaskExecutor.setTaskDecorator`. That name describes an application-defined decorator on this Spring Security 6 baseline, not a built-in class. It only covers tasks submitted through that executor, not the common pool.
    - `SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL)` enables inheritance when a child thread is **created**, not when a task is submitted. Pre-created workers inherit nothing; lazily created/reused workers may retain the first creator's context for later users. It is therefore dangerous with pools, not a safe per-task propagation fix or a per-request strategy toggle.

    Reactive/WebFlux uses `ReactiveSecurityContextHolder` backed by Reactor Context, a different mechanism; ThreadLocal fixes do not apply.

    See [context storage and async cleanup](/topics/spring-security/concepts.md#async-propagation-and-cleanup).

    ??? example "Example"
        A single-thread pool makes reuse deterministic: fresh lookup, deliberately uncleared previous user, then explicit propagation and a post-wrapper cleanup check.

        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q36AsyncSecurityContextInteraction.java"
        ```

<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior

### How do you safely propagate `SecurityContext` across Virtual Threads and asynchronous executors?

??? question "Reveal answer"
    Standard `ThreadLocal` does not automatically propagate to child threads or Virtual Threads. Using `MODE_INHERITABLETHREADLOCAL` is dangerous with thread pools due to context retention across pooled tasks.
    
    In Java 21+ and Spring Security 6+, wrap async tasks using `DelegatingSecurityContextExecutor` or explicitly capture the `SecurityContext` and set it within the task's execution boundary, ensuring `clearContext()` is called in a `finally` block.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q14SecurityContextVirtualThreads.java"
        ```

### What architectural patterns prevent Insecure Direct Object Reference (IDOR / BOLA)?

??? question "Reveal answer"
    1. **Data-Driven Ownership Queries**: Scope database queries to the authenticated user ID (`WHERE id = :id AND owner_id = :currentUserId`).
    2. **Method Security with SpEL**: Apply `@PreAuthorize("#entity.ownerId == authentication.name or hasRole('ADMIN')")`.
    3. **Opaque Cursors / Tenant Partitioning**: Avoid sequential integer IDs and enforce multi-tenant domain boundaries.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q15IdorBolaPreventionPatterns.java"
        ```

### How is authentication propagated in a Zero Trust Microservices Gateway architecture?

??? question "Reveal answer"
    The API Gateway validates the external public OAuth2 token, verifies tenant status, strips public credentials, and generates an internal cryptographically signed assertion token (e.g. short-lived internal JWT or signed mTLS headers) containing verified user identity and permissions to propagate downstream.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q16ZeroTrustGatewayTokenPropagation.java"
        ```

### How do you implement distributed brute-force protection and rate limiting in Spring Security?

??? question "Reveal answer"
    Use a distributed cache (e.g. Redis) storing IP and username failure counts with TTLs (e.g. sliding window / token bucket). Once failure thresholds are breached, intercept requests before password hashing executes and immediately return `429 Too Many Requests` with a `Retry-After` header.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q17RateLimitingAndBruteForceProtection.java"
        ```

### How does JWKS (JSON Web Key Set) key rotation work in production OAuth2 resource servers?

??? question "Reveal answer"
    The Authorization Server signs JWTs with a private key and publishes active public keys at `/.well-known/jwks.json`, each tagged with a unique Key ID (`kid`). Resource servers cache the JWKS set and resolve the matching public key using the incoming token's `kid` header, supporting seamless key rotation without deployment downtime.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q18JwksKeyRotationMechanics.java"
        ```

### How do Spring Security mechanisms map to the OWASP API Security Top 10?

??? question "Reveal answer"
    - **API1:2023 (BOLA/IDOR)** $\rightarrow$ Principal ownership checks and `@PreAuthorize`.
    - **API2:2023 (Broken Authentication)** $\rightarrow$ DelegatingPasswordEncoder & JWT signature validation.
    - **API3:2023 (Broken Object Property Level Authorization)** $\rightarrow$ DTO record decoupling.
    - **API4:2023 (Unrestricted Resource Consumption)** $\rightarrow$ Rate limiting filters and bounded pagination.
    - **API5:2023 (Broken Function Level Authorization)** $\rightarrow$ Strict `requestMatchers` hierarchy.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q19OwaspTop10ApiSecurityMapping.java"
        ```

### How do you implement fine-grained, dynamic Attribute-Based Access Control (ABAC) using Spring Security 6's `AuthorizationManager`?

??? question "Reveal answer"

    **Short Answer:** Implement `AuthorizationManager<T>` where `T` is the invocation context (e.g. `RequestAuthorizationContext` or domain context). The manager evaluates environmental and domain attributes (tenant ID, IP subnet, resource sensitivity classification) against the authenticated principal and returns an `AuthorizationDecision(boolean granted)`.

    **Deep Explanation:** Traditional Role-Based Access Control (RBAC) relies on static strings (`hasRole('ADMIN')`). In complex multi-tenant enterprise platforms, access depends on context: a manager in Tenant A should not view confidential records in Tenant B, even with identical administrative roles. `AuthorizationManager` replaces legacy `AccessDecisionManager` and `Voter` hierarchies with a unified functional interface capable of inspecting custom domain attributes.

    **Internal Mechanism:** `AuthorizationFilter` delegates HTTP request evaluation to `AuthorizationManager.check(Supplier<Authentication>, T)`. The manager inspects the authentication and context object, returning an `AuthorizationDecision`. If `decision.isGranted()` is false, `AuthorizationFilter` publishes an `AuthorizationDeniedEvent` and throws `AccessDeniedException`.

    **Example:** [Dynamic ABAC implementation](/topics/spring-security/concepts.md).

    **Common Mistake:** Encoding complex business and tenancy rules into brittle SpEL expressions inside `@PreAuthorize`, creating untestable strings that fail only at runtime when syntax errors occur.

    **Production Consideration:** Keep attribute evaluation lightweight. If checking access requires querying external policy stores (like Open Policy Agent / OPA), cache policy decisions with short TTLs (e.g. 5–30s) or pre-load user clearance claims directly into JWT tokens.

    **Follow-up Questions:**
    - How does Spring Security 7 lambda DSL simplify custom `AuthorizationManager` registration in `SecurityFilterChain`? See [Java 25 / Boot 4 Spring Security: Lambda DSL](/tracks/java25-boot4/spring-security/questions.md)
    - How do you isolate tenant data access at the database level? See [Database / SQL: Multi-Tenancy Patterns](/topics/database-sql/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q26DynamicAttributeAuthorizationManager.java"
        ```

### How do you configure a Spring Security OAuth2 Resource Server to dynamically resolve multiple tenant JWKS issuers at runtime?

??? question "Reveal answer"

    **Short Answer:** Configure an `AuthenticationManagerResolver<HttpServletRequest>` or dynamic `JwtIssuerReactiveAuthenticationManagerResolver`. The resolver inspects the unverified JWT `iss` claim or request hostname, validates it against a tenant registry whitelist, and delegates validation to the tenant-specific `JwtDecoder` and JWKS public key endpoint.

    **Deep Explanation:** In multi-tenant B2B architectures, each corporate tenant maintains its own Identity Provider (Okta, Azure AD, Keycloak) with distinct private signing keys and token issuers. A static single-issuer resource server cannot validate tokens from multiple identity providers. Spring Security supports multi-tenant token resolution by deferring `JwtDecoder` creation until the request arrives.

    **Internal Mechanism:** `JwtAuthenticationProvider` is resolved per request. An initial parser inspects the unverified JWT header/claims to extract `iss`. If the issuer is registered, a cached `NimbusJwtDecoder` bound to that tenant's `/.well-known/jwks.json` verifies the cryptographic signature.

    **Example:** [Multi-tenant OAuth2 Resource Server](/topics/spring-security/concepts.md).

    **Common Mistake:** Allowing arbitrary unvalidated `iss` URLs to trigger dynamic JWKS retrieval without an allowlist, allowing attackers to supply an external attacker-controlled issuer URL (SSRF attack) and forge valid tokens signed with their own keys.

    **Production Consideration:** Always enforce a strict, immutable tenant whitelist. Cache tenant `JwtDecoder` instances in memory with bounded Caffeine caches so each request does not recreate decoder instances.

    **Follow-up Questions:**
    - How do OAuth2 Resource Servers cache JWKS public keys while handling zero-downtime key rotation? See [Spring Security: JWKS Rotation](#how-does-jwks-json-web-key-set-key-rotation-work-in-production-oauth2-resource-servers)
    - How does Zero-Trust gateway token propagation secure internal downstream calls? See [Spring Security: Zero Trust Gateway](#how-is-authentication-propagated-in-a-zero-trust-microservices-gateway-architecture)

    ??? example "Example"

        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q27MultiTenantJwtIssuerRouting.java"
        ```

### How does Spring Security authenticate client certificates via `X509AuthenticationFilter` and validate Subject Alternative Names (SANs)?

??? question "Reveal answer"

    **Short Answer:** `X509AuthenticationFilter` extracts client X.509 certificates from the `javax.servlet.request.X509Certificate` request attribute populated by TLS termination. It extracts the Subject DN (e.g. `CN`) or Subject Alternative Names (DNS/URI SANs) and wraps them in a `PreAuthenticatedAuthenticationToken` for `AuthenticationManager` validation.

    **Deep Explanation:** Mutual TLS (mTLS) authenticates clients at the transport layer before any application HTTP byte is processed. When applied to microservices, services present cryptographic certificates issued by an internal PKI (e.g. HashiCorp Vault or cert-manager). Spring Security integrates with mTLS by mapping client certificate identities to internal service roles and granted authorities.

    **Internal Mechanism:** When mutual TLS handshake succeeds, the servlet container or ingress proxy forwards the client certificate chain in servlet request attributes or `X-Forwarded-Client-Cert` headers. `X509AuthenticationFilter` extracts the principal using `X509PrincipalExtractor` and delegates to `PreAuthenticatedAuthenticationProvider`.

    **Example:** [Pre-authenticated mTLS filter flow](/topics/spring-security/concepts.md).

    **Common Mistake:** Relying on plain Common Name (CN) matching instead of validating the Certificate Authority (CA) chain and Subject Alternative Name (SAN), allowing expired or rogue certificates from unrelated CAs to authenticate.

    **Production Consideration:** When terminating mTLS at an API Gateway (Envoy/Nginx), configure strict mutual TLS between gateway and backend, or ensure the gateway signs forwarded certificate headers with HMAC to prevent header spoofing from untrusted external networks.

    **Follow-up Questions:**
    - How does mTLS prevent Man-In-The-Middle (MITM) attacks in cloud environments? See [Architecture: Zero Trust Network Security](/topics/architecture/questions.md)
    - How do you configure `RestClient` to supply client certificates for outbound mTLS calls? See [REST API: HTTP Clients](/topics/rest-api/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q28MtlsX509CertificateAuthentication.java"
        ```
### How do you securely store and validate API tokens / API keys?

??? question "Reveal answer"

    **Short Answer:** Never store plaintext — store a SHA-256 (or HMAC) digest of the secret and look it up via a non-secret `keyId` prefix (`keyId.secret` format). Verify the presented secret's digest with `MessageDigest.isEqual`, enforce expiry/scopes, and rotate by issuing a new keyId and deleting the old row.

    **Deep Explanation:** API keys are high-entropy random strings (256 bits), not human passwords — so adaptive salted hashing (bcrypt) is the wrong tool: a 256-bit random secret cannot be dictionary-attacked, bcrypt's ~100 ms cost just slows every request, and its per-hash random salt makes the digest non-deterministic so it cannot be indexed for O(1) lookup. Deterministic SHA-256 over a high-entropy secret is both safe at rest and directly indexable.

    **Lookup pattern:** `token = key_1Ab2.secret`. The `keyId` is safe to log and index; the server fetches the row by `keyId`, re-hashes the presented secret, and compares digests in constant time. `scope` and `expiresAt` columns give least-privilege and automatic expiry; rotation = new keyId, grace period, revoke old row.

    **Common Mistake — the leak that hashing cannot fix (rare but real):** API keys passed as `?api_key=` query parameters land verbatim in load-balancer and app access logs, browser history, and `Referer` headers. Secrets must travel in the `Authorization` header. Also never log the raw token — log the `keyId` only. GitHub/Stripe-style scanning exists because committed plaintext keys are instantly exploitable.

    **vs OAuth2 bearer tokens:** API keys are long-lived shared secrets you issue and store yourself; JWT access tokens are short-lived, self-verifying, and carry claims — see [OAuth2 Resource Server](#what-is-the-role-of-an-oauth2-resource-server-versus-authorization-server). Prefer OAuth2 tokens for user-delegated access; API keys for simple service-to-service auth — and sender-constrain or rate-limit either way since a leaked bearer replays freely (see [replay attacks](#how-do-you-prevent-replay-attacks-on-signed-requests-and-tokens)).

    ??? example "Example"

        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q34ApiTokenStorageAndValidation.java"
        ```

### JWT validation beyond the signature — which rare bypasses survive a "correct" verifier?

??? question "Reveal answer"

    **Short Answer:** Signature verification alone is not enough. Attackers exploit the *metadata around* verification: algorithm confusion, hostile `kid`/`jku`/`x5u` headers, weak `aud`/`iss` checks, clock skew, token-type confusion, stale JWKS caches, and even `zip` bombs.

    **Deep Explanation — the bypasses:**

    - **RS256 → HS256 algorithm confusion:** if the verifier picks the algorithm from the attacker-controlled `alg` header, an attacker re-signs the token with HMAC using the **public** RSA key (published in JWKS!) as the HMAC secret. The verifier computes HMAC over it and accepts a forged `ROLE_ADMIN` token. Fix: pin the expected algorithm server-side and reject mismatches *before* verifying. (The [alg:none incident](#production-incident-attacker-bypasses-authentication-by-submitting-unsigned-jwt-with-alg-none-how-do-you-fix-it) is the same family — trusting header-declared `alg`.)
    - **`kid` header injection:** `kid` is attacker-controlled input. Libraries that resolve it as a file path (`../../etc/passwd`), SQL fragment, or URL allow reading arbitrary files as the signing key or pointing to an attacker-hosted key. Fix: `kid` must match a fixed allowlist of known key IDs only.
    - **`jku`/`x5u` URL fetching:** headers that name a JWKS/certificate URL. Fetching them means SSRF + attacker-supplied keys. Fix: never fetch — keys come from configured issuer URIs only.
    - **Weak `aud`/`iss`:** a token minted for service A replayed at service B, or a token from a lookalike issuer, passes signature validation. Fix: require exact `iss` and `aud` for *this* API.
    - **`exp`/`nbf` clock skew:** a permissive skew extends how long a stolen token works; `nbf` in the future must be rejected.
    - **Token-type confusion:** an OIDC `id_token` (audience = the client app) accepted as an access token at a resource server, or a refresh token used as an access token.
    - **JWKS cache staleness:** after rotation, a stale cache rejects valid tokens (outage) or — worse if `kid` reuse is allowed — accepts keys the issuer retired. See [JWKS rotation](#how-does-jwks-json-web-key-set-key-rotation-work-in-production-oauth2-resource-servers).
    - **`zip` header bombs:** a gzip-compressed JWE/JWT expands in memory; unbounded decompression is a DoS.

    **What Spring's resource server already does for you** (`oauth2ResourceServer().jwt()`): signature verification via `NimbusJwtDecoder`, `exp`/`nbf` validation with configurable clock skew, `iss` validation, pinned algorithm from the JWKS metadata. **What you must still check yourself:** `aud` against this API's audience (via `OAuth2TokenValidator<Jwt>`), token type (`typ`/`azp`), `kid` allowlist if you resolve keys manually, JWKS cache TTL after rotation, and never honoring `jku`/`x5u`/`zip`. See [JWT anatomy and basic validation](#what-is-the-anatomy-of-a-jwt-and-what-critical-validations-must-be-performed).

    ??? example "Example"

        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q35JwtValidationBypassMechanics.java"
        ```
<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Scenario

### Production Incident: Customer invoice data leaked via IDOR vulnerability. How do you diagnose and remediate?

??? question "Reveal answer"
    - **Root Cause**: The invoice endpoint fetched records by UUID path variable without verifying that the requesting user matched the invoice's owner in the database.
    - **Remediation**: Extract the authenticated principal from `SecurityContext`, pass it to the service layer, verify ownership before returning records, and write ArchUnit/contract tests enforcing principal verification across all resource controllers.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q20IdorDataBreachIncident.java"
        ```

### Production Incident: Attacker bypasses authentication by submitting unsigned JWT with `alg: none`. How do you fix it?

??? question "Reveal answer"
    - **Root Cause**: A custom JWT filter decoded the payload Base64 content without verifying signatures or explicitly checking the `alg` header property.
    - **Remediation**: Use a hardened `JwtTokenValidator` or standard Spring Security OAuth2 Resource Server that explicitly rejects `alg: none` and verifies HMAC/RSA signatures in constant-time.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q21JwtAlgNoneSignatureBypassIncident.java"
        ```

### Production Incident: Anonymous users intermittently observe administrative privileges due to `ThreadLocal` context leakage. How do you resolve it?

??? question "Reveal answer"
    - **Root Cause**: An asynchronous task or filter set an administrative authentication context on a pooled thread but failed to invoke `SecurityContextHolder.clearContext()` in a `finally` block when done.
    - **Remediation**: Enforce `SecurityContextHolderFilter` execution and wrap all asynchronous task submissions with `DelegatingSecurityContextRunnable` or `try-finally` cleanup.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q22ThreadLocalContextLeakIncident.java"
        ```

### Production Incident: Cross-origin credentials stolen via wildcard CORS configuration. How do you remediate?

??? question "Reveal answer"
    - **Root Cause**: The application configured `allowedOriginPatterns("*")` paired with `allowCredentials(true)`, allowing any third-party website to make credentialed requests and read user financial balances.
    - **Remediation**: Restrict `allowedOrigins` to an explicit whitelist of trusted frontend domains, enable CSRF protection, and configure `SameSite=Strict` on session cookies.

    ??? example "Example"
        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q23WildcardCorsCredentialTheftIncident.java"
        ```

### Production Incident: Timing attack on HMAC signature verification allows API key forgery

??? question "Reveal answer"

    **Short Answer:** An external API webhook gateway validated incoming HMAC-SHA256 signatures using standard `String.equals()`. By measuring sub-microsecond response latency differences across millions of automated requests, an attacker deduced the expected signature byte-by-byte, forged authentic webhooks, and credited customer accounts without payment.

    **Deep Explanation:** Standard string comparison operators (`String.equals()`) terminate early upon encountering the first non-matching character. If the first character matches, comparison takes slightly longer than if it mismatched. Over thousands of statistical samples, network jitter is averaged out, exposing a timing side-channel that reveals the valid signature one byte at a time.

    **Internal Mechanism:** `String.equals()` performs an element-by-element loop:
    `if (v1[i] != v2[i]) return false;`
    An attacker measuring HTTP response times with microsecond resolution discovers the correct character by observing which candidate byte generates the longest processing latency.

    **Example:** [Constant-time signature verification](/topics/spring-security/code-review.md).

    **Common Mistake:** Using `String.equals()` or `Arrays.equals()` for cryptographic secrets, signatures, and authentication tokens.

    **Production Consideration:** Always use constant-time comparison algorithms like `MessageDigest.isEqual(byte[] a, byte[] b)`. Constant-time comparisons always inspect every byte regardless of mismatch position, completely eliminating timing side-channels.

    **Follow-up Questions:**
    - How does `BCrypt.checkpw` ensure constant-time password verification? See [Spring Security: Password Encoders](#how-does-delegatingpasswordencoder-work-and-why-is-plain-md5-or-sha-256-unsuitable-for-passwords)
    - How does JWT signature verification prevent timing attacks? See [Spring Security: JWT Verification](#what-is-the-anatomy-of-a-jwt-and-what-critical-validations-must-be-performed)

    ??? example "Example"

        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q29TimingAttackHmacVerificationIncident.java"
        ```

### Production Incident: OAuth2 authorization code flow triggers infinite HTTP-to-HTTPS redirect loop behind reverse proxy

??? question "Reveal answer"

    **Short Answer:** Following an ingress infrastructure upgrade to AWS ALB with TLS termination, users attempting SSO login experienced browser `ERR_TOO_MANY_REDIRECTS`. The Spring Boot OAuth2 client generated HTTP redirect URIs (`http://app.com/login/oauth2/code/oidc`), causing the ALB to redirect back to HTTPS in an infinite loop.

    **Deep Explanation:** The reverse proxy terminates TLS and forwards requests to Spring Boot over plain HTTP. By default, Spring Boot and Tomcat construct redirect URIs and absolute links using `HttpServletRequest.getScheme()`, which reads `http`. When the application redirects the user to the Identity Provider with `redirect_uri=http://...`, the proxy intercepts it, issues a `301 Moved Permanently` to `https://...`, and restarts the login flow indefinitely.

    **Internal Mechanism:** Spring Boot does not trust `X-Forwarded-*` headers by default to prevent HTTP Host header poisoning from untrusted external networks. Without `server.forward-headers-strategy=FRAMEWORK`, `ForwardedHeaderFilter` is not active, and Tomcat ignores the proxy's `X-Forwarded-Proto: https` header.

    **Example:** [Reverse proxy TLS termination](/topics/spring-security/production.md).

    **Common Mistake:** Hardcoding absolute HTTPS URLs in application code or disabling SSL redirect at the load balancer, exposing plain HTTP traffic.

    **Production Consideration:** Configure `server.forward-headers-strategy=FRAMEWORK` in `application.yml` and restrict trusted proxy CIDR ranges at the edge network so `ForwardedHeaderFilter` safely reconstructs external HTTPS schemes and ports.

    **Follow-up Questions:**
    - How does `OAuth2AuthorizationRequestRedirectFilter` construct authorization request URLs? See [Spring Security: OAuth2 Client](/topics/spring-security/concepts.md)
    - How do Kubernetes ingress controllers propagate `X-Forwarded-For` and client IP headers? See [Docker: Container Ingress](/topics/docker/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q30OAuth2RedirectLoopTlsTerminationIncident.java"
        ```
<!-- --8<-- [end:scenarios] -->

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### Which layered controls should protect an order API and its admin operations?

??? question "Reveal answer"
    - **Authenticate identity and authorize every sensitive operation at the application boundary.**
    - **Mechanism:** edge filtering, Spring Security, method/object-level authorization, scoped database access, network policies, and restricted runtime identities protect different boundaries.
    - **Failure:** blocking `/admin` only at ingress leaves internal callers or alternative routes exposed. JWT validation without order ownership checks still permits object-level authorization failures.
    - **Fix:** validate issuer/audience/signature/expiry, enforce tenant/owner constraints in queries and operations, authorize replay separately, and expose only required Actuator endpoints.
    - **Trade-off:** least privilege and segmentation add administration; test both expected allow and deny paths, including direct app access.
    - **Follow-up:** How does a support operator replay events without acquiring unrestricted data access?
    - **Takeaway:** Network location is not business authorization.

### How do you prioritize hardening work for a commerce service?

??? question "Reveal answer"
    - **Prioritize exploitable correctness and data exposure risks before cosmetic controls.**
    - **Mechanism:** threat-model actors, trust boundaries, assets, and privilege paths. Cover identity/object authorization, secret lifecycle, transport, dependency privileges, and abuse limits.
    - **Failure:** default credentials survive into deployment; secrets leak through logs or config endpoints; globally scoped idempotency keys replay another customer's response.
    - **Fix:** fail startup without required secrets, rotate through approved secret management, apply Kafka ACLs/TLS and protected Redis access, restrict runtime privileges, and cap payloads/pagination.
    - **Trade-off:** transport encryption does not replace authorization; secret injection through environment is not inherently forbidden but has exposure/lifecycle considerations. Test rotation and revocation.
    - **Follow-up:** Which control prevents the highest-impact realistic attack in this deployment?
    - **Takeaway:** Hardening should follow risk and verifiable enforcement.

### Which OWASP API risks remain despite validation and rate limiting?

??? question "Reveal answer"
    - **Validation cannot substitute for authentication, object authorization, and resource governance.**
    - **Mechanism:** a syntactically valid order ID may belong to another tenant; a valid large request can still exhaust memory; trusted-looking events can carry unsafe data.
    - **Failure:** body-supplied identity overrides the principal, event replays invoke privileged work, or a pagination cap leaves another unbounded export endpoint.
    - **Fix:** derive identity from verified credentials, enforce ownership at every access path, use parameterized SQL, validate event schemas, and bound work by cost as well as request count.
    - **Trade-off:** quotas can affect legitimate bulk clients; provide authorized asynchronous bulk workflows rather than removing all limits.
    - **Follow-up:** How do you prove a caller cannot enumerate another tenant's cached orders?
    - **Takeaway:** Test authorization and abuse as end-to-end properties.

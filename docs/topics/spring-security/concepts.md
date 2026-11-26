# Spring Security Architecture & Concepts

## 1. Authentication vs Authorization

Security in Spring is architected around two decoupled concerns:

```mermaid
flowchart TD
    Req[Incoming HTTP Request] --> AuthN[Authentication: WHO are you?]
    AuthN -->|Success: Principal Established| AuthZ[Authorization: WHAT can you do?]
    AuthN -->|Failure: 401 Unauthorized| EntryPoint[AuthenticationEntryPoint]

    AuthZ -->|Allowed: Role / Scope / Ownership Match| Target[Resource Controller / Service]
    AuthZ -->|Denied: 403 Forbidden| DeniedHandler[AccessDeniedHandler]
```

- **Authentication (AuthN)**: Validates identity using credentials (passwords, JWT bearer tokens, client certificates, API keys) and constructs an `Authentication` object inside `SecurityContextHolder`.
- **Authorization (AuthZ)**: Evaluates whether the authenticated principal possesses the required roles (`hasRole('ADMIN')`), scopes (`hasAuthority('SCOPE_read')`), or resource ownership attributes.

---

## 2. The `SecurityFilterChain` Pipeline

Spring Security injects an interception pipeline into the Servlet container via `DelegatingFilterProxy` and `FilterChainProxy`.

```mermaid
flowchart LR
    subgraph ServletContainer[Servlet Container]
        DFP[DelegatingFilterProxy]
    end

    subgraph SpringSecurity[Spring Security Core]
        FCP[FilterChainProxy]
        F1[SecurityContextHolderFilter]
        F2[CorsFilter]
        F3[CsrfFilter]
        F4[BearerTokenAuthenticationFilter]
        F5[ExceptionTranslationFilter]
        F6[AuthorizationFilter]
    end

    DFP --> FCP
    FCP --> F1 --> F2 --> F3 --> F4 --> F5 --> F6 --> Controller[Target @RestController]
```

---

## 3. Password Hashing Mechanics

Storing passwords requires cryptographic adaptive one-way hashing with per-user unique random salts.

```mermaid
flowchart TD
    Raw[Raw Plaintext Password] --> Salt[Generate 16-byte Cryptographic Salt]
    Salt --> KDF[Key Derivation Function: BCrypt / Argon2id]
    KDF --> Hash["{bcrypt}$2a$12$e8n... (Algorithm ID + Cost + Salt + Digest)"]

    Hash --> Verify{Verify via PasswordEncoder#matches}
    Verify -->|Constant-Time Bitwise Check| AuthResult[Authentication Success / Failure]
```

### Password Encoders Compared

| Encoder | Salting | Work Factor | GPU Attack Resistance | Spring Factory ID |
|---|---|---|---|---|
| **BCrypt** | Built-in 128-bit salt | Configurable log rounds (default 10, recommended $\ge 12$) | High (memory constrained) | `{bcrypt}` (Default) |
| **Argon2id** | Built-in cryptographic salt | Configurable iterations, memory (e.g. 64MB), and parallelism | Maximum (Memory-hard winner of Password Hashing Competition) | `{argon2}` |
| **PBKDF2** | Configurable salt | Iteration count (e.g. 310,000+) | Moderate | `{pbkdf2}` |
| **MD5 / SHA-1** | None (Broken) | 0 (Instant GPU cracking) | None (Trivial collision / rainbow table recovery) | Deprecated / Insecure |

---

## 4. Insecure Direct Object Reference (IDOR / BOLA)

IDOR (OWASP API1:2023 - Broken Object Level Authorization) occurs when an application uses client-supplied input to access objects directly without ownership verification.

```mermaid
sequenceDiagram
    autonumber
    actor Attacker as Attacker (User: Mallory)
    participant API as REST API (/api/invoices/{id})
    participant DB as Database

    Attacker->>API: GET /api/invoices/00000000-0000-0000-0000-000000000001 (Alice's Invoice)
    Note over API: Insecure: Fetches record without checking owner == principal
    API->>DB: SELECT * FROM invoices WHERE id = '...1'
    DB-->>API: Invoice { id: '...1', owner: 'alice', amount: 5000 }
    API-->>Attacker: 200 OK (Alice's sensitive invoice leaked!)

    Note over API: Secured: Enforces ownership check against SecurityContext
    Attacker->>API: GET /api/invoices/00000000-0000-0000-0000-000000000001
    API->>API: Check: invoice.owner ('alice') == authentication.name ('mallory')
    API-->>Attacker: 403 Forbidden (Access Denied)
```

---

## 5. JWT Authentication & Cryptographic Verification

A JSON Web Token (RFC 7519) contains three Base64Url-encoded segments separated by periods:

$$\text{JWT} = \text{Base64Url}(\text{Header}) \,.\, \text{Base64Url}(\text{Payload}) \,.\, \text{Base64Url}(\text{Signature})$$

```json
// Header
{ "alg": "HS256", "typ": "JWT" }

// Payload (Claims)
{
  "sub": "user-12345",
  "email": "user@example.com",
  "roles": ["ROLE_USER", "ROLE_ADMIN"],
  "exp": 1790000000,
  "iss": "https://auth.company.com"
}
```

### Critical JWT Validation Invariants
1. **Signature Verification**: Recompute HMAC or verify RSA/ECDSA signature against public key.
2. **Algorithm Whitelisting**: Explicitly reject `"alg": "none"` and enforce expected algorithm.
3. **Expiration Check (`exp`)**: Reject tokens where current epoch exceeds expiration time.
4. **Issuer (`iss`) & Audience (`aud`)**: Ensure token was minted for this resource server.

---

## 6. CSRF & CORS Security Rules

- **CSRF (Cross-Site Request Forgery)**:
  - Exploits browsers automatically sending session cookies (`JSESSIONID`) on cross-origin requests.
  - Mitigated via the **Synchronizer Token Pattern** (`X-XSRF-TOKEN` header) and `SameSite=Strict/Lax` cookie attributes.
  - **Rule**: Only disable CSRF if the application is purely **stateless** (bearer tokens in `Authorization` header without browser cookies).
- **CORS (Cross-Origin Resource Sharing)**:
  - Governs which browser origins can read cross-origin HTTP responses.
  - **Rule**: Never combine `allowedOriginPatterns("*")` with `allowCredentials(true)` (CWE-942).


## Internals

### 1. The Delegation Chain: `DelegatingFilterProxy` to `FilterChainProxy`

Spring Security intercepts HTTP traffic by bridging the Servlet Container's native filter lifecycle to the Spring `ApplicationContext`.

```mermaid
sequenceDiagram
    autonumber
    participant Client
    participant ServletContainer as Tomcat / Jetty Servlet Pipeline
    participant DFP as DelegatingFilterProxy
    participant AppContext as Spring WebApplicationContext
    participant FCP as FilterChainProxy
    participant SFC as SecurityFilterChain (Bean)
    participant AuthFilter as AuthorizationFilter

    Client->>ServletContainer: HTTP Request (GET /api/orders)
    ServletContainer->>DFP: doFilter(req, res, chain)
    Note over DFP: Looks up Spring bean named "springSecurityFilterChain"
    DFP->>AppContext: getBean("springSecurityFilterChain")
    AppContext-->>DFP: FilterChainProxy instance
    DFP->>FCP: doFilter(req, res, chain)
    FCP->>SFC: getFilters(request)
    Note over FCP,SFC: Iterates ordered filter chain
    SFC->>AuthFilter: doFilter(req, res, chain)
    AuthFilter-->>Client: Processed Response
```

---

### 2. Authentication Architecture: `AuthenticationManager` & `ProviderManager`

Authentication uses a strategy pattern where `AuthenticationManager` delegates to a list of registered `AuthenticationProvider` instances.

```mermaid
flowchart TD
    Req[Auth Request: UsernamePassword / Bearer Token] --> Filter[Authentication Filter]
    Filter --> Token[Create unauthenticated Authentication token]
    Token --> AuthManager[ProviderManager: implements AuthenticationManager]

    AuthManager --> P1{DaoAuthenticationProvider}
    AuthManager --> P2{JwtAuthenticationProvider}
    AuthManager --> P3{OAuth2ResourceServerAuthenticationProvider}

    P1 -->|supports? Yes| UDS[UserDetailsService#loadUserByUsername]
    UDS --> PE[PasswordEncoder#matches]
    PE -->|Match OK| AuthSuccess[Return authenticated UsernamePasswordAuthenticationToken]

    AuthSuccess --> ContextHolder[SecurityContextHolder#setContext]
```

---

### 3. `SecurityContextHolder` Architecture & Storage Strategies

Spring Security stores the current `Authentication` object inside a `SecurityContext`.

```mermaid
classDiagram
    class SecurityContextHolder {
        +getContext() SecurityContext
        +setContext(SecurityContext)
        +clearContext()
        +setStrategyName(String)
    }

    class SecurityContextHolderStrategy {
        <<interface>>
        +getContext() SecurityContext
        +setContext(SecurityContext)
        +clearContext()
    }

    class ThreadLocalSecurityContextHolderStrategy {
        -ThreadLocal~SecurityContext~ contextHolder
    }

    class InheritableThreadLocalSecurityContextHolderStrategy {
        -InheritableThreadLocal~SecurityContext~ contextHolder
    }

    SecurityContextHolder --> SecurityContextHolderStrategy
    SecurityContextHolderStrategy <|.. ThreadLocalSecurityContextHolderStrategy
    SecurityContextHolderStrategy <|.. InheritableThreadLocalSecurityContextHolderStrategy
```

#### Storage Strategies
- **`MODE_THREADLOCAL` (Default)**: Bound to the executing OS thread. Safe for standard blocking Servlet containers.
- **`MODE_INHERITABLETHREADLOCAL`**: Spawns copy to child threads. Caution: dangerous on pooled executor threads where threads are reused.
- **`MODE_GLOBAL`**: Single JVM-wide static context (used in standalone desktop apps).

---

### 4. Method Security Pipeline: `AuthorizationManagerBeforeMethodInterceptor`

Spring Security 6+ uses AOP interceptors (`AuthorizationManagerBeforeMethodInterceptor`) to evaluate method-level annotations (`@PreAuthorize`, `@PostAuthorize`, `@Secured`, `@RolesAllowed`).

```mermaid
flowchart TD
    MethodCall[Service Method Invoked] --> Proxy[Spring AOP Proxy]
    Proxy --> Interceptor[AuthorizationManagerBeforeMethodInterceptor]
    Interceptor --> SpEL[Evaluate PreAuthorize Expression via MethodSecurityEvaluationContext]

    SpEL --> ExprCheck{Expression Evaluates to True?}
    ExprCheck -->|Yes| TargetMethod[Proceed to Target Service Method]
    ExprCheck -->|No| AccessDenied[Throw AccessDeniedException -> 403 Forbidden]
```
